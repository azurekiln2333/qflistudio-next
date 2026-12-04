package com.azurekiln.qflistudio.toolchain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files

class ToolchainPackageSnapshotTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val root = File(System.getProperty("java.io.tmpdir"), "qfli-unit1-install").absoluteFile
    private val signer = "ab".repeat(32)

    @Test
    fun canonicalizesAbsolutePathsAndRejectsInvalidPaths() {
        val expected = File(root, "base.apk").canonicalPath
        assertEquals(expected, canonicalPackagePath(File(root, "unused/../base.apk").path))
        for (path in listOf(null, "", " ", "relative/base.apk", "bad\u0000path")) {
            assertNull(canonicalPackagePath(path))
        }
    }

    @Test
    fun acceptsOnlyNativeDirectoriesStrictlyInsideTheInstalledBaseDirectory() {
        val source = File(root, "base.apk").path
        val native = File(root, "lib/arm64").path
        assertEquals(File(native).canonicalPath, canonicalNativeLibraryDir(source, native))
        assertNull(canonicalNativeLibraryDir(source, root.path))
        assertNull(canonicalNativeLibraryDir(source, root.parentFile.path))
        assertNull(canonicalNativeLibraryDir(source, root.path + "-other/lib/arm64"))
        assertNull(canonicalNativeLibraryDir(source, File(root, "lib/../../escape").path))
        assertNull(canonicalNativeLibraryDir(source, "relative/lib"))
        assertNull(canonicalNativeLibraryDir("relative/base.apk", native))
        val filesystemRoot = root.toPath().root.toFile()
        assertNull(canonicalNativeLibraryDir(File(filesystemRoot, "base.apk").path, native))
    }

    @Test
    fun resolvesSymlinksBeforeNativeContainment() {
        val install = temporaryFolder.newFolder("install")
        val native = File(install, "lib/arm64").apply { mkdirs() }
        val outside = temporaryFolder.newFolder("outside")
        val insideAlias = File(install, "native-alias")
        val escapeAlias = File(install, "escape-alias")
        Files.createSymbolicLink(insideAlias.toPath(), native.toPath())
        Files.createSymbolicLink(escapeAlias.toPath(), outside.toPath())
        val source = File(install, "base.apk").path
        assertEquals(native.canonicalPath, canonicalNativeLibraryDir(source, insideAlias.path))
        assertNull(canonicalNativeLibraryDir(source, escapeAlias.path))
    }

    @Test
    fun snapshotDetachesListsAndExposesNoMutableList() {
        val signers = mutableListOf(signer)
        val splits = mutableListOf(File(root, "split.apk").path)
        val snapshot = snapshot(signers, splits)
        signers.clear()
        splits.clear()
        assertEquals(listOf(signer), snapshot.currentSignerSha256)
        assertEquals(1, snapshot.splitSourceDirs.size)
        assertImmutable(snapshot.currentSignerSha256)
        assertImmutable(snapshot.splitSourceDirs)
    }

    @Test
    fun valueIdentityIncludesEveryPinnedFact() {
        val original = snapshot()
        val same = snapshot()
        assertEquals(original, same)
        assertEquals(original.hashCode(), same.hashCode())
        val changed = listOf(
            snapshot(packageName = "test.toolchain.other"),
            snapshot(version = 2L),
            snapshot(updateTime = 3L),
            snapshot(signers = listOf("cd".repeat(32))),
            snapshot(source = File(root, "other.apk").path),
            snapshot(splits = listOf(File(root, "split.apk").path)),
            snapshot(abi = "x86_64"),
            snapshot(native = File(root, "lib/other").path),
            snapshot(manifest = "ef".repeat(32)),
        )
        for (value in changed) assertNotEquals(original, value)
    }

    private fun snapshot(
        signers: List<String> = listOf(signer),
        splits: List<String> = emptyList(),
        packageName: String = "test.toolchain.extension",
        version: Long = 1L,
        updateTime: Long = 2L,
        source: String = File(root, "base.apk").path,
        abi: String = "arm64-v8a",
        native: String = File(root, "lib/arm64").path,
        manifest: String = "01".repeat(32),
    ) = ToolchainPackageSnapshot(packageName, version, updateTime, signers, source, splits, abi, native, manifest)

    private fun assertImmutable(values: List<String>) {
        val before = values.toList()
        try {
            (values as MutableList<String>).clear()
            throw AssertionError("Snapshot list must be immutable")
        } catch (_: UnsupportedOperationException) {
            assertEquals(before, values)
        }
    }
}
