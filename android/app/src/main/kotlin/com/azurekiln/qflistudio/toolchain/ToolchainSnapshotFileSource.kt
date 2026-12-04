package com.azurekiln.qflistudio.toolchain

import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/** Safe, non-path-bearing result; a success is detached input, not a staged or runnable lease. */
internal sealed class ToolchainSnapshotCaptureResult {
    data class Success(val input: ToolchainProjectSnapshotInput) : ToolchainSnapshotCaptureResult()
    data class Failure(val reason: Reason) : ToolchainSnapshotCaptureResult()

    enum class Reason {
        INVALID_ROOT,
        INVALID_PATHS,
        TOO_MANY_FILES,
        BYTE_LIMIT_EXCEEDED,
        NOT_FOUND,
        NOT_REGULAR_FILE,
        OWNERSHIP_OR_MODE,
        FILE_CHANGED,
        SOURCE_UNAVAILABLE,
        SOURCE_IO_FAILED,
    }
}

/** Returns relative names/owned bytes only, never a source path, descriptor or platform exception. */
internal interface ToolchainSnapshotFileSource {
    /** Explicit subset only: the caller remains responsible for selecting every local dependency. */
    fun capture(
        sourceRoot: String,
        entryPath: String,
        relativePaths: List<String>,
        overlays: List<ToolchainProjectSnapshotFile> = emptyList(),
    ): ToolchainSnapshotCaptureResult

    /** Inventories the complete selected tree without following links, including hidden files. */
    fun captureWholeProject(
        sourceRoot: String,
        entryPath: String,
        overlays: List<ToolchainProjectSnapshotFile> = emptyList(),
    ): ToolchainSnapshotCaptureResult
}

/**
 * The narrow Linux descriptor API required by the Android source adapter.
 * The Android API-29 public Java surface has no descriptor-relative openat call.
 * A Next-owned JNI implementation must uphold each operation's no-follow contract.
 *
 * FROZEN Unit2B JNI contract: returned fd >= 0 is owned by the caller; null means
 * failure with no fd transferred. Never close an input fd or return an input fd as
 * a newly owned fd. Any native temporary fd/dir stream must close before return.
 * Components are strict UTF-8 bytes without NUL, slash, dot or dot-dot. Validate
 * again in native code before passing them to libc. Failures must not contain
 * source paths. No hidden APIs, canonicalPath or /proc/self/fd pathname fallback.
 */
internal interface ToolchainSnapshotDescriptorApi {
    /** Opens every absolute path component from `/` with O_PATH|O_DIRECTORY|O_NOFOLLOW|O_CLOEXEC. */
    fun openAbsoluteDirectoryNoFollow(absolutePathUtf8: ByteArray): Int?

    /** Uses openat on the parent descriptor with O_PATH|O_DIRECTORY|O_NOFOLLOW|O_CLOEXEC. */
    fun openDirectoryAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray): Int?

    /** Uses openat with O_RDONLY|O_NOFOLLOW|O_NONBLOCK|O_CLOEXEC, then requires a regular file. */
    fun openRegularFileAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray): Int?

    /** fstat of this descriptor; no pathname lookup is permitted. */
    fun fstat(descriptor: Int): ToolchainSnapshotFileStat?

    /** fstatat(parent, component, AT_SYMLINK_NOFOLLOW); report symlink type, never follow it. */
    fun fstatAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray): ToolchainSnapshotFileStat?

    /**
     * Lists only the selected root or one of its descendants, never absolute ancestors.
     * Open a private read descriptor using openat(directoryDescriptor, ".",
     * O_RDONLY|O_DIRECTORY|O_NOFOLLOW|O_CLOEXEC), then fdopendir/readdir/closedir.
     * Do not consume, close or alter the caller's O_PATH descriptor or its offset.
     * Return raw name bytes excluding dot/dot-dot, without relying on dirent.d_type.
     * null on I/O error, more than maxEntries, or any name longer than maxNameBytes;
     * never return a truncated/partial list. Bound allocation before copying names.
     */
    fun listDirectoryNamesNoFollow(
        directoryDescriptor: Int,
        maxEntries: Int,
        maxNameBytes: Int,
    ): Array<ByteArray>?

    /** Bounded pread; 0 only at EOF, -1/exception on failure; validate array bounds and offset. */
    fun pread(descriptor: Int, buffer: ByteArray, offset: Int, count: Int, fileOffset: Long): Int

    /** Closes exactly this owned fd once; false on failure. Never retry close after EINTR. */
    fun close(descriptor: Int): Boolean
}

/** Stable fstat fields; atime is intentionally excluded because capture itself may change it. */
internal data class ToolchainSnapshotFileStat(
    val device: Long,
    val inode: Long,
    val mode: Int,
    val linkCount: Long,
    val userId: Long,
    val groupId: Long,
    val size: Long,
    val modifiedSeconds: Long,
    val modifiedNanos: Int,
    val changedSeconds: Long,
    val changedNanos: Int,
) {
    val isDirectory: Boolean
        get() = mode and S_IFMT == S_IFDIR

    val isRegularFile: Boolean
        get() = mode and S_IFMT == S_IFREG

    fun isSameVersion(other: ToolchainSnapshotFileStat): Boolean = this == other

    companion object {
        private const val S_IFMT = 0xF000
        private const val S_IFDIR = 0x4000
        private const val S_IFREG = 0x8000
    }
}

/**
 * Android/Linux policy over the frozen injected JNI seam; there is no pathname-based fallback.
 * The native binding/loader is owned separately. A missing binding fails SOURCE_UNAVAILABLE.
 *
 * This detects cooperating edits/replacements, not hostile same-UID mutation or a global
 * atomic filesystem transaction. It neither interprets package imports nor rewrites paths
 * embedded in file contents; dependency validation and private staging remain separate gates.
 */
internal class AndroidToolchainSnapshotFileSource(
    private val descriptors: ToolchainSnapshotDescriptorApi,
    private val expectedOwnerUid: Long,
) : ToolchainSnapshotFileSource {
    init {
        require(expectedOwnerUid >= 0L) { "Snapshot owner UID must be nonnegative." }
    }

    override fun capture(
        sourceRoot: String,
        entryPath: String,
        relativePaths: List<String>,
        overlays: List<ToolchainProjectSnapshotFile>,
    ): ToolchainSnapshotCaptureResult = captureSafely(sourceRoot, entryPath, relativePaths, overlays)

    override fun captureWholeProject(
        sourceRoot: String,
        entryPath: String,
        overlays: List<ToolchainProjectSnapshotFile>,
    ): ToolchainSnapshotCaptureResult = captureSafely(sourceRoot, entryPath, null, overlays)

    private fun captureSafely(
        sourceRoot: String,
        entryPath: String,
        relativePaths: List<String>?,
        overlays: List<ToolchainProjectSnapshotFile>,
    ): ToolchainSnapshotCaptureResult = try {
        // Bound and detach caller collections before any descriptor operation or allocation by size.
        val rootBytes = encodeAbsoluteRoot(sourceRoot)
        val plan = makePlan(entryPath, relativePaths, overlays)
        val input = owned(openRoot(rootBytes)) { root -> captureFromRoot(root, rootBytes, plan) }
        ToolchainSnapshotCaptureResult.Success(input)
    } catch (failure: CaptureFailure) {
        ToolchainSnapshotCaptureResult.Failure(failure.reason)
    } catch (_: LinkageError) {
        ToolchainSnapshotCaptureResult.Failure(ToolchainSnapshotCaptureResult.Reason.SOURCE_UNAVAILABLE)
    } catch (_: Exception) {
        // Never retain a native/Java exception, cause or pathname in a public result.
        ToolchainSnapshotCaptureResult.Failure(ToolchainSnapshotCaptureResult.Reason.SOURCE_IO_FAILED)
    }

    private fun captureFromRoot(root: Int, rootBytes: ByteArray, plan: CapturePlan): ToolchainProjectSnapshotInput {
        val rootStat = stat(root)
        checkDirectory(rootStat)
        val overlayPaths = plan.overlays.mapTo(HashSet()) { it.path }
        val initial = inventory(root, rootStat, plan.diskPaths, overlayPaths)
        // Even an empty source directory cannot become an overlay's regular file.
        check(overlayPaths.none { it in initial.directories }, ToolchainSnapshotCaptureResult.Reason.INVALID_PATHS)
        val candidates = initial.files.filterKeys { it !in overlayPaths }
        val effectivePaths = candidates.keys + overlayPaths
        check(effectivePaths.size <= ToolchainProjectSnapshotLimits.MAX_REGULAR_FILES,
            ToolchainSnapshotCaptureResult.Reason.TOO_MANY_FILES)
        check(plan.entryPath in effectivePaths, ToolchainSnapshotCaptureResult.Reason.INVALID_PATHS)

        var total = plan.overlayBytes
        for (candidate in candidates.values) {
            check(candidate.size <= ToolchainProjectSnapshotLimits.MAX_DECODED_BYTES - total,
                ToolchainSnapshotCaptureResult.Reason.BYTE_LIMIT_EXCEEDED)
            total += candidate.size
        }
        validateEffectivePaths(candidates.keys, plan.overlays)

        val files = ArrayList<ToolchainProjectSnapshotFile>(candidates.size)
        for ((path, expected) in candidates) {
            val bytes = withParent(root, path, initial.directories) { parent, name ->
                check(atStat(parent, name).isSameVersion(expected), ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
                val fd = descriptors.openRegularFileAtNoFollow(parent, name)
                    ?: fail(ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
                val content = owned(validFd(fd)) { file -> readStableFile(file, expected) }
                check(atStat(parent, name).isSameVersion(expected), ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
                content
            }
            files.add(ToolchainProjectSnapshotFile(path, bytes))
        }

        // Rewalk after the last read: detect additions, removals, replacements and earlier-file edits.
        val final = inventory(root, rootStat, plan.diskPaths, overlayPaths)
        check(initial == final, ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
        check(stat(root).isSameVersion(rootStat), ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
        // Detect retargeting of the absolute source-root name as well as its pinned descriptor.
        owned(openRoot(rootBytes)) { reopened ->
            check(stat(reopened).isSameVersion(rootStat), ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
        }
        return ToolchainProjectSnapshotInput(plan.entryPath, files, plan.overlays)
    }

    private fun inventory(
        root: Int,
        expectedRoot: ToolchainSnapshotFileStat,
        selected: List<String>?,
        overlayPaths: Set<String>,
    ): SourceInventory {
        check(stat(root).isSameVersion(expectedRoot), ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
        val result = SourceInventory()
        result.directories[""] = expectedRoot
        if (selected == null) {
            walk(root, "", expectedRoot, result)
        } else {
            for (path in selected) {
                withParent(root, path, result.directories, discover = true) { parent, name ->
                    val metadata = atStat(parent, name)
                    checkFile(metadata, expectedRoot.device)
                    result.files[path] = metadata
                }
            }
            // A null fstatat cannot distinguish absence from I/O failure. Prove overlay
            // absence with a complete bounded listing, never by accepting a failed stat.
            for (path in overlayPaths) inventoryOverlay(root, path, result)
        }
        check(stat(root).isSameVersion(expectedRoot), ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
        return result
    }

    private fun walk(directory: Int, prefix: String, expected: ToolchainSnapshotFileStat, result: SourceInventory) {
        check(stat(directory).isSameVersion(expected), ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
        val names = directoryNames(directory, prefix, result)
        for ((name, raw) in names) {
            val path = if (prefix.isEmpty()) name else "$prefix/$name"
            validatePath(path)
            val metadata = atStat(directory, raw)
            if (metadata.isDirectory) {
                checkDirectory(metadata, expected.device)
                result.directories[path] = metadata
                val child = descriptors.openDirectoryAtNoFollow(directory, raw)
                    ?: fail(ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
                owned(validFd(child)) { fd -> walk(fd, path, metadata, result) }
            } else {
                checkFile(metadata, expected.device)
                check(result.files.size < ToolchainProjectSnapshotLimits.MAX_REGULAR_FILES,
                    ToolchainSnapshotCaptureResult.Reason.TOO_MANY_FILES)
                result.files[path] = metadata
            }
            check(atStat(directory, raw).isSameVersion(metadata), ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
        }
        check(stat(directory).isSameVersion(expected), ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
    }

    private fun directoryNames(
        directory: Int,
        prefix: String,
        result: SourceInventory,
    ): Map<String, ByteArray> {
        result.listings[prefix]?.let { return it }
        val nameLimit = minOf(MAX_DIRECTORY_ENTRIES, MAX_VISITED_ENTRIES - result.visitedEntries)
        check(nameLimit >= 0, ToolchainSnapshotCaptureResult.Reason.SOURCE_IO_FAILED)
        val names = descriptors.listDirectoryNamesNoFollow(directory, nameLimit, MAX_COMPONENT_UTF8_BYTES)
            ?: fail(ToolchainSnapshotCaptureResult.Reason.SOURCE_IO_FAILED)
        check(names.size <= nameLimit, ToolchainSnapshotCaptureResult.Reason.SOURCE_IO_FAILED)
        // Reserve all siblings before descending, so pending names cannot exceed the tree budget.
        result.visitedEntries += names.size
        val decoded = sortedMapOf<String, ByteArray>()
        for (raw in names) {
            val name = decodeName(raw)
            check(decoded.put(name, raw.copyOf()) == null, ToolchainSnapshotCaptureResult.Reason.INVALID_PATHS)
        }
        result.listings[prefix] = decoded
        return decoded
    }

    private fun inventoryOverlay(root: Int, path: String, result: SourceInventory) {
        val components = path.split('/')
        fun descend(directory: Int, index: Int, prefix: String) {
            val expected = result.directories[prefix] ?: fail(ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
            check(stat(directory).isSameVersion(expected), ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
            val raw = directoryNames(directory, prefix, result)[components[index]]
            if (raw != null) {
                val childPath = if (prefix.isEmpty()) components[index] else "$prefix/${components[index]}"
                val metadata = atStat(directory, raw)
                if (index == components.lastIndex) {
                    check(!metadata.isDirectory, ToolchainSnapshotCaptureResult.Reason.INVALID_PATHS)
                    checkFile(metadata, expected.device)
                    result.files[childPath] = metadata
                } else {
                    checkDirectory(metadata, expected.device)
                    val previous = result.directories.put(childPath, metadata)
                    check(previous == null || previous == metadata, ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
                    val child = descriptors.openDirectoryAtNoFollow(directory, raw)
                        ?: fail(ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
                    owned(validFd(child)) { fd -> descend(fd, index + 1, childPath) }
                }
                check(atStat(directory, raw).isSameVersion(metadata), ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
            }
            check(stat(directory).isSameVersion(expected), ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
        }
        descend(root, 0, "")
    }

    private fun <T> withParent(
        root: Int,
        path: String,
        directories: MutableMap<String, ToolchainSnapshotFileStat>,
        discover: Boolean = false,
        action: (Int, ByteArray) -> T,
    ): T {
        val components = path.split('/')
        fun descend(parent: Int, index: Int, prefix: String): T {
            val expectedParent = directories[prefix] ?: fail(ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
            check(stat(parent).isSameVersion(expectedParent), ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
            val name = components[index].toByteArray(StandardCharsets.UTF_8)
            val value = if (index == components.lastIndex) {
                action(parent, name)
            } else {
                val childPath = if (prefix.isEmpty()) components[index] else "$prefix/${components[index]}"
                val metadata = atStat(parent, name)
                checkDirectory(metadata, expectedParent.device)
                if (discover && childPath !in directories) directories[childPath] = metadata
                check(metadata == directories[childPath], ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
                val child = descriptors.openDirectoryAtNoFollow(parent, name)
                    ?: fail(ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
                val nested = owned(validFd(child)) { fd -> descend(fd, index + 1, childPath) }
                check(atStat(parent, name).isSameVersion(metadata), ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
                nested
            }
            check(stat(parent).isSameVersion(expectedParent), ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
            return value
        }
        return descend(root, 0, "")
    }

    private fun readStableFile(descriptor: Int, expected: ToolchainSnapshotFileStat): ByteArray {
        check(stat(descriptor).isSameVersion(expected), ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
        val bytes = ByteArray(expected.size.toInt()) // Aggregate size was checked before any file allocation.
        var offset = 0
        while (offset < bytes.size) {
            val requested = minOf(READ_BUFFER_BYTES, bytes.size - offset)
            val count = descriptors.pread(descriptor, bytes, offset, requested, offset.toLong())
            check(count >= 0, ToolchainSnapshotCaptureResult.Reason.SOURCE_IO_FAILED)
            check(count in 1..requested, ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
            offset += count
        }
        val eof = descriptors.pread(descriptor, ByteArray(1), 0, 1, expected.size)
        check(eof >= 0, ToolchainSnapshotCaptureResult.Reason.SOURCE_IO_FAILED)
        check(eof == 0, ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
        check(stat(descriptor).isSameVersion(expected), ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
        return bytes
    }

    private fun checkFile(metadata: ToolchainSnapshotFileStat, device: Long) {
        check(metadata.isRegularFile, ToolchainSnapshotCaptureResult.Reason.NOT_REGULAR_FILE)
        checkMetadata(metadata, device)
        check(metadata.mode and OWNER_READ != 0, ToolchainSnapshotCaptureResult.Reason.OWNERSHIP_OR_MODE)
    }

    private fun checkDirectory(metadata: ToolchainSnapshotFileStat, device: Long = metadata.device) {
        check(metadata.isDirectory, ToolchainSnapshotCaptureResult.Reason.INVALID_ROOT)
        checkMetadata(metadata, device)
        check(metadata.mode and OWNER_SEARCH != 0, ToolchainSnapshotCaptureResult.Reason.OWNERSHIP_OR_MODE)
    }

    private fun checkMetadata(metadata: ToolchainSnapshotFileStat, device: Long) {
        check(metadata.userId == expectedOwnerUid && metadata.mode and UNSAFE_MODE_BITS == 0,
            ToolchainSnapshotCaptureResult.Reason.OWNERSHIP_OR_MODE)
        check(metadata.device == device && metadata.linkCount > 0L && metadata.size >= 0L &&
            metadata.modifiedNanos in 0..999_999_999 && metadata.changedNanos in 0..999_999_999,
            ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)
    }

    private fun stat(descriptor: Int): ToolchainSnapshotFileStat =
        descriptors.fstat(descriptor) ?: fail(ToolchainSnapshotCaptureResult.Reason.SOURCE_IO_FAILED)

    private fun atStat(parent: Int, name: ByteArray): ToolchainSnapshotFileStat =
        descriptors.fstatAtNoFollow(parent, name) ?: fail(ToolchainSnapshotCaptureResult.Reason.FILE_CHANGED)

    private fun openRoot(bytes: ByteArray): Int = validFd(
        descriptors.openAbsoluteDirectoryNoFollow(bytes) ?: fail(ToolchainSnapshotCaptureResult.Reason.SOURCE_IO_FAILED),
    )

    private fun validFd(fd: Int): Int {
        check(fd >= 0, ToolchainSnapshotCaptureResult.Reason.SOURCE_IO_FAILED)
        return fd
    }

    private fun <T> owned(descriptor: Int, action: (Int) -> T): T {
        try {
            return action(descriptor)
        } finally {
            // Call once even on failure. Never retry a close that may already have consumed its fd.
            check(descriptors.close(descriptor), ToolchainSnapshotCaptureResult.Reason.SOURCE_IO_FAILED)
        }
    }

    private fun makePlan(
        entryPath: String,
        relativePaths: List<String>?,
        overlays: List<ToolchainProjectSnapshotFile>,
    ): CapturePlan {
        validatePath(entryPath)
        val paths = relativePaths?.let { copyBounded(it) }
        paths?.forEach(::validatePath)
        check(paths == null || paths.toSet().size == paths.size, ToolchainSnapshotCaptureResult.Reason.INVALID_PATHS)
        val copiedOverlays = copyBounded(overlays)
        val overlayPaths = copiedOverlays.mapTo(HashSet()) { it.path }
        check(overlayPaths.size == copiedOverlays.size, ToolchainSnapshotCaptureResult.Reason.INVALID_PATHS)
        var overlayBytes = 0L
        for (overlay in copiedOverlays) {
            check(overlay.entry.decodedBytes <= ToolchainProjectSnapshotLimits.MAX_DECODED_BYTES - overlayBytes,
                ToolchainSnapshotCaptureResult.Reason.BYTE_LIMIT_EXCEEDED)
            overlayBytes += overlay.entry.decodedBytes
        }
        val selected = paths?.filterNot(overlayPaths::contains)
        if (selected != null) {
            check(entryPath in selected || entryPath in overlayPaths, ToolchainSnapshotCaptureResult.Reason.INVALID_PATHS)
            check(selected.size + copiedOverlays.size <= ToolchainProjectSnapshotLimits.MAX_REGULAR_FILES,
                ToolchainSnapshotCaptureResult.Reason.TOO_MANY_FILES)
            validateEffectivePaths(selected, copiedOverlays)
        } else {
            validateEffectivePaths(emptyList(), copiedOverlays)
        }
        return CapturePlan(entryPath, selected, copiedOverlays, overlayBytes)
    }

    private fun <T> copyBounded(values: List<T>): List<T> {
        val limit = ToolchainProjectSnapshotLimits.MAX_REGULAR_FILES
        val copied = ArrayList<T>(minOf(values.size, limit))
        val iterator = values.iterator()
        while (iterator.hasNext()) {
            check(copied.size < limit, ToolchainSnapshotCaptureResult.Reason.TOO_MANY_FILES)
            copied.add(iterator.next())
        }
        return copied
    }

    private fun validateEffectivePaths(paths: Collection<String>, overlays: List<ToolchainProjectSnapshotFile>) {
        try {
            ToolchainProjectSnapshotInventory(
                paths.map { ToolchainProjectSnapshotEntry(it, 0L, ZERO_DIGEST) } + overlays.map { it.entry },
            )
        } catch (_: IllegalArgumentException) {
            fail(ToolchainSnapshotCaptureResult.Reason.INVALID_PATHS)
        }
    }

    private fun encodeAbsoluteRoot(path: String): ByteArray {
        check(path.isNotEmpty() && path.length < MAX_ROOT_UTF8_BYTES && path.startsWith('/') && '\u0000' !in path,
            ToolchainSnapshotCaptureResult.Reason.INVALID_ROOT)
        if (path != "/") {
            for (component in path.substring(1).split('/')) {
                check(component.isNotEmpty() && component != "." && component != "..",
                    ToolchainSnapshotCaptureResult.Reason.INVALID_ROOT)
                check(encodeUtf8(component, ToolchainSnapshotCaptureResult.Reason.INVALID_ROOT).size <= MAX_COMPONENT_UTF8_BYTES,
                    ToolchainSnapshotCaptureResult.Reason.INVALID_ROOT)
            }
        }
        val bytes = encodeUtf8(path, ToolchainSnapshotCaptureResult.Reason.INVALID_ROOT)
        check(bytes.size < MAX_ROOT_UTF8_BYTES, ToolchainSnapshotCaptureResult.Reason.INVALID_ROOT)
        return bytes
    }

    private fun decodeName(raw: ByteArray): String {
        check(raw.size in 1..MAX_COMPONENT_UTF8_BYTES, ToolchainSnapshotCaptureResult.Reason.INVALID_PATHS)
        val name = try {
            StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(raw)).toString()
        } catch (_: Exception) {
            fail(ToolchainSnapshotCaptureResult.Reason.INVALID_PATHS)
        }
        check('/' !in name, ToolchainSnapshotCaptureResult.Reason.INVALID_PATHS)
        validatePath(name)
        return name
    }

    private fun encodeUtf8(value: String, reason: ToolchainSnapshotCaptureResult.Reason): ByteArray = try {
        val encoded = StandardCharsets.UTF_8.newEncoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT).encode(CharBuffer.wrap(value))
        ByteArray(encoded.remaining()).also { encoded.get(it) }
    } catch (_: Exception) {
        fail(reason)
    }

    private fun validatePath(path: String) {
        try {
            ToolchainProjectSnapshotPath.validate(path)
        } catch (_: IllegalArgumentException) {
            fail(ToolchainSnapshotCaptureResult.Reason.INVALID_PATHS)
        }
    }

    private fun check(condition: Boolean, reason: ToolchainSnapshotCaptureResult.Reason) {
        if (!condition) fail(reason)
    }

    private fun fail(reason: ToolchainSnapshotCaptureResult.Reason): Nothing = throw CaptureFailure(reason)

    private class CaptureFailure(val reason: ToolchainSnapshotCaptureResult.Reason) : Exception()

    private data class CapturePlan(
        val entryPath: String,
        val diskPaths: List<String>?,
        val overlays: List<ToolchainProjectSnapshotFile>,
        val overlayBytes: Long,
    )

    private data class SourceInventory(
        val directories: MutableMap<String, ToolchainSnapshotFileStat> = LinkedHashMap(),
        val files: MutableMap<String, ToolchainSnapshotFileStat> = LinkedHashMap(),
    ) {
        var visitedEntries: Int = 0
        // Per-inventory cache only; identity comparison uses complete file and directory stats.
        val listings: MutableMap<String, Map<String, ByteArray>> = HashMap()
    }

    companion object {
        /** Production defaults use only the Next-owned binding; missing JNI never falls back to paths. */
        fun createAndroid(
            descriptors: ToolchainSnapshotDescriptorApi? = NativeToolchainSnapshotDescriptors.loadOrNull(),
            expectedOwnerUid: Long = android.os.Process.myUid().toLong(),
        ): ToolchainSnapshotFileSource = if (descriptors == null) {
            UnavailableSource
        } else {
            AndroidToolchainSnapshotFileSource(descriptors, expectedOwnerUid)
        }

        private const val READ_BUFFER_BYTES = 16 * 1024
        private const val MAX_COMPONENT_UTF8_BYTES = 255
        private const val MAX_ROOT_UTF8_BYTES = 4096
        private const val MAX_DIRECTORY_ENTRIES = ToolchainProjectSnapshotLimits.MAX_REGULAR_FILES
        private const val MAX_VISITED_ENTRIES = ToolchainProjectSnapshotLimits.MAX_REGULAR_FILES *
            ToolchainProjectSnapshotLimits.MAX_PATH_COMPONENTS
        private const val OWNER_READ = 0x100
        private const val OWNER_SEARCH = 0x40
        private const val UNSAFE_MODE_BITS = 0xC12 // setuid/setgid or group/other write
        private val ZERO_DIGEST = "0".repeat(64)
    }

    private object UnavailableSource : ToolchainSnapshotFileSource {
        override fun capture(
            sourceRoot: String,
            entryPath: String,
            relativePaths: List<String>,
            overlays: List<ToolchainProjectSnapshotFile>,
        ): ToolchainSnapshotCaptureResult = unavailable()

        override fun captureWholeProject(
            sourceRoot: String,
            entryPath: String,
            overlays: List<ToolchainProjectSnapshotFile>,
        ): ToolchainSnapshotCaptureResult = unavailable()

        private fun unavailable() = ToolchainSnapshotCaptureResult.Failure(
            ToolchainSnapshotCaptureResult.Reason.SOURCE_UNAVAILABLE,
        )
    }

}
