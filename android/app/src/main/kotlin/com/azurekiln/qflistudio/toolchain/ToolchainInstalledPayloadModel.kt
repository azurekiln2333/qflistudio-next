package com.azurekiln.qflistudio.toolchain

import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/** Result of one `design.md` §5.3 installation transaction attempt. */
internal sealed class ToolchainInstalledPayloadResult {
    class Installed internal constructor(val installation: ToolchainInstalledPayload) : ToolchainInstalledPayloadResult()
    class Failure internal constructor(val reason: Reason) : ToolchainInstalledPayloadResult() {
        override fun toString(): String = "Failure($reason)"
    }

    enum class Reason {
        INVALID_REQUEST,
        STORAGE_UNAVAILABLE,
        INVENTORY_INVALID,
        INSUFFICIENT_SPACE,
        SOURCE_UNAVAILABLE,
        PAYLOAD_TOO_LARGE,
        PAYLOAD_INTEGRITY,
        ARCHIVE_INVALID,
        LAYOUT_CONFLICT,
        STAGING_FAILED,
        SYNC_FAILED,
        CANCELLED,
        ALREADY_INSTALLED,
    }
}

internal object ToolchainInstalledPayloadLimits {
    const val MAX_DECODED_SELECTED_BYTES: Long = 2L * 1024L * 1024L * 1024L
    const val MAX_FILES: Int = 100_000
    const val MAX_LINKS: Int = 4096
    const val MAX_ARCHIVES: Int = 32
    const val CHUNK_BYTES: Int = 16 * 1024
    const val FIXED_HEADROOM_BYTES: Long = 64L * 1024L * 1024L
    const val STAGING_ROOT_NAME: String = "qfli-toolchain-staging"
    const val CONTENT_ROOT_NAME: String = "qfli-toolchain-content"
    const val STAGING_PREFIX: String = "s-"
    const val MARKER_NAME: String = "verified.marker"
    const val MODE_DIRECTORY: Int = 0x1c0
    const val MODE_FILE: Int = 0x180
    const val MODE_BITS: Int = 0xfff
    const val EXECUTABLE_BITS: Int = 0x49
    const val TEMP_PROBE_PREFIX: String = ".qfli-tmp-"
    const val TEMP_PROBE_SUFFIX: String = ".state"
    val stagingName: Regex = Regex("s-[0-9a-f]{32}")
    val finalName: Regex = Regex("[0-9a-f]{64}")
}

internal sealed class ToolchainIssuedPackageSnapshot {
    class Issued internal constructor(val snapshot: ToolchainPackageSnapshot) : ToolchainIssuedPackageSnapshot()
    class Rejected internal constructor(val reason: Reason) : ToolchainIssuedPackageSnapshot()

    enum class Reason { INVALID_SNAPSHOT, UNAVAILABLE }
}

internal class ToolchainInstallCancellation {
    @Volatile
    private var requested = false

    fun cancel() {
        requested = true
    }

    val isCancelled: Boolean
        get() = requested
}

/**
 * One recorded owned staging directory. `promoted` flips only after a successful same-filesystem
 * rename moved this exact staging name to its content-keyed final name.
 */
internal class ToolchainInstallStaging internal constructor(
    val stagingRoot: String,
    val finalRoot: String,
    val contentKey: String,
    internal val stagingName: String,
) {
    @Volatile
    var promoted: Boolean = false
        internal set
}

/** The complete verified marker written before promotion; a `.ready` file is never produced. */
internal class ToolchainVerifiedMarker private constructor(private val bytes: ByteArray) {
    fun copyBytes(): ByteArray = bytes.copyOf()

    companion object {
        fun encode(
            snapshot: ToolchainPackageSnapshot,
            abi: ManifestAndroidAbi,
            archives: List<DeclaredAssetArchive>,
            files: List<DeclaredAssetFile>,
            archiveEntries: Map<String, Pair<String, String>>,
        ): ToolchainVerifiedMarker {
            require(isSha256(snapshot.toolchainManifestSha256)) { "Manifest digest is not canonical." }
            require(files.all { isSha256(it.sha256) }) { "File digest is not canonical." }
            require(archives.all { isSha256(it.sha256) }) { "Archive digest is not canonical." }
            val text = buildString {
                append("qfli-verified-marker/1\n")
                append("packageName=").append(escape(snapshot.packageName)).append('\n')
                append("longVersionCode=").append(snapshot.longVersionCode).append('\n')
                append("lastUpdateTime=").append(snapshot.lastUpdateTime).append('\n')
                append("abi=").append(abi.wireValue).append('\n')
                append("manifestSha256=").append(snapshot.toolchainManifestSha256).append('\n')
                for (archive in archives) {
                    append("archive=").append(escape(archive.id)).append('\t').append(archive.abi.wireValue)
                        .append('\t').append(archive.size).append('\t').append(archive.sha256).append('\n')
                }
                for (file in files) {
                    append("file=").append(escape(file.path)).append('\t').append(file.abi.wireValue)
                        .append('\t').append(file.size).append('\t').append(file.sha256).append('\n')
                }
                for ((path, source) in archiveEntries) {
                    append("archiveEntry=").append(escape(source.first)).append('\t')
                        .append(escape(source.second)).append('\t').append(escape(path)).append('\n')
                }
            }
            return ToolchainVerifiedMarker(text.toByteArray(StandardCharsets.UTF_8))
        }

        private fun escape(value: String): String = buildString {
            for (character in value) {
                when (character) {
                    '%' -> append("%25")
                    '\t' -> append("%09")
                    '\n' -> append("%0A")
                    '\r' -> append("%0D")
                    else -> append(character)
                }
            }
        }
    }
}

/** Returned only after a verified staging tree became the content-keyed final directory. */
internal class ToolchainInstalledPayload internal constructor(
    val staging: ToolchainInstallStaging,
) {
    val finalRoot: String
        get() = staging.finalRoot
}

internal sealed class ToolchainInstallSourceResult {
    class Success internal constructor(val bytes: ByteArray) : ToolchainInstallSourceResult()
    class Failure internal constructor(val reason: ToolchainInstalledPayloadResult.Reason) : ToolchainInstallSourceResult()
}

internal sealed class ToolchainInstallArchiveResult {
    class Read internal constructor(val bytes: ByteArray) : ToolchainInstallArchiveResult()
    class Failure internal constructor(val reason: ToolchainInstalledPayloadResult.Reason) : ToolchainInstallArchiveResult()
}

internal sealed class ToolchainArchiveEntryResult {
    class Read internal constructor(val bytes: ByteArray) : ToolchainArchiveEntryResult()
    class Failure internal constructor(val reason: ToolchainInstalledPayloadResult.Reason) : ToolchainArchiveEntryResult()
}

/**
 * Reads only the fixed signed APK bytes the issued snapshot names. Implementations must stream
 * real bytes without following links or trusting declared ZIP sizes.
 */
internal interface ToolchainInstallPayloadSource {
    fun readDirectAsset(assetPath: String): ToolchainInstallSourceResult?

    fun readArchive(archive: DeclaredAssetArchive): ToolchainInstallArchiveResult?

    fun readArchiveEntry(archive: DeclaredAssetArchive, entry: String, maxBytes: Int): ToolchainArchiveEntryResult?

    fun existingMarkerMatches(finalRoot: String, expected: ToolchainVerifiedMarker): Boolean

    fun freeBytes(directory: String): Long

    fun hasFinalDirectory(finalRoot: String): Boolean
}

/**
 * Additive no-follow sink for one staging tree. It extends the pinned mutation descriptor API
 * instead of changing it; the native binding for the extra calls is owned separately.
 */
internal interface ToolchainInstalledPayloadSink : ToolchainSnapshotMutationDescriptorApi {
    fun createSymlinkAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray, targetUtf8: ByteArray): Boolean

    /**
     * Atomically renames the owned directory `sourceName` inside `sourceParent` to `targetName`
     * inside `targetParent` on the same filesystem. An existing target fails with
     * `ALREADY_EXISTS` and is never replaced. The caller keeps both parent descriptors live for
     * the whole call; no pathname outside those two directories is resolved.
     */
    fun renameAtSameFilesystem(
        sourceParent: Int,
        sourceName: ByteArray,
        targetParent: Int,
        targetName: ByteArray,
    ): ToolchainInstallRenameResult
}

internal enum class ToolchainInstallRenameResult { MOVED, ALREADY_EXISTS, FAILED }

/** Declaration checks for the issued snapshot, decoded manifest and selected ABI. */
internal object ToolchainInstalledPayloadPreflight {
    internal data class SelectedLayout(
        val files: List<DeclaredAssetFile>,
        val archives: List<DeclaredAssetArchive>,
        val links: List<DeclaredLayoutLink>,
    )

    internal fun files(manifest: DecodedInstalledManifest): List<DeclaredAssetFile> = manifest.assets.files

    fun isWellFormed(
        manifest: DecodedInstalledManifest,
        snapshot: ToolchainPackageSnapshot,
        abi: ManifestAndroidAbi,
    ): Boolean {
        if (snapshot.abi != abi.wireValue) return false
        if (abi.wireValue !in SUPPORTED_TOOLCHAIN_ABIS) return false
        if (!isSha256(snapshot.toolchainManifestSha256)) return false
        val selected = selectedLayout(manifest, abi)
        if (selected.files.size > ToolchainInstalledPayloadLimits.MAX_FILES) return false
        if (selected.links.size > ToolchainInstalledPayloadLimits.MAX_LINKS) return false
        if (selected.archives.size > ToolchainInstalledPayloadLimits.MAX_ARCHIVES) return false
        var decoded = 0L
        for (file in selected.files) {
            if (file.size < 0L || file.size > ToolchainInstalledPayloadLimits.MAX_DECODED_SELECTED_BYTES - decoded) return false
            decoded += file.size
        }
        if (decoded > manifest.limits.assetBytes) return false
        if (selected.files.size.toLong() > manifest.limits.assetFiles) return false
        if (!nativeComplete(manifest, abi)) return false
        val selectedNative = manifest.nativeFiles.filter { it.abi == abi }.mapTo(HashSet()) { it.file }
        if (!selected.links.all { link -> link.nativeFile in selectedNative }) return false
        // Selected rows may share a source only with the identical size and hash; the decoder
        // already enforces this, but a manually built declaration must not bypass it.
        val sources = HashMap<DeclaredAssetSource, Pair<Long, String>>()
        for (file in selected.files) {
            val content = file.size to file.sha256
            val previous = sources.putIfAbsent(file.source, content)
            if (previous != null && previous != content) return false
            if (file.path == ToolchainInstalledPayloadLimits.MARKER_NAME) return false
        }
        // No selected destination may collide with the marker or another selected destination.
        val destinations = HashSet<String>()
        if (!selected.files.all { destinations.add(it.path) }) return false
        if (!selected.links.all { destinations.add(it.path) }) return false
        // The marker is host-owned; no declared destination may occupy it or live beneath it.
        if (destinations.any { it == ToolchainInstalledPayloadLimits.MARKER_NAME ||
                it.startsWith(ToolchainInstalledPayloadLimits.MARKER_NAME + "/") }) return false
        return true
    }

    private fun nativeComplete(manifest: DecodedInstalledManifest, abi: ManifestAndroidAbi): Boolean {
        val driver = manifest.nativeFiles.any {
            it.abi == abi && it.file == manifest.driver.file && it.kind == DeclaredNativeKind.PIE
        }
        if (!driver) return false
        return manifest.commands.values.all { file ->
            manifest.nativeFiles.any { it.abi == abi && it.file == file && it.kind == DeclaredNativeKind.PIE }
        }
    }

    /**
     * Selected declaration rows: every `common` row plus the selected ABI's rows. Returns rows
     * whose paths collide with the fixed marker or with each other as a layout conflict by
     * returning them anyway; `isWellFormed` rejects such declarations before this is used.
     */
    internal fun selectedLayout(manifest: DecodedInstalledManifest, abi: ManifestAndroidAbi): SelectedLayout {
        val files = manifest.assets.files.filter { it.abi == ManifestAssetAbi.COMMON || it.abi.wireValue == abi.wireValue }
        val links = manifest.assets.links.filter { it.abi == ManifestAssetAbi.COMMON || it.abi.wireValue == abi.wireValue }
        val referenced = files.mapNotNullTo(HashSet()) { (it.source as? DeclaredAssetSource.ArchiveEntry)?.archive }
        val archives = manifest.assets.archives.filter { archive ->
            archive.abi.wireValue == abi.wireValue || (archive.abi == ManifestAssetAbi.COMMON && archive.id in referenced)
        }
        return SelectedLayout(files, archives, links)
    }

    internal fun contentKey(snapshot: ToolchainPackageSnapshot, manifest: DecodedInstalledManifest, abi: ManifestAndroidAbi): String {
        val selected = selectedLayout(manifest, abi)
        val canonical = buildString {
            append("qfli-toolchain-install/1\n")
            append(snapshot.packageName).append('\n')
            append(snapshot.longVersionCode).append('\n')
            append(snapshot.lastUpdateTime).append('\n')
            append(snapshot.abi).append('\n')
            append(abi.wireValue).append('\n')
            append(snapshot.toolchainManifestSha256).append('\n')
            append(manifest.assets.version).append('\n')
            for (archive in selected.archives) {
                append("archive=").append(archive.id).append('\t').append(archive.abi.wireValue)
                    .append('\t').append(archive.size).append('\t').append(archive.sha256).append('\n')
            }
            for (file in selected.files) {
                append("file=").append(file.path).append('\t').append(file.abi.wireValue)
                    .append('\t').append(file.size).append('\t').append(file.sha256).append('\n')
            }
            for (link in selected.links) {
                append("link=").append(link.path).append('\t').append(link.nativeFile)
                    .append('\t').append(link.abi.wireValue).append('\n')
            }
        }
        return sha256Hex(canonical.toByteArray(StandardCharsets.UTF_8))
    }

    /** Step 2: decoded selected bytes + copied archive scratch + max(64 MiB, 10% decoded). */
    fun requiredFreeBytes(
        manifest: DecodedInstalledManifest,
        abi: ManifestAndroidAbi,
        archiveScratchBytes: Long = 0L,
    ): Long {
        val selected = selectedLayout(manifest, abi)
        var decoded = 0L
        for (file in selected.files) {
            decoded = if (file.size > Long.MAX_VALUE - decoded) Long.MAX_VALUE else decoded + file.size
        }
        val scratch = if (archiveScratchBytes < 0L) Long.MAX_VALUE else archiveScratchBytes
        val tenth = if (decoded == Long.MAX_VALUE) Long.MAX_VALUE
        else if (decoded % 10L == 0L) decoded / 10L else decoded / 10L + 1L
        val headroom = if (tenth > ToolchainInstalledPayloadLimits.FIXED_HEADROOM_BYTES) tenth
        else ToolchainInstalledPayloadLimits.FIXED_HEADROOM_BYTES
        var total = decoded
        total = if (scratch > Long.MAX_VALUE - total) Long.MAX_VALUE else total + scratch
        total = if (headroom > Long.MAX_VALUE - total) Long.MAX_VALUE else total + headroom
        return total
    }

    internal fun sha256Hex(bytes: ByteArray): String = hex(MessageDigest.getInstance("SHA-256").digest(bytes))
}

internal fun hex(bytes: ByteArray): String {
    val digits = "0123456789abcdef"
    val encoded = CharArray(bytes.size * 2)
    for (index in bytes.indices) {
        val value = bytes[index].toInt() and 0xff
        encoded[index * 2] = digits[value ushr 4]
        encoded[index * 2 + 1] = digits[value and 0xf]
    }
    return String(encoded)
}
