package com.azurekiln.qflistudio.toolchain

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

/** In-memory descriptor backend exercises Kotlin policy without claiming an Android JNI binding. */
class ToolchainSnapshotFileSourceTest {
    private val rootPath = "/data/user/0/com.example/files/project"
    private val ownerUid = 12345L
    private val api = FakeDescriptorApi(rootPath, ownerUid)
    private val source = AndroidToolchainSnapshotFileSource(api, ownerUid)

    @Test
    fun explicitCaptureUsesOnlyRequestedRelativeFilesAndReturnsDetachedBytes() {
        val original = byteArrayOf(1, 2, 3)
        api.writeFile("main.dart", original)
        api.writeFile("lib/helper.dart", byteArrayOf(4, 5))
        api.writeFile("unrequested.txt", byteArrayOf(9))
        val result = source.capture(rootPath, "main.dart", listOf("main.dart", "lib/helper.dart"))
        val input = success(result)
        original[0] = 0
        assertEquals(listOf("main.dart", "lib/helper.dart"), input.files.map { it.path })
        assertArrayEquals(byteArrayOf(1, 2, 3), input.files.first().copyBytes())
        assertArrayEquals(byteArrayOf(4, 5), input.files.last().copyBytes())
        assertEquals(5L, input.inventory.decodedBytes)
        assertTrue(api.listedDirectories.isEmpty())
        assertTrue(api.openedAbsoluteComponents.containsAll(listOf("/", "data", "user", "0", "com.example", "files", "project")))
    }

    @Test
    fun wholeProjectCaptureListsHiddenAndNestedFilesOnlyUnderTheSelectedRoot() {
        api.writeFile("main.dart", byteArrayOf(1))
        api.writeFile(".dart_tool/package_config.json", byteArrayOf(2, 3))
        api.writeFile("lib/nested/helper.dart", byteArrayOf(4))
        api.writeFile("empty/deeper/.keep", byteArrayOf())
        val input = success(source.captureWholeProject(rootPath, "main.dart"))
        assertEquals(
            listOf(".dart_tool/package_config.json", "empty/deeper/.keep", "lib/nested/helper.dart", "main.dart"),
            input.files.map { it.path },
        )
        assertEquals(4L, input.inventory.decodedBytes)
        assertTrue(api.listedDirectories.isNotEmpty())
        assertTrue(api.listedDirectories.all { it == rootPath || it.startsWith("$rootPath/") })
        assertFalse(api.listedDirectories.any { it == "/data" || it == "/data/user" })
        assertTrue(api.openedAbsoluteComponents.containsAll(listOf("/", "data", "user", "0", "com.example", "files")))
    }

    @Test
    fun absoluteAncestorsNeedSearchButAreNeverListed() {
        api.setAncestorMode("/data", TYPE_DIR or OWNER_EXECUTE)
        api.setAncestorMode("/data/user", TYPE_DIR or OWNER_EXECUTE)
        api.setAncestorMode("/data/user/0", TYPE_DIR or OWNER_EXECUTE)
        api.writeFile("main.dart", byteArrayOf(1))
        val input = success(source.captureWholeProject(rootPath, "main.dart"))
        assertEquals(listOf("main.dart"), input.files.map { it.path })
        assertFalse(api.listedDirectories.any { it == "/data" || it == "/data/user" || it == "/data/user/0" })
        api.setAncestorMode(rootPath, TYPE_DIR or OWNER_EXECUTE)
        assertFailure(ToolchainSnapshotCaptureResult.Reason.SOURCE_IO_FAILED,
            source.captureWholeProject(rootPath, "main.dart"))
        success(source.capture(rootPath, "main.dart", listOf("main.dart")))
    }

    @Test
    fun doesNotFollowSymlinkedAbsoluteAncestorsOrSelectedRoot() {
        api.addSymlink("/data/user", "/outside")
        assertFailure(ToolchainSnapshotCaptureResult.Reason.SOURCE_IO_FAILED,
            source.captureWholeProject(rootPath, "main.dart"))
        api.reset()
        api.addSymlink(rootPath, "/outside/project")
        assertFailure(ToolchainSnapshotCaptureResult.Reason.SOURCE_IO_FAILED,
            source.captureWholeProject(rootPath, "main.dart"))
        assertTrue(api.closedDescriptors.isEmpty())
    }

    @Test
    fun doesNotFollowSymlinkedIntermediateOrFinalComponents() {
        api.writeFile("real/main.dart", byteArrayOf(1))
        api.addSymlink("link", "real")
        assertFailure(ToolchainSnapshotCaptureResult.Reason.INVALID_ROOT,
            source.capture(rootPath, "link/main.dart", listOf("link/main.dart")))
        api.addSymlink("main-link.dart", "real/main.dart")
        assertFailure(ToolchainSnapshotCaptureResult.Reason.NOT_REGULAR_FILE,
            source.capture(rootPath, "main-link.dart", listOf("main-link.dart")))
        assertFailure(ToolchainSnapshotCaptureResult.Reason.NOT_REGULAR_FILE,
            source.captureWholeProject(rootPath, "real/main.dart"))
    }

    @Test
    fun rejectsFifoSocketDeviceForeignOwnerUnsafeModesAndCrossDeviceFiles() {
        api.addSpecial("fifo", TYPE_FIFO or OWNER_READ, uid = ownerUid)
        api.addSpecial("socket", TYPE_SOCKET or OWNER_READ, uid = ownerUid)
        api.addSpecial("device", TYPE_DEVICE or OWNER_READ, uid = ownerUid)
        api.writeFile("foreign.dart", byteArrayOf(1), uid = ownerUid + 1)
        api.writeFile("group-writable.dart", byteArrayOf(1), mode = TYPE_REG or OWNER_READ or GROUP_WRITE)
        api.writeFile("other-writable.dart", byteArrayOf(1), mode = TYPE_REG or OWNER_READ or OTHER_WRITE)
        api.writeFile("setuid.dart", byteArrayOf(1), mode = TYPE_REG or OWNER_READ or SET_UID)
        api.writeFile("cross-device.dart", byteArrayOf(1), device = DEVICE + 1)
        for (path in listOf("fifo", "socket", "device")) {
            assertFailure(ToolchainSnapshotCaptureResult.Reason.NOT_REGULAR_FILE,
                source.capture(rootPath, path, listOf(path)))
        }
        for (path in listOf("foreign.dart", "group-writable.dart", "other-writable.dart", "setuid.dart")) {
            assertFailure(ToolchainSnapshotCaptureResult.Reason.OWNERSHIP_OR_MODE,
                source.capture(rootPath, path, listOf(path)))
        }
        assertFailure(ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED,
            source.capture(rootPath, "cross-device.dart", listOf("cross-device.dart")))
    }

    @Test
    fun failsIfTheFileChangesBetweenPreflightAndBoundedRead() {
        api.writeFile("main.dart", byteArrayOf(1, 2, 3))
        api.onOpenRegularFile = { path -> if (path == "main.dart") api.replaceFile(path, byteArrayOf(4, 5, 6, 7)) }
        assertFailure(ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED,
            source.capture(rootPath, "main.dart", listOf("main.dart")))
    }

    @Test
    fun failsIfAFileChangesDuringReadOrGrowsPastTheObservedEnd() {
        api.writeFile("main.dart", byteArrayOf(1, 2, 3))
        api.onPread = { path, offset -> if (path == "main.dart" && offset == 0L) api.replaceFile(path, byteArrayOf(8, 9, 10)) }
        assertFailure(ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED,
            source.capture(rootPath, "main.dart", listOf("main.dart")))
        api.reset()
        api.writeFile("main.dart", byteArrayOf(1, 2, 3))
        api.onPread = { path, offset -> if (path == "main.dart" && offset == 3L) api.appendFile(path, byteArrayOf(4)) }
        assertFailure(ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED,
            source.capture(rootPath, "main.dart", listOf("main.dart")))
    }

    @Test
    fun failsIfDirectoryListingOrTreeMembershipChangesDuringCapture() {
        api.writeFile("main.dart", byteArrayOf(1))
        api.onListDirectory = { directory -> if (directory == rootPath) api.writeFile("late.dart", byteArrayOf(2)) }
        assertFailure(ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED,
            source.captureWholeProject(rootPath, "main.dart"))
    }

    @Test
    fun checksPerDirectoryListingBoundsAndNeverAcceptsPartialNameLists() {
        for (index in 0..2) api.writeFile("file-$index", byteArrayOf(index.toByte()))
        api.maxListedEntries = 2
        assertFailure(ToolchainSnapshotCaptureResult.Reason.SOURCE_IO_FAILED,
            source.captureWholeProject(rootPath, "file-0"))
        api.reset()
        api.writeFile("main.dart", byteArrayOf(1))
        api.maxListedNameBytes = 2
        assertFailure(ToolchainSnapshotCaptureResult.Reason.SOURCE_IO_FAILED,
            source.captureWholeProject(rootPath, "main.dart"))
    }

    @Test
    fun validatesAllInputPathsAndEntryBeforeOpeningTheSourceRoot() {
        api.writeFile("main.dart", byteArrayOf(1))
        val badInputs: List<Triple<String, List<String>, List<ToolchainProjectSnapshotFile>>> = listOf(
            Triple("../main.dart", listOf("main.dart"), emptyList()),
            Triple("main.dart", listOf("../main.dart"), emptyList()),
            Triple("main.dart", listOf("main.dart", "main.dart"), emptyList()),
            Triple("missing.dart", listOf("main.dart"), emptyList()),
            Triple("main.dart", listOf("lib", "lib/a.dart"), emptyList()),
            Triple("main.dart", listOf("main.dart", "bad\ud800"), emptyList()),
            Triple("main.dart", listOf("main.dart"), listOf(
                ToolchainProjectSnapshotFile("new.dart", byteArrayOf()),
                ToolchainProjectSnapshotFile("new.dart", byteArrayOf()),
            )),
        )
        for ((entry, paths, overlays) in badInputs) {
            api.resetObservations()
            assertFailure(ToolchainSnapshotCaptureResult.Reason.INVALID_PATHS,
                source.capture(rootPath, entry, paths, overlays))
            assertTrue(api.openedAbsoluteComponents.isEmpty())
        }
    }

    @Test
    fun editorOverlayReplacesDiskBytesAndAddsUnsavedEntryWithoutReadingOriginal() {
        api.writeFile("main.dart", byteArrayOf(1, 2, 3))
        api.writeFile("lib/new.dart", byteArrayOf(4))
        val overlayBytes = byteArrayOf(9, 8)
        val overlay = ToolchainProjectSnapshotFile("main.dart", overlayBytes)
        overlayBytes.fill(0)
        val input = success(source.captureWholeProject(rootPath, "main.dart", listOf(overlay)))
        assertArrayEquals(byteArrayOf(9, 8), input.files.single { it.path == "main.dart" }.copyBytes())
        assertArrayEquals(byteArrayOf(4), input.files.single { it.path == "lib/new.dart" }.copyBytes())
        assertFalse(api.openedFiles.any { it == "main.dart" })
        assertEquals(3L, input.inventory.decodedBytes)
        api.reset()
        api.addFile("main.dart", byteArrayOf(1), sizeOverride = Long.MAX_VALUE)
        assertEquals(2L, success(source.captureWholeProject(rootPath, "main.dart", listOf(overlay))).inventory.decodedBytes)
        assertTrue(api.readRequests.isEmpty())
    }

    @Test
    fun overlaysCannotHideDirectoriesLinksSpecialFilesOrUnsafeOwnership() {
        val overlay = ToolchainProjectSnapshotFile("blocked", byteArrayOf(9))
        val cases: List<Pair<() -> Unit, ToolchainSnapshotCaptureResult.Reason>> = listOf(
            ({ api.makeDirectory("blocked") }) to ToolchainSnapshotCaptureResult.Reason.INVALID_PATHS,
            ({ api.addSymlink("blocked", "outside") }) to ToolchainSnapshotCaptureResult.Reason.NOT_REGULAR_FILE,
            ({ api.addSpecial("blocked", TYPE_FIFO or OWNER_READ, ownerUid) }) to
                ToolchainSnapshotCaptureResult.Reason.NOT_REGULAR_FILE,
            ({ api.writeFile("blocked", byteArrayOf(1), uid = ownerUid + 1) }) to
                ToolchainSnapshotCaptureResult.Reason.OWNERSHIP_OR_MODE,
        )
        for ((arrange, reason) in cases) {
            for (wholeTree in listOf(false, true)) {
                api.reset()
                arrange()
                val result = if (wholeTree) source.captureWholeProject(rootPath, "blocked", listOf(overlay))
                else source.capture(rootPath, "blocked", listOf("blocked"), listOf(overlay))
                assertFailure(reason, result)
                assertTrue(api.openedFiles.isEmpty())
            }
        }
        api.reset()
        api.writeFile("lib", byteArrayOf(1))
        val nested = ToolchainProjectSnapshotFile("lib/new.dart", byteArrayOf(2))
        assertFailure(ToolchainSnapshotCaptureResult.Reason.INVALID_ROOT,
            source.capture(rootPath, nested.path, emptyList(), listOf(nested)))
        assertFailure(ToolchainSnapshotCaptureResult.Reason.INVALID_PATHS,
            source.captureWholeProject(rootPath, nested.path, listOf(nested)))
    }

    @Test
    fun unsavedOverlayIsAcceptedOnlyAfterProvingTheConfinedNameIsAbsent() {
        api.makeDirectory("lib")
        val overlay = ToolchainProjectSnapshotFile("lib/new.dart", byteArrayOf(9))
        for (wholeTree in listOf(false, true)) {
            val result = if (wholeTree) source.captureWholeProject(rootPath, overlay.path, listOf(overlay))
            else source.capture(rootPath, overlay.path, listOf(overlay.path), listOf(overlay))
            val input = success(result)
            assertEquals(listOf(overlay.path), input.files.map { it.path })
            assertArrayEquals(byteArrayOf(9), input.files.single().copyBytes())
        }
        assertTrue(api.openedFiles.isEmpty())
        assertTrue(api.listedDirectories.all { it == rootPath || it.startsWith("$rootPath/") })
        val failedList = object : ToolchainSnapshotDescriptorApi by api {
            override fun listDirectoryNamesNoFollow(directoryDescriptor: Int, maxEntries: Int, maxNameBytes: Int): Array<ByteArray>? = null
        }
        assertFailure(ToolchainSnapshotCaptureResult.Reason.SOURCE_IO_FAILED,
            AndroidToolchainSnapshotFileSource(failedList, ownerUid)
                .capture(rootPath, overlay.path, emptyList(), listOf(overlay)))
    }

    @Test
    fun rejectsMalformedRawUtf8AndUnsafeNamesInsteadOfReplacingOrSkippingThem() {
        api.writeFile("main.dart", byteArrayOf(1))
        val badNames = listOf(
            byteArrayOf(0xc0.toByte(), 0xaf.toByte()),
            byteArrayOf(0xe2.toByte(), 0x82.toByte()),
            byteArrayOf(0xed.toByte(), 0xa0.toByte(), 0x80.toByte()),
            byteArrayOf(0xf4.toByte(), 0x90.toByte(), 0x80.toByte(), 0x80.toByte()),
            byteArrayOf(0), byteArrayOf(),
        ) + listOf(".", "..", "a/b", "a\\b", "a:b", "a\u0001b", "a\u007fb").map { it.toByteArray(StandardCharsets.UTF_8) }
        for (raw in badNames) {
            val invalidNames = object : ToolchainSnapshotDescriptorApi by api {
                override fun listDirectoryNamesNoFollow(directoryDescriptor: Int, maxEntries: Int, maxNameBytes: Int): Array<ByteArray> =
                    arrayOf("main.dart".toByteArray(StandardCharsets.UTF_8), raw)
            }
            assertFailure(ToolchainSnapshotCaptureResult.Reason.INVALID_PATHS,
                AndroidToolchainSnapshotFileSource(invalidNames, ownerUid).captureWholeProject(rootPath, "main.dart"))
        }
        val duplicateNames = object : ToolchainSnapshotDescriptorApi by api {
            override fun listDirectoryNamesNoFollow(directoryDescriptor: Int, maxEntries: Int, maxNameBytes: Int): Array<ByteArray> =
                arrayOf("main.dart".toByteArray(StandardCharsets.UTF_8), "main.dart".toByteArray(StandardCharsets.UTF_8))
        }
        assertFailure(ToolchainSnapshotCaptureResult.Reason.INVALID_PATHS,
            AndroidToolchainSnapshotFileSource(duplicateNames, ownerUid).captureWholeProject(rootPath, "main.dart"))
        assertTrue(api.openedFiles.isEmpty())
    }

    @Test
    fun validatesRootDirectoryPermissionsAndAllStatFieldsBeforeReading() {
        api.writeFile("main.dart", byteArrayOf(1))
        val rootModes = listOf(
            TYPE_DIR or OWNER_EXECUTE or GROUP_WRITE,
            TYPE_DIR or OWNER_EXECUTE or OTHER_WRITE,
            TYPE_DIR or OWNER_EXECUTE or SET_GID,
            TYPE_DIR or OWNER_READ,
        )
        for (mode in rootModes) {
            api.setAncestorMode(rootPath, mode)
            assertFailure(ToolchainSnapshotCaptureResult.Reason.OWNERSHIP_OR_MODE,
                source.captureWholeProject(rootPath, "main.dart"))
        }
        api.reset()
        api.writeFile("main.dart", byteArrayOf(1))
        api.updateMetadata("main.dart") { it.copy(linkCount = 0) }
        assertFailure(ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED,
            source.captureWholeProject(rootPath, "main.dart"))
        api.reset()
        api.writeFile("main.dart", byteArrayOf(1))
        api.updateMetadata("main.dart") { it.copy(modifiedNanos = 1_000_000_000) }
        assertFailure(ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED,
            source.captureWholeProject(rootPath, "main.dart"))
        api.reset()
        api.writeFile("main.dart", byteArrayOf(1))
        api.updateMetadata("main.dart") { it.copy(changedNanos = -1) }
        assertFailure(ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED,
            source.captureWholeProject(rootPath, "main.dart"))
        assertTrue(api.readRequests.isEmpty())
    }

    @Test
    fun enforcesAggregateBytesBeforeAllocatingOrReadingFileContents() {
        api.addFile("main.dart", ByteArray(4), sizeOverride = ToolchainProjectSnapshotLimits.MAX_DECODED_BYTES)
        api.writeFile("lib/second.dart", byteArrayOf(1))
        assertFailure(ToolchainSnapshotCaptureResult.Reason.BYTE_LIMIT_EXCEEDED,
            source.captureWholeProject(rootPath, "main.dart"))
        assertTrue(api.readRequests.isEmpty())
    }

    @Test
    fun enforcesRegularFileAndPathDepthBudgetsDuringWholeTreeInventory() {
        for (index in 0..ToolchainProjectSnapshotLimits.MAX_REGULAR_FILES) {
            api.writeFile("dir-${index % 2}/file-$index", byteArrayOf())
        }
        assertFailure(ToolchainSnapshotCaptureResult.Reason.TOO_MANY_FILES,
            source.captureWholeProject(rootPath, "dir-0/file-0"))
        api.reset()
        val deepPath = (0..ToolchainProjectSnapshotLimits.MAX_PATH_COMPONENTS).joinToString("/") { "d$it" } + "/main.dart"
        api.writeFile(deepPath, byteArrayOf(1))
        assertFailure(ToolchainSnapshotCaptureResult.Reason.INVALID_PATHS,
            source.captureWholeProject(rootPath, deepPath))
    }

    @Test
    fun acceptsExactFileDepthUtf8AndByteLimitsAndRejectsOneAbove() {
        for (index in 0 until ToolchainProjectSnapshotLimits.MAX_REGULAR_FILES) {
            api.writeFile("f$index", byteArrayOf())
        }
        assertEquals(ToolchainProjectSnapshotLimits.MAX_REGULAR_FILES,
            success(source.captureWholeProject(rootPath, "f0")).inventory.regularFileCount)
        api.reset()
        val deepest = List(ToolchainProjectSnapshotLimits.MAX_PATH_COMPONENTS - 1) { "d" }.joinToString("/") + "/f"
        api.writeFile(deepest, byteArrayOf())
        success(source.captureWholeProject(rootPath, deepest))
        api.reset()
        val exactUtf8 = "\u00e9".repeat(ToolchainProjectSnapshotLimits.MAX_PATH_UTF8_BYTES / 2)
        api.writeFile(exactUtf8, byteArrayOf())
        success(source.captureWholeProject(rootPath, exactUtf8))
        api.writeFile(exactUtf8 + "x", byteArrayOf())
        assertFailure(ToolchainSnapshotCaptureResult.Reason.INVALID_PATHS,
            source.captureWholeProject(rootPath, exactUtf8))
        api.reset()
        api.writeFile("main.dart", byteArrayOf(1))
        val overDepth = List(ToolchainProjectSnapshotLimits.MAX_PATH_COMPONENTS) { "d" }.joinToString("/") + "/f"
        api.writeFile(overDepth, byteArrayOf())
        assertFailure(ToolchainSnapshotCaptureResult.Reason.INVALID_PATHS,
            source.captureWholeProject(rootPath, "main.dart"))
        assertTrue(api.openedFiles.isEmpty())
        api.reset()
        api.writeFile("main.dart", ByteArray(ToolchainProjectSnapshotLimits.MAX_DECODED_BYTES.toInt()))
        assertEquals(ToolchainProjectSnapshotLimits.MAX_DECODED_BYTES,
            success(source.captureWholeProject(rootPath, "main.dart")).inventory.decodedBytes)
        api.reset()
        api.addFile("main.dart", byteArrayOf(), sizeOverride = ToolchainProjectSnapshotLimits.MAX_DECODED_BYTES + 1)
        assertFailure(ToolchainSnapshotCaptureResult.Reason.BYTE_LIMIT_EXCEEDED,
            source.captureWholeProject(rootPath, "main.dart"))
        assertTrue(api.readRequests.isEmpty())
    }

    @Test
    fun rechecksOverlayMetadataEarlierFilesDirectoriesAndTheRootName() {
        api.writeFile("a.dart", byteArrayOf(1))
        api.writeFile("z.dart", byteArrayOf(2))
        api.onPread = { path, offset ->
            if (path == "z.dart" && offset == 0L) api.updateMetadata("a.dart") { it.copy(modifiedNanos = 1) }
        }
        assertFailure(ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED,
            source.captureWholeProject(rootPath, "a.dart"))
        api.reset()
        api.writeFile("main.dart", byteArrayOf(1))
        api.writeFile("overlay.dart", byteArrayOf(2))
        api.onPread = { _, offset ->
            if (offset == 0L) api.updateMetadata("overlay.dart") { it.copy(changedNanos = 1) }
        }
        assertFailure(ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED,
            source.captureWholeProject(rootPath, "main.dart", listOf(ToolchainProjectSnapshotFile("overlay.dart", byteArrayOf(3)))))
        api.reset()
        api.writeFile("dir/main.dart", byteArrayOf(1))
        api.onPread = { _, offset ->
            if (offset == 0L) api.updateMetadata("dir") { it.copy(changedNanos = 1) }
        }
        assertFailure(ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED,
            source.captureWholeProject(rootPath, "dir/main.dart"))
        api.reset()
        api.writeFile("main.dart", byteArrayOf(1))
        var opens = 0
        var reopened: Int? = null
        val retargeted = object : ToolchainSnapshotDescriptorApi by api {
            override fun openAbsoluteDirectoryNoFollow(absolutePathUtf8: ByteArray): Int? {
                val fd = api.openAbsoluteDirectoryNoFollow(absolutePathUtf8)
                if (++opens == 2) reopened = fd
                return fd
            }
            override fun fstat(descriptor: Int): ToolchainSnapshotFileStat? = api.fstat(descriptor)?.let {
                if (descriptor == reopened) it.copy(inode = it.inode + 1) else it
            }
        }
        assertFailure(ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED,
            AndroidToolchainSnapshotFileSource(retargeted, ownerUid).captureWholeProject(rootPath, "main.dart"))
        assertEquals(api.openedDescriptors.sorted(), api.closedDescriptors.sorted())
    }

    @Test
    fun failsClosedOnOpenStatReadListingAndCloseErrors() {
        api.writeFile("main.dart", byteArrayOf(1, 2, 3))
        val oneByteReads = object : ToolchainSnapshotDescriptorApi by api {
            override fun pread(descriptor: Int, buffer: ByteArray, offset: Int, count: Int, fileOffset: Long): Int =
                api.pread(descriptor, buffer, offset, minOf(count, 1), fileOffset)
        }
        assertArrayEquals(byteArrayOf(1, 2, 3),
            success(AndroidToolchainSnapshotFileSource(oneByteReads, ownerUid)
                .captureWholeProject(rootPath, "main.dart")).files.single().copyBytes())
        val failingRead = object : ToolchainSnapshotDescriptorApi by api {
            override fun pread(descriptor: Int, buffer: ByteArray, offset: Int, count: Int, fileOffset: Long): Int = -1
        }
        assertFailure(ToolchainSnapshotCaptureResult.Reason.SOURCE_IO_FAILED,
            AndroidToolchainSnapshotFileSource(failingRead, ownerUid).captureWholeProject(rootPath, "main.dart"))
        val shortRead = object : ToolchainSnapshotDescriptorApi by api {
            override fun pread(descriptor: Int, buffer: ByteArray, offset: Int, count: Int, fileOffset: Long): Int = 0
        }
        assertFailure(ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED,
            AndroidToolchainSnapshotFileSource(shortRead, ownerUid).captureWholeProject(rootPath, "main.dart"))
        val missingStat = object : ToolchainSnapshotDescriptorApi by api {
            override fun fstatAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray): ToolchainSnapshotFileStat? = null
        }
        assertFailure(ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED,
            AndroidToolchainSnapshotFileSource(missingStat, ownerUid).captureWholeProject(rootPath, "main.dart"))
        val inaccessible = object : ToolchainSnapshotDescriptorApi by api {
            override fun openRegularFileAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray): Int? = null
        }
        assertFailure(ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED,
            AndroidToolchainSnapshotFileSource(inaccessible, ownerUid).captureWholeProject(rootPath, "main.dart"))
        val throwing = object : ToolchainSnapshotDescriptorApi by api {
            override fun listDirectoryNamesNoFollow(directoryDescriptor: Int, maxEntries: Int, maxNameBytes: Int): Array<ByteArray>? =
                throw IllegalStateException("private failure at $rootPath")
        }
        val failure = AndroidToolchainSnapshotFileSource(throwing, ownerUid).captureWholeProject(rootPath, "main.dart")
        assertFailure(ToolchainSnapshotCaptureResult.Reason.SOURCE_IO_FAILED, failure)
        assertFalse(failure.toString().contains(rootPath))
        assertEquals(api.openedDescriptors.sorted(), api.closedDescriptors.sorted())
    }

    @Test
    fun injectedAndroidFactoryFailsClosedIfTheBindingIsAbsent() {
        val unavailable = AndroidToolchainSnapshotFileSource.createAndroid(descriptors = null, expectedOwnerUid = ownerUid)
        assertFailure(ToolchainSnapshotCaptureResult.Reason.SOURCE_UNAVAILABLE,
            unavailable.captureWholeProject(rootPath, "main.dart"))
        assertFailure(ToolchainSnapshotCaptureResult.Reason.SOURCE_UNAVAILABLE,
            unavailable.capture(rootPath, "main.dart", listOf("main.dart")))
        api.writeFile("main.dart", byteArrayOf(1))
        success(AndroidToolchainSnapshotFileSource.createAndroid(api, ownerUid).captureWholeProject(rootPath, "main.dart"))
    }

    @Test
    fun rejectsBadRootUidAndMissingNativeBindingWithoutPathLeakage() {
        for (path in listOf("", "relative/project", "/data/../outside", "/data//project", "/data/\u0000x", "/data/\ud800")) {
            api.resetObservations()
            val result = source.captureWholeProject(path, "main.dart")
            assertTrue(result is ToolchainSnapshotCaptureResult.Failure)
            if (path.isNotEmpty()) assertFalse(result.toString().contains(path))
            assertTrue(api.openedAbsoluteComponents.isEmpty())
        }
        assertFailure(ToolchainSnapshotCaptureResult.Reason.OWNERSHIP_OR_MODE,
            AndroidToolchainSnapshotFileSource(api, ownerUid + 1).captureWholeProject(rootPath, "main.dart"))
        val unavailable = object : ToolchainSnapshotDescriptorApi by api {
            override fun openAbsoluteDirectoryNoFollow(absolutePathUtf8: ByteArray): Int? =
                throw UnsatisfiedLinkError("native library not loaded for $rootPath")
        }
        val result = AndroidToolchainSnapshotFileSource(unavailable, ownerUid)
            .captureWholeProject(rootPath, "main.dart")
        assertFailure(ToolchainSnapshotCaptureResult.Reason.SOURCE_UNAVAILABLE, result)
        assertFalse(result.toString().contains(rootPath))
    }

    @Test
    fun closesEveryOwnedDescriptorExactlyOnceOnSuccessAndFailure() {
        api.writeFile("lib/main.dart", byteArrayOf(1, 2, 3))
        success(source.captureWholeProject(rootPath, "lib/main.dart"))
        assertTrue(api.openedDescriptors.isNotEmpty())
        assertEquals(api.openedDescriptors.sorted(), api.closedDescriptors.sorted())
        assertEquals(api.closedDescriptors.size, api.closedDescriptors.toSet().size)
        api.reset()
        api.writeFile("main.dart", byteArrayOf(1))
        api.failCloseFor = api.nextFd
        assertFailure(ToolchainSnapshotCaptureResult.Reason.SOURCE_IO_FAILED,
            source.captureWholeProject(rootPath, "main.dart"))
        assertEquals(api.openedDescriptors.sorted(), api.closeAttempts.sorted())
        assertEquals(api.closeAttempts.size, api.closeAttempts.toSet().size)
    }

    @Test
    fun statIdentityIncludesOwnerModeLinkCountDeviceSizeAndNanosecondTimes() {
        val base = ToolchainSnapshotFileStat(DEVICE, 1L, TYPE_REG or OWNER_READ, 1L, ownerUid, 1L, 1L, 1L, 0, 2L, 0)
        val changed = listOf(
            base.copy(device = base.device + 1),
            base.copy(inode = base.inode + 1),
            base.copy(mode = base.mode or OTHER_WRITE),
            base.copy(linkCount = base.linkCount + 1),
            base.copy(userId = base.userId + 1),
            base.copy(groupId = base.groupId + 1),
            base.copy(size = base.size + 1),
            base.copy(modifiedSeconds = base.modifiedSeconds + 1),
            base.copy(modifiedNanos = base.modifiedNanos + 1),
            base.copy(changedSeconds = base.changedSeconds + 1),
            base.copy(changedNanos = base.changedNanos + 1),
        )
        for (other in changed) assertFalse(base.isSameVersion(other))
    }

    private fun success(result: ToolchainSnapshotCaptureResult): ToolchainProjectSnapshotInput {
        assertTrue("Expected bounded snapshot success", result is ToolchainSnapshotCaptureResult.Success)
        return (result as ToolchainSnapshotCaptureResult.Success).input
    }

    private fun assertFailure(reason: ToolchainSnapshotCaptureResult.Reason, result: ToolchainSnapshotCaptureResult) {
        assertEquals(ToolchainSnapshotCaptureResult.Failure(reason), result)
    }

    private class FakeDescriptorApi(private val selectedRoot: String, private val uid: Long) : ToolchainSnapshotDescriptorApi {
        private abstract class Node(open val name: String, open val parent: DirectoryNode?) {
            abstract fun stat(): ToolchainSnapshotFileStat
        }
        private class DirectoryNode(
            override val name: String,
            override val parent: DirectoryNode?,
            var metadata: ToolchainSnapshotFileStat,
        ) : Node(name, parent) {
            val children = LinkedHashMap<String, Node>()
            override fun stat() = metadata.copy(size = children.size.toLong())
        }
        private class FileNode(
            override val name: String,
            override val parent: DirectoryNode,
            var content: ByteArray,
            var metadata: ToolchainSnapshotFileStat,
            val sizeOverride: Long? = null,
        ) : Node(name, parent) {
            override fun stat() = metadata.copy(size = sizeOverride ?: content.size.toLong())
        }
        private class SymlinkNode(
            override val name: String,
            override val parent: DirectoryNode,
            val target: String,
        ) : Node(name, parent) {
            private val metadata = statData(DEVICE, nextInode++, TYPE_LINK or OWNER_READ, 1, 0, 0, 0)
            override fun stat() = metadata
        }
        private class Descriptor(val node: Node, val path: String, val file: FileNode? = null)

        private val absoluteRoot = DirectoryNode("", null, statData(DEVICE, nextInode++, MODE_DIR, 2, uid, 1, 0))
        private val descriptors = LinkedHashMap<Int, Descriptor>()
        var nextFd = 10
            private set
        var maxListedEntries = Int.MAX_VALUE
        var maxListedNameBytes = Int.MAX_VALUE
        var failCloseFor: Int? = null
        var onOpenRegularFile: ((String) -> Unit)? = null
        var onPread: ((String, Long) -> Unit)? = null
        var onListDirectory: ((String) -> Unit)? = null
        val openedAbsoluteComponents = mutableListOf<String>()
        val listedDirectories = mutableListOf<String>()
        val openedFiles = mutableListOf<String>()
        val readRequests = mutableListOf<Int>()
        val openedDescriptors = mutableListOf<Int>()
        val closedDescriptors = mutableListOf<Int>()
        val closeAttempts = mutableListOf<Int>()
        private var selectedNode: DirectoryNode

        init {
            var directory = absoluteRoot
            for (component in selectedRoot.substring(1).split('/')) {
                directory = ensureDirectory(directory, component)
            }
            selectedNode = directory
        }

        override fun openAbsoluteDirectoryNoFollow(absolutePathUtf8: ByteArray): Int? {
            val path = decode(absolutePathUtf8) ?: return null
            if (path != selectedRoot) return null
            var current = absoluteRoot
            openedAbsoluteComponents += "/"
            for (component in path.substring(1).split('/')) {
                if (component.isEmpty()) return null
                openedAbsoluteComponents += component
                if (current.metadata.mode and OWNER_EXECUTE == 0) return null
                val next = current.children[component] as? DirectoryNode ?: return null
                if (isLinkAt(current, component)) return null
                current = next
            }
            if (current !== selectedNode) return null
            return open(current, selectedRoot)
        }

        override fun openDirectoryAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray): Int? {
            val parent = descriptor(parentDescriptor)?.node as? DirectoryNode ?: return null
            val component = decodeComponent(componentUtf8) ?: return null
            val child = parent.children[component] as? DirectoryNode ?: return null
            if (isLinkAt(parent, component)) return null
            return open(child, childPath(parentDescriptor, component))
        }

        override fun openRegularFileAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray): Int? {
            val parentDescriptorValue = descriptor(parentDescriptor) ?: return null
            val parent = parentDescriptorValue.node as? DirectoryNode ?: return null
            val component = decodeComponent(componentUtf8) ?: return null
            val child = parent.children[component] as? FileNode ?: return null
            if (isLinkAt(parent, component)) return null
            val path = relativePath(parentDescriptorValue.path, component)
            onOpenRegularFile?.invoke(path)
            val current = parent.children[component] as? FileNode ?: return null
            if (current !== child) return null
            openedFiles += path
            return open(child, path, child)
        }

        override fun fstat(descriptor: Int): ToolchainSnapshotFileStat? = descriptor(descriptor)?.node?.stat()

        override fun fstatAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray): ToolchainSnapshotFileStat? {
            val parent = descriptor(parentDescriptor)?.node as? DirectoryNode ?: return null
            val component = decodeComponent(componentUtf8) ?: return null
            return parent.children[component]?.stat()
        }

        override fun listDirectoryNamesNoFollow(
            directoryDescriptor: Int,
            maxEntries: Int,
            maxNameBytes: Int,
        ): Array<ByteArray>? {
            val value = descriptor(directoryDescriptor) ?: return null
            val directory = value.node as? DirectoryNode ?: return null
            if (directory.metadata.mode and OWNER_READ == 0) return null
            listedDirectories += value.path
            onListDirectory?.invoke(value.path)
            val names = directory.children.keys.sorted().map { it.toByteArray(StandardCharsets.UTF_8) }
            if (names.size > minOf(maxEntries, maxListedEntries) ||
                names.any { it.size > minOf(maxNameBytes, maxListedNameBytes) }
            ) return null
            return names.toTypedArray()
        }

        override fun pread(descriptor: Int, buffer: ByteArray, offset: Int, count: Int, fileOffset: Long): Int {
            require(offset >= 0 && count >= 0 && offset <= buffer.size - count && fileOffset >= 0)
            val value = descriptor(descriptor) ?: return -1
            val file = value.file ?: return -1
            onPread?.invoke(value.path, fileOffset)
            // A descriptor retains its inode even after the name is replaced.
            val data = file.content
            if (fileOffset >= data.size) return 0
            val copied = minOf(count, data.size - fileOffset.toInt())
            data.copyInto(buffer, offset, fileOffset.toInt(), fileOffset.toInt() + copied)
            readRequests += count
            return copied
        }

        override fun close(descriptor: Int): Boolean {
            closeAttempts += descriptor
            if (descriptors.remove(descriptor) == null) return false
            closedDescriptors += descriptor
            return descriptor != failCloseFor
        }

        fun writeFile(
            path: String,
            content: ByteArray,
            uid: Long = this.uid,
            mode: Int = TYPE_REG or OWNER_READ,
            device: Long = DEVICE,
        ) = addFile(path, content, uid, mode, device)

        fun addFile(
            path: String,
            content: ByteArray,
            uid: Long = this.uid,
            mode: Int = TYPE_REG or OWNER_READ,
            device: Long = DEVICE,
            sizeOverride: Long? = null,
        ) {
            val (parent, name) = ensureParent(path)
            parent.children[name] = FileNode(
                name, parent, content.copyOf(), statData(device, nextInode++, mode, 1, uid, 1, content.size.toLong()),
                sizeOverride,
            )
        }

        fun replaceFile(path: String, content: ByteArray) {
            val node = relativeNode(path) as FileNode
            node.parent.children[node.name] = FileNode(
                node.name, node.parent, content.copyOf(),
                node.metadata.copy(inode = nextInode++, size = content.size.toLong(), changedNanos = node.metadata.changedNanos + 1),
            )
        }

        fun appendFile(path: String, content: ByteArray) {
            val node = relativeNode(path) as FileNode
            node.content += content
            node.metadata = node.metadata.copy(size = node.content.size.toLong(), changedNanos = node.metadata.changedNanos + 1)
        }

        fun addSpecial(path: String, mode: Int, uid: Long) {
            val (parent, name) = ensureParent(path)
            parent.children[name] = object : Node(name, parent) {
                private val metadata = statData(DEVICE, nextInode++, mode, 1, uid, 1, 0)
                override fun stat() = metadata
            }
        }

        fun addSymlink(path: String, target: String) {
            val parts = path.trimStart('/').split('/')
            var parent = if (path.startsWith('/')) absoluteRoot else selectedNode
            for (component in parts.dropLast(1)) parent = ensureDirectory(parent, component)
            val name = parts.last()
            parent.children[name] = SymlinkNode(name, parent, target)
        }

        fun makeDirectory(path: String) {
            var current = selectedNode
            for (component in path.split('/')) current = ensureDirectory(current, component)
        }

        fun updateMetadata(path: String, transform: (ToolchainSnapshotFileStat) -> ToolchainSnapshotFileStat) {
            when (val node = relativeNode(path)) {
                is FileNode -> node.metadata = transform(node.metadata)
                is DirectoryNode -> node.metadata = transform(node.metadata)
                else -> throw IllegalArgumentException("Expected test file or directory")
            }
        }

        fun setAncestorMode(path: String, mode: Int) {
            var current = absoluteRoot
            for (component in path.trim('/').split('/')) current = current.children[component] as DirectoryNode
            current.metadata = current.metadata.copy(mode = mode)
        }

        fun resetObservations() {
            openedAbsoluteComponents.clear()
            listedDirectories.clear()
            openedFiles.clear()
            readRequests.clear()
        }

        fun reset() {
            descriptors.clear()
            openedDescriptors.clear()
            closedDescriptors.clear()
            closeAttempts.clear()
            maxListedEntries = Int.MAX_VALUE
            maxListedNameBytes = Int.MAX_VALUE
            failCloseFor = null
            onOpenRegularFile = null
            onPread = null
            onListDirectory = null
            absoluteRoot.children.clear()
            var current = absoluteRoot
            for (component in selectedRoot.substring(1).split('/')) current = ensureDirectory(current, component)
            selectedNode = current
            resetObservations()
        }

        private fun ensureParent(path: String): Pair<DirectoryNode, String> {
            val parts = path.split('/')
            require(parts.none { it.isEmpty() || it == "." || it == ".." })
            var parent = selectedNode
            for (part in parts.dropLast(1)) parent = ensureDirectory(parent, part)
            return parent to parts.last()
        }

        private fun ensureDirectory(parent: DirectoryNode, name: String): DirectoryNode {
            val existing = parent.children[name]
            if (existing is DirectoryNode) return existing
            val value = DirectoryNode(name, parent, statData(DEVICE, nextInode++, MODE_DIR, 2, uid, 1, 0))
            parent.children[name] = value
            return value
        }

        private fun relativeNode(path: String): Node {
            var current: Node = selectedNode
            for (component in path.split('/')) current = (current as DirectoryNode).children.getValue(component)
            return current
        }

        private fun descriptor(fd: Int) = descriptors[fd]

        private fun open(node: Node, path: String, file: FileNode? = null): Int {
            val fd = nextFd++
            descriptors[fd] = Descriptor(node, path, file)
            openedDescriptors += fd
            return fd
        }

        private fun isLinkAt(parent: DirectoryNode, component: String) = parent.children[component] is SymlinkNode

        private fun childPath(parentFd: Int, component: String): String =
            if (descriptor(parentFd)?.path == selectedRoot) "$selectedRoot/$component"
            else "${descriptor(parentFd)?.path}/$component"

        private fun relativePath(parentPath: String, component: String): String =
            if (parentPath == selectedRoot) component else parentPath.removePrefix("$selectedRoot/") + "/" + component

        private fun decodeComponent(bytes: ByteArray): String? {
            val value = decode(bytes) ?: return null
            if (value.isEmpty() || value == "." || value == ".." || '/' in value || '\u0000' in value) return null
            return value
        }

        private fun decode(bytes: ByteArray): String? = try {
            StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString()
        } catch (_: Exception) {
            null
        }

        private companion object {
            const val DEVICE = 55L
            const val TYPE_DIR = 0x4000
            const val TYPE_REG = 0x8000
            const val TYPE_LINK = 0xA000
            const val TYPE_FIFO = 0x1000
            const val TYPE_SOCKET = 0xC000
            const val TYPE_DEVICE = 0x2000
            const val OWNER_READ = 0x100
            const val OWNER_WRITE = 0x80
            const val OWNER_EXECUTE = 0x40
            const val MODE_DIR = TYPE_DIR or OWNER_READ or OWNER_EXECUTE or OWNER_WRITE
            const val GROUP_WRITE = 0x10
            const val OTHER_WRITE = 0x2
            const val SET_UID = 0x800
            var nextInode = 100L

            fun statData(
                device: Long,
                inode: Long,
                mode: Int,
                links: Long,
                uid: Long,
                gid: Long,
                size: Long,
            ) = ToolchainSnapshotFileStat(device, inode, mode, links, uid, gid, size, 1, 0, 2, 0)
        }
    }

    private companion object {
        const val DEVICE = 55L
        const val TYPE_DIR = 0x4000
        const val OWNER_READ = 0x100
        const val OWNER_EXECUTE = 0x40
        const val GROUP_WRITE = 0x10
        const val OTHER_WRITE = 0x2
        const val SET_UID = 0x800
        const val SET_GID = 0x400
        const val TYPE_REG = 0x8000
        const val TYPE_FIFO = 0x1000
        const val TYPE_SOCKET = 0xC000
        const val TYPE_DEVICE = 0x2000
    }
}
