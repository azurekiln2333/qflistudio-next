#ifndef QFLI_SUPERVISOR_ENGINE_H_
#define QFLI_SUPERVISOR_ENGINE_H_

// Platform-neutral supervisor engine. It owns:
//  - the private control channel (connected AF_UNIX socketpair end owned by Next);
//  - the parent-liveness pipe (supervisor stdin: bootstrap challenge then EOF);
//  - the driver process group (fork/setsid/PR_SET_PDEATHSIG + PR_SET_CHILD_SUBREAPER);
//  - finite stdin pumping from an owned input blob;
//  - SIGTERM -> 2s -> SIGKILL -> reap/drain barrier with a 3s final ack window.
// It performs no filesystem or process deletion and never signals a PID that
// is no longer provably the owned group leader.

#include <cstdint>

#include "qfli_supervisor_protocol.h"

namespace qfli::supervisor {

constexpr std::int64_t kBootstrapGraceMillis = 1000;

// Injectable operations so hosted tests can prove ordering, timing and
// unconfirmed-stop behavior without racing real timers.
class SupervisorHost {
public:
    virtual ~SupervisorHost() = default;
    virtual std::int64_t monotonicMillis() = 0;
    virtual void sleepMillis(std::int64_t millis) = 0;
    virtual bool installSignalHandlers() = 0;
    virtual bool isTerminationRequested() = 0;
};

struct SupervisorConfig {
    // Connected AF_UNIX datagram socket end owned by the parent.
    int control_fd = -1;
    // Read end of the parent-liveness pipe (supervisor stdin).
    int liveness_fd = -1;
    // When true, setsid() in the driver child is skipped; used only by hosted
    // tests that run the driver in a separate process group fixture.
    bool skip_setsid = false;
};

SupervisorResult runSupervisor(const SupervisorRequest& request, SupervisorHost& host, SupervisorConfig config);
SupervisorResult runSupervisor(const SupervisorRequest& request, SupervisorHost& host);

// Timing and stop-sequence seams exercised directly by hosted tests.
bool graceExpired(std::int64_t now_millis, std::int64_t start_millis, std::int64_t grace_millis) noexcept;

enum class StopPhase { kSendTerm, kWaitTermGrace, kSendKill, kWaitKillGrace, kWaitStreams, kAck, kFinished };
StopPhase nextStopPhase(StopPhase current, bool all_reaped, bool streams_drained,
                        bool term_expired, bool kill_grace_expired) noexcept;

}  // namespace qfli::supervisor

#endif  // QFLI_SUPERVISOR_ENGINE_H_
