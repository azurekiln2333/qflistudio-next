package com.azurekiln.qflistudio.toolchain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.zip.CRC32
import java.util.zip.Deflater

class ToolchainInstalledPayloadInstallerTest {
    private val uid = 12345L
    private val snapshot = ToolchainPackageSnapshot(
        packageName = PACKAGE, longVersionCode = 7L, lastUpdateTime = 99L,
        currentSignerSha256 = listOf(HASH), sourceDir = "/data/app/${PACKAGE}-1/base.apk",
        splitSourceDirs = emptyList(), abi = "arm64-v8a",
        nativeLibraryDir = "/data/app/${PACKAGE}-1/lib/arm64", toolchainManifestSha256 = MANIFEST_HASH,
    )

    private fun issued() = ToolchainIssuedPackageSnapshot.Issued(snapshot)
    private fun failure(result: ToolchainInstalledPayloadResult): ToolchainInstalledPayloadResult.Reason? =
        (result as? ToolchainInstalledPayloadResult.Failure)?.reason

    private fun installer(source: ToolchainInstallPayloadSource, sink: ToolchainInstalledPayloadSink?) =
        ToolchainInstalledPayloadInstaller(source, uid, STAGING_ROOT, CONTENT_ROOT, randomStagingName = { "s-" + "b".repeat(32) })

    private fun manifest(
        direct: ByteArray? = null,
        extraCommon: List<Pair<String, String>> = emptyList(),
        extraArm64: List<Pair<String, String>> = emptyList(),
        extraX86: List<Pair<String, String>> = emptyList(),
        archiveBytes: ByteArray? = null,
        archiveEntry: String = "qfli-toolchain/data.txt",
        archiveEntryBytes: ByteArray = "{}".toByteArray(),
        archiveEntryDeclaredSize: Long? = null,
        links: List<String> = emptyList(),
        declaredSize: Long? = null,
    ): DecodedInstalledManifest {
        val files = ArrayList<ToolchainStrictJsonValue>()
        if (direct != null) {
            files += assetFile("data/file", "common", direct.size.toLong(), sha256(direct),
                ToolchainStrictJsonValue.ObjectValue(linkedMapOf("assetPath" to ToolchainStrictJsonValue.StringValue(SOURCE))))
        }
        for ((path, sourcePath) in extraCommon) {
            files += assetFile(path, "common", BYTES.size.toLong(), sha256(BYTES),
                ToolchainStrictJsonValue.ObjectValue(linkedMapOf("assetPath" to ToolchainStrictJsonValue.StringValue(sourcePath))))
        }
        for ((path, sourcePath) in extraArm64) {
            files += assetFile(path, "arm64-v8a", BYTES.size.toLong(), sha256(BYTES),
                ToolchainStrictJsonValue.ObjectValue(linkedMapOf("assetPath" to ToolchainStrictJsonValue.StringValue(sourcePath))))
        }
        for ((path, sourcePath) in extraX86) {
            files += assetFile(path, "x86_64", BYTES.size.toLong(), sha256(BYTES),
                ToolchainStrictJsonValue.ObjectValue(linkedMapOf("assetPath" to ToolchainStrictJsonValue.StringValue(sourcePath))))
        }
        if (archiveBytes != null) {
            files += assetFile(
                "qfli-toolchain/data.txt", "common", archiveEntryDeclaredSize ?: archiveEntryBytes.size.toLong(),
                sha256(archiveEntryBytes),
                ToolchainStrictJsonValue.ObjectValue(linkedMapOf(
                    "archive" to ToolchainStrictJsonValue.StringValue("archive"),
                    "entry" to ToolchainStrictJsonValue.StringValue(archiveEntry),
                )),
            )
        }
        val archiveRows = if (archiveBytes == null) emptyList() else listOf(
            ToolchainStrictJsonValue.ObjectValue(linkedMapOf(
                "id" to ToolchainStrictJsonValue.StringValue("archive"),
                "assetPath" to ToolchainStrictJsonValue.StringValue("qfli-toolchain/data/archive.zip"),
                "abi" to ToolchainStrictJsonValue.StringValue("common"),
                "size" to ToolchainStrictJsonValue.IntegerValue(declaredSize ?: archiveBytes.size.toLong()),
                "sha256" to ToolchainStrictJsonValue.StringValue(sha256(archiveBytes)),
            )),
        )
        val linkRows = links.map {
            ToolchainStrictJsonValue.ObjectValue(linkedMapOf(
                "path" to ToolchainStrictJsonValue.StringValue(it),
                "nativeFile" to ToolchainStrictJsonValue.StringValue(DRIVER),
                "abi" to ToolchainStrictJsonValue.StringValue("common"),
            ))
        }
        val manifest = toolchainObject(
            listOf(
                "schema" to ToolchainStrictJsonValue.IntegerValue(1),
                "platform" to ToolchainStrictJsonValue.StringValue("android"),
                "packageName" to ToolchainStrictJsonValue.StringValue(PACKAGE),
                "languages" to ToolchainStrictJsonValue.ArrayValue(listOf(ToolchainStrictJsonValue.StringValue("dart"))),
                "toolchainVersion" to ToolchainStrictJsonValue.StringValue("1.0"),
                "capabilities" to toolchainObject(emptyList()),
                "actions" to ToolchainStrictJsonValue.ArrayValue(emptyList()),
                "commands" to toolchainObject(emptyList()),
                "driver" to toolchainObject(listOf(
                    "file" to ToolchainStrictJsonValue.StringValue(DRIVER),
                    "kind" to ToolchainStrictJsonValue.StringValue("pie"),
                )),
                "nativeFiles" to ToolchainStrictJsonValue.ArrayValue(listOf(nativeRow("arm64-v8a"), nativeRow("x86_64"))),
                "assets" to toolchainObject(listOf(
                    "version" to ToolchainStrictJsonValue.StringValue("v1"),
                    "archives" to ToolchainStrictJsonValue.ArrayValue(archiveRows),
                    "files" to ToolchainStrictJsonValue.ArrayValue(files),
                    "links" to ToolchainStrictJsonValue.ArrayValue(linkRows),
                )),
                "limits" to limitsRow(),
            ),
        )
        val decoded = ToolchainInstalledManifestDecoder.decode(manifest)
        assertTrue("manifest should decode: $decoded", decoded is InstalledManifestDecodeResult.Decoded)
        return (decoded as InstalledManifestDecodeResult.Decoded).manifest
    }

    private fun nativeRow(abi: String) = ToolchainStrictJsonValue.ObjectValue(linkedMapOf(
        "file" to ToolchainStrictJsonValue.StringValue(DRIVER),
        "abi" to ToolchainStrictJsonValue.StringValue(abi),
        "kind" to ToolchainStrictJsonValue.StringValue("pie"),
        "size" to ToolchainStrictJsonValue.IntegerValue(1),
        "sha256" to ToolchainStrictJsonValue.StringValue(HASH),
    ))

    private fun limitsRow() = toolchainObject(listOf(
        "assetBytes" to ToolchainStrictJsonValue.IntegerValue(TWO_GIB),
        "assetFiles" to ToolchainStrictJsonValue.IntegerValue(100_000),
        "stdinBytes" to ToolchainStrictJsonValue.IntegerValue(1_048_576),
        "argvCount" to ToolchainStrictJsonValue.IntegerValue(64),
        "argvBytes" to ToolchainStrictJsonValue.IntegerValue(16_384),
        "timeoutMs" to ToolchainStrictJsonValue.IntegerValue(120_000),
        "eventLineBytes" to ToolchainStrictJsonValue.IntegerValue(65_536),
        "retainedOutputBytes" to ToolchainStrictJsonValue.IntegerValue(131_072),
        "artifactBytes" to ToolchainStrictJsonValue.IntegerValue(33_554_432),
        "artifactFiles" to ToolchainStrictJsonValue.IntegerValue(64),
    ))

    private fun toolchainObject(entries: List<Pair<String, ToolchainStrictJsonValue>>) =
        ToolchainStrictJsonValue.ObjectValue(entries.toMap(LinkedHashMap()))

    private fun assetFile(
        path: String, abi: String, size: Long, sha256: String, source: ToolchainStrictJsonValue,
    ) = ToolchainStrictJsonValue.ObjectValue(linkedMapOf(
        "path" to ToolchainStrictJsonValue.StringValue(path),
        "size" to ToolchainStrictJsonValue.IntegerValue(size),
        "sha256" to ToolchainStrictJsonValue.StringValue(sha256),
        "abi" to ToolchainStrictJsonValue.StringValue(abi),
        "source" to source,
    ))

    private fun zipBytes(vararg entries: Pair<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        val central = ByteArrayOutputStream()
        for ((name, bytes) in entries) {
            val compressed = deflate(bytes)
            val crc = CRC32().also { it.update(bytes) }.value.toInt()
            val nameBytes = name.toByteArray(StandardCharsets.UTF_8)
            val local = ByteArrayOutputStream()
            local.writeInt(0x04034b50); local.writeShort(20); local.writeShort(0x0800); local.writeShort(8)
            local.writeShort(0); local.writeShort(0); local.writeInt(crc); local.writeInt(compressed.size)
            local.writeInt(bytes.size); local.writeShort(nameBytes.size); local.writeShort(0)
            local.write(nameBytes); local.write(compressed)
            val offset = out.size()
            out.write(local.toByteArray())
            central.writeInt(0x02014b50); central.writeShort(20); central.writeShort(20); central.writeShort(0x0800)
            central.writeShort(8); central.writeShort(0); central.writeShort(0); central.writeInt(crc)
            central.writeInt(compressed.size); central.writeInt(bytes.size); central.writeShort(nameBytes.size)
            central.writeShort(0); central.writeShort(0); central.writeShort(0); central.writeShort(0)
            central.writeInt(0); central.writeInt(offset); central.write(nameBytes)
        }
        val cdOffset = out.size()
        out.write(central.toByteArray())
        val eocd = ByteArrayOutputStream()
        eocd.writeInt(0x06054b50); eocd.writeShort(0); eocd.writeShort(0)
        eocd.writeShort(entries.size); eocd.writeShort(entries.size)
        eocd.writeInt(central.size()); eocd.writeInt(cdOffset); eocd.writeShort(0)
        out.write(eocd.toByteArray())
        return out.toByteArray()
    }

    private fun ByteArrayOutputStream.writeShort(value: Int) {
        write(value and 0xff); write((value ushr 8) and 0xff)
    }

    private fun ByteArrayOutputStream.writeInt(value: Int) {
        write(value and 0xff); write((value ushr 8) and 0xff); write((value ushr 16) and 0xff); write((value ushr 24) and 0xff)
    }

    private fun deflate(bytes: ByteArray): ByteArray {
        val deflater = Deflater(Deflater.DEFAULT_COMPRESSION, true)
        deflater.setInput(bytes); deflater.finish()
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(1024)
        while (!deflater.finished()) {
            val count = deflater.deflate(buffer)
            if (count > 0) out.write(buffer, 0, count)
        }
        deflater.end()
        return out.toByteArray()
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun assertArrayEqualsBytes(expected: ByteArray, actual: ByteArray) {
        assertTrue("expected ${expected.toList()} but was ${actual.toList()}", expected.contentEquals(actual))
    }

    // ------------------------------------------------------------------ tests

    @Test
    fun installsDirectAndArchivedRowsIntoMode0700StagingThenPromotesWithVerifiedMarker() {
        val direct = MANIFEST_TEXT.toByteArray()
        val archiveFile = "{\"hello\":\"archive\"}".toByteArray()
        val zip = zipBytes("qfli-toolchain/data.txt" to archiveFile)
        val manifest = manifest(
            direct = direct, archiveBytes = zip, archiveEntry = "qfli-toolchain/data.txt",
            archiveEntryBytes = archiveFile, links = listOf("bin/driver"),
        )
        val source = FakeSource(
            direct = mapOf(SOURCE to direct), archives = mapOf("archive" to zip),
            entries = mapOf("archive" to mapOf("qfli-toolchain/data.txt" to archiveFile)), free = 1L shl 40,
        )
        val sink = FakeSink(uid)
        val result = installer(source, sink).install(issued(), manifest, sink, ManifestAndroidAbi.ARM64_V8A)
        assertTrue(result.toString(), result is ToolchainInstalledPayloadResult.Installed)
        val installed = (result as ToolchainInstalledPayloadResult.Installed).installation
        assertTrue(installed.staging.promoted)
        assertEquals("$CONTENT_ROOT/${installed.staging.contentKey}", installed.finalRoot)

        val finalRoot = sink.root("$CONTENT_ROOT/${installed.staging.contentKey}")
        assertEquals(0x1c0, finalRoot.mode and 0xfff)
        assertArrayEqualsBytes(direct, finalRoot.file("data/file").bytes)
        assertArrayEqualsBytes(archiveFile, finalRoot.file("qfli-toolchain/data.txt").bytes)
        assertEquals(DRIVER, finalRoot.file("bin/driver").symlinkTarget)
        assertEquals(0x180, finalRoot.file("data/file").mode and 0xfff)
        assertEquals(0, finalRoot.file("data/file").mode and ToolchainInstalledPayloadLimits.EXECUTABLE_BITS)
        assertTrue(finalRoot.file(ToolchainInstalledPayloadLimits.MARKER_NAME).bytes.isNotEmpty())
        val markerText = String(finalRoot.file(ToolchainInstalledPayloadLimits.MARKER_NAME).bytes, StandardCharsets.UTF_8)
        assertTrue(markerText.startsWith("qfli-verified-marker/1\n"))
        assertTrue(markerText.contains("packageName=$PACKAGE\n"))
        assertTrue(markerText.contains("longVersionCode=7\n"))
        assertTrue(markerText.contains("abi=arm64-v8a\n"))
        assertTrue(markerText.contains("manifestSha256=$MANIFEST_HASH\n"))
        assertTrue(markerText.contains("file=data/file\tcommon\t${direct.size}\t${sha256(direct)}\n"))
        assertFalse(markerText.contains(".ready"))
        assertTrue(sink.modeRequests.isEmpty())
    }

    @Test
    fun preflightRejectsDegenerateIssuedSnapshotsBeforeAnyMutation() {
        val manifest = manifest(direct = "x".toByteArray())
        val sink = FakeSink(uid)
        assertEquals(
            ToolchainInstalledPayloadResult.Reason.INVALID_REQUEST,
            failure(installer(FakeSource(), sink).install(
                ToolchainIssuedPackageSnapshot.Rejected(ToolchainIssuedPackageSnapshot.Reason.UNAVAILABLE),
                manifest, sink, ManifestAndroidAbi.ARM64_V8A,
            )),
        )
        val wrongAbi = ToolchainPackageSnapshot(
            packageName = PACKAGE, longVersionCode = 7L, lastUpdateTime = 99L,
            currentSignerSha256 = listOf(HASH), sourceDir = snapshot.sourceDir, splitSourceDirs = emptyList(),
            abi = "x86_64", nativeLibraryDir = snapshot.nativeLibraryDir, toolchainManifestSha256 = MANIFEST_HASH,
        )
        assertEquals(
            ToolchainInstalledPayloadResult.Reason.INVENTORY_INVALID,
            failure(installer(FakeSource(), sink).install(
                ToolchainIssuedPackageSnapshot.Issued(wrongAbi), manifest, sink, ManifestAndroidAbi.ARM64_V8A,
            )),
        )
        val badHash = snapshot.copyWithManifestHash("short")
        assertEquals(
            ToolchainInstalledPayloadResult.Reason.INVENTORY_INVALID,
            failure(installer(FakeSource(), sink).install(
                ToolchainIssuedPackageSnapshot.Issued(badHash), manifest, sink, ManifestAndroidAbi.ARM64_V8A,
            )),
        )
        assertEquals(
            ToolchainInstalledPayloadResult.Reason.STORAGE_UNAVAILABLE,
            failure(installer(FakeSource(), null).install(issued(), manifest, null, ManifestAndroidAbi.ARM64_V8A)),
        )
        assertTrue(sink.createdDirectories.isEmpty())
        assertTrue(sink.createdFiles.isEmpty())
    }

    @Test
    fun preflightFreeSpaceIsSelectedDecodedPlusArchiveScratchPlusSixtyFourMibOrTenPercent() {
        val small = manifest(
            direct = "a".toByteArray(), archiveBytes = zipBytes("qfli-toolchain/data.txt" to "x".toByteArray()),
            archiveEntryBytes = ByteArray(0),
        )
        val smallRequired = ToolchainInstalledPayloadPreflight.requiredFreeBytes(small, ManifestAndroidAbi.ARM64_V8A, 3L)
        // One common file byte (the archive's decoded row is zero bytes) + 3 scratch + 64 MiB.
        assertEquals(64L * 1024L * 1024L + 3L + 1L, smallRequired)
        val bigSize = 700L * 1024L * 1024L
        val big = manifest(
            direct = null, archiveBytes = zipBytes("qfli-toolchain/data.txt" to ByteArray(8)),
            archiveEntry = "qfli-toolchain/data.txt", archiveEntryBytes = ByteArray(8),
            archiveEntryDeclaredSize = bigSize, declaredSize = bigSize,
        )
        val scratch = 2L * 1024L * 1024L
        // Selected decoded bytes are the archive row's declared decoded size, never the ZIP size.
        val bigDecoded = ToolchainInstalledPayloadPreflight.selectedLayout(big, ManifestAndroidAbi.ARM64_V8A).files.sumOf { it.size }
        assertEquals(bigSize, bigDecoded)
        assertEquals(bigDecoded + scratch + bigDecoded / 10L,
            ToolchainInstalledPayloadPreflight.requiredFreeBytes(big, ManifestAndroidAbi.ARM64_V8A, scratch))

        val source = FakeSource(
            direct = mapOf(SOURCE to "a".toByteArray()),
            archives = mapOf("archive" to zipBytes("qfli-toolchain/data.txt" to "x".toByteArray())),
            entries = mapOf("archive" to mapOf("qfli-toolchain/data.txt" to "x".toByteArray())),
            free = smallRequired - 1L,
        )
        val sink = FakeSink(uid)
        assertEquals(
            ToolchainInstalledPayloadResult.Reason.INSUFFICIENT_SPACE,
            failure(installer(source, sink).install(issued(), small, sink, ManifestAndroidAbi.ARM64_V8A)),
        )
        assertTrue(sink.createdDirectories.isEmpty())
        assertTrue(sink.createdFiles.isEmpty())
    }

    @Test
    fun streamsRealByteCountsAndRejectsMismatchedSizesHashesOrArchiveBytes() {
        val direct = "real".toByteArray()
        val manifest = manifest(direct = direct)
        for (wrong in listOf("realer".toByteArray(), "rea".toByteArray(), "reak".toByteArray())) {
            val sink = FakeSink(uid)
            assertEquals(
                ToolchainInstalledPayloadResult.Reason.PAYLOAD_INTEGRITY,
                failure(installer(FakeSource(direct = mapOf(SOURCE to wrong)), sink)
                    .install(issued(), manifest, sink, ManifestAndroidAbi.ARM64_V8A)),
            )
        }
        val archiveFile = "{}".toByteArray()
        val archiveManifest = manifest(
            direct = null, archiveBytes = zipBytes("qfli-toolchain/data.txt" to archiveFile),
            archiveEntry = "qfli-toolchain/data.txt", archiveEntryBytes = archiveFile,
        )
        val wrongArchive = FakeSource(
            archives = mapOf("archive" to zipBytes("qfli-toolchain/data.txt" to "{\"x\"}".toByteArray())),
            entries = mapOf("archive" to mapOf("qfli-toolchain/data.txt" to archiveFile)),
        )
        assertEquals(
            ToolchainInstalledPayloadResult.Reason.PAYLOAD_INTEGRITY,
            failure(installer(wrongArchive, FakeSink(uid)).install(issued(), archiveManifest, FakeSink(uid), ManifestAndroidAbi.ARM64_V8A)),
        )
    }

    @Test
    fun archiveClaimedSizeDoesNotBypassActualStreamedByteCount() {
        val big = ByteArray(64) { it.toByte() }
        val zip = zipBytes("qfli-toolchain/data.txt" to big)
        // The declaration claims 10 bytes but the real member is 64; streamed count wins.
        val manifest = manifest(
            direct = null, archiveBytes = zip, archiveEntry = "qfli-toolchain/data.txt",
            archiveEntryBytes = ByteArray(10) { it.toByte() },
        )
        val source = FakeSource(
            archives = mapOf("archive" to zip),
            entries = mapOf("archive" to mapOf("qfli-toolchain/data.txt" to big)),
        )
        val sink = FakeSink(uid)
        assertEquals(
            ToolchainInstalledPayloadResult.Reason.PAYLOAD_TOO_LARGE,
            failure(installer(source, sink).install(issued(), manifest, sink, ManifestAndroidAbi.ARM64_V8A)),
        )
    }

    @Test
    fun rejectsExtractedElfHeaderAndNeverChmodsExecutable() {
        val fakeElf = byteArrayOf(0x7f, 0x45, 0x4c, 0x46, 2, 1, 1, 0)
        val manifest = manifest(direct = fakeElf)
        val sink = FakeSink(uid)
        assertEquals(
            ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID,
            failure(installer(FakeSource(direct = mapOf(SOURCE to fakeElf)), sink)
                .install(issued(), manifest, sink, ManifestAndroidAbi.ARM64_V8A)),
        )
        val ok = FakeSink(uid)
        val good = manifest(direct = "plain".toByteArray())
        val installed = installer(FakeSource(direct = mapOf(SOURCE to "plain".toByteArray())), ok)
            .install(issued(), good, ok, ManifestAndroidAbi.ARM64_V8A)
        assertTrue(installed is ToolchainInstalledPayloadResult.Installed)
        assertTrue(ok.modeRequests.isEmpty())
    }

    @Test
    fun rejectsMalformedOrEscapingZipMembersBeforeWritingAnyFile() {
        val names = listOf(
            "data/../escape", "/data/absolute", "data\\backslash", "data/colon:name",
            "data/" + "a".repeat(241), "data//empty", "data/./dot",
        )
        for (name in names) {
            val zip = zipBytes(name to "x".toByteArray())
            // The manifest declares a valid entry; the archive itself carries the illegal member.
            val manifest = manifest(direct = null, archiveBytes = zip)
            val source = FakeSource(
                archives = mapOf("archive" to zip),
                entries = mapOf("archive" to mapOf(name to "x".toByteArray())),
            )
            val sink = FakeSink(uid)
            assertEquals(
                "expected archive rejection for $name",
                ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID,
                failure(installer(source, sink).install(issued(), manifest, sink, ManifestAndroidAbi.ARM64_V8A)),
            )
            assertTrue(sink.createdFiles.isEmpty())
        }
        val duplicated = zipBytes("qfli-toolchain/data.txt" to "first".toByteArray(), "qfli-toolchain/data.txt" to "second".toByteArray())
        val duplicateManifest = manifest(direct = null, archiveBytes = duplicated)
        val duplicateSource = FakeSource(
            archives = mapOf("archive" to duplicated),
            entries = mapOf("archive" to mapOf("qfli-toolchain/data.txt" to "second".toByteArray())),
        )
        val sink = FakeSink(uid)
        assertEquals(
            ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID,
            failure(installer(duplicateSource, sink).install(issued(), duplicateManifest, sink, ManifestAndroidAbi.ARM64_V8A)),
        )
    }

    @Test
    fun missingDeclaredArchiveEntryOrMissingSourceFailsClosed() {
        val archiveBytes = zipBytes("qfli-toolchain/other" to "x".toByteArray())
        val manifest = manifest(
            direct = null, archiveBytes = archiveBytes, archiveEntry = "qfli-toolchain/data.txt",
            archiveEntryBytes = "x".toByteArray(),
        )
        val source = FakeSource(
            archives = mapOf("archive" to archiveBytes),
            entries = mapOf("archive" to mapOf("qfli-toolchain/other" to "x".toByteArray())),
        )
        assertEquals(
            ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID,
            failure(installer(source, FakeSink(uid)).install(issued(), manifest, FakeSink(uid), ManifestAndroidAbi.ARM64_V8A)),
        )
        val directManifest = manifest(direct = "x".toByteArray())
        assertEquals(
            ToolchainInstalledPayloadResult.Reason.SOURCE_UNAVAILABLE,
            failure(installer(FakeSource(direct = emptyMap()), FakeSink(uid))
                .install(issued(), directManifest, FakeSink(uid), ManifestAndroidAbi.ARM64_V8A)),
        )
    }

    @Test
    fun cancellationBeforePromotionLeavesNoStagingAndNoRename() {
        val direct = "payload".toByteArray()
        val manifest = manifest(direct = direct)
        val sink = FakeSink(uid)
        val cancellation = ToolchainInstallCancellation()
        sink.onFsync = { cancellation.cancel() }
        val result = installer(FakeSource(direct = mapOf(SOURCE to direct)), sink)
            .install(issued(), manifest, sink, ManifestAndroidAbi.ARM64_V8A, cancellation)
        assertEquals(ToolchainInstalledPayloadResult.Reason.CANCELLED, failure(result))
        assertTrue(sink.renames.isEmpty())
        assertEquals(null, sink.find("$STAGING_ROOT/s-" + "b".repeat(32)))
        assertEquals(null, sink.find("$CONTENT_ROOT/${ToolchainInstalledPayloadPreflight.contentKey(snapshot, manifest, ManifestAndroidAbi.ARM64_V8A)}"))
    }

    @Test
    fun cancellationRemovesOnlyThisTransactionStagingAndKeepsAnotherJobsStaging() {
        val direct = "payload".toByteArray()
        val manifest = manifest(direct = direct)
        val sink = FakeSink(uid)
        val other = sink.root(STAGING_ROOT).mkdir("s-" + "f".repeat(32), 0x1c0)
        other.mkdir("data", 0x1c0)
        other.file("data/file").bytes = "other".toByteArray()
        val cancellation = ToolchainInstallCancellation()
        sink.onFsync = { cancellation.cancel() }
        assertEquals(
            ToolchainInstalledPayloadResult.Reason.CANCELLED,
            failure(installer(FakeSource(direct = mapOf(SOURCE to direct)), sink)
                .install(issued(), manifest, sink, ManifestAndroidAbi.ARM64_V8A, cancellation)),
        )
        assertNotNull(sink.find("$STAGING_ROOT/s-" + "f".repeat(32)))
        assertArrayEqualsBytes("other".toByteArray(), other.file("data/file").bytes)
    }

    @Test
    fun promotionNeverReplacesAnExistingFinalDirectoryWithDifferentMarker() {
        val direct = "payload".toByteArray()
        val manifest = manifest(direct = direct)
        val key = ToolchainInstalledPayloadPreflight.contentKey(snapshot, manifest, ManifestAndroidAbi.ARM64_V8A)
        val sink = FakeSink(uid)
        val existing = sink.root(CONTENT_ROOT).mkdir(key, 0x1c0)
        existing.file("foreign").bytes = "keep".toByteArray()
        val source = FakeSource(
            direct = mapOf(SOURCE to direct),
            finalDirectories = setOf("$CONTENT_ROOT/$key"),
            markerMatches = false,
        )
        assertEquals(
            ToolchainInstalledPayloadResult.Reason.LAYOUT_CONFLICT,
            failure(installer(source, sink).install(issued(), manifest, sink, ManifestAndroidAbi.ARM64_V8A)),
        )
        assertArrayEqualsBytes("keep".toByteArray(), existing.file("foreign").bytes)
        assertTrue(sink.renames.isEmpty())
    }

    @Test
    fun existingVerifiedFinalDirectoryReturnsAlreadyInstalledWithoutTouchingIt() {
        val direct = "payload".toByteArray()
        val manifest = manifest(direct = direct)
        val key = ToolchainInstalledPayloadPreflight.contentKey(snapshot, manifest, ManifestAndroidAbi.ARM64_V8A)
        val sink = FakeSink(uid)
        val existing = sink.root(CONTENT_ROOT).mkdir(key, 0x1c0)
        existing.file("data/file").bytes = direct.copyOf()
        val source = FakeSource(
            direct = mapOf(SOURCE to direct),
            finalDirectories = setOf("$CONTENT_ROOT/$key"),
            markerMatches = true,
        )
        assertEquals(
            ToolchainInstalledPayloadResult.Reason.ALREADY_INSTALLED,
            failure(installer(source, sink).install(issued(), manifest, sink, ManifestAndroidAbi.ARM64_V8A)),
        )
        assertTrue(sink.renames.isEmpty())
        assertTrue(sink.root(STAGING_ROOT).entries.isEmpty())
    }

    @Test
    fun renameCollisionAndFailureReportDeterministicReasons() {
        val direct = "payload".toByteArray()
        val manifest = manifest(direct = direct)
        for ((rename, expected) in listOf(
            ToolchainInstallRenameResult.ALREADY_EXISTS to ToolchainInstalledPayloadResult.Reason.ALREADY_INSTALLED,
            ToolchainInstallRenameResult.FAILED to ToolchainInstalledPayloadResult.Reason.STAGING_FAILED,
        )) {
            val sink = FakeSink(uid)
            sink.renameResult = rename
            assertEquals(
                expected,
                failure(installer(FakeSource(direct = mapOf(SOURCE to direct)), sink)
                    .install(issued(), manifest, sink, ManifestAndroidAbi.ARM64_V8A)),
            )
        }
    }

    @Test
    fun markerIsWrittenAndSyncedBeforeTheRenameHappens() {
        val direct = "payload".toByteArray()
        val manifest = manifest(direct = direct)
        val sink = FakeSink(uid)
        val result = installer(FakeSource(direct = mapOf(SOURCE to direct)), sink)
            .install(issued(), manifest, sink, ManifestAndroidAbi.ARM64_V8A)
        assertTrue(result is ToolchainInstalledPayloadResult.Installed)
        assertEquals(1, sink.renames.size)
        val renameAt = sink.events.indexOf("rename")
        assertTrue(sink.events.indexOf("write-marker") in 0 until renameAt)
        assertTrue(sink.events.indexOf("fsync-marker") in 0 until renameAt)
        assertTrue(sink.events.any { it == "rename" })
    }

    @Test
    fun commonRowsInstallAndTheOtherAbiRowsAreNotMaterialized() {
        val common = "shared".toByteArray()
        val arm = "arm".toByteArray()
        val x86 = "x86".toByteArray()
        val manifest = manifest(
            direct = null,
            extraCommon = listOf("shared/common" to "qfli-toolchain/common"),
            extraArm64 = listOf("arm/file" to "qfli-toolchain/arm"),
            extraX86 = listOf("x86/file" to "qfli-toolchain/x86"),
        )
        val source = FakeSource(
            direct = mapOf(
                "qfli-toolchain/common" to common,
                "qfli-toolchain/arm" to arm,
                "qfli-toolchain/x86" to x86,
            ),
        )
        val sink = FakeSink(uid)
        val result = installer(source, sink).install(issued(), manifest, sink, ManifestAndroidAbi.ARM64_V8A)
        assertTrue(result.toString(), result is ToolchainInstalledPayloadResult.Installed)
        val root = sink.root("$CONTENT_ROOT/${(result as ToolchainInstalledPayloadResult.Installed).installation.staging.contentKey}")
        assertNotNull(root.find("shared/common"))
        assertNotNull(root.find("arm/file"))
        assertNull(root.find("x86/file"))
    }

    @Test
    fun stagingRootCollisionFailsExclusivelyWithoutAdoptingTheExistingName() {
        val manifest = manifest(direct = "x".toByteArray())
        val sink = FakeSink(uid)
        val existing = sink.root(STAGING_ROOT).mkdir("s-" + "b".repeat(32), 0x1c0)
        existing.file("owned").bytes = "mine".toByteArray()
        assertEquals(
            ToolchainInstalledPayloadResult.Reason.STAGING_FAILED,
            failure(installer(FakeSource(direct = mapOf(SOURCE to "x".toByteArray())), sink)
                .install(issued(), manifest, sink, ManifestAndroidAbi.ARM64_V8A)),
        )
        assertArrayEqualsBytes("mine".toByteArray(), existing.file("owned").bytes)
        assertTrue(sink.createdFiles.isEmpty())
    }

    @Test
    fun declaredDestinationBeneathTheHostMarkerIsRejectedBeforeAnyMutation() {
        // The marker is host-owned; a declaration cannot place a file or link inside it.
        val manifest = manifest(
            direct = null,
            extraCommon = listOf(
                ToolchainInstalledPayloadLimits.MARKER_NAME + "/nested" to "qfli-toolchain/common",
            ),
        )
        val source = FakeSource(direct = mapOf("qfli-toolchain/common" to "x".toByteArray()))
        val sink = FakeSink(uid)
        assertEquals(
            ToolchainInstalledPayloadResult.Reason.INVENTORY_INVALID,
            failure(installer(source, sink).install(issued(), manifest, sink, ManifestAndroidAbi.ARM64_V8A)),
        )
        assertTrue(sink.createdDirectories.isEmpty())
        assertTrue(sink.createdFiles.isEmpty())
        assertTrue(sink.renames.isEmpty())
    }

    @Test
    fun invalidGeneratedStagingNameFailsClosedBeforeAnyMutation() {
        val manifest = manifest(direct = "x".toByteArray())
        val source = FakeSource(direct = mapOf(SOURCE to "x".toByteArray()))
        val sink = FakeSink(uid)
        val bad = ToolchainInstalledPayloadInstaller(
            source, uid, STAGING_ROOT, CONTENT_ROOT, randomStagingName = { "../escape" },
        )
        assertEquals(
            ToolchainInstalledPayloadResult.Reason.INVALID_REQUEST,
            failure(bad.install(issued(), manifest, sink, ManifestAndroidAbi.ARM64_V8A)),
        )
        assertTrue(sink.createdDirectories.isEmpty())
        assertTrue(sink.createdFiles.isEmpty())
        assertTrue(sink.renames.isEmpty())
    }

    @Test
    fun archiveBytesDifferingFromTheDeclaredSizeAreAnIntegrityFailure() {
        val archiveFile = "{}".toByteArray()
        val manifest = manifest(
            direct = null, archiveBytes = zipBytes("qfli-toolchain/data.txt" to archiveFile),
            archiveEntry = "qfli-toolchain/data.txt", archiveEntryBytes = archiveFile,
        )
        // The real archive has one extra byte, so its size and digest both diverge.
        val tampered = zipBytes("qfli-toolchain/data.txt" to archiveFile, "qfli-toolchain/extra" to "e".toByteArray())
        val source = FakeSource(
            archives = mapOf("archive" to tampered),
            entries = mapOf("archive" to mapOf("qfli-toolchain/data.txt" to archiveFile)),
        )
        val sink = FakeSink(uid)
        assertEquals(
            ToolchainInstalledPayloadResult.Reason.PAYLOAD_INTEGRITY,
            failure(installer(source, sink).install(issued(), manifest, sink, ManifestAndroidAbi.ARM64_V8A)),
        )
        assertTrue(sink.createdFiles.isEmpty())
        assertTrue(sink.renames.isEmpty())
    }

    @Test
    fun cancellationAfterLinksRemovesFilesLinksDirectoriesAndTheStagingRoot() {
        val direct = "payload".toByteArray()
        val manifest = manifest(direct = direct, links = listOf("bin/driver"))
        val sink = FakeSink(uid)
        val cancellation = ToolchainInstallCancellation()
        // Cancel only at the directory sync, after every file and link already exists.
        var fsyncs = 0
        sink.onFsync = {
            fsyncs++
            if (fsyncs > 1) cancellation.cancel()
        }
        val result = installer(FakeSource(direct = mapOf(SOURCE to direct)), sink)
            .install(issued(), manifest, sink, ManifestAndroidAbi.ARM64_V8A, cancellation)
        assertEquals(ToolchainInstalledPayloadResult.Reason.CANCELLED, failure(result))
        assertTrue(sink.renames.isEmpty())
        assertEquals(null, sink.find("$STAGING_ROOT/s-" + "b".repeat(32)))
    }

    @Test
    fun markerEncodingIsDeterministicAndCarriesEveryDigest() {
        val direct = "abc".toByteArray()
        val manifest = manifest(direct = direct, links = listOf("bin/driver"))
        val selected = ToolchainInstalledPayloadPreflight.selectedLayout(manifest, ManifestAndroidAbi.ARM64_V8A)
        val entries = mapOf("data/file" to ("archive" to "qfli-toolchain/data.txt"))
        val first = ToolchainVerifiedMarker.encode(snapshot, ManifestAndroidAbi.ARM64_V8A, selected.archives, selected.files, entries)
        val second = ToolchainVerifiedMarker.encode(snapshot, ManifestAndroidAbi.ARM64_V8A, selected.archives, selected.files, entries)
        assertArrayEqualsBytes(first.copyBytes(), second.copyBytes())
        val text = String(first.copyBytes(), StandardCharsets.UTF_8)
        assertTrue(text.contains(sha256(direct)))
        assertTrue(text.contains(MANIFEST_HASH))
        assertEquals("qfli-verified-marker/1", text.lineSequence().first())
    }

    // ------------------------------------------------------------------ fakes

    private fun ToolchainPackageSnapshot.copyWithManifestHash(hash: String) = ToolchainPackageSnapshot(
        packageName, longVersionCode, lastUpdateTime, currentSignerSha256, sourceDir, splitSourceDirs,
        abi, nativeLibraryDir, hash,
    )

    private class FakeNode(val name: String, val parent: FakeNode?, val directory: Boolean, val mode: Int) {
        val entries = LinkedHashMap<String, FakeNode>()
        var bytes: ByteArray = ByteArray(0)
        var symlinkTarget: String? = null

        fun mkdir(path: String, mode: Int): FakeNode {
            var current: FakeNode = this
            for (part in path.split('/')) {
                if (part.isEmpty()) continue
                current = current.entries.getOrPut(part) { FakeNode(part, current, true, mode) }
            }
            return current
        }

        fun file(path: String): FakeNode {
            val parts = path.split('/').filter { it.isNotEmpty() }
            var current: FakeNode = this
            for (part in parts.dropLast(1)) {
                current = current.entries.getOrPut(part) { FakeNode(part, current, true, 0x1c0) }
            }
            return current.entries.getOrPut(parts.last()) { FakeNode(parts.last(), current, false, 0x180) }
        }

        fun find(path: String): FakeNode? {
            var current: FakeNode = this
            if (path.isEmpty()) return this
            for (part in path.split('/')) {
                if (part.isEmpty()) continue
                current = current.entries[part] ?: return null
            }
            return current
        }
    }

    private class FakeSink(private val uid: Long) : ToolchainInstalledPayloadSink {
        private val root = FakeNode("", null, true, 0x1c0)
        var onFsync: (() -> Unit)? = null
        var renameResult: ToolchainInstallRenameResult? = null
        val createdDirectories = ArrayList<String>()
        val createdFiles = ArrayList<String>()
        val modeRequests = ArrayList<Int>()
        val renames = ArrayList<String>()
        val events = ArrayList<String>()
        private val fds = LinkedHashMap<Int, Pair<FakeNode, String>>()
        private var nextFd = 10
        private var renameHappened = false

        init {
            // The installer opens both bases before any mutation; they exist as owned 0700 roots.
            root.mkdir(STAGING_ROOT, 0x1c0)
            root.mkdir(CONTENT_ROOT, 0x1c0)
        }

        fun find(path: String): FakeNode? = root.find(path)
        fun root(path: String): FakeNode = root.find(path) ?: error("missing $path")

        private fun open(node: FakeNode, path: String): Int {
            val fd = nextFd++
            fds[fd] = node to path
            return fd
        }

        private fun stat(node: FakeNode): ToolchainSnapshotFileStat = ToolchainSnapshotFileStat(
            device = 1L, inode = node.hashCode().toLong(),
            mode = (if (node.directory) 0x4000 else 0x8000) or node.mode, linkCount = 1L,
            userId = uid, groupId = uid, size = node.bytes.size.toLong(),
            modifiedSeconds = 1L, modifiedNanos = 0, changedSeconds = 1L, changedNanos = 0,
        )

        override fun openAbsoluteDirectoryNoFollow(absolutePathUtf8: ByteArray): Int? {
            val path = String(absolutePathUtf8, StandardCharsets.UTF_8)
            val node = root.find(path) ?: return null
            if (!node.directory) return null
            return open(node, path)
        }

        override fun openDirectoryAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray): Int? {
            val (parent, path) = fds[parentDescriptor] ?: return null
            if (!parent.directory) return null
            val name = String(componentUtf8, StandardCharsets.UTF_8)
            val child = parent.entries[name] ?: return null
            if (!child.directory) return null
            return open(child, "$path/$name")
        }

        override fun openRegularFileAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray): Int? {
            val (parent, path) = fds[parentDescriptor] ?: return null
            val name = String(componentUtf8, StandardCharsets.UTF_8)
            val child = parent.entries[name] ?: return null
            if (child.directory || child.symlinkTarget != null) return null
            return open(child, "$path/$name")
        }

        override fun fstat(descriptor: Int): ToolchainSnapshotFileStat? = fds[descriptor]?.let { stat(it.first) }

        override fun fstatAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray): ToolchainSnapshotFileStat? {
            val (parent, _) = fds[parentDescriptor] ?: return null
            val child = parent.entries[String(componentUtf8, StandardCharsets.UTF_8)] ?: return null
            return stat(child)
        }

        override fun listDirectoryNamesNoFollow(directoryDescriptor: Int, maxEntries: Int, maxNameBytes: Int): Array<ByteArray>? {
            val (node, _) = fds[directoryDescriptor] ?: return null
            if (!node.directory) return null
            val names = node.entries.keys.map { it.toByteArray(StandardCharsets.UTF_8) }
            if (names.size > maxEntries || names.any { it.size > maxNameBytes }) return null
            return names.toTypedArray()
        }

        override fun pread(descriptor: Int, buffer: ByteArray, offset: Int, count: Int, fileOffset: Long): Int {
            val (node, _) = fds[descriptor] ?: return -1
            if (fileOffset >= node.bytes.size) return 0
            val length = minOf(count, node.bytes.size - fileOffset.toInt())
            node.bytes.copyInto(buffer, offset, fileOffset.toInt(), fileOffset.toInt() + length)
            return length
        }

        override fun close(descriptor: Int): Boolean = fds.remove(descriptor) != null

        override fun createDirectoryAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray, mode: Int): Int? {
            if (mode != 0x1c0) return null
            val (parent, path) = fds[parentDescriptor] ?: return null
            val name = String(componentUtf8, StandardCharsets.UTF_8)
            if (name in parent.entries) return null
            val child = FakeNode(name, parent, true, mode)
            parent.entries[name] = child
            val full = "$path/$name"
            createdDirectories += full
            return open(child, full)
        }

        override fun createRegularFileAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray, mode: Int): Int? {
            if (mode != 0x180) return null
            val (parent, path) = fds[parentDescriptor] ?: return null
            val name = String(componentUtf8, StandardCharsets.UTF_8)
            if (name in parent.entries) return null
            val child = FakeNode(name, parent, false, mode)
            parent.entries[name] = child
            val full = "$path/$name"
            createdFiles += full
            return open(child, full)
        }

        override fun pwrite(descriptor: Int, buffer: ByteArray, offset: Int, count: Int, fileOffset: Long): Int {
            val (node, path) = fds[descriptor] ?: return -1
            if (node.directory || fileOffset != node.bytes.size.toLong()) return -1
            if (path.endsWith("/" + ToolchainInstalledPayloadLimits.MARKER_NAME) && "write-marker" !in events) {
                events += "write-marker"
            }
            node.bytes += buffer.copyOfRange(offset, offset + count)
            return count
        }

        override fun fsync(descriptor: Int): Boolean {
            val (_, path) = fds[descriptor] ?: return false
            if (path.endsWith("/" + ToolchainInstalledPayloadLimits.MARKER_NAME)) {
                events += "fsync-marker"
            }
            onFsync?.invoke()
            return true
        }

        override fun setModeAtNoFollow(
            parentDescriptor: Int, componentUtf8: ByteArray,
            expected: ToolchainSnapshotFileStat, mode: Int,
        ): ToolchainSnapshotFileStat? {
            modeRequests += mode
            return null
        }

        override fun unlinkAtNoFollow(
            parentDescriptor: Int, componentUtf8: ByteArray,
            expected: ToolchainSnapshotFileStat, directory: Boolean,
        ): Boolean {
            val (parent, _) = fds[parentDescriptor] ?: return false
            val name = String(componentUtf8, StandardCharsets.UTF_8)
            val child = parent.entries[name] ?: return false
            if (child.directory != directory) return false
            if (directory && child.entries.isNotEmpty()) return false
            parent.entries.remove(name)
            return true
        }

        override fun createSymlinkAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray, targetUtf8: ByteArray): Boolean {
            val (parent, _) = fds[parentDescriptor] ?: return false
            val name = String(componentUtf8, StandardCharsets.UTF_8)
            if (name in parent.entries) return false
            val node = FakeNode(name, parent, false, 0x1a0)
            node.symlinkTarget = String(targetUtf8, StandardCharsets.UTF_8)
            parent.entries[name] = node
            return true
        }

        override fun renameAtSameFilesystem(
            sourceParent: Int, sourceName: ByteArray,
            targetParent: Int, targetName: ByteArray,
        ): ToolchainInstallRenameResult {
            if (renameHappened) return ToolchainInstallRenameResult.FAILED
            renameHappened = true
            renames += String(targetName, StandardCharsets.UTF_8)
            events += "rename"
            renameResult?.let { return it }
            val (parent, _) = fds[sourceParent] ?: return ToolchainInstallRenameResult.FAILED
            val (targetHolder, _) = fds[targetParent] ?: return ToolchainInstallRenameResult.FAILED
            val from = String(sourceName, StandardCharsets.UTF_8)
            val to = String(targetName, StandardCharsets.UTF_8)
            val node = parent.entries[from] ?: return ToolchainInstallRenameResult.FAILED
            if (to in targetHolder.entries) return ToolchainInstallRenameResult.ALREADY_EXISTS
            parent.entries.remove(from)
            targetHolder.entries[to] = node
            return ToolchainInstallRenameResult.MOVED
        }
    }

    private class FakeSource(
        private val direct: Map<String, ByteArray> = emptyMap(),
        private val archives: Map<String, ByteArray> = emptyMap(),
        private val entries: Map<String, Map<String, ByteArray>> = emptyMap(),
        private val finalDirectories: Set<String> = emptySet(),
        private val markerMatches: Boolean = false,
        private val free: Long = 1L shl 40,
    ) : ToolchainInstallPayloadSource {
        override fun readDirectAsset(assetPath: String): ToolchainInstallSourceResult? =
            direct[assetPath]?.let { ToolchainInstallSourceResult.Success(it) }

        override fun readArchive(archive: DeclaredAssetArchive): ToolchainInstallArchiveResult? =
            archives[archive.id]?.let { ToolchainInstallArchiveResult.Read(it) }

        override fun readArchiveEntry(archive: DeclaredAssetArchive, entry: String, maxBytes: Int): ToolchainArchiveEntryResult? {
            val bytes = entries[archive.id]?.get(entry) ?: return null
            if (bytes.size > maxBytes) return ToolchainArchiveEntryResult.Failure(ToolchainInstalledPayloadResult.Reason.PAYLOAD_TOO_LARGE)
            return ToolchainArchiveEntryResult.Read(bytes)
        }

        override fun existingMarkerMatches(finalRoot: String, expected: ToolchainVerifiedMarker): Boolean = markerMatches

        override fun freeBytes(directory: String): Long = free

        override fun hasFinalDirectory(finalRoot: String): Boolean = finalRoot in finalDirectories
    }

    private companion object {
        const val PACKAGE = "com.azurekiln.qfli.dart.toolchain"
        const val DRIVER = "libqfli_toolchain.so"
        const val SOURCE = "qfli-toolchain/data/file"
        const val HASH = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
        const val MANIFEST_HASH = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
        const val TWO_GIB = 2_147_483_648L
        const val STAGING_ROOT = "/data/user/0/com.azurekiln.qflistudio/cache/qfli-toolchain-staging"
        const val CONTENT_ROOT = "/data/user/0/com.azurekiln.qflistudio/cache/qfli-toolchain-content"
        val MANIFEST_TEXT = "{\"schema\":1}"
        val BYTES = "y".toByteArray()
    }
}
