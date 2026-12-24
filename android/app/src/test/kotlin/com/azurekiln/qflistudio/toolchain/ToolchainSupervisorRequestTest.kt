package com.azurekiln.qflistudio.toolchain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

class ToolchainSupervisorRequestTest {
    private val lease = ToolchainSupervisorLease(
        packageName = "com.azurekiln.qfli.go.toolchain",
        longVersionCode = "1",
        abi = "arm64-v8a",
        manifestSha256 = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
    )

    private fun request(
        sessionId: String = "0123456789abcdef0123456789abcdef",
        action: String = "run",
        argv: List<String> = listOf("main.go"),
        timeoutMs: Long = 30000L,
        stdinPresent: Boolean = false,
    ) = ToolchainSupervisorRequest(
        sessionId = sessionId,
        action = action,
        language = "go",
        projectRoot = "/data/user/0/com.azurekiln.qflistudio/toolchain/sessions/abc/project",
        entry = "main.go",
        outputDir = "/data/user/0/com.azurekiln.qflistudio/toolchain/sessions/abc/output",
        assetsRoot = "/data/user/0/com.azurekiln.qflistudio/toolchain/assets",
        timeoutMs = timeoutMs,
        stdinPresent = stdinPresent,
        argv = argv,
        lease = lease,
    )

    @Test
    fun encodesClosedEnvelopeWithExactFieldsAndBooleanStdin() {
        val bytes = ToolchainSupervisorRequestWriter.encode(request(stdinPresent = true))
        val text = String(bytes, StandardCharsets.UTF_8)
        assertTrue(text.startsWith("{\"protocol\":\"qfli-toolchain/1\","))
        assertTrue(text.contains("\"stdinPresent\":true"))
        assertTrue(text.endsWith("}"))
        // Round-trip through the strict event grammar's JSON subset.
        val parsed = MiniJson.parse(text) as? MiniJson.Obj
        assertNotNull(parsed)
        val allowed = setOf(
            "protocol", "sessionId", "action", "language", "projectRoot", "entry", "outputDir",
            "assetsRoot", "timeoutMs", "stdinPresent", "argv", "lease", "options",
        )
        assertTrue(parsed!!.hasOnlyKeys(allowed))
        assertEquals("qfli-toolchain/1", (parsed.get("protocol") as MiniJson.Str).value)
        assertEquals(true, (parsed.get("stdinPresent") as MiniJson.Bool).value)
    }

    @Test
    fun falseStdinSerializesAsLiteralFalseNotInferred() {
        val text = String(ToolchainSupervisorRequestWriter.encode(request(stdinPresent = false)), StandardCharsets.UTF_8)
        assertTrue(text.contains("\"stdinPresent\":false"))
        assertFalse(text.contains("\"stdinPresent\":true"))
    }

    @Test
    fun escapesControlCharactersAndUnicodePreservingQuotes() {
        val out = StringBuilder()
        ToolchainSupervisorRequestWriter.appendQuoted(out, "a\"b\\c\nd\te\u0001\u4e2d")
        assertEquals("\"a\\\"b\\\\c\\nd\\te\\u0001\u4e2d\"", out.toString())
    }

    @Test
    fun rejectsUnpairedSurrogateInsteadOfReplacing() {
        var threw = false
        try {
            ToolchainSupervisorRequestWriter.appendQuoted(StringBuilder(), "\uD83D")
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun rejectsOversizeSerializedRequestInsteadOfTruncating() {
        val large = List(64) { "x".repeat(1024) }
        var threw = false
        try {
            ToolchainSupervisorRequestWriter.encode(request(argv = large))
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun rejectsOutOfContractTimeoutAndArgumentCeilings() {
        for (bad in listOf(999L, 120001L)) {
            var threw = false
            try { request(timeoutMs = bad) } catch (_: IllegalArgumentException) { threw = true }
            assertTrue(threw)
        }
        var threwTooMany = false
        try { request(argv = List(65) { "a" }) } catch (_: IllegalArgumentException) { threwTooMany = true }
        assertTrue(threwTooMany)
    }

    @Test
    fun leaseRequiresCanonicalPackageVersionAndAbi() {
        val invalid = listOf(
            { ToolchainSupervisorLease("android", "1", "arm64-v8a", "a".repeat(64)) },
            { ToolchainSupervisorLease("com..x", "1", "arm64-v8a", "a".repeat(64)) },
            { ToolchainSupervisorLease("x".repeat(224), "1", "arm64-v8a", "a".repeat(64)) },
            { ToolchainSupervisorLease("com.example.toolchain", "0", "arm64-v8a", "a".repeat(64)) },
            { ToolchainSupervisorLease("com.example.toolchain", "01", "arm64-v8a", "a".repeat(64)) },
            { ToolchainSupervisorLease("com.example.toolchain", "1e3", "arm64-v8a", "a".repeat(64)) },
            { ToolchainSupervisorLease("com.example.toolchain", "1", "armeabi-v7a", "a".repeat(64)) },
            { ToolchainSupervisorLease("com.example.toolchain", "1", "arm64-v8a", "A".repeat(64)) },
        )
        for (build in invalid) {
            var threw = false
            try { build() } catch (_: IllegalArgumentException) { threw = true }
            assertTrue(threw)
        }
    }

    @Test
    fun sessionIdGeneratorIs32LowercaseHexAndFresh() {
        val first = ToolchainSessionIdGenerator.fresh()
        val second = ToolchainSessionIdGenerator.fresh()
        assertTrue(isCanonicalSessionId(first))
        assertTrue(isCanonicalSessionId(second))
        assertTrue(first != second)
    }
}
