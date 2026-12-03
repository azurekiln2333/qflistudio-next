package com.azurekiln.qflistudio.toolchain

import java.security.MessageDigest
import java.util.Collections

/** Host-only project input ceilings; verified SDK/assets are inventoried separately. */
internal object ToolchainProjectSnapshotLimits {
    const val MAX_DECODED_BYTES: Long = 33554432L
    const val MAX_REGULAR_FILES: Int = 4096
    const val MAX_PATH_COMPONENTS: Int = 64
    const val MAX_PATH_UTF8_BYTES: Int = 240
}

/** Validates a relative path without normalizing it or replacing malformed UTF-16. */
internal object ToolchainProjectSnapshotPath {
    fun validate(path: String): String {
        require(path.isNotEmpty()) { "Project snapshot path is empty." }
        // Every valid UTF-16 code unit needs at least one UTF-8 byte.
        require(path.length <= ToolchainProjectSnapshotLimits.MAX_PATH_UTF8_BYTES) {
            "Project snapshot path exceeds the UTF-8 limit."
        }
        var index = 0
        var utf8Bytes = 0
        while (index < path.length) {
            val first = path[index].code
            val scalar: Int
            when (first) {
                in 0xd800..0xdbff -> {
                    require(index + 1 < path.length) { "Project snapshot path has an unpaired surrogate." }
                    val second = path[index + 1].code
                    require(second in 0xdc00..0xdfff) { "Project snapshot path has an unpaired surrogate." }
                    scalar = 0x10000 + ((first - 0xd800) shl 10) + second - 0xdc00
                    index += 2
                }
                in 0xdc00..0xdfff -> throw IllegalArgumentException(
                    "Project snapshot path has an unpaired surrogate.",
                )
                else -> {
                    scalar = first
                    index++
                }
            }
            require(scalar !in 0..0x1f && scalar != 0x7f && scalar != 0x3a && scalar != 0x5c) {
                "Project snapshot path contains a forbidden character."
            }
            utf8Bytes += when {
                scalar <= 0x7f -> 1
                scalar <= 0x7ff -> 2
                scalar <= 0xffff -> 3
                else -> 4
            }
            require(utf8Bytes <= ToolchainProjectSnapshotLimits.MAX_PATH_UTF8_BYTES) {
                "Project snapshot path exceeds the UTF-8 limit."
            }
        }
        val components = path.split('/')
        require(components.size <= ToolchainProjectSnapshotLimits.MAX_PATH_COMPONENTS) {
            "Project snapshot path has too many components."
        }
        require(components.none { it.isEmpty() || it == "." || it == ".." }) {
            "Project snapshot path is not canonical and relative."
        }
        return path
    }
}

/** Declared regular-file metadata, not proof of filesystem type, ownership or confinement. */
internal data class ToolchainProjectSnapshotEntry(
    val path: String,
    val decodedBytes: Long,
    val sha256: String,
) {
    init {
        ToolchainProjectSnapshotPath.validate(path)
        require(decodedBytes in 0..ToolchainProjectSnapshotLimits.MAX_DECODED_BYTES) {
            "Project snapshot file size is outside the host limit."
        }
        require(SNAPSHOT_SHA256.matches(sha256)) { "Project snapshot digest is not canonical SHA-256." }
    }
}

/** Immutable, bounded project-file inventory; it neither inventories nor leases SDK assets. */
internal class ToolchainProjectSnapshotInventory(entries: List<ToolchainProjectSnapshotEntry>) {
    val entries: List<ToolchainProjectSnapshotEntry>
    val decodedBytes: Long
    val regularFileCount: Int
        get() = entries.size

    init {
        require(entries.size <= ToolchainProjectSnapshotLimits.MAX_REGULAR_FILES) {
            "Project snapshot has too many regular files."
        }
        val detached = ArrayList<ToolchainProjectSnapshotEntry>(entries.size)
        val paths = HashSet<String>()
        var total = 0L
        for (entry in entries) {
            require(paths.add(entry.path)) { "Project snapshot contains duplicate file paths." }
            // Subtraction is safe because entry sizes and total are already bounded.
            require(entry.decodedBytes <= ToolchainProjectSnapshotLimits.MAX_DECODED_BYTES - total) {
                "Project snapshot exceeds the decoded byte limit."
            }
            total += entry.decodedBytes
            detached.add(entry)
        }
        for (entry in detached) {
            var separator = entry.path.indexOf('/')
            while (separator >= 0) {
                require(entry.path.substring(0, separator) !in paths) {
                    "Project snapshot contains a file/directory path conflict."
                }
                separator = entry.path.indexOf('/', separator + 1)
            }
        }
        this.entries = Collections.unmodifiableList(detached)
        decodedBytes = total
    }
}

/** Detached bytes for one project file or editor overlay; no disk capture is performed. */
internal class ToolchainProjectSnapshotFile(path: String, bytes: ByteArray) {
    val path: String = ToolchainProjectSnapshotPath.validate(path)
    private val content: ByteArray
    val entry: ToolchainProjectSnapshotEntry

    init {
        require(bytes.size.toLong() <= ToolchainProjectSnapshotLimits.MAX_DECODED_BYTES) {
            "Project snapshot file exceeds the decoded byte limit."
        }
        content = bytes.copyOf()
        val digest = MessageDigest.getInstance("SHA-256").digest(content)
        val hex = CharArray(digest.size * 2)
        for (index in digest.indices) {
            val value = digest[index].toInt() and 0xff
            hex[index * 2] = SNAPSHOT_HEX[value ushr 4]
            hex[index * 2 + 1] = SNAPSHOT_HEX[value and 0xf]
        }
        entry = ToolchainProjectSnapshotEntry(this.path, content.size.toLong(), String(hex))
    }

    /** Callers never receive the owned backing array. */
    fun copyBytes(): ByteArray = content.copyOf()
}

/**
 * Effective input after editor overlays replace matching file paths or add new files.
 * The caller must copy/validate all disk inputs and resolve local dependencies separately.
 * These values do not assert that a private no-follow filesystem snapshot exists.
 */
internal class ToolchainProjectSnapshotInput(
    entry: String,
    files: List<ToolchainProjectSnapshotFile>,
    overlays: List<ToolchainProjectSnapshotFile> = emptyList(),
) {
    val entry: String = ToolchainProjectSnapshotPath.validate(entry)
    val files: List<ToolchainProjectSnapshotFile>
    val inventory: ToolchainProjectSnapshotInventory

    init {
        val effective = LinkedHashMap<String, ToolchainProjectSnapshotFile>()
        for (layer in listOf(files, overlays)) {
            require(layer.size <= ToolchainProjectSnapshotLimits.MAX_REGULAR_FILES) {
                "Project snapshot input layer has too many files."
            }
            val layerPaths = HashSet<String>()
            for (file in layer) {
                require(layerPaths.add(file.path)) { "Project snapshot input layer contains duplicate paths." }
                effective[file.path] = file
                require(effective.size <= ToolchainProjectSnapshotLimits.MAX_REGULAR_FILES) {
                    "Project snapshot has too many regular files."
                }
            }
        }
        require(this.entry in effective) { "Project snapshot entry is missing from the effective input." }
        inventory = ToolchainProjectSnapshotInventory(effective.values.map { it.entry })
        this.files = Collections.unmodifiableList(ArrayList(effective.values))
    }
}

/**
 * In-process assertions supplied by the future supervisor for one generation.
 * This model does not observe a process, drain a stream, close an fd or authenticate a sender.
 */
internal data class ToolchainProjectSnapshotCleanup(
    val generation: Long,
    val processTreeStopped: Boolean,
    val stdinClosed: Boolean,
    val stdoutDrained: Boolean,
    val stderrDrained: Boolean,
    val fileDescriptorsClosed: Boolean,
) {
    init {
        require(generation > 0) { "Project snapshot generation must be positive." }
    }

    val isComplete: Boolean
        get() = processTreeStopped && stdinClosed && stdoutDrained && stderrDrained && fileDescriptorsClosed
}

/**
 * Thread-safe release gate for a single immutable inventory and fixed generation.
 * Only the owning supervisor may submit cleanup, after preventing any late spawn.
 * Cancellation/detach/terminal events are not cleanup. There is intentionally no
 * unqualified close() or deletion: a future materializer retains its tree until release succeeds.
 * This coordinates cooperating components; it is not hostile same-UID isolation.
 */
internal class ToolchainProjectSnapshotLease(
    val generation: Long,
    val inventory: ToolchainProjectSnapshotInventory,
) {
    enum class State { HELD, CLEANUP_CONFIRMED, RELEASED }

    private var currentState = State.HELD

    init {
        require(generation > 0) { "Project snapshot generation must be positive." }
    }

    val state: State
        get() = synchronized(this) { currentState }

    @Synchronized
    fun confirmSupervisorCleanup(cleanup: ToolchainProjectSnapshotCleanup): Boolean {
        if (cleanup.generation != generation || !cleanup.isComplete) return false
        if (currentState != State.RELEASED) currentState = State.CLEANUP_CONFIRMED
        return true
    }

    /** Repeated matching releases are idempotent; stale or premature releases fail closed. */
    @Synchronized
    fun release(expectedGeneration: Long): Boolean {
        if (expectedGeneration != generation || currentState == State.HELD) return false
        currentState = State.RELEASED
        return true
    }
}

private val SNAPSHOT_SHA256 = Regex("[0-9a-f]{64}")
private const val SNAPSHOT_HEX = "0123456789abcdef"
