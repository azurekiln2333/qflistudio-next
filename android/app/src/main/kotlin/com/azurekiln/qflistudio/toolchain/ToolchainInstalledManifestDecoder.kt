package com.azurekiln.qflistudio.toolchain

import java.util.ArrayDeque
import java.util.TreeSet

/**
 * Pure outer declaration decoder for frozen revision 1, amendment 5.
 *
 * The byte owner must first parse the same acquired, bounded image with ToolchainStrictJson.
 * This entry cannot recover erased duplicate keys, establish raw-byte identity, validate Core
 * capabilities, inspect an APK/ELF/ZIP, or establish installed-package/catalog agreement.
 */
internal object ToolchainInstalledManifestDecoder {
    internal const val MAX_VALUE_DEPTH = 64
    internal const val MAX_VALUE_NODES = 1_048_576

    private const val DRIVER_FILE = "libqfli_toolchain.so"
    private const val MAX_ASSET_BYTES = 2_147_483_648L
    private val commandPattern = Regex("[a-z][a-z0-9+._-]{0,47}")
    private val nativePattern = Regex("lib[A-Za-z0-9][A-Za-z0-9+._-]{0,119}\\.so")
    private val digestPattern = Regex("[0-9a-f]{64}")
    private val versionPattern = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,127}")
    private val rootKeys = listOf(
        "schema", "platform", "packageName", "languages", "toolchainVersion", "capabilities",
        "actions", "commands", "driver", "nativeFiles", "assets", "limits",
    )
    private val limitRanges = linkedMapOf(
        "assetBytes" to 0L..MAX_ASSET_BYTES,
        "assetFiles" to 0L..100_000L,
        "stdinBytes" to 0L..1_048_576L,
        "argvCount" to 0L..64L,
        "argvBytes" to 0L..16_384L,
        "timeoutMs" to 1_000L..120_000L,
        "eventLineBytes" to 1_024L..65_536L,
        "retainedOutputBytes" to 1_024L..131_072L,
        "artifactBytes" to 0L..33_554_432L,
        "artifactFiles" to 0L..64L,
    )

    fun decode(value: ToolchainStrictJsonValue): InstalledManifestDecodeResult = try {
        admitTree(value)
        if (value !is ToolchainStrictJsonValue.ObjectValue) {
            reject(InstalledManifestRejection.ROOT_NOT_OBJECT, "$")
        }
        val root = record(value, "$", rootKeys)
        if (integer(root.getValue("schema"), "$.schema") != 1L) {
            reject(InstalledManifestRejection.UNSUPPORTED_SCHEMA, "$.schema")
        }
        if (string(root.getValue("platform"), "$.platform") != "android") {
            reject(InstalledManifestRejection.INVALID_VALUE, "$.platform")
        }
        // The package identity is a declaration. Catalog and installed equality are later gates.
        val packageName = nonemptyString(root.getValue("packageName"), "$.packageName")
        val languages = languages(root.getValue("languages"))
        val toolchainVersion = string(root.getValue("toolchainVersion"), "$.toolchainVersion")
        requireValue(toolchainVersion.length in 1..128 && toolchainVersion.all { it in ' '..'~' },
            "$.toolchainVersion")
        // Keep every profile/member/array/absent field. Core owns all capability semantics.
        val capabilities = objectValue(root.getValue("capabilities"), "$.capabilities")
        val actions = actions(root.getValue("actions"))
        val commands = commands(root.getValue("commands"))
        val driver = driver(root.getValue("driver"))
        val nativeFiles = nativeFiles(root.getValue("nativeFiles"))
        val nativeIndex = nativeFiles.associateBy { NativeIdentity(it.abi, it.file) }
        requirePie(nativeIndex, DRIVER_FILE, "$.driver.file")
        commands.values.forEachIndexed { index, file ->
            requirePie(nativeIndex, file, "$.commands[$index]")
        }
        val assets = assets(root.getValue("assets"), nativeIndex)
        val limits = limits(root.getValue("limits"))
        checkAssetTotals(assets.files, limits)
        InstalledManifestDecodeResult.Decoded(DecodedInstalledManifest.create(
            packageName, languages, toolchainVersion, capabilities, actions, commands,
            driver, nativeFiles, assets, limits,
        ))
    } catch (failure: DecodeFailure) {
        InstalledManifestDecodeResult.Rejected(failure.reason, InstalledManifestLocation(failure.path))
    }

    /**
     * Iterators keep the traversal stack bounded by depth, even for wide arrays. Count each value
     * occurrence, including shared subtrees, and check before allocating declaration copies.
     * Scalar bytes cannot exceed the existing raw-image ceiling; this is no raw-byte proof.
     * Preflight failures use the root location, so arbitrary capability keys never enter errors.
     */
    private fun admitTree(root: ToolchainStrictJsonValue) {
        val stack = ArrayDeque<Iterator<ToolchainStrictJsonValue>>()
        stack.addLast(listOf(root).iterator())
        var nodes = 0
        var scalarBytes = 0L
        fun admitString(text: String) {
            var index = 0
            while (index < text.length) {
                val character = text[index]
                val width = when {
                    character == '\u0000' -> reject(InstalledManifestRejection.INVALID_VALUE, "$")
                    Character.isHighSurrogate(character) -> {
                        if (index + 1 >= text.length || !Character.isLowSurrogate(text[index + 1])) {
                            reject(InstalledManifestRejection.INVALID_VALUE, "$")
                        }
                        index++
                        4
                    }
                    Character.isLowSurrogate(character) -> reject(InstalledManifestRejection.INVALID_VALUE, "$")
                    character.code <= 0x7f -> 1
                    character.code <= 0x7ff -> 2
                    else -> 3
                }
                scalarBytes += width
                if (scalarBytes > TOOLCHAIN_MANIFEST_MAX_BYTES) {
                    reject(InstalledManifestRejection.RESOURCE_LIMIT, "$")
                }
                index++
            }
        }
        while (stack.isNotEmpty()) {
            val iterator = stack.peekLast()
            if (!iterator.hasNext()) {
                stack.removeLast()
                continue
            }
            if (stack.size > MAX_VALUE_DEPTH || nodes == MAX_VALUE_NODES) {
                reject(InstalledManifestRejection.RESOURCE_LIMIT, "$")
            }
            nodes++
            when (val value = iterator.next()) {
                is ToolchainStrictJsonValue.StringValue -> admitString(value.value)
                is ToolchainStrictJsonValue.ObjectValue -> {
                    if (value.members.size > MAX_VALUE_NODES - nodes) {
                        reject(InstalledManifestRejection.RESOURCE_LIMIT, "$")
                    }
                    value.members.keys.forEach { admitString(it) }
                    if (value.members.isNotEmpty()) stack.addLast(value.members.values.iterator())
                }
                is ToolchainStrictJsonValue.ArrayValue -> {
                    if (value.values.size > MAX_VALUE_NODES - nodes) {
                        reject(InstalledManifestRejection.RESOURCE_LIMIT, "$")
                    }
                    if (value.values.isNotEmpty()) stack.addLast(value.values.iterator())
                }
                is ToolchainStrictJsonValue.IntegerValue,
                is ToolchainStrictJsonValue.BooleanValue,
                ToolchainStrictJsonValue.NullValue -> Unit
            }
        }
    }

    private fun languages(value: ToolchainStrictJsonValue): List<String> {
        val values = array(value, "$.languages", 1, 16)
        val seen = HashSet<String>()
        return values.mapIndexed { index, item ->
            val path = "$.languages[$index]"
            val language = nonemptyString(item, path)
            if (!seen.add(language)) reject(InstalledManifestRejection.DUPLICATE_IDENTITY, path)
            language
        }
    }

    private fun actions(value: ToolchainStrictJsonValue): List<DeclaredManifestAction> {
        val values = array(value, "$.actions", 0, 7)
        val seen = HashSet<DeclaredManifestAction>()
        return values.mapIndexed { index, item ->
            val path = "$.actions[$index]"
            val name = string(item, path)
            val action = DeclaredManifestAction.values().firstOrNull { it.wireValue == name }
                ?: reject(InstalledManifestRejection.INVALID_VALUE, path)
            if (!seen.add(action)) reject(InstalledManifestRejection.DUPLICATE_IDENTITY, path)
            action
        }
    }

    private fun commands(value: ToolchainStrictJsonValue): Map<String, String> {
        val members = objectValue(value, "$.commands").members
        requireValue(members.size <= 128, "$.commands")
        val commands = LinkedHashMap<String, String>()
        members.entries.forEachIndexed { index, entry ->
            val path = "$.commands[$index]"
            requireValue(commandPattern.matches(entry.key), path)
            commands[entry.key] = nativeBasename(entry.value, path)
        }
        return commands
    }

    private fun driver(value: ToolchainStrictJsonValue): DeclaredManifestDriver {
        val members = record(value, "$.driver", listOf("file", "kind"))
        val file = string(members.getValue("file"), "$.driver.file")
        val kind = string(members.getValue("kind"), "$.driver.kind")
        requireValue(file == DRIVER_FILE, "$.driver.file")
        requireValue(kind == "pie", "$.driver.kind")
        return DeclaredManifestDriver(file, DeclaredNativeKind.PIE)
    }

    private data class NativeIdentity(val abi: ManifestAndroidAbi, val file: String)

    private fun nativeFiles(value: ToolchainStrictJsonValue): List<DeclaredNativeFile> {
        val values = array(value, "$.nativeFiles", 1, 4096)
        val seen = HashSet<NativeIdentity>()
        return values.mapIndexed { index, item ->
            val path = "$.nativeFiles[$index]"
            val members = record(item, path, listOf("file", "abi", "kind", "size", "sha256"))
            val file = nativeBasename(members.getValue("file"), "$path.file")
            val abiName = string(members.getValue("abi"), "$path.abi")
            val abi = ManifestAndroidAbi.values().firstOrNull { it.wireValue == abiName }
                ?: reject(InstalledManifestRejection.INVALID_VALUE, "$path.abi")
            val kindName = string(members.getValue("kind"), "$path.kind")
            val kind = DeclaredNativeKind.values().firstOrNull { it.wireValue == kindName }
                ?: reject(InstalledManifestRejection.INVALID_VALUE, "$path.kind")
            val size = boundedInteger(members.getValue("size"), "$path.size", 1L..MAX_ASSET_BYTES)
            val sha256 = digest(members.getValue("sha256"), "$path.sha256")
            if (!seen.add(NativeIdentity(abi, file))) {
                reject(InstalledManifestRejection.DUPLICATE_IDENTITY, path)
            }
            DeclaredNativeFile(file, abi, kind, size, sha256)
        }
    }

    private fun requirePie(index: Map<NativeIdentity, DeclaredNativeFile>, file: String, path: String) {
        for (abi in ManifestAndroidAbi.values()) {
            val nativeFile = index[NativeIdentity(abi, file)]
            if (nativeFile == null || nativeFile.kind != DeclaredNativeKind.PIE) {
                reject(InstalledManifestRejection.INVALID_REFERENCE, path)
            }
        }
    }

    private fun assets(
        value: ToolchainStrictJsonValue,
        nativeIndex: Map<NativeIdentity, DeclaredNativeFile>,
    ): DeclaredManifestAssets {
        val members = record(value, "$.assets", listOf("version", "archives", "files", "links"))
        val version = string(members.getValue("version"), "$.assets.version")
        requireValue(versionPattern.matches(version), "$.assets.version")
        val archives = archives(members.getValue("archives"))
        val archiveIndex = archives.associateBy { it.id }
        val archivePaths = archives.mapTo(HashSet()) { it.assetPath }
        val layout = LayoutIndex()
        val sourceContent = HashMap<DeclaredAssetSource, SourceContent>()
        val files = array(members.getValue("files"), "$.assets.files", 0, 100_000).mapIndexed { index, item ->
            val path = "$.assets.files[$index]"
            val row = record(item, path, listOf("path", "size", "sha256", "abi", "source"))
            val destination = relativePath(row.getValue("path"), "$path.path")
            val size = boundedInteger(row.getValue("size"), "$path.size", 0L..Long.MAX_VALUE)
            val sha256 = digest(row.getValue("sha256"), "$path.sha256")
            val abi = assetAbi(row.getValue("abi"), "$path.abi")
            val source = source(row.getValue("source"), "$path.source", abi, archiveIndex, archivePaths)
            val content = SourceContent(size, sha256)
            val previous = sourceContent.putIfAbsent(source, content)
            if (previous != null && previous != content) {
                reject(InstalledManifestRejection.DECLARATION_MISMATCH, "$path.source")
            }
            layout.add(destination, abi, "$path.path")
            DeclaredAssetFile(destination, size, sha256, abi, source)
        }
        val links = array(members.getValue("links"), "$.assets.links", 0, 4096).mapIndexed { index, item ->
            val path = "$.assets.links[$index]"
            val row = record(item, path, listOf("path", "nativeFile", "abi"))
            val destination = relativePath(row.getValue("path"), "$path.path")
            val nativeFile = nativeBasename(row.getValue("nativeFile"), "$path.nativeFile")
            val abi = assetAbi(row.getValue("abi"), "$path.abi")
            for (nativeAbi in materializedAbis(abi)) {
                if (!nativeIndex.containsKey(NativeIdentity(nativeAbi, nativeFile))) {
                    reject(InstalledManifestRejection.INVALID_REFERENCE, "$path.nativeFile")
                }
            }
            layout.add(destination, abi, "$path.path")
            DeclaredLayoutLink(destination, nativeFile, abi)
        }
        return DeclaredManifestAssets.create(version, archives, files, links)
    }

    private fun archives(value: ToolchainStrictJsonValue): List<DeclaredAssetArchive> {
        val values = array(value, "$.assets.archives", 0, 32)
        val ids = HashSet<String>()
        val paths = HashSet<String>()
        return values.mapIndexed { index, item ->
            val path = "$.assets.archives[$index]"
            val row = record(item, path, listOf("id", "assetPath", "abi", "size", "sha256"))
            val id = string(row.getValue("id"), "$path.id")
            requireValue(id.length in 1..64 && id.all { it in '!'..'~' }, "$path.id")
            val assetPath = apkAssetPath(row.getValue("assetPath"), "$path.assetPath")
            val abi = assetAbi(row.getValue("abi"), "$path.abi")
            // A5 has no separate compressed-ZIP ceiling. This is never an allocation size.
            val size = boundedInteger(row.getValue("size"), "$path.size", 0L..Long.MAX_VALUE)
            val sha256 = digest(row.getValue("sha256"), "$path.sha256")
            if (!ids.add(id)) reject(InstalledManifestRejection.DUPLICATE_IDENTITY, "$path.id")
            if (!paths.add(assetPath)) reject(InstalledManifestRejection.DUPLICATE_IDENTITY, "$path.assetPath")
            DeclaredAssetArchive(id, assetPath, abi, size, sha256)
        }
    }

    private data class SourceContent(val size: Long, val sha256: String)

    private fun source(
        value: ToolchainStrictJsonValue,
        path: String,
        abi: ManifestAssetAbi,
        archives: Map<String, DeclaredAssetArchive>,
        archivePaths: Set<String>,
    ): DeclaredAssetSource {
        val members = objectValue(value, path).members
        if (members.containsKey("assetPath")) {
            record(value, path, listOf("assetPath"))
            val assetPath = apkAssetPath(members.getValue("assetPath"), "$path.assetPath")
            if (assetPath in archivePaths) reject(InstalledManifestRejection.DECLARATION_MISMATCH, "$path.assetPath")
            return DeclaredAssetSource.Direct(assetPath)
        }
        record(value, path, listOf("archive", "entry"))
        val archiveId = string(members.getValue("archive"), "$path.archive")
        val entry = relativePath(members.getValue("entry"), "$path.entry")
        val archive = archives[archiveId] ?: reject(InstalledManifestRejection.INVALID_REFERENCE, "$path.archive")
        if (archive.abi != ManifestAssetAbi.COMMON && archive.abi != abi) {
            reject(InstalledManifestRejection.INVALID_REFERENCE, "$path.archive")
        }
        return DeclaredAssetSource.ArchiveEntry(archiveId, entry)
    }

    /** Slash sorts before every path character, keeping each directory's descendants adjacent. */
    private val layoutOrder = Comparator<String> { left, right ->
        var result = 0
        var index = 0
        while (index < minOf(left.length, right.length) && result == 0) {
            val a = left[index]
            val b = right[index]
            result = when {
                a == b -> 0
                a == '/' -> -1
                b == '/' -> 1
                else -> a.compareTo(b)
            }
            index++
        }
        if (result == 0) left.length.compareTo(right.length) else result
    }

    /** O(n log n) insertions with path comparisons bounded by the 240-byte lexical limit. */
    private class LayoutIndex {
        private val arm64 = TreeSet(layoutOrder)
        private val x86 = TreeSet(layoutOrder)

        fun add(path: String, abi: ManifestAssetAbi, location: String) {
            for (nativeAbi in materializedAbis(abi)) {
                val paths = if (nativeAbi == ManifestAndroidAbi.ARM64_V8A) arm64 else x86
                val previous = paths.floor(path)
                val next = paths.ceiling(path)
                if (previous == path || (previous != null && path.startsWith("$previous/")) ||
                    (next != null && next.startsWith("$path/"))) {
                    reject(InstalledManifestRejection.LAYOUT_CONFLICT, location)
                }
                paths.add(path)
            }
        }
    }

    private val bothAbis = listOf(ManifestAndroidAbi.ARM64_V8A, ManifestAndroidAbi.X86_64)
    private val arm64Abi = listOf(ManifestAndroidAbi.ARM64_V8A)
    private val x86Abi = listOf(ManifestAndroidAbi.X86_64)

    private fun materializedAbis(abi: ManifestAssetAbi): List<ManifestAndroidAbi> = when (abi) {
        ManifestAssetAbi.COMMON -> bothAbis
        ManifestAssetAbi.ARM64_V8A -> arm64Abi
        ManifestAssetAbi.X86_64 -> x86Abi
    }

    private fun limits(value: ToolchainStrictJsonValue): DeclaredToolchainLimits {
        val row = record(value, "$.limits", limitRanges.keys.toList())
        val values = limitRanges.map { (name, range) -> boundedInteger(row.getValue(name), "$.limits.$name", range) }
        return DeclaredToolchainLimits(
            values[0], values[1], values[2], values[3], values[4],
            values[5], values[6], values[7], values[8], values[9],
        )
    }

    private fun checkAssetTotals(files: List<DeclaredAssetFile>, limits: DeclaredToolchainLimits) {
        val bytes = longArrayOf(0, 0)
        val counts = longArrayOf(0, 0)
        files.forEachIndexed { index, file ->
            for (abi in materializedAbis(file.abi)) {
                val slot = abi.ordinal
                // Subtract before adding; Long.MAX_VALUE declarations cannot overflow a sum.
                if (file.size > limits.assetBytes - bytes[slot]) {
                    reject(InstalledManifestRejection.DECLARATION_MISMATCH, "$.assets.files[$index].size")
                }
                if (counts[slot] == limits.assetFiles) {
                    reject(InstalledManifestRejection.DECLARATION_MISMATCH, "$.assets.files[$index]")
                }
                bytes[slot] += file.size
                counts[slot]++
            }
        }
    }

    private fun relativePath(value: ToolchainStrictJsonValue, location: String): String {
        val path = string(value, location)
        requireValue(path.isNotEmpty() && path.length <= 240, location)
        requireValue(!path.startsWith('/') && !path.contains('\\') && path.none { it.code < 0x20 || it.code == 0x7f }, location)
        val drive = path.length >= 2 && (path[0] in 'a'..'z' || path[0] in 'A'..'Z') && path[1] == ':'
        requireValue(!drive, location)
        // Preflight established scalar validity. Count UTF-8 without replacement encoding/allocation.
        var bytes = 0
        var index = 0
        while (index < path.length) {
            val character = path[index]
            bytes += when {
                Character.isHighSurrogate(character) -> { index++; 4 }
                character.code <= 0x7f -> 1
                character.code <= 0x7ff -> 2
                else -> 3
            }
            index++
        }
        requireValue(bytes <= 240, location)
        requireValue(path.split('/').none { it.isEmpty() || it == "." || it == ".." }, location)
        return path
    }

    private fun apkAssetPath(value: ToolchainStrictJsonValue, location: String): String {
        val path = relativePath(value, location)
        requireValue(path.startsWith("qfli-toolchain/"), location)
        return path
    }

    private fun assetAbi(value: ToolchainStrictJsonValue, path: String): ManifestAssetAbi {
        val name = string(value, path)
        return ManifestAssetAbi.values().firstOrNull { it.wireValue == name }
            ?: reject(InstalledManifestRejection.INVALID_VALUE, path)
    }

    private fun nativeBasename(value: ToolchainStrictJsonValue, path: String): String =
        string(value, path).also { requireValue(nativePattern.matches(it), path) }

    private fun digest(value: ToolchainStrictJsonValue, path: String): String =
        string(value, path).also { requireValue(digestPattern.matches(it), path) }

    private fun record(value: ToolchainStrictJsonValue, path: String, keys: List<String>): Map<String, ToolchainStrictJsonValue> {
        val members = objectValue(value, path).members
        for (key in keys) {
            if (!members.containsKey(key)) reject(InstalledManifestRejection.MISSING_KEY, "$path.$key")
        }
        if (members.size != keys.size || members.keys.any { it !in keys }) {
            reject(InstalledManifestRejection.UNKNOWN_KEY, path)
        }
        return members
    }

    private fun objectValue(value: ToolchainStrictJsonValue, path: String): ToolchainStrictJsonValue.ObjectValue =
        value as? ToolchainStrictJsonValue.ObjectValue ?: reject(InstalledManifestRejection.WRONG_TYPE, path)

    private fun array(value: ToolchainStrictJsonValue, path: String, min: Int, max: Int): List<ToolchainStrictJsonValue> {
        val values = (value as? ToolchainStrictJsonValue.ArrayValue)?.values
            ?: reject(InstalledManifestRejection.WRONG_TYPE, path)
        requireValue(values.size in min..max, path)
        return values
    }

    private fun string(value: ToolchainStrictJsonValue, path: String): String =
        (value as? ToolchainStrictJsonValue.StringValue)?.value ?: reject(InstalledManifestRejection.WRONG_TYPE, path)

    private fun nonemptyString(value: ToolchainStrictJsonValue, path: String): String =
        string(value, path).also { requireValue(it.isNotEmpty(), path) }

    private fun integer(value: ToolchainStrictJsonValue, path: String): Long =
        (value as? ToolchainStrictJsonValue.IntegerValue)?.value ?: reject(InstalledManifestRejection.WRONG_TYPE, path)

    private fun boundedInteger(value: ToolchainStrictJsonValue, path: String, range: LongRange): Long =
        integer(value, path).also { requireValue(it in range, path) }

    private fun requireValue(condition: Boolean, path: String) {
        if (!condition) reject(InstalledManifestRejection.INVALID_VALUE, path)
    }

    private class DecodeFailure(val reason: InstalledManifestRejection, val path: String) : RuntimeException()

    private fun reject(reason: InstalledManifestRejection, path: String): Nothing = throw DecodeFailure(reason, path)
}
