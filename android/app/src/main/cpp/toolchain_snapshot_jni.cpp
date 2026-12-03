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
