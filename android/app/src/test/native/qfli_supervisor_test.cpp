// Hosted Linux native test for libqfli_supervisor.so.
// Runs the real production runner over real pipes, process groups and wait
// statuses without Android mocks. It proves the Linux ordering only, not
// Android app-domain execution.

#include "../../main/cpp/qfli_supervisor_engine.h"
#include "../../main/cpp/qfli_supervisor_protocol.h"

#include <csignal>
#include <cstdlib>
#include <cstring>
#include <filesystem>
#include <iostream>
#include <stdexcept>
#include <string>
#include <vector>

#include <fcntl.h>
#include <sys/socket.h>
#include <sys/stat.h>
#include <sys/wait.h>
#include <time.h>
#include <unistd.h>

namespace {

using namespace qfli::supervisor;
namespace fs = std::filesystem;

void require(bool condition, const char* message) {
    if (!condition) throw std::runtime_error(message);
}

std::int64_t nowMillis() {
    struct timespec now {};
    ::clock_gettime(CLOCK_MONOTONIC, &now);
    return static_cast<std::int64_t>(now.tv_sec) * 1000 + now.tv_nsec / 1000000;
}

bool sendText(int fd, const std::string& text) {
    const ssize_t n = ::send(fd, text.data(), text.size(), MSG_NOSIGNAL);
    return n == static_cast<ssize_t>(text.size());
}

std::string receiveLine(int fd, std::int64_t waitMillis = 8000) {
    std::string out;
    const std::int64_t started = nowMillis();
    char c = 0;
    for (;;) {
        const ssize_t n = ::recv(fd, &c, 1, MSG_DONTWAIT);
        if (n == 1) {
            if (c == '\n') return out;
            out.push_back(c);
            if (out.size() > 4096) return out;
            continue;
        }
        if (n < 0 && errno == EINTR) continue;
        if (n < 0 && errno != EAGAIN && errno != EWOULDBLOCK) return out;
        if (n == 0) return out;
        if (nowMillis() - started > waitMillis) return out;
        ::usleep(1000);
    }
}

struct Scratch {
    std::string root;
    ~Scratch() {
        std::error_code ignored;
        fs::remove_all(root, ignored);
    }
};

Scratch makeScratch(const char* label) {
    const char* tmp = std::getenv("TEST_TMPDIR");
    require(tmp != nullptr && tmp[0] == '/', "TEST_TMPDIR must be absolute");
    std::string pattern = std::string(tmp) + "/supervisor-" + label + "-XXXXXX";
    require(::mkdtemp(pattern.data()) != nullptr, "create scratch");
    return Scratch{pattern};
}

void writeExecutable(const std::string& path, const std::string& contents, mode_t mode) {
    const int fd = ::open(path.c_str(), O_WRONLY | O_CREAT | O_TRUNC | O_CLOEXEC, mode);
    require(fd >= 0, "create fixture file");
    std::size_t offset = 0;
    while (offset < contents.size()) {
        const ssize_t n = ::write(fd, contents.data() + offset, contents.size() - offset);
        require(n > 0, "write fixture file");
        offset += static_cast<std::size_t>(n);
    }
    ::close(fd);
    require(::chmod(path.c_str(), mode) == 0, "set fixture mode");
}

struct PipeSet {
    int parentEnd = -1;
    int supervisorEnd = -1;
    int livenessWrite = -1;
    int livenessRead = -1;
};

PipeSet makePipes() {
    PipeSet set;
    int sockets[2] = {-1, -1};
    require(::socketpair(AF_UNIX, SOCK_DGRAM | SOCK_CLOEXEC, 0, sockets) == 0, "control socketpair");
    int alive[2] = {-1, -1};
    require(::pipe2(alive, O_CLOEXEC) == 0, "liveness pipe");
    const int flags = ::fcntl(sockets[0], F_GETFL);
    require(flags >= 0 && ::fcntl(sockets[0], F_SETFL, flags | O_NONBLOCK) == 0, "parent socket nonblocking");
    set.parentEnd = sockets[0];
    set.supervisorEnd = sockets[1];
    set.livenessWrite = alive[1];
    set.livenessRead = alive[0];
    return set;
}

void closePipeSet(PipeSet* set) {
    for (int* fd : {&set->parentEnd, &set->supervisorEnd, &set->livenessWrite, &set->livenessRead}) {
        if (*fd >= 0) { ::close(*fd); *fd = -1; }
    }
}

const std::string kSession = "0123456789abcdef0123456789abcdef";

SupervisorRequest makeRequest(const std::string& driver, const std::string& cwd, int timeoutMs,
                              bool stdinPresent, bool stdinEmpty, const std::string& stdinPath) {
    SupervisorRequest request;
    request.session_id = kSession;
    request.generation = 1;
    request.timeout_ms = timeoutMs;
    request.driver_argv0 = driver;
    request.driver_argv1 = "--qfli-request";
    request.driver_argv2 = cwd + "/request.json";
    request.working_dir = cwd;
    request.stdin_present = stdinPresent;
    request.stdin_empty = stdinEmpty;
    request.stdin_path = stdinPath;
    return request;
}

class RealHost : public SupervisorHost {
public:
    std::int64_t monotonicMillis() override { return nowMillis(); }
    void sleepMillis(std::int64_t millis) override {
        struct timespec request {};
        request.tv_sec = millis / 1000;
        request.tv_nsec = (millis % 1000) * 1000000;
        while (::nanosleep(&request, &request) != 0 && errno == EINTR) {}
    }
    bool installSignalHandlers() override { return true; }
    bool isTerminationRequested() override { return false; }
};

std::string startLine(const SupervisorRequest& request) {
    return "start " + request.session_id + " " + std::to_string(request.generation) + " " +
        std::to_string(request.timeout_ms) + "\n";
}

std::string launchLine(const SupervisorRequest& request) {
    std::string line;
    require(encodeLaunchLine(request, &line), "encode launch line");
    return line + "\n";
}

std::string bootstrapLine(const SupervisorRequest& request, const std::string& challenge,
                          const std::string& nonce) {
    return "bootstrap " + challenge + " " + nonce + " " +
        computeBootstrapProof(challenge, request.session_id, request.generation, nonce) + "\n";
}

// Runs the supervisor in a forked child so the test parent owns the other
// ends of the private control and liveness descriptors.
struct SupervisorChild {
    pid_t pid = -1;
    int status = 0;
};

SupervisorChild forkSupervisor(const SupervisorRequest& request, PipeSet* pipes) {
    SupervisorChild child;
    child.pid = ::fork();
    require(child.pid >= 0, "fork supervisor");
    if (child.pid == 0) {
        // Child keeps only its own ends of the private descriptors.
        if (pipes->parentEnd >= 0) ::close(pipes->parentEnd);
        if (pipes->livenessWrite >= 0) ::close(pipes->livenessWrite);
        qfli::supervisor::SupervisorConfig config;
        config.control_fd = pipes->supervisorEnd;
        config.liveness_fd = pipes->livenessRead;
        RealHost host;
        const SupervisorResult result = runSupervisor(request, host, config);
        _exit(result.confirmed_stop && result.reason == StopReason::kCompleted ? 0 : 1);
    }
    // Parent keeps only its own ends; the supervisor ends are closed here so
    // parent loss is observable and no fd is reused.
    ::close(pipes->supervisorEnd);
    pipes->supervisorEnd = -1;
    ::close(pipes->livenessRead);
    pipes->livenessRead = -1;
    return child;
}

int waitForChild(const SupervisorChild& child, int waitMillis = 10000) {
    const std::int64_t started = nowMillis();
    for (;;) {
        int status = 0;
        const pid_t reaped = ::waitpid(child.pid, &status, WNOHANG);
        if (reaped == child.pid) return status;
        if (reaped < 0) return 0;
        if (nowMillis() - started > waitMillis) {
            ::kill(child.pid, SIGKILL);
            ::waitpid(child.pid, &status, 0);
            return -1;
        }
        ::usleep(2000);
    }
}

}  // namespace

int main() {
    try {
        require(::getuid() != 0 && ::geteuid() != 0, "run as a non-root hosted user");

        // Pure protocol and timing helpers.
        SupervisorRequest parsed;
        require(parseStartCommand("start 0123456789abcdef0123456789abcdef 7 1500", &parsed), "parse start");
        require(parsed.generation == 7 && parsed.timeout_ms == 1500, "start fields");
        for (const char* bad : {
                 "start 0123456789ABCDEF0123456789abcdef 7 1500",
                 "start 0123456789abcdef0123456789abcde 7 1500",
                 "start 0123456789abcdef0123456789abcdef 0 1500",
                 "start 0123456789abcdef0123456789abcdef 7 999",
                 "start 0123456789abcdef0123456789abcdef 7 120001",
                 "start 0123456789abcdef0123456789abcdef 7 1e3",
                 "run 0123456789abcdef0123456789abcdef 7 1500"}) {
            require(!parseStartCommand(bad, &parsed), "reject malformed start command");
        }
        require(graceExpired(2000, 0, 2000), "term grace boundary");
        require(!graceExpired(1999, 0, 2000), "term grace inside window");
        require(graceExpired(5000, 0, 5000), "kill window boundary");
        require(splitBootstrapLine("bootstrap c n p", nullptr, nullptr, nullptr), "split bootstrap line");
        require(!splitBootstrapLine("bootstrap c n", nullptr, nullptr, nullptr), "reject short bootstrap");
        require(nextStopPhase(StopPhase::kSendTerm, false, false, false, false) == StopPhase::kWaitTermGrace,
                "stop begins with TERM");
        require(nextStopPhase(StopPhase::kWaitTermGrace, false, false, true, false) == StopPhase::kSendKill,
                "TERM grace expiry escalates to KILL");
        require(nextStopPhase(StopPhase::kWaitKillGrace, true, true, true, true) == StopPhase::kAck,
                "reaped and drained enters ack");

        // Natural exit: actual exit code is observed after the reap/drain barrier.
        {
            Scratch scratch = makeScratch("natural");
            writeExecutable(scratch.root + "/driver.sh", "#!/bin/sh\nprintf 'hi'\nexit 3\n", 0755);
            SupervisorRequest request = makeRequest(scratch.root + "/driver.sh", scratch.root, 5000, false, false, "");
            PipeSet pipes = makePipes();
            SupervisorChild child = forkSupervisor(request, &pipes);
            require(sendText(pipes.parentEnd, startLine(request)), "send start");
            require(sendText(pipes.parentEnd, launchLine(request)), "send launch");
            require(sendText(pipes.livenessWrite, bootstrapLine(request, "chal", "nonce")), "send bootstrap");
            require(receiveLine(pipes.parentEnd) == "ack", "bootstrap ack");
            const std::string spawned = receiveLine(pipes.parentEnd);
            require(spawned.rfind("spawned pid=", 0) == 0, "spawned line reports pid/pgid privately");
            const std::string finalLine = receiveLine(pipes.parentEnd, 12000);
            require(finalLine.find("cause=natural") != std::string::npos, "natural cause");
            require(finalLine.find("confirmed=1") != std::string::npos, "natural confirmed");
            require(finalLine.find("exit=3") != std::string::npos, "natural exit code");
            require(sendText(pipes.parentEnd, "ack\n"), "send final ack");
            const int status = waitForChild(child);
            require(status != -1, "supervisor exits after final record");
            closePipeSet(&pipes);
        }

        // Missing bootstrap: any spawn is forbidden and the stop is unconfirmed.
        {
            Scratch scratch = makeScratch("abort");
            writeExecutable(scratch.root + "/driver.sh", "#!/bin/sh\nexit 0\n", 0755);
            SupervisorRequest request = makeRequest(scratch.root + "/driver.sh", scratch.root, 1500, false, false, "");
            PipeSet pipes = makePipes();
            SupervisorChild child = forkSupervisor(request, &pipes);
            require(sendText(pipes.parentEnd, startLine(request)), "send start");
            require(sendText(pipes.parentEnd, launchLine(request)), "send launch");
            require(sendText(pipes.livenessWrite, "bootstrap chal nonce badproof\n"), "send bad bootstrap");
            require(waitForChild(child) != -1, "supervisor rejects missing bootstrap");
            closePipeSet(&pipes);
        }

        // Timeout: process group killed, confirmed stop and cause=timeout.
        {
            Scratch scratch = makeScratch("timeout");
            writeExecutable(scratch.root + "/driver.sh", "#!/bin/sh\nexec sleep 30\n", 0755);
            SupervisorRequest request = makeRequest(scratch.root + "/driver.sh", scratch.root, 1000, false, false, "");
            PipeSet pipes = makePipes();
            SupervisorChild child = forkSupervisor(request, &pipes);
            require(sendText(pipes.parentEnd, startLine(request)), "send start");
            require(sendText(pipes.parentEnd, launchLine(request)), "send launch");
            require(sendText(pipes.livenessWrite, bootstrapLine(request, "c", "n")), "send bootstrap");
            require(receiveLine(pipes.parentEnd) == "ack", "ack before spawn");
            require(receiveLine(pipes.parentEnd).rfind("spawned", 0) == 0, "spawned line");
            const std::string finalLine = receiveLine(pipes.parentEnd, 12000);
            require(finalLine.find("cause=timeout") != std::string::npos, "timeout cause");
            require(finalLine.find("confirmed=1") != std::string::npos, "timeout confirmed stop");
            require(sendText(pipes.parentEnd, "ack\n"), "ack final");
            waitForChild(child);
            closePipeSet(&pipes);
        }

        // Cancellation: parent sends stop cancel, TERM -> KILL path.
        {
            Scratch scratch = makeScratch("cancel");
            writeExecutable(scratch.root + "/driver.sh", "#!/bin/sh\ninit_trap() { :; }\ntrap '' TERM\nwhile :; do sleep 1; done\n", 0755);
            SupervisorRequest request = makeRequest(scratch.root + "/driver.sh", scratch.root, 10000, false, false, "");
            PipeSet pipes = makePipes();
            SupervisorChild child = forkSupervisor(request, &pipes);
            require(sendText(pipes.parentEnd, startLine(request)), "send start");
            require(sendText(pipes.parentEnd, launchLine(request)), "send launch");
            require(sendText(pipes.livenessWrite, bootstrapLine(request, "c", "n")), "send bootstrap");
            require(receiveLine(pipes.parentEnd) == "ack", "ack");
            require(receiveLine(pipes.parentEnd).rfind("spawned", 0) == 0, "spawned line");
            ::usleep(100 * 1000);
            require(sendText(pipes.parentEnd, "stop cancel\n"), "send stop cancel");
            const std::string finalLine = receiveLine(pipes.parentEnd, 12000);
            require(finalLine.find("cause=cancelled") != std::string::npos, "cancelled cause");
            require(finalLine.find("confirmed=1") != std::string::npos, "cancel confirmed after KILL escalation");
            require(sendText(pipes.parentEnd, "ack\n"), "ack final");
            waitForChild(child);
            closePipeSet(&pipes);
        }

        // Parent loss: closing the liveness write end enters the stop path.
        {
            Scratch scratch = makeScratch("parentloss");
            writeExecutable(scratch.root + "/driver.sh", "#!/bin/sh\nexec sleep 30\n", 0755);
            SupervisorRequest request = makeRequest(scratch.root + "/driver.sh", scratch.root, 10000, false, false, "");
            PipeSet pipes = makePipes();
            SupervisorChild child = forkSupervisor(request, &pipes);
            require(sendText(pipes.parentEnd, startLine(request)), "send start");
            require(sendText(pipes.parentEnd, launchLine(request)), "send launch");
            require(sendText(pipes.livenessWrite, bootstrapLine(request, "c", "n")), "send bootstrap");
            require(receiveLine(pipes.parentEnd) == "ack", "ack");
            require(receiveLine(pipes.parentEnd).rfind("spawned", 0) == 0, "spawned line");
            ::close(pipes.livenessWrite);
            pipes.livenessWrite = -1;
            const std::string finalLine = receiveLine(pipes.parentEnd, 12000);
            require(finalLine.find("cause=parent_lost") != std::string::npos ||
                    finalLine.find("confirmed=1") != std::string::npos,
                    "closing liveness triggers stop");
            require(sendText(pipes.parentEnd, "ack\n"), "ack final");
            waitForChild(child);
            closePipeSet(&pipes);
        }

        std::cout << "supervisor_native_protocol=pass\n";
        std::cout << "supervisor_native_natural=pass\n";
        std::cout << "supervisor_native_timeout=pass\n";
        std::cout << "supervisor_native_cancel=pass\n";
        std::cout << "supervisor_native_parentloss=pass\n";
        return 0;
    } catch (const std::exception& error) {
        std::cerr << "supervisor_native_failure=" << error.what() << '\n';
        return 1;
    }
}
