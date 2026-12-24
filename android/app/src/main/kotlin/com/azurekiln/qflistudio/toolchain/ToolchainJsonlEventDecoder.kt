package com.azurekiln.qflistudio.toolchain

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/**
 * Bounded driver-stdout JSONL decoder (design section 6.3).
 *
 * Rules enforced here:
 *  - strict UTF-8 for each frame, LF-terminated, at most the frame limit including LF;
 *  - first event is `accepted` echoing the exact registered lease;
 *  - `seq` starts at 1 and increases by exactly one;
 *  - a single terminal (`done` or `error`), no event after it;
 *  - closed event shapes; unknown fields and unknown event kinds rejected;
 *  - duplicate decoded keys rejected at any depth;
 *  - integer fields reject fractional or exponent number tokens.
 *
 * Transport ceilings (1 MiB serialized, 8192 events) and decoded text retention
 * (128 KiB) are enforced by [ToolchainJsonlEventLimits] counters.
 */
internal class ToolchainJsonlEventLimits(
    val maxFrameBytes: Int = DEFAULT_MAX_FRAME_BYTES,
    val maxSerializedBytes: Long = DEFAULT_MAX_SERIALIZED_BYTES,
    val maxEvents: Int = DEFAULT_MAX_EVENTS,
    val maxRetainedTextBytes: Int = DEFAULT_MAX_RETAINED_TEXT_BYTES,
) {
    companion object {
        const val DEFAULT_MAX_FRAME_BYTES = 65536
        const val DEFAULT_MAX_SERIALIZED_BYTES = 1024L * 1024L
        const val DEFAULT_MAX_EVENTS = 8192
        const val DEFAULT_MAX_RETAINED_TEXT_BYTES = 128 * 1024
    }
}

internal sealed class ToolchainDriverEvent {
    data class Accepted(val lease: ToolchainSupervisorLease) : ToolchainDriverEvent()
    data class Text(val kind: Kind, val text: String, val sequence: Long) : ToolchainDriverEvent() {
        enum class Kind { STDOUT, STDERR }
    }
    data class Artifact(val descriptor: ToolchainArtifactDescriptor, val sequence: Long) : ToolchainDriverEvent()
    data class PreviewReady(val sequence: Long) : ToolchainDriverEvent()
    data class Done(val exitCode: Int, val outputTruncated: Boolean, val sequence: Long) : ToolchainDriverEvent()
    data class Error(
        val code: String,
        val text: String,
        val exitCode: Int,
        val outputTruncated: Boolean,
        val sequence: Long,
    ) : ToolchainDriverEvent()
}

internal data class ToolchainArtifactDescriptor(
    val id: String,
    val path: String,
    val type: String,
    val size: Long,
    val sha256: String,
    val abi: String,
    val runMode: String,
)

internal sealed class ToolchainEventDecodeResult {
    data class Event(val event: ToolchainDriverEvent) : ToolchainEventDecodeResult()
    data class Failure(val reason: Reason, val message: String) : ToolchainEventDecodeResult() {
        enum class Reason { FRAME_TOO_LARGE, INVALID_UTF8, INVALID_JSON, PROTOCOL_ERROR, OUTPUT_LIMIT }
    }
}

/**
 * Incremental decoder: feed raw stdout bytes, receive complete events.
 * It never uses readLine and never allocates beyond the frame ceiling.
 */
internal class ToolchainJsonlEventDecoder(
    private val sessionId: String,
    private val expectedLease: ToolchainSupervisorLease,
    private val limits: ToolchainJsonlEventLimits = ToolchainJsonlEventLimits(),
) {
    init {
        require(isCanonicalSessionId(sessionId)) { "sessionId must be canonical 32 lowercase hex" }
    }

    private val frame = ByteArray(limits.maxFrameBytes)
    private var frameLength = 0
    private var serializedBytes = 0L
    private var eventCount = 0
    private var lastSequence = 0L
    private var sawAccepted = false
    private var terminal: ToolchainDriverEvent? = null
    private var retainedTextBytes = 0
    private var outputTruncated = false
    private var failed = false

    val isTerminal: Boolean get() = terminal != null
    val isFailed: Boolean get() = failed
    val retainedTextByteCount: Int get() = retainedTextBytes
    val truncated: Boolean get() = outputTruncated
    val eventsSeen: Int get() = eventCount

    /** Feed bytes; return the events completed by this chunk or the failure. */
    fun feed(chunk: ByteArray, offset: Int = 0, length: Int = chunk.size): List<ToolchainEventDecodeResult> {
        val results = ArrayList<ToolchainEventDecodeResult>()
        if (failed || terminal != null) {
            return results
        }
        var position = offset
        val end = offset + length
        while (position < end) {
            val b = chunk[position++]
            if (frameLength >= limits.maxFrameBytes) {
                failed = true
                results.add(
                    ToolchainEventDecodeResult.Failure(
                        ToolchainEventDecodeResult.Failure.Reason.OUTPUT_LIMIT,
                        "frame exceeds ${limits.maxFrameBytes} bytes before LF",
                    ),
                )
                return results
            }
            frame[frameLength++] = b
            if (b == LF) {
                val result = completeFrame()
                results.add(result)
                if (result is ToolchainEventDecodeResult.Failure || terminal != null) {
                    return results
                }
            }
        }
        return results
    }

    /** Called at stream EOF; a partial frame or missing terminal is a failure. */
    fun finish(): ToolchainEventDecodeResult.Failure? {
        if (failed) return ToolchainEventDecodeResult.Failure(
            ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "decoder already failed",
        )
        if (terminal != null) return null
        return ToolchainEventDecodeResult.Failure(
            ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR,
            if (frameLength > 0) "unterminated trailing frame" else "EOF without terminal event",
        )
    }

    /** The terminal event observed so far, if any. */
    fun terminalEvent(): ToolchainDriverEvent? = terminal

    private fun fail(reason: ToolchainEventDecodeResult.Failure.Reason, message: String): ToolchainEventDecodeResult.Failure {
        failed = true
        return ToolchainEventDecodeResult.Failure(reason, message)
    }

    private fun completeFrame(): ToolchainEventDecodeResult {
        val length = frameLength
        frameLength = 0
        serializedBytes += length
        if (serializedBytes > limits.maxSerializedBytes) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.OUTPUT_LIMIT, "serialized JSONL exceeds transport limit")
        }
        if (terminal != null) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "frame after terminal event")
        }
        eventCount++
        if (eventCount > limits.maxEvents) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.OUTPUT_LIMIT, "event count exceeds limit")
        }
        val frameText = decodeUtf8(frame, length)
            ?: return fail(ToolchainEventDecodeResult.Failure.Reason.INVALID_UTF8, "frame is not valid UTF-8")
        val parsed = MiniJson.parse(frameText)
            ?: return fail(ToolchainEventDecodeResult.Failure.Reason.INVALID_JSON, "frame is not a valid JSON object")
        if (parsed !is MiniJson.Obj) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.INVALID_JSON, "frame must be a JSON object")
        }
        val protocolNode = parsed.get("protocol") as? MiniJson.Str
            ?: return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "missing protocol")
        if (protocolNode.value != ToolchainSupervisorRequest.PROTOCOL) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "wrong protocol")
        }
        val sessionNode = parsed.get("sessionId") as? MiniJson.Str
            ?: return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "missing sessionId")
        if (sessionNode.value != sessionId) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "sessionId mismatch")
        }
        val seqNode = parsed.get("seq")
        val seq = when (seqNode) {
            is MiniJson.Num -> if (seqNode.integer && seqNode.longValue != null) seqNode.longValue!! else -1L
            else -> -1L
        }
        if (seq != lastSequence + 1) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "seq must increase by exactly one from 1")
        }
        val eventNode = parsed.get("event") as? MiniJson.Str
            ?: return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "missing event kind")
        val result = when (eventNode.value) {
            "accepted" -> decodeAccepted(parsed, seq)
            "stdout" -> decodeText(parsed, seq, ToolchainDriverEvent.Text.Kind.STDOUT)
            "stderr" -> decodeText(parsed, seq, ToolchainDriverEvent.Text.Kind.STDERR)
            "artifact" -> decodeArtifact(parsed, seq)
            "preview-ready" -> decodePreview(parsed, seq)
            "done" -> decodeDone(parsed, seq)
            "error" -> decodeError(parsed, seq)
            else -> fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "unknown event kind")
        }
        if (result is ToolchainEventDecodeResult.Event) {
            lastSequence = seq
            val event = result.event
            if (event is ToolchainDriverEvent.Accepted) sawAccepted = true
            if (event is ToolchainDriverEvent.Done || event is ToolchainDriverEvent.Error) terminal = event
        }
        return result
    }

    private fun decodeAccepted(node: MiniJson.Obj, seq: Long): ToolchainEventDecodeResult {
        if (sawAccepted || seq != 1L) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "accepted must be the first event")
        }
        val allowed = setOf("protocol", "sessionId", "seq", "event", "lease")
        if (!node.hasOnlyKeys(allowed)) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "unknown field in accepted")
        }
        val leaseNode = node.get("lease") as? MiniJson.Obj
            ?: return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "missing lease")
        if (!leaseNode.hasOnlyKeys(setOf("packageName", "longVersionCode", "abi", "manifestSha256"))) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "unknown lease field")
        }
        val lease = parseLease(leaseNode)
            ?: return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "malformed lease in accepted")
        if (lease != expectedLease) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "accepted lease differs from registered lease")
        }
        return ToolchainEventDecodeResult.Event(ToolchainDriverEvent.Accepted(lease))
    }

    private fun parseLease(node: MiniJson.Obj): ToolchainSupervisorLease? {
        val packageName = (node.get("packageName") as? MiniJson.Str)?.value ?: return null
        val longVersionCode = (node.get("longVersionCode") as? MiniJson.Str)?.value ?: return null
        val abi = (node.get("abi") as? MiniJson.Str)?.value ?: return null
        val manifestSha256 = (node.get("manifestSha256") as? MiniJson.Str)?.value ?: return null
        return try {
            ToolchainSupervisorLease(packageName, longVersionCode, abi, manifestSha256)
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun decodeText(node: MiniJson.Obj, seq: Long, kind: ToolchainDriverEvent.Text.Kind): ToolchainEventDecodeResult {
        if (!sawAccepted) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "text before accepted")
        }
        if (!node.hasOnlyKeys(setOf("protocol", "sessionId", "seq", "event", "text"))) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "unknown field in text event")
        }
        val text = (node.get("text") as? MiniJson.Str)?.value
            ?: return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "missing text")
        val bytes = text.toByteArray(StandardCharsets.UTF_8).size
        if (retainedTextBytes + bytes > limits.maxRetainedTextBytes) {
            // Keep a Unicode-boundary prefix, mark truncation, never drop frames.
            val remaining = limits.maxRetainedTextBytes - retainedTextBytes
            val prefix = unicodeBoundaryPrefix(text, remaining.coerceAtLeast(0))
            retainedTextBytes += prefix.toByteArray(StandardCharsets.UTF_8).size
            outputTruncated = true
            return ToolchainEventDecodeResult.Event(ToolchainDriverEvent.Text(kind, prefix, seq))
        }
        retainedTextBytes += bytes
        return ToolchainEventDecodeResult.Event(ToolchainDriverEvent.Text(kind, text, seq))
    }

    private fun unicodeBoundaryPrefix(text: String, maxBytes: Int): String {
        if (maxBytes <= 0) return ""
        val out = StringBuilder()
        var used = 0
        var index = 0
        while (index < text.length) {
            val codePoint = text.codePointAt(index)
            val chars = Character.charCount(codePoint)
            val encoded = String(Character.toChars(codePoint)).toByteArray(StandardCharsets.UTF_8).size
            if (used + encoded > maxBytes) break
            out.appendCodePoint(codePoint)
            used += encoded
            index += chars
        }
        return out.toString()
    }

    private fun decodeArtifact(node: MiniJson.Obj, seq: Long): ToolchainEventDecodeResult {
        if (!sawAccepted) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "artifact before accepted")
        }
        if (!node.hasOnlyKeys(setOf("protocol", "sessionId", "seq", "event", "artifact"))) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "unknown field in artifact event")
        }
        val artifact = node.get("artifact") as? MiniJson.Obj
            ?: return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "missing artifact descriptor")
        val allowed = setOf("id", "path", "type", "size", "sha256", "abi", "runMode")
        if (!artifact.hasOnlyKeys(allowed)) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "unknown artifact descriptor field")
        }
        val id = (artifact.get("id") as? MiniJson.Str)?.value
        val path = (artifact.get("path") as? MiniJson.Str)?.value
        val type = (artifact.get("type") as? MiniJson.Str)?.value
        val sizeNode = artifact.get("size") as? MiniJson.Num
        val sha256 = (artifact.get("sha256") as? MiniJson.Str)?.value
        val abi = (artifact.get("abi") as? MiniJson.Str)?.value
        val runMode = (artifact.get("runMode") as? MiniJson.Str)?.value
        if (id.isNullOrEmpty() || path.isNullOrEmpty() || type.isNullOrEmpty() ||
            sizeNode == null || !sizeNode.integer || sizeNode.longValue == null || sizeNode.longValue!! < 0 ||
            sha256 == null || !isSha256(sha256) || abi == null || runMode == null) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "malformed artifact descriptor")
        }
        if (abi !in setOf("arm64-v8a", "x86_64", "none")) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "unknown artifact abi")
        }
        if (runMode !in setOf("none", "vm", "source-interpreter", "native-shared-object")) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "unknown artifact runMode")
        }
        val descriptor = ToolchainArtifactDescriptor(id, path, type, sizeNode.longValue!!, sha256, abi, runMode)
        return ToolchainEventDecodeResult.Event(ToolchainDriverEvent.Artifact(descriptor, seq))
    }

    private fun decodePreview(node: MiniJson.Obj, seq: Long): ToolchainEventDecodeResult {
        if (!sawAccepted) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "preview before accepted")
        }
        if (!node.hasOnlyKeys(setOf("protocol", "sessionId", "seq", "event", "preview"))) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "unknown field in preview event")
        }
        if (node.get("preview") !is MiniJson.Obj) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "missing preview descriptor")
        }
        return ToolchainEventDecodeResult.Event(ToolchainDriverEvent.PreviewReady(seq))
    }

    private fun decodeDone(node: MiniJson.Obj, seq: Long): ToolchainEventDecodeResult {
        if (!sawAccepted) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "done before accepted")
        }
        if (!node.hasOnlyKeys(setOf("protocol", "sessionId", "seq", "event", "exitCode", "outputTruncated"))) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "unknown field in done event")
        }
        val exitCode = intInRange(node.get("exitCode"), 0, 255)
            ?: return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "done exitCode must be integer 0..255")
        val truncated = (node.get("outputTruncated") as? MiniJson.Bool)?.value
            ?: return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "done outputTruncated must be boolean")
        return ToolchainEventDecodeResult.Event(ToolchainDriverEvent.Done(exitCode, truncated, seq))
    }

    private fun decodeError(node: MiniJson.Obj, seq: Long): ToolchainEventDecodeResult {
        if (!sawAccepted) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "error before accepted")
        }
        if (!node.hasOnlyKeys(setOf("protocol", "sessionId", "seq", "event", "code", "text", "exitCode", "outputTruncated"))) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "unknown field in error event")
        }
        val code = (node.get("code") as? MiniJson.Str)?.value
            ?: return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "missing error code")
        if (code !in KNOWN_ERROR_CODES) {
            return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "unknown error code")
        }
        val text = (node.get("text") as? MiniJson.Str)?.value
            ?: return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "missing error text")
        val exitCode = intInRange(node.get("exitCode"), 1, 255)
            ?: return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "error exitCode must be integer 1..255")
        val truncated = (node.get("outputTruncated") as? MiniJson.Bool)?.value
            ?: return fail(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, "error outputTruncated must be boolean")
        return ToolchainEventDecodeResult.Event(ToolchainDriverEvent.Error(code, text, exitCode, truncated, seq))
    }

    private fun intInRange(node: MiniJson.Node?, minimum: Int, maximum: Int): Int? {
        val num = node as? MiniJson.Num ?: return null
        if (!num.integer || num.longValue == null) return null
        val value = num.longValue!!
        if (value < minimum || value > maximum) return null
        return value.toInt()
    }

    private fun decodeUtf8(bytes: ByteArray, length: Int): String? {
        return try {
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes, 0, length))
                .toString()
        } catch (_: CharacterCodingException) {
            null
        }
    }

    companion object {
        private const val LF: Byte = 0x0A
        val KNOWN_ERROR_CODES = setOf(
            "bad_request", "unsupported_action", "unsupported_language", "manifest_invalid",
            "signature_mismatch", "package_changed", "abi_unsupported", "toolchain_unavailable",
            "busy", "payload_too_large", "payload_integrity", "insufficient_space",
            "compile_failed", "run_failed", "output_limit", "protocol_error", "timeout",
            "cancelled", "internal",
        )
    }
}

/**
 * Minimal JSON parser for one protocol frame. Integer-only number support
 * matches the event grammar (no fractional or exponent tokens in events);
 * duplicate keys at any depth are rejected; total nodes are bounded by the
 * frame size already enforced by the caller.
 */
internal object MiniJson {
    sealed class Node
    class Obj(private val entries: LinkedHashMap<String, Node>) : Node() {
        fun get(key: String): Node? = entries[key]
        fun hasOnlyKeys(allowed: Set<String>): Boolean = entries.keys.all { it in allowed }
    }
    class Arr(val values: List<Node>) : Node()
    class Str(val value: String) : Node()
    class Num(val longValue: Long?, val integer: Boolean) : Node()
    class Bool(val value: Boolean) : Node()
    object Null : Node()

    fun parse(text: String): Node? {
        val parser = Parser(text)
        return try {
            val node = parser.value()
            parser.skipWhitespace()
            if (parser.position != text.length) null else node
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private class Parser(private val text: String) {
        var position = 0

        fun skipWhitespace() {
            while (position < text.length && text[position] in " \t\r\n") position++
        }

        fun value(): Node {
            skipWhitespace()
            if (position >= text.length) throw IllegalArgumentException("unexpected end")
            return when (text[position]) {
                '{' -> obj()
                '[' -> arr()
                '"' -> Str(string())
                't' -> { literal("true"); Bool(true) }
                'f' -> { literal("false"); Bool(false) }
                'n' -> { literal("null"); Null }
                else -> number()
            }
        }

        private fun literal(expected: String) {
            if (!text.startsWith(expected, position)) throw IllegalArgumentException("bad literal")
            position += expected.length
        }

        private fun obj(): Node {
            position++  // '{'
            val map = LinkedHashMap<String, Node>()
            skipWhitespace()
            if (position < text.length && text[position] == '}') {
                position++
                return Obj(map)
            }
            while (true) {
                skipWhitespace()
                if (position >= text.length || text[position] != '"') throw IllegalArgumentException("expected key")
                val key = string()
                skipWhitespace()
                if (position >= text.length || text[position] != ':') throw IllegalArgumentException("expected colon")
                position++
                skipWhitespace()
                val node = value()
                if (map.put(key, node) != null) throw IllegalArgumentException("duplicate key")
                skipWhitespace()
                if (position >= text.length) throw IllegalArgumentException("unterminated object")
                when (text[position]) {
                    ',' -> position++
                    '}' -> { position++; return Obj(map) }
                    else -> throw IllegalArgumentException("expected comma or brace")
                }
            }
        }

        private fun arr(): Node {
            position++  // '['
            val list = ArrayList<Node>()
            skipWhitespace()
            if (position < text.length && text[position] == ']') {
                position++
                return Arr(list)
            }
            while (true) {
                skipWhitespace()
                list.add(value())
                skipWhitespace()
                if (position >= text.length) throw IllegalArgumentException("unterminated array")
                when (text[position]) {
                    ',' -> position++
                    ']' -> { position++; return Arr(list) }
                    else -> throw IllegalArgumentException("expected comma or bracket")
                }
            }
        }

        private fun string(): String {
            position++  // opening quote
            val out = StringBuilder()
            while (true) {
                if (position >= text.length) throw IllegalArgumentException("unterminated string")
                val c = text[position++]
                when {
                    c == '"' -> return out.toString()
                    c == '\\' -> {
                        if (position >= text.length) throw IllegalArgumentException("bad escape")
                        when (val esc = text[position++]) {
                            '"' -> out.append('"')
                            '\\' -> out.append('\\')
                            '/' -> out.append('/')
                            'b' -> out.append('\b')
                            'f' -> out.append('\u000C')
                            'n' -> out.append('\n')
                            'r' -> out.append('\r')
                            't' -> out.append('\t')
                            'u' -> {
                                if (position + 4 > text.length) throw IllegalArgumentException("bad unicode escape")
                                val hex = text.substring(position, position + 4)
                                val code = hex.toIntOrNull(16) ?: throw IllegalArgumentException("bad unicode escape")
                                position += 4
                                out.append(code.toChar())
                                // Surrogate pairs are appended by the next \u escape.
                            }
                            else -> throw IllegalArgumentException("unknown escape: $esc")
                        }
                    }
                    c.code < 0x20 -> throw IllegalArgumentException("control character in string")
                    else -> out.append(c)
                }
            }
        }

        private fun number(): Node {
            val start = position
            if (position < text.length && text[position] == '-') position++
            if (position >= text.length || text[position] !in '0'..'9') throw IllegalArgumentException("bad number")
            if (text[position] == '0') {
                position++
            } else {
                while (position < text.length && text[position] in '0'..'9') position++
            }
            var integer = true
            if (position < text.length && text[position] == '.') {
                integer = false
                position++
                if (position >= text.length || text[position] !in '0'..'9') throw IllegalArgumentException("bad fraction")
                while (position < text.length && text[position] in '0'..'9') position++
            }
            if (position < text.length && (text[position] == 'e' || text[position] == 'E')) {
                integer = false
                position++
                if (position < text.length && (text[position] == '+' || text[position] == '-')) position++
                if (position >= text.length || text[position] !in '0'..'9') throw IllegalArgumentException("bad exponent")
                while (position < text.length && text[position] in '0'..'9') position++
            }
            val token = text.substring(start, position)
            val longValue = if (integer) token.toLongOrNull() else null
            return Num(longValue, integer && longValue != null)
        }
    }
}
