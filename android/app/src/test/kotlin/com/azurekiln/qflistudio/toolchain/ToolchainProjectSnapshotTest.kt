package com.azurekiln.qflistudio.toolchain

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure JVM invariants only; these tests do not prove disk capture or real supervisor cleanup. */
class ToolchainProjectSnapshotTest {
    private val digest = "00".repeat(32)
    private val generation = 7L

    @Test
    fun acceptsCanonicalRelativePathsWithoutChangingUnicodeOrHiddenConfigPaths() {
        for (path in listOf(
            "main.dart",
            "lib/src/main.dart",
            ".dart_tool/package_config.json",
            "spaces allowed/file name.dart",
            "lib/\u4e2d\u6587.dart",
            "lib/\ud83d\ude00.dart",
            "lib/\u00e9.dart",
            "lib/e\u0301.dart",
        )) {
            assertEquals(path, ToolchainProjectSnapshotPath.validate(path))
        }
        assertNotEquals(
            ToolchainProjectSnapshotPath.validate("lib/\u00e9.dart"),
            ToolchainProjectSnapshotPath.validate("lib/e\u0301.dart"),
        )
    }

    @Test
    fun rejectsAbsoluteDriveTraversalEmptyAndBackslashPathsRatherThanNormalizingThem() {
        for (path in listOf(
            "", "/", "/main.dart", "C:/main.dart", "c:main.dart", "file:main.dart",
            "a\\b.dart", "a//b.dart", "a/", ".", "..", "./main.dart", "../main.dart",
            "a/./b.dart", "a/../b.dart", "a/..", "//host/file.dart",
        )) {
            rejected { ToolchainProjectSnapshotPath.validate(path) }
        }
    }

    @Test
    fun rejectsNulAndEveryFrozenContractControlCharacter() {
        for (control in (0..0x1f).toList() + listOf(0x7f)) {
            rejected { ToolchainProjectSnapshotPath.validate("lib/${control.toChar()}.dart") }
        }
        rejected { file("lib/a\u0000b.dart") }
        rejected { entry("lib/a\u0000b.dart") }
        rejected { ToolchainProjectSnapshotInput("a\u0000b", emptyList()) }
    }

    @Test
    fun rejectsUnpairedUtf16InsteadOfReplacingItDuringUtf8Encoding() {
        for (path in listOf(
            "\ud800", "\udfff", "a\ud800b", "a\udc00b", "\ud800/entry",
            "\ud800\ud800", "\udc00\udc00", "\ud83dX\ude00",
        )) {
            rejected { ToolchainProjectSnapshotPath.validate(path) }
        }
    }

    @Test
    fun countsPathLimitsInUtf8BytesIncludingFourByteSupplementaryScalars() {
        assertEquals("a".repeat(240), ToolchainProjectSnapshotPath.validate("a".repeat(240)))
        rejected { ToolchainProjectSnapshotPath.validate("a".repeat(241)) }
        assertEquals("\u4e2d".repeat(80), ToolchainProjectSnapshotPath.validate("\u4e2d".repeat(80)))
        rejected { ToolchainProjectSnapshotPath.validate("\u4e2d".repeat(80) + "a") }
        val supplementary = "\ud83d\ude00".repeat(60)
        assertEquals(supplementary, ToolchainProjectSnapshotPath.validate(supplementary))
        rejected { ToolchainProjectSnapshotPath.validate(supplementary + "a") }
        rejected { ToolchainProjectSnapshotPath.validate("\ud83d\ude00".repeat(61)) }
        // The frozen ban is C0 plus DEL, not an extra Unicode-category restriction.
        assertEquals("\u0080".repeat(120), ToolchainProjectSnapshotPath.validate("\u0080".repeat(120)))
        rejected { ToolchainProjectSnapshotPath.validate("\u0080".repeat(120) + "a") }
    }

    @Test
    fun countsEveryComponentIncludingTheFilename() {
        val exact = List(64) { "a" }.joinToString("/")
        assertEquals(exact, ToolchainProjectSnapshotPath.validate(exact))
        rejected { ToolchainProjectSnapshotPath.validate(List(65) { "a" }.joinToString("/")) }
    }

    @Test
    fun fileBytesAreCopiedOnConstructionAndEveryReadAndDigestIsFromTheOwnedBytes() {
        val original = byteArrayOf(97, 98, 99)
        val file = ToolchainProjectSnapshotFile("main.dart", original)
        original[0] = 0
        assertArrayEquals(byteArrayOf(97, 98, 99), file.copyBytes())
        val exposed = file.copyBytes()
        exposed.fill(0)
        assertArrayEquals(byteArrayOf(97, 98, 99), file.copyBytes())
        assertEquals(3L, file.entry.decodedBytes)
        assertEquals("main.dart", file.entry.path)
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", file.entry.sha256)
    }

    @Test
    fun inventoryAcceptsTheExactDecodedBudgetAndChecksAdditionWithoutOverflow() {
        val max = ToolchainProjectSnapshotLimits.MAX_DECODED_BYTES
        assertEquals(33554432L, max)
        val inventory = ToolchainProjectSnapshotInventory(listOf(entry("main.dart", max)))
        assertEquals(max, inventory.decodedBytes)
        assertEquals(1, inventory.regularFileCount)
        assertEquals(
            max,
            ToolchainProjectSnapshotInventory(
                listOf(entry("main.dart", max - 1), entry("lib/last.dart", 1)),
            ).decodedBytes,
        )
        rejected { ToolchainProjectSnapshotInventory(listOf(entry("main.dart", max), entry("last.dart", 1))) }
        rejected { entry(bytes = max + 1) }
        rejected { entry(bytes = Long.MAX_VALUE) }
        rejected { entry(bytes = Long.MIN_VALUE) }
        rejected { entry(bytes = -1) }
    }

    @Test
    fun byteBackedInputChecksTheEffectiveAggregateAfterOverlayReplacement() {
        val max = ToolchainProjectSnapshotLimits.MAX_DECODED_BYTES.toInt()
        val fullFile = ToolchainProjectSnapshotFile("main.dart", ByteArray(max))
        assertEquals(max.toLong(), ToolchainProjectSnapshotInput("main.dart", listOf(fullFile)).inventory.decodedBytes)
        rejected { ToolchainProjectSnapshotInput("main.dart", listOf(fullFile, file("extra", 1))) }
        val replaced = ToolchainProjectSnapshotInput(
            "main.dart", listOf(fullFile), listOf(file("main.dart", 1), file("extra", 2)),
        )
        assertEquals(2L, replaced.inventory.decodedBytes)
        rejected { ToolchainProjectSnapshotFile("too-large", ByteArray(max + 1)) }
    }

    @Test
    fun inventoryAccepts4096RegularFilesAndRejects4097() {
        val files = (0 until 4096).map { entry("file-$it", 0) }
        val inventory = ToolchainProjectSnapshotInventory(files)
        assertEquals(4096, inventory.regularFileCount)
        assertEquals(0L, inventory.decodedBytes)
        rejected { ToolchainProjectSnapshotInventory(files + entry("file-4096", 0)) }
    }

    @Test
    fun inventoryRejectsDuplicateAndFileDirectoryConflictsInEitherOrder() {
        rejected { ToolchainProjectSnapshotInventory(listOf(entry("main.dart"), entry("main.dart"))) }
        rejected { ToolchainProjectSnapshotInventory(listOf(entry("lib"), entry("lib/a.dart"))) }
        rejected { ToolchainProjectSnapshotInventory(listOf(entry("lib/a.dart"), entry("lib"))) }
        // A matching string prefix is not necessarily a directory ancestor.
        assertEquals(2, ToolchainProjectSnapshotInventory(listOf(entry("lib"), entry("library/a"))).regularFileCount)
    }

    @Test
    fun inventoryMetadataIsDetachedAndImmutableAndDigestsMustBeCanonical() {
        val input = mutableListOf(entry())
        val inventory = ToolchainProjectSnapshotInventory(input)
        input.clear()
        assertEquals(1, inventory.regularFileCount)
        immutable { (inventory.entries as MutableList<ToolchainProjectSnapshotEntry>).clear() }
        assertEquals(1, inventory.regularFileCount)
        for (bad in listOf("", "0".repeat(63), "0".repeat(65), "AB".repeat(32), "g".repeat(64))) {
            rejected { ToolchainProjectSnapshotEntry("main.dart", 0L, bad) }
        }
        val empty = ToolchainProjectSnapshotInventory(emptyList())
        assertEquals(0, empty.regularFileCount)
        assertEquals(0L, empty.decodedBytes)
    }

    @Test
    fun overlaysReplaceDiskBytesAndAddAnUnsavedEntryWithoutRetainingMutableCollections() {
        val disk = mutableListOf(file("main.dart", 1, 2, 3), file("lib/shared.dart", 4))
        val overlayBytes = byteArrayOf(9)
        val overlays = mutableListOf(
            ToolchainProjectSnapshotFile("main.dart", overlayBytes), file("bin/new.dart", 7, 8),
        )
        val input = ToolchainProjectSnapshotInput("bin/new.dart", disk, overlays)
        disk.clear()
        overlays.clear()
        overlayBytes[0] = 0
        assertEquals("bin/new.dart", input.entry)
        assertEquals(3, input.inventory.regularFileCount)
        assertEquals(4L, input.inventory.decodedBytes)
        assertArrayEquals(byteArrayOf(9), input.files.single { it.path == "main.dart" }.copyBytes())
        assertArrayEquals(byteArrayOf(4), input.files.single { it.path == "lib/shared.dart" }.copyBytes())
        immutable { (input.files as MutableList<ToolchainProjectSnapshotFile>).clear() }
        val returned = input.files.single { it.path == "bin/new.dart" }.copyBytes()
        returned.fill(0)
        assertArrayEquals(byteArrayOf(7, 8), input.files.single { it.path == "bin/new.dart" }.copyBytes())
    }

    @Test
    fun inputRejectsMissingEntryDuplicatesConflictsAndEffectiveFileCountOverflow() {
        rejected { ToolchainProjectSnapshotInput("main.dart", emptyList()) }
        rejected { ToolchainProjectSnapshotInput("main.dart", listOf(file("main.dart"), file("main.dart"))) }
        rejected { ToolchainProjectSnapshotInput("main.dart", listOf(file("main.dart")), listOf(file("x"), file("x"))) }
        rejected { ToolchainProjectSnapshotInput("lib/a", listOf(file("lib/a")), listOf(file("lib"))) }
        val exact = (0 until 4096).map { file("file-$it") }
        assertEquals(4096, ToolchainProjectSnapshotInput("file-0", exact, listOf(file("file-0", 1))).files.size)
        rejected { ToolchainProjectSnapshotInput("file-0", exact, listOf(file("file-4096"))) }
    }

    @Test
    fun leaseCannotReleaseEarlyAndOnlyCompleteMatchingSupervisorCleanupUnlocksIt() {
        val lease = lease()
        assertEquals(ToolchainProjectSnapshotLease.State.HELD, lease.state)
        assertFalse(lease.release(generation))
        // A process exit alone is not stdout/stderr EOF, closed stdin or fd cleanup.
        assertFalse(lease.confirmSupervisorCleanup(cleanup().copy(
            stdinClosed = false, stdoutDrained = false, stderrDrained = false, fileDescriptorsClosed = false,
        )))
        assertFalse(lease.release(generation))
        assertEquals(ToolchainProjectSnapshotLease.State.HELD, lease.state)
        assertTrue(lease.confirmSupervisorCleanup(cleanup()))
        assertEquals(ToolchainProjectSnapshotLease.State.CLEANUP_CONFIRMED, lease.state)
        assertTrue(lease.release(generation))
        assertEquals(ToolchainProjectSnapshotLease.State.RELEASED, lease.state)
        assertTrue(lease.release(generation))
        assertTrue(lease.confirmSupervisorCleanup(cleanup()))
        assertEquals(ToolchainProjectSnapshotLease.State.RELEASED, lease.state)
    }

    @Test
    fun everyCleanupFactIsRequiredAndPartialReportsCannotBeCombinedIntoConfirmation() {
        val lease = lease()
        val reports = listOf(
            cleanup().copy(processTreeStopped = false),
            cleanup().copy(stdinClosed = false),
            cleanup().copy(stdoutDrained = false),
            cleanup().copy(stderrDrained = false),
            cleanup().copy(fileDescriptorsClosed = false),
        )
        for (report in reports) {
            assertFalse(report.isComplete)
            assertFalse(lease.confirmSupervisorCleanup(report))
            assertFalse(lease.release(generation))
            assertEquals(ToolchainProjectSnapshotLease.State.HELD, lease.state)
        }
    }

    @Test
    fun staleGenerationCannotConfirmReleaseOrAffectAnotherLease() {
        val old = lease()
        val current = lease(generation + 1)
        assertFalse(current.confirmSupervisorCleanup(cleanup()))
        assertFalse(current.release(generation))
        assertFalse(old.confirmSupervisorCleanup(cleanup().copy(generation = generation + 1)))
        assertEquals(ToolchainProjectSnapshotLease.State.HELD, current.state)
        assertTrue(old.confirmSupervisorCleanup(cleanup()))
        assertFalse(old.release(generation + 1))
        assertEquals(ToolchainProjectSnapshotLease.State.CLEANUP_CONFIRMED, old.state)
        assertTrue(old.release(generation))
        assertEquals(ToolchainProjectSnapshotLease.State.HELD, current.state)
        assertFalse(old.confirmSupervisorCleanup(cleanup().copy(generation = generation + 1)))
        assertFalse(old.release(generation + 1))
    }

    @Test
    fun generationsMustBePositive() {
        for (invalid in listOf(0L, -1L, Long.MIN_VALUE)) {
            rejected { lease(invalid) }
            rejected { cleanup().copy(generation = invalid) }
        }
        assertEquals(Long.MAX_VALUE, lease(Long.MAX_VALUE).generation)
    }

    private fun entry(path: String = "main.dart", bytes: Long = 0L) =
        ToolchainProjectSnapshotEntry(path, bytes, digest)

    private fun file(path: String, vararg bytes: Byte) = ToolchainProjectSnapshotFile(path, bytes)

    private fun lease(value: Long = generation) =
        ToolchainProjectSnapshotLease(value, ToolchainProjectSnapshotInventory(listOf(entry())))

    private fun cleanup() = ToolchainProjectSnapshotCleanup(
        generation = generation,
        processTreeStopped = true,
        stdinClosed = true,
        stdoutDrained = true,
        stderrDrained = true,
        fileDescriptorsClosed = true,
    )

    private fun rejected(action: () -> Unit) {
        try {
            action()
            throw AssertionError("Invalid snapshot value must be rejected")
        } catch (_: IllegalArgumentException) {
            // Expected: no normalization, truncation or premature release.
        }
    }

    private fun immutable(action: () -> Unit) {
        try {
            action()
            throw AssertionError("Snapshot collection must be immutable")
        } catch (_: UnsupportedOperationException) {
            // The caller cannot mutate the owned collection through a cast.
        }
    }
}
