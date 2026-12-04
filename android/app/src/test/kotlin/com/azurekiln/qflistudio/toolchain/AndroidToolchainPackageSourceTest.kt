package com.azurekiln.qflistudio.toolchain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class AndroidToolchainPackageSourceTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val host = "test.studio.host"
    private val extension = "test.toolchain.extension"
    private val signer = "ab".repeat(32)

    private fun facts(packageName: String) = InstalledPackageFacts(
        packageName = packageName,
        longVersionCode = 10L,
        lastUpdateTime = 100L,
        currentSignerSha256 = listOf(signer),
        sourceDir = File(temporaryFolder.root, "base.apk").path,
        splitSourceDirs = emptyList(),
        nativeLibraryDir = File(temporaryFolder.root, "lib/arm64").path,
        toolchainManifestSha256 = null,
    )

    @Test
    fun hostSigningLookupNeverRequestsAManifest() {
        val hostFacts = facts(host).copy(sourceDir = null, splitSourceDirs = null, nativeLibraryDir = null)
        val requested = mutableListOf<String>()
        val source = AndroidToolchainPackageSource(
            ToolchainPackageSource { requested += it; hostFacts }, host,
        ) { _, _ -> throw AssertionError("Host must not use extension manifest lookup") }
        assertEquals(hostFacts, source.read(host))
        assertEquals(listOf(host), requested)
    }

    @Test
    fun hostLookupIgnoresEvenAnInjectedManifestDigest() {
        val source = AndroidToolchainPackageSource(
            ToolchainPackageSource { facts(host).copy(toolchainManifestSha256 = "12".repeat(32)) }, host,
        ) { _, _ -> throw AssertionError("Host manifest must not be inspected") }
        assertNull(requireNotNull(source.read(host)).toolchainManifestSha256)
    }

    @Test
    fun extensionManifestUsesTheExactInjectedInstalledApkSet() {
        val split = File(temporaryFolder.root, "split.apk").path
        val installed = facts(extension).copy(splitSourceDirs = listOf(split), toolchainManifestSha256 = "00".repeat(32))
        val digest = "cd".repeat(32)
        val calls = mutableListOf<Pair<String, List<String>>>()
        val source = AndroidToolchainPackageSource(ToolchainPackageSource { installed }, host) { base, splits ->
            calls += base to splits
            digest
        }
        assertEquals(installed.copy(toolchainManifestSha256 = digest), source.read(extension))
        assertEquals(listOf(requireNotNull(installed.sourceDir) to listOf(split)), calls)
    }

    @Test
    fun doesNotTrustAStaleInjectedManifestWhenTheInstalledReadFails() {
        val installed = facts(extension).copy(toolchainManifestSha256 = "00".repeat(32))
        val source = AndroidToolchainPackageSource(ToolchainPackageSource { installed }, host) { _, _ -> null }
        assertNull(requireNotNull(source.read(extension)).toolchainManifestSha256)
    }

    @Test
    fun doesNotReadManifestForMissingMismatchedOrIncompletePackageFacts() {
        var installed: InstalledPackageFacts? = null
        val source = AndroidToolchainPackageSource(ToolchainPackageSource { installed }, host) { _, _ ->
            throw AssertionError("Incomplete identity must not trigger APK inspection")
        }
        assertNull(source.read(extension))
        installed = facts(host)
        assertNull(source.read(extension))
        installed = facts(extension).copy(sourceDir = null)
        assertNull(requireNotNull(source.read(extension)).toolchainManifestSha256)
        installed = facts(extension).copy(splitSourceDirs = null)
        assertNull(requireNotNull(source.read(extension)).toolchainManifestSha256)
    }

    @Test
    fun blankPackageDoesNotReachTheFactSource() {
        val source = AndroidToolchainPackageSource(
            ToolchainPackageSource { throw AssertionError("Blank package must be rejected") }, host,
        )
        assertNull(source.read(""))
        assertNull(source.read(" "))
    }

    @Test
    fun capturesPackageIdentityUsingInjectedPmFactsAndRealApkHashing() {
        val payload = "{\"schema\":1,\"packageName\":\"$extension\"}".toByteArray(Charsets.UTF_8)
        val apk = apk("base.apk", TOOLCHAIN_MANIFEST_ENTRY to payload)
        val source = AndroidToolchainPackageSource(ToolchainPackageSource { packageName ->
            when (packageName) {
                host -> facts(host).copy(sourceDir = null)
                extension -> facts(extension).copy(sourceDir = apk.path)
                else -> null
            }
        }, host)
        val result = ToolchainPackageDiscovery(source, setOf(extension), host).capture(extension, "arm64-v8a")
        assertTrue(result is PackageSnapshotResult.Success)
        assertEquals(sha256(payload), (result as PackageSnapshotResult.Success).snapshot.toolchainManifestSha256)
    }

    @Test
    fun injectedPmAndManifestReadExceptionsFailClosedThroughDiscovery() {
        val pmFailure = AndroidToolchainPackageSource(ToolchainPackageSource {
            throw SecurityException("PackageManager unavailable")
        }, host)
        assertEquals(PackageSnapshotResult.Failure(PackageSnapshotResult.Reason.SOURCE_READ_FAILED),
            ToolchainPackageDiscovery(pmFailure, setOf(extension), host).capture(extension, "arm64-v8a"))
        val manifestFailure = AndroidToolchainPackageSource(ToolchainPackageSource { facts(it) }, host) { _, _ ->
            throw java.io.IOException("APK unreadable")
        }
        assertEquals(PackageSnapshotResult.Failure(PackageSnapshotResult.Reason.SOURCE_READ_FAILED),
            ToolchainPackageDiscovery(manifestFailure, setOf(extension), host).capture(extension, "arm64-v8a"))
    }

    @Test
    fun hashesRawBytesIncludingUtf8AndLineEndingsWithoutParsingOrReencoding() {
        val payload = "\uFEFF{\"name\":\"工具链\"}\r\n".toByteArray(Charsets.UTF_8)
        val base = apk("raw.apk", TOOLCHAIN_MANIFEST_ENTRY to payload)
        assertEquals(sha256(payload), installedToolchainManifestSha256(base.path, emptyList()))
    }

    @Test
    fun scansEveryApkAndAcceptsExactlyOneManifestInBaseOrSplit() {
        val payload = "{\"schema\":1}".toByteArray(Charsets.UTF_8)
        val baseWithManifest = apk("base-with.apk", TOOLCHAIN_MANIFEST_ENTRY to payload)
        val emptyBase = apk("base-empty.apk", "assets/other.json" to byteArrayOf(1))
        val splitWithManifest = apk("split-with.apk", TOOLCHAIN_MANIFEST_ENTRY to payload)
        val emptySplit = apk("split-empty.apk")
        assertEquals(sha256(payload), installedToolchainManifestSha256(baseWithManifest.path, listOf(emptySplit.path)))
        assertEquals(sha256(payload), installedToolchainManifestSha256(emptyBase.path, listOf(emptySplit.path, splitWithManifest.path)))
        assertNull(installedToolchainManifestSha256(emptyBase.path, listOf(emptySplit.path)))
    }

    @Test
    fun rejectsASecondManifestEvenWhenItsBytesAreIdentical() {
        val bytes = byteArrayOf(1, 2, 3)
        val base = apk("base.apk", TOOLCHAIN_MANIFEST_ENTRY to bytes)
        val split = apk("split.apk", TOOLCHAIN_MANIFEST_ENTRY to bytes)
        assertNull(installedToolchainManifestSha256(base.path, listOf(split.path)))
    }

    @Test
    fun rejectsDuplicateManifestEntriesWithinOneApk() {
        // ZipOutputStream forbids duplicate names. Patch an equal-length decoy name in both headers.
        val decoy = TOOLCHAIN_MANIFEST_ENTRY.dropLast(1) + "x"
        val apk = apk("duplicate.apk", TOOLCHAIN_MANIFEST_ENTRY to byteArrayOf(1), decoy to byteArrayOf(2))
        val bytes = apk.readBytes()
        val from = decoy.toByteArray(Charsets.UTF_8)
        val to = TOOLCHAIN_MANIFEST_ENTRY.toByteArray(Charsets.UTF_8)
        var replacements = 0
        for (offset in 0..bytes.size - from.size) {
            if (from.indices.all { bytes[offset + it] == from[it] }) {
                to.copyInto(bytes, offset)
                replacements++
            }
        }
        assertEquals(2, replacements)
        apk.writeBytes(bytes)
        assertNull(installedToolchainManifestSha256(apk.path, emptyList()))
    }

    @Test
    fun invalidEmptyManifestCannotBeSkippedInFavorOfAnotherApk() {
        val emptyManifest = apk("invalid.apk", TOOLCHAIN_MANIFEST_ENTRY to byteArrayOf())
        val valid = apk("valid.apk", TOOLCHAIN_MANIFEST_ENTRY to byteArrayOf(1))
        assertNull(installedToolchainManifestSha256(emptyManifest.path, listOf(valid.path)))
        assertNull(installedToolchainManifestSha256(valid.path, listOf(emptyManifest.path)))
    }

    @Test
    fun unreadableMissingDirectoryAndCorruptApksFailClosedBeforeOrAfterAValidManifest() {
        val valid = apk("valid.apk", TOOLCHAIN_MANIFEST_ENTRY to byteArrayOf(1))
        val malformed = temporaryFolder.newFile("corrupt.apk").apply { writeText("not a ZIP") }
        val missing = File(temporaryFolder.root, "missing.apk")
        val directory = temporaryFolder.newFolder("directory.apk")
        for (invalid in listOf(malformed, missing, directory)) {
            assertNull(installedToolchainManifestSha256(invalid.path, listOf(valid.path)))
            assertNull(installedToolchainManifestSha256(valid.path, listOf(invalid.path)))
        }
    }

    @Test
    fun rejectsDuplicateCanonicalApkPathsAndRelativePaths() {
        val base = apk("base.apk", TOOLCHAIN_MANIFEST_ENTRY to byteArrayOf(1))
        val alias = File(temporaryFolder.root, "unused/../base.apk")
        assertNull(installedToolchainManifestSha256(base.path, listOf(alias.path)))
        assertNull(installedToolchainManifestSha256(base.path, listOf(base.path)))
        assertNull(installedToolchainManifestSha256("base.apk", emptyList()))
        assertNull(installedToolchainManifestSha256(base.path, listOf("split.apk")))
    }

    @Test
    fun detectsManifestCrcMismatchInsteadOfTrustingZipMetadata() {
        val bytes = "stored manifest contents".toByteArray(Charsets.UTF_8)
        val apk = temporaryFolder.newFile("bad-crc.apk")
        ZipOutputStream(apk.outputStream()).use { output ->
            val checksum = CRC32().apply { update(bytes) }
            val entry = ZipEntry(TOOLCHAIN_MANIFEST_ENTRY).apply {
                method = ZipEntry.STORED
                size = bytes.size.toLong()
                compressedSize = size
                crc = checksum.value
            }
            output.putNextEntry(entry)
            output.write(bytes)
            output.closeEntry()
        }
        val zip = apk.readBytes()
        val dataOffset = 30 + unsignedShort(zip, 26) + unsignedShort(zip, 28)
        zip[dataOffset] = (zip[dataOffset].toInt() xor 1).toByte()
        apk.writeBytes(zip)
        assertNull(installedToolchainManifestSha256(apk.path, emptyList()))
    }

    @Test
    fun rejectsDeclaredSizeMismatchEvenWhenContentAndCrcAreOtherwiseValid() {
        val apk = apk("size-mismatch.apk", TOOLCHAIN_MANIFEST_ENTRY to byteArrayOf(1, 2, 3))
        val bytes = apk.readBytes()
        val central = centralDirectoryOffset(bytes)
        putInt(bytes, central + 24, 2)
        apk.writeBytes(bytes)
        assertNull(installedToolchainManifestSha256(apk.path, emptyList()))
    }

    @Test
    fun enforcesTheExactManifestByteCeilingWithoutAllocatingTheManifest() {
        val bounded = streamedManifestApk("bounded.apk", TOOLCHAIN_MANIFEST_MAX_BYTES)
        val hash = MessageDigest.getInstance("SHA-256")
        val block = ByteArray(16 * 1024)
        var remaining = TOOLCHAIN_MANIFEST_MAX_BYTES
        while (remaining > 0L) {
            val count = minOf(block.size.toLong(), remaining).toInt()
            hash.update(block, 0, count)
            remaining -= count
        }
        assertEquals(hash.digest().toLowerHex(), installedToolchainManifestSha256(bounded.path, emptyList()))
        val oversized = streamedManifestApk("oversized.apk", TOOLCHAIN_MANIFEST_MAX_BYTES + 1L)
        assertNull(installedToolchainManifestSha256(oversized.path, emptyList()))
        // Lie about uncompressed size to exercise the streaming bound, not just header rejection.
        val zip = oversized.readBytes()
        putInt(zip, centralDirectoryOffset(zip) + 24, TOOLCHAIN_MANIFEST_MAX_BYTES.toInt())
        oversized.writeBytes(zip)
        assertNull(installedToolchainManifestSha256(oversized.path, emptyList()))
    }

    private fun apk(name: String, vararg entries: Pair<String, ByteArray>): File {
        val file = temporaryFolder.newFile(name)
        ZipOutputStream(file.outputStream()).use { output ->
            for ((path, bytes) in entries) {
                output.putNextEntry(ZipEntry(path))
                output.write(bytes)
                output.closeEntry()
            }
        }
        return file
    }

    private fun streamedManifestApk(name: String, byteCount: Long): File {
        val file = temporaryFolder.newFile(name)
        ZipOutputStream(file.outputStream()).use { output ->
            output.putNextEntry(ZipEntry(TOOLCHAIN_MANIFEST_ENTRY))
            val block = ByteArray(16 * 1024)
            var remaining = byteCount
            while (remaining > 0L) {
                val count = minOf(block.size.toLong(), remaining).toInt()
                output.write(block, 0, count)
                remaining -= count
            }
            output.closeEntry()
        }
        return file
    }

    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).toLowerHex()

    private fun unsignedShort(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xff) or ((bytes[offset + 1].toInt() and 0xff) shl 8)

    private fun centralDirectoryOffset(bytes: ByteArray): Int {
        for (offset in bytes.size - 22 downTo maxOf(0, bytes.size - 65_557)) {
            if (bytes[offset] == 0x50.toByte() && bytes[offset + 1] == 0x4b.toByte() &&
                bytes[offset + 2] == 0x05.toByte() && bytes[offset + 3] == 0x06.toByte()
            ) return unsignedInt(bytes, offset + 16)
        }
        throw AssertionError("Test ZIP has no end-of-central-directory record")
    }

    private fun unsignedInt(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xff) or
            ((bytes[offset + 1].toInt() and 0xff) shl 8) or
            ((bytes[offset + 2].toInt() and 0xff) shl 16) or
            ((bytes[offset + 3].toInt() and 0xff) shl 24)

    private fun putInt(bytes: ByteArray, offset: Int, value: Int) {
        for (index in 0..3) bytes[offset + index] = (value ushr (index * 8)).toByte()
    }
}
