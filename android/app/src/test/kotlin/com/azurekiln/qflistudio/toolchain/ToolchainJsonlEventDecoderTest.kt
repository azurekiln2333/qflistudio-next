package com.azurekiln.qflistudio.toolchain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

class ToolchainJsonlEventDecoderTest {
    private val session = "0123456789abcdef0123456789abcdef"
    private val lease = ToolchainSupervisorLease(
        packageName = "com.azurekiln.qfli.go.toolchain",
        longVersionCode = "1",
        abi = "arm64-v8a",
        manifestSha256 = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
    )
    private val leaseJson =
        "{\"packageName\":\"com.azurekiln.qfli.go.toolchain\",\"longVersionCode\":\"1\",\"abi\":\"arm64-v8a\"," +
            "\"manifestSha256\":\"0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef\"}"

    private fun frame(seq: Long, event: String, extra: String = ""): ByteArray =
        ("{\"protocol\":\"qfli-toolchain/1\",\"sessionId\":\"$session\",\"seq\":$seq,\"event\":\"$event\"$extra}\n")
            .toByteArray(StandardCharsets.UTF_8)

    private fun accepted(seq: Long = 1L) = frame(seq, "accepted", ",\"lease\":$leaseJson")

    private fun decodeAll(vararg chunks: ByteArray): List<ToolchainEventDecodeResult> {
        val decoder = ToolchainJsonlEventDecoder(session, lease)
        val results = ArrayList<ToolchainEventDecodeResult>()
        for (chunk in chunks) results += decoder.feed(chunk)
        return results
    }

    @Test
    fun acceptsAcceptedThenTextThenDoneWithStrictSequence() {
        val results = decodeAll(
            accepted(),
            frame(2, "stdout", ",\"text\":\"hello\\nworld\""),
            frame(3, "stderr", ",\"text\":\"warn\""),
            frame(4, "done", ",\"exitCode\":0,\"outputTruncated\":false"),
        )
        assertEquals(4, results.size)
        assertTrue(results[0] is ToolchainEventDecodeResult.Event && results[0].event is ToolchainDriverEvent.Accepted)
        val stdout = (results[1] as ToolchainEventDecodeResult.Event).event as ToolchainDriverEvent.Text
        assertEquals(ToolchainDriverEvent.Text.Kind.STDOUT, stdout.kind)
        assertEquals("hello\nworld", stdout.text)
        val done = (results[3] as ToolchainEventDecodeResult.Event).event as ToolchainDriverEvent.Done
        assertEquals(0, done.exitCode)
    }

    @Test
    fun splitsFramesAcrossChunksIncludingUtf8Boundary() {
        // Re-encode to get real UTF-8 bytes for the multi-byte text.
        val full = accepted() + frame(2, "stdout", ",\"text\":\"\u4e2d\u6587\"")
        val decoder = ToolchainJsonlEventDecoder(session, lease)
        val events = ArrayList<ToolchainDriverEvent>()
        for (index in full.indices) {
            for (r in decoder.feed(byteArrayOf(full[index]))) {
                if (r is ToolchainEventDecodeResult.Event) events += r.event
                else throw AssertionError("unexpected failure at byte $index: $r")
            }
        }
        assertEquals(2, events.size)
        assertEquals("\u4e2d\u6587", (events[1] as ToolchainDriverEvent.Text).text)
    }

    @Test
    fun rejectsWrongLeaseInAcceptedAsProtocolError() {
        val wrong = frame(1, "accepted", ",\"lease\":${leaseJson.replace("go.toolchain", "rust.toolchain")}")
        val results = decodeAll(wrong)
        val failure = results.single() as ToolchainEventDecodeResult.Failure
        assertEquals(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, failure.reason)
    }

    @Test
    fun rejectsOutOfSequenceAndPostTerminalFrames() {
        val gap = decodeAll(accepted(), frame(3, "done", ",\"exitCode\":0,\"outputTruncated\":false"))
        assertTrue(gap.last() is ToolchainEventDecodeResult.Failure)
        val post = decodeAll(
            accepted(),
            frame(2, "done", ",\"exitCode\":0,\"outputTruncated\":false"),
            frame(3, "stdout", ",\"text\":\"late\""),
        )
        assertTrue(post.last() is ToolchainEventDecodeResult.Failure)
    }

    @Test
    fun eofWithoutTerminalIsAProtocolFailure() {
        val decoder = ToolchainJsonlEventDecoder(session, lease)
        decoder.feed(accepted())
        val failure = decoder.finish()
        assertNotNull(failure)
        assertEquals(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR, failure!!.reason)
    }

    @Test
    fun trailingPartialFrameIsRejected() {
        val decoder = ToolchainJsonlEventDecoder(session, lease)
        decoder.feed(accepted())
        decoder.feed(frame(2, "done", ",\"exitCode\":0,\"outputTruncated\":false").copyOfRange(0, 10))
        val failure = decoder.finish()
        assertNotNull(failure)
    }

    @Test
    fun rejectsInvalidUtf8DuplicateKeysUnknownEventAndUnknownFields() {
        val badUtf8 = accepted() + byteArrayOf(0xFF.toByte(), 0x0A)
        assertTrue((decodeAll(badUtf8).last() as ToolchainEventDecodeResult.Failure).reason ==
            ToolchainEventDecodeResult.Failure.Reason.INVALID_UTF8)
        val duplicate = ("{\"protocol\":\"qfli-toolchain/1\",\"protocol\":\"qfli-toolchain/1\",\"sessionId\":\"$session\"," +
            "\"seq\":1,\"event\":\"accepted\",\"lease\":$leaseJson}\n").toByteArray(StandardCharsets.UTF_8)
        assertEquals(ToolchainEventDecodeResult.Failure.Reason.INVALID_JSON,
            (decodeAll(duplicate).single() as ToolchainEventDecodeResult.Failure).reason)
        assertEquals(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR,
            (decodeAll(accepted(), frame(2, "progress", ",\"text\":\"x\"")).last() as ToolchainEventDecodeResult.Failure).reason)
        assertEquals(ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR,
            (decodeAll(accepted(), frame(2, "stdout", ",\"text\":\"x\",\"extra\":1")).last() as ToolchainEventDecodeResult.Failure).reason)
    }

    @Test
    fun integerFieldsRejectFractionAndExponentTokens() {
        val fraction = accepted() + ("{\"protocol\":\"qfli-toolchain/1\",\"sessionId\":\"$session\",\"seq\":2," +
            "\"event\":\"done\",\"exitCode\":0.0,\"outputTruncated\":false}\n").toByteArray(StandardCharsets.UTF_8)
        assertTrue((decodeAll(fraction).last() as ToolchainEventDecodeResult.Failure).reason ==
            ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR)
        val exponent = accepted() + frame(2, "done", ",\"exitCode\":0,\"outputTruncated\":false").let {
            String(it, StandardCharsets.UTF_8).replace("\"exitCode\":0", "\"exitCode\":1e0").toByteArray(StandardCharsets.UTF_8)
        }
        assertTrue((decodeAll(exponent).last() as ToolchainEventDecodeResult.Failure).reason ==
            ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR)
    }

    @Test
    fun frameAboveCeilingFailsWithOutputLimitBeforeBufferingMore() {
        val decoder = ToolchainJsonlEventDecoder(session, lease, ToolchainJsonlEventLimits(maxFrameBytes = 64))
        val results = decoder.feed(accepted())
        assertTrue(results.single() is ToolchainEventDecodeResult.Failure)
        assertEquals(ToolchainEventDecodeResult.Failure.Reason.OUTPUT_LIMIT,
            (results.single() as ToolchainEventDecodeResult.Failure).reason)
    }

    @Test
    fun eventCountAboveLimitFailsWithOutputLimit() {
        val decoder = ToolchainJsonlEventDecoder(session, lease, ToolchainJsonlEventLimits(maxEvents = 2))
        decoder.feed(accepted())
        decoder.feed(frame(2, "stdout", ",\"text\":\"a\""))
        val third = decoder.feed(frame(3, "stdout", ",\"text\":\"b\""))
        assertTrue((third.single() as ToolchainEventDecodeResult.Failure).reason ==
            ToolchainEventDecodeResult.Failure.Reason.OUTPUT_LIMIT)
    }

    @Test
    fun serializedTransportCeilingStopsFurtherFrames() {
        val decoder = ToolchainJsonlEventDecoder(
            session, lease, ToolchainJsonlEventLimits(maxSerializedBytes = 200L),
        )
        decoder.feed(accepted())
        val next = decoder.feed(frame(2, "stdout", ",\"text\":\"${"a".repeat(120)}\""))
        assertTrue(next.single() is ToolchainEventDecodeResult.Failure)
    }

    @Test
    fun textRetentionKeepsUnicodeBoundaryPrefixMarksTruncationAndContinues() {
        val decoder = ToolchainJsonlEventDecoder(
            session, lease, ToolchainJsonlEventLimits(maxRetainedTextBytes = 5),
        )
        decoder.feed(accepted())
        // Each "中" is 3 UTF-8 bytes; 5 retained bytes fit only one character (3 bytes).
        val first = decoder.feed(frame(2, "stdout", ",\"text\":\"\u4e2d\u4e2d\""))
        val event = (first.single() as ToolchainEventDecodeResult.Event).event as ToolchainDriverEvent.Text
        assertEquals("\u4e2d", event.text)
        assertTrue(decoder.truncated)
        assertEquals(3, decoder.retainedTextByteCount)
        // Further text is dropped but frames continue to be accepted.
        val second = decoder.feed(frame(3, "stderr", ",\"text\":\"\u4e2d\""))
        val secondEvent = (second.single() as ToolchainEventDecodeResult.Event).event as ToolchainDriverEvent.Text
        assertEquals("", secondEvent.text)
        // Terminal frames are never dropped.
        val terminal = decoder.feed(frame(4, "done", ",\"exitCode\":0,\"outputTruncated\":true"))
        assertTrue((terminal.single() as ToolchainEventDecodeResult.Event).event is ToolchainDriverEvent.Done)
        assertNull(decoder.finish())
    }

    @Test
    fun errorEventRequiresKnownCodeAndNonzeroExitInRange() {
        val good = decodeAll(accepted(), frame(2, "error", ",\"code\":\"busy\",\"text\":\"busy\",\"exitCode\":2,\"outputTruncated\":false"))
        assertTrue((good.last() as ToolchainEventDecodeResult.Event).event is ToolchainDriverEvent.Error)
        val zeroExit = decodeAll(accepted(), frame(2, "error", ",\"code\":\"busy\",\"text\":\"\",\"exitCode\":0,\"outputTruncated\":false"))
        assertTrue(zeroExit.last() is ToolchainEventDecodeResult.Failure)
        val unknownCode = decodeAll(accepted(), frame(2, "error", ",\"code\":\"nope\",\"text\":\"\",\"exitCode\":1,\"outputTruncated\":false"))
        assertTrue(unknownCode.last() is ToolchainEventDecodeResult.Failure)
    }

    @Test
    fun doneExitCodeMustBeIntegerInRange() {
        val tooLarge = decodeAll(accepted(), frame(2, "done", ",\"exitCode\":256,\"outputTruncated\":false"))
        assertTrue(tooLarge.last() is ToolchainEventDecodeResult.Failure)
        val negative = decodeAll(accepted(), frame(2, "done", ",\"exitCode\":-1,\"outputTruncated\":false"))
        assertTrue(negative.last() is ToolchainEventDecodeResult.Failure)
        val nonBoolean = decodeAll(accepted(), frame(2, "done", ",\"exitCode\":0,\"outputTruncated\":\"false\""))
        assertTrue(nonBoolean.last() is ToolchainEventDecodeResult.Failure)
    }

    @Test
    fun previewReadyIsAcceptedAtMostOnceBeforeTerminal() {
        val preview = ",\"preview\":{\"presentation\":\"caller\"}"
        val results = decodeAll(
            accepted(),
            frame(2, "preview-ready", preview),
            frame(3, "done", ",\"exitCode\":0,\"outputTruncated\":false"),
        )
        assertTrue((results[1] as ToolchainEventDecodeResult.Event).event is ToolchainDriverEvent.PreviewReady)
        assertFalse(decoderFinishedWithFailure(results))
    }

    @Test
    fun acceptedMustBeFirstEvent() {
        val results = decodeAll(frame(1, "stdout", ",\"text\":\"early\""))
        assertTrue((results.single() as ToolchainEventDecodeResult.Failure).reason ==
            ToolchainEventDecodeResult.Failure.Reason.PROTOCOL_ERROR)
    }

    private fun decoderFinishedWithFailure(results: List<ToolchainEventDecodeResult>): Boolean =
        results.any { it is ToolchainEventDecodeResult.Failure }
}
