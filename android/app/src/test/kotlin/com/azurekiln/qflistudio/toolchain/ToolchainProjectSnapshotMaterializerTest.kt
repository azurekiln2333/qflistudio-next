package com.azurekiln.qflistudio.toolchain

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/** Injected filesystem model; no native binding or on-device guarantee is implied. */
class ToolchainProjectSnapshotMaterializerTest {
    private val root = "/data/user/0/com.example/no_backup"
    private val uid = 12345L
    private val api = FakeMutationApi(root, uid)
    private val materializer = ToolchainProjectSnapshotMaterializer(root, api, uid) { SNAPSHOT_DIR_NAME }
    private val sessionId = "ab".repeat(16)
    private val generation = 9L

    @Test
    fun materializesExactInventoryAndSealsFilesAndDirectories() {
        val input = input(
            "main.kt" to "entry".toByteArray(),
            "lib/nested/helper.kt" to byteArrayOf(0, 1, 0xff.toByte()),
            ".hidden" to byteArrayOf(),
        )
        val snapshot = ready(materializer.materialize(input, sessionId, generation))
        assertEquals("$root/$SNAPSHOT_DIR_NAME", snapshot.projectRoot)
        assertEquals("main.kt", snapshot.entryPath)
        assertEquals(ToolchainMaterializedProjectSnapshot.State.READY, snapshot.state)
        assertEquals(MODE_DIRECTORY_SEALED, api.statPath(SNAPSHOT_DIR_NAME).mode and PERMISSIONS)
        assertEquals(MODE_DIRECTORY_SEALED, api.statPath("$SNAPSHOT_DIR_NAME/lib").mode and PERMISSIONS)
        assertEquals(MODE_DIRECTORY_SEALED, api.statPath("$SNAPSHOT_DIR_NAME/lib/nested").mode and PERMISSIONS)
        assertEquals(MODE_FILE_SEALED, api.statPath("$SNAPSHOT_DIR_NAME/main.kt").mode and PERMISSIONS)
        assertEquals(MODE_FILE_SEALED, api.statPath("$SNAPSHOT_DIR_NAME/lib/nested/helper.kt").mode and PERMISSIONS)
        assertArrayEquals("entry".toByteArray(), api.fileBytes("$SNAPSHOT_DIR_NAME/main.kt"))
        assertArrayEquals(byteArrayOf(0, 1, 0xff.toByte()), api.fileBytes("$SNAPSHOT_DIR_NAME/lib/nested/helper.kt"))
        assertArrayEquals(byteArrayOf(), api.fileBytes("$SNAPSHOT_DIR_NAME/.hidden"))
        assertEquals(input.inventory.entries, snapshot.inventory.entries)
        assertEquals(input.inventory.decodedBytes, snapshot.inventory.decodedBytes)
        assertTrue(snapshot.verifyBeforeLaunch(sessionId, generation))
        assertFalse(snapshot.verifyBeforeLaunch("cd".repeat(16), generation))
        assertFalse(snapshot.verifyBeforeLaunch(sessionId, generation + 1))
        assertTrue(api.listedAfterSeal.isNotEmpty())
        assertEquals(
            setOf(snapshot.projectRoot, "${snapshot.projectRoot}/lib", "${snapshot.projectRoot}/lib/nested"),
            api.listedAfterSeal.map { it.first }.toSet(),
        )
        assertTrue(api.listedAfterSeal.all { it.second and PERMISSIONS == MODE_DIRECTORY_SEALED })
        assertTrue(api.listedPaths.all { it == snapshot.projectRoot || it.startsWith("${snapshot.projectRoot}/") })
    }

    @Test
    fun emptyEntryCreatesAndSealsOneRegularFileInThePrivateRunRoot() {
        val input = input("entry" to byteArrayOf())
        val snapshot = ready(materializer.materialize(input, sessionId, generation))
        assertEquals(listOf(SNAPSHOT_DIR_NAME), api.createdDirectoryPaths)
        assertEquals(listOf("$SNAPSHOT_DIR_NAME/entry"), api.createdFilePaths)
        assertArrayEquals(byteArrayOf(), api.fileBytes("$SNAPSHOT_DIR_NAME/entry"))
        assertEquals(MODE_FILE_SEALED, api.statPath("$SNAPSHOT_DIR_NAME/entry").mode and PERMISSIONS)
        assertEquals(MODE_DIRECTORY_SEALED, api.statPath(SNAPSHOT_DIR_NAME).mode and PERMISSIONS)
        assertTrue(snapshot.verifyBeforeLaunch(sessionId, generation))
        assertEquals(ToolchainSnapshotCleanupResult.RELEASED,
            snapshot.confirmAndRelease(sessionId, cleanup()))
        assertFalse(api.pathExists(SNAPSHOT_DIR_NAME))
    }

    @Test
    fun missingMutationBindingFailsClosedWithoutTouchingPrivateRoot() {
        val absent = ToolchainProjectSnapshotMaterializer.createAndroid(root, uid)
        val result = absent.materialize(input("main.kt" to byteArrayOf(1)), sessionId, generation)
        assertEquals(
            ToolchainSnapshotMaterializationResult.Failure(ToolchainSnapshotMaterializationResult.Reason.SOURCE_UNAVAILABLE),
            result,
        )
        assertTrue(api.createdDirectoryPaths.isEmpty())
        assertTrue(api.createdFilePaths.isEmpty())
    }

    @Test
    fun failedSupervisorFactsOrSessionNeverRestoreDeleteOrRelease() {
        val snapshot = ready(materializer.materialize(input("main.kt" to byteArrayOf(1, 2)), sessionId, generation))
        val before = api.snapshotBytes(SNAPSHOT_DIR_NAME)
        assertEquals(ToolchainSnapshotCleanupResult.STALE_SESSION,
            snapshot.confirmAndRelease("cd".repeat(16), cleanup()))
        assertEquals(ToolchainSnapshotCleanupResult.STALE_SESSION,
            snapshot.confirmAndRelease(sessionId, cleanup().copy(generation = generation + 1)))
        assertEquals(ToolchainSnapshotCleanupResult.CLEANUP_UNCONFIRMED,
            snapshot.confirmAndRelease(sessionId, cleanup().copy(stdoutDrained = false)))
        assertEquals(ToolchainSnapshotCleanupResult.CLEANUP_UNCONFIRMED,
            snapshot.confirmAndRelease(sessionId, cleanup().copy(fileDescriptorsClosed = false)))
        assertEquals(before, api.snapshotBytes(SNAPSHOT_DIR_NAME))
        assertEquals(ToolchainMaterializedProjectSnapshot.State.READY, snapshot.state)
        assertTrue(snapshot.verifyBeforeLaunch(sessionId, generation))
    }

    @Test
    fun matchingCompleteCleanupDeletesOnlyTheRecordedTreeAndIsIdempotent() {
        val snapshot = ready(materializer.materialize(
            input("main.kt" to byteArrayOf(1), "nested/lib.kt" to byteArrayOf(2, 3)), sessionId, generation,
        ))
        assertEquals(ToolchainSnapshotCleanupResult.RELEASED,
            snapshot.confirmAndRelease(sessionId, cleanup()))
        assertEquals(ToolchainMaterializedProjectSnapshot.State.RELEASED, snapshot.state)
        assertFalse(api.pathExists(SNAPSHOT_DIR_NAME))
        assertEquals(ToolchainSnapshotCleanupResult.RELEASED,
            snapshot.confirmAndRelease(sessionId, cleanup()))
        assertTrue(api.closedDescriptors.size == api.closedDescriptors.toSet().size)
        assertEquals(api.openedDescriptors.toSet(), api.closedDescriptors.toSet())
    }

    @Test
    fun extraMembersOrReplacedInodesFailIntegrityAndAreRetained() {
        val added = ready(materializer.materialize(input("main.kt" to byteArrayOf(1)), sessionId, generation))
        api.addExternalFile(SNAPSHOT_DIR_NAME, "unexpected", byteArrayOf(9))
        assertFalse(added.verifyBeforeLaunch(sessionId, generation))
        assertEquals(ToolchainSnapshotCleanupResult.RETAINED_TREE_CHANGED,
            added.confirmAndRelease(sessionId, cleanup()))
        assertTrue(api.pathExists(SNAPSHOT_DIR_NAME))
        assertTrue(api.pathExists("$SNAPSHOT_DIR_NAME/unexpected"))

        api.resetRunChildren()
        val replaced = ready(materializer.materialize(input("main.kt" to byteArrayOf(2)), sessionId, generation))
        api.replaceFile(SNAPSHOT_DIR_NAME, "main.kt", byteArrayOf(2))
        assertFalse(replaced.verifyBeforeLaunch(sessionId, generation))
        assertEquals(ToolchainSnapshotCleanupResult.RETAINED_TREE_CHANGED,
            replaced.confirmAndRelease(sessionId, cleanup()))
        assertTrue(api.pathExists(SNAPSHOT_DIR_NAME))
    }

    @Test
    fun exclusiveRunRootCollisionIsQuarantinedWithoutAdoptingOrDeletingExistingName() {
        api.addExternalFile("", SNAPSHOT_DIR_NAME, byteArrayOf(8))
        val result = materializer.materialize(input("main.kt" to byteArrayOf(1)), sessionId, generation)
        assertTrue(result is ToolchainSnapshotMaterializationResult.Failure)
        val failure = result as ToolchainSnapshotMaterializationResult.Failure
        assertNotNull(failure.quarantine)
        assertEquals(ToolchainSnapshotCleanupResult.RETAINED_TREE_CHANGED,
            failure.quarantine!!.confirmAndRelease(sessionId, cleanup()))
        assertArrayEquals(byteArrayOf(8), api.fileBytes(SNAPSHOT_DIR_NAME))
    }

    @Test
    fun failedNestedDirectoryCreateRetainsKnownTreeAndDoesNotAdoptUnownedName() {
        api.failCreateDirectoryPath = "$SNAPSHOT_DIR_NAME/nested"
        api.failCreateDirectoryLeavesName = true
        val result = materializer.materialize(input("nested/main.kt" to byteArrayOf(1)), sessionId, generation)
        assertTrue(result is ToolchainSnapshotMaterializationResult.Failure)
        val failure = result as ToolchainSnapshotMaterializationResult.Failure
        val quarantine = failure.quarantine
        assertNotNull(quarantine)
        assertEquals(ToolchainMaterializedProjectSnapshot.State.QUARANTINED, quarantine!!.state)
        assertTrue(api.pathExists(SNAPSHOT_DIR_NAME))
        assertTrue(api.pathExists("$SNAPSHOT_DIR_NAME/nested"))
        assertEquals(ToolchainSnapshotCleanupResult.RETAINED_TREE_CHANGED,
            quarantine.confirmAndRelease(sessionId, cleanup()))
        assertTrue(api.pathExists(SNAPSHOT_DIR_NAME))
    }

    @Test
    fun boundedPartialWritesAreRetriedAndVerifiedByReadbackBeforeSeal() {
        api.maxWriteBytes = 3
        val bytes = ByteArray(33001) { (it * 31).toByte() }
        val snapshot = ready(materializer.materialize(input("main.kt" to bytes), sessionId, generation))
        assertArrayEquals(bytes, api.fileBytes("$SNAPSHOT_DIR_NAME/main.kt"))
        assertTrue(api.writeRequests.all { it <= MAX_CHUNK })
        assertTrue(snapshot.verifyBeforeLaunch(sessionId, generation))
    }

    @Test
    fun partialConstructionIsRetainedAndCanOnlyBeRemovedAfterMatchingCleanupFacts() {
        api.failPwriteAfterCalls = 2
        api.maxWriteBytes = 4
        val result = materializer.materialize(input("main.kt" to ByteArray(20) { it.toByte() }), sessionId, generation)
        assertTrue(result is ToolchainSnapshotMaterializationResult.Failure)
        val failure = result as ToolchainSnapshotMaterializationResult.Failure
        assertNotNull(failure.quarantine)
        val quarantine = failure.quarantine!!
        assertEquals(ToolchainMaterializedProjectSnapshot.State.QUARANTINED, quarantine.state)
        assertTrue(api.pathExists(SNAPSHOT_DIR_NAME))
        assertEquals(ToolchainSnapshotCleanupResult.CLEANUP_UNCONFIRMED,
            quarantine.confirmAndRelease(sessionId, cleanup().copy(processTreeStopped = false)))
        assertTrue(api.pathExists(SNAPSHOT_DIR_NAME))
        assertEquals(ToolchainSnapshotCleanupResult.RELEASED,
            quarantine.confirmAndRelease(sessionId, cleanup()))
        assertFalse(api.pathExists(SNAPSHOT_DIR_NAME))
    }

    @Test
    fun unsafePrivateRootAndMalformedSessionFailBeforeAnyMutation() {
        val invalidRoots = listOf("relative", "/data/../outside", "/data//bad", "/data/\u0000bad")
        for (path in invalidRoots) {
            val invalid = ToolchainProjectSnapshotMaterializer(path, api, uid) { SNAPSHOT_DIR_NAME }
            assertTrue(invalid.materialize(input("main.kt" to byteArrayOf(1)), sessionId, generation)
                is ToolchainSnapshotMaterializationResult.Failure)
        }
        for (badSession in listOf("", "../".repeat(8), "A".repeat(32), "ab".repeat(15))) {
            assertTrue(materializer.materialize(input("main.kt" to byteArrayOf(1)), badSession, generation)
                is ToolchainSnapshotMaterializationResult.Failure)
        }
        assertTrue(api.createdDirectoryPaths.isEmpty())
        assertTrue(api.createdFilePaths.isEmpty())
    }

    @Test
    fun writebackReadbackMetadataModeOrCloseErrorsNeverProduceReady() {
        api.corruptReadback = true
        assertTrue(materializer.materialize(input("main.kt" to byteArrayOf(1, 2, 3)), sessionId, generation)
            is ToolchainSnapshotMaterializationResult.Failure)
        api.resetRunChildren()
        api.failFsync = true
        assertTrue(materializer.materialize(input("main.kt" to byteArrayOf(1)), sessionId, generation)
            is ToolchainSnapshotMaterializationResult.Failure)
        api.resetRunChildren()
        api.failClose = true
        assertTrue(materializer.materialize(input("main.kt" to byteArrayOf(1)), sessionId, generation)
            is ToolchainSnapshotMaterializationResult.Failure)
    }

    private fun input(vararg files: Pair<String, ByteArray>): ToolchainProjectSnapshotInput {
        val snapshots = files.map { ToolchainProjectSnapshotFile(it.first, it.second) }
        val entry = snapshots.first().path
        return ToolchainProjectSnapshotInput(entry, snapshots)
    }

    private fun ready(result: ToolchainSnapshotMaterializationResult): ToolchainMaterializedProjectSnapshot {
        assertTrue("Expected materialization success", result is ToolchainSnapshotMaterializationResult.Ready)
        return (result as ToolchainSnapshotMaterializationResult.Ready).snapshot
    }

    private fun cleanup() = ToolchainProjectSnapshotCleanup(
        generation = generation,
        processTreeStopped = true,
        stdinClosed = true,
        stdoutDrained = true,
        stderrDrained = true,
        fileDescriptorsClosed = true,
    )


    private class FakeMutationApi(private val privateRoot: String, private val uid: Long) : ToolchainSnapshotMutationDescriptorApi {
        private abstract class Node(val name: String, val parent: Directory?, var metadata: ToolchainSnapshotFileStat) {
            abstract val directory: Boolean
        }
        private class Directory(name: String, parent: Directory?, metadata: ToolchainSnapshotFileStat) : Node(name, parent, metadata) {
            override val directory = true
            val entries = LinkedHashMap<String, Node>()
        }
        private class Regular(name: String, parent: Directory, metadata: ToolchainSnapshotFileStat, var bytes: ByteArray) : Node(name, parent, metadata) {
            override val directory = false
        }
        private data class Fd(val node: Node, val path: String, val writable: Boolean)

        private val rootNode = Directory("", null, stat(DEVICE, nextInode++, TYPE_DIR or MODE_DIRECTORY, 2, uid, 1, 0))
        private val fds = LinkedHashMap<Int, Fd>()
        private var nextFd = 10
        private var clock = 2L
        var maxWriteBytes = Int.MAX_VALUE
        var failCreateDirectoryPath: String? = null
        var failCreateDirectoryLeavesName = false
        var failPwriteAfterCalls: Int? = null
        var failFsync = false
        var failClose = false
        var corruptReadback = false
        val openedDescriptors = mutableListOf<Int>()
        val closedDescriptors = mutableListOf<Int>()
        val listedPaths = mutableListOf<String>()
        val listedAfterSeal = mutableListOf<Pair<String, Int>>()
        val createdDirectoryPaths = mutableListOf<String>()
        val createdFilePaths = mutableListOf<String>()
        val writeRequests = mutableListOf<Int>()
        private var pwriteCalls = 0
        private val privateRootNode: Directory

        init {
            var current = rootNode
            for (component in privateRoot.substring(1).split('/')) current = ensureDirectory(current, component)
            privateRootNode = current
            privateRootNode.metadata = privateRootNode.metadata.copy(mode = TYPE_DIR or MODE_DIRECTORY, size = 0)
        }

        override fun openAbsoluteDirectoryNoFollow(absolutePathUtf8: ByteArray): Int? {
            val path = strictDecode(absolutePathUtf8) ?: return null
            if (!path.startsWith('/') || path.length > 4095 || path != "/" && path.split('/').drop(1).any { it.isEmpty() || it == "." || it == ".." }) return null
            var current = rootNode
            if (path != "/") for (component in path.substring(1).split('/')) {
                if (!canSearch(current)) return null
                current = current.entries[component] as? Directory ?: return null
            }
            return open(current, path, writable = false)
        }

        override fun openDirectoryAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray): Int? {
            val parent = fds[parentDescriptor]?.node as? Directory ?: return null
            if (!canSearch(parent)) return null
            val name = component(componentUtf8) ?: return null
            val child = parent.entries[name] as? Directory ?: return null
            return open(child, childPath(parentDescriptor, name), writable = false)
        }

        override fun openRegularFileAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray): Int? {
            val parent = fds[parentDescriptor]?.node as? Directory ?: return null
            if (!canSearch(parent)) return null
            val name = component(componentUtf8) ?: return null
            val child = parent.entries[name] as? Regular ?: return null
            if (!hasRead(child)) return null
            return open(child, childPath(parentDescriptor, name), writable = false)
        }

        override fun fstat(descriptor: Int): ToolchainSnapshotFileStat? = fds[descriptor]?.node?.metadata

        override fun fstatAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray): ToolchainSnapshotFileStat? {
            val parent = fds[parentDescriptor]?.node as? Directory ?: return null
            if (!canSearch(parent)) return null
            val name = component(componentUtf8) ?: return null
            return parent.entries[name]?.metadata
        }

        override fun listDirectoryNamesNoFollow(directoryDescriptor: Int, maxEntries: Int, maxNameBytes: Int): Array<ByteArray>? {
            val fd = fds[directoryDescriptor] ?: return null
            val directory = fd.node as? Directory ?: return null
            if (!canRead(directory) || !canSearch(directory) || maxEntries < 0 || maxNameBytes <= 0) return null
            val names = directory.entries.keys.sorted().map { it.toByteArray(StandardCharsets.UTF_8) }
            if (names.size > maxEntries || names.any { it.size > maxNameBytes }) return null
            val path = fd.path
            listedPaths += path
            if (directory.metadata.mode and PERMISSIONS == MODE_DIRECTORY_SEALED) listedAfterSeal += path to directory.metadata.mode
            return names.toTypedArray()
        }

        override fun pread(descriptor: Int, buffer: ByteArray, offset: Int, count: Int, fileOffset: Long): Int {
            val file = fds[descriptor]?.node as? Regular ?: return -1
            require(offset >= 0 && count >= 0 && offset <= buffer.size - count && fileOffset >= 0)
            if (fileOffset >= file.bytes.size) return 0
            val length = minOf(count, file.bytes.size - fileOffset.toInt())
            file.bytes.copyInto(buffer, offset, fileOffset.toInt(), fileOffset.toInt() + length)
            if (corruptReadback && length > 0) buffer[offset] = (buffer[offset].toInt() xor 1).toByte()
            return length
        }

        override fun close(descriptor: Int): Boolean {
            val existed = fds.remove(descriptor) != null
            if (existed) closedDescriptors += descriptor
            return existed && !failClose
        }

        override fun createDirectoryAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray, mode: Int): Int? {
            val parent = fds[parentDescriptor]?.node as? Directory ?: return null
            if (!canCreate(parent) || mode != MODE_DIRECTORY) return null
            val name = component(componentUtf8) ?: return null
            if (name in parent.entries) return null
            val path = relativeToPrivateRoot(parentDescriptor, name) ?: return null
            if (path == failCreateDirectoryPath) {
                if (failCreateDirectoryLeavesName) {
                    parent.entries[name] = Directory(name, parent, fresh(TYPE_DIR or mode, 2, 0))
                    touch(parent, childDelta = 1)
                }
                return null
            }
            val node = Directory(name, parent, fresh(TYPE_DIR or mode, 2, 0))
            parent.entries[name] = node
            touch(parent, childDelta = 1)
            createdDirectoryPaths += path
            return open(node, childPath(parentDescriptor, name), writable = false)
        }

        override fun createRegularFileAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray, mode: Int): Int? {
            val parent = fds[parentDescriptor]?.node as? Directory ?: return null
            if (!canCreate(parent) || mode != MODE_FILE_WRITABLE) return null
            val name = component(componentUtf8) ?: return null
            if (name in parent.entries) return null
            val path = relativeToPrivateRoot(parentDescriptor, name) ?: return null
            val node = Regular(name, parent, fresh(TYPE_REG or mode, 1, 0), byteArrayOf())
            parent.entries[name] = node
            touch(parent)
            createdFilePaths += path
            return open(node, childPath(parentDescriptor, name), writable = true)
        }

        override fun pwrite(descriptor: Int, buffer: ByteArray, offset: Int, count: Int, fileOffset: Long): Int {
            val fd = fds[descriptor] ?: return -1
            val file = fd.node as? Regular ?: return -1
            if (!fd.writable || offset < 0 || count <= 0 || count > MAX_CHUNK || offset > buffer.size - count || fileOffset < 0 || fileOffset > Int.MAX_VALUE) return -1
            pwriteCalls++
            if (failPwriteAfterCalls == pwriteCalls) return -1
            val amount = minOf(count, maxWriteBytes)
            if (fileOffset.toInt() > file.bytes.size) return -1
            val end = fileOffset.toInt() + amount
            val output = file.bytes.copyOf(maxOf(file.bytes.size, end))
            buffer.copyInto(output, fileOffset.toInt(), offset, offset + amount)
            file.bytes = output
            file.metadata = fresh(file.metadata.mode, 1, file.bytes.size.toLong(), previous = file.metadata)
            writeRequests += count
            return amount
        }

        override fun fsync(descriptor: Int): Boolean = descriptor in fds && !failFsync

        override fun setModeAtNoFollow(
            parentDescriptor: Int,
            componentUtf8: ByteArray,
            expected: ToolchainSnapshotFileStat,
            mode: Int,
        ): ToolchainSnapshotFileStat? {
            val parent = fds[parentDescriptor]?.node as? Directory ?: return null
            if (!canSearch(parent) || mode !in listOf(MODE_DIRECTORY, MODE_DIRECTORY_SEALED, MODE_FILE_WRITABLE, MODE_FILE_SEALED)) return null
            val name = component(componentUtf8) ?: return null
            val node = parent.entries[name] ?: return null
            if (!sameIdentity(node.metadata, expected) || node.metadata != expected) return null
            if (node.directory != (mode == MODE_DIRECTORY || mode == MODE_DIRECTORY_SEALED)) return null
            node.metadata = fresh((node.metadata.mode and TYPE_MASK) or mode, node.metadata.linkCount, node.metadata.size, node.metadata)
            return node.metadata
        }

        override fun unlinkAtNoFollow(
            parentDescriptor: Int,
            componentUtf8: ByteArray,
            expected: ToolchainSnapshotFileStat,
            directory: Boolean,
        ): Boolean {
            val parent = fds[parentDescriptor]?.node as? Directory ?: return false
            if (!canSearch(parent)) return false
            val name = component(componentUtf8) ?: return false
            val node = parent.entries[name] ?: return false
            if (!sameIdentity(node.metadata, expected) || node.directory != directory) return false
            if (directory && (node as? Directory)?.entries?.isNotEmpty() == true) return false
            parent.entries.remove(name)
            touch(parent, childDelta = if (directory) -1 else 0)
            return true
        }

        fun statPath(path: String): ToolchainSnapshotFileStat = nodeAtFromPrivateRoot(path).metadata
        fun fileBytes(path: String): ByteArray = (nodeAtFromPrivateRoot(path) as Regular).bytes.copyOf()
        fun pathExists(path: String): Boolean = runCatching { nodeAtFromPrivateRoot(path) }.isSuccess
        fun snapshotBytes(path: String): Map<String, List<Byte>> {
            val result = LinkedHashMap<String, List<Byte>>()
            fun visit(directory: Directory, prefix: String) {
                for ((name, child) in directory.entries) {
                    val childPath = if (prefix.isEmpty()) name else "$prefix/$name"
                    if (child is Directory) visit(child, childPath) else result[childPath] = (child as Regular).bytes.toList()
                }
            }
            visit(nodeAtFromPrivateRoot(path) as Directory, "")
            return result
        }

        fun addExternalFile(parentPath: String, name: String, bytes: ByteArray) {
            val parent = if (parentPath.isEmpty()) privateRootNode else nodeAtFromPrivateRoot(parentPath) as Directory
            if (name in parent.entries) throw IllegalArgumentException("Occupied test path")
            parent.entries[name] = Regular(name, parent, fresh(TYPE_REG or MODE_FILE_WRITABLE, 1, bytes.size.toLong()), bytes.copyOf())
            touch(parent)
        }

        fun replaceFile(rootName: String, path: String, bytes: ByteArray) {
            val parentPath = path.substringBeforeLast('/', "")
            val name = path.substringAfterLast('/')
            val parent = if (parentPath.isEmpty()) nodeAtFromPrivateRoot(rootName) as Directory
                else nodeAtFromPrivateRoot("$rootName/$parentPath") as Directory
            parent.entries[name] = Regular(name, parent, fresh(TYPE_REG or MODE_FILE_WRITABLE, 1, bytes.size.toLong()), bytes.copyOf())
            touch(parent)
        }

        fun resetRunChildren() {
            val names = privateRootNode.entries.keys.filter { it.startsWith("qfli-snapshot-") }
            for (name in names) privateRootNode.entries.remove(name)
            touch(privateRootNode)
            fds.clear()
            openedDescriptors.clear()
            closedDescriptors.clear()
            listedPaths.clear()
            listedAfterSeal.clear()
            createdDirectoryPaths.clear()
            createdFilePaths.clear()
            writeRequests.clear()
            pwriteCalls = 0
            failPwriteAfterCalls = null
            failFsync = false
            failClose = false
            corruptReadback = false
            failCreateDirectoryPath = null
            failCreateDirectoryLeavesName = false
            maxWriteBytes = Int.MAX_VALUE
        }

        private fun nodeAt(path: String): Node {
            var current: Node = rootNode
            for (part in path.trim('/').split('/').filter { it.isNotEmpty() }) current = (current as Directory).entries.getValue(part)
            return current
        }

        private fun nodeAtFromPrivateRoot(path: String): Node {
            var current: Node = privateRootNode
            for (part in path.trim('/').split('/').filter { it.isNotEmpty() }) {
                current = (current as Directory).entries.getValue(part)
            }
            return current
        }

        private fun ensureDirectory(parent: Directory, name: String): Directory {
            val existing = parent.entries[name]
            if (existing is Directory) return existing
            val value = Directory(name, parent, fresh(TYPE_DIR or MODE_DIRECTORY, 2, 0))
            parent.entries[name] = value
            return value
        }

        private fun open(node: Node, path: String, writable: Boolean): Int {
            val fd = nextFd++
            fds[fd] = Fd(node, path, writable)
            openedDescriptors += fd
            return fd
        }

        private fun childPath(parentDescriptor: Int, name: String): String =
            (fds[parentDescriptor]?.path?.trimEnd('/') ?: "") + "/" + name

        private fun relativeToPrivateRoot(parentDescriptor: Int, name: String): String? {
            val parent = fds[parentDescriptor]?.path ?: return null
            if (parent == privateRoot) return name
            val prefix = "$privateRoot/"
            if (!parent.startsWith(prefix)) return null
            val relative = parent.removePrefix(prefix)
            return if (relative.isEmpty()) name else "$relative/$name"
        }

        private fun component(bytes: ByteArray): String? = strictDecode(bytes)?.takeIf {
            it.isNotEmpty() && it != "." && it != ".." && '/' !in it && '\u0000' !in it && bytes.size <= 255
        }

        private fun strictDecode(bytes: ByteArray): String? = try {
            StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: Exception) { null }

        private fun hasRead(node: Node) = node.metadata.userId == uid && node.metadata.mode and OWNER_READ != 0
        private fun canRead(node: Directory) = node.metadata.userId == uid && node.metadata.mode and OWNER_READ != 0
        private fun canSearch(node: Directory) = node.metadata.userId == uid && node.metadata.mode and OWNER_EXECUTE != 0
        private fun canCreate(node: Directory) = canSearch(node) && node.metadata.mode and OWNER_WRITE != 0

        private fun touch(directory: Directory, childDelta: Int = 0) {
            val subdirectories = directory.entries.values.count { it.directory }
            val count = (directory.metadata.linkCount + childDelta).coerceAtLeast(1)
            directory.metadata = fresh(directory.metadata.mode, if (childDelta == 0) count else count, directory.entries.size.toLong(), directory.metadata)
            // Directory link counts are stable enough for the contract's positive-link requirement.
            if (subdirectories < 0) throw AssertionError("Impossible directory count")
        }

        private fun fresh(mode: Int, links: Long, size: Long, previous: ToolchainSnapshotFileStat? = null): ToolchainSnapshotFileStat =
            stat(DEVICE, previous?.inode ?: nextInode++, mode, links, uid, 1, size, previous?.modifiedSeconds ?: clock,
                previous?.modifiedNanos ?: 0, clock, nextNano())

        private fun nextNano(): Int = (clock++ % 999_999_999L).toInt()

        private fun sameIdentity(a: ToolchainSnapshotFileStat, b: ToolchainSnapshotFileStat) =
            a.device == b.device && a.inode == b.inode && a.userId == b.userId && (a.mode and TYPE_MASK) == (b.mode and TYPE_MASK)

        private fun stat(
            device: Long, inode: Long, mode: Int, links: Long, owner: Long, group: Long, size: Long,
            mtime: Long = 1, mtimeNanos: Int = 0, ctime: Long = 2, ctimeNanos: Int = 0,
        ) = ToolchainSnapshotFileStat(device, inode, mode, links, owner, group, size, mtime, mtimeNanos, ctime, ctimeNanos)

        private companion object {
            const val DEVICE = 71L
            const val TYPE_MASK = 0xf000
            const val TYPE_DIR = 0x4000
            const val TYPE_REG = 0x8000
            const val PERMISSIONS = 0xfff
            const val MODE_DIRECTORY = 0x1c0
            const val MODE_DIRECTORY_SEALED = 0x140
            const val MODE_FILE_WRITABLE = 0x180
            const val MODE_FILE_SEALED = 0x100
            const val OWNER_READ = 0x100
            const val OWNER_WRITE = 0x80
            const val OWNER_EXECUTE = 0x40
            const val MAX_CHUNK = 16 * 1024
            const val SNAPSHOT_DIR_NAME = "qfli-snapshot-00000000000000000000000000000001"
            var nextInode = 100L
        }
    }

    private companion object {
        const val SNAPSHOT_DIR_NAME = "qfli-snapshot-00000000000000000000000000000001"
        const val PERMISSIONS = 0xfff
        const val MODE_DIRECTORY_SEALED = 0x140
        const val MODE_FILE_SEALED = 0x100
        const val MAX_CHUNK = 16 * 1024
    }
}
