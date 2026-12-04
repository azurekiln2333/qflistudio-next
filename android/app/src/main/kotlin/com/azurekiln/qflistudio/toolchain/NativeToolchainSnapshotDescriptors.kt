package com.azurekiln.qflistudio.toolchain

/**
 * Next-owned descriptor operations. Loading this binding does not prepare or launch a toolchain.
 *
 * Mutation methods implement the exact additive contract in
 * ToolchainProjectSnapshotMaterializer.kt. Name/fd checks fence cooperating mutation, not a
 * concurrent hostile same-UID actor: the materializer must serialize changes to its private tree.
 * On an unprovable create/cleanup result, quarantine the attempt instead of adopting its names.
 */
internal class NativeToolchainSnapshotDescriptors private constructor() : ToolchainSnapshotMutationDescriptorApi {
    override fun openAbsoluteDirectoryNoFollow(absolutePathUtf8: ByteArray): Int? =
        nativeOpenAbsoluteDirectoryNoFollow(absolutePathUtf8).takeIf { it >= 0 }

    override fun openDirectoryAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray): Int? =
        nativeOpenDirectoryAtNoFollow(parentDescriptor, componentUtf8).takeIf { it >= 0 }

    override fun openRegularFileAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray): Int? =
        nativeOpenRegularFileAtNoFollow(parentDescriptor, componentUtf8).takeIf { it >= 0 }

    override fun fstat(descriptor: Int): ToolchainSnapshotFileStat? = nativeFstat(descriptor)?.asStat()

    override fun fstatAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray): ToolchainSnapshotFileStat? =
        nativeFstatAtNoFollow(parentDescriptor, componentUtf8)?.asStat()

    override fun listDirectoryNamesNoFollow(
        directoryDescriptor: Int,
        maxEntries: Int,
        maxNameBytes: Int,
    ): Array<ByteArray>? = nativeListDirectoryNamesNoFollow(directoryDescriptor, maxEntries, maxNameBytes)

    override fun pread(descriptor: Int, buffer: ByteArray, offset: Int, count: Int, fileOffset: Long): Int =
        nativePread(descriptor, buffer, offset, count, fileOffset)

    override fun close(descriptor: Int): Boolean = nativeClose(descriptor)

    override fun createDirectoryAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray, mode: Int): Int? =
        nativeCreateDirectoryAtNoFollow(parentDescriptor, componentUtf8, mode).takeIf { it >= 0 }

    override fun createRegularFileAtNoFollow(parentDescriptor: Int, componentUtf8: ByteArray, mode: Int): Int? =
        nativeCreateRegularFileAtNoFollow(parentDescriptor, componentUtf8, mode).takeIf { it >= 0 }

    override fun pwrite(descriptor: Int, buffer: ByteArray, offset: Int, count: Int, fileOffset: Long): Int =
        nativePwrite(descriptor, buffer, offset, count, fileOffset)

    override fun fsync(descriptor: Int): Boolean = nativeFsync(descriptor)

    override fun setModeAtNoFollow(
        parentDescriptor: Int,
        componentUtf8: ByteArray,
        expected: ToolchainSnapshotFileStat,
        mode: Int,
    ): ToolchainSnapshotFileStat? =
        nativeSetModeAtNoFollow(parentDescriptor, componentUtf8, expected.toWire(), mode)?.asStat()

    override fun unlinkAtNoFollow(
        parentDescriptor: Int,
        componentUtf8: ByteArray,
        expected: ToolchainSnapshotFileStat,
        directory: Boolean,
    ): Boolean = nativeUnlinkAtNoFollow(parentDescriptor, componentUtf8, expected.toWire(), directory)

    // Primitive transport avoids JNI construction of Kotlin data classes or narrowing native stat fields.
    private fun ToolchainSnapshotFileStat.toWire(): LongArray = longArrayOf(
        device, inode, mode.toLong(), linkCount, userId, groupId, size,
        modifiedSeconds, modifiedNanos.toLong(), changedSeconds, changedNanos.toLong(),
    )

    private fun LongArray.asStat(): ToolchainSnapshotFileStat? {
        if (size != 11 || this[2] !in 0L..Int.MAX_VALUE.toLong() ||
            this[8] !in 0L..999_999_999L || this[10] !in 0L..999_999_999L
        ) return null
        return ToolchainSnapshotFileStat(
            device = this[0],
            inode = this[1],
            mode = this[2].toInt(),
            linkCount = this[3],
            userId = this[4],
            groupId = this[5],
            size = this[6],
            modifiedSeconds = this[7],
            modifiedNanos = this[8].toInt(),
            changedSeconds = this[9],
            changedNanos = this[10].toInt(),
        )
    }

    private external fun nativeOpenAbsoluteDirectoryNoFollow(path: ByteArray): Int
    private external fun nativeOpenDirectoryAtNoFollow(parent: Int, name: ByteArray): Int
    private external fun nativeOpenRegularFileAtNoFollow(parent: Int, name: ByteArray): Int
    private external fun nativeFstat(descriptor: Int): LongArray?
    private external fun nativeFstatAtNoFollow(parent: Int, name: ByteArray): LongArray?
    private external fun nativeListDirectoryNamesNoFollow(parent: Int, maxEntries: Int, maxNameBytes: Int): Array<ByteArray>?
    private external fun nativePread(descriptor: Int, buffer: ByteArray, offset: Int, count: Int, fileOffset: Long): Int
    private external fun nativeClose(descriptor: Int): Boolean
    private external fun nativeCreateDirectoryAtNoFollow(parent: Int, name: ByteArray, mode: Int): Int
    private external fun nativeCreateRegularFileAtNoFollow(parent: Int, name: ByteArray, mode: Int): Int
    private external fun nativePwrite(descriptor: Int, buffer: ByteArray, offset: Int, count: Int, fileOffset: Long): Int
    private external fun nativeFsync(descriptor: Int): Boolean
    private external fun nativeSetModeAtNoFollow(parent: Int, name: ByteArray, expected: LongArray, mode: Int): LongArray?
    private external fun nativeUnlinkAtNoFollow(parent: Int, name: ByteArray, expected: LongArray, directory: Boolean): Boolean

    companion object {
        /** Explicit opt-in by the source owner; no static initializer or path-based fallback. */
        fun loadOrNull(): NativeToolchainSnapshotDescriptors? = try {
            System.loadLibrary("qfli_snapshot_descriptors")
            NativeToolchainSnapshotDescriptors()
        } catch (_: LinkageError) {
            null
        } catch (_: SecurityException) {
            null
        }
    }
}
