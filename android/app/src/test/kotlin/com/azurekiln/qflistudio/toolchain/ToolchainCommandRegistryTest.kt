package com.azurekiln.qflistudio.toolchain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ToolchainCommandRegistryTest {
    private fun lease(
        packageName: String,
        version: String = "1",
        abi: String = "arm64-v8a",
    ) = ToolchainLease(
        packageName = packageName,
        longVersionCode = version,
        abi = abi,
        manifestSha256 = "ab".repeat(32),
    )

    private fun snapshot(
        packageName: String,
        commands: Map<String, String>,
        kind: String = "pie",
        abi: String = "arm64-v8a",
    ): ToolchainCommandSnapshot {
        val dir = File(System.getProperty("java.io.tmpdir"), "qfli-unit3-native/$packageName/lib/$abi").path
        val files = commands.values.map { ToolchainCommandNativeFile(file = it, abi = abi, kind = kind) }
        return ToolchainCommandSnapshot(
            lease = lease(packageName, abi = abi),
            nativeLibraryDirectory = dir,
            commands = commands.mapValues { (_, file) -> ToolchainCommand(file = file, kind = "pie") },
            nativeFiles = files,
        )
    }

    @Test
    fun resolvesPayloadFreeRegisteredCommands() {
        val registry = ToolchainCommandRegistry(builtinCommands = listOf("cd", "echo"))
        registry.replaceSnapshots(
            listOf(
                snapshot(
                    "com.azurekiln.qfli.java.toolchain",
                    mapOf("javac" to "libjavac.so", "java" to "libjava.so"),
                ),
                snapshot("com.azurekiln.qfli.pyflow.toolchain", mapOf("python" to "libqfli_python.so")),
            ),
        )
        val javac = registry.resolve(listOf("javac", "-d", "out", "Main.java"))
        assertTrue(javac.isExternal)
        assertEquals("javac", javac.commandName)
        assertEquals(listOf("javac", "-d", "out", "Main.java"), javac.argv)
        assertEquals(
            File(System.getProperty("java.io.tmpdir"), "qfli-unit3-native/com.azurekiln.qfli.java.toolchain/lib/arm64-v8a/libjavac.so").path,
            javac.executablePath,
        )
        assertEquals("com.azurekiln.qfli.java.toolchain", javac.lease?.packageName)
        assertTrue(javac.conflictingPackages.isEmpty())

        val python = registry.resolve(listOf("python", "-c", "print(1)"))
        assertTrue(python.isExternal)
        assertTrue(python.executablePath!!.endsWith("/com.azurekiln.qfli.pyflow.toolchain/lib/arm64-v8a/libqfli_python.so"))
    }

    @Test
    fun builtinsAndGrammarTakePrecedenceOverExternalNames() {
        val registry = ToolchainCommandRegistry(builtinCommands = listOf("cd"))
        registry.replaceSnapshots(
            listOf(snapshot("com.azurekiln.qfli.script.toolchain", mapOf("cd" to "libcd.so", "lua" to "liblua.so"))),
        )
        assertEquals(ToolchainCommandResolutionKind.builtin, registry.resolve(listOf("cd", "/tmp")).kind)
        assertNull(registry.resolve(listOf("cd", "/tmp")).executablePath)
        assertEquals(ToolchainCommandResolutionKind.unsupported, registry.resolve(listOf("Lua")).kind)
        assertEquals(ToolchainCommandResolutionKind.unsupported, registry.resolve(listOf("no-such-command")).kind)
        assertEquals(ToolchainCommandResolutionKind.invalidInvocation, registry.resolve(emptyList()).kind)
        assertEquals(
            ToolchainCommandResolutionKind.invalidInvocation,
            registry.resolve(listOf("lua", "a\u0000b")).kind,
        )
        assertEquals(ToolchainCommandResolutionKind.unsupported, registry.resolve(listOf("sh", "-c", "lua")).kind)
    }

    @Test
    fun duplicatePublicNamesFromDifferentPackagesConflictAndNeitherResolves() {
        val registry = ToolchainCommandRegistry(builtinCommands = emptyList())
        registry.replaceSnapshots(
            listOf(
                snapshot("com.azurekiln.qfli.java.toolchain", mapOf("java" to "libjava.so", "javac" to "libjavac.so")),
                snapshot("com.azurekiln.qfli.dart.toolchain", mapOf("java" to "libdartjava.so")),
            ),
        )
        val conflict = registry.resolve(listOf("java", "-version"))
        assertEquals(ToolchainCommandResolutionKind.conflict, conflict.kind)
        assertFalse(conflict.isExternal)
        assertNull(conflict.executablePath)
        assertNull(conflict.lease)
        assertEquals(
            listOf("com.azurekiln.qfli.dart.toolchain", "com.azurekiln.qfli.java.toolchain"),
            conflict.conflictingPackages,
        )
        assertEquals(setOf("java"), registry.conflictingNames)
        assertTrue(registry.resolve(listOf("javac")).isExternal)

        // Removing either contributor restores the remaining package's resolution.
        registry.removeSnapshot("com.azurekiln.qfli.dart.toolchain")
        val restored = registry.resolve(listOf("java"))
        assertTrue(restored.isExternal)
        assertEquals("com.azurekiln.qfli.java.toolchain", restored.lease?.packageName)
        assertTrue(registry.conflictingNames.isEmpty())
    }

    @Test
    fun sharedAndDataTargetsNeverResolveAsCommands() {
        for (kind in listOf("shared", "data")) {
            val registry = ToolchainCommandRegistry(builtinCommands = emptyList())
            val error = runCatching {
                registry.replaceSnapshots(
                    listOf(snapshot("com.azurekiln.qfli.python.toolchain", mapOf("python" to "libqfli_py.so"), kind = kind)),
                )
            }.exceptionOrNull()
            assertTrue("$kind must be rejected", error is ToolchainCommandSnapshotException)
            assertEquals(ToolchainCommandResolutionKind.unsupported, registry.resolve(listOf("python")).kind)
        }
    }

    @Test
    fun unadvertisedSharedLibraryKindIsRejectedEvenWhenInventorySaysPie() {
        val dir = File(System.getProperty("java.io.tmpdir"), "qfli-unit3-kind/lib/x86_64").path
        val registry = ToolchainCommandRegistry(builtinCommands = emptyList())
        val error = runCatching {
            registry.replaceSnapshots(
                listOf(
                    ToolchainCommandSnapshot(
                        lease = lease("com.azurekiln.qfli.python.toolchain", abi = "x86_64"),
                        nativeLibraryDirectory = dir,
                        commands = mapOf("python" to ToolchainCommand("libqfli_py.so", "shared")),
                        nativeFiles = listOf(ToolchainCommandNativeFile("libqfli_py.so", "x86_64", "pie")),
                    ),
                ),
            )
        }.exceptionOrNull()
        assertTrue(error is ToolchainCommandSnapshotException)
    }

    @Test
    fun rejectsInvalidDirectoriesDeliveriesAndWrongAbiInventory() {
        fun failing(build: () -> ToolchainCommandSnapshot) {
            val registry = ToolchainCommandRegistry(builtinCommands = emptyList())
            val error = runCatching { registry.replaceSnapshots(listOf(build())) }.exceptionOrNull()
            assertTrue("expected rejection, got $error", error is ToolchainCommandSnapshotException)
        }
        failing {
            snapshot("com.azurekiln.qfli.web.toolchain", mapOf("nginx" to "libnginx.so")).let {
                ToolchainCommandSnapshot(
                    lease = it.lease,
                    nativeLibraryDirectory = "relative/lib",
                    commands = it.commands,
                    nativeFiles = it.nativeFiles,
                )
            }
        }
        failing {
            snapshot("com.azurekiln.qfli.web.toolchain", mapOf("nginx" to "libnginx.so")).let {
                ToolchainCommandSnapshot(
                    lease = it.lease,
                    nativeLibraryDirectory = "/data/app/lib/../other",
                    commands = it.commands,
                    nativeFiles = it.nativeFiles,
                )
            }
        }
        failing { snapshot("com.azurekiln.qfli.web.toolchain", mapOf("Bad Name" to "libnginx.so")) }
        failing { snapshot("com.azurekiln.qfli.web.toolchain", mapOf("nginx" to "nginx")) }
        failing { snapshot("com.azurekiln.qfli.web.toolchain", mapOf("nginx" to "../libnginx.so")) }
        failing { snapshot("com.azurekiln.qfli.web.toolchain", mapOf("nginx" to "libnginx.so"), abi = "x86_64") }
        failing {
            val valid = snapshot("com.azurekiln.qfli.web.toolchain", mapOf("nginx" to "libnginx.so"))
            ToolchainCommandSnapshot(
                lease = valid.lease,
                nativeLibraryDirectory = valid.nativeLibraryDirectory,
                commands = valid.commands,
                nativeFiles = valid.nativeFiles + ToolchainCommandNativeFile("libnginx.so", "arm64-v8a", "pie"),
            )
        }
    }

    @Test
    fun updateSnapshotReplacesSamePackageAtomicallyAndKeepsOthers() {
        val registry = ToolchainCommandRegistry(builtinCommands = emptyList())
        registry.replaceSnapshots(
            listOf(
                snapshot("com.azurekiln.qfli.java.toolchain", mapOf("java" to "libjava.so")),
                snapshot("com.azurekiln.qfli.go.toolchain", mapOf("go" to "libgo.so")),
            ),
        )
        registry.updateSnapshot(snapshot("com.azurekiln.qfli.java.toolchain", mapOf("javac" to "libjavac.so")))
        assertEquals(ToolchainCommandResolutionKind.unsupported, registry.resolve(listOf("java")).kind)
        assertTrue(registry.resolve(listOf("javac")).isExternal)
        assertTrue(registry.resolve(listOf("go")).isExternal)

        // A rejected update leaves the previous state untouched.
        runCatching {
            registry.updateSnapshot(snapshot("com.azurekiln.qfli.go.toolchain", mapOf("go" to "libgo.so"), kind = "shared"))
        }
        assertTrue(registry.resolve(listOf("go")).isExternal)
        assertTrue(registry.conflictingNames.isEmpty())
    }

    @Test
    fun pathBinHoldsOnlySymlinksToValidatedInstalledFiles() {
        val registry = ToolchainCommandRegistry(builtinCommands = emptyList())
        registry.replaceSnapshots(
            listOf(
                snapshot("com.azurekiln.qfli.java.toolchain", mapOf("java" to "libjava.so", "javac" to "libjavac.so")),
                snapshot("com.azurekiln.qfli.dart.toolchain", mapOf("java" to "libdartjava.so")),
            ),
        )
        val root = Files.createTempDirectory("qfli-unit3-bin").toFile()
        val leaseKey = "com.azurekiln.qfli.java.toolchain-1-arm64-v8a-${"ab".repeat(32)}"
        val bin = registry.publishPathBin(root, leaseKey)!!
        val entries = bin.listFiles()!!.sortedBy { it.name }
        assertEquals(listOf("javac"), entries.map { it.name })
        assertTrue(Files.isSymbolicLink(entries.single().toPath()))
        val target = entries.single().canonicalFile
        assertEquals("libjavac.so", target.name)
        assertTrue(target.path.endsWith("/com.azurekiln.qfli.java.toolchain/lib/arm64-v8a/libjavac.so"))

        val conflicts = registry.pathBinConflicts()
        assertEquals(mapOf("java" to listOf("com.azurekiln.qfli.dart.toolchain", "com.azurekiln.qfli.java.toolchain")), conflicts)
        assertFalse(bin.listFiles()!!.any { it.name == "java" })
    }

    @Test
    fun pathBinRepublishReplacesStaleLinksAndEmptyCommandsStillWorks() {
        val registry = ToolchainCommandRegistry(builtinCommands = emptyList())
        registry.replaceSnapshots(
            listOf(snapshot("com.azurekiln.qfli.java.toolchain", mapOf("java" to "libjava.so", "javac" to "libjavac.so"))),
        )
        val root = Files.createTempDirectory("qfli-unit3-bin2").toFile()
        val bin = registry.publishPathBin(root, "lease-a")!!
        assertTrue(bin.isDirectory)
        assertEquals(setOf("java", "javac"), bin.listFiles()!!.map { it.name }.toSet())
        registry.replaceSnapshots(
            listOf(snapshot("com.azurekiln.qfli.java.toolchain", mapOf("javac" to "libjavac.so"))),
        )
        registry.publishPathBin(root, "lease-a")
        assertEquals(setOf("javac"), bin.listFiles()!!.map { it.name }.toSet())
        registry.replaceSnapshots(emptyList())
        registry.publishPathBin(root, "lease-a")
        assertTrue(bin.listFiles()!!.toList().isEmpty())
    }

    @Test
    fun rejectsUnsafeLeaseKeyForPathBin() {
        val registry = ToolchainCommandRegistry(builtinCommands = emptyList())
        val root = Files.createTempDirectory("qfli-unit3-bin3").toFile()
        assertNull(registry.publishPathBin(root, "../escape"))
        assertNull(registry.publishPathBin(root, "a/b"))
        assertNull(registry.publishPathBin(root, ""))
    }
}
