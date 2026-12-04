package com.azurekiln.qflistudio.toolchain

import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.util.Collections
import java.util.LinkedHashMap

/** Immutable JSON values produced by the syntax-only parser. */
internal sealed class ToolchainStrictJsonValue {
    class ObjectValue internal constructor(members: Map<String, ToolchainStrictJsonValue>) : ToolchainStrictJsonValue() {
        val members: Map<String, ToolchainStrictJsonValue> =
            Collections.unmodifiableMap(LinkedHashMap(members))

        override fun equals(other: Any?): Boolean = other is ObjectValue && members == other.members
        override fun hashCode(): Int = members.hashCode()
        override fun toString(): String = members.toString()
    }

    class ArrayValue internal constructor(values: List<ToolchainStrictJsonValue>) : ToolchainStrictJsonValue() {
        val values: List<ToolchainStrictJsonValue> =
            Collections.unmodifiableList(ArrayList(values))

        override fun equals(other: Any?): Boolean = other is ArrayValue && values == other.values
        override fun hashCode(): Int = values.hashCode()
        override fun toString(): String = values.toString()
    }

    data class StringValue(val value: String) : ToolchainStrictJsonValue()
    data class IntegerValue(val value: Long) : ToolchainStrictJsonValue()
    data class BooleanValue(val value: Boolean) : ToolchainStrictJsonValue()
    object NullValue : ToolchainStrictJsonValue() {
        override fun toString(): String = "null"
    }
}

/** Caller-owned syntax limits. Nodes count values, not object keys; the root has depth one. */
internal data class ToolchainStrictJsonLimits(
    val maxBytes: Int,
    val maxDepth: Int,
    val maxNodes: Int,
    val rejectNul: Boolean,
)

internal sealed class ToolchainStrictJsonParseResult {
    data class Success(val value: ToolchainStrictJsonValue) : ToolchainStrictJsonParseResult()
    data class Failure(val reason: Reason) : ToolchainStrictJsonParseResult()

    enum class Reason {
        LIMITS_INVALID,
        INPUT_TOO_LARGE,
        INVALID_UTF8,
        BOM_NOT_ALLOWED,
        UNEXPECTED_END,
        UNEXPECTED_CHARACTER,
        TRAILING_DATA,
        INVALID_STRING,
        INVALID_ESCAPE,
        INVALID_SURROGATE,
        NUL_DISALLOWED,
        INVALID_INTEGER,
        INTEGER_OVERFLOW,
        DUPLICATE_KEY,
        DEPTH_LIMIT,
        NODE_LIMIT,
    }
}

/**
 * Strict integer-only JSON syntax boundary for installed-manifest bytes.
 *
 * The maximum depth is capped at [MAX_RECURSIVE_DEPTH] because parsing uses bounded recursion.
 * The caller chooses whether decoded U+0000 is accepted.
 * This is not the action-request parser, whose semantic number tokens have separate rules.
 */
internal object ToolchainStrictJson {
    /** Recursive descent uses a hard ceiling to bound call-stack depth. */
    const val MAX_RECURSIVE_DEPTH = 64

    fun parse(
        bytes: ByteArray,
        limits: ToolchainStrictJsonLimits,
    ): ToolchainStrictJsonParseResult {
        if (limits.maxBytes <= 0 || limits.maxDepth !in 1..MAX_RECURSIVE_DEPTH || limits.maxNodes <= 0) {
            return ToolchainStrictJsonParseResult.Failure(
                ToolchainStrictJsonParseResult.Reason.LIMITS_INVALID,
            )
        }
        if (bytes.size > limits.maxBytes) {
            return ToolchainStrictJsonParseResult.Failure(
                ToolchainStrictJsonParseResult.Reason.INPUT_TOO_LARGE,
            )
        }
        // Copy only after checking the caller's input against its byte ceiling.
        val input = bytes.copyOf()
        val text = try {
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(input))
                .toString()
        } catch (_: Exception) {
            return ToolchainStrictJsonParseResult.Failure(
                ToolchainStrictJsonParseResult.Reason.INVALID_UTF8,
            )
        }
        if (text.startsWith("\uFEFF")) {
            return ToolchainStrictJsonParseResult.Failure(
                ToolchainStrictJsonParseResult.Reason.BOM_NOT_ALLOWED,
            )
        }
        return try {
            Parser(text, limits).parse()
        } catch (failure: ParseFailure) {
            ToolchainStrictJsonParseResult.Failure(failure.reason)
        }
    }

    private class Parser(
        private val text: String,
        private val limits: ToolchainStrictJsonLimits,
    ) {
        private var index = 0
        private var nodes = 0

        fun parse(): ToolchainStrictJsonParseResult.Success {
            skipWhitespace()
            if (index == text.length) fail(ToolchainStrictJsonParseResult.Reason.UNEXPECTED_END)
            val value = parseValue(1)
            skipWhitespace()
            if (index != text.length) fail(ToolchainStrictJsonParseResult.Reason.TRAILING_DATA)
            return ToolchainStrictJsonParseResult.Success(value)
        }

        private fun parseValue(depth: Int): ToolchainStrictJsonValue {
            if (depth > limits.maxDepth) fail(ToolchainStrictJsonParseResult.Reason.DEPTH_LIMIT)
            nodes++
            if (nodes > limits.maxNodes) fail(ToolchainStrictJsonParseResult.Reason.NODE_LIMIT)
            if (index == text.length) fail(ToolchainStrictJsonParseResult.Reason.UNEXPECTED_END)
            return when (text[index]) {
                '{' -> parseObject(depth)
                '[' -> parseArray(depth)
                '"' -> ToolchainStrictJsonValue.StringValue(parseString())
                't' -> {
                    consumeLiteral("true")
                    ToolchainStrictJsonValue.BooleanValue(true)
                }
                'f' -> {
                    consumeLiteral("false")
                    ToolchainStrictJsonValue.BooleanValue(false)
                }
                'n' -> {
                    consumeLiteral("null")
                    ToolchainStrictJsonValue.NullValue
                }
                '-', in '0'..'9' -> ToolchainStrictJsonValue.IntegerValue(parseInteger())
                else -> fail(ToolchainStrictJsonParseResult.Reason.UNEXPECTED_CHARACTER)
            }
        }

        private fun parseObject(depth: Int): ToolchainStrictJsonValue.ObjectValue {
            index++
            skipWhitespace()
            val values = LinkedHashMap<String, ToolchainStrictJsonValue>()
            if (consumeIf('}')) return ToolchainStrictJsonValue.ObjectValue(values)
            while (true) {
                if (index == text.length) fail(ToolchainStrictJsonParseResult.Reason.UNEXPECTED_END)
                if (text[index] != '"') fail(ToolchainStrictJsonParseResult.Reason.UNEXPECTED_CHARACTER)
                val key = parseString()
                if (values.containsKey(key)) fail(ToolchainStrictJsonParseResult.Reason.DUPLICATE_KEY)
                skipWhitespace()
                requireCharacter(':')
                skipWhitespace()
                values[key] = parseValue(depth + 1)
                skipWhitespace()
                when {
                    consumeIf('}') -> return ToolchainStrictJsonValue.ObjectValue(values)
                    consumeIf(',') -> {
                        skipWhitespace()
                        if (index == text.length || text[index] != '"') {
                            fail(ToolchainStrictJsonParseResult.Reason.UNEXPECTED_CHARACTER)
                        }
                    }
                    else -> fail(ToolchainStrictJsonParseResult.Reason.UNEXPECTED_CHARACTER)
                }
            }
        }

        private fun parseArray(depth: Int): ToolchainStrictJsonValue.ArrayValue {
            index++
            skipWhitespace()
            val values = ArrayList<ToolchainStrictJsonValue>()
            if (consumeIf(']')) return ToolchainStrictJsonValue.ArrayValue(values)
            while (true) {
                values.add(parseValue(depth + 1))
                skipWhitespace()
                when {
                    consumeIf(']') -> return ToolchainStrictJsonValue.ArrayValue(values)
                    consumeIf(',') -> {
                        skipWhitespace()
                        if (index == text.length || text[index] == ']') {
                            fail(ToolchainStrictJsonParseResult.Reason.UNEXPECTED_CHARACTER)
                        }
                    }
                    else -> fail(ToolchainStrictJsonParseResult.Reason.UNEXPECTED_CHARACTER)
                }
            }
        }

        private fun parseString(): String {
            requireCharacter('"')
            val result = StringBuilder()
            var pendingHighSurrogate: Char? = null
            while (index < text.length) {
                val character = text[index++]
                when {
                    character == '"' -> {
                        if (pendingHighSurrogate != null) {
                            fail(ToolchainStrictJsonParseResult.Reason.INVALID_SURROGATE)
                        }
                        return result.toString()
                    }
                    character == '\\' -> {
                        if (index == text.length) fail(ToolchainStrictJsonParseResult.Reason.UNEXPECTED_END)
                        val escaped = text[index++]
                        val codeUnit = when (escaped) {
                            '"' -> '"'.code
                            '\\' -> '\\'.code
                            '/' -> '/'.code
                            'b' -> '\b'.code
                            'f' -> '\u000C'.code
                            'n' -> '\n'.code
                            'r' -> '\r'.code
                            't' -> '\t'.code
                            'u' -> parseUnicodeEscape()
                            else -> fail(ToolchainStrictJsonParseResult.Reason.INVALID_ESCAPE)
                        }
                        pendingHighSurrogate = appendCodeUnit(result, pendingHighSurrogate, codeUnit)
                    }
                    character.code < 0x20 -> fail(ToolchainStrictJsonParseResult.Reason.INVALID_STRING)
                    else -> pendingHighSurrogate = appendCodeUnit(
                        result,
                        pendingHighSurrogate,
                        character.code,
                    )
                }
            }
            fail(ToolchainStrictJsonParseResult.Reason.UNEXPECTED_END)
        }

        private fun appendCodeUnit(
            result: StringBuilder,
            pendingHighSurrogate: Char?,
            codeUnit: Int,
        ): Char? {
            if (codeUnit == 0 && limits.rejectNul) {
                fail(ToolchainStrictJsonParseResult.Reason.NUL_DISALLOWED)
            }
            val character = codeUnit.toChar()
            if (pendingHighSurrogate != null) {
                if (!character.isLowSurrogate()) {
                    fail(ToolchainStrictJsonParseResult.Reason.INVALID_SURROGATE)
                }
                result.append(pendingHighSurrogate)
                result.append(character)
                return null
            }
            if (character.isHighSurrogate()) return character
            if (character.isLowSurrogate()) {
                fail(ToolchainStrictJsonParseResult.Reason.INVALID_SURROGATE)
            }
            result.append(character)
            return null
        }

        private fun parseUnicodeEscape(): Int {
            if (text.length - index < 4) fail(ToolchainStrictJsonParseResult.Reason.UNEXPECTED_END)
            var value = 0
            repeat(4) {
                val character = text[index++]
                val digit = when (character) {
                    in '0'..'9' -> character.code - '0'.code
                    in 'a'..'f' -> character.code - 'a'.code + 10
                    in 'A'..'F' -> character.code - 'A'.code + 10
                    else -> fail(ToolchainStrictJsonParseResult.Reason.INVALID_ESCAPE)
                }
                value = (value shl 4) or digit
            }
            return value
        }

        private fun parseInteger(): Long {
            val start = index
            val negative = consumeIf('-')
            if (index == text.length || text[index] !in '0'..'9') {
                fail(ToolchainStrictJsonParseResult.Reason.INVALID_INTEGER)
            }
            if (text[index] == '0') {
                index++
                if (negative) fail(ToolchainStrictJsonParseResult.Reason.INVALID_INTEGER)
                if (index < text.length && text[index].isDigit()) {
                    fail(ToolchainStrictJsonParseResult.Reason.INVALID_INTEGER)
                }
            } else {
                while (index < text.length && text[index] in '0'..'9') index++
            }
            if (index < text.length && (text[index] == '.' || text[index] == 'e' || text[index] == 'E')) {
                fail(ToolchainStrictJsonParseResult.Reason.INVALID_INTEGER)
            }
            val token = text.substring(start, index)
            return try {
                token.toLong()
            } catch (_: NumberFormatException) {
                fail(ToolchainStrictJsonParseResult.Reason.INTEGER_OVERFLOW)
            }
        }

        private fun consumeLiteral(literal: String) {
            if (!text.regionMatches(index, literal, 0, literal.length)) {
                fail(ToolchainStrictJsonParseResult.Reason.UNEXPECTED_CHARACTER)
            }
            index += literal.length
        }

        private fun skipWhitespace() {
            while (index < text.length) {
                when (text[index]) {
                    ' ', '\t', '\r', '\n' -> index++
                    else -> return
                }
            }
        }

        private fun requireCharacter(expected: Char) {
            if (index == text.length) fail(ToolchainStrictJsonParseResult.Reason.UNEXPECTED_END)
            if (text[index] != expected) fail(ToolchainStrictJsonParseResult.Reason.UNEXPECTED_CHARACTER)
            index++
        }

        private fun consumeIf(expected: Char): Boolean {
            if (index < text.length && text[index] == expected) {
                index++
                return true
            }
            return false
        }
    }

    private class ParseFailure(val reason: ToolchainStrictJsonParseResult.Reason) : Exception()

    private fun fail(reason: ToolchainStrictJsonParseResult.Reason): Nothing = throw ParseFailure(reason)
}
