package com.azurekiln.qflistudio.toolchain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

class ToolchainRegistryManifestTest {
    @Test
    fun everyCatalogPackageIsQueryable() {
        val expected = listOf(
            "com.azurekiln.qfli.cpp.toolchain",
            "com.azurekiln.qfli.dart.toolchain",
            "com.azurekiln.qfli.go.toolchain",
            "com.azurekiln.qfli.java.toolchain",
            "com.azurekiln.qfli.json.toolchain",
            "com.azurekiln.qfli.script.toolchain",
            "com.azurekiln.qfli.note.toolchain",
            "com.azurekiln.qfli.pyflow.toolchain",
            "com.azurekiln.qfli.rust.toolchain",
            "com.azurekiln.qfli.sql.toolchain",
            "com.azurekiln.qfli.web.toolchain",
        )
        val manifest = File("src/main/AndroidManifest.xml").readText(StandardCharsets.UTF_8)
        val queried = QUERY_PACKAGE.findAll(manifest).map { it.groupValues[1] }.toList()
        assertEquals(expected, queried)
        assertTrue(manifest.contains("android.intent.action.PROCESS_TEXT"))
    }

    @Test
    fun androidQueriesMatchCoreCatalog() {
        val core = File("../../$CORE_CATALOG_RELATIVE_PATH")
        assertTrue("Core catalog checkout missing: ${core.canonicalPath}", core.isFile)
        val coreIds = CATALOG_EXTENSION_ID.findAll(core.readText(StandardCharsets.UTF_8))
            .map { it.groupValues[1] }
            .toList()
        val manifest = File("src/main/AndroidManifest.xml").readText(StandardCharsets.UTF_8)
        val queried = QUERY_PACKAGE.findAll(manifest).map { it.groupValues[1] }.toList()
        assertEquals(coreIds.toSet(), queried.toSet())
        assertEquals(11, queried.size)
    }

    @Test
    fun bundledCoreCatalogIsCurrent() {
        val parsed = ToolchainStrictJson.parse(
            File("src/main/resources/qfli-toolchain/catalog.json").readBytes(),
            ToolchainStrictJsonLimits(maxBytes = 64 * 1024, maxDepth = 8, maxNodes = 4096, rejectNul = true),
        ) as ToolchainStrictJsonParseResult.Success
        val root = parsed.value as ToolchainStrictJsonValue.ObjectValue
        assertEquals(setOf("schema", "products"), root.members.keys)
        assertEquals(1L, (root.members.getValue("schema") as ToolchainStrictJsonValue.IntegerValue).value)
        val rows = (root.members.getValue("products") as ToolchainStrictJsonValue.ArrayValue).values
        assertEquals(11, rows.size)

        val current = File("../../$CORE_CATALOG_RELATIVE_PATH")
        if (!current.isFile) return
        val coreIds = CATALOG_EXTENSION_ID.findAll(current.readText(StandardCharsets.UTF_8))
            .map { it.groupValues[1] }
            .toList()
        val bundledIds = rows.map { row ->
            val members = (row as ToolchainStrictJsonValue.ObjectValue).members
            assertEquals(setOf("id", "primaryLanguage", "androidExtensionId", "ohosBundleName"), members.keys)
            (members.getValue("androidExtensionId") as ToolchainStrictJsonValue.StringValue).value
        }
        assertEquals(coreIds, bundledIds)
        val sha256 = MessageDigest.getInstance("SHA-256")
            .digest(File("src/main/resources/qfli-toolchain/catalog.json").readBytes())
            .joinToString("") { "%02x".format(it) }
        assertEquals(64, sha256.length)
    }

    private companion object {
        val QUERY_PACKAGE = Regex("""<package\s+android:name="([^"]+)"""")
        val CATALOG_EXTENSION_ID = Regex("""'androidExtensionId':\s*'([^']+)'""")
        const val CORE_CATALOG_RELATIVE_PATH = "qflistudio-core/lib/interop/src/toolchain_products.g.dart"
    }
}
