package com.azurekiln.qflistudio.toolchain

import java.nio.charset.StandardCharsets
import java.security.SecureRandom

/**
 * One immutable action-driver request as defined by design section 6.1.
 * The writer emits a single UTF-8 JSON object of at most 64 KiB, mode 0600,
 * inside a random Next-private session directory.
 *
 * Serialization is explicit field order with strict JSON string escaping.
 * Numbers are exact integers rendered in decimal; no floating-point token
 * ever appears in a request.
 */
internal data class ToolchainSupervisorRequest(
    val sessionId: String,
    val action: String,
    val language: String,
    val projectRoot: String,
    val entry: String,
    val outputDir: String,
    val assetsRoot: String,
    val timeoutMs: Long,
    val stdinPresent: Boolean,
    val argv: List<String>,
    val lease: ToolchainSupervisorLease,
    val optionsJson: String? = null,
) {
    init {
        require(isCanonicalSessionId(sessionId)) { "sessionId must be 32 lowercase hex characters" }
        require(action in ACTIONS) { "unknown action" }
        require(projectRoot.isNotEmpty() && !projectRoot.contains('\u0000')) { "projectRoot invalid" }
        require(entry.isNotEmpty() && !entry.contains('\u0000')) { "entry invalid" }
        require(outputDir.isNotEmpty() && !outputDir.contains('\u0000')) { "outputDir invalid" }
        require(assetsRoot.isNotEmpty() && !assetsRoot.contains('\u0000')) { "assetsRoot invalid" }
        require(timeoutMs in 1000L..120000L) { "timeoutMs out of contract range" }
        require(argv.size <= MAX_ARGV_ENTRIES) { "argv has too many entries" }
        val argvBytes = argv.sumOf { it.toByteArray(StandardCharsets.UTF_8).size.toLong() }
        require(argvBytes <= MAX_ARGV_BYTES) { "argv exceeds the aggregate byte ceiling" }
        require(argv.none { it.contains('\u0000') }) { "argv must not contain NUL" }
    }

    companion object {
        const val MAX_REQUEST_BYTES = 64 * 1024
        const val MAX_ARGV_ENTRIES = 64
        const val MAX_ARGV_BYTES = 16L * 1024L
        const val PROTOCOL = "qfli-toolchain/1"
        val ACTIONS = setOf("compile", "run", "analyze", "validate", "format", "query", "preview")
    }
}

/** Echoed lease object; exact field order and canonical decimal string longVersionCode. */
internal data class ToolchainSupervisorLease(
    val packageName: String,
    val longVersionCode: String,
    val abi: String,
    val manifestSha256: String,
) {
    init {
        require(isValidLeasePackageName(packageName)) { "invalid packageName grammar" }
        require(Regex("^[1-9][0-9]{0,18}$").matches(longVersionCode) &&
            longVersionCode.toLongOrNull()?.let { it in 1..Long.MAX_VALUE } == true) {
            "longVersionCode must be canonical positive decimal string"
        }
        require(abi in setOf("arm64-v8a", "x86_64")) { "unsupported ABI" }
        require(isSha256(manifestSha256)) { "manifestSha256 must be 64 lowercase hex" }
    }
}

private val SESSION_ID_PATTERN = Regex("^[0-9a-f]{32}$")
private val LEASE_PACKAGE_PATTERN = Regex("^[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)+$")
private const val MAX_PACKAGE_NAME_BYTES = 223
private const val MAX_PATH_BYTES = 4096

internal fun isCanonicalSessionId(value: String): Boolean = SESSION_ID_PATTERN.matches(value)

/**
 * Amendment-5 package grammar: decoded ASCII, 3..223 bytes, at least two
 * segments, each starting with an ASCII letter.
 */
internal fun isValidLeasePackageName(value: String): Boolean {
    if (value.length !in 3..MAX_PACKAGE_NAME_BYTES) return false
    if (value.any { it.code !in 0x00..0x7F }) return false
    return LEASE_PACKAGE_PATTERN.matches(value)
}

/** Generate exactly 16 CSPRNG bytes encoded as 32 lowercase hex characters. */
internal object ToolchainSessionIdGenerator {
    fun fresh(random: SecureRandom = SecureRandom()): String {
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        return bytes.toLowerHex()
    }
}

internal object ToolchainSupervisorRequestWriter {
    /**
     * Serialize the request as one UTF-8 JSON object. The caller must bound and
     * write the bytes with mode 0600; this function rejects oversize first and
     * never truncates.
     */
    fun encode(request: ToolchainSupervisorRequest): ByteArray {
        val out = StringBuilder(512)
        out.append('{')
        appendStringField(out, "protocol", ToolchainSupervisorRequest.PROTOCOL, first = true)
        appendStringField(out, "sessionId", request.sessionId)
        appendStringField(out, "action", request.action)
        appendStringField(out, "language", request.language)
        appendStringField(out, "projectRoot", request.projectRoot)
        appendStringField(out, "entry", request.entry)
        appendStringField(out, "outputDir", request.outputDir)
        appendStringField(out, "assetsRoot", request.assetsRoot)
        out.append(",\"timeoutMs\":").append(request.timeoutMs)
        out.append(",\"stdinPresent\":").append(if (request.stdinPresent) "true" else "false")
        out.append(",\"argv\":[")
        request.argv.forEachIndexed { index, value ->
            if (index > 0) out.append(',')
            appendQuoted(out, value)
        }
        out.append(']')
        out.append(",\"lease\":{")
        appendStringField(out, "packageName", request.lease.packageName, first = true)
        appendStringField(out, "longVersionCode", request.lease.longVersionCode)
        appendStringField(out, "abi", request.lease.abi)
        appendStringField(out, "manifestSha256", request.lease.manifestSha256)
        out.append('}')
        request.optionsJson?.let { options ->
            out.append(",\"options\":").append(options)
        }
        out.append('}')
        val bytes = out.toString().toByteArray(StandardCharsets.UTF_8)
        require(bytes.size <= ToolchainSupervisorRequest.MAX_REQUEST_BYTES) {
            "serialized request exceeds 64 KiB"
        }
        return bytes
    }

    private fun appendStringField(out: StringBuilder, name: String, value: String, first: Boolean = false) {
        if (!first) out.append(',')
        appendQuoted(out, name)
        out.append(':')
        appendQuoted(out, value)
    }

    /** Strict JSON string escaping; rejects unpaired surrogates instead of replacing them. */
    internal fun appendQuoted(out: StringBuilder, value: String) {
        out.append('"')
        var index = 0
        while (index < value.length) {
            val c = value[index]
            when {
                c == '"' -> out.append("\\\"")
                c == '\\' -> out.append("\\\\")
                c == '\n' -> out.append("\\n")
                c == '\r' -> out.append("\\r")
                c == '\t' -> out.append("\\t")
                c == '\b' -> out.append("\\b")
                c == '\u000C' -> out.append("\\f")
                c.code < 0x20 -> out.append(String.format("\\u%04x", c.code))
                c.isHighSurrogate() -> {
                    require(index + 1 < value.length && value[index + 1].isLowSurrogate()) {
                        "unpaired high surrogate in request string"
                    }
                    out.append(c).append(value[index + 1])
                    index++
                }
                c.isLowSurrogate() -> error("unpaired low surrogate in request string")
                else -> out.append(c)
            }
            index++
        }
        out.append('"')
    }
}
