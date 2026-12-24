package com.azurekiln.qflistudio.toolchain

import java.nio.charset.StandardCharsets

/**
 * `design.md` §5.3 installation transaction steps 1-7 over one issued snapshot and one decoded
 * installed-manifest declaration.
 *
 * Proves: the selected ABI's declared rows are read from the fixed APK bytes, streamed actual
 * counts and SHA-256 match the declaration, every parent stays a recorded owned mode-0700
 * directory below a freshly created mode-0700 staging directory, no extracted file receives
 * execute permission, the complete verified marker is written and synced, and promotion is one
 * same-filesystem rename that never replaces an existing final directory.
 *
 * Does not prove: package trust, certificates, catalog equality, Core capability validation,
 * running leases, command registration or a `.ready` marker. Cancellation observed before
 * promotion returns without renaming. Another lease or another job's staging is never touched.
 * Only the staging directory this transaction created is reported for cleanup; nothing else is.
 */
internal class ToolchainInstalledPayloadInstaller(
    private val source: ToolchainInstallPayloadSource,
    private val expectedOwnerUid: Long,
    private val stagingRoot: String,
    private val contentRoot: String,
    private val randomStagingName: () -> String = ::newInstallStagingName,
) {
    init {
        require(expectedOwnerUid >= 0L) { "Installer owner UID must be nonnegative." }
    }

    fun install(
        issued: ToolchainIssuedPackageSnapshot,
        manifest: DecodedInstalledManifest,
        sink: ToolchainInstalledPayloadSink?,
        abi: ManifestAndroidAbi,
        cancellation: ToolchainInstallCancellation = ToolchainInstallCancellation(),
    ): ToolchainInstalledPayloadResult {
        if (issued !is ToolchainIssuedPackageSnapshot.Issued) {
            return ToolchainInstalledPayloadResult.Failure(ToolchainInstalledPayloadResult.Reason.INVALID_REQUEST)
        }
        val snapshot = issued.snapshot
        if (!ToolchainInstalledPayloadPreflight.isWellFormed(manifest, snapshot, abi)) {
            return ToolchainInstalledPayloadResult.Failure(ToolchainInstalledPayloadResult.Reason.INVENTORY_INVALID)
        }
        if (cancellation.isCancelled) {
            return ToolchainInstalledPayloadResult.Failure(ToolchainInstalledPayloadResult.Reason.CANCELLED)
        }
        val api = sink ?: return ToolchainInstalledPayloadResult.Failure(ToolchainInstalledPayloadResult.Reason.STORAGE_UNAVAILABLE)
        return try {
            run(api, snapshot, manifest, abi, cancellation)
        } catch (failure: InstallFailure) {
            ToolchainInstalledPayloadResult.Failure(failure.reason)
        } catch (_: LinkageError) {
            ToolchainInstalledPayloadResult.Failure(ToolchainInstalledPayloadResult.Reason.STORAGE_UNAVAILABLE)
        } catch (_: Exception) {
            ToolchainInstalledPayloadResult.Failure(ToolchainInstalledPayloadResult.Reason.STAGING_FAILED)
        }
    }

    private fun run(
        api: ToolchainInstalledPayloadSink,
        snapshot: ToolchainPackageSnapshot,
        manifest: DecodedInstalledManifest,
        abi: ManifestAndroidAbi,
        cancellation: ToolchainInstallCancellation,
    ): ToolchainInstalledPayloadResult {
        val selected = ToolchainInstalledPayloadPreflight.selectedLayout(manifest, abi)
        val contentKey = ToolchainInstalledPayloadPreflight.contentKey(snapshot, manifest, abi)
        val finalRoot = "$contentRoot/$contentKey"
        val archiveEntries = selected.files
            .filter { it.source is DeclaredAssetSource.ArchiveEntry }
            .associate { file ->
                val origin = file.source as DeclaredAssetSource.ArchiveEntry
                file.path to (origin.archive to origin.entry)
            }
        val marker = ToolchainVerifiedMarker.encode(snapshot, abi, selected.archives, selected.files, archiveEntries)
        val tree = TxnTree(api, expectedOwnerUid)
        try {
            val stagingBase = tree.openBase(stagingRoot)
            val contentBase = tree.openBase(contentRoot)
            if (source.hasFinalDirectory(finalRoot)) {
                installRequire(source.existingMarkerMatches(finalRoot, marker), ToolchainInstalledPayloadResult.Reason.LAYOUT_CONFLICT)
                return ToolchainInstalledPayloadResult.Failure(ToolchainInstalledPayloadResult.Reason.ALREADY_INSTALLED)
            }
            val archiveScratch = selected.archives.sumOf { it.size }
            val needed = ToolchainInstalledPayloadPreflight.requiredFreeBytes(manifest, abi, archiveScratch)
            installRequire(source.freeBytes(stagingRoot) >= needed, ToolchainInstalledPayloadResult.Reason.INSUFFICIENT_SPACE)

            val stagingName = randomStagingName()
            installRequire(ToolchainInstalledPayloadLimits.stagingName.matches(stagingName), ToolchainInstalledPayloadResult.Reason.INVALID_REQUEST)
            val staging = ToolchainInstallStaging("$stagingRoot/$stagingName", finalRoot, contentKey, stagingName)
            val txn = StagingTree(api, stagingBase, stagingName, expectedOwnerUid)
            try {
                txn.createStagingDirectory()
                materialize(txn, manifest, selected, cancellation)
                cancellable(cancellation)
                txn.writeFile(ToolchainInstalledPayloadLimits.MARKER_NAME, marker.copyBytes())
                installRequire(txn.markerWritten, ToolchainInstalledPayloadResult.Reason.STAGING_FAILED)
                cancellable(cancellation)
                txn.syncDirectories()
                cancellable(cancellation)
                // A last-moment cancellation is rechecked only before the rename; the rename
                // itself is the atomic promotion point and is never undone afterwards.
                val rename = api.renameAtSameFilesystem(
                    stagingBase.descriptor,
                    component(stagingName),
                    contentBase.descriptor,
                    component(contentKey),
                )
                when (rename) {
                    ToolchainInstallRenameResult.MOVED -> staging.promoted = true
                    ToolchainInstallRenameResult.ALREADY_EXISTS -> installFail(ToolchainInstalledPayloadResult.Reason.ALREADY_INSTALLED)
                    ToolchainInstallRenameResult.FAILED -> installFail(ToolchainInstalledPayloadResult.Reason.STAGING_FAILED)
                }
                return ToolchainInstalledPayloadResult.Installed(ToolchainInstalledPayload(staging))
            } finally {
                txn.finish(keep = staging.promoted)
            }
        } finally {
            tree.closeAll()
        }
    }

    private fun cancellable(cancellation: ToolchainInstallCancellation) {
        installRequire(!cancellation.isCancelled, ToolchainInstalledPayloadResult.Reason.CANCELLED)
    }

    private fun materialize(
        txn: StagingTree,
        manifest: DecodedInstalledManifest,
        selected: ToolchainInstalledPayloadPreflight.SelectedLayout,
        cancellation: ToolchainInstallCancellation,
    ) {
        val decodedRows = manifest.assets.files.associateBy { it.path }
        val directories = LinkedHashSet<String>()
        for (row in selected.files) addParents(directories, row.path)
        for (link in selected.links) addParents(directories, link.path)
        val ordered = directories.sortedWith(compareBy<String>({ it.count { c -> c == '/' } }, { it }))
        for (directory in ordered) {
            installRequire(!cancellation.isCancelled, ToolchainInstalledPayloadResult.Reason.CANCELLED)
            txn.createDirectory(directory)
        }
        val archivesById = selected.archives.associateBy { it.id }
        val decodedArchives = HashMap<String, Pair<ByteArray, List<ToolchainPayloadArchive.Entry>>>()
        var decodedTotal = 0L
        for (row in selected.files) {
            installRequire(!cancellation.isCancelled, ToolchainInstalledPayloadResult.Reason.CANCELLED)
            val declared = decodedRows[row.path] ?: installFail(ToolchainInstalledPayloadResult.Reason.INVENTORY_INVALID)
            installRequire(declared == row, ToolchainInstalledPayloadResult.Reason.INVENTORY_INVALID)
            val bytes = when (val origin = row.source) {
                is DeclaredAssetSource.Direct -> readDirect(origin.assetPath, row.size, cancellation)
                is DeclaredAssetSource.ArchiveEntry -> {
                    val archive = archivesById[origin.archive]
                        ?: installFail(ToolchainInstalledPayloadResult.Reason.INVENTORY_INVALID)
                    val decoded = decodedArchives.getOrPut(archive.id) { loadArchive(archive, cancellation) }
                    val entry = try {
                        ToolchainPayloadArchive.entry(decoded.first, decoded.second, origin.entry)
                    } catch (failure: ToolchainPayloadArchive.Failure) {
                        installFail(failure.reason)
                    }
                    val remaining = ToolchainInstalledPayloadLimits.MAX_DECODED_SELECTED_BYTES - decodedTotal
                    try {
                        ToolchainPayloadArchive.decode(decoded.first, entry, minOf(row.size, remaining))
                    } catch (failure: ToolchainPayloadArchive.Failure) {
                        installFail(failure.reason)
                    }
                }
            }
            installRequire(bytes.size.toLong() == row.size, ToolchainInstalledPayloadResult.Reason.PAYLOAD_TOO_LARGE)
            if (bytes.size.toLong() > ToolchainInstalledPayloadLimits.MAX_DECODED_SELECTED_BYTES - decodedTotal) {
                installFail(ToolchainInstalledPayloadResult.Reason.PAYLOAD_TOO_LARGE)
            }
            decodedTotal += bytes.size.toLong()
            installRequire(
                ToolchainInstalledPayloadPreflight.sha256Hex(bytes) == row.sha256,
                ToolchainInstalledPayloadResult.Reason.PAYLOAD_INTEGRITY,
            )
            if (hasElfMagic(bytes)) installFail(ToolchainInstalledPayloadResult.Reason.ARCHIVE_INVALID)
            txn.writeFile(row.path, bytes)
            txn.materializedPaths += row.path
        }
        for (link in selected.links) {
            installRequire(!cancellation.isCancelled, ToolchainInstalledPayloadResult.Reason.CANCELLED)
            txn.createSymlink(link.path, link.nativeFile)
        }
        installRequire(txn.materializedPaths.size == selected.files.size, ToolchainInstalledPayloadResult.Reason.PAYLOAD_INTEGRITY)
    }

    private fun readDirect(assetPath: String, expected: Long, cancellation: ToolchainInstallCancellation): ByteArray {
        val result = source.readDirectAsset(assetPath) ?: installFail(ToolchainInstalledPayloadResult.Reason.SOURCE_UNAVAILABLE)
        val bytes = when (result) {
            is ToolchainInstallSourceResult.Success -> result.bytes
            is ToolchainInstallSourceResult.Failure -> installFail(result.reason)
        }
        installRequire(!cancellation.isCancelled, ToolchainInstalledPayloadResult.Reason.CANCELLED)
        installRequire(bytes.size.toLong() == expected, ToolchainInstalledPayloadResult.Reason.PAYLOAD_INTEGRITY)
        return bytes.copyOf()
    }

    private fun loadArchive(
        archive: DeclaredAssetArchive,
        cancellation: ToolchainInstallCancellation,
    ): Pair<ByteArray, List<ToolchainPayloadArchive.Entry>> {
        val read = source.readArchive(archive) ?: installFail(ToolchainInstalledPayloadResult.Reason.SOURCE_UNAVAILABLE)
        val bytes = when (read) {
            is ToolchainInstallArchiveResult.Read -> read.bytes
            is ToolchainInstallArchiveResult.Failure -> installFail(read.reason)
        }
        installRequire(!cancellation.isCancelled, ToolchainInstalledPayloadResult.Reason.CANCELLED)
        installRequire(bytes.size.toLong() == archive.size, ToolchainInstalledPayloadResult.Reason.PAYLOAD_INTEGRITY)
        installRequire(
            ToolchainInstalledPayloadPreflight.sha256Hex(bytes) == archive.sha256,
            ToolchainInstalledPayloadResult.Reason.PAYLOAD_INTEGRITY,
        )
        val entries = try {
            ToolchainPayloadArchive.entries(bytes)
        } catch (failure: ToolchainPayloadArchive.Failure) {
            installFail(failure.reason)
        }
        return bytes.copyOf() to entries
    }

    private fun addParents(into: MutableSet<String>, path: String) {
        var slash = path.indexOf('/')
        while (slash > 0) {
            into.add(path.substring(0, slash))
            slash = path.indexOf('/', slash + 1)
        }
    }

    private fun hasElfMagic(bytes: ByteArray): Boolean =
        bytes.size >= 4 && bytes[0].toInt() == 0x7f && bytes[1].toInt() == 0x45 &&
            bytes[2].toInt() == 0x4c && bytes[3].toInt() == 0x46
}

private class InstallFailure(val reason: ToolchainInstalledPayloadResult.Reason) : RuntimeException(null, null, false, false)

private fun installFail(reason: ToolchainInstalledPayloadResult.Reason): Nothing = throw InstallFailure(reason)

private fun installRequire(condition: Boolean, reason: ToolchainInstalledPayloadResult.Reason) {
    if (!condition) installFail(reason)
}

private fun component(name: String): ByteArray {
    val bytes = name.toByteArray(StandardCharsets.UTF_8)
    installRequire(
        bytes.size in 1..255 && name != "." && name != ".." && '/' !in name && '\u0000' !in name,
        ToolchainInstalledPayloadResult.Reason.INVALID_REQUEST,
    )
    return bytes
}

private data class BaseDirectory(val descriptor: Int, val absolutePath: String)

private class TxnTree(
    private val api: ToolchainInstalledPayloadSink,
    private val ownerUid: Long,
) {
    private val opened = ArrayList<Int>()

    fun openBase(absolutePath: String): BaseDirectory {
        val descriptor = api.openAbsoluteDirectoryNoFollow(absolutePath.toByteArray(StandardCharsets.UTF_8))
            ?.takeIf { it >= 0 } ?: installFail(ToolchainInstalledPayloadResult.Reason.STORAGE_UNAVAILABLE)
        val metadata = api.fstat(descriptor) ?: installFail(ToolchainInstalledPayloadResult.Reason.STORAGE_UNAVAILABLE)
        installRequire(metadata.isDirectory && metadata.userId == ownerUid, ToolchainInstalledPayloadResult.Reason.STORAGE_UNAVAILABLE)
        opened += descriptor
        return BaseDirectory(descriptor, absolutePath)
    }

    fun closeAll() {
        var index = opened.size - 1
        while (index >= 0) {
            api.close(opened[index])
            index--
        }
        opened.clear()
    }
}

/**
 * One staging directory bound to its own descriptors. Every mutation is descriptor-relative and
 * no-follow; no absolute pathname is used inside the staging tree.
 */
private class StagingTree(
    private val api: ToolchainInstalledPayloadSink,
    private val base: BaseDirectory,
    private val stagingName: String,
    private val ownerUid: Long,
) {
    val materializedPaths = HashSet<String>()
    var markerWritten = false
        private set
    private var rootDirectory = -1
    private val directories = LinkedHashMap<String, Int>()
    private val files = LinkedHashMap<String, Int>()
    private val links = LinkedHashSet<String>()

    /**
     * Cancellation-safe teardown: when promotion did not happen, unlink only this transaction's
     * recorded owned names bottom-up. Never descends by pathname outside the staging tree and
     * never touches another job's staging or another lease's directory.
     */
    private fun removeAllOwned() {
        if (rootDirectory < 0) return
        for ((path, _) in files.entries.toList().asReversed()) {
            val parent = runCatching { directoryDescriptor(parentOf(path)) }.getOrNull() ?: continue
            val metadata = runCatching { api.fstatAtNoFollow(parent, component(leaf(path))) }.getOrNull() ?: continue
            runCatching { api.unlinkAtNoFollow(parent, component(leaf(path)), metadata, directory = false) }
        }
        for (path in links.toList().asReversed()) {
            val parent = runCatching { directoryDescriptor(parentOf(path)) }.getOrNull() ?: continue
            val metadata = runCatching { api.fstatAtNoFollow(parent, component(leaf(path))) }.getOrNull() ?: continue
            runCatching { api.unlinkAtNoFollow(parent, component(leaf(path)), metadata, directory = false) }
        }
        for ((path, _) in directories.entries.toList().sortedByDescending { it.key.count { c -> c == '/' } }) {
            val parent = runCatching { directoryDescriptor(parentOf(path)) }.getOrNull() ?: continue
            val metadata = runCatching { api.fstatAtNoFollow(parent, component(leaf(path))) }.getOrNull() ?: continue
            runCatching { api.unlinkAtNoFollow(parent, component(leaf(path)), metadata, directory = true) }
        }
        // Finally remove this transaction's own staging root, now empty. Another job's staging
        // under the same base is a different name and is never unlinked here.
        val rootMetadata = runCatching { api.fstatAtNoFollow(base.descriptor, component(stagingName)) }.getOrNull() ?: return
        runCatching { api.unlinkAtNoFollow(base.descriptor, component(stagingName), rootMetadata, directory = true) }
    }

    fun createStagingDirectory() {
        val descriptor = api.createDirectoryAtNoFollow(base.descriptor, component(stagingName), ToolchainInstalledPayloadLimits.MODE_DIRECTORY)
            ?.takeIf { it >= 0 } ?: installFail(ToolchainInstalledPayloadResult.Reason.STAGING_FAILED)
        rootDirectory = descriptor
        val metadata = api.fstat(descriptor) ?: installFail(ToolchainInstalledPayloadResult.Reason.STAGING_FAILED)
        installRequire(
            metadata.isDirectory && metadata.userId == ownerUid &&
                metadata.mode and ToolchainInstalledPayloadLimits.MODE_BITS == ToolchainInstalledPayloadLimits.MODE_DIRECTORY,
            ToolchainInstalledPayloadResult.Reason.STAGING_FAILED,
        )
        installRequire(
            api.fstatAtNoFollow(base.descriptor, component(stagingName)) == metadata,
            ToolchainInstalledPayloadResult.Reason.STAGING_FAILED,
        )
    }

    fun createDirectory(path: String) {
        installRequire(path !in directories && path !in materializedPaths, ToolchainInstalledPayloadResult.Reason.LAYOUT_CONFLICT)
        val parent = directoryDescriptor(parentOf(path))
        val name = leaf(path)
        val descriptor = api.createDirectoryAtNoFollow(parent, component(name), ToolchainInstalledPayloadLimits.MODE_DIRECTORY)
            ?.takeIf { it >= 0 } ?: installFail(ToolchainInstalledPayloadResult.Reason.LAYOUT_CONFLICT)
        val metadata = api.fstat(descriptor) ?: installFail(ToolchainInstalledPayloadResult.Reason.STAGING_FAILED)
        installRequire(
            metadata.isDirectory && metadata.userId == ownerUid &&
                metadata.mode and ToolchainInstalledPayloadLimits.MODE_BITS == ToolchainInstalledPayloadLimits.MODE_DIRECTORY,
            ToolchainInstalledPayloadResult.Reason.STAGING_FAILED,
        )
        installRequire(
            api.fstatAtNoFollow(parent, component(name)) == metadata,
            ToolchainInstalledPayloadResult.Reason.STAGING_FAILED,
        )
        directories[path] = descriptor
    }

    fun writeFile(path: String, bytes: ByteArray) {
        installRequire(path !in directories && path !in files, ToolchainInstalledPayloadResult.Reason.LAYOUT_CONFLICT)
        val parent = directoryDescriptor(parentOf(path))
        val name = leaf(path)
        val descriptor = api.createRegularFileAtNoFollow(parent, component(name), ToolchainInstalledPayloadLimits.MODE_FILE)
            ?.takeIf { it >= 0 } ?: installFail(ToolchainInstalledPayloadResult.Reason.STAGING_FAILED)
        val metadata = api.fstat(descriptor) ?: installFail(ToolchainInstalledPayloadResult.Reason.STAGING_FAILED)
        installRequire(
            metadata.isRegularFile && metadata.userId == ownerUid &&
                metadata.mode and ToolchainInstalledPayloadLimits.MODE_BITS == ToolchainInstalledPayloadLimits.MODE_FILE,
            ToolchainInstalledPayloadResult.Reason.STAGING_FAILED,
        )
        installRequire(
            api.fstatAtNoFollow(parent, component(name)) == metadata,
            ToolchainInstalledPayloadResult.Reason.STAGING_FAILED,
        )
        var offset = 0
        while (offset < bytes.size) {
            val requested = minOf(ToolchainInstalledPayloadLimits.CHUNK_BYTES, bytes.size - offset)
            val written = api.pwrite(descriptor, bytes, offset, requested, offset.toLong())
            installRequire(written in 1..requested, ToolchainInstalledPayloadResult.Reason.STAGING_FAILED)
            offset += written
        }
        installRequire(api.fsync(descriptor), ToolchainInstalledPayloadResult.Reason.SYNC_FAILED)
        files[path] = descriptor
        if (path == ToolchainInstalledPayloadLimits.MARKER_NAME) markerWritten = true
    }

    fun createSymlink(path: String, targetName: String) {
        installRequire(path !in directories && path !in files && path !in materializedPaths, ToolchainInstalledPayloadResult.Reason.LAYOUT_CONFLICT)
        val target = component(targetName)
        val parent = directoryDescriptor(parentOf(path))
        val name = leaf(path)
        installRequire(
            api.createSymlinkAtNoFollow(parent, component(name), target),
            ToolchainInstalledPayloadResult.Reason.STAGING_FAILED,
        )
        links += path
    }

    fun syncDirectories() {
        installRequire(api.fsync(rootDirectory), ToolchainInstalledPayloadResult.Reason.SYNC_FAILED)
        for (descriptor in directories.values) installRequire(api.fsync(descriptor), ToolchainInstalledPayloadResult.Reason.SYNC_FAILED)
        for (descriptor in files.values) installRequire(api.fsync(descriptor), ToolchainInstalledPayloadResult.Reason.SYNC_FAILED)
    }

    fun finish(keep: Boolean) {
        if (!keep) removeAllOwned()
        for (descriptor in files.values) api.close(descriptor)
        files.clear()
        for (descriptor in directories.values) api.close(descriptor)
        directories.clear()
        if (rootDirectory >= 0) api.close(rootDirectory)
        rootDirectory = -1
    }

    private fun directoryDescriptor(path: String): Int {
        if (path.isEmpty()) return rootDirectory
        return directories[path] ?: installFail(ToolchainInstalledPayloadResult.Reason.STAGING_FAILED)
    }

    private fun parentOf(path: String): String = if ('/' in path) path.substringBeforeLast('/') else ""

    private fun leaf(path: String): String = path.substringAfterLast('/')
}

private fun newInstallStagingName(): String {
    val bytes = ByteArray(16)
    java.security.SecureRandom().nextBytes(bytes)
    return ToolchainInstalledPayloadLimits.STAGING_PREFIX + hex(bytes)
}
