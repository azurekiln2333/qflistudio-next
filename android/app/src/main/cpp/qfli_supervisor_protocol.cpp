// Protocol and pure helpers for libqfli_supervisor.so.
// Compiled into the supervisor executable and into hosted native tests.

#include "qfli_supervisor_protocol.h"

#include <cstdio>
#include <limits>
#include <string>
#include <vector>

namespace qfli::supervisor {

const char* causeName(StopCause cause) noexcept {
    switch (cause) {
        case StopCause::kNatural: return "natural";
        case StopCause::kCancelled: return "cancelled";
        case StopCause::kTimedOut: return "timeout";
        case StopCause::kProtocolError: return "protocol_error";
        case StopCause::kParentLost: return "parent_lost";
        case StopCause::kSetupFailed: return "setup_failed";
    }
    return "protocol_error";
}

const char* reasonName(StopReason reason) noexcept {
    switch (reason) {
        case StopReason::kCompleted: return "completed";
        case StopReason::kCancelled: return "cancelled";
        case StopReason::kTimeout: return "timeout";
        case StopReason::kProtocolError: return "protocol_error";
        case StopReason::kParentLost: return "parent_lost";
        case StopReason::kUnconfirmed: return "stop_unconfirmed";
        case StopReason::kSetupFailed: return "setup_failed";
        case StopReason::kControlError: return "control_error";
    }
    return "control_error";
}

StopCause parseCause(const std::string& name) noexcept {
    if (name == "cancel" || name == "cancelled") return StopCause::kCancelled;
    if (name == "timeout" || name == "timed_out") return StopCause::kTimedOut;
    if (name == "protocol_error") return StopCause::kProtocolError;
    if (name == "parent_lost") return StopCause::kParentLost;
    return StopCause::kProtocolError;
}

bool isCanonicalSessionId(const std::string& id) noexcept {
    if (id.size() != kMaxSessionIdBytes) return false;
    for (char c : id) {
        if (!((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f'))) return false;
    }
    return true;
}

namespace {

bool parseUnsignedDecimal(const std::string& text, std::uint64_t* out) noexcept {
    if (text.empty() || text.size() > 20) return false;
    std::uint64_t value = 0;
    for (char c : text) {
        if (c < '0' || c > '9') return false;
        const std::uint64_t digit = static_cast<std::uint64_t>(c - '0');
        if (value > (std::numeric_limits<std::uint64_t>::max() - digit) / 10) return false;
        value = value * 10 + digit;
    }
    *out = value;
    return true;
}

bool parseMilliseconds(const std::string& text, std::int64_t* out) noexcept {
    if (text.empty() || text.size() > 19) return false;
    std::int64_t value = 0;
    for (char c : text) {
        if (c < '0' || c > '9') return false;
        const std::int64_t digit = static_cast<std::int64_t>(c - '0');
        if (value > (std::numeric_limits<std::int64_t>::max() - digit) / 10) return false;
        value = value * 10 + digit;
    }
    *out = value;
    return true;
}

}  // namespace

bool parseStartCommand(const std::string& line, SupervisorRequest* out) noexcept {
    if (out == nullptr || line.size() > kMaxControlLineBytes) return false;
    // "start <sessionId> <generation> <timeoutMs>"
    if (line.compare(0, 6, "start ") != 0) return false;
    const std::size_t second = line.find(' ', 6);
    if (second == std::string::npos) return false;
    const std::size_t third = line.find(' ', second + 1);
    if (third == std::string::npos || line.find(' ', third + 1) != std::string::npos) return false;
    SupervisorRequest request;
    request.session_id = line.substr(6, second - 6);
    const std::string generation = line.substr(second + 1, third - second - 1);
    const std::string timeout = line.substr(third + 1);
    if (!isCanonicalSessionId(request.session_id)) return false;
    if (!parseUnsignedDecimal(generation, &request.generation) || request.generation == 0) return false;
    if (!parseMilliseconds(timeout, &request.timeout_ms)) return false;
    if (request.timeout_ms < 1000 || request.timeout_ms > 120000) return false;
    *out = request;
    return true;
}

bool validDriverArgvFields(const SupervisorRequest& request) noexcept {
    if (request.driver_argv0.empty() || request.driver_argv0.size() > kMaxPathBytes) return false;
    if (request.driver_argv0.find('\0') != std::string::npos) return false;
    if (request.driver_argv1 != "--qfli-request") return false;
    if (request.driver_argv2.empty() || request.driver_argv2.size() > kMaxPathBytes) return false;
    if (request.driver_argv2.find('\0') != std::string::npos) return false;
    if (request.working_dir.empty() || request.working_dir.size() > kMaxPathBytes) return false;
    if (!request.stdin_present && (request.stdin_empty || !request.stdin_path.empty())) return false;
    return true;
}

namespace {

bool splitFields(const std::string& line, std::vector<std::string>* out) noexcept {
    out->clear();
    if (line.empty()) return false;
    std::size_t position = 0;
    for (;;) {
        const std::size_t space = line.find(' ', position);
        if (space == std::string::npos) {
            out->push_back(line.substr(position));
            break;
        }
        out->push_back(line.substr(position, space - position));
        position = space + 1;
    }
    for (const std::string& field : *out) {
        if (field.find('\n') != std::string::npos) return false;
    }
    return true;
}

}  // namespace

bool encodeLaunchLine(const SupervisorRequest& request, std::string* out) noexcept {
    if (out == nullptr) return false;
    std::vector<std::string> fields = {
        "launch", request.driver_argv0, request.driver_argv1, request.driver_argv2,
        request.stdin_present ? "1" : "0", request.stdin_empty ? "1" : "0",
        request.working_dir, request.stdin_path.empty() ? "-" : request.stdin_path,
    };
    std::string line;
    for (std::size_t i = 0; i < fields.size(); ++i) {
        const std::string& value = fields[i];
        if (value.find(' ') != std::string::npos || value.find('\n') != std::string::npos) return false;
        if (i > 0) line.push_back(' ');
        line += value;
    }
    if (line.size() > kMaxControlLineBytes) return false;
    *out = line;
    return true;
}

bool parseLaunchLine(const std::string& line, SupervisorRequest* out) noexcept {
    if (out == nullptr) return false;
    std::vector<std::string> fields;
    if (!splitFields(line, &fields)) return false;
    if (fields.size() != 8 || fields[0] != "launch") return false;
    SupervisorRequest request = *out;
    request.driver_argv0 = fields[1];
    request.driver_argv1 = fields[2];
    request.driver_argv2 = fields[3];
    if (fields[4] != "0" && fields[4] != "1") return false;
    if (fields[5] != "0" && fields[5] != "1") return false;
    request.stdin_present = fields[4] == "1";
    request.stdin_empty = fields[5] == "1";
    request.working_dir = fields[6];
    request.stdin_path = fields[7];
    if (request.stdin_path == "-") request.stdin_path.clear();
    if (!validDriverArgvFields(request)) return false;
    if (!request.stdin_present && !request.stdin_path.empty()) return false;
    if (request.stdin_present && request.stdin_empty && !request.stdin_path.empty()) return false;
    *out = request;
    return true;
}

std::string computeBootstrapProof(const std::string& challenge, const std::string& session_id,
                                  std::uint64_t generation, const std::string& nonce) noexcept {
    // Deterministic keyed fold. It binds the one-use challenge to the session
    // and generation already authenticated on the private control channel.
    const std::string material = "qfli-supervisor-bootstrap|" + challenge + "|" + session_id + "|" +
                                 std::to_string(generation) + "|" + nonce;
    std::uint64_t h1 = 0xcbf29ce484222325ULL;
    std::uint64_t h2 = 0x9e3779b97f4a7c15ULL;
    for (unsigned char c : material) {
        h1 ^= c;
        h1 *= 0x100000001b3ULL;
        h2 = (h2 ^ c) * 0x9e3779b185ebca87ULL;
        h2 ^= h2 >> 29;
    }
    char buffer[33];
    std::snprintf(buffer, sizeof(buffer), "%016llx%016llx",
                  static_cast<unsigned long long>(h1), static_cast<unsigned long long>(h2));
    return std::string(buffer);
}

bool verifyBootstrapProof(const std::string& challenge, const std::string& session_id,
                          std::uint64_t generation, const std::string& nonce,
                          const std::string& proof) noexcept {
    const std::string expected = computeBootstrapProof(challenge, session_id, generation, nonce);
    if (expected.size() != proof.size()) return false;
    unsigned char diff = 0;
    for (std::size_t i = 0; i < expected.size(); ++i) {
        diff |= static_cast<unsigned char>(expected[i] ^ proof[i]);
    }
    return diff == 0;
}

bool splitBootstrapLine(const std::string& line, std::string* challenge, std::string* nonce,
                        std::string* proof) noexcept {
    // "bootstrap <challenge> <nonce> <proof>"
    std::vector<std::string> fields;
    std::size_t position = 0;
    while (position <= line.size()) {
        const std::size_t space = line.find(' ', position);
        if (space == std::string::npos) {
            fields.push_back(line.substr(position));
            break;
        }
        if (space == position) return false;
        fields.push_back(line.substr(position, space - position));
        position = space + 1;
    }
    if (fields.size() != 4 || fields[0] != "bootstrap") return false;
    if (fields[1].empty() || fields[2].empty() || fields[3].empty()) return false;
    if (challenge != nullptr) *challenge = fields[1];
    if (nonce != nullptr) *nonce = fields[2];
    if (proof != nullptr) *proof = fields[3];
    return true;
}

}  // namespace qfli::supervisor
