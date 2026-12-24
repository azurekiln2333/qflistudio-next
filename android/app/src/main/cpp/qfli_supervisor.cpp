// QFLI Android toolchain supervisor runner (PIE executable named libqfli_supervisor.so).
// Launched only from Next's own installed native library directory via
// ProcessBuilder. It never evaluates caller-supplied executable paths.
//
// Private descriptors (both FD_CLOEXEC, closed in the driver child before exec):
//   QFLI_SUPERVISOR_CONTROL_FD  connected AF_UNIX SOCK_DGRAM socket to parent
//   QFLI_SUPERVISOR_LIVENESS_FD read end of parent-liveness pipe (supervisor stdin)
//
// The driver's stdin/stdout/stderr are independent native pipes. PID/PGID are
// reported only over the private control socket, never parsed from program
// output. See .trellis/tasks/12-02-cross-app-toolchains/design.md section 9.

#ifndef _GNU_SOURCE
#define _GNU_SOURCE
#endif

#include <fcntl.h>
#include <signal.h>
#include <sys/prctl.h>
#include <sys/socket.h>
#include <sys/stat.h>
#include <sys/types.h>
#include <sys/wait.h>
#include <unistd.h>

#include <array>
#include <cerrno>
#include <cstdint>
#include <cstdlib>
#include <cstring>
#include <string>
#include <time.h>
#include <vector>

#include "qfli_supervisor_engine.h"

namespace qfli::supervisor {

bool graceExpired(std::int64_t now_millis, std::int64_t start_millis, std::int64_t grace_millis) noexcept;

constexpr int kPollSliceMillis = 5;

volatile sig_atomic_t g_terminateRequested = 0;

void handleTerminateSignal(int) { g_terminateRequested = 1; }

namespace detail {
bool terminateRequested() { return g_terminateRequested != 0; }
}  // namespace detail

namespace {

void closeOnce(int* fd) noexcept {
    if (*fd >= 0) {
        ::close(*fd);
        *fd = -1;
    }
}

bool setNonBlockingCloexec(int fd) noexcept {
    const int flags = ::fcntl(fd, F_GETFL);
    if (flags < 0 || ::fcntl(fd, F_SETFL, flags | O_NONBLOCK) != 0) return false;
    const int fdFlags = ::fcntl(fd, F_GETFD);
    if (fdFlags < 0 || ::fcntl(fd, F_SETFD, fdFlags | FD_CLOEXEC) != 0) return false;
    return true;
}

class SupervisorRunner {
public:
    SupervisorRunner(const SupervisorRequest& request, SupervisorHost& host, SupervisorConfig config)
        : host_(host), config_(config) {
        start_ = request;
    }

    SupervisorResult run();

private:
    bool awaitStartLine();
    bool awaitLaunchLine();
    bool readBootstrap();
    bool loadInputBlob();
    bool spawnDriver();
    bool pollLiveness();
    void pumpStdin();
    void pumpStreams();
    void reapChildren();
    bool sendLine(const std::string& line);
    bool receiveStopCommand(StopCause* cause);
    void stopBarrier();
    void closeExecutionFds();

    SupervisorHost& host_;
    SupervisorConfig config_;

    SupervisorRequest start_;

    int controlFd_ = -1;
    int livenessFd_ = -1;

    int pid_ = -1;
    int pgid_ = -1;
    bool spawned_ = false;
    int setupErrno_ = 0;
    bool leaderReaped_ = false;
    int leaderStatus_ = 0;
    std::vector<int> liveDescendants_;

    int stdoutFd_ = -1;
    int stderrFd_ = -1;
    int stdinWriterFd_ = -1;
    int execPipeRead_ = -1;

    std::vector<unsigned char> inputBytes_;
    std::size_t inputOffset_ = 0;
    bool stdinClosed_ = true;

    bool stdoutEof_ = false;
    bool stderrEof_ = false;
    bool descriptorsClosed_ = false;
    bool livenessEof_ = false;
    std::string pendingControl_;
    StopCause stopCause_ = StopCause::kNatural;
    std::int64_t deadlineAt_ = 0;
};

bool SupervisorRunner::sendLine(const std::string& line) {
    if (controlFd_ < 0) return false;
    const std::string payload = line + "\n";
    if (payload.size() > kMaxControlLineBytes) return false;
    ssize_t written = ::send(controlFd_, payload.data(), payload.size(), MSG_NOSIGNAL);
    if (written < 0 && errno == EINTR) written = ::send(controlFd_, payload.data(), payload.size(), MSG_NOSIGNAL);
    return written == static_cast<ssize_t>(payload.size());
}

bool SupervisorRunner::awaitStartLine() {
    if (controlFd_ < 0 || !setNonBlockingCloexec(controlFd_)) return false;
    const std::int64_t started = host_.monotonicMillis();
    for (;;) {
        char chunk[512];
        const ssize_t count = ::recv(controlFd_, chunk, sizeof(chunk), 0);
        if (count > 0) {
            pendingControl_.append(chunk, static_cast<std::size_t>(count));
            const std::size_t newline = pendingControl_.find('\n');
            if (newline != std::string::npos) {
                const std::string line = pendingControl_.substr(0, newline);
                pendingControl_.erase(0, newline + 1);
                if (!pendingControl_.empty()) return false;  // no command before start
                return parseStartCommand(line, &start_);
            }
            if (pendingControl_.size() > kMaxControlLineBytes) return false;
            continue;
        }
        if (count == 0) return false;
        if (errno == EINTR) continue;
        if (errno != EAGAIN && errno != EWOULDBLOCK) return false;
        if (host_.isTerminationRequested()) return false;
        if (graceExpired(host_.monotonicMillis(), started, kBootstrapGraceMillis)) return false;
        host_.sleepMillis(2);
    }
}

bool SupervisorRunner::awaitLaunchLine() {
    if (controlFd_ < 0) return false;
    const std::int64_t started = host_.monotonicMillis();
    for (;;) {
        const std::size_t newline = pendingControl_.find('\n');
        if (newline != std::string::npos) {
            const std::string line = pendingControl_.substr(0, newline);
            pendingControl_.erase(0, newline + 1);
            return parseLaunchLine(line, &start_);
        }
        if (pendingControl_.size() > kMaxControlLineBytes) return false;
        char chunk[512];
        const ssize_t count = ::recv(controlFd_, chunk, sizeof(chunk), 0);
        if (count > 0) {
            pendingControl_.append(chunk, static_cast<std::size_t>(count));
            continue;
        }
        if (count == 0) return false;
        if (errno == EINTR) continue;
        if (errno != EAGAIN && errno != EWOULDBLOCK) return false;
        if (host_.isTerminationRequested()) return false;
        if (graceExpired(host_.monotonicMillis(), started, kBootstrapGraceMillis)) return false;
        host_.sleepMillis(2);
    }
}

bool SupervisorRunner::readBootstrap() {
    if (livenessFd_ < 0 || !setNonBlockingCloexec(livenessFd_)) return false;
    const std::int64_t started = host_.monotonicMillis();
    std::string buffer;
    for (;;) {
        char chunk[256];
        const ssize_t count = ::read(livenessFd_, chunk, sizeof(chunk));
        if (count > 0) {
            buffer.append(chunk, static_cast<std::size_t>(count));
            if (buffer.size() > kMaxBootstrapBytes) return false;
            const std::size_t newline = buffer.find('\n');
            if (newline == std::string::npos) continue;
            if (buffer.size() != newline + 1) return false;
            std::string challenge;
            std::string nonce;
            std::string proof;
            const std::string line = buffer.substr(0, newline);
            if (!splitBootstrapLine(line, &challenge, &nonce, &proof)) return false;
            return verifyBootstrapProof(challenge, start_.session_id, start_.generation, nonce, proof);
        }
        if (count == 0) return false;
        if (errno == EINTR) continue;
        if (errno != EAGAIN && errno != EWOULDBLOCK) return false;
        if (host_.isTerminationRequested()) return false;
        if (graceExpired(host_.monotonicMillis(), started, kBootstrapGraceMillis)) return false;
        host_.sleepMillis(2);
    }
}

bool SupervisorRunner::loadInputBlob() {
    if (!start_.stdin_present) {
        // false requires zero request bytes; no input file is read.
        inputBytes_.clear();
        stdinClosed_ = false;
        return true;
    }
    if (start_.stdin_empty) {
        inputBytes_.clear();
        stdinClosed_ = false;
        return true;
    }
    if (start_.stdin_path.empty()) {
        errno = EINVAL;
        return false;
    }
    const int fd = ::open(start_.stdin_path.c_str(), O_RDONLY | O_CLOEXEC | O_NOFOLLOW);
    if (fd < 0) return false;
    struct stat metadata {};
    if (::fstat(fd, &metadata) != 0 || !S_ISREG(metadata.st_mode) || metadata.st_size < 0 ||
        static_cast<std::uint64_t>(metadata.st_size) > kMaxInputBlobBytes) {
        errno = EFBIG;
        ::close(fd);
        return false;
    }
    inputBytes_.resize(static_cast<std::size_t>(metadata.st_size));
    std::size_t position = 0;
    while (position < inputBytes_.size()) {
        const ssize_t count = ::read(fd, inputBytes_.data() + position, inputBytes_.size() - position);
        if (count < 0 && errno == EINTR) continue;
        if (count <= 0) {
            ::close(fd);
            errno = EIO;
            return false;
        }
        position += static_cast<std::size_t>(count);
    }
    ::close(fd);
    stdinClosed_ = false;
    return true;
}

bool SupervisorRunner::spawnDriver() {
    int stdinPipe[2] = {-1, -1};
    int stdoutPipe[2] = {-1, -1};
    int stderrPipe[2] = {-1, -1};
    int execPipe[2] = {-1, -1};
    auto closePairs = [&]() {
        for (int* fd : {&stdinPipe[0], &stdinPipe[1], &stdoutPipe[0], &stdoutPipe[1],
                        &stderrPipe[0], &stderrPipe[1], &execPipe[0], &execPipe[1]}) {
            closeOnce(fd);
        }
    };
    if (::pipe2(stdinPipe, O_CLOEXEC) != 0) return false;
    if (::pipe2(stdoutPipe, O_CLOEXEC) != 0) { closePairs(); return false; }
    if (::pipe2(stderrPipe, O_CLOEXEC) != 0) { closePairs(); return false; }
    if (::pipe2(execPipe, O_CLOEXEC) != 0) { closePairs(); return false; }

    const pid_t pid = ::fork();
    if (pid < 0) {
        setupErrno_ = errno;
        closePairs();
        return false;
    }
    if (pid == 0) {
        ::close(stdinPipe[1]);
        ::close(stdoutPipe[0]);
        ::close(stderrPipe[0]);
        ::close(execPipe[0]);
        int error = 0;
        if (error == 0 && ::setsid() < 0) error = errno;  // own session and process group
        if (error == 0 && ::prctl(PR_SET_PDEATHSIG, SIGTERM, 0, 0, 0) != 0) error = errno;
        if (error == 0 && ::getppid() <= 1) error = ESRCH;
        if (error == 0 && ::dup2(stdinPipe[0], STDIN_FILENO) < 0) error = errno;
        if (error == 0 && ::dup2(stdoutPipe[1], STDOUT_FILENO) < 0) error = errno;
        if (error == 0 && ::dup2(stderrPipe[1], STDERR_FILENO) < 0) error = errno;
        if (error == 0) {
            for (int fd = 3; fd < 1024; ++fd) {
                if (fd == execPipe[1]) continue;
                ::close(fd);
            }
            if (start_.working_dir.empty() || ::chdir(start_.working_dir.c_str()) != 0) {
                error = errno == 0 ? ENOENT : errno;
            }
        }
        if (error == 0) {
            char* const argv[] = {
                const_cast<char*>(start_.driver_argv0.c_str()),
                const_cast<char*>(start_.driver_argv1.c_str()),
                const_cast<char*>(start_.driver_argv2.c_str()),
                nullptr,
            };
            ::execv(start_.driver_argv0.c_str(), argv);
            error = errno;
        }
        const struct { int failed; int error; } report = {1, error};
        const ssize_t ignored = ::write(execPipe[1], &report, sizeof(report));
        (void)ignored;
        _exit(127);
    }

    ::close(stdinPipe[0]);
    ::close(stdoutPipe[1]);
    ::close(stderrPipe[1]);
    ::close(execPipe[1]);
    pid_ = pid;
    pgid_ = pid;
    liveDescendants_.clear();
    stdinWriterFd_ = stdinPipe[1];
    stdoutFd_ = stdoutPipe[0];
    stderrFd_ = stderrPipe[0];
    execPipeRead_ = execPipe[0];

        if (!setNonBlockingCloexec(stdinWriterFd_) || !setNonBlockingCloexec(stdoutFd_) ||
            !setNonBlockingCloexec(stderrFd_)) {
            setupErrno_ = errno;
            closeOnce(&execPipeRead_);
            return false;
        }

    struct { int failed; int error; } report = {0, 0};
    ssize_t count = 0;
    for (;;) {
        count = ::read(execPipeRead_, &report, sizeof(report));
        if (count < 0 && errno == EINTR) continue;
        break;
    }
    closeOnce(&execPipeRead_);
    if (count == static_cast<ssize_t>(sizeof(report))) {
        // Exec/setup failure arrives before any driver code ran.
        setupErrno_ = report.error;
        return false;
    }
    spawned_ = true;
    return true;
}

bool SupervisorRunner::pollLiveness() {
    if (livenessFd_ < 0 || livenessEof_) return !livenessEof_;
    char sink[128];
    for (;;) {
        const ssize_t count = ::read(livenessFd_, sink, sizeof(sink));
        if (count > 0) continue;  // post-bootstrap liveness bytes carry no commands
        if (count == 0) {
            livenessEof_ = true;
            return false;
        }
        if (errno == EINTR) continue;
        if (errno == EAGAIN || errno == EWOULDBLOCK) return true;
        livenessEof_ = true;
        return false;
    }
}

void SupervisorRunner::pumpStdin() {
    if (stdinClosed_ || stdinWriterFd_ < 0) return;
    while (inputOffset_ < inputBytes_.size()) {
        const ssize_t count = ::write(stdinWriterFd_, inputBytes_.data() + inputOffset_,
                                      inputBytes_.size() - inputOffset_);
        if (count > 0) {
            inputOffset_ += static_cast<std::size_t>(count);
            continue;
        }
        if (count < 0 && errno == EINTR) continue;
        if (count < 0 && (errno == EAGAIN || errno == EWOULDBLOCK)) return;
        break;  // driver closed its stdin; stop pumping
    }
    closeOnce(&stdinWriterFd_);
    stdinClosed_ = true;
}

void SupervisorRunner::pumpStreams() {
    std::array<char, 16384> sink{};
    for (int* fd : {&stdoutFd_, &stderrFd_}) {
        if (*fd < 0) continue;
        for (;;) {
            const ssize_t count = ::read(*fd, sink.data(), sink.size());
            if (count > 0) continue;
            if (count < 0 && errno == EINTR) continue;
            if (count < 0 && (errno == EAGAIN || errno == EWOULDBLOCK)) break;
            const bool eof = count == 0;
            closeOnce(fd);
            if (fd == &stdoutFd_) stdoutEof_ = eof; else stderrEof_ = eof;
            break;
        }
    }
}

void SupervisorRunner::reapChildren() {
    for (;;) {
        int status = 0;
        const pid_t reaped = ::waitpid(-1, &status, WNOHANG);
        if (reaped <= 0) {
            if (reaped < 0 && errno == EINTR) continue;
            break;
        }
        if (reaped == pid_) {
            leaderReaped_ = true;
            leaderStatus_ = status;
        } else {
            for (std::size_t i = 0; i < liveDescendants_.size(); ++i) {
                if (liveDescendants_[i] == reaped) {
                    liveDescendants_.erase(liveDescendants_.begin() + static_cast<long>(i));
                    break;
                }
            }
        }
    }
}

bool SupervisorRunner::receiveStopCommand(StopCause* cause) {
    if (controlFd_ < 0) return false;
    char chunk[128];
    const ssize_t count = ::recv(controlFd_, chunk, sizeof(chunk), MSG_DONTWAIT);
    if (count > 0) {
        pendingControl_.append(chunk, static_cast<std::size_t>(count));
        if (pendingControl_.size() > kMaxControlLineBytes) {
            *cause = StopCause::kProtocolError;
            return true;
        }
        const std::size_t newline = pendingControl_.find('\n');
        if (newline == std::string::npos) return false;
        const std::string line = pendingControl_.substr(0, newline);
        if (line == "stop cancel" || line == "stop cancelled") *cause = StopCause::kCancelled;
        else if (line == "stop timeout" || line == "stop timed_out") *cause = StopCause::kTimedOut;
        else if (line == "stop protocol_error") *cause = StopCause::kProtocolError;
        else if (line == "stop parent_lost") *cause = StopCause::kParentLost;
        else *cause = StopCause::kProtocolError;
        return true;
    }
    if (count == 0 || (count < 0 && errno == EINTR)) return false;
    if (errno == EAGAIN || errno == EWOULDBLOCK) return false;
    *cause = StopCause::kParentLost;
    return true;
}

void SupervisorRunner::closeExecutionFds() {
    closeOnce(&stdinWriterFd_);
    closeOnce(&stdoutFd_);
    closeOnce(&stderrFd_);
    closeOnce(&execPipeRead_);
    stdinClosed_ = true;
}

void SupervisorRunner::stopBarrier() {
    // Close driver stdin first: input pumping stops immediately.
    closeOnce(&stdinWriterFd_);
    stdinClosed_ = true;
    if (!spawned_) {
        // No child was committed: nothing to signal or reap.
        closeExecutionFds();
        descriptorsClosed_ = true;
        stdoutEof_ = true;
        stderrEof_ = true;
        return;
    }
    // Group identity stays valid while the leader is waitable (unreaped).
    // TERM -> up to 2s -> KILL -> reap + drain within another 3s.
    const std::int64_t stopStart = host_.monotonicMillis();
    bool termSent = false;
    bool killSent = false;
    for (;;) {
        pumpStreams();
        reapChildren();
        const bool allReaped = leaderReaped_ && liveDescendants_.empty();
        if (allReaped && stdoutEof_ && stderrEof_) break;
        const std::int64_t now = host_.monotonicMillis();
        if (!termSent) {
            ::kill(-pgid_, SIGTERM);
            termSent = true;
        } else if (!killSent && graceExpired(now, stopStart, kTermGraceMillis)) {
            ::kill(-pgid_, SIGKILL);
            killSent = true;
        } else if (killSent && graceExpired(now, stopStart, kTermGraceMillis + kAckGraceMillis)) {
            break;  // ack window expired: stop is unconfirmed
        }
        host_.sleepMillis(kPollSliceMillis);
    }
    pumpStreams();
    reapChildren();
    closeExecutionFds();
    descriptorsClosed_ = true;
}

SupervisorResult SupervisorRunner::run() {
    SupervisorResult result;
    controlFd_ = config_.control_fd;
    livenessFd_ = config_.liveness_fd;

    if (!host_.installSignalHandlers()) {
        result.reason = StopReason::kSetupFailed;
        result.setup_errno = errno != 0 ? errno : EIO;
        return result;
    }
    if (controlFd_ < 0 || livenessFd_ < 0) {
        result.reason = StopReason::kSetupFailed;
        result.setup_errno = EINVAL;
        return result;
    }
    if (::prctl(PR_SET_CHILD_SUBREAPER, 1, 0, 0, 0) != 0) {
        result.reason = StopReason::kSetupFailed;
        result.setup_errno = errno;
        return result;
    }

    if (!awaitStartLine()) {
        result.reason = StopReason::kControlError;
        return result;
    }
    if (!awaitLaunchLine()) {
        result.reason = StopReason::kControlError;
        return result;
    }
    deadlineAt_ = host_.monotonicMillis() + start_.timeout_ms;

    if (!readBootstrap()) {
        result.reason = StopReason::kControlError;
        return result;
    }
    // Acknowledge bootstrap before any possible spawn.
    if (!sendLine("ack")) {
        result.reason = StopReason::kControlError;
        return result;
    }

    if (!loadInputBlob() || !validDriverArgvFields(start_)) {
        setupErrno_ = errno != 0 ? errno : EINVAL;
        stopCause_ = StopCause::kSetupFailed;
        stopBarrier();
        result.cause = stopCause_;
        result.reason = StopReason::kSetupFailed;
        result.setup_errno = setupErrno_;
        result.confirmed_stop = false;
        return result;
    }

    // Final cancellation/deadline checks before the serialized spawn commit.
    if (host_.isTerminationRequested()) {
        stopCause_ = StopCause::kCancelled;
        stopBarrier();
        result.cause = stopCause_;
        result.reason = StopReason::kCancelled;
        result.confirmed_stop = leaderReaped_ && liveDescendants_.empty() && stdoutEof_ && stderrEof_ && descriptorsClosed_;
        return result;
    }
    if (host_.monotonicMillis() >= deadlineAt_) {
        stopCause_ = StopCause::kTimedOut;
        stopBarrier();
        result.cause = stopCause_;
        result.reason = StopReason::kTimeout;
        return result;
    }

    if (!spawnDriver()) {
        stopCause_ = StopCause::kSetupFailed;
        stopBarrier();
        result.cause = stopCause_;
        result.reason = StopReason::kSetupFailed;
        result.spawned = false;
        result.setup_errno = setupErrno_;
        return result;
    }
    // PID/PGID travel only on the authenticated private channel.
    if (!sendLine("spawned pid=" + std::to_string(pid_) + " pgid=" + std::to_string(pgid_))) {
        stopCause_ = StopCause::kParentLost;
        stopBarrier();
        result.cause = stopCause_;
        result.reason = StopReason::kParentLost;
    } else {
        for (;;) {
            pumpStdin();
            pumpStreams();
            reapChildren();
            StopCause command = StopCause::kNatural;
            if (receiveStopCommand(&command)) {
                stopCause_ = command;
                break;
            }
            if (!pollLiveness()) {
                stopCause_ = StopCause::kParentLost;
                break;
            }
            if (host_.isTerminationRequested()) {
                stopCause_ = StopCause::kCancelled;
                break;
            }
            if (host_.monotonicMillis() >= deadlineAt_) {
                stopCause_ = StopCause::kTimedOut;
                break;
            }
            if (leaderReaped_ && liveDescendants_.empty() && stdoutEof_ && stderrEof_ && stdinClosed_) {
                stopCause_ = StopCause::kNatural;
                break;
            }
            host_.sleepMillis(kPollSliceMillis);
        }
        stopBarrier();
        result.cause = stopCause_;
    }

    result.spawned = spawned_;
    result.child_pid = pid_;
    result.child_pgid = pgid_;
    result.stdin_closed = stdinClosed_;
    result.stdout_drained = stdoutEof_;
    result.stderr_drained = stderrEof_;
    result.descriptors_closed = descriptorsClosed_;
    result.confirmed_stop = leaderReaped_ && liveDescendants_.empty() && stdoutEof_ && stderrEof_ && descriptorsClosed_;
    result.exit_code = leaderReaped_ && WIFEXITED(leaderStatus_) ? WEXITSTATUS(leaderStatus_)
                       : leaderReaped_ && WIFSIGNALED(leaderStatus_) ? 128 + WTERMSIG(leaderStatus_) : -1;
    result.signal_number = leaderReaped_ && WIFSIGNALED(leaderStatus_) ? WTERMSIG(leaderStatus_) : 0;
    if (!result.confirmed_stop) {
        result.reason = StopReason::kUnconfirmed;
    } else if (stopCause_ == StopCause::kCancelled) {
        result.reason = StopReason::kCancelled;
    } else if (stopCause_ == StopCause::kTimedOut) {
        result.reason = StopReason::kTimeout;
    } else if (stopCause_ == StopCause::kParentLost) {
        result.reason = StopReason::kParentLost;
    } else if (stopCause_ == StopCause::kProtocolError) {
        result.reason = StopReason::kProtocolError;
    } else if (stopCause_ == StopCause::kSetupFailed) {
        result.reason = StopReason::kSetupFailed;
    } else {
        result.reason = StopReason::kCompleted;
    }

    // Report the final record to the parent and wait for its bounded ack.
    std::string line = std::string("stopped cause=") + causeName(result.cause) +
        " confirmed=" + (result.confirmed_stop ? "1" : "0") +
        " exit=" + std::to_string(result.exit_code) +
        " signal=" + std::to_string(result.signal_number) +
        " spawned=" + (result.spawned ? "1" : "0") +
        " stdin=" + (result.stdin_closed ? "1" : "0") +
        " stdout=" + (result.stdout_drained ? "1" : "0") +
        " stderr=" + (result.stderr_drained ? "1" : "0") +
        " fds=" + (result.descriptors_closed ? "1" : "0");
    if (sendLine(line)) {
        // Final acknowledgement within design's 3s window; no reply just ends
        // the supervisor after confirmation was already emitted.
        const std::int64_t ackStart = host_.monotonicMillis();
        bool acked = false;
        while (!acked) {
            char chunk[64];
            const ssize_t count = ::recv(controlFd_, chunk, sizeof(chunk), MSG_DONTWAIT);
            if (count > 0) {
                pendingControl_.append(chunk, static_cast<std::size_t>(count));
                acked = pendingControl_.find("ack") != std::string::npos;
            } else if (count == 0) {
                break;  // parent gone after receiving the final record
            } else if (count < 0 && errno != EINTR && errno != EAGAIN && errno != EWOULDBLOCK) {
                break;
            }
            if (acked) break;
            if (graceExpired(host_.monotonicMillis(), ackStart, kAckGraceMillis)) break;
            host_.sleepMillis(kPollSliceMillis);
        }
    }
    closeOnce(&livenessFd_);
    closeOnce(&controlFd_);
    return result;
}

}  // namespace

SupervisorResult runSupervisor(const SupervisorRequest& request, SupervisorHost& host,
                               SupervisorConfig config) {
    SupervisorRunner runner(request, host, config);
    return runner.run();
}

SupervisorResult runSupervisor(const SupervisorRequest& request, SupervisorHost& host) {
    SupervisorConfig config;
    return runSupervisor(request, host, config);
}

bool graceExpired(std::int64_t now_millis, std::int64_t start_millis, std::int64_t grace_millis) noexcept {
    if (grace_millis <= 0) return true;
    if (now_millis < start_millis) return false;
    return (now_millis - start_millis) >= grace_millis;
}

StopPhase nextStopPhase(StopPhase current, bool all_reaped, bool streams_drained,
                        bool term_expired, bool kill_grace_expired) noexcept {
    switch (current) {
        case StopPhase::kSendTerm:
            return StopPhase::kWaitTermGrace;
        case StopPhase::kWaitTermGrace:
            if (all_reaped && streams_drained) return StopPhase::kAck;
            if (term_expired) return StopPhase::kSendKill;
            return StopPhase::kWaitTermGrace;
        case StopPhase::kSendKill:
            return StopPhase::kWaitKillGrace;
        case StopPhase::kWaitKillGrace:
            if (all_reaped && streams_drained) return StopPhase::kAck;
            if (kill_grace_expired) return StopPhase::kFinished;
            return StopPhase::kWaitKillGrace;
        case StopPhase::kWaitStreams:
            return StopPhase::kAck;
        case StopPhase::kAck:
            return StopPhase::kFinished;
        case StopPhase::kFinished:
            return StopPhase::kFinished;
    }
    return StopPhase::kFinished;
}

}  // namespace qfli::supervisor

// ---------------------------------------------------------------------------
// Executable entry point. The installed file is named libqfli_supervisor.so
// but is a real PIE executable; Next launches it via ProcessBuilder with no
// shell. The two private descriptors arrive through the environment; argv is
// not used for executable selection and never selects a caller path.
// ---------------------------------------------------------------------------

namespace {

class RealHost : public qfli::supervisor::SupervisorHost {
public:
    std::int64_t monotonicMillis() override {
        struct timespec now {};
        ::clock_gettime(CLOCK_MONOTONIC, &now);
        return static_cast<std::int64_t>(now.tv_sec) * 1000 + now.tv_nsec / 1000000;
    }
    void sleepMillis(std::int64_t millis) override {
        struct timespec request {};
        request.tv_sec = millis / 1000;
        request.tv_nsec = (millis % 1000) * 1000000;
        while (::nanosleep(&request, &request) != 0 && errno == EINTR) {}
    }
    bool installSignalHandlers() override {
        struct sigaction action {};
        action.sa_handler = qfli::supervisor::handleTerminateSignal;
        ::sigemptyset(&action.sa_mask);
        if (::sigaction(SIGTERM, &action, nullptr) != 0) return false;
        if (::sigaction(SIGINT, &action, nullptr) != 0) return false;
        if (::sigaction(SIGHUP, &action, nullptr) != 0) return false;
        struct sigaction ignore {};
        ignore.sa_handler = SIG_IGN;
        ::sigemptyset(&ignore.sa_mask);
        if (::sigaction(SIGPIPE, &ignore, nullptr) != 0) return false;
        return true;
    }
    bool isTerminationRequested() override { return qfli::supervisor::detail::terminateRequested(); }
};

int parseFdEnvironment(const char* name) {
    const char* value = ::getenv(name);
    if (value == nullptr || *value == '\0') return -1;
    int fd = -1;
    for (const char* p = value; *p != '\0'; ++p) {
        if (*p < '0' || *p > '9') return -1;
        fd = fd * 10 + (*p - '0');
        if (fd > 1023) return -1;
    }
    return fd;
}

}  // namespace

int main() {
    // The supervisor reads its start command and descriptors from the private
    // environment configured by Next. argv is unused.
    qfli::supervisor::SupervisorConfig config;
    config.control_fd = parseFdEnvironment("QFLI_SUPERVISOR_CONTROL_FD");
    config.liveness_fd = parseFdEnvironment("QFLI_SUPERVISOR_LIVENESS_FD");
    qfli::supervisor::SupervisorRequest request;
    RealHost host;
    const qfli::supervisor::SupervisorResult result =
        qfli::supervisor::runSupervisor(request, host, config);
    return result.confirmed_stop && result.reason == qfli::supervisor::StopReason::kCompleted ? 0 : 1;
}
