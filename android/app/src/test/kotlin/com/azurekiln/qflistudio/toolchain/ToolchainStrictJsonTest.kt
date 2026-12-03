package com.azurekiln.qflistudio.toolchain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

class ToolchainStrictJsonTest {
    @Test
    fun parsesTypedImmutableObjectsArraysAndScalars() {
        val parsed = success(
            """{"name":"λ😀","items":[true,false,null,-1,0,9223372036854775807],"empty":{}}""",
        ) as ToolchainStrictJsonValue.ObjectValue

        assertEquals("λ😀", (parsed.members.getValue("name") as ToolchainStrictJsonValue.StringValue).value)
        val items = parsed.members.getValue("items") as ToolchainStrictJsonValue.ArrayValue
        assertEquals(
            listOf(
                ToolchainStrictJsonValue.BooleanValue(true),
                ToolchainStrictJsonValue.BooleanValue(false),
                ToolchainStrictJsonValue.NullValue,
                ToolchainStrictJsonValue.IntegerValue(-1),
                ToolchainStrictJsonValue.IntegerValue(0),
                ToolchainStrictJsonValue.IntegerValue(Long.MAX_VALUE),
            ),
            items.values,
        )
        assertTrue((parsed.members.getValue("empty") as ToolchainStrictJsonValue.ObjectValue).members.isEmpty())
        assertThrows(UnsupportedOperationException::class.java) {
            @Suppress("UNCHECKED_CAST")
            (parsed.members as MutableMap<String, ToolchainStrictJsonValue>)["new"] = ToolchainStrictJsonValue.NullValue
        }
        assertThrows(UnsupportedOperationException::class.java) {
            @Suppress("UNCHECKED_CAST")
            (items.values as MutableList<ToolchainStrictJsonValue>).add(ToolchainStrictJsonValue.NullValue)
        }
    }

    @Test
    fun parsedTreeDoesNotRetainTheCallerByteArray() {
        val input = "{\"value\":\"before\"}".toByteArray(StandardCharsets.UTF_8)
        val parsed = (ToolchainStrictJson.parse(input, limits()) as ToolchainStrictJsonParseResult.Success).value
        input.fill('x'.code.toByte())
        val value = (parsed as ToolchainStrictJsonValue.ObjectValue).members.getValue("value")
        assertEquals("before", (value as ToolchainStrictJsonValue.StringValue).value)
    }

    @Test
    fun valueContainersDetachTheirConstructorInputs() {
        val elements = mutableListOf<ToolchainStrictJsonValue>(ToolchainStrictJsonValue.IntegerValue(7))
        val array = ToolchainStrictJsonValue.ArrayValue(elements)
        val members = mutableMapOf<String, ToolchainStrictJsonValue>("array" to array)
        val objectValue = ToolchainStrictJsonValue.ObjectValue(members)
        elements.clear()
        members.clear()

        assertEquals(setOf("array"), objectValue.members.keys)
        assertEquals(listOf(ToolchainStrictJsonValue.IntegerValue(7)), array.values)
    }

    @Test
    fun acceptsScalarAndPairedEscapedSurrogates() {
        val parsed = success("""["\u0061","\uD83D\uDE00","\u002f","\u005c","\u0022","\u0008"]""")
            as ToolchainStrictJsonValue.ArrayValue
        assertEquals(
            listOf("a", "😀", "/", "\\", "\"", "\b"),
            parsed.values.map { (it as ToolchainStrictJsonValue.StringValue).value },
        )
    }

    @Test
    fun rejectsDuplicateDecodedKeysAtEveryObjectDepth() {
        assertReason("{\"a\":1,\"a\":2}", ToolchainStrictJsonParseResult.Reason.DUPLICATE_KEY)
        assertReason("{\"a\":1,\"\\u0061\":2}", ToolchainStrictJsonParseResult.Reason.DUPLICATE_KEY)
        assertReason("{\"outer\":{\"x\":0,\"\\u0078\":1}}", ToolchainStrictJsonParseResult.Reason.DUPLICATE_KEY)
        assertReason("{\"😀\":1,\"\\uD83D\\uDE00\":2}", ToolchainStrictJsonParseResult.Reason.DUPLICATE_KEY)
    }

    @Test
    fun enforcesExactIntegerLexicalGrammarAndLongBounds() {
        for (token in listOf("1.0", "1e0", "1E+0", "01", "-0", "-01", "--1")) {
            assertReason(token, ToolchainStrictJsonParseResult.Reason.INVALID_INTEGER)
        }
        assertReason("+1", ToolchainStrictJsonParseResult.Reason.UNEXPECTED_CHARACTER)
        assertReason("9223372036854775808", ToolchainStrictJsonParseResult.Reason.INTEGER_OVERFLOW)
        assertReason("-9223372036854775809", ToolchainStrictJsonParseResult.Reason.INTEGER_OVERFLOW)
        assertEquals(Long.MIN_VALUE,
            (success("-9223372036854775808") as ToolchainStrictJsonValue.IntegerValue).value)
        assertEquals(Long.MAX_VALUE,
            (success("9223372036854775807") as ToolchainStrictJsonValue.IntegerValue).value)
    }

    @Test
    fun enforcesCallerSelectedNulPolicyForValuesAndKeys() {
        val accepted = ToolchainStrictJson.parse(
            "{\"nul\":\"\\u0000\"}".toByteArray(StandardCharsets.UTF_8),
            limits(rejectNul = false),
        )
        assertTrue(accepted is ToolchainStrictJsonParseResult.Success)
        val value = ((accepted as ToolchainStrictJsonParseResult.Success).value as ToolchainStrictJsonValue.ObjectValue)
            .members.getValue("nul") as ToolchainStrictJsonValue.StringValue
        assertEquals("\u0000", value.value)
        val key = ToolchainStrictJson.parse(
            "{\"\\u0000\":1}".toByteArray(StandardCharsets.UTF_8),
            limits(rejectNul = false),
        ) as ToolchainStrictJsonParseResult.Success
        assertEquals(setOf("\u0000"), (key.value as ToolchainStrictJsonValue.ObjectValue).members.keys)
        assertReason(
            "{\"nul\":\"\\u0000\"}",
            ToolchainStrictJsonParseResult.Reason.NUL_DISALLOWED,
        )
        assertReason(
            "{\"\\u0000\":1}",
            ToolchainStrictJsonParseResult.Reason.NUL_DISALLOWED,
        )
    }

    @Test
    fun rejectsInvalidSurrogateEscapesAndUnescapedControls() {
        for (json in listOf("\"\\uD800\"", "\"\\uDC00\"", "\"\\uD800x\"", "\"\\uDE00\\uD83D\"")) {
            assertReason(json, ToolchainStrictJsonParseResult.Reason.INVALID_SURROGATE)
        }
        assertReason("\"line\nfeed\"", ToolchainStrictJsonParseResult.Reason.INVALID_STRING)
        assertReason("\"\\x\"", ToolchainStrictJsonParseResult.Reason.INVALID_ESCAPE)
        assertReason("\"\\u12xz\"", ToolchainStrictJsonParseResult.Reason.INVALID_ESCAPE)
    }

    @Test
    fun rejectsMalformedUtf8BomAndTrailingData() {
        for (invalid in listOf(
                intArrayOf(0x80),
                intArrayOf(0xc0, 0x80),
                intArrayOf(0xc2),
                intArrayOf(0xe2, 0x28, 0xa1),
                intArrayOf(0xed, 0xa0, 0x80),
                intArrayOf(0xf0, 0x80, 0x80, 0x80),
                intArrayOf(0xf4, 0x90, 0x80, 0x80),
            )
        ) {
            val quoted = byteArrayOf(0x22) + invalid.map { it.toByte() }.toByteArray() + byteArrayOf(0x22)
            assertEquals(ToolchainStrictJsonParseResult.Reason.INVALID_UTF8, failure(quoted).reason)
        }
        assertReason("\uFEFF{}", ToolchainStrictJsonParseResult.Reason.BOM_NOT_ALLOWED)
        assertReason("{}{}", ToolchainStrictJsonParseResult.Reason.TRAILING_DATA)
        assertReason("{} true", ToolchainStrictJsonParseResult.Reason.TRAILING_DATA)
    }

    @Test
    fun enforcesByteDepthNodeAndLimitConfigurationBoundaries() {
        val exactBytes = "[\"é\"]".toByteArray(StandardCharsets.UTF_8)
        assertTrue(ToolchainStrictJson.parse(exactBytes, limits(maxBytes = exactBytes.size)) is ToolchainStrictJsonParseResult.Success)
        assertEquals(
            ToolchainStrictJsonParseResult.Reason.INPUT_TOO_LARGE,
            failure(exactBytes, limits(maxBytes = exactBytes.size - 1)).reason,
        )
        assertEquals(
            ToolchainStrictJsonParseResult.Reason.DEPTH_LIMIT,
            failure("[[0]]", limits(maxDepth = 2)).reason,
        )
        assertTrue(ToolchainStrictJson.parse("[[0]]".toByteArray(), limits(maxDepth = 3)) is ToolchainStrictJsonParseResult.Success)
        assertEquals(
            ToolchainStrictJsonParseResult.Reason.NODE_LIMIT,
            failure("{\"a\":0}", limits(maxNodes = 1)).reason,
        )
        assertTrue(ToolchainStrictJson.parse("{\"a\":0}".toByteArray(), limits(maxNodes = 2)) is ToolchainStrictJsonParseResult.Success)
        assertTrue(ToolchainStrictJson.parse("{}".toByteArray(), limits(maxDepth = 1, maxNodes = 1)) is ToolchainStrictJsonParseResult.Success)
        assertTrue(ToolchainStrictJson.parse("[0]".toByteArray(), limits(maxNodes = 2)) is ToolchainStrictJsonParseResult.Success)
        assertEquals(
            ToolchainStrictJsonParseResult.Reason.NODE_LIMIT,
            failure("[0]", limits(maxNodes = 1)).reason,
        )
        assertEquals(
            ToolchainStrictJsonParseResult.Reason.DEPTH_LIMIT,
            failure(
                "[".repeat(ToolchainStrictJson.MAX_RECURSIVE_DEPTH) + "0" + "]".repeat(
                    ToolchainStrictJson.MAX_RECURSIVE_DEPTH,
                ),
                limits(maxDepth = ToolchainStrictJson.MAX_RECURSIVE_DEPTH),
            ).reason,
        )
        assertTrue(
            ToolchainStrictJson.parse(
                ("[".repeat(ToolchainStrictJson.MAX_RECURSIVE_DEPTH - 1) + "0" + "]".repeat(
                    ToolchainStrictJson.MAX_RECURSIVE_DEPTH - 1,
                )).toByteArray(),
                limits(maxDepth = ToolchainStrictJson.MAX_RECURSIVE_DEPTH),
            ) is ToolchainStrictJsonParseResult.Success,
        )
        for (invalid in listOf(
                limits(maxBytes = 0),
                limits(maxBytes = -1),
                limits(maxDepth = 0),
                limits(maxDepth = -1),
                limits(maxDepth = ToolchainStrictJson.MAX_RECURSIVE_DEPTH + 1),
                limits(maxNodes = 0),
                limits(maxNodes = -1),
            )
        ) {
            assertEquals(
                ToolchainStrictJsonParseResult.Reason.LIMITS_INVALID,
                failure("null", invalid).reason,
            )
        }
    }

    @Test
    fun requiresOneCompleteJsonValueAndRejectsNonJsonNumberExtensions() {
        assertReason("", ToolchainStrictJsonParseResult.Reason.UNEXPECTED_END)
        assertReason(" ", ToolchainStrictJsonParseResult.Reason.UNEXPECTED_END)
        assertReason("NaN", ToolchainStrictJsonParseResult.Reason.UNEXPECTED_CHARACTER)
        assertReason("Infinity", ToolchainStrictJsonParseResult.Reason.UNEXPECTED_CHARACTER)
        assertReason("1.", ToolchainStrictJsonParseResult.Reason.INVALID_INTEGER)
        assertReason("1e", ToolchainStrictJsonParseResult.Reason.INVALID_INTEGER)
        assertReason("[1,]", ToolchainStrictJsonParseResult.Reason.UNEXPECTED_CHARACTER)
        assertReason("{\"x\":1,}", ToolchainStrictJsonParseResult.Reason.UNEXPECTED_CHARACTER)
    }

    private fun success(json: String): ToolchainStrictJsonValue {
        val result = ToolchainStrictJson.parse(json.toByteArray(StandardCharsets.UTF_8), limits())
        assertTrue("Expected strict JSON parse success, got $result", result is ToolchainStrictJsonParseResult.Success)
        return (result as ToolchainStrictJsonParseResult.Success).value
    }

    private fun assertReason(json: String, expected: ToolchainStrictJsonParseResult.Reason) {
        assertEquals(expected, failure(json.toByteArray(StandardCharsets.UTF_8)).reason)
    }

    private fun failure(
        json: String,
        limits: ToolchainStrictJsonLimits = limits(),
    ): ToolchainStrictJsonParseResult.Failure = failure(json.toByteArray(StandardCharsets.UTF_8), limits)

    private fun failure(
        bytes: ByteArray,
        limits: ToolchainStrictJsonLimits = limits(),
    ): ToolchainStrictJsonParseResult.Failure {
        val result = ToolchainStrictJson.parse(bytes, limits)
        assertFalse("Expected strict JSON parse failure, got $result", result is ToolchainStrictJsonParseResult.Success)
        return result as ToolchainStrictJsonParseResult.Failure
    }

    private fun limits(
        maxBytes: Int = 4096,
        maxDepth: Int = 16,
        maxNodes: Int = 512,
        rejectNul: Boolean = true,
    ) = ToolchainStrictJsonLimits(maxBytes, maxDepth, maxNodes, rejectNul)
}
