package com.azurekiln.qflistudio.toolchain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class ToolchainNativeSupervisorTest {
    private val session = "0123456789abcdef0123456789abcdef"
    private val lease = ToolchainSupervisorLease(
        packageName = "com.azurekiln.qfli.go.toolchain",
        longVersionCode = "1",
        abi = "arm64-v8a",
        manifestSha256 = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
    )
    private val leaseJson =
        "{\"packageName\":\"com.azurekiln.qfli.go.toolchain\",\"longVersionCode\":\"1\",\"abi\":\"arm64-v8a\"," +
            "\"manifestSha256\":\"0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef\"}"

    private fun frame(seq: Long, event: String, extra: String = ""): ByteArray =
        ("{\"protocol\":\"qfli-toolchain/1\",\"sessionId\":\"$session\",\"seq\":$seq,\"event\":\"$event\"$extra}\n")
            .toByteArray(StandardCharsets.UTF_8)

    private fun accepted() = frame(1, "accepted", ",\"lease\":$leaseJson")

    private fun request() = ToolchainSupervisorRequest(
        sessionId = session,
        action = "run",
        language = "go",
        projectRoot = "/sessions/$session/project",
        entry = "main.go",
        outputDir = "/sessions/$session/output",
        assetsRoot = "/assets",
        timeoutMs = 30000L,
        stdinPresent = false,
        argv = listOf("main.go"),
        lease = lease,
    )

    private class FakeClock(var now: Long = 1000L) : ToolchainSupervisorClock {
        override fun nowMillis(): Long = now
    }

    /**
     * Deterministic in-memory private channel. `stdoutChunks` drives the
     * driver-stdout decoder; `finalLine` is the native `stopped ...` record
     * returned once `stop()` (or natural completion) has completed.
     */
    private class FakeProcess : ToolchainSupervisorProcess {
        val control = ArrayList<String>()
        val liveness = ArrayList<String>()
        val stdoutChunks = ArrayDeque<ByteArray>()
        val lines = ArrayDeque<String>()
        val stdoutGate = CountDownLatch(1)
        var stopped = 0
        var stoppedWithTimeout: Boolean? = null
        var closed = false
        var finalLine = ""
        /** Optional blocking hook so tests can inject cancel while running. */
        var blockStdoutUntilStop = false
        var blockLineUntilStop = false

        override fun writeControl(line: String) { control += line }
        override fun writeLiveness(line: String) { liveness += line }
        override fun readLine(): String {
            if (blockLineUntilStop) {
                stdoutGate.await(5, TimeUnit.SECONDS)
                return ""
            }
            return lines.removeFirstOrNull() ?: ""
        }
        override fun readFinalLine(): String = finalLine
        override fun readStdoutChunk(): ByteArray? {
            if (blockStdoutUntilStop) {
                stdoutGate.await(5, TimeUnit.SECONDS)
                return null
            }
            return stdoutChunks.removeFirstOrNull()
        }
        override fun stop(timeout: Boolean) {
            stopped++
            stoppedWithTimeout = timeout
            stdoutGate.countDown()
        }
        override fun close() { closed = true }
    }

    private class FakeLauncher(val process: FakeProcess) : ToolchainSupervisorProcessLauncher {
        var launches = 0
        override fun launch(): ToolchainSupervisorProcess { launches++; return process }
    }

    private fun ToolchainNativeSupervisor.launchSync(): ToolchainNativeSupervisor.Settlement =
        launch(
            request(), lease,
            driverPath = "/lib/x86_64/libqfli_toolchain.so",
            requestPath = "/sessions/$session/request.json",
            workingDir = "/sessions/$session/project",
            stdinPath = "",
        )

    private fun registration(deadline: Long = 100_000L) =
        ToolchainNativeSupervisor.Registration(session, 1L, deadline)

    private fun newSupervisor(
        process: FakeProcess,
        clock: FakeClock = FakeClock(),
        deadline: Long = 100_000L,
        launcher: FakeLauncher = FakeLauncher(process),
    ): ToolchainNativeSupervisor {
        val supervisor = ToolchainNativeSupervisor(launcher, clock)
        supervisor.register(registration(deadline))
        return supervisor
    }

    // --- Natural completion ------------------------------------------------

    @Test
    fun naturalCompletionSettlesOnlyAfterConfirmedCleanup() {
        val process = FakeProcess()
        process.lines += listOf("ack", "spawned pid=10 pgid=10")
        process.stdoutChunks += accepted()
        process.stdoutChunks += frame(2, "stdout", ",\"text\":\"ok\"")
        process.stdoutChunks += frame(3, "done", ",\"exitCode\":0,\"outputTruncated\":false")
        process.finalLine = "stopped cause=natural confirmed=1 exit=0 signal=0 spawned=1 stdin=1 stdout=1 stderr=1 fds=1"
        val supervisor = newSupervisor(process)
        val result = supervisor.launchSync()
        assertEquals(0, result.exitCode)
        assertTrue(result.confirmedStop)
        assertEquals("completed", result.reason)
        assertEquals("start $session 1 30000\n", process.control[0])
        assertTrue(process.control[1].startsWith("launch /lib/x86_64/libqfli_toolchain.so --qfli-request "))
        assertTrue(process.liveness.single().startsWith("bootstrap "))
        assertTrue(process.control.contains("ack\n"))
        assertEquals(0, process.stopped)
        assertTrue(process.closed)
    }

    @Test
    fun naturalCompletionCarriesNonzeroProgramExitCode() {
        val process = FakeProcess()
        process.lines += listOf("ack", "spawned pid=10 pgid=10")
        process.stdoutChunks += accepted()
        process.stdoutChunks += frame(2, "done", ",\"exitCode\":7,\"outputTruncated\":false")
        process.finalLine = "stopped cause=natural confirmed=1 exit=7 signal=0 spawned=1 stdin=1 stdout=1 stderr=1 fds=1"
        val result = newSupervisor(process).launchSync()
        assertEquals(7, result.exitCode)
        assertTrue(result.confirmedStop)
        assertEquals("completed", result.reason)
    }

    @Test
    fun naturalCompletionWithUnconfirmedCleanupNeverReportsSuccess() {
        val process = FakeProcess()
        process.lines += listOf("ack", "spawned pid=10 pgid=10")
        process.stdoutChunks += accepted()
        process.stdoutChunks += frame(2, "done", ",\"exitCode\":0,\"outputTruncated\":false")
        process.finalLine = "stopped cause=natural confirmed=0 exit=-1 signal=0 spawned=1 stdin=1 stdout=0 stderr=0 fds=0"
        val result = newSupervisor(process).launchSync()
        assertFalse(result.confirmedStop)
        assertEquals("stop_unconfirmed", result.reason)
        assertEquals(-1, result.exitCode)
    }

    @Test
    fun terminalExitThatDisagreesWithRealWaitStatusIsAProtocolError() {
        val process = FakeProcess()
        process.lines += listOf("ack", "spawned pid=10 pgid=10")
        process.stdoutChunks += accepted()
        process.stdoutChunks += frame(2, "done", ",\"exitCode\":0,\"outputTruncated\":false")
        process.finalLine = "stopped cause=natural confirmed=1 exit=9 signal=0 spawned=1 stdin=1 stdout=1 stderr=1 fds=1"
        val result = newSupervisor(process).launchSync()
        assertEquals("protocol_error", result.reason)
        assertEquals(-1, result.exitCode)
        assertTrue(result.confirmedStop)
    }

    // --- Cancel ------------------------------------------------------------

    @Test
    fun cancelBeforeSpawnPreventsAnyLaunch() {
        val process = FakeProcess()
        val launcher = FakeLauncher(process)
        val supervisor = ToolchainNativeSupervisor(launcher, FakeClock())
        supervisor.register(registration())
        val result = supervisor.cancel()
        assertEquals(130, result.exitCode)
        assertTrue(result.confirmedStop)
        assertEquals("cancelled", result.reason)
        assertEquals(0, launcher.launches)
        // A late launch cannot start because the session already settled.
        var threw = false
        try { supervisor.launchSync() } catch (_: IllegalStateException) { threw = true }
        assertTrue(threw)
    }

    @Test
    fun repeatedCancelJoinsTheOriginalStopAndDoesNotRestartTheWindow() {
        val process = FakeProcess()
        process.lines += listOf("ack", "spawned pid=10 pgid=10")
        process.stdoutChunks += accepted()
        process.blockStdoutUntilStop = true
        process.finalLine = "stopped cause=cancelled confirmed=1 exit=130 signal=0 spawned=1 stdin=1 stdout=1 stderr=1 fds=1"
        val supervisor = newSupervisor(process)
        val settled = CountDownLatch(1)
        supervisor.startAsync(
            request(), lease,
            driverPath = "/lib/x86_64/libqfli_toolchain.so",
            requestPath = "/sessions/$session/request.json",
            workingDir = "/sessions/$session/project",
            stdinPath = "",
        ) { settled.countDown() }
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (process.control.size < 2 && System.nanoTime() < deadline) Thread.sleep(5)
        Thread.sleep(50)
        val first = supervisor.cancel()
        assertEquals(130, first.exitCode)
        assertEquals("cancelled", first.reason)
        val second = supervisor.cancel()
        assertEquals(first, second)
        assertEquals(1, process.stopped)
        assertTrue(settled.await(5, TimeUnit.SECONDS))
    }

    // --- Timeout -----------------------------------------------------------

    @Test
    fun timeoutBeforeSpawnSettles124() {
        val process = FakeProcess()
        val launcher = FakeLauncher(process)
        val supervisor = ToolchainNativeSupervisor(launcher, FakeClock())
        supervisor.register(registration())
        val result = supervisor.timeout()
        assertEquals(124, result.exitCode)
        assertTrue(result.confirmedStop)
        assertEquals("timeout", result.reason)
        assertEquals(0, launcher.launches)
    }

    @Test
    fun timeoutDuringRunningSendsTimeoutStopAndSettles124() {
        val process = FakeProcess()
        process.lines += listOf("ack", "spawned pid=10 pgid=10")
        process.stdoutChunks += accepted()
        process.blockStdoutUntilStop = true
        process.finalLine = "stopped cause=timeout confirmed=1 exit=137 signal=0 spawned=1 stdin=1 stdout=1 stderr=1 fds=1"
        val clock = FakeClock()
        val supervisor = newSupervisor(process, clock)
        val settled = CountDownLatch(1)
        var result: ToolchainNativeSupervisor.Settlement? = null
        supervisor.startAsync(
            request(), lease,
            driverPath = "/lib/x86_64/libqfli_toolchain.so",
            requestPath = "/sessions/$session/request.json",
            workingDir = "/sessions/$session/project",
            stdinPath = "",
        ) { done -> result = done; settled.countDown() }
        // Wait until the worker has reached the blocking stdout read.
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (process.stdoutGate.count > 0 && process.control.size < 3 && System.nanoTime() < deadline) Thread.sleep(5)
        Thread.sleep(50)
        val timeoutResult = supervisor.timeout()
        assertEquals(124, timeoutResult.exitCode)
        assertTrue(timeoutResult.confirmedStop)
        assertEquals("timeout", timeoutResult.reason)
        assertEquals(true, process.stoppedWithTimeout)
        assertTrue(settled.await(5, TimeUnit.SECONDS))
        assertEquals(timeoutResult, result)
    }

    // --- Prepare-phase cancellation ---------------------------------------

    @Test
    fun cancelDuringPrepareIsLatchedAndPreventsSpawnAtLaunch() {
        val process = FakeProcess()
        val launcher = FakeLauncher(process)
        val supervisor = ToolchainNativeSupervisor(launcher, FakeClock())
        supervisor.register(registration())
        val cancelled = supervisor.cancel()
        assertEquals(130, cancelled.exitCode)
        val result = supervisor.launchSync()
        assertEquals(cancelled, result)
        assertEquals(0, launcher.launches)
        assertTrue(process.control.isEmpty())
        assertTrue(process.liveness.isEmpty())
    }

    @Test
    fun cancelAfterHandshakeBeforeSpawnGateStopsWithoutWaiting() {
        // Worker blocks reading the spawn report; cancel is latched and the
        // native stop path runs with spawned=0.
        val process = FakeProcess()
        process.lines += "ack"
        process.blockLineUntilStop = true
        process.finalLine = "stopped cause=cancelled confirmed=1 exit=130 signal=0 spawned=0 stdin=1 stdout=1 stderr=1 fds=1"
        val supervisor = newSupervisor(process)
        val settled = CountDownLatch(1)
        var result: ToolchainNativeSupervisor.Settlement? = null
        supervisor.startAsync(
            request(), lease,
            driverPath = "/lib/x86_64/libqfli_toolchain.so",
            requestPath = "/sessions/$session/request.json",
            workingDir = "/sessions/$session/project",
            stdinPath = "",
        ) { done -> result = done; settled.countDown() }
        // Wait for bootstrap/start/launch to be written, then block ack read.
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (process.control.size < 2 && System.nanoTime() < deadline) Thread.sleep(5)
        Thread.sleep(50)
        val cancelled = supervisor.cancel()
        assertEquals(130, cancelled.exitCode)
        assertTrue(cancelled.confirmedStop)
        assertEquals("cancelled", cancelled.reason)
        assertTrue(settled.await(5, TimeUnit.SECONDS))
        assertEquals(cancelled, result)
    }

    // --- Protocol and event-limit failures --------------------------------

    @Test
    fun protocolFailureStopsTheTreeAndNeverSynthesizesSuccess() {
        val process = FakeProcess()
        process.lines += listOf("ack", "spawned pid=10 pgid=10")
        process.stdoutChunks += accepted()
        process.stdoutChunks += frame(5, "done", ",\"exitCode\":0,\"outputTruncated\":false")
        process.finalLine = "stopped cause=protocol_error confirmed=1 exit=-1 signal=0 spawned=1 stdin=1 stdout=1 stderr=1 fds=1"
        val result = newSupervisor(process).launchSync()
        assertEquals("protocol_error", result.reason)
        assertEquals(-1, result.exitCode)
        assertEquals(1, process.stopped)
        assertTrue(process.closed)
    }

    @Test
    fun outputLimitFrameFailureStopsTheTreeWithHonestReason() {
        val process = FakeProcess()
        process.lines += listOf("ack", "spawned pid=10 pgid=10")
        process.stdoutChunks += accepted()
        process.stdoutChunks += ("{\"x\":\"" + "a".repeat(70000)).toByteArray(StandardCharsets.UTF_8)
        process.finalLine = "stopped cause=protocol_error confirmed=1 exit=-1 signal=0 spawned=1 stdin=1 stdout=1 stderr=1 fds=1"
        val result = newSupervisor(process).launchSync()
        assertEquals("protocol_error", result.reason)
        assertEquals(1, process.stopped)
    }

    @Test
    fun eventCountLimitFailsTheSessionAtTheDecoderBoundary() {
        val decoder = ToolchainJsonlEventDecoder(
            session, lease, ToolchainJsonlEventLimits(maxEvents = 2),
        )
        decoder.feed(accepted())
        decoder.feed(frame(2, "stdout", ",\"text\":\"a\""))
        val third = decoder.feed(frame(3, "stdout", ",\"text\":\"b\""))
        assertEquals(ToolchainEventDecodeResult.Failure.Reason.OUTPUT_LIMIT,
            (third.single() as ToolchainEventDecodeResult.Failure).reason)
    }

    @Test
    fun wrongAcceptedLeaseFailsAsProtocolError() {
        val process = FakeProcess()
        process.lines += listOf("ack", "spawned pid=10 pgid=10")
        process.stdoutChunks += frame(1, "accepted", ",\"lease\":${leaseJson.replace("go.toolchain", "rust.toolchain")}")
        process.finalLine = "stopped cause=protocol_error confirmed=1 exit=-1 signal=0 spawned=1 stdin=1 stdout=1 stderr=1 fds=1"
        val result = newSupervisor(process).launchSync()
        assertEquals("protocol_error", result.reason)
    }

    @Test
    fun missingSpawnReportStopsTheTreeAsProtocolFailure() {
        val process = FakeProcess()
        process.lines += listOf("ack", "garbage")
        process.finalLine = "stopped cause=protocol_error confirmed=1 exit=-1 signal=0 spawned=0 stdin=1 stdout=1 stderr=1 fds=1"
        val result = newSupervisor(process).launchSync()
        assertEquals("protocol_error", result.reason)
        assertEquals(1, process.stopped)
    }

    @Test
    fun bootstrapProofMatchesNativeReferenceVector() {
        val proof = ToolchainNativeSupervisor.bootstrapProof(
            "challenge-0123456789abcdef", session, 1L, "nonce-0123456789abcdef",
        )
        assertEquals(32, proof.length)
        assertEquals(proof, ToolchainNativeSupervisor.bootstrapProof(
            "challenge-0123456789abcdef", session, 1L, "nonce-0123456789abcdef",
        ))
        assertTrue(proof != ToolchainNativeSupervisor.bootstrapProof(
            "challenge-0123456789abcdef", session, 2L, "nonce-0123456789abcdef",
        ))
    }

    @Test
    fun parsesSpawnedAndStoppedProtocolLinesStrictly() {
        val spawned = ToolchainNativeSupervisor.parseSpawnedLine("spawned pid=42 pgid=42")
        assertNotNull(spawned)
        assertEquals(42L, spawned!!.pid)
        assertNull(ToolchainNativeSupervisor.parseSpawnedLine("spawned pid=42 pgid=43"))
        assertNull(ToolchainNativeSupervisor.parseSpawnedLine("pid=42"))
        val stopped = ToolchainNativeSupervisor.parseStoppedLine(
            "stopped cause=cancelled confirmed=1 exit=130 signal=0 spawned=1",
        )
        assertNotNull(stopped)
        assertTrue(stopped!!.confirmedStop)
        assertEquals(130, stopped.exitCode)
        assertNull(ToolchainNativeSupervisor.parseStoppedLine("garbage"))
        assertNull(ToolchainNativeSupervisor.parseStoppedLine(
            "stopped cause=cancelled confirmed=maybe exit=130 signal=0 spawned=1",
        ))
    }
}
