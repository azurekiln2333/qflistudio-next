#ifndef _GNU_SOURCE
#define _GNU_SOURCE
#endif

#include <jni.h>

#include <dirent.h>
#include <fcntl.h>
#include <sys/stat.h>
#include <unistd.h>

#include <algorithm>
#include <array>
#include <cerrno>
#include <cstdint>
#include <cstring>
#include <limits>
#include <optional>
#include <string>
#include <utility>
#include <vector>

namespace qfli::snapshot {

constexpr std::size_t kMaxPathBytes = 4095;
constexpr std::size_t kMaxNameBytes = 255;
constexpr int kMaxDirectoryEntries = 4096;
constexpr std::size_t kReadChunkBytes = 16 * 1024;
constexpr int kDirectoryFlags = O_PATH | O_DIRECTORY | O_NOFOLLOW | O_CLOEXEC;
static_assert(sizeof(off_t) >= sizeof(std::int64_t), "Snapshot offsets require 64-bit off_t");

// Linux consumes an fd even when close reports EINTR. Retrying can close an unrelated reused fd.
bool closeOnce(int descriptor) noexcept {
    return descriptor >= 0 && ::close(descriptor) == 0;
}

class OwnedFd {
public:
    explicit OwnedFd(int descriptor = -1) noexcept : descriptor_(descriptor) {}
    ~OwnedFd() { if (descriptor_ >= 0) closeOnce(descriptor_); }
    OwnedFd(const OwnedFd&) = delete;
    OwnedFd& operator=(const OwnedFd&) = delete;
    int get() const noexcept { return descriptor_; }
    int release() noexcept { const int result = descriptor_; descriptor_ = -1; return result; }
    void reset(int descriptor) noexcept {
        if (descriptor_ >= 0) closeOnce(descriptor_);
        descriptor_ = descriptor;
    }

private:
    int descriptor_;
};

class OwnedDirectory {
public:
    explicit OwnedDirectory(DIR* directory) noexcept : directory_(directory) {}
    ~OwnedDirectory() { if (directory_ != nullptr) ::closedir(directory_); }
    OwnedDirectory(const OwnedDirectory&) = delete;
    OwnedDirectory& operator=(const OwnedDirectory&) = delete;
    DIR* get() const noexcept { return directory_; }
    bool close() noexcept {
        DIR* directory = directory_;
        directory_ = nullptr;
        return directory != nullptr && ::closedir(directory) == 0;
    }

private:
    DIR* directory_;
};

bool validUtf8(const std::string& bytes) noexcept {
    std::size_t index = 0;
    while (index < bytes.size()) {
        const auto first = static_cast<unsigned char>(bytes[index++]);
        if (first == 0) return false;
        if (first < 0x80) continue;
        std::uint32_t codepoint;
        std::uint32_t minimum;
        std::size_t continuation;
        if (first >= 0xc2 && first <= 0xdf) {
            codepoint = first & 0x1f; minimum = 0x80; continuation = 1;
        } else if (first >= 0xe0 && first <= 0xef) {
            codepoint = first & 0x0f; minimum = 0x800; continuation = 2;
        } else if (first >= 0xf0 && first <= 0xf4) {
            codepoint = first & 0x07; minimum = 0x10000; continuation = 3;
        } else {
            return false;
        }
        if (continuation > bytes.size() - index) return false;
        while (continuation-- > 0) {
            const auto next = static_cast<unsigned char>(bytes[index++]);
            if ((next & 0xc0) != 0x80) return false;
            codepoint = (codepoint << 6) | (next & 0x3f);
        }
        if (codepoint < minimum || codepoint > 0x10ffff ||
            (codepoint >= 0xd800 && codepoint <= 0xdfff)) return false;
    }
    return true;
}

bool validComponent(const std::string& name) noexcept {
    return !name.empty() && name.size() <= kMaxNameBytes && name != "." && name != ".." &&
        name.find('/') == std::string::npos && validUtf8(name);
}

int openAt(int parent, const char* name, int flags) noexcept {
    int descriptor;
    do { descriptor = ::openat(parent, name, flags); } while (descriptor < 0 && errno == EINTR);
    return descriptor;
}

bool statDescriptor(int descriptor, struct stat& metadata) noexcept {
    if (descriptor < 0) return false;
    int result;
    do { result = ::fstat(descriptor, &metadata); } while (result < 0 && errno == EINTR);
    return result == 0;
}

int openDirectoryAt(int parent, const std::string& name) noexcept {
    if (parent < 0 || !validComponent(name)) return -1;
    return openAt(parent, name.c_str(), kDirectoryFlags);
}

int openAbsoluteDirectory(const std::string& path) {
    if (path.empty() || path.size() > kMaxPathBytes || path.front() != '/' || !validUtf8(path)) return -1;
    // Validate the entire raw-byte path first. No collapsing empty, dot, dot-dot or trailing components.
    std::vector<std::string> components;
    std::size_t start = 1;
    while (start < path.size()) {
        const auto slash = path.find('/', start);
        const auto end = slash == std::string::npos ? path.size() : slash;
        std::string component = path.substr(start, end - start);
        if (!validComponent(component)) return -1;
        components.push_back(std::move(component));
        if (slash == std::string::npos) break;
        start = slash + 1;
        if (start == path.size()) return -1;
    }
    OwnedFd current(openAt(AT_FDCWD, "/", kDirectoryFlags));
    if (current.get() < 0) return -1;
    for (const auto& component : components) {
        const int next = openDirectoryAt(current.get(), component);
        if (next < 0) return -1;
        current.reset(next);
    }
    return current.release();
}

int openRegularFileAt(int parent, const std::string& name) noexcept {
    if (parent < 0 || !validComponent(name)) return -1;
    OwnedFd file(openAt(parent, name.c_str(), O_RDONLY | O_NOFOLLOW | O_NONBLOCK | O_CLOEXEC));
    struct stat metadata {};
    if (!statDescriptor(file.get(), metadata) || !S_ISREG(metadata.st_mode)) return -1;
    return file.release();
}

bool statAt(int parent, const std::string& name, struct stat& metadata) noexcept {
    if (parent < 0 || !validComponent(name)) return false;
    int result;
    do {
        result = ::fstatat(parent, name.c_str(), &metadata, AT_SYMLINK_NOFOLLOW);
    } while (result < 0 && errno == EINTR);
    return result == 0;
}

std::optional<std::vector<std::string>> listDirectory(int parent, int maxEntries, int maxNameBytes) {
    if (parent < 0 || maxEntries < 0 || maxEntries > kMaxDirectoryEntries ||
        maxNameBytes <= 0 || maxNameBytes > static_cast<int>(kMaxNameBytes)) return std::nullopt;
    OwnedFd readable(openAt(parent, ".", O_RDONLY | O_DIRECTORY | O_NOFOLLOW | O_CLOEXEC));
    if (readable.get() < 0) return std::nullopt;
    DIR* rawDirectory = ::fdopendir(readable.get());
    if (rawDirectory == nullptr) return std::nullopt;
    readable.release(); // fdopendir owns only this newly opened description, never the caller's fd.
    OwnedDirectory directory(rawDirectory);
    std::vector<std::string> names;
    while (true) {
        errno = 0;
        const dirent* entry = ::readdir(directory.get());
        if (entry == nullptr) {
            if (errno != 0 || !directory.close()) return std::nullopt;
            return names;
        }
        const auto length = ::strnlen(entry->d_name, sizeof(entry->d_name));
        if (length == sizeof(entry->d_name) || length == 0) return std::nullopt;
        if ((length == 1 && entry->d_name[0] == '.') ||
            (length == 2 && entry->d_name[0] == '.' && entry->d_name[1] == '.')) continue;
        // Preserve raw bytes, including malformed UTF-8; the source layer rejects unsafe names.
        // Enforce both ceilings before allocating/copying another name. Never expose partial inventory.
        if (length > static_cast<std::size_t>(maxNameBytes) ||
            names.size() >= static_cast<std::size_t>(maxEntries)) return std::nullopt;
        names.emplace_back(entry->d_name, length);
    }
}

ssize_t readAt(int descriptor, void* buffer, std::size_t count, std::int64_t fileOffset) noexcept {
    if (descriptor < 0 || buffer == nullptr || count == 0 || count > kReadChunkBytes || fileOffset < 0 ||
        fileOffset > std::numeric_limits<std::int64_t>::max() - static_cast<std::int64_t>(count)) return -1;
    ssize_t result;
    do {
        result = ::pread(descriptor, buffer, count, static_cast<off_t>(fileOffset));
    } while (result < 0 && errno == EINTR);
    return result;
}

// Mutation requires the materializer to serialize its private parent/name operations.
// mkdirat cannot atomically return a directory fd; unlinkat has no expected-inode argument.
// These fences detect observed replacements, not hostile same-UID check/use races. An
// unprovable create is never adopted and an uncertain rollback leaves the name quarantined.
constexpr mode_t kUnsafeMutationBits = S_ISUID | S_ISGID | S_IWGRP | S_IWOTH;

bool sameStat(const struct stat& left, const struct stat& right) noexcept {
    return left.st_dev == right.st_dev && left.st_ino == right.st_ino &&
        left.st_mode == right.st_mode && left.st_nlink == right.st_nlink &&
        left.st_uid == right.st_uid && left.st_gid == right.st_gid && left.st_size == right.st_size &&
        left.st_mtim.tv_sec == right.st_mtim.tv_sec && left.st_mtim.tv_nsec == right.st_mtim.tv_nsec &&
        left.st_ctim.tv_sec == right.st_ctim.tv_sec && left.st_ctim.tv_nsec == right.st_ctim.tv_nsec;
}

bool mutationParent(int parent, struct stat& metadata) noexcept {
    return statDescriptor(parent, metadata) && S_ISDIR(metadata.st_mode) &&
        metadata.st_uid == ::geteuid() && metadata.st_nlink > 0 &&
        (metadata.st_mode & kUnsafeMutationBits) == 0;
}

bool ownedMutationNode(const struct stat& metadata, dev_t device, bool directory) noexcept {
    return (directory ? S_ISDIR(metadata.st_mode) : S_ISREG(metadata.st_mode)) &&
        metadata.st_uid == ::geteuid() && metadata.st_dev == device &&
        (directory ? metadata.st_nlink > 0 : metadata.st_nlink == 1) &&
        (metadata.st_mode & kUnsafeMutationBits) == 0;
}

bool rollbackCreatedName(int parent, const std::string& name, const struct stat& created, bool directory) noexcept {
    struct stat current {};
    if (!statAt(parent, name, current) || !sameStat(current, created)) return false;
    // Do not retry a pathname mutation: an uncertain result must not target a reused name.
    return ::unlinkat(parent, name.c_str(), directory ? AT_REMOVEDIR : 0) == 0;
}

int createDirectoryAt(int parent, const std::string& name, int mode) noexcept {
    struct stat parentStat {};
    if (mode != 0700 || !validComponent(name) || !mutationParent(parent, parentStat)) return -1;
    // EEXIST, including a dangling symlink, is failure. Never open/adopt an existing name.
    if (::mkdirat(parent, name.c_str(), 0700) != 0) return -1;
    struct stat created {};
    if (!statAt(parent, name, created) || !ownedMutationNode(created, parentStat.st_dev, true)) return -1;
    OwnedFd directory(openAt(parent, name.c_str(), O_RDONLY | O_DIRECTORY | O_NOFOLLOW | O_CLOEXEC));
    struct stat opened {}, named {};
    if ((created.st_mode & 07777) != 0700 || !statDescriptor(directory.get(), opened) ||
        !sameStat(opened, created) || !statAt(parent, name, named) || !sameStat(named, opened)) {
        rollbackCreatedName(parent, name, created, true);
        return -1;
    }
    return directory.release();
}

int createRegularFileAt(int parent, const std::string& name, int mode) noexcept {
    struct stat parentStat {};
    if (mode != 0600 || !validComponent(name) || !mutationParent(parent, parentStat)) return -1;
    // A create is attempted once; EINTR does not justify adopting or reopening a name.
    OwnedFd file(::openat(parent, name.c_str(), O_WRONLY | O_CREAT | O_EXCL | O_NOFOLLOW | O_CLOEXEC, 0600));
    struct stat created {};
    if (!statDescriptor(file.get(), created) || !ownedMutationNode(created, parentStat.st_dev, false)) return -1;
    struct stat named {};
    if ((created.st_mode & 07777) != 0600 || !statAt(parent, name, named) || !sameStat(named, created)) {
        rollbackCreatedName(parent, name, created, false);
        return -1;
    }
    return file.release();
}

ssize_t writeAt(int descriptor, const void* buffer, std::size_t count, std::int64_t fileOffset) noexcept {
    if (descriptor < 0 || buffer == nullptr || count == 0 || count > kReadChunkBytes || fileOffset < 0 ||
        fileOffset > std::numeric_limits<std::int64_t>::max() - static_cast<std::int64_t>(count)) return -1;
    struct stat metadata {};
    const int flags = ::fcntl(descriptor, F_GETFL);
    // Linux pwrite on O_APPEND ignores the requested offset; never accept that descriptor.
    if (flags < 0 || (flags & O_APPEND) != 0 || (flags & O_ACCMODE) == O_RDONLY ||
        !statDescriptor(descriptor, metadata) || !S_ISREG(metadata.st_mode) ||
        metadata.st_uid != ::geteuid() || metadata.st_nlink == 0) return -1;
    ssize_t result;
    do {
        result = ::pwrite(descriptor, buffer, count, static_cast<off_t>(fileOffset));
    } while (result < 0 && errno == EINTR);
    return result > 0 ? result : -1;
}

bool syncDescriptor(int descriptor) noexcept {
    if (descriptor < 0) return false;
    int result;
    do { result = ::fsync(descriptor); } while (result < 0 && errno == EINTR);
    return result == 0;
}

using ExpectedStat = std::array<jlong, 11>;

std::optional<ExpectedStat> decodeExpectedStat(JNIEnv* env, jlongArray input) {
    if (input == nullptr || env->ExceptionCheck()) return std::nullopt;
    const jsize length = env->GetArrayLength(input);
    if (env->ExceptionCheck() || length != 11) return std::nullopt;
    ExpectedStat values {};
    env->GetLongArrayRegion(input, 0, length, values.data());
    if (env->ExceptionCheck() || values[1] <= 0 || values[2] < 0 || values[2] > 0xffff || values[3] <= 0 ||
        values[4] < 0 || values[4] > std::numeric_limits<uid_t>::max() ||
        values[5] < 0 || values[5] > std::numeric_limits<gid_t>::max() || values[6] < 0 ||
        values[8] < 0 || values[8] > 999999999 || values[10] < 0 || values[10] > 999999999) return std::nullopt;
    const auto type = static_cast<mode_t>(values[2]) & S_IFMT;
    return type == S_IFREG || type == S_IFDIR ? std::optional<ExpectedStat>(values) : std::nullopt;
}

bool expectedObjectIdentity(const struct stat& metadata, const ExpectedStat& expected) noexcept {
    return static_cast<jlong>(metadata.st_dev) == expected[0] &&
        static_cast<jlong>(metadata.st_ino) == expected[1] &&
        (metadata.st_mode & S_IFMT) == (static_cast<mode_t>(expected[2]) & S_IFMT) &&
        static_cast<jlong>(metadata.st_uid) == expected[4];
}

bool expectedIdentity(const struct stat& metadata, const ExpectedStat& expected) noexcept {
    // The caller supplies the exact pre-operation mode. A chmod result is checked against the
    // same object identity separately because its mode is expected to change.
    return expectedObjectIdentity(metadata, expected) && static_cast<jlong>(metadata.st_mode) == expected[2];
}

std::optional<struct stat> setModeAt(int parent, const std::string& name, const ExpectedStat& expected, int mode) noexcept {
    const bool directory = (static_cast<mode_t>(expected[2]) & S_IFMT) == S_IFDIR;
    // Only sealing/restoring private project data is supported; never grant executable-file bits.
    if ((directory ? mode != 0500 && mode != 0700 : mode != 0400 && mode != 0600) ||
        !validComponent(name)) return std::nullopt;
    struct stat parentStat {}, named {};
    if (!mutationParent(parent, parentStat) || !statAt(parent, name, named) ||
        !ownedMutationNode(named, parentStat.st_dev, directory) || !expectedIdentity(named, expected)) return std::nullopt;
    OwnedFd node(openAt(parent, name.c_str(), O_RDONLY | O_NOFOLLOW | O_NONBLOCK | O_CLOEXEC |
        (directory ? O_DIRECTORY : 0)));
    struct stat opened {}, before {};
    if (!statDescriptor(node.get(), opened) || !sameStat(opened, named) ||
        !statAt(parent, name, before) || !sameStat(before, opened)) return std::nullopt;
    int result;
    do { result = ::fchmod(node.get(), static_cast<mode_t>(mode)); } while (result < 0 && errno == EINTR);
    struct stat after {}, rebound {};
    const bool verified = result == 0 && statDescriptor(node.get(), after) &&
        ownedMutationNode(after, parentStat.st_dev, directory) && expectedObjectIdentity(after, expected) &&
        (after.st_mode & 07777) == static_cast<mode_t>(mode) &&
        statAt(parent, name, rebound) && sameStat(after, rebound);
    // Close before reporting success; a failed close is not retried or hidden as success.
    const bool closed = closeOnce(node.release());
    return verified && closed ? std::optional<struct stat>(after) : std::nullopt;
}

bool unlinkAt(int parent, const std::string& name, const ExpectedStat& expected, bool directory) noexcept {
    if (!validComponent(name) || ((static_cast<mode_t>(expected[2]) & S_IFMT) == S_IFDIR) != directory) return false;
    struct stat parentStat {}, named {};
    if (!mutationParent(parent, parentStat) || !statAt(parent, name, named) ||
        !ownedMutationNode(named, parentStat.st_dev, directory) || !expectedIdentity(named, expected)) return false;
    OwnedFd node(openAt(parent, name.c_str(), O_PATH | O_NOFOLLOW | O_CLOEXEC | (directory ? O_DIRECTORY : 0)));
    struct stat opened {};
    if (!statDescriptor(node.get(), opened) || !sameStat(named, opened)) return false;
    struct stat rebound {};
    if (!statAt(parent, name, rebound) || !sameStat(rebound, opened)) return false;
    // Keep the no-follow inode descriptor open through unlinkat. The private materializer
    // serializes sibling mutations; hostile same-UID replacement is outside this contract.
    return ::unlinkat(parent, name.c_str(), directory ? AT_REMOVEDIR : 0) == 0;
}

std::optional<std::string> copyBytes(JNIEnv* env, jbyteArray input, std::size_t maximum) {
    if (input == nullptr || env->ExceptionCheck()) return std::nullopt;
    const jsize length = env->GetArrayLength(input);
    if (env->ExceptionCheck() || length <= 0 || static_cast<std::size_t>(length) > maximum) return std::nullopt;
    std::string bytes(static_cast<std::size_t>(length), '\0');
    env->GetByteArrayRegion(input, 0, length, reinterpret_cast<jbyte*>(bytes.data()));
    if (env->ExceptionCheck()) return std::nullopt;
    return bytes;
}

jlongArray encodeStat(JNIEnv* env, const struct stat& metadata) {
    const jlong values[] = {
        static_cast<jlong>(metadata.st_dev), static_cast<jlong>(metadata.st_ino),
        static_cast<jlong>(metadata.st_mode), static_cast<jlong>(metadata.st_nlink),
        static_cast<jlong>(metadata.st_uid), static_cast<jlong>(metadata.st_gid),
        static_cast<jlong>(metadata.st_size), static_cast<jlong>(metadata.st_mtim.tv_sec),
        static_cast<jlong>(metadata.st_mtim.tv_nsec), static_cast<jlong>(metadata.st_ctim.tv_sec),
        static_cast<jlong>(metadata.st_ctim.tv_nsec),
    };
    jlongArray result = env->NewLongArray(11);
    if (result == nullptr || env->ExceptionCheck()) return nullptr;
    env->SetLongArrayRegion(result, 0, 11, values);
    return env->ExceptionCheck() ? nullptr : result;
}

} // namespace qfli::snapshot

// No C++ exception may cross JNI. Pending Java exceptions propagate after owned native handles unwind.
#define QFLI_JNI(name) Java_com_azurekiln_qflistudio_toolchain_NativeToolchainSnapshotDescriptors_##name

extern "C" JNIEXPORT jint JNICALL QFLI_JNI(nativeOpenAbsoluteDirectoryNoFollow)(
    JNIEnv* env, jobject, jbyteArray path) {
    try {
        const auto bytes = qfli::snapshot::copyBytes(env, path, qfli::snapshot::kMaxPathBytes);
        return bytes ? qfli::snapshot::openAbsoluteDirectory(*bytes) : -1;
    } catch (...) { return -1; }
}

extern "C" JNIEXPORT jint JNICALL QFLI_JNI(nativeOpenDirectoryAtNoFollow)(
    JNIEnv* env, jobject, jint parent, jbyteArray name) {
    try {
        const auto bytes = qfli::snapshot::copyBytes(env, name, qfli::snapshot::kMaxNameBytes);
        return bytes ? qfli::snapshot::openDirectoryAt(parent, *bytes) : -1;
    } catch (...) { return -1; }
}

extern "C" JNIEXPORT jint JNICALL QFLI_JNI(nativeOpenRegularFileAtNoFollow)(
    JNIEnv* env, jobject, jint parent, jbyteArray name) {
    try {
        const auto bytes = qfli::snapshot::copyBytes(env, name, qfli::snapshot::kMaxNameBytes);
        return bytes ? qfli::snapshot::openRegularFileAt(parent, *bytes) : -1;
    } catch (...) { return -1; }
}

extern "C" JNIEXPORT jlongArray JNICALL QFLI_JNI(nativeFstat)(JNIEnv* env, jobject, jint descriptor) {
    try {
        if (env->ExceptionCheck()) return nullptr;
        struct stat metadata {};
        return qfli::snapshot::statDescriptor(descriptor, metadata) ? qfli::snapshot::encodeStat(env, metadata) : nullptr;
    } catch (...) { return nullptr; }
}

extern "C" JNIEXPORT jlongArray JNICALL QFLI_JNI(nativeFstatAtNoFollow)(
    JNIEnv* env, jobject, jint parent, jbyteArray name) {
    try {
        const auto bytes = qfli::snapshot::copyBytes(env, name, qfli::snapshot::kMaxNameBytes);
        struct stat metadata {};
        return bytes && qfli::snapshot::statAt(parent, *bytes, metadata)
            ? qfli::snapshot::encodeStat(env, metadata) : nullptr;
    } catch (...) { return nullptr; }
}

extern "C" JNIEXPORT jobjectArray JNICALL QFLI_JNI(nativeListDirectoryNamesNoFollow)(
    JNIEnv* env, jobject, jint parent, jint maxEntries, jint maxNameBytes) {
    try {
        if (env->ExceptionCheck()) return nullptr;
        const auto names = qfli::snapshot::listDirectory(parent, maxEntries, maxNameBytes);
        if (!names) return nullptr;
        jclass byteArrayClass = env->FindClass("[B");
        if (byteArrayClass == nullptr || env->ExceptionCheck()) return nullptr;
        jobjectArray result = env->NewObjectArray(static_cast<jsize>(names->size()), byteArrayClass, nullptr);
        env->DeleteLocalRef(byteArrayClass);
        if (result == nullptr || env->ExceptionCheck()) return nullptr;
        for (std::size_t index = 0; index < names->size(); ++index) {
            const auto& name = (*names)[index];
            jbyteArray bytes = env->NewByteArray(static_cast<jsize>(name.size()));
            if (bytes == nullptr || env->ExceptionCheck()) return nullptr;
            env->SetByteArrayRegion(bytes, 0, static_cast<jsize>(name.size()), reinterpret_cast<const jbyte*>(name.data()));
            if (!env->ExceptionCheck()) env->SetObjectArrayElement(result, static_cast<jsize>(index), bytes);
            env->DeleteLocalRef(bytes);
            if (env->ExceptionCheck()) return nullptr;
        }
        return result;
    } catch (...) { return nullptr; }
}

extern "C" JNIEXPORT jint JNICALL QFLI_JNI(nativePread)(
    JNIEnv* env, jobject, jint descriptor, jbyteArray buffer, jint offset, jint count, jlong fileOffset) {
    try {
        if (buffer == nullptr || env->ExceptionCheck()) return -1;
        const jsize length = env->GetArrayLength(buffer);
        if (env->ExceptionCheck() || offset < 0 || offset > length || count <= 0 || count > length - offset) return -1;
        std::array<jbyte, qfli::snapshot::kReadChunkBytes> bytes {};
        const auto requested = std::min(static_cast<std::size_t>(count), bytes.size());
        const auto received = qfli::snapshot::readAt(descriptor, bytes.data(), requested, fileOffset);
        if (received < 0) return -1;
        if (received > 0) env->SetByteArrayRegion(buffer, offset, static_cast<jsize>(received), bytes.data());
        return env->ExceptionCheck() ? -1 : static_cast<jint>(received);
    } catch (...) { return -1; }
}

extern "C" JNIEXPORT jboolean JNICALL QFLI_JNI(nativeClose)(JNIEnv*, jobject, jint descriptor) {
    return qfli::snapshot::closeOnce(descriptor) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jint JNICALL QFLI_JNI(nativeCreateDirectoryAtNoFollow)(
    JNIEnv* env, jobject, jint parent, jbyteArray name, jint mode) {
    try {
        const auto bytes = qfli::snapshot::copyBytes(env, name, qfli::snapshot::kMaxNameBytes);
        return bytes ? qfli::snapshot::createDirectoryAt(parent, *bytes, mode) : -1;
    } catch (...) { return -1; }
}

extern "C" JNIEXPORT jint JNICALL QFLI_JNI(nativeCreateRegularFileAtNoFollow)(
    JNIEnv* env, jobject, jint parent, jbyteArray name, jint mode) {
    try {
        const auto bytes = qfli::snapshot::copyBytes(env, name, qfli::snapshot::kMaxNameBytes);
        return bytes ? qfli::snapshot::createRegularFileAt(parent, *bytes, mode) : -1;
    } catch (...) { return -1; }
}

extern "C" JNIEXPORT jint JNICALL QFLI_JNI(nativePwrite)(
    JNIEnv* env, jobject, jint descriptor, jbyteArray buffer, jint offset, jint count, jlong fileOffset) {
    try {
        if (buffer == nullptr || env->ExceptionCheck()) return -1;
        const jsize length = env->GetArrayLength(buffer);
        if (env->ExceptionCheck() || offset < 0 || offset > length || count <= 0 ||
            count > length - offset || count > static_cast<jint>(qfli::snapshot::kReadChunkBytes)) return -1;
        std::array<jbyte, qfli::snapshot::kReadChunkBytes> bytes {};
        env->GetByteArrayRegion(buffer, offset, count, bytes.data());
        if (env->ExceptionCheck()) return -1;
        return static_cast<jint>(qfli::snapshot::writeAt(descriptor, bytes.data(), static_cast<std::size_t>(count), fileOffset));
    } catch (...) { return -1; }
}

extern "C" JNIEXPORT jboolean JNICALL QFLI_JNI(nativeFsync)(JNIEnv* env, jobject, jint descriptor) {
    if (env->ExceptionCheck()) return JNI_FALSE;
    return qfli::snapshot::syncDescriptor(descriptor) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jlongArray JNICALL QFLI_JNI(nativeSetModeAtNoFollow)(
    JNIEnv* env, jobject, jint parent, jbyteArray name, jlongArray expected, jint mode) {
    try {
        const auto bytes = qfli::snapshot::copyBytes(env, name, qfli::snapshot::kMaxNameBytes);
        const auto identity = qfli::snapshot::decodeExpectedStat(env, expected);
        if (!bytes || !identity) return nullptr;
        const auto after = qfli::snapshot::setModeAt(parent, *bytes, *identity, mode);
        return after ? qfli::snapshot::encodeStat(env, *after) : nullptr;
    } catch (...) { return nullptr; }
}

extern "C" JNIEXPORT jboolean JNICALL QFLI_JNI(nativeUnlinkAtNoFollow)(
    JNIEnv* env, jobject, jint parent, jbyteArray name, jlongArray expected, jboolean directory) {
    try {
        if (directory != JNI_TRUE && directory != JNI_FALSE) return JNI_FALSE;
        const auto bytes = qfli::snapshot::copyBytes(env, name, qfli::snapshot::kMaxNameBytes);
        const auto identity = qfli::snapshot::decodeExpectedStat(env, expected);
        return bytes && identity && qfli::snapshot::unlinkAt(parent, *bytes, *identity, directory == JNI_TRUE)
            ? JNI_TRUE : JNI_FALSE;
    } catch (...) { return JNI_FALSE; }
}
