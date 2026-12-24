#ifndef QFLI_SUPERVISOR_PROTOCOL_H_
#define QFLI_SUPERVISOR_PROTOCOL_H_

// Private parent <-> supervisor protocol for libqfli_supervisor.so.
// Host-internal line protocol on descriptors owned by Next; never a driver
// event kind and never part of qfli-toolchain/1.

#include <cstdint>
#include <string>

namespace qfli::supervisor {

constexpr const char* kBootstrapMagic = "qfli-supervisor/1";
constexpr std::size_t kMaxControlLineBytes = 8192;
constexpr std::size_t kMaxBootstrapBytes = 1024;
constexpr std::size_t kMaxPathBytes = 4096;
constexpr std::size_t kMaxSessionIdBytes = 32;
constexpr std::size_t kMaxInputBlobBytes = 1048576;

// Design section 9 grace periods.
constexpr std::int64_t kTermGraceMillis = 2000;
constexpr std::int64_t kAckGraceMillis = 3000;

enum class StopCause : int {
    kNatural = 0,
    kCancelled = 1,
    kTimedOut = 2,
    kProtocolError = 3,
    kParentLost = 4,
    kSetupFailed = 5,
};

enum class StopReason : int {
    kCompleted,
    kCancelled,
    kTimeout,
    kProtocolError,
    kParentLost,
    kUnconfirmed,
    kSetupFailed,
    kControlError,
};

const char* causeName(StopCause cause) noexcept;
const char* reasonName(StopReason reason) noexcept;
StopCause parseCause(const std::string& name) noexcept;

struct SupervisorRequest {
    std::string session_id;
    std::uint64_t generation = 0;
    std::int64_t timeout_ms = 0;
    std::string driver_argv0;
    std::string driver_argv1;
    std::string driver_argv2;
    std::string working_dir;
    std::string stdin_path;
    bool stdin_present = false;
    bool stdin_empty = false;
};

// Second private control line carrying the fixed launch fields:
//   launch <argv0> <argv1> <argv2> <stdinPresent> <stdinEmpty> <workingDir> <stdinPath>
// Fields are space-separated; paths must not contain a space or LF, which the
// frozen layout forbids.
bool parseLaunchLine(const std::string& line, SupervisorRequest* out) noexcept;
bool encodeLaunchLine(const SupervisorRequest& request, std::string* out) noexcept;

struct SupervisorResult {
    StopCause cause = StopCause::kNatural;
    StopReason reason = StopReason::kCompleted;
    bool spawned = false;
    bool confirmed_stop = false;
    int exit_code = -1;
    int signal_number = 0;
    bool stdin_closed = true;
    bool stdout_drained = true;
    bool stderr_drained = true;
    bool descriptors_closed = false;
    long child_pid = -1;
    long child_pgid = -1;
    int setup_errno = 0;
};

// "start <sessionId> <generation> <timeoutMs>" (no trailing LF).
bool parseStartCommand(const std::string& line, SupervisorRequest* out) noexcept;

// Exact frozen argv: <nativeLibraryDir>/libqfli_toolchain.so --qfli-request <request.json>
bool validDriverArgvFields(const SupervisorRequest& request) noexcept;

// One-use bootstrap challenge authentication bound to session/generation.
std::string computeBootstrapProof(const std::string& challenge, const std::string& session_id,
                                  std::uint64_t generation, const std::string& nonce) noexcept;
bool verifyBootstrapProof(const std::string& challenge, const std::string& session_id,
                          std::uint64_t generation, const std::string& nonce,
                          const std::string& proof) noexcept;
bool splitBootstrapLine(const std::string& line, std::string* challenge, std::string* nonce,
                        std::string* proof) noexcept;
bool isCanonicalSessionId(const std::string& id) noexcept;

}  // namespace qfli::supervisor

#endif  // QFLI_SUPERVISOR_PROTOCOL_H_
