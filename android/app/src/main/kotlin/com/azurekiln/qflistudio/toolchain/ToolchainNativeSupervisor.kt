package com.azurekiln.qflistudio.toolchain

import java.security.SecureRandom
import java.util.Locale

/**
 * Next-side owner of one supervised toolchain run (design section 9).
 *
 * It owns the private control protocol (start/launch/bootstrap/ack/spawned,
 * stop and final acknowledgement) and projects `{exitCode, confirmedStop,
 * reason}` only after cleanup facts arrive. Process creation, signals, wait
 * statuses and descriptor ownership live in the PIE `libqfli_supervisor.so`;
 * everything here is driven through [ToolchainSupervisorProcess] so it is
 * fully testable without a device.
 *
 * Thread model: all methods are synchronized on one monitor. A native launch
 * is synchronous inside [launch]; asynchronous preparation happens before
 * [launch] and cancellation delivered then is latched so no spawn can occur.
 */
internal class ToolchainNativeSupervisor(
    private val launcher: ToolchainSupervisorProcessLauncher,
    private val clock: ToolchainSupervisorClock = ToolchainSupervisorClock.Monotonic,
    private val random: SecureRandom = SecureRandom(),
) {
    enum class State { REGISTERED, RUNNING, STOPPING, SETTLED }

    data class Registration(
        val sessionId: String,
        val generation: Long,
        val deadlineMillis: Long,
    ) {
        init {
            require(isCanonicalSessionId(sessionId)) { "sessionId must be canonical 32 lowercase hex" }
            require(generation > 0) { "generation must be positive" }
            require(deadlineMillis > 0) { "deadline must be positive" }
        }
    }

    data class Settlement(
        val exitCode: Int,
        val confirmedStop: Boolean,
        val reason: String,
    )

    private var state = State.REGISTERED
    private var registration: Registration? = null
    private var pendingStop: PendingStop? = null
    private var process: ToolchainSupervisorProcess? = null
    private var settlement: Settlement? = null
    private var spawnedPid: Long = -1
    private var spawnedPgid: Long = -1
    private var stopSent = false
    private var activeWorker = false
    private val completionLatch = java.util.concurrent.CountDownLatch(1)

    /** Fork the launch onto a worker and return once the handshake is sent. */
    fun startAsync(
        request: ToolchainSupervisorRequest,
        lease: ToolchainSupervisorLease,
        driverPath: String,
        requestPath: String,
        workingDir: String,
        stdinPath: String,
        onSettled: (Settlement) -> Unit = {},
    ) {
        beginLaunch(request, lease, driverPath, requestPath, workingDir, stdinPath)
        synchronized(this) { activeWorker = true }
        val worker = Thread(
            {
                val done = try {
                    completeLaunch(request, lease)
                } finally {
                    synchronized(this) { activeWorker = false }
                    completionLatch.countDown()
                }
                onSettled(done)
            },
            "qfli-supervisor-session-$session",
        )
        worker.isDaemon = true
        worker.start()
    }

    /** Wait for the async launch to settle. */
    fun awaitSettlement(): Settlement {
        completionLatch.await()
        return settlement() ?: error("settlement unavailable")
    }

    /** Reserve a fresh session/generation and deadline before async preparation. */
    @Synchronized
    fun register(registration: Registration) {
        check(state == State.REGISTERED && this.registration == null) {
            "this supervisor instance already holds a registration"
        }
        this.registration = registration
    }

    @Synchronized
    fun state(): State = state

    @Synchronized
    fun settlement(): Settlement? = settlement

    @Synchronized
    fun childProcessIds(): Pair<Long, Long>? =
        if (spawnedPid > 0) spawnedPid to spawnedPgid else null

    /**
     * Launch the fixed supervisor and drive the handshake.
     *
     * [driverPath] is the leased extension driver (for example
     * `<nativeLibraryDir>/libqfli_toolchain.so`) and [requestPath] is the
     * Next-private `request.json`. Cancellation delivered before this call is
     * latched: no spawn happens and the run settles as cancelled with exit 130.
     */
    @Synchronized
    fun launch(
        request: ToolchainSupervisorRequest,
        lease: ToolchainSupervisorLease,
        driverPath: String,
        requestPath: String,
        workingDir: String,
        stdinPath: String,
    ): Settlement {
        val early = beginLaunch(request, lease, driverPath, requestPath, workingDir, stdinPath)
        if (early != null) return early
        return completeLaunch(request, lease)
    }

    private fun beginLaunch(
        request: ToolchainSupervisorRequest,
        lease: ToolchainSupervisorLease,
        driverPath: String,
        requestPath: String,
        workingDir: String,
        stdinPath: String,
    ): Settlement? {
        check(state == State.REGISTERED) { "launch requires a REGISTERED session" }
        val reg = registration ?: error("no registration")
        if (reg.sessionId != request.sessionId) {
            error("launch sessionId differs from the registered session")
        }
        pendingStop?.let { return settleWithoutSpawn(it, reg) }
        if (clock.nowMillis() >= reg.deadlineMillis) {
            return settleWithoutSpawn(PendingStop(timeout = true), reg)
        }
        val handle = launcher.launch()
        process = handle
        state = State.RUNNING
        val challenge = randomToken()
        val nonce = randomToken()
        handle.writeControl("start ${request.sessionId} ${reg.generation} ${request.timeoutMs}\n")
        val stdinEmpty = request.stdinPresent && stdinPath.isEmpty()
        val effectiveStdin = if (request.stdinPresent && !stdinEmpty) stdinPath else "-"
        handle.writeControl(
            "launch $driverPath --qfli-request $requestPath " +
                "${if (request.stdinPresent) "1" else "0"} ${if (stdinEmpty) "1" else "0"} " +
                "$workingDir $effectiveStdin\n",
        )
        handle.writeLiveness(
            "bootstrap $challenge $nonce ${bootstrapProof(challenge, request.sessionId, reg.generation, nonce)}\n",
        )
        return null
    }

    private fun completeLaunch(
        request: ToolchainSupervisorRequest,
        lease: ToolchainSupervisorLease,
    ): Settlement {
        val reg = registration ?: error("no registration")
        val handle = process ?: error("no process")
        if (handle.readLine() != "ack") {
            return stopAndSettle(handle, PendingStop(protocolError = true))
        }
        val spawnGate = synchronized(this) { pendingStop }
        if (spawnGate != null) {
            return stopAndSettle(handle, spawnGate)
        }
        val spawned = parseSpawnedLine(handle.readLine())
        if (spawned == null) {
            return stopAndSettle(handle, PendingStop(protocolError = true))
        }
        synchronized(this) {
            spawnedPid = spawned.pid
            spawnedPgid = spawned.pgid
        }
        return awaitDriverCompletion(handle, lease, reg)
    }

    /** Idempotent user cancellation; repeats join the original stop window. */
    fun cancel(): Settlement = requestStop(PendingStop(timeout = false))

    /** Idempotent timeout stop; the original deadline is not restarted. */
    fun timeout(): Settlement = requestStop(PendingStop(timeout = true))

    private fun requestStop(stop: PendingStop): Settlement {
        val handle: ToolchainSupervisorProcess?
        val latch: java.util.concurrent.CountDownLatch
        synchronized(this) {
            settlement?.let { return it }
            pendingStop = pendingStop ?: stop
            val reg = registration ?: error("no registration")
            if (state == State.REGISTERED) {
                return settleWithoutSpawn(pendingStop!!, reg)
            }
            if (state == State.SETTLED) return error("settled without a result")
            state = State.STOPPING
            handle = process
            latch = completionLatch
        }
        // The worker thread owns the final record read and settlement. If no
        // worker is running (synchronous launch), settle here.
        if (!workerRunning() || Thread.currentThread().name.startsWith("qfli-supervisor-session-")) {
            val target = handle ?: error("state has no process")
            return stopAndSettle(target, pendingStop ?: stop)
        }
        // Signal the native bounded stop path; the worker's reader returns
        // with the final record and the worker settles.
        sendStopOnce(handle, stop.timeout)
        latch.await()
        return settlement ?: error("settlement unavailable")
    }

    private fun sendStopOnce(handle: ToolchainSupervisorProcess?, timeout: Boolean) {
        synchronized(this) {
            if (stopSent) return
            stopSent = true
        }
        handle?.stop(timeout)
    }

    @Synchronized
    private fun workerRunning(): Boolean = activeWorker

    private fun settleWithoutSpawn(stop: PendingStop, reg: Registration): Settlement {
        val result = Settlement(
            exitCode = when {
                stop.timeout -> 124
                stop.protocolError -> -1
                else -> 130
            },
            confirmedStop = !stop.protocolError,
            reason = stopReason(stop),
        )
        return recordSettlement(result)
    }

    @Synchronized
    private fun recordSettlement(result: Settlement): Settlement {
        settlement = result
        state = State.SETTLED
        return result
    }

    private fun awaitDriverCompletion(
        handle: ToolchainSupervisorProcess,
        lease: ToolchainSupervisorLease,
        reg: Registration,
    ): Settlement {
        val decoder = ToolchainJsonlEventDecoder(reg.sessionId, lease)
        var terminal: ToolchainDriverEvent? = null
        while (terminal == null) {
            val chunk = handle.readStdoutChunk() ?: break
            var failure: ToolchainEventDecodeResult.Failure? = null
            for (result in decoder.feed(chunk)) {
                when (result) {
                    is ToolchainEventDecodeResult.Failure -> { failure = result }
                    is ToolchainEventDecodeResult.Event -> {
                        if (result.event is ToolchainDriverEvent.Done || result.event is ToolchainDriverEvent.Error) {
                            terminal = result.event
                        }
                    }
                }
            }
            if (failure != null) {
                return stopAndSettle(handle, PendingStop(protocolError = true))
            }
            val observed = synchronized(this) { pendingStop }
            if (observed != null) {
                return stopAndSettle(handle, observed)
            }
            if (clock.nowMillis() >= reg.deadlineMillis) {
                synchronized(this) { pendingStop = PendingStop(timeout = true) }
                return stopAndSettle(handle, PendingStop(timeout = true))
            }
        }
        if (terminal == null) {
            // A latched cancel/timeout explains the stream end; otherwise EOF
            // without a terminal is a protocol failure.
            val latched = synchronized(this) { pendingStop }
            if (latched != null) return stopAndSettle(handle, latched)
            return stopAndSettle(handle, PendingStop(protocolError = true))
        }
        if (decoder.finish() != null) {
            return stopAndSettle(handle, PendingStop(protocolError = true))
        }
        val finalLine = handle.readFinalLine()
        val stopped = parseStoppedLine(finalLine)
        if (stopped != null && stopped.confirmedStop) {
            handle.writeControl("ack\n")
        }
        handle.close()
        val result = projectNaturalSettlement(terminal, stopped)
        return recordSettlement(result)
    }

    private fun stopAndSettle(handle: ToolchainSupervisorProcess, stop: PendingStop): Settlement {
        synchronized(this) { if (state != State.SETTLED) state = State.STOPPING }
        sendStopOnce(handle, stop.timeout)
        val finalLine = handle.readFinalLine()
        val stopped = parseStoppedLine(finalLine)
        if (stopped != null && stopped.confirmedStop) {
            handle.writeControl("ack\n")
        }
        handle.close()
        val result = projectStopSettlement(stop, stopped)
        return recordSettlement(result)
    }

    private fun projectNaturalSettlement(
        terminal: ToolchainDriverEvent,
        stopped: StoppedLine?,
    ): Settlement {
        if (stopped == null || !stopped.confirmedStop) {
            return Settlement(-1, confirmedStop = false, reason = "stop_unconfirmed")
        }
        val terminalExit = when (terminal) {
            is ToolchainDriverEvent.Done -> terminal.exitCode
            is ToolchainDriverEvent.Error -> terminal.exitCode
            else -> return Settlement(-1, confirmedStop = true, reason = "protocol_error")
        }
        if (stopped.exitCode != terminalExit) {
            return Settlement(-1, confirmedStop = true, reason = "protocol_error")
        }
        val reason = if (stopped.exitCode == 0) "completed" else "completed"
        return Settlement(stopped.exitCode, confirmedStop = true, reason = reason)
    }

    private fun projectStopSettlement(stop: PendingStop, stopped: StoppedLine?): Settlement {
        if (stopped == null || !stopped.confirmedStop) {
            return Settlement(-1, confirmedStop = false, reason = "stop_unconfirmed")
        }
        val exitCode = when {
            stop.timeout -> 124
            stop.protocolError -> -1
            else -> 130
        }
        return Settlement(exitCode, confirmedStop = true, reason = stopReason(stop))
    }

    private fun stopReason(stop: PendingStop): String = when {
        stop.timeout -> "timeout"
        stop.protocolError -> "protocol_error"
        else -> "cancelled"
    }

    private fun randomToken(): String {
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        return bytes.toLowerHex()
    }

    private data class PendingStop(
        val timeout: Boolean = false,
        val protocolError: Boolean = false,
    )

    data class SpawnedLine(val pid: Long, val pgid: Long)

    data class StoppedLine(
        val cause: String,
        val confirmedStop: Boolean,
        val exitCode: Int,
        val signalNumber: Int,
        val spawned: Boolean,
    )

    companion object {
        /**
         * Mirrors the native protocol's `launch` line fields. The Kotlin
         * bridge composes the line directly; the native side owns decoding
         * and validation.
         */
        internal fun encodeKotlinLaunchLine(
            driverPath: String,
            requestPath: String,
            stdinPresent: Boolean,
            stdinEmpty: Boolean,
            workingDir: String,
            stdinPath: String,
        ): String = "launch $driverPath --qfli-request $requestPath ${if (stdinPresent) "1" else "0"} " +
            "${if (stdinEmpty) "1" else "0"} $workingDir ${if (stdinPath.isEmpty()) "-" else stdinPath}\n"

        /**
         * Mirrors computeBootstrapProof in qfli_supervisor_protocol.cpp.
         * Both sides must agree byte for byte.
         */
        internal fun bootstrapProof(challenge: String, sessionId: String, generation: Long, nonce: String): String {
            val material = "qfli-supervisor-bootstrap|$challenge|$sessionId|$generation|$nonce"
            var h1 = -3750763034362895579L
            var h2 = -7046029254386353131L
            for (b in material.toByteArray(Charsets.UTF_8)) {
                val c = b.toLong() and 0xffL
                h1 = h1 xor c
                h1 *= 0x100000001b3L
                h2 = (h2 xor c) * -7046029254386353185L
                h2 = h2 xor (h2 ushr 29)
            }
            return String.format(Locale.ROOT, "%016x%016x", h1, h2)
        }

        internal fun parseSpawnedLine(line: String): SpawnedLine? {
            val match = Regex("^spawned pid=(\\d+) pgid=(\\d+)$").matchEntire(line) ?: return null
            val pid = match.groupValues[1].toLongOrNull() ?: return null
            val pgid = match.groupValues[2].toLongOrNull() ?: return null
            if (pid <= 0 || pgid <= 0 || pid != pgid) return null
            return SpawnedLine(pid, pgid)
        }

        internal fun parseStoppedLine(line: String): StoppedLine? {
            val tokens = line.split(' ')
            if (tokens.isEmpty() || tokens[0] != "stopped") return null
            val parts = HashMap<String, String>()
            for (index in 1 until tokens.size) {
                val token = tokens[index]
                val eq = token.indexOf('=')
                if (eq <= 0 || eq == token.length - 1) return null
                parts[token.substring(0, eq)] = token.substring(eq + 1)
            }
            val cause = parts["cause"] ?: return null
            val confirmed = when (parts["confirmed"]) {
                "1" -> true
                "0" -> false
                else -> return null
            }
            val exitCode = parts["exit"]?.toIntOrNull() ?: return null
            val signal = parts["signal"]?.toIntOrNull() ?: return null
            val spawned = when (parts["spawned"]) {
                "1" -> true
                "0" -> false
                else -> false
            }
            return StoppedLine(cause, confirmed, exitCode, signal, spawned)
        }
    }
}

internal interface ToolchainSupervisorClock {
    fun nowMillis(): Long
    object Monotonic : ToolchainSupervisorClock {
        override fun nowMillis(): Long = System.nanoTime() / 1_000_000L
    }
}

/** Private-channel surface of one launched fixed supervisor process. */
internal interface ToolchainSupervisorProcess {
    fun writeControl(line: String)
    fun writeLiveness(line: String)
    /** Reads one private protocol line (for example `ack` or `spawned ...`). */
    fun readLine(): String
    /** Reads the final `stopped ...` record from the private channel. */
    fun readFinalLine(): String
    /** Reads the next driver stdout chunk, or null when the stream has ended. */
    fun readStdoutChunk(): ByteArray?
    /** Requests the single bounded stop path through the private channel. */
    fun stop(timeout: Boolean)
    fun close()
}

internal interface ToolchainSupervisorProcessLauncher {
    fun launch(): ToolchainSupervisorProcess
}
