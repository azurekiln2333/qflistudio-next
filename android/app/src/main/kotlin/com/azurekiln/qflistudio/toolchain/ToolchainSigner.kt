package com.azurekiln.qflistudio.toolchain

import java.security.MessageDigest
import java.util.Collections
import java.util.Locale

/** Current-certificate identities only; signing history is deliberately not an input. */
internal object ToolchainSigner {
    fun signerDigests(signatures: Array<out ByteArray>?): List<String>? {
        if (signatures.isNullOrEmpty()) return null
        val digests = signatures.map { certificate ->
            if (certificate.isEmpty()) return null
            MessageDigest.getInstance("SHA-256").digest(certificate).toLowerHex()
        }
        return normalizedCurrentSignerSet(digests)
    }

    fun matchesCurrentSignerSet(
        expectedCurrentSignerSha256: List<String>?,
        actualCurrentSignerSha256: List<String>?,
    ): Boolean {
        val expected = normalizedCurrentSignerSet(expectedCurrentSignerSha256) ?: return false
        val actual = normalizedCurrentSignerSet(actualCurrentSignerSha256) ?: return false
        return expected == actual
    }

    /** Sort and detach the set, rejecting duplicates even when hex casing differs. */
    fun normalizedCurrentSignerSet(digests: List<String>?): List<String>? {
        if (digests.isNullOrEmpty()) return null
        if (digests.any { !isSha256(it) }) return null
        val normalized = digests.map { it.lowercase(Locale.ROOT) }
        if (normalized.distinct().size != normalized.size) return null
        return Collections.unmodifiableList(normalized.sorted())
    }
}

internal fun ByteArray.toLowerHex(): String = buildString(size * 2) {
    for (byte in this@toLowerHex) {
        val value = byte.toInt() and 0xff
        append(HEX_DIGITS[value ushr 4])
        append(HEX_DIGITS[value and 0x0f])
    }
}

private const val HEX_DIGITS = "0123456789abcdef"
