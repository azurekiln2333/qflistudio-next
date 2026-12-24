package com.azurekiln.qflistudio.toolchain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolchainPackageMetadataTest {
    private fun bundle(
        commands: String = """{"java":{"file":"libjava.so","kind":"pie"}}""",
    ): Map<String, String> = linkedMapOf(
        ToolchainPackageMetadata.PROTOCOL_KEY to "qfli-toolchain/1",
        ToolchainPackageMetadata.LANGUAGE_KEY to "java",
        ToolchainPackageMetadata.VERSION_KEY to "21.0.1",
        ToolchainPackageMetadata.ACTIONS_KEY to """["compile","run"]""",
        ToolchainPackageMetadata.COMMANDS_KEY to commands,
        ToolchainPackageMetadata.ASSETS_VERSION_KEY to "assets-1",
        ToolchainPackageMetadata.MANIFEST_KEY to "qfli-toolchain/manifest.json",
    )

    @Test
    fun readsSevenKnownKeys() {
        val metadata = ToolchainPackageMetadata.from(bundle())
        assertNotNull(metadata)
        assertEquals("java", metadata!!.language)
        assertEquals("21.0.1", metadata.version)
        assertEquals("assets-1", metadata.assetsVersion)
        assertTrue(metadata.hasProtocol)
    }

    @Test
    fun rejectsMissingExtraOrMalformedValues() {
        assertNull(ToolchainPackageMetadata.from(null))
        assertNull(ToolchainPackageMetadata.from(bundle().minus(ToolchainPackageMetadata.VERSION_KEY)))
        assertNull(ToolchainPackageMetadata.from(bundle() + ("unexpected" to "x")))
        assertNull(
            ToolchainPackageMetadata.from(bundle() + (ToolchainPackageMetadata.VERSION_KEY to "v\n")),
        )
        assertNull(
            ToolchainPackageMetadata.from(bundle() + (ToolchainPackageMetadata.VERSION_KEY to "v".repeat(129))),
        )
        assertNull(
            ToolchainPackageMetadata.from(bundle() + (ToolchainPackageMetadata.ASSETS_VERSION_KEY to "-bad")),
        )
        assertNull(
            ToolchainPackageMetadata.from(bundle() + (ToolchainPackageMetadata.PROTOCOL_KEY to "qfli-toolchain/2")),
        )
        assertNull(
            ToolchainPackageMetadata.from(bundle() + (ToolchainPackageMetadata.LANGUAGE_KEY to "Java")),
        )
        assertNull(
            ToolchainPackageMetadata.from(bundle() + (ToolchainPackageMetadata.MANIFEST_KEY to "../manifest.json")),
        )
        val huge = bundle() + (ToolchainPackageMetadata.ACTIONS_KEY to "x".repeat(16 * 1024 + 1))
        assertNull(ToolchainPackageMetadata.from(huge))
    }

    @Test
    fun parsesCommandsAndRejectsBadGrammar() {
        val parsed = ToolchainPackageMetadata.parseCommands(
            """{"javac":{"file":"libjavac.so","kind":"pie"},"python":{"file":"libqfli_python.so","kind":"pie"}}""",
        )
        assertEquals(mapOf("javac" to "libjavac.so", "python" to "libqfli_python.so"), parsed)
        assertEquals(emptyMap<String, String>(), ToolchainPackageMetadata.parseCommands("{}"))
        assertNull(ToolchainPackageMetadata.parseCommands("[]"))
        assertNull(ToolchainPackageMetadata.parseCommands("""{"Bad":{"file":"libbad.so","kind":"pie"}}"""))
        assertNull(ToolchainPackageMetadata.parseCommands("""{"java":{"file":"../libjava.so","kind":"pie"}}"""))
        assertNull(ToolchainPackageMetadata.parseCommands("""{"java":{"file":"libjava.so","kind":"pie"},"java":{"file":"libjava2.so","kind":"pie"}}"""))
        assertNull(ToolchainPackageMetadata.parseCommands("""{"java":{"file":"libjava.so","kind":"pie"},"java2":{"file":"libjava.so","kind":"pie"}}"""))
    }

    @Test
    fun buildsRegistrySnapshotOnlyFromValidatedPieTargets() {
        val lease = ToolchainLease("com.azurekiln.qfli.java.toolchain", "7", "arm64-v8a", "ab".repeat(32))
        val dir = "/data/app/~~1/com.azurekiln.qfli.java.toolchain/lib/arm64"
        val inventory = listOf(
            ToolchainCommandNativeFile("libqfli_toolchain.so", "arm64-v8a", "pie"),
            ToolchainCommandNativeFile("libjava.so", "arm64-v8a", "pie"),
            ToolchainCommandNativeFile("libjava.so", "x86_64", "pie"),
            ToolchainCommandNativeFile("libjvm.so", "arm64-v8a", "shared"),
        )
        val snapshot = ToolchainRegistrySnapshots.build(
            lease = lease,
            nativeLibraryDirectory = dir,
            commandsMetadataJson = """{"java":{"file":"libjava.so","kind":"pie"}}""",
            nativeFiles = inventory,
        )
        assertNotNull(snapshot)
        assertEquals(setOf("java"), snapshot!!.commands.keys)
        assertEquals("libjava.so", snapshot.commands.getValue("java").file)

        // Missing target, shared target or wrong ABI all fail the whole snapshot.
        for (bad in listOf(
            """{"java":{"file":"libmissing.so","kind":"pie"}}""",
            """{"jvm":{"file":"libjvm.so","kind":"pie"}}""",
        )) {
            assertNull(
                ToolchainRegistrySnapshots.build(lease, dir, bad, inventory),
            )
        }
        val x86Lease = lease.copy(abi = "x86_64", packageName = "com.azurekiln.qfli.java.toolchain")
        assertNotNull(
            ToolchainRegistrySnapshots.build(
                x86Lease, dir, """{"java":{"file":"libjava.so","kind":"pie"}}""", inventory,
            ),
        )
        assertNull(
            ToolchainRegistrySnapshots.build(
                x86Lease, dir, """{"jvm":{"file":"libjvm.so","kind":"pie"}}""", inventory,
            ),
        )

        val registry = ToolchainCommandRegistry(emptyList())
        registry.replaceSnapshots(listOf(snapshot))
        assertTrue(registry.resolve(listOf("java", "-version")).isExternal)
        assertEquals("$dir/libjava.so", registry.resolve(listOf("java")).executablePath)
        assertThrows(ToolchainCommandSnapshotException::class.java) {
            ToolchainCommandRegistry(emptyList()).replaceSnapshots(
                listOf(
                    ToolchainRegistrySnapshots.build(
                        lease, "relative/native", """{"java":{"file":"libjava.so","kind":"pie"}}""", inventory,
                    )!!,
                ),
            )
        }
    }

    @Test
    fun duplicateSnapshotForSamePackageIsRejectedWithoutAlteringState() {
        val registry = ToolchainCommandRegistry(emptyList())
        val lease = ToolchainLease("com.azurekiln.qfli.java.toolchain", "1", "arm64-v8a", "ab".repeat(32))
        val inventory = listOf(ToolchainCommandNativeFile("libjava.so", "arm64-v8a", "pie"))
        val snapshot = ToolchainRegistrySnapshots.build(
            lease, "/data/app/x/lib/arm64", """{"java":{"file":"libjava.so","kind":"pie"}}""", inventory,
        )!!
        registry.replaceSnapshots(listOf(snapshot))
        assertThrows(ToolchainCommandSnapshotException::class.java) {
            registry.replaceSnapshots(listOf(snapshot, snapshot))
        }
        assertTrue(registry.resolve(listOf("java")).isExternal)
    }
}
