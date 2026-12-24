package com.azurekiln.qflistudio.toolchain

import java.io.File
import java.io.IOException
import java.nio.file.Files

/** A validated mapping from [name] to [executablePath] for [lease]. */
internal data class ToolchainLease(
    val packageName: String,
    val longVersionCode: String,
    val abi: String,
    val manifestSha256: String,
)

/** One public command mapped to one validated selected-ABI PIE file. */
internal data class ToolchainCommand(
    val file: String,
    val kind: String,
)

/** Selected-ABI inventory entry supplied by a Next-validated installed snapshot. */
internal data class ToolchainCommandNativeFile(
    val file: String,
    val abi: String,
    val kind: String,
)

/**
 * Projection of one current installed lease into the command registry.
 *
 * [commands] comes from the negotiated Android profile, [nativeLibraryDirectory]
 * and [nativeFiles] from the validated package snapshot. This class validates
 * the mapping against the inventory; it neither inspects the filesystem nor
 * establishes installation trust.
 */
internal class ToolchainCommandSnapshot(
    val lease: ToolchainLease,
    val nativeLibraryDirectory: String,
    commands: Map<String, ToolchainCommand>,
    nativeFiles: Iterable<ToolchainCommandNativeFile>,
) {
    val commands: Map<String, ToolchainCommand> = commands.toMap()
    val nativeFiles: List<ToolchainCommandNativeFile> = nativeFiles.toList()
}

internal class ToolchainCommandSnapshotException(message: String) : Exception(message)

internal enum class ToolchainCommandResolutionKind {
    BUILTIN,
    EXTERNAL,
    UNSUPPORTED,
    CONFLICT,
    INVALID_INVOCATION,
}

/** Result of resolving one already-tokenized invocation. */
internal class ToolchainCommandResolution(
    val kind: ToolchainCommandResolutionKind,
    argv: Iterable<String>,
    val commandName: String?,
    val executablePath: String?,
    val lease: ToolchainLease?,
    conflictingPackages: Iterable<String>,
) {
    val argv: List<String> = argv.toList()
    val conflictingPackages: List<String> = conflictingPackages.toList()

    val isExternal: Boolean get() = kind == ToolchainCommandResolutionKind.EXTERNAL
}

/**
 * Pure registry over a complete set of Next-validated installed snapshots.
 *
 * Builtins take precedence. External duplicate names from different packages
 * are conflicts, never first-match resolutions. Replacements build a complete
 * next index before publishing it, so a malformed update cannot partially alter
 * the current registry. The caller supplies the builtin names maintained by the
 * existing sandbox shell.
 */
internal class ToolchainCommandRegistry(builtinCommands: Iterable<String>) {
    private val builtinCommands: Set<String> = builtinCommands.toSet()
    private var snapshots: Map<String, ToolchainCommandSnapshot> = emptyMap()
    private var commands: Map<String, ResolvedCommand> = emptyMap()
    private var conflicts: Set<String> = emptySet()

    val conflictingNames: Set<String> get() = conflicts

    /** Replaces the entire current snapshot set atomically. */
    fun replaceSnapshots(snapshots: Iterable<ToolchainCommandSnapshot>) {
        commitSnapshots(snapshots)
    }

    /** Adds or replaces the snapshot for the same package identity atomically. */
    fun updateSnapshot(snapshot: ToolchainCommandSnapshot) {
        val next = snapshots.toMutableMap()
        next[snapshot.lease.packageName] = snapshot
        commitSnapshots(next.values)
    }

    /** Removes a package snapshot and every command it supplied. */
    fun removeSnapshot(packageName: String) {
        if (packageName !in snapshots) return
        commitSnapshots(snapshots.values.filter { it.lease.packageName != packageName })
    }

    /** Resolves an explicit argv vector without parsing shell text. */
    fun resolve(explicitArgv: Iterable<String>): ToolchainCommandResolution {
        val argv = explicitArgv.toList()
        if (argv.isEmpty() || argv.any { '\u0000' in it }) {
            return ToolchainCommandResolution(
                kind = ToolchainCommandResolutionKind.INVALID_INVOCATION,
                argv = argv,
                commandName = argv.firstOrNull(),
                executablePath = null,
                lease = null,
                conflictingPackages = emptyList(),
            )
        }
        val name = argv.first()
        if (name in builtinCommands) {
            return ToolchainCommandResolution(
                kind = ToolchainCommandResolutionKind.BUILTIN,
                argv = argv,
                commandName = name,
                executablePath = null,
                lease = null,
                conflictingPackages = emptyList(),
            )
        }
        if (!PUBLIC_COMMAND_PATTERN.matches(name)) {
            return unsupported(argv, name)
        }
        if (name in conflicts) {
            val packages = snapshots.values
                .filter { it.commands.containsKey(name) }
                .map { it.lease.packageName }
                .sorted()
            return ToolchainCommandResolution(
                kind = ToolchainCommandResolutionKind.CONFLICT,
                argv = argv,
                commandName = name,
                executablePath = null,
                lease = null,
                conflictingPackages = packages,
            )
        }
        val command = commands[name] ?: return unsupported(argv, name)
        return ToolchainCommandResolution(
            kind = ToolchainCommandResolutionKind.EXTERNAL,
            argv = argv,
            commandName = name,
            executablePath = command.executablePath,
            lease = command.lease,
            conflictingPackages = emptyList(),
        )
    }

    /**
     * Resolves the public name [name] to [executablePath] if it is one of the
     * current commands or a known conflict. This is the name that appears in
     * the private PATH bin; a conflict or absent name yields null.
     */
    fun publicNameForExecutable(name: String, executablePath: String): Boolean {
        val resolved = commands[name] ?: return false
        return resolved.executablePath == executablePath
    }

    /**
     * Public names that must not appear in the private PATH bin because two or
     * more installed packages claim them, with the sorted claiming packages.
     */
    fun pathBinConflicts(): Map<String, List<String>> =
        conflicts.associateWith { name ->
            snapshots.values
                .filter { it.commands.containsKey(name) }
                .map { it.lease.packageName }
                .sorted()
        }

    /** Public names that have exactly one owner and resolve to a validated PIE file. */
    fun pathNames(): Map<String, String> =
        commands.mapValues { (_, command) -> command.executablePath }

    /**
     * Returns a private, lease-keyed `bin` directory holding only symbolic links
     * named by the public command grammar and targeting validated installed PIE
     * files. Never copies code or writes scripts. Conflicting names are omitted
     * so neither side resolves through PATH. Republishing refreshes the same bin
     * directory; stale links from a previous snapshot are dropped by unlinking
     * only regular symlink entries that this directory owns.
     */
    fun publishPathBin(root: File, leaseKey: String): File? {
        if (!isSafeLeaseKey(leaseKey)) return null
        val bin = File(root, "toolchain-bin/$leaseKey")
        return try {
            Files.createDirectories(bin.toPath())
            for (entry in bin.listFiles().orEmpty()) {
                Files.deleteIfExists(entry.toPath())
            }
            for ((name, command) in commands) {
                if (!PUBLIC_COMMAND_PATTERN.matches(name)) continue
                val target = File(command.executablePath)
                if (!target.isAbsolute) continue
                Files.createSymbolicLink(File(bin, name).toPath(), target.toPath())
            }
            bin
        } catch (_: IOException) {
            null
        } catch (_: UnsupportedOperationException) {
            null
        }
    }

    private fun unsupported(argv: List<String>, name: String) = ToolchainCommandResolution(
        kind = ToolchainCommandResolutionKind.UNSUPPORTED,
        argv = argv,
        commandName = name,
        executablePath = null,
        lease = null,
        conflictingPackages = emptyList(),
    )

    private fun commitSnapshots(input: Iterable<ToolchainCommandSnapshot>) {
        val nextSnapshots = LinkedHashMap<String, ToolchainCommandSnapshot>()
        for (snapshot in input) {
            val packageName = snapshot.lease.packageName
            if (packageName in nextSnapshots) {
                throw ToolchainCommandSnapshotException("More than one current snapshot for $packageName")
            }
            validateSnapshot(snapshot)
            nextSnapshots[packageName] = snapshot
        }
        val candidates = LinkedHashMap<String, MutableList<ResolvedCommand>>()
        for (snapshot in nextSnapshots.values) {
            for ((name, target) in snapshot.commands) {
                val executablePath = "${snapshot.nativeLibraryDirectory}/${target.file}"
                candidates.getOrPut(name) { mutableListOf() }
                    .add(ResolvedCommand(snapshot.lease, executablePath))
            }
        }
        val resolved = LinkedHashMap<String, ResolvedCommand>()
        val nextConflicts = LinkedHashSet<String>()
        for ((name, list) in candidates) {
            if (list.size == 1) resolved[name] = list.single() else nextConflicts += name
        }
        snapshots = nextSnapshots
        commands = resolved
        conflicts = nextConflicts
    }

    private fun validateSnapshot(snapshot: ToolchainCommandSnapshot) {
        val packageName = snapshot.lease.packageName
        if (!isCanonicalAbsoluteDirectory(snapshot.nativeLibraryDirectory)) {
            throw ToolchainCommandSnapshotException("Invalid native library directory for $packageName")
        }
        val seen = HashSet<String>()
        for (file in snapshot.nativeFiles) {
            if (!NATIVE_BASENAME_PATTERN.matches(file.file) ||
                file.abi !in SUPPORTED_ABIS ||
                file.kind !in setOf("pie", "shared", "data")
            ) {
                throw ToolchainCommandSnapshotException("Invalid native-file inventory for $packageName")
            }
            if (!seen.add("${file.abi}\u0000${file.file}")) {
                throw ToolchainCommandSnapshotException("Duplicate native-file inventory entry for $packageName")
            }
        }
        for ((name, command) in snapshot.commands) {
            if (!PUBLIC_COMMAND_PATTERN.matches(name) ||
                !NATIVE_BASENAME_PATTERN.matches(command.file) ||
                command.kind != "pie"
            ) {
                throw ToolchainCommandSnapshotException("Invalid command declaration for $packageName")
            }
            val matches = snapshot.nativeFiles.filter {
                it.file == command.file && it.abi == snapshot.lease.abi
            }
            if (matches.size != 1 || matches.single().kind != "pie") {
                throw ToolchainCommandSnapshotException("Command $name must target one selected-ABI PIE file")
            }
        }
    }

    private class ResolvedCommand(val lease: ToolchainLease, val executablePath: String)

    private companion object {
        val PUBLIC_COMMAND_PATTERN = Regex("^[a-z][a-z0-9+._-]{0,47}$")
        val NATIVE_BASENAME_PATTERN = Regex("^lib[A-Za-z0-9][A-Za-z0-9+._-]{0,119}\\.so$")
        val PATH_CONTROL_PATTERN = Regex("[\\x00-\\x1f\\x7f]")
        val LEASE_KEY_PATTERN = Regex("^[A-Za-z0-9._-]{1,200}$")
        val SUPPORTED_ABIS = setOf("arm64-v8a", "x86_64")

        fun isCanonicalAbsoluteDirectory(path: String): Boolean {
            if (!path.startsWith("/") || path == "/" || path.endsWith("/") ||
                '\\' in path || ':' in path || PATH_CONTROL_PATTERN.containsMatchIn(path)
            ) {
                return false
            }
            return path.split('/').drop(1).all { it.isNotEmpty() && it != "." && it != ".." }
        }

        fun isSafeLeaseKey(key: String): Boolean =
            LEASE_KEY_PATTERN.matches(key) && key != "." && key != ".."
    }
}
