package com.azurekiln.qflistudio.toolchain

import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom

/** Additive write/cleanup seam; the frozen read-only descriptor API is unchanged. */
internal interface ToolchainSnapshotMutationDescriptorApi : ToolchainSnapshotDescriptorApi {
    /**
     * Exclusive mkdirat, then open the created child without following links. Success transfers one
     * owned O_RDONLY|O_DIRECTORY|O_NOFOLLOW|O_CLOEXEC fd. Accept only 0700. null transfers no fd;
     * failed rollback may leave a name, which the caller must quarantine rather than adopt.
     */
    fun createDirectoryAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray, mode: Int): Int?

    /**
     * openat O_WRONLY|O_CREAT|O_EXCL|O_NOFOLLOW|O_CLOEXEC; require a regular file, mode 0600.
     * Success transfers one owned writable fd. null transfers no fd; failed rollback may leave
     * a name, which the caller must quarantine rather than adopt.
     */
    fun createRegularFileAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray, mode: Int): Int?

    /** Bounded pwrite, at most 16 KiB requested. Return positive partial progress or -1 on failure. */
    fun pwrite(descriptor: Int, buffer: ByteArray, offset: Int, count: Int, fileOffset: Long): Int

    /** fsync this fd without consuming it. */
    fun fsync(descriptor: Int): Boolean

    /** Verify the expected no-follow identity and mode through the pinned fd. Recheck fd and
     * parent/name binding afterwards and return the post-operation stat. Accept only file 0600/0400
     * or directory 0700/0500; never create executable project files.
     */
    fun setModeAtNoFollow(
        parentDescriptor: Int,
        componentUtf8: ByteArray,
        expected: ToolchainSnapshotFileStat,
        mode: Int,
    ): ToolchainSnapshotFileStat?

    /**
     * Verify expected type/uid/device/inode without following links, then unlinkat the name.
     * Use AT_REMOVEDIR only when directory is true. false removes nothing; never recurse here.
     */
    fun unlinkAtNoFollow(
        parentDescriptor: Int,
        componentUtf8: ByteArray,
        expected: ToolchainSnapshotFileStat,
        directory: Boolean,
    ): Boolean
}

internal sealed class ToolchainSnapshotMaterializationResult {
    data class Ready(val snapshot: ToolchainMaterializedProjectSnapshot) : ToolchainSnapshotMaterializationResult()
    data class Failure(
        val reason: Reason,
        val quarantine: ToolchainMaterializedProjectSnapshot? = null,
    ) : ToolchainSnapshotMaterializationResult()

    enum class Reason {
        SOURCE_UNAVAILABLE,
        INVALID_PRIVATE_ROOT,
        INVALID_SESSION,
        MATERIALIZATION_FAILED,
        FILE_CHANGED,
    }
}

internal enum class ToolchainSnapshotCleanupResult {
    RELEASED,
    STALE_SESSION,
    CLEANUP_UNCONFIRMED,
    RETAINED_TREE_CHANGED,
    RETAINED_CLEANUP_FAILED,
}

/**
 * Materializes detached input under an injected app-private noBackupFilesDir, never a workspace.
 * Dependency/package-config validation remains a separate prelaunch gate. No executable bits,
 * process launch, wire fields, or same-UID hostile-code isolation are provided by this unit.
 */
internal class ToolchainProjectSnapshotMaterializer(
    private val privateRoot: String,
    private val descriptors: ToolchainSnapshotMutationDescriptorApi?,
    private val expectedOwnerUid: Long,
    private val rootNameFactory: () -> String = ::newSnapshotRootName,
) {
    init {
        require(expectedOwnerUid >= 0L) { "Snapshot owner UID must be nonnegative." }
    }

    fun materialize(
        input: ToolchainProjectSnapshotInput,
        sessionId: String,
        generation: Long,
    ): ToolchainSnapshotMaterializationResult {
        val api = descriptors ?: return failure(ToolchainSnapshotMaterializationResult.Reason.SOURCE_UNAVAILABLE)
        if (!SNAPSHOT_SESSION.matches(sessionId) || generation <= 0L) {
            return failure(ToolchainSnapshotMaterializationResult.Reason.INVALID_SESSION)
        }
        var tree: ToolchainMaterializedProjectSnapshot? = null
        var base: Int? = null
        return try {
            val baseBytes = snapshotAbsolutePath(privateRoot)
            val name = rootNameFactory()
            snapshotRequire(SNAPSHOT_ROOT_NAME.matches(name), ToolchainSnapshotMaterializationResult.Reason.INVALID_SESSION)
            snapshotRequire(baseBytes.size + 1 + name.length < 4096,
                ToolchainSnapshotMaterializationResult.Reason.INVALID_PRIVATE_ROOT)
            val baseFd = snapshotFd(api.openAbsoluteDirectoryNoFollow(baseBytes))
            base = baseFd
            val baseStat = api.fstat(baseFd) ?: snapshotFail()
            snapshotRequire(baseStat.isDirectory && snapshotMetadata(baseStat, expectedOwnerUid, baseStat.device) &&
                baseStat.mode and SNAPSHOT_PERMISSIONS == SNAPSHOT_DIR_WRITABLE,
                ToolchainSnapshotMaterializationResult.Reason.INVALID_PRIVATE_ROOT)
            val owned = ToolchainMaterializedProjectSnapshot(
                api, privateRoot, baseBytes, baseFd, baseStat, name, input, sessionId, generation, expectedOwnerUid,
            )
            tree = owned
            base = null // Ownership transfers to the handle before the first mutation.
            owned.construct()
            ToolchainSnapshotMaterializationResult.Ready(owned)
        } catch (caught: SnapshotMaterializerFailure) {
            tree?.quarantine()
            failure(caught.reason, tree)
        } catch (_: LinkageError) {
            tree?.quarantine()
            failure(ToolchainSnapshotMaterializationResult.Reason.SOURCE_UNAVAILABLE, tree)
        } catch (_: Exception) {
            tree?.quarantine()
            failure(ToolchainSnapshotMaterializationResult.Reason.MATERIALIZATION_FAILED, tree)
        } finally {
            // No fd/path/native exception is exposed. A failed close cannot produce Ready.
            base?.let { fd ->
                try { api.close(fd) } catch (_: Exception) { /* A failure result already owns no usable tree. */ }
                catch (_: LinkageError) { /* Missing binding also cannot produce Ready. */ }
            }
        }
    }

    private fun failure(
        reason: ToolchainSnapshotMaterializationResult.Reason,
        tree: ToolchainMaterializedProjectSnapshot? = null,
    ) = ToolchainSnapshotMaterializationResult.Failure(reason, tree)

    companion object {
        /** The native owner injects the mutation binding. Absent binding always fails closed. */
        fun createAndroid(
            privateRoot: String,
            expectedOwnerUid: Long,
            descriptors: ToolchainSnapshotMutationDescriptorApi? = null,
        ) = ToolchainProjectSnapshotMaterializer(privateRoot, descriptors, expectedOwnerUid)
    }
}

/** Owns one random child name, recorded inode tree and generation; deliberately has no close(). */
internal class ToolchainMaterializedProjectSnapshot internal constructor(
    private val api: ToolchainSnapshotMutationDescriptorApi,
    private val privateRoot: String,
    private val privateRootBytes: ByteArray,
    private var baseDescriptor: Int?,
    private val baseStat: ToolchainSnapshotFileStat,
    private val rootName: String,
    private val input: ToolchainProjectSnapshotInput,
    val sessionId: String,
    val generation: Long,
    private val ownerUid: Long,
) {
    enum class State { CONSTRUCTING, READY, QUARANTINED, CLEANUP_CONFIRMED, RELEASED }

    private class Record(
        val path: String,
        val parentPath: String?,
        val name: String,
        val directory: Boolean,
        var stat: ToolchainSnapshotFileStat,
        val entry: ToolchainProjectSnapshotEntry? = null,
        var verified: Boolean = false,
    )

    /** A create call with no trusted returned fd remains explicitly unreclaimable. */
    private data class AmbiguousMutation(
        val parentPath: String?,
        val name: String,
        val directory: Boolean,
    )

    private val records = LinkedHashMap<String, Record>()
    private val children = HashMap<String, LinkedHashSet<String>>()
    private val ambiguousMutations = LinkedHashSet<AmbiguousMutation>()
    private val lease = ToolchainProjectSnapshotLease(generation, input.inventory)
    private val rootNameBytes = rootName.toByteArray(StandardCharsets.UTF_8)
    private var currentState = State.CONSTRUCTING
    private var closureCertain = true
    private var recordingCertain = true
    private var sealedTree = false
    private var cleanupStarted = false
    private var removed = false

    val state: State
        get() = synchronized(this) { currentState }

    val inventory: ToolchainProjectSnapshotInventory
        get() = input.inventory

    val entryPath: String
        get() = input.entry

    /** Only the staged root is exposed. This path is usable only after a successful launch check. */
    val projectRoot: String
        get() = "$privateRoot/$rootName"

    internal fun construct() = synchronized(this) {
        check(currentState == State.CONSTRUCTING)
        verifyBase()
        val directories = requiredDirectories()
        // No source directory is copied unless a bounded regular input file needs it.
        createDirectory("", null, rootName)
        for (path in directories.sortedWith(compareBy<String>({ snapshotDepth(it) }, { it }))) {
            createDirectory(path, snapshotParent(path), snapshotName(path))
        }
        for (file in input.files) writeFile(file)
        for (record in records.values.filter { it.directory }
            .sortedWith(compareByDescending<Record> { snapshotDepth(it.path) }.thenByDescending { it.path })) {
            changeMode(record, SNAPSHOT_DIR_SEALED)
        }
        snapshotRequire(verifyTree(strictDirectories = true, requireFullInput = true, hashes = true),
            ToolchainSnapshotMaterializationResult.Reason.FILE_CHANGED)
        sealedTree = true
        currentState = State.READY
    }

    /** Integrity check only; the supervisor still owns cancellation, deadlines and spawn ordering. */
    fun verifyBeforeLaunch(expectedSessionId: String, expectedGeneration: Long): Boolean = synchronized(this) {
        if (expectedSessionId != sessionId || expectedGeneration != generation || currentState != State.READY) return false
        val valid = try {
            matchesTree(requireFullInput = true, hashes = true)
        } catch (_: Exception) {
            false
        } catch (_: LinkageError) {
            false
        }
        if (!valid) currentState = State.QUARANTINED
        valid
    }

    /**
     * Supervisor facts concern its execution/stream fds. This owner closes its own anchor only
     * after removal. Nothing is unsealed/deleted on cancellation, detach, partial or stale facts.
     * A complete preflight rejects extra/missing/replaced members before the first unlink.
     */
    fun confirmAndRelease(
        expectedSessionId: String,
        cleanup: ToolchainProjectSnapshotCleanup,
    ): ToolchainSnapshotCleanupResult = synchronized(this) {
        if (expectedSessionId != sessionId || cleanup.generation != generation) return ToolchainSnapshotCleanupResult.STALE_SESSION
        if (currentState == State.RELEASED) return ToolchainSnapshotCleanupResult.RELEASED
        if (!cleanup.isComplete || currentState == State.CONSTRUCTING) return ToolchainSnapshotCleanupResult.CLEANUP_UNCONFIRMED
        if (!lease.confirmSupervisorCleanup(cleanup)) return ToolchainSnapshotCleanupResult.CLEANUP_UNCONFIRMED
        currentState = State.CLEANUP_CONFIRMED
        if (!closureCertain || !recordingCertain || ambiguousMutations.isNotEmpty() || records[""] == null || removed) {
            return ToolchainSnapshotCleanupResult.RETAINED_TREE_CHANGED
        }
        try {
            if (!matchesTree(
                    requireFullInput = sealedTree && !cleanupStarted,
                    hashes = sealedTree,
                )
            ) {
                currentState = State.QUARANTINED
                return ToolchainSnapshotCleanupResult.RETAINED_TREE_CHANGED
            }
            // Mark cleanup progress before any chmod so an interrupted retry uses the recorded partial state.
            cleanupStarted = true
            // Restore only owned directory permissions, after full facts and complete inventory.
            for (record in records.values.filter { it.directory }
                .sortedWith(compareBy<Record>({ snapshotDepth(it.path) }, { it.path }))) {
                if (record.stat.mode and SNAPSHOT_PERMISSIONS != SNAPSHOT_DIR_WRITABLE) {
                    changeMode(record, SNAPSHOT_DIR_WRITABLE)
                }
            }
            if (!matchesTree(requireFullInput = sealedTree && !cleanupStarted, hashes = sealedTree)) {
                currentState = State.QUARANTINED
                return ToolchainSnapshotCleanupResult.RETAINED_TREE_CHANGED
            }
            deleteRecordedTree()
            val base = baseDescriptor ?: snapshotFail()
            baseDescriptor = null // Even a failed close is consumed; never retry a possibly reused fd.
            closeOwned(base)
            snapshotRequire(removed && lease.release(generation))
            currentState = State.RELEASED
            ToolchainSnapshotCleanupResult.RELEASED
        } catch (_: Exception) {
            currentState = State.QUARANTINED
            ToolchainSnapshotCleanupResult.RETAINED_CLEANUP_FAILED
        } catch (_: LinkageError) {
            currentState = State.QUARANTINED
            ToolchainSnapshotCleanupResult.RETAINED_CLEANUP_FAILED
        }
    }

    /** Partial construction is retained until the same full cleanup gate can verify the record. */
    internal fun quarantine() = synchronized(this) {
        currentState = State.QUARANTINED
        // Keep the private-root descriptor and exact generated name for forensic quarantine. The
        // missing identity forbids adopting/unlinking any leftover name; the retained handle cannot release.
        if (records[""] == null) recordingCertain = false
    }

    private fun requiredDirectories(): Set<String> {
        val result = LinkedHashSet<String>()
        val counts = HashMap<String, Int>()
        for (file in input.files) {
            var path = snapshotParent(file.path)
            while (path.isNotEmpty()) {
                if (result.add(path)) counts[snapshotParent(path)] = (counts[snapshotParent(path)] ?: 0) + 1
                snapshotRequire(result.size <= SNAPSHOT_MAX_DIRECTORIES)
                path = snapshotParent(path)
            }
            val parent = snapshotParent(file.path)
            counts[parent] = (counts[parent] ?: 0) + 1
        }
        snapshotRequire(counts.values.all { it <= SNAPSHOT_MAX_CHILDREN })
        snapshotRequire(result.size <= SNAPSHOT_MAX_DIRECTORIES)
        return result
    }

    private fun createDirectory(path: String, parentPath: String?, name: String) {
        withParent(parentPath) { parent ->
            snapshotRequire(recordingCertain)
            // A failed JNI create has no transferred fd; conservatively quarantine in case native
            // rollback could not remove the attempted name. Never adopt by pathname after failure.
            recordingCertain = false
            val attempt = AmbiguousMutation(parentPath, name, directory = true)
            ambiguousMutations += attempt
            var recorded = false
            try {
                val fd = snapshotFd(api.createDirectoryAtNoFollow(parent, snapshotComponent(name), SNAPSHOT_DIR_WRITABLE))
                owned(fd) { child ->
                    val metadata = stat(child)
                    val candidate = Record(path, parentPath, name, true, metadata)
                    requireRecord(metadata, candidate)
                    snapshotRequire(metadata.mode and SNAPSHOT_PERMISSIONS == SNAPSHOT_DIR_WRITABLE)
                    snapshotRequire(atStat(parent, name) == metadata,
                        ToolchainSnapshotMaterializationResult.Reason.FILE_CHANGED)
                    addRecord(candidate)
                    ambiguousMutations.remove(attempt)
                    recorded = true
                }
                if (parentPath != null) refreshDirectory(parentPath, parent) else refreshRootFromBinding()
                // The name, fd identity, and parent binding are all accounted for now.
                recordingCertain = true
            } finally {
                // A failed native rollback or an unreadable new fd cannot become an adopted node.
                if (!recorded) recordingCertain = false
            }
            snapshotRequire(recordingCertain)
        }
    }

    private fun writeFile(file: ToolchainProjectSnapshotFile) {
        val parentPath = snapshotParent(file.path)
        val name = snapshotName(file.path)
        val bytes = file.copyBytes()
        snapshotRequire(bytes.size.toLong() == file.entry.decodedBytes)
        withDirectory(parentPath) { parent ->
            var record: Record? = null
            // A failed JNI create cannot transfer an fd or a path identity. Retain/quarantine the
            // already-owned recorded portion and refuse destructive cleanup of the ambiguous attempt.
            snapshotRequire(recordingCertain)
            recordingCertain = false
            val attempt = AmbiguousMutation(parentPath, name, directory = false)
            ambiguousMutations += attempt
            try {
                val fd = snapshotFd(api.createRegularFileAtNoFollow(parent, snapshotComponent(name), SNAPSHOT_FILE_WRITABLE))
                owned(fd) { child ->
                    val metadata = stat(child)
                    val created = Record(file.path, parentPath, name, false, metadata, file.entry)
                    record = created
                    try {
                        requireRecord(metadata, created)
                        snapshotRequire(metadata.size == 0L && metadata.mode and SNAPSHOT_PERMISSIONS == SNAPSHOT_FILE_WRITABLE)
                        snapshotRequire(atStat(parent, name) == metadata,
                            ToolchainSnapshotMaterializationResult.Reason.FILE_CHANGED)
                        addRecord(created)
                        // The create returned a checked fd and the name is now owned by a record.
                        // Later write/fsync failures retain this known record for gated cleanup.
                        ambiguousMutations.remove(attempt)
                        recordingCertain = true
                        var offset = 0
                        while (offset < bytes.size) {
                            snapshotRequire(stat(child) == created.stat && atStat(parent, name) == created.stat,
                                ToolchainSnapshotMaterializationResult.Reason.FILE_CHANGED)
                            val requested = minOf(SNAPSHOT_CHUNK, bytes.size - offset)
                            val written = api.pwrite(child, bytes, offset, requested, offset.toLong())
                            snapshotRequire(written in 1..requested)
                            offset += written
                            val after = stat(child)
                            requireRecord(after, created)
                            snapshotRequire(after.size == offset.toLong() && atStat(parent, name) == after,
                                ToolchainSnapshotMaterializationResult.Reason.FILE_CHANGED)
                            created.stat = after
                        }
                        snapshotRequire(api.fsync(child))
                        snapshotRequire(stat(child) == created.stat && atStat(parent, name) == created.stat,
                            ToolchainSnapshotMaterializationResult.Reason.FILE_CHANGED)
                    } finally {
                        // Capture a known partial length through the original fd for gated cleanup.
                        refreshPartialFile(child, parent, created)
                    }
                }
                val created = record ?: snapshotFail()
                refreshDirectory(parentPath, parent)
                verifyFile(parent, created, hashes = true)
                created.verified = true
                changeMode(created, SNAPSHOT_FILE_SEALED)
            } finally {
                if (record == null) recordingCertain = false
                else if (recordingCertain) {
                    try { refreshDirectory(parentPath, parent) } catch (_: Exception) { recordingCertain = false }
                    catch (_: LinkageError) { recordingCertain = false }
                }
            }
            snapshotRequire(recordingCertain)
        }
    }

    private fun refreshRootFromBinding() {
        val root = records[""] ?: snapshotFail()
        val base = baseDescriptor ?: snapshotFail()
        val updated = atStat(base, rootName)
        snapshotRequire(snapshotIdentity(updated, root.stat) && snapshotMetadata(updated, ownerUid, baseStat.device) &&
            updated.isDirectory && updated.mode and SNAPSHOT_PERMISSIONS == SNAPSHOT_DIR_WRITABLE,
            ToolchainSnapshotMaterializationResult.Reason.FILE_CHANGED)
        root.stat = updated
    }

    private fun refreshDirectory(path: String, descriptor: Int) {
        if (path.isEmpty()) {
            val root = records[""] ?: snapshotFail()
            val updated = stat(descriptor)
            requireRecord(updated, root)
            root.stat = updated
            return
        }
        val record = records[path] ?: snapshotFail(ToolchainSnapshotMaterializationResult.Reason.FILE_CHANGED)
        snapshotRequire(record.directory)
        val updated = stat(descriptor)
        requireRecord(updated, record)
        record.stat = updated
    }

    private fun refreshPartialFile(fd: Int, parent: Int, record: Record) {
        try {
            val current = stat(fd)
            requireRecord(current, record)
            snapshotRequire(current.size in 0..(record.entry?.decodedBytes ?: 0L) && atStat(parent, record.name) == current)
            record.stat = current
        } catch (_: Exception) {
            recordingCertain = false
        } catch (_: LinkageError) {
            recordingCertain = false
        }
    }

    private fun changeMode(record: Record, mode: Int) {
        withParent(record.parentPath) { parent ->
            val before = atStat(parent, record.name)
            requireRecord(before, record)
            if (!record.directory) snapshotRequire(before == record.stat,
                ToolchainSnapshotMaterializationResult.Reason.FILE_CHANGED)
            val changed = api.setModeAtNoFollow(parent, snapshotComponent(record.name), before, mode) ?: snapshotFail()
            snapshotRequire(snapshotIdentity(changed, before) && snapshotMetadata(changed, ownerUid, baseStat.device) &&
                changed.mode and SNAPSHOT_PERMISSIONS == mode && changed.size == before.size &&
                changed.linkCount == before.linkCount && changed.groupId == before.groupId &&
                changed.modifiedSeconds == before.modifiedSeconds && changed.modifiedNanos == before.modifiedNanos,
                ToolchainSnapshotMaterializationResult.Reason.FILE_CHANGED)
            record.stat = changed
            snapshotRequire(atStat(parent, record.name) == changed,
                ToolchainSnapshotMaterializationResult.Reason.FILE_CHANGED)
            if (record.directory) {
                withDirectory(record.path) { fd -> snapshotRequire(stat(fd) == changed,
                    ToolchainSnapshotMaterializationResult.Reason.FILE_CHANGED) }
            } else {
                verifyFile(parent, record, hashes = true)
            }
        }
    }

    private fun matchesTree(requireFullInput: Boolean, hashes: Boolean): Boolean = try {
        verifyTree(
            strictDirectories = !cleanupStarted,
            requireFullInput = requireFullInput,
            hashes = hashes,
        )
    } catch (_: Exception) {
        false
    } catch (_: LinkageError) {
        false
    }

    private fun verifyTree(strictDirectories: Boolean, requireFullInput: Boolean, hashes: Boolean): Boolean {
        if (!closureCertain || !recordingCertain || records[""] == null) return false
        if (requireFullInput && (records.values.count { !it.directory } != input.inventory.regularFileCount ||
                records.values.any { !it.directory && !it.verified })) return false
        verifyBase()
        fun visit(fd: Int, record: Record): Boolean {
            val before = stat(fd)
            requireRecord(before, record)
            if (strictDirectories && before != record.stat) return false
            val expectedChildren = children[record.path].orEmpty().map { records[it] ?: return false }
            if (expectedChildren.size > SNAPSHOT_MAX_CHILDREN) return false
            val names = api.listDirectoryNamesNoFollow(fd, expectedChildren.size, SNAPSHOT_MAX_COMPONENT) ?: return false
            if (names.size != expectedChildren.size) return false
            val decoded = HashSet<String>()
            for (raw in names) {
                val name = snapshotDecodeName(raw) ?: return false
                if (!decoded.add(name)) return false
            }
            if (decoded != expectedChildren.mapTo(HashSet()) { it.name }) return false
            for (child in expectedChildren) {
                val namedBefore = atStat(fd, child.name)
                requireRecord(namedBefore, child)
                if (child.directory) {
                    val nested = snapshotFd(api.openDirectoryAtNoFollow(fd, snapshotComponent(child.name)))
                    val valid = owned(nested) { childFd ->
                        snapshotRequire(stat(childFd) == namedBefore,
                            ToolchainSnapshotMaterializationResult.Reason.FILE_CHANGED)
                        val matches = visit(childFd, child)
                        snapshotRequire(stat(childFd) == namedBefore,
                            ToolchainSnapshotMaterializationResult.Reason.FILE_CHANGED)
                        matches
                    }
                    if (!valid) return false
                } else {
                    verifyFile(fd, child, hashes = hashes || child.verified)
                }
                if (atStat(fd, child.name) != namedBefore) return false
            }
            if (stat(fd) != before) return false
            if (!strictDirectories) record.stat = before
            return true
        }
        val valid = withDirectory("") { fd -> visit(fd, records.getValue("")) }
        verifyBase()
        return valid
    }

    private fun verifyFile(parent: Int, record: Record, hashes: Boolean) {
        val namedBefore = atStat(parent, record.name)
        requireRecord(namedBefore, record)
        snapshotRequire(namedBefore == record.stat,
            ToolchainSnapshotMaterializationResult.Reason.FILE_CHANGED)
        val fd = snapshotFd(api.openRegularFileAtNoFollow(parent, snapshotComponent(record.name)))
        owned(fd) { child ->
            snapshotRequire(stat(child) == namedBefore,
                ToolchainSnapshotMaterializationResult.Reason.FILE_CHANGED)
            if (hashes) {
                val entry = record.entry ?: snapshotFail()
                snapshotRequire(namedBefore.size == entry.decodedBytes)
                val digest = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(SNAPSHOT_CHUNK)
                var offset = 0L
                while (offset < entry.decodedBytes) {
                    val requested = minOf(buffer.size.toLong(), entry.decodedBytes - offset).toInt()
                    val count = api.pread(child, buffer, 0, requested, offset)
                    snapshotRequire(count in 1..requested)
                    digest.update(buffer, 0, count)
                    offset += count
                }
                snapshotRequire(api.pread(child, buffer, 0, 1, entry.decodedBytes) == 0 && snapshotHex(digest.digest()) == entry.sha256,
                    ToolchainSnapshotMaterializationResult.Reason.FILE_CHANGED)
            }
            snapshotRequire(stat(child) == namedBefore && atStat(parent, record.name) == namedBefore,
                ToolchainSnapshotMaterializationResult.Reason.FILE_CHANGED)
        }
    }

    private fun deleteRecordedTree() {
        // Files first, then empty directories bottom-up. No recursive pathname deletion exists.
        val ordered = records.values.sortedWith(
            compareBy<Record> { it.directory }.thenByDescending { snapshotDepth(it.path) }.thenBy { it.path },
        )
        for (record in ordered) {
            if (record.directory) {
                snapshotRequire(children[record.path].isNullOrEmpty())
                withDirectory(record.path) { fd ->
                    snapshotRequire(api.listDirectoryNamesNoFollow(fd, 0, SNAPSHOT_MAX_COMPONENT)?.isEmpty() == true,
                        ToolchainSnapshotMaterializationResult.Reason.FILE_CHANGED)
                }
            }
            withParent(record.parentPath) { parent ->
                val before = atStat(parent, record.name)
                requireRecord(before, record)
                if (!record.directory) snapshotRequire(before == record.stat,
                    ToolchainSnapshotMaterializationResult.Reason.FILE_CHANGED)
                snapshotRequire(api.unlinkAtNoFollow(parent, snapshotComponent(record.name), before, record.directory))
            }
            records.remove(record.path)
            children.remove(record.path)
            record.parentPath?.let { children[it]?.remove(record.path) }
            if (record.path.isEmpty()) removed = true
        }
    }

    private fun addRecord(record: Record) {
        snapshotRequire(record.path !in records)
        records[record.path] = record
        record.parentPath?.let { children.getOrPut(it) { LinkedHashSet() }.add(record.path) }
    }

    private fun verifyBase() {
        val base = baseDescriptor ?: snapshotFail()
        val pinned = stat(base)
        snapshotRequire(snapshotIdentity(pinned, baseStat) && snapshotMetadata(pinned, ownerUid, baseStat.device) &&
            pinned.mode and SNAPSHOT_PERMISSIONS == SNAPSHOT_DIR_WRITABLE,
            ToolchainSnapshotMaterializationResult.Reason.FILE_CHANGED)
        val reopened = snapshotFd(api.openAbsoluteDirectoryNoFollow(privateRootBytes))
        owned(reopened) { fd ->
            val current = stat(fd)
            snapshotRequire(snapshotIdentity(current, baseStat) && snapshotMetadata(current, ownerUid, baseStat.device) &&
                current.mode and SNAPSHOT_PERMISSIONS == SNAPSHOT_DIR_WRITABLE,
                ToolchainSnapshotMaterializationResult.Reason.FILE_CHANGED)
        }
    }

    private fun <T> withParent(path: String?, action: (Int) -> T): T =
        if (path == null) action(baseDescriptor ?: snapshotFail()) else withDirectory(path, action)

    private fun <T> withDirectory(path: String, action: (Int) -> T): T {
        val root = records[""] ?: snapshotFail()
        val base = baseDescriptor ?: snapshotFail()
        val named = atStat(base, rootName)
        requireRecord(named, root)
        val rootFd = snapshotFd(api.openDirectoryAtNoFollow(base, rootNameBytes))
        return owned(rootFd) { fd ->
            snapshotRequire(stat(fd) == named, ToolchainSnapshotMaterializationResult.Reason.FILE_CHANGED)
            fun descend(parent: Int, prefix: String, components: List<String>, index: Int): T {
                val record = records.getValue(prefix)
                requireRecord(stat(parent), record)
                val result = if (index == components.size) action(parent) else {
                    val name = components[index]
                    val childPath = if (prefix.isEmpty()) name else "$prefix/$name"
                    val childRecord = records[childPath] ?: snapshotFail()
                    snapshotRequire(childRecord.directory)
                    val before = atStat(parent, name)
                    requireRecord(before, childRecord)
                    val child = snapshotFd(api.openDirectoryAtNoFollow(parent, snapshotComponent(name)))
                    val nested = owned(child) { next ->
                        snapshotRequire(stat(next) == before, ToolchainSnapshotMaterializationResult.Reason.FILE_CHANGED)
                        descend(next, childPath, components, index + 1)
                    }
                    requireRecord(atStat(parent, name), childRecord)
                    nested
                }
                // Operations can add/remove children, but may never retarget the directory inode.
                requireRecord(stat(parent), record)
                return result
            }
            val result = descend(fd, "", if (path.isEmpty()) emptyList() else path.split('/'), 0)
            requireRecord(atStat(base, rootName), root)
            result
        }
    }

    private fun requireRecord(metadata: ToolchainSnapshotFileStat, record: Record) {
        snapshotRequire(snapshotIdentity(metadata, record.stat) && snapshotMetadata(metadata, ownerUid, baseStat.device) &&
            (metadata.mode and SNAPSHOT_PERMISSIONS) == (record.stat.mode and SNAPSHOT_PERMISSIONS) &&
            (if (record.directory) metadata.isDirectory else metadata.isRegularFile && metadata.linkCount == 1L),
            ToolchainSnapshotMaterializationResult.Reason.FILE_CHANGED)
    }

    private fun stat(fd: Int): ToolchainSnapshotFileStat = api.fstat(fd) ?: snapshotFail()

    private fun atStat(parent: Int, name: String): ToolchainSnapshotFileStat =
        api.fstatAtNoFollow(parent, snapshotComponent(name)) ?: snapshotFail(ToolchainSnapshotMaterializationResult.Reason.FILE_CHANGED)

    private fun <T> owned(fd: Int, action: (Int) -> T): T = try {
        action(fd)
    } finally {
        closeOwned(fd)
    }

    private fun closeOwned(fd: Int) {
        val closed = try { api.close(fd) } catch (failure: Exception) {
            closureCertain = false
            throw failure
        } catch (failure: LinkageError) {
            closureCertain = false
            throw failure
        }
        if (!closed) {
            closureCertain = false
            snapshotFail()
        }
    }
}

private class SnapshotMaterializerFailure(val reason: ToolchainSnapshotMaterializationResult.Reason) : Exception()

private fun snapshotFail(
    reason: ToolchainSnapshotMaterializationResult.Reason = ToolchainSnapshotMaterializationResult.Reason.MATERIALIZATION_FAILED,
): Nothing = throw SnapshotMaterializerFailure(reason)

private fun snapshotRequire(
    valid: Boolean,
    reason: ToolchainSnapshotMaterializationResult.Reason = ToolchainSnapshotMaterializationResult.Reason.MATERIALIZATION_FAILED,
) {
    if (!valid) snapshotFail(reason)
}

private fun snapshotFd(fd: Int?): Int = fd?.takeIf { it >= 0 } ?: snapshotFail()

private fun snapshotMetadata(stat: ToolchainSnapshotFileStat, uid: Long, device: Long): Boolean =
    stat.userId == uid && stat.device == device && stat.linkCount > 0L && stat.size >= 0L &&
        stat.modifiedNanos in 0..999_999_999 && stat.changedNanos in 0..999_999_999

private fun snapshotIdentity(a: ToolchainSnapshotFileStat, b: ToolchainSnapshotFileStat): Boolean =
    a.device == b.device && a.inode == b.inode && a.userId == b.userId && (a.mode and 0xf000) == (b.mode and 0xf000)

private fun snapshotParent(path: String): String = path.substringBeforeLast('/', "")
private fun snapshotName(path: String): String = path.substringAfterLast('/')
private fun snapshotDepth(path: String): Int = if (path.isEmpty()) 0 else path.count { it == '/' } + 1

private fun snapshotUtf8(text: String): ByteArray = try {
    val encoded = StandardCharsets.UTF_8.newEncoder().onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT).encode(CharBuffer.wrap(text))
    ByteArray(encoded.remaining()).also { encoded.get(it) }
} catch (_: Exception) {
    snapshotFail(ToolchainSnapshotMaterializationResult.Reason.INVALID_PRIVATE_ROOT)
}

private fun snapshotAbsolutePath(path: String): ByteArray {
    snapshotRequire(path.startsWith('/') && path.length in 2..4095 && '\u0000' !in path,
        ToolchainSnapshotMaterializationResult.Reason.INVALID_PRIVATE_ROOT)
    val encoded = snapshotUtf8(path)
    snapshotRequire(encoded.size <= 4095, ToolchainSnapshotMaterializationResult.Reason.INVALID_PRIVATE_ROOT)
    for (part in path.substring(1).split('/')) {
        snapshotRequire(part.isNotEmpty() && part != "." && part != ".." && snapshotUtf8(part).size <= SNAPSHOT_MAX_COMPONENT,
            ToolchainSnapshotMaterializationResult.Reason.INVALID_PRIVATE_ROOT)
    }
    return encoded
}

private fun snapshotComponent(name: String): ByteArray {
    val encoded = snapshotUtf8(name)
    snapshotRequire(encoded.size in 1..SNAPSHOT_MAX_COMPONENT && name != "." && name != ".." && '/' !in name && '\u0000' !in name)
    return encoded
}

private fun snapshotDecodeName(raw: ByteArray): String? {
    if (raw.isEmpty() || raw.size > SNAPSHOT_MAX_COMPONENT) return null
    return try {
        val name = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(raw)).toString()
        if ('/' in name) null else ToolchainProjectSnapshotPath.validate(name)
    } catch (_: Exception) {
        null
    }
}

private fun snapshotHex(bytes: ByteArray): String {
    val digits = "0123456789abcdef"
    val encoded = CharArray(bytes.size * 2)
    for (index in bytes.indices) {
        val value = bytes[index].toInt() and 0xff
        encoded[index * 2] = digits[value ushr 4]
        encoded[index * 2 + 1] = digits[value and 0xf]
    }
    return String(encoded)
}

private fun newSnapshotRootName(): String = "qfli-snapshot-" + snapshotHex(ByteArray(16).also { SecureRandom().nextBytes(it) })

private const val SNAPSHOT_CHUNK = 16 * 1024
private const val SNAPSHOT_PERMISSIONS = 0xfff
private const val SNAPSHOT_DIR_WRITABLE = 0x1c0 // 0700
private const val SNAPSHOT_DIR_SEALED = 0x140 // 0500
private const val SNAPSHOT_FILE_WRITABLE = 0x180 // 0600
private const val SNAPSHOT_FILE_SEALED = 0x100 // 0400
private const val SNAPSHOT_MAX_COMPONENT = 255
private const val SNAPSHOT_MAX_CHILDREN = ToolchainProjectSnapshotLimits.MAX_REGULAR_FILES
private const val SNAPSHOT_MAX_DIRECTORIES = ToolchainProjectSnapshotLimits.MAX_REGULAR_FILES *
    (ToolchainProjectSnapshotLimits.MAX_PATH_COMPONENTS - 1)
private val SNAPSHOT_SESSION = Regex("[0-9a-f]{32}")
private val SNAPSHOT_ROOT_NAME = Regex("qfli-snapshot-[0-9a-f]{32}")
