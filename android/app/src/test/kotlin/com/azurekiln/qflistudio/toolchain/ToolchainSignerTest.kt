package com.azurekiln.qflistudio.toolchain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest
import java.util.Locale

class ToolchainSignerTest {
    private val first = "a1".repeat(32)
    private val second = "b2".repeat(32)

    @Test
    fun comparesTheEntireCurrentSetRegardlessOfOrderOrHexCase() {
        assertTrue(ToolchainSigner.matchesCurrentSignerSet(
            listOf(first, second), listOf(second.uppercase(Locale.ROOT), first),
        ))
        assertEquals(listOf(first, second), ToolchainSigner.normalizedCurrentSignerSet(
            listOf(second.uppercase(Locale.ROOT), first),
        ))
    }

    @Test
    fun rejectsMissingEmptyAndMalformedSigningInformation() {
        val invalid = listOf<List<String>?>(null, emptyList(), listOf(""), listOf("a".repeat(63)),
            listOf("g".repeat(64)), listOf(" $first"))
        for (signers in invalid) {
            assertNull(ToolchainSigner.normalizedCurrentSignerSet(signers))
            assertFalse(ToolchainSigner.matchesCurrentSignerSet(listOf(first), signers))
            assertFalse(ToolchainSigner.matchesCurrentSignerSet(signers, listOf(first)))
        }
    }

    @Test
    fun rejectsDuplicateSignersAfterCaseNormalization() {
        assertNull(ToolchainSigner.normalizedCurrentSignerSet(listOf(first, first)))
        assertNull(ToolchainSigner.normalizedCurrentSignerSet(listOf(first, first.uppercase(Locale.ROOT))))
        assertFalse(ToolchainSigner.matchesCurrentSignerSet(listOf(first), listOf(first, first)))
    }

    @Test
    fun rejectsSubsetsSupersetsAndHistoryOnlyRotation() {
        assertFalse(ToolchainSigner.matchesCurrentSignerSet(listOf(first), listOf(first, second)))
        assertFalse(ToolchainSigner.matchesCurrentSignerSet(listOf(first, second), listOf(first)))
        // An old host signer is not accepted when the extension's current signer rotated.
        assertFalse(ToolchainSigner.matchesCurrentSignerSet(listOf(first), listOf(second)))
    }

    @Test
    fun hashesCurrentCertificateBytesAndRejectsDuplicateRecords() {
        val certificate = "installed-current-certificate".toByteArray(Charsets.UTF_8)
        val expected = MessageDigest.getInstance("SHA-256").digest(certificate).toLowerHex()
        assertEquals(listOf(expected), ToolchainSigner.signerDigests(arrayOf(certificate)))
        assertNull(ToolchainSigner.signerDigests(null))
        assertNull(ToolchainSigner.signerDigests(emptyArray()))
        assertNull(ToolchainSigner.signerDigests(arrayOf(byteArrayOf())))
        assertNull(ToolchainSigner.signerDigests(arrayOf(certificate, certificate.copyOf())))
        assertEquals("00017f80ff", byteArrayOf(0, 1, 127, -128, -1).toLowerHex())
    }

    @Test
    fun normalizationDetachesAndProtectsTheSignerList() {
        val input = mutableListOf(second, first)
        val normalized = requireNotNull(ToolchainSigner.normalizedCurrentSignerSet(input))
        input.clear()
        assertEquals(listOf(first, second), normalized)
        try {
            (normalized as MutableList<String>).clear()
            throw AssertionError("Signer list must be immutable")
        } catch (_: UnsupportedOperationException) {
            assertEquals(listOf(first, second), normalized)
        }
    }
}
