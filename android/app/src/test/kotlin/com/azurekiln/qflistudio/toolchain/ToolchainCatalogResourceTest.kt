package com.azurekiln.qflistudio.toolchain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream

class ToolchainCatalogResourceTest {
    private val host = "test.studio.host"
    private val install = File(System.getProperty("java.io.tmpdir"), "qfli-unit2-catalog").canonicalFile
    private val native = File(install, "lib/arm64").path
    private val signer = "ab".repeat(32)

    private fun bundled(): InputStream = ByteArrayInputStream(
        File("src/main/resources/qfli-toolchain/catalog.json").readBytes(),
    )

    private fun catalogBytes(text: String) = ByteArrayInputStream(text.toByteArray(Charsets.UTF_8))

    private fun row(index: Int): String =
        """{"id":"qflistudio-p$index","primaryLanguage":"lang$index",""" +
            """"androidExtensionId":"com.azurekiln.qfli.p$index.toolchain","ohosBundleName":"com.azurekiln.qfli.p$index"}"""

    private fun document(rows: List<String>): String =
        """{"schema":1,"products":[${rows.joinToString(",")}]}"""

    @Test
    fun readsAllElevenExtensionIdsFromBundledCatalog() {
        val ids = ToolchainCatalogResource.extensionPackageIds(bundled())
        assertEquals(11, ids.size)
        assertTrue("com.azurekiln.qfli.script.toolchain" in ids)
        assertTrue("com.azurekiln.qfli.pyflow.toolchain" in ids)
        assertTrue(ids.none { it == "com.azurekiln.qfli.lua.toolchain" })
        assertEquals(11, ToolchainCatalogResource.extensionPackageIds { bundled() }.size)
    }

    @Test
    fun missingOrMalformedCatalogFailsClosedToEmpty() {
        assertTrue(ToolchainCatalogResource.extensionPackageIds(ByteArrayInputStream(ByteArray(0))).isEmpty())
        assertTrue(ToolchainCatalogResource.extensionPackageIds(catalogBytes("not json")).isEmpty())
        assertTrue(ToolchainCatalogResource.extensionPackageIds(catalogBytes("""{"schema":2,"products":[]}""")).isEmpty())
        assertTrue(
            ToolchainCatalogResource.extensionPackageIds(
                catalogBytes("""{"schema":1,"products":[],"extra":true}"""),
            ).isEmpty(),
        )
        assertTrue(ToolchainCatalogResource.extensionPackageIds { null }.isEmpty())
        assertTrue(
            ToolchainCatalogResource.extensionPackageIds { throw IllegalStateException("gone") }.isEmpty(),
        )
    }

    @Test
    fun rejectsWrongCardinalityDuplicateOrInvalidIds() {
        val valid = List(11) { row(it) }
        assertEquals(11, ToolchainCatalogResource.extensionPackageIds(catalogBytes(document(valid))).size)
        assertTrue(ToolchainCatalogResource.extensionPackageIds(catalogBytes(document(valid.take(10)))).isEmpty())

        val duplicate = valid.dropLast(1) + valid.first()
        assertTrue(ToolchainCatalogResource.extensionPackageIds(catalogBytes(document(duplicate))).isEmpty())

        val duplicateLanguage = valid.dropLast(1) + valid.first().replace("qflistudio-p0", "qflistudio-p0b")
        assertTrue(ToolchainCatalogResource.extensionPackageIds(catalogBytes(document(duplicateLanguage))).isEmpty())

        val badIds = listOf(
            "com.azurekiln.qfli.p0.toolchain/../x",
            "org.example.p0.toolchain",
            "com.azurekiln.qfli.p0.other",
            "com.azurekiln.qfli.p 0.toolchain",
            "com.azurekiln.qfli.other.toolchain",
        )
        for (badId in badIds) {
            val broken = valid.dropLast(1) + valid.first()
                .replace("com.azurekiln.qfli.p0.toolchain", badId)
            assertTrue("must reject $badId", ToolchainCatalogResource.extensionPackageIds(catalogBytes(document(broken))).isEmpty())
        }

        val extraKey = valid.dropLast(1) + valid.first().replace("}", ",\"extra\":\"x\"}")
        assertTrue(ToolchainCatalogResource.extensionPackageIds(catalogBytes(document(extraKey))).isEmpty())

        val wrongType = valid.dropLast(1) + valid.first().replace("\"ohosBundleName\"", "\"ohosBundleName\":1,\"x\"")
        assertTrue(ToolchainCatalogResource.extensionPackageIds(catalogBytes(document(wrongType))).isEmpty())
    }

    @Test
    fun discoveryAllowlistComesOnlyFromCatalog() {
        val hostFacts = InstalledPackageFacts(
            packageName = host,
            longVersionCode = 1L,
            lastUpdateTime = 1L,
            currentSignerSha256 = listOf(signer),
            sourceDir = null,
            splitSourceDirs = null,
            nativeLibraryDir = null,
            toolchainManifestSha256 = null,
        )
        val extensionFacts = hostFacts.copy(
            packageName = "com.azurekiln.qfli.java.toolchain",
            currentSignerSha256 = listOf(signer),
            sourceDir = File(install, "base.apk").path,
            splitSourceDirs = emptyList(),
            nativeLibraryDir = native,
            toolchainManifestSha256 = "ef".repeat(32),
        )
        val read = mutableListOf<String>()
        val source = ToolchainPackageSource { packageName ->
            read += packageName
            when (packageName) {
                host -> hostFacts
                extensionFacts.packageName -> extensionFacts
                else -> null
            }
        }
        val discovery = coreToolchainDiscovery(source, host) { bundled() }
        val result = discovery.capture(extensionFacts.packageName, "arm64-v8a")
        assertTrue("catalog-listed extension must be captured: $result", result is PackageSnapshotResult.Success)
        assertEquals(listOf(host, extensionFacts.packageName), read)

        val unknown = coreToolchainDiscovery(source, host) { null }
            .capture(extensionFacts.packageName, "arm64-v8a")
        assertEquals(PackageSnapshotResult.Failure(PackageSnapshotResult.Reason.PACKAGE_NOT_ALLOWED), unknown)
        assertEquals(listOf(host, extensionFacts.packageName), read)
    }
}
