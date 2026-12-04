package com.azurekiln.qflistudio.toolchain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

class ToolchainPackageDiscoveryTest {
    private val host = "test.studio.host"
    private val extension = "test.toolchain.extension"
    private val signer = "ab".repeat(32)
    private val otherSigner = "cd".repeat(32)
    private val manifest = "ef".repeat(32)
    private val install = File(System.getProperty("java.io.tmpdir"), "qfli-unit1-package").canonicalFile
    private val base = File(install, "base.apk").path
    private val split = File(install, "split_config.arm64.apk").path
    private val native = File(install, "lib/arm64").path

    private class FactsSource : ToolchainPackageSource {
        val packages = mutableMapOf<String, InstalledPackageFacts>()
        val requests = mutableListOf<String>()
        var throwOn: String? = null

        override fun read(packageName: String): InstalledPackageFacts? {
            requests += packageName
            if (packageName == throwOn) throw SecurityException("PackageManager access denied")
            return packages[packageName]
        }
    }

    private fun facts() = InstalledPackageFacts(
        packageName = extension,
        longVersionCode = 10L,
        lastUpdateTime = 100L,
        currentSignerSha256 = listOf(signer),
        sourceDir = base,
        splitSourceDirs = listOf(split),
        nativeLibraryDir = native,
        toolchainManifestSha256 = manifest,
    )

    private fun source() = FactsSource().apply {
        packages[host] = facts().copy(
            packageName = host, sourceDir = null, splitSourceDirs = null,
            nativeLibraryDir = null, toolchainManifestSha256 = null,
        )
        packages[extension] = facts()
    }

    private fun discovery(source: FactsSource, allowlist: Set<String> = setOf(extension)) =
        ToolchainPackageDiscovery(source, allowlist, host)

    private fun success(result: PackageSnapshotResult): ToolchainPackageSnapshot {
        assertTrue("Expected identity snapshot, got $result", result is PackageSnapshotResult.Success)
        return (result as PackageSnapshotResult.Success).snapshot
    }

    private fun failure(reason: PackageSnapshotResult.Reason, result: PackageSnapshotResult) {
        assertEquals(PackageSnapshotResult.Failure(reason), result)
    }

    @Test
    fun capturesEveryIdentityFieldWithoutRequiringAHostManifest() {
        val source = source()
        val snapshot = success(discovery(source).capture(extension, "arm64-v8a"))
        assertEquals(extension, snapshot.packageName)
        assertEquals(10L, snapshot.longVersionCode)
        assertEquals(100L, snapshot.lastUpdateTime)
        assertEquals(listOf(signer), snapshot.currentSignerSha256)
        assertEquals(base, snapshot.sourceDir)
        assertEquals(listOf(split), snapshot.splitSourceDirs)
        assertEquals("arm64-v8a", snapshot.abi)
        assertEquals(native, snapshot.nativeLibraryDir)
        assertEquals(manifest, snapshot.toolchainManifestSha256)
        assertEquals(listOf(host, extension), source.requests)
    }

    @Test
    fun rejectsHostUnknownAndMalformedPackageSelectionsBeforeReadingFacts() {
        val source = source()
        val malformed = "test.toolchain/escape"
        val discovery = discovery(source, setOf(extension, host, malformed))
        failure(PackageSnapshotResult.Reason.HOST_PACKAGE_FORBIDDEN, discovery.capture(host, "arm64-v8a"))
        failure(PackageSnapshotResult.Reason.PACKAGE_NOT_ALLOWED, discovery.capture("test.unknown", "arm64-v8a"))
        failure(PackageSnapshotResult.Reason.PACKAGE_NOT_ALLOWED, discovery.capture(malformed, "arm64-v8a"))
        assertTrue(source.requests.isEmpty())
    }

    @Test
    fun acceptsExactDecodedPackageNamesWithinTheAmendmentFiveByteBounds() {
        // Discovery receives decoded names; JSON escape spelling belongs to wire-parser tests.
        val names = listOf(
            "a.b", "A.B0_", "com.Example_tool.V2", "a.class",
            "a." + "a".repeat(199),
            "a." + "a".repeat(220),
            "a." + "a".repeat(221),
        )
        for (name in names) {
            val source = source()
            source.packages[name] = facts().copy(packageName = name)
            val discovery = discovery(source, setOf(name))
            val snapshot = success(discovery.capture(name, "arm64-v8a"))
            assertEquals(name, snapshot.packageName)
            assertEquals(snapshot, success(discovery.recheck(snapshot)))
            assertEquals(listOf(host, name, host, name), source.requests)
        }
    }

    @Test
    fun rejectsInvalidDecodedPackageNamesEvenWhenAllowlistedBeforeReadingFacts() {
        val invalidNames = listOf(
            "", "a", "ab", "android", ".a", "a.", "a..b", ".", "..",
            "1a.b", "_a.b", "a.1b", "a._b", "a.\$b",
            "a.b-c", "a.b+c", "a/b", "a\\b", "a:b", "a.\"b", "a.%62",
            " a.b", "a.b ", "a. b", "a.b\t", "a.b\r", "a.b\n", "a.b\r\n",
            "a.b\u0000", "a.\u0000b", "a.b\u007f",
            "é.b", "a.中", "ａ.b", "a．b", "a.\u2028b", "a.\u2029b", "a.\uD83D\uDE00",
            "a." + "a".repeat(222),
            "a." + "a".repeat(254),
        )
        for (name in invalidNames) {
            val source = source()
            source.packages[name] = facts().copy(packageName = name)
            failure(PackageSnapshotResult.Reason.PACKAGE_NOT_ALLOWED,
                discovery(source, setOf(name)).capture(name, "arm64-v8a"))
            assertTrue(source.requests.isEmpty())
        }
    }

    @Test
    fun validPackageNamesStillRequireExactAllowlistAndInstalledIdentity() {
        val source = source()
        val selected = "a.B"
        val other = "a.b"
        source.packages[selected] = facts().copy(packageName = selected)
        source.packages[other] = facts().copy(packageName = other)
        val discovery = discovery(source, setOf(selected))

        failure(PackageSnapshotResult.Reason.PACKAGE_NOT_ALLOWED,
            discovery.capture(other, "arm64-v8a"))
        assertTrue(source.requests.isEmpty())

        val snapshot = success(discovery.capture(selected, "arm64-v8a"))
        assertEquals(selected, snapshot.packageName)
        source.packages[selected] = facts().copy(packageName = other)
        source.requests.clear()
        failure(PackageSnapshotResult.Reason.INVALID_PACKAGE_FACTS,
            discovery.capture(selected, "arm64-v8a"))
        assertEquals(listOf(host, selected), source.requests)
        source.requests.clear()
        failure(PackageSnapshotResult.Reason.PACKAGE_CHANGED, discovery.recheck(snapshot))
        assertEquals(listOf(host, selected), source.requests)
    }

    @Test
    fun recheckRejectsAnOverlongSnapshotNameBeforeReadingFacts() {
        val source = source()
        val name = "a." + "a".repeat(222)
        val snapshot = ToolchainPackageSnapshot(
            packageName = name,
            longVersionCode = 10L,
            lastUpdateTime = 100L,
            currentSignerSha256 = listOf(signer),
            sourceDir = base,
            splitSourceDirs = listOf(split),
            abi = "arm64-v8a",
            nativeLibraryDir = native,
            toolchainManifestSha256 = manifest,
        )
        failure(PackageSnapshotResult.Reason.PACKAGE_NOT_ALLOWED,
            discovery(source, setOf(name)).recheck(snapshot))
        assertTrue(source.requests.isEmpty())
    }

    @Test
    fun copiesInjectedAllowlistRatherThanGuessingCatalogIds() {
        val source = source()
        val allowed = mutableSetOf(extension)
        val discovery = discovery(source, allowed)
        allowed.clear()
        allowed += "test.other.extension"
        success(discovery.capture(extension, "arm64-v8a"))
        failure(PackageSnapshotResult.Reason.PACKAGE_NOT_ALLOWED,
            discovery.capture("test.other.extension", "arm64-v8a"))
    }

    @Test
    fun rejectsBlankOrUnsupportedSelectedAbiBeforeReadingFacts() {
        val source = source()
        val discovery = discovery(source)
        for (abi in listOf("", " ")) {
            failure(PackageSnapshotResult.Reason.INVALID_ABI, discovery.capture(extension, abi))
        }
        for (abi in listOf("armeabi-v7a", "x86", "ARM64-V8A", "../arm64-v8a")) {
            failure(PackageSnapshotResult.Reason.UNSUPPORTED_ABI, discovery.capture(extension, abi))
        }
        assertTrue(source.requests.isEmpty())
        success(discovery.capture(extension, "x86_64"))
    }

    @Test
    fun rejectsMissingOrMismatchedHostIdentityAndInvalidHostSigners() {
        val source = source()
        source.packages.remove(host)
        failure(PackageSnapshotResult.Reason.HOST_PACKAGE_UNAVAILABLE,
            discovery(source).capture(extension, "arm64-v8a"))
        val invalid = listOf(
            facts().copy(packageName = extension),
            facts().copy(packageName = host, currentSignerSha256 = null),
            facts().copy(packageName = host, currentSignerSha256 = emptyList()),
            facts().copy(packageName = host, currentSignerSha256 = listOf(signer, signer.uppercase(Locale.ROOT))),
        )
        for (hostFacts in invalid) {
            source.packages[host] = hostFacts
            failure(PackageSnapshotResult.Reason.HOST_SIGNING_INFO_UNAVAILABLE,
                discovery(source).capture(extension, "arm64-v8a"))
        }
    }

    @Test
    fun rejectsMissingExtensionAndIdentityOrVersionDisagreement() {
        val source = source()
        source.packages.remove(extension)
        failure(PackageSnapshotResult.Reason.PACKAGE_NOT_INSTALLED,
            discovery(source).capture(extension, "arm64-v8a"))
        for (invalid in listOf(
            facts().copy(packageName = "test.other.extension"),
            facts().copy(longVersionCode = 0L),
            facts().copy(longVersionCode = -1L),
            facts().copy(lastUpdateTime = -1L),
        )) {
            source.packages[extension] = invalid
            failure(PackageSnapshotResult.Reason.INVALID_PACKAGE_FACTS,
                discovery(source).capture(extension, "arm64-v8a"))
        }
    }

    @Test
    fun distinguishesMissingSigningInformationFromExactSetMismatch() {
        val source = source()
        for (invalid in listOf<List<String>?>(null, emptyList(), listOf("bad"),
            listOf(signer, signer.uppercase(Locale.ROOT)))) {
            source.packages[extension] = facts().copy(currentSignerSha256 = invalid)
            failure(PackageSnapshotResult.Reason.SIGNING_INFO_UNAVAILABLE,
                discovery(source).capture(extension, "arm64-v8a"))
        }
        for (different in listOf(listOf(otherSigner), listOf(signer, otherSigner))) {
            source.packages[extension] = facts().copy(currentSignerSha256 = different)
            failure(PackageSnapshotResult.Reason.SIGNER_SET_MISMATCH,
                discovery(source).capture(extension, "arm64-v8a"))
        }
    }

    @Test
    fun requiresCurrentMultiSignerCardinalityAndNormalizesHexCase() {
        val source = source()
        source.packages[host] = facts().copy(packageName = host, currentSignerSha256 = listOf(signer, otherSigner))
        failure(PackageSnapshotResult.Reason.SIGNER_SET_MISMATCH,
            discovery(source).capture(extension, "arm64-v8a"))
        source.packages[extension] = facts().copy(
            currentSignerSha256 = listOf(otherSigner.uppercase(Locale.ROOT), signer.uppercase(Locale.ROOT)),
            toolchainManifestSha256 = manifest.uppercase(Locale.ROOT),
        )
        val snapshot = success(discovery(source).capture(extension, "arm64-v8a"))
        assertEquals(listOf(signer, otherSigner).sorted(), snapshot.currentSignerSha256)
        assertEquals(manifest, snapshot.toolchainManifestSha256)
    }

    @Test
    fun requiresOneValidManifestIdentity() {
        val source = source()
        for (digest in listOf(null, "", "f".repeat(63), "g".repeat(64))) {
            source.packages[extension] = facts().copy(toolchainManifestSha256 = digest)
            failure(PackageSnapshotResult.Reason.MANIFEST_UNAVAILABLE,
                discovery(source).capture(extension, "arm64-v8a"))
        }
    }

    @Test
    fun canonicalizesBaseSplitsAndNativeDirectoryBeforeSnapshotting() {
        val source = source()
        source.packages[extension] = facts().copy(
            sourceDir = File(install, "unused/../base.apk").path,
            splitSourceDirs = listOf(File(install, "unused/../split_config.arm64.apk").path),
            nativeLibraryDir = File(install, "lib/unused/../arm64").path,
        )
        val snapshot = success(discovery(source).capture(extension, "arm64-v8a"))
        assertEquals(base, snapshot.sourceDir)
        assertEquals(listOf(split), snapshot.splitSourceDirs)
        assertEquals(native, snapshot.nativeLibraryDir)
        source.packages[extension] = facts()
        assertEquals(snapshot, success(discovery(source).recheck(snapshot)))
    }

    @Test
    fun rejectsAmbiguousApkPathsAndNativeContainmentEscapes() {
        val source = source()
        val invalid = listOf(
            facts().copy(sourceDir = null),
            facts().copy(sourceDir = "base.apk"),
            facts().copy(splitSourceDirs = null),
            facts().copy(splitSourceDirs = listOf("split.apk")),
            facts().copy(splitSourceDirs = listOf(base)),
            facts().copy(splitSourceDirs = listOf(split, File(install, "unused/../split_config.arm64.apk").path)),
            facts().copy(nativeLibraryDir = null),
            facts().copy(nativeLibraryDir = "lib/arm64"),
            facts().copy(nativeLibraryDir = install.path),
            facts().copy(nativeLibraryDir = install.path + "-escape/lib/arm64"),
            facts().copy(nativeLibraryDir = File(install, "lib/../../escape").path),
        )
        for (value in invalid) {
            source.packages[extension] = value
            failure(PackageSnapshotResult.Reason.INVALID_PACKAGE_FACTS,
                discovery(source).capture(extension, "arm64-v8a"))
        }
    }

    @Test
    fun recheckRejectsEveryChangedSnapshotFieldAndDoesNotRetarget() {
        val source = source()
        val discovery = discovery(source)
        val snapshot = success(discovery.capture(extension, "arm64-v8a"))
        val changed = listOf(
            facts().copy(packageName = "test.other.extension"),
            facts().copy(longVersionCode = 11L),
            facts().copy(lastUpdateTime = 101L),
            facts().copy(currentSignerSha256 = listOf(otherSigner)),
            facts().copy(sourceDir = File(install, "replacement.apk").path),
            facts().copy(splitSourceDirs = emptyList()),
            facts().copy(nativeLibraryDir = File(install, "lib/replacement").path),
            facts().copy(toolchainManifestSha256 = "12".repeat(32)),
            facts().copy(toolchainManifestSha256 = null),
            facts().copy(nativeLibraryDir = install.parentFile.path),
        )
        for (value in changed) {
            source.packages[extension] = value
            source.requests.clear()
            failure(PackageSnapshotResult.Reason.PACKAGE_CHANGED, discovery.recheck(snapshot))
            assertEquals(listOf(host, extension), source.requests)
        }
        source.packages.remove(extension)
        failure(PackageSnapshotResult.Reason.PACKAGE_CHANGED, discovery.recheck(snapshot))
        source.packages[extension] = facts()
        assertEquals(snapshot, success(discovery.recheck(snapshot)))
    }

    @Test
    fun recheckReauthenticatesTheHostCurrentSignerSet() {
        val source = source()
        val discovery = discovery(source)
        val snapshot = success(discovery.capture(extension, "arm64-v8a"))
        source.packages[host] = facts().copy(packageName = host, currentSignerSha256 = listOf(otherSigner))
        failure(PackageSnapshotResult.Reason.PACKAGE_CHANGED, discovery.recheck(snapshot))
        source.packages[host] = facts().copy(packageName = host, currentSignerSha256 = null)
        failure(PackageSnapshotResult.Reason.HOST_SIGNING_INFO_UNAVAILABLE, discovery.recheck(snapshot))
        source.packages.remove(host)
        failure(PackageSnapshotResult.Reason.HOST_PACKAGE_UNAVAILABLE, discovery.recheck(snapshot))
    }

    @Test
    fun factsReadExceptionsFailClosedDuringCaptureAndRecheck() {
        val source = source()
        val discovery = discovery(source)
        val snapshot = success(discovery.capture(extension, "arm64-v8a"))
        for (packageName in listOf(host, extension)) {
            source.throwOn = packageName
            failure(PackageSnapshotResult.Reason.SOURCE_READ_FAILED, discovery.capture(extension, "arm64-v8a"))
            failure(PackageSnapshotResult.Reason.SOURCE_READ_FAILED, discovery.recheck(snapshot))
        }
    }

    @Test
    fun capturedListsCannotBeChangedThroughTheFactSource() {
        val source = source()
        val signers = mutableListOf(signer)
        val splits = mutableListOf(split)
        source.packages[extension] = facts().copy(currentSignerSha256 = signers, splitSourceDirs = splits)
        val snapshot = success(discovery(source).capture(extension, "arm64-v8a"))
        signers.clear()
        splits.clear()
        assertEquals(listOf(signer), snapshot.currentSignerSha256)
        assertEquals(listOf(split), snapshot.splitSourceDirs)
    }
}
