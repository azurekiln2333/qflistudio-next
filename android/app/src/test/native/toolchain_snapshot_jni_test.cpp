// Hosted Linux/JDK test: execute the production syscalls and JNI marshalling, without Android mocks.
#include "../../main/cpp/toolchain_snapshot_jni.cpp"

#include <csignal>
#include <cstdlib>
#include <filesystem>
#include <sys/resource.h>
#include <iostream>
#include <stdexcept>

namespace {
namespace fs = std::filesystem;
using namespace qfli::snapshot;

void require(bool condition, const char* message) {
    if (!condition) throw std::runtime_error(message);
}

class Fixture {
public:
    Fixture() {
        const char* temporary = std::getenv("TEST_TMPDIR");
        require(temporary != nullptr && temporary[0] == '/', "TEST_TMPDIR must be an absolute hosted scratch directory");
        std::string pattern = std::string(temporary) + "/snapshot-native-XXXXXX";
        require(::mkdtemp(pattern.data()) != nullptr, "create fixture");
        root = pattern;
    }
    ~Fixture() {
        ::chmod((root + "/search-only").c_str(), 0700);
        std::error_code ignored;
        fs::remove_all(root, ignored);
    }
    std::string root;
};

void writeFile(const std::string& path, const std::string& contents) {
    OwnedFd file(::open(path.c_str(), O_WRONLY | O_CREAT | O_EXCL | O_CLOEXEC, 0600));
    require(file.get() >= 0, "create fixture file");
    std::size_t offset = 0;
    while (offset < contents.size()) {
        const auto count = ::write(file.get(), contents.data() + offset, contents.size() - offset);
        require(count > 0, "write fixture file");
        offset += static_cast<std::size_t>(count);
    }
}

int descriptorCount() {
    // A small fixed scan is sufficient for this dedicated test process and uses no /proc path.
    int count = 0;
    for (int fd = 0; fd < 4096; ++fd) if (::fcntl(fd, F_GETFD) >= 0) ++count;
    return count;
}

jbyteArray javaBytes(JNIEnv* env, const std::string& bytes) {
    auto result = env->NewByteArray(static_cast<jsize>(bytes.size()));
    require(result != nullptr && !env->ExceptionCheck(), "allocate JNI byte array");
    env->SetByteArrayRegion(result, 0, static_cast<jsize>(bytes.size()), reinterpret_cast<const jbyte*>(bytes.data()));
    require(!env->ExceptionCheck(), "write JNI byte array");
    return result;
}

void runConfinementCases(JNIEnv* env, Fixture& fixture) {
    const std::string ancestor = fixture.root + "/search-only";
    const std::string rootPath = ancestor + "/project";
    fs::create_directories(rootPath + "/nested");
    writeFile(rootPath + "/entry.txt", "abcdef");
    writeFile(fixture.root + "/outside.txt", "outside");
    require(::symlink((fixture.root + "/outside.txt").c_str(), (rootPath + "/file-link").c_str()) == 0, "create file symlink");
    require(::symlink(rootPath.c_str(), (fixture.root + "/root-link").c_str()) == 0, "create root symlink");
    require(::symlink((rootPath + "/nested").c_str(), (rootPath + "/dir-link").c_str()) == 0, "create directory symlink");
    require(::mkfifo((rootPath + "/fifo").c_str(), 0600) == 0, "create FIFO");
    require(::chmod(ancestor.c_str(), 0111) == 0, "make ancestor search-only");
    OwnedFd forbidden(::open(ancestor.c_str(), O_RDONLY | O_DIRECTORY | O_CLOEXEC));
    require(forbidden.get() < 0 && errno == EACCES, "search-only ancestor must not be readable by this non-root runner");

    auto rootBytes = javaBytes(env, rootPath);
    OwnedFd root(QFLI_JNI(nativeOpenAbsoluteDirectoryNoFollow)(env, nullptr, rootBytes));
    env->DeleteLocalRef(rootBytes);
    require(root.get() >= 0, "JNI absolute traversal through 0111 ancestor");
    require((::fcntl(root.get(), F_GETFL) & O_PATH) != 0, "directory is O_PATH");
    require((::fcntl(root.get(), F_GETFD) & FD_CLOEXEC) != 0, "directory is close-on-exec");
    require(openAbsoluteDirectory(fixture.root + "/root-link") < 0, "reject final absolute symlink");
    require(openAbsoluteDirectory(fixture.root + "/root-link/nested") < 0, "reject intermediate absolute symlink");
    for (const auto& path : std::vector<std::string>{
             "", "relative", "//", rootPath + "/", rootPath + "//nested", rootPath + "/../project",
             rootPath + "/./nested", rootPath + std::string("\0/ignored", 9),
             std::string(4096, '/'), rootPath + "/" + std::string(256, 'a')}) {
        require(openAbsoluteDirectory(path) < 0, "reject malformed absolute path");
    }
    OwnedFd slash(openAbsoluteDirectory("/"));
    require(slash.get() >= 0 && slash.get() != root.get(), "root path returns an independent descriptor");

    for (const auto& name : std::vector<std::string>{
             "", ".", "..", "nested/entry", std::string("entry.txt\0ignored", 17),
             std::string("\xc0\xaf", 2), std::string("\xed\xa0\x80", 3),
             std::string("\xf4\x90\x80\x80", 4), std::string(256, 'x')}) {
        auto bytes = javaBytes(env, name);
        require(QFLI_JNI(nativeOpenDirectoryAtNoFollow)(env, nullptr, root.get(), bytes) < 0, "reject malformed directory component");
        require(QFLI_JNI(nativeOpenRegularFileAtNoFollow)(env, nullptr, root.get(), bytes) < 0, "reject malformed file component");
        require(QFLI_JNI(nativeFstatAtNoFollow)(env, nullptr, root.get(), bytes) == nullptr, "reject malformed stat component");
        env->DeleteLocalRef(bytes);
    }
    require(openDirectoryAt(-1, "nested") < 0, "reject invalid parent");
    require(openDirectoryAt(root.get(), "dir-link") < 0, "reject directory symlink");
    require(openRegularFileAt(root.get(), "file-link") < 0, "reject file symlink");
    require(openRegularFileAt(root.get(), "nested") < 0, "reject directory as regular file");
    require(openRegularFileAt(root.get(), "fifo") < 0, "reject FIFO without blocking");
    struct stat metadata {};
    require(statAt(root.get(), "file-link", metadata) && S_ISLNK(metadata.st_mode), "fstatat reports the link itself");
    OwnedFd nested(openDirectoryAt(root.get(), "nested"));
    require(nested.get() >= 0 && nested.get() != root.get(), "child directory descriptor independently owned");

    auto entry = javaBytes(env, "entry.txt");
    OwnedFd file(QFLI_JNI(nativeOpenRegularFileAtNoFollow)(env, nullptr, root.get(), entry));
    require(file.get() >= 0, "open regular file");
    require((::fcntl(file.get(), F_GETFL) & O_NONBLOCK) != 0, "file remains nonblocking");
    require((::fcntl(file.get(), F_GETFD) & FD_CLOEXEC) != 0, "file is close-on-exec");
    require(statDescriptor(file.get(), metadata), "fstat file");
    auto rawStat = QFLI_JNI(nativeFstat)(env, nullptr, file.get());
    require(rawStat != nullptr && env->GetArrayLength(rawStat) == 11, "stat wire arity");
    std::array<jlong, 11> fields {};
    env->GetLongArrayRegion(rawStat, 0, 11, fields.data());
    require(!env->ExceptionCheck(), "read JNI stat");
    require(fields[0] == static_cast<jlong>(metadata.st_dev) && fields[1] == static_cast<jlong>(metadata.st_ino) &&
        fields[2] == static_cast<jlong>(metadata.st_mode) && fields[3] == static_cast<jlong>(metadata.st_nlink) &&
        fields[4] == static_cast<jlong>(metadata.st_uid) && fields[5] == static_cast<jlong>(metadata.st_gid) &&
        fields[6] == 6 && fields[7] == metadata.st_mtim.tv_sec && fields[8] == metadata.st_mtim.tv_nsec &&
        fields[9] == metadata.st_ctim.tv_sec && fields[10] == metadata.st_ctim.tv_nsec, "stat fields preserve order and values");
    auto atStat = QFLI_JNI(nativeFstatAtNoFollow)(env, nullptr, root.get(), entry);
    require(atStat != nullptr, "JNI descriptor-relative stat");
    env->DeleteLocalRef(atStat);
    env->DeleteLocalRef(rawStat);
    env->DeleteLocalRef(entry);

    auto buffer = javaBytes(env, "XXXXXXXX");
    require(QFLI_JNI(nativePread)(env, nullptr, file.get(), buffer, 2, 3, 1) == 3, "pread at explicit offset");
    std::array<jbyte, 8> bytes {};
    env->GetByteArrayRegion(buffer, 0, 8, bytes.data());
    require(!env->ExceptionCheck(), "read JNI output buffer");
    require(std::string(reinterpret_cast<const char*>(bytes.data()), bytes.size()) == "XXbcdXXX", "pread updates only its requested array range");
    require(::lseek(file.get(), 0, SEEK_CUR) == 0, "pread preserves fd offset");
    require(QFLI_JNI(nativePread)(env, nullptr, file.get(), buffer, 0, 8, 6) == 0, "zero only at EOF");
    require(QFLI_JNI(nativePread)(env, nullptr, file.get(), buffer, -1, 1, 0) == -1, "reject negative array offset");
    require(QFLI_JNI(nativePread)(env, nullptr, file.get(), buffer, 7, 2, 0) == -1, "reject array overrun");
    require(QFLI_JNI(nativePread)(env, nullptr, file.get(), buffer, 0, 0, 0) == -1, "reject empty read distinct from EOF");
    require(QFLI_JNI(nativePread)(env, nullptr, file.get(), buffer, 0, -1, 0) == -1, "reject negative count");
    require(QFLI_JNI(nativePread)(env, nullptr, file.get(), buffer, 0, 1, -1) == -1, "reject negative file offset");
    require(QFLI_JNI(nativePread)(env, nullptr, file.get(), buffer, 0, 1, std::numeric_limits<jlong>::max()) == -1, "reject overflowing file offset");
    require(QFLI_JNI(nativePread)(env, nullptr, root.get(), buffer, 0, 1, 0) == -1, "reject reading O_PATH fd");
    auto errorClass = env->FindClass("java/lang/IllegalStateException");
    require(errorClass != nullptr && !env->ExceptionCheck(), "find injected JNI exception class");
    require(env->ThrowNew(errorClass, "injected JNI failure") == 0, "inject pending JNI exception");
    require(QFLI_JNI(nativePread)(env, nullptr, file.get(), buffer, 0, 1, 0) == -1, "pending JNI failure prevents read");
    require(QFLI_JNI(nativeListDirectoryNamesNoFollow)(env, nullptr, root.get(), 4096, 255) == nullptr, "pending JNI failure prevents listing");
    require(env->ExceptionCheck(), "preserve pending Java exception");
    env->ExceptionClear();
    env->DeleteLocalRef(errorClass);
    env->DeleteLocalRef(buffer);

    const std::string largeContents(kReadChunkBytes + 1, 'z');
    writeFile(rootPath + "/large.bin", largeContents);
    OwnedFd largeFile(openRegularFileAt(root.get(), "large.bin"));
    auto largeBuffer = javaBytes(env, std::string(largeContents.size(), 'x'));
    require(QFLI_JNI(nativePread)(env, nullptr, largeFile.get(), largeBuffer, 0,
        static_cast<jint>(largeContents.size()), 0) == static_cast<jint>(kReadChunkBytes), "JNI scratch allocation bounds a large read");
    jbyte lastByte = 0;
    env->GetByteArrayRegion(largeBuffer, static_cast<jsize>(kReadChunkBytes), 1, &lastByte);
    require(!env->ExceptionCheck() && lastByte == 'x', "bounded read leaves unread array suffix unchanged");
    env->DeleteLocalRef(largeBuffer);

    require(::rename((rootPath + "/entry.txt").c_str(), (rootPath + "/previous.txt").c_str()) == 0, "replace the source name after opening");
    writeFile(rootPath + "/entry.txt", "replacement");
    struct stat replaced {};
    require(statDescriptor(file.get(), metadata) && statAt(root.get(), "entry.txt", replaced) &&
        metadata.st_ino != replaced.st_ino, "opened file stays pinned when its pathname is replaced");
    std::array<char, 6> pinnedBytes {};
    require(readAt(file.get(), pinnedBytes.data(), pinnedBytes.size(), 0) == 6 &&
        std::string(pinnedBytes.data(), pinnedBytes.size()) == "abcdef", "descriptor reads its original file after rename");

    const std::string listingPath = rootPath + "/listing";
    fs::create_directory(listingPath);
    const std::string rawName("raw-\xff", 5);
    writeFile(listingPath + "/" + rawName, "");
    writeFile(listingPath + "/visible", "");
    writeFile(listingPath + "/.hidden", "");
    OwnedFd listing(openDirectoryAt(root.get(), "listing"));
    auto names = listDirectory(listing.get(), 3, 255);
    require(names && names->size() == 3 && std::find(names->begin(), names->end(), rawName) != names->end(), "listing retains raw names and hidden entries");
    require(!listDirectory(listing.get(), 2, 255), "entry overflow returns no partial names");
    require(!listDirectory(listing.get(), 3, 3), "name overflow returns no partial names");
    require(!listDirectory(listing.get(), -1, 255) && !listDirectory(listing.get(), 4097, 255), "entry limits bounded before allocation");
    require(!listDirectory(listing.get(), 3, 0) && !listDirectory(listing.get(), 3, 256), "name limits bounded before allocation");
    const auto emptyNames = listDirectory(nested.get(), 0, 255);
    require(emptyNames && emptyNames->empty(), "zero-entry limit accepts an empty directory");
    auto javaNames = QFLI_JNI(nativeListDirectoryNamesNoFollow)(env, nullptr, listing.get(), 3, 255);
    require(javaNames != nullptr && env->GetArrayLength(javaNames) == 3, "JNI returns the complete raw name array");
    bool sawRaw = false;
    for (jsize index = 0; index < 3; ++index) {
        auto name = static_cast<jbyteArray>(env->GetObjectArrayElement(javaNames, index));
        require(name != nullptr && !env->ExceptionCheck(), "read JNI name element");
        const auto decoded = copyBytes(env, name, 255);
        sawRaw = sawRaw || (decoded && *decoded == rawName);
        env->DeleteLocalRef(name);
    }
    require(sawRaw, "JNI preserves malformed UTF-8 bytes for source-layer rejection");
    env->DeleteLocalRef(javaNames);
    require(QFLI_JNI(nativeListDirectoryNamesNoFollow)(env, nullptr, listing.get(), 2, 255) == nullptr, "JNI listing overflow stays all-or-null");
    OwnedFd readable(::open(listingPath.c_str(), O_RDONLY | O_DIRECTORY | O_CLOEXEC));
    require(readable.get() >= 0 && ::lseek(readable.get(), 0, SEEK_CUR) == 0, "readable input starts unconsumed");
    require(listDirectory(readable.get(), 3, 255).has_value(), "list a caller-owned readable descriptor");
    require(::lseek(readable.get(), 0, SEEK_CUR) == 0, "listing never consumes caller directory offset");
    const int before = descriptorCount();
    for (int repeat = 0; repeat < 100; ++repeat) {
        require(!listDirectory(listing.get(), 2, 255), "bounded listing error");
        require(openRegularFileAt(root.get(), "fifo") < 0, "repeated non-regular rejection");
        require(openAbsoluteDirectory(rootPath + "/dir-link") < 0, "repeated traversal rejection");
    }
    require(descriptorCount() == before, "error paths close native temporary descriptors");
    require(statDescriptor(root.get(), metadata) && statDescriptor(listing.get(), metadata), "input descriptors remain open");

    // Once the fd is closed, return the error from a second close; never retry or consume another fd.
    const int closed = file.release();
    require(QFLI_JNI(nativeClose)(env, nullptr, closed) == JNI_TRUE, "close owned file once");
    require(QFLI_JNI(nativeClose)(env, nullptr, closed) == JNI_FALSE, "closed descriptor reports failure");
    require(QFLI_JNI(nativeClose)(env, nullptr, -1) == JNI_FALSE, "negative descriptor reports failure");
    require(QFLI_JNI(nativeFstat)(env, nullptr, closed) == nullptr, "closed descriptor cannot be inspected");
    require(!env->ExceptionCheck(), "JNI tests leave no exception pending");
}
jlongArray changedIdentity(JNIEnv* env, jlongArray original, jsize index, jlong value) {
    std::array<jlong, 11> fields {};
    env->GetLongArrayRegion(original, 0, 11, fields.data());
    require(!env->ExceptionCheck(), "read expected mutation identity");
    fields[static_cast<std::size_t>(index)] = value;
    auto changed = env->NewLongArray(11);
    require(changed != nullptr && !env->ExceptionCheck(), "allocate changed mutation identity");
    env->SetLongArrayRegion(changed, 0, 11, fields.data());
    require(!env->ExceptionCheck(), "write changed mutation identity");
    return changed;
}

void runMutationCreationAndIoCases(JNIEnv* env, Fixture& fixture) {
    OwnedFd base(openAbsoluteDirectory(fixture.root));
    require(base.get() >= 0, "open private mutation base");
    auto directoryName = javaBytes(env, "mutation");
    OwnedFd directory(QFLI_JNI(nativeCreateDirectoryAtNoFollow)(env, nullptr, base.get(), directoryName, 0700));
    require(directory.get() >= 0 && directory.get() != base.get(), "exclusive directory transfers an independent fd");
    const int directoryFlags = ::fcntl(directory.get(), F_GETFL);
    require((directoryFlags & O_PATH) == 0 && (directoryFlags & O_ACCMODE) == O_RDONLY &&
        (::fcntl(directory.get(), F_GETFD) & FD_CLOEXEC) != 0, "created directory is readable and close-on-exec");
    struct stat metadata {};
    require(statDescriptor(directory.get(), metadata) && (metadata.st_mode & 07777) == 0700, "created directory mode is exactly 0700");
    require(QFLI_JNI(nativeCreateDirectoryAtNoFollow)(env, nullptr, base.get(), directoryName, 0700) < 0,
        "exclusive directory creation never adopts an existing directory");
    require(QFLI_JNI(nativeCreateRegularFileAtNoFollow)(env, nullptr, base.get(), directoryName, 0600) < 0,
        "exclusive file creation never adopts an existing directory");
    env->DeleteLocalRef(directoryName);

    auto fileName = javaBytes(env, "data.bin");
    OwnedFd file(QFLI_JNI(nativeCreateRegularFileAtNoFollow)(env, nullptr, directory.get(), fileName, 0600));
    require(file.get() >= 0 && file.get() != directory.get(), "exclusive regular file transfers an independent fd");
    require((::fcntl(file.get(), F_GETFL) & O_ACCMODE) == O_WRONLY &&
        (::fcntl(file.get(), F_GETFD) & FD_CLOEXEC) != 0, "created file is writable and close-on-exec");
    require(statDescriptor(file.get(), metadata) && S_ISREG(metadata.st_mode) &&
        (metadata.st_mode & 07777) == 0600 && metadata.st_size == 0, "created file starts empty with mode 0600");
    require(QFLI_JNI(nativeCreateRegularFileAtNoFollow)(env, nullptr, directory.get(), fileName, 0600) < 0,
        "exclusive file creation never truncates an existing file");
    require(QFLI_JNI(nativeCreateDirectoryAtNoFollow)(env, nullptr, directory.get(), fileName, 0700) < 0,
        "exclusive directory creation never adopts an existing file");
    env->DeleteLocalRef(fileName);

    auto bytes = javaBytes(env, "XXabcdefYY");
    require(QFLI_JNI(nativePwrite)(env, nullptr, file.get(), bytes, 2, 6, 0) == 6, "pwrite copies the requested JNI array range");
    require(QFLI_JNI(nativePwrite)(env, nullptr, file.get(), bytes, 0, 2, 2) == 2, "pwrite honors an explicit file offset");
    require(::lseek(file.get(), 0, SEEK_CUR) == 0, "pwrite leaves the caller's file position unchanged");
    const auto unchanged = copyBytes(env, bytes, 10);
    require(unchanged && *unchanged == "XXabcdefYY", "pwrite never mutates the input array");
    require(QFLI_JNI(nativeFsync)(env, nullptr, file.get()) == JNI_TRUE, "fsync writable regular file");
    require(QFLI_JNI(nativeFsync)(env, nullptr, directory.get()) == JNI_TRUE, "fsync created readable directory");
    require(QFLI_JNI(nativeFsync)(env, nullptr, base.get()) == JNI_FALSE, "fsync O_PATH fd fails without reopening a path");
    require(QFLI_JNI(nativeFsync)(env, nullptr, -1) == JNI_FALSE, "fsync invalid fd fails");
    OwnedFd reader(openRegularFileAt(directory.get(), "data.bin"));
    std::array<char, 6> actual {};
    require(reader.get() >= 0 && readAt(reader.get(), actual.data(), actual.size(), 0) == 6 &&
        std::string(actual.data(), actual.size()) == "abXXef", "actual file bytes match explicit pwrite operations");
    require(QFLI_JNI(nativePwrite)(env, nullptr, reader.get(), bytes, 0, 1, 0) == -1, "reject pwrite to a read-only fd");
    OwnedFd append(::openat(directory.get(), "data.bin", O_WRONLY | O_APPEND | O_NOFOLLOW | O_CLOEXEC));
    require(append.get() >= 0 && QFLI_JNI(nativePwrite)(env, nullptr, append.get(), bytes, 0, 1, 0) == -1,
        "reject Linux O_APPEND offset override");
    for (const auto& invalid : std::vector<std::array<jlong, 3>>{
             {-1, 1, 0}, {9, 2, 0}, {0, 0, 0}, {0, -1, 0}, {0, 1, -1},
             {0, 1, std::numeric_limits<jlong>::max()}}) {
        require(QFLI_JNI(nativePwrite)(env, nullptr, file.get(), bytes,
            static_cast<jint>(invalid[0]), static_cast<jint>(invalid[1]), invalid[2]) == -1, "reject invalid pwrite bounds");
    }
    require(QFLI_JNI(nativePwrite)(env, nullptr, file.get(), nullptr, 0, 1, 0) == -1, "reject null pwrite array");
    require(QFLI_JNI(nativePwrite)(env, nullptr, directory.get(), bytes, 0, 1, 0) == -1, "reject pwrite to directory");
    require(QFLI_JNI(nativePwrite)(env, nullptr, -1, bytes, 0, 1, 0) == -1, "reject pwrite invalid fd");
    auto large = javaBytes(env, std::string(kReadChunkBytes + 1, 'z'));
    require(QFLI_JNI(nativePwrite)(env, nullptr, file.get(), large, 0, static_cast<jint>(kReadChunkBytes + 1), 0) == -1,
        "write above 16 KiB fails instead of silently truncating");
    require(QFLI_JNI(nativePwrite)(env, nullptr, file.get(), large, 0, static_cast<jint>(kReadChunkBytes), 0) ==
        static_cast<jint>(kReadChunkBytes), "exact 16 KiB write is accepted");
    env->DeleteLocalRef(large);
    env->DeleteLocalRef(bytes);

    const std::string directoryPath = fixture.root + "/mutation";
    require(::symlink((fixture.root + "/outside.txt").c_str(), (directoryPath + "/existing-link").c_str()) == 0,
        "create existing symlink for exclusive-create negatives");
    require(::mkfifo((directoryPath + "/existing-fifo").c_str(), 0600) == 0, "create existing FIFO");
    for (const auto& name : std::vector<std::string>{"existing-link", "existing-fifo"}) {
        auto raw = javaBytes(env, name);
        require(QFLI_JNI(nativeCreateDirectoryAtNoFollow)(env, nullptr, directory.get(), raw, 0700) < 0 &&
            QFLI_JNI(nativeCreateRegularFileAtNoFollow)(env, nullptr, directory.get(), raw, 0600) < 0,
            "exclusive creation rejects existing links and special files without following or blocking");
        env->DeleteLocalRef(raw);
    }
    for (const auto& name : std::vector<std::string>{"", ".", "..", "nested/escape", std::string("x\0y", 3),
             std::string("\xc0\xaf", 2), std::string("\xed\xa0\x80", 3), std::string(256, 'x')}) {
        auto raw = javaBytes(env, name);
        require(QFLI_JNI(nativeCreateDirectoryAtNoFollow)(env, nullptr, directory.get(), raw, 0700) < 0 &&
            QFLI_JNI(nativeCreateRegularFileAtNoFollow)(env, nullptr, directory.get(), raw, 0600) < 0,
            "mutations reject malformed raw components");
        env->DeleteLocalRef(raw);
    }
    auto unused = javaBytes(env, "must-not-exist");
    for (const int mode : {0, 0400, 0500, 0644, 0755, 04700, -1}) {
        require(QFLI_JNI(nativeCreateDirectoryAtNoFollow)(env, nullptr, directory.get(), unused, mode) < 0 &&
            QFLI_JNI(nativeCreateRegularFileAtNoFollow)(env, nullptr, directory.get(), unused, mode) < 0,
            "creation accepts only its exact private mode");
    }
    require(createDirectoryAt(directory.get(), "must-not-exist", 0600) < 0 &&
        createRegularFileAt(directory.get(), "must-not-exist", 0700) < 0, "creation modes cannot be exchanged");
    require(!statAt(directory.get(), "must-not-exist", metadata), "invalid mode attempts created no name");
    require(createDirectoryAt(file.get(), "child", 0700) < 0 && createRegularFileAt(file.get(), "child", 0600) < 0,
        "non-directory parent rejected");
    require(createDirectoryAt(-1, "child", 0700) < 0 && createRegularFileAt(-1, "child", 0600) < 0, "invalid parent rejected");
    OwnedFd foreignParent(openAbsoluteDirectory("/"));
    require(foreignParent.get() >= 0 && createDirectoryAt(foreignParent.get(), "qfli-not-created", 0700) < 0 &&
        createRegularFileAt(foreignParent.get(), "qfli-not-created", 0600) < 0, "foreign-owner parent rejected before mutation");
    require(::fchmod(directory.get(), 0770) == 0, "make owned parent unsafe");
    require(createDirectoryAt(directory.get(), "must-not-exist", 0700) < 0 &&
        createRegularFileAt(directory.get(), "must-not-exist", 0600) < 0, "group-writable parent rejected");
    require(::fchmod(directory.get(), 0500) == 0, "make parent read-only");
    require(createDirectoryAt(directory.get(), "must-not-exist", 0700) < 0 &&
        createRegularFileAt(directory.get(), "must-not-exist", 0600) < 0, "actual EACCES never becomes an adopted name");
    require(::fchmod(directory.get(), 0700) == 0, "restore parent mode");
    const mode_t originalMask = ::umask(0777);
    const int before = descriptorCount();
    const int maskedDirectory = createDirectoryAt(directory.get(), "masked-directory", 0700);
    const int maskedFile = createRegularFileAt(directory.get(), "masked-file", 0600);
    ::umask(originalMask);
    require(maskedDirectory < 0 && maskedFile < 0, "umask-reduced mode cannot be reported as the requested mode");
    require(!statAt(directory.get(), "masked-directory", metadata) && !statAt(directory.get(), "masked-file", metadata),
        "identity-fenced rollback removes failed creations");
    require(descriptorCount() == before, "failed creation rollback transfers no fd and leaks no temporary fd");
    env->DeleteLocalRef(unused);
    require(!env->ExceptionCheck(), "creation and I/O cases leave no pending JNI exception");
}

void runMutationIdentityCases(JNIEnv* env, Fixture& fixture) {
    OwnedFd base(openAbsoluteDirectory(fixture.root));
    OwnedFd directory(createDirectoryAt(base.get(), "mutation-identity", 0700));
    OwnedFd file(createRegularFileAt(directory.get(), "data.bin", 0600));
    require(directory.get() >= 0 && file.get() >= 0 && writeAt(file.get(), "contents", 8, 0) == 8, "create identity fixture");
    auto name = javaBytes(env, "data.bin");
    auto identity = QFLI_JNI(nativeFstat)(env, nullptr, file.get());
    const auto fields = decodeExpectedStat(env, identity);
    require(fields.has_value(), "decode actual identity");
    for (const auto& change : std::vector<std::pair<jsize, jlong>>{
             {0, (*fields)[0] + 1}, {1, (*fields)[1] + 1}, {2, S_IFDIR | 0700},
             {2, (*fields)[2] ^ static_cast<jlong>(S_IWUSR)}, {4, (*fields)[4] + 1},
             {2, 0x10000}, {3, 0}, {4, -1}, {5, -1}, {6, -1}, {8, 1000000000}, {10, -1}}) {
        auto wrong = changedIdentity(env, identity, change.first, change.second);
        require(QFLI_JNI(nativeSetModeAtNoFollow)(env, nullptr, directory.get(), name, wrong, 0400) == nullptr,
            "chmod rejects wrong identity or malformed stat");
        require(QFLI_JNI(nativeUnlinkAtNoFollow)(env, nullptr, directory.get(), name, wrong, JNI_FALSE) == JNI_FALSE,
            "unlink rejects wrong identity or malformed stat");
        env->DeleteLocalRef(wrong);
    }
    for (const jsize length : {0, 10, 12}) {
        auto malformed = env->NewLongArray(length);
        require(malformed != nullptr && !env->ExceptionCheck(), "allocate malformed stat array");
        require(QFLI_JNI(nativeSetModeAtNoFollow)(env, nullptr, directory.get(), name, malformed, 0400) == nullptr &&
            QFLI_JNI(nativeUnlinkAtNoFollow)(env, nullptr, directory.get(), name, malformed, JNI_FALSE) == JNI_FALSE,
            "mutation stat wire arity is exact");
        env->DeleteLocalRef(malformed);
    }
    require(QFLI_JNI(nativeSetModeAtNoFollow)(env, nullptr, directory.get(), name, nullptr, 0400) == nullptr &&
        QFLI_JNI(nativeUnlinkAtNoFollow)(env, nullptr, directory.get(), name, nullptr, JNI_FALSE) == JNI_FALSE,
        "null expected stat refuses mutation");
    for (const int mode : {0, 0500, 0700, 0644, 0755, 04700, -1}) {
        require(QFLI_JNI(nativeSetModeAtNoFollow)(env, nullptr, directory.get(), name, identity, mode) == nullptr,
            "file chmod never grants executable or public modes");
    }
    require(QFLI_JNI(nativeUnlinkAtNoFollow)(env, nullptr, directory.get(), name, identity, JNI_TRUE) == JNI_FALSE,
        "file cannot be removed using directory flag");
    struct stat metadata {};
    require(statDescriptor(file.get(), metadata) && (metadata.st_mode & 07777) == 0600 && metadata.st_size == 8,
        "rejected mutations leave original mode and size");
    auto sealed = QFLI_JNI(nativeSetModeAtNoFollow)(env, nullptr, directory.get(), name, identity, 0400);
    require(sealed != nullptr, "seal file through checked JNI");
    const auto sealedFields = decodeExpectedStat(env, sealed);
    require(sealedFields && ((*sealedFields)[2] & 07777) == 0400 && (*sealedFields)[0] == (*fields)[0] &&
        (*sealedFields)[1] == (*fields)[1] && (*sealedFields)[3] == (*fields)[3] &&
        (*sealedFields)[4] == (*fields)[4] && (*sealedFields)[5] == (*fields)[5] && (*sealedFields)[6] == 8 &&
        (*sealedFields)[7] == (*fields)[7] && (*sealedFields)[8] == (*fields)[8],
        "chmod returns actual post-stat in frozen field order and preserves content identity");
    auto restored = QFLI_JNI(nativeSetModeAtNoFollow)(env, nullptr, directory.get(), name, sealed, 0600);
    require(restored != nullptr, "restore owned file writable mode");
    env->DeleteLocalRef(restored);
    env->DeleteLocalRef(sealed);
    require(::fchmod(file.get(), 0) == 0, "make name unreadable for chmod open failure");
    auto unreadableIdentity = QFLI_JNI(nativeFstat)(env, nullptr, file.get());
    require(unreadableIdentity != nullptr, "capture unreadable mode before the chmod-open failure");
    require(QFLI_JNI(nativeSetModeAtNoFollow)(env, nullptr, directory.get(), name, unreadableIdentity, 0400) == nullptr &&
        statDescriptor(file.get(), metadata) && (metadata.st_mode & 07777) == 0, "failed chmod-open leaves mode untouched");
    env->DeleteLocalRef(unreadableIdentity);
    require(::fchmod(file.get(), 0600) == 0, "restore fixture read permission");

    const std::string directoryPath = fixture.root + "/mutation-identity";
    require(::symlink((directoryPath + "/data.bin").c_str(), (directoryPath + "/link").c_str()) == 0, "create mutation symlink");
    require(::mkfifo((directoryPath + "/fifo").c_str(), 0600) == 0, "create mutation FIFO");
    for (const auto& target : std::vector<std::string>{"link", "fifo", "missing", "../outside.txt", std::string("x\0y", 3)}) {
        auto raw = javaBytes(env, target);
        require(QFLI_JNI(nativeSetModeAtNoFollow)(env, nullptr, directory.get(), raw, identity, 0400) == nullptr &&
            QFLI_JNI(nativeUnlinkAtNoFollow)(env, nullptr, directory.get(), raw, identity, JNI_FALSE) == JNI_FALSE,
            "chmod/unlink never follow a link, mutate a special node or traverse a component");
        env->DeleteLocalRef(raw);
    }
    require(::renameat(directory.get(), "data.bin", directory.get(), "original.bin") == 0, "retain original name under another binding");
    OwnedFd replacement(createRegularFileAt(directory.get(), "data.bin", 0600));
    require(replacement.get() >= 0, "replace file name with another actual inode");
    require(QFLI_JNI(nativeSetModeAtNoFollow)(env, nullptr, directory.get(), name, identity, 0400) == nullptr &&
        QFLI_JNI(nativeUnlinkAtNoFollow)(env, nullptr, directory.get(), name, identity, JNI_FALSE) == JNI_FALSE,
        "stale expected identity cannot chmod or unlink replacement");
    require(statDescriptor(replacement.get(), metadata) && (metadata.st_mode & 07777) == 0600,
        "replacement survives rejected mutations unchanged");
    auto replacementIdentity = QFLI_JNI(nativeFstat)(env, nullptr, replacement.get());
    require(replacementIdentity != nullptr && QFLI_JNI(nativeUnlinkAtNoFollow)(env, nullptr, directory.get(), name,
        replacementIdentity, static_cast<jboolean>(2)) == JNI_FALSE, "invalid JNI boolean cannot select unlink flags");
    require(QFLI_JNI(nativeUnlinkAtNoFollow)(env, nullptr, directory.get(), name, replacementIdentity, JNI_FALSE) == JNI_TRUE,
        "unlink removes only matching current regular name");
    require(!statAt(directory.get(), "data.bin", metadata) && statDescriptor(replacement.get(), metadata) && metadata.st_nlink == 0,
        "unlink preserves caller fd ownership after removing name");
    require(QFLI_JNI(nativeUnlinkAtNoFollow)(env, nullptr, directory.get(), name, replacementIdentity, JNI_FALSE) == JNI_FALSE,
        "repeated unlink fails with no name removed");
    env->DeleteLocalRef(replacementIdentity);

    OwnedFd child(createDirectoryAt(directory.get(), "child", 0700));
    auto childName = javaBytes(env, "child");
    auto childIdentity = QFLI_JNI(nativeFstat)(env, nullptr, child.get());
    require(child.get() >= 0 && childIdentity != nullptr, "create owned cleanup directory");
    require(QFLI_JNI(nativeSetModeAtNoFollow)(env, nullptr, directory.get(), childName, childIdentity, 0600) == nullptr,
        "directory chmod rejects file mode");
    OwnedFd content(createRegularFileAt(child.get(), "keep", 0600));
    require(content.get() >= 0, "create file before sealing child directory");
    env->DeleteLocalRef(childIdentity);
    childIdentity = QFLI_JNI(nativeFstat)(env, nullptr, child.get());
    require(childIdentity != nullptr, "capture directory metadata after adding its child");
    auto childSealed = QFLI_JNI(nativeSetModeAtNoFollow)(env, nullptr, directory.get(), childName, childIdentity, 0500);
    const auto childIdentityFields = decodeExpectedStat(env, childIdentity);
    const auto childSealedFields = decodeExpectedStat(env, childSealed);
    require(childIdentityFields && childSealedFields && ((*childSealedFields)[2] & 07777) == 0500 &&
        (*childSealedFields)[0] == (*childIdentityFields)[0] && (*childSealedFields)[1] == (*childIdentityFields)[1] &&
        (*childSealedFields)[3] == (*childIdentityFields)[3] && (*childSealedFields)[4] == (*childIdentityFields)[4] &&
        (*childSealedFields)[5] == (*childIdentityFields)[5] && (*childSealedFields)[6] == (*childIdentityFields)[6] &&
        (*childSealedFields)[7] == (*childIdentityFields)[7] && (*childSealedFields)[8] == (*childIdentityFields)[8],
        "seal directory to owner read and execute only while preserving its identity and content metadata");
    OwnedFd reopenedReadable(::openat(directory.get(), "child", O_RDONLY | O_DIRECTORY | O_NOFOLLOW | O_CLOEXEC));
    require(reopenedReadable.get() >= 0, "owner can reopen a 0500 directory for reading");
    const auto readableNames = listDirectory(reopenedReadable.get(), 1, 255);
    require(readableNames && readableNames->size() == 1 && readableNames->front() == "keep",
        "owner can list a reopened 0500 directory without a new API");
    OwnedFd reopenedPath(openDirectoryAt(directory.get(), "child"));
    require(reopenedPath.get() >= 0, "owner can reopen a 0500 directory by descriptor without following links");
    auto javaNames = QFLI_JNI(nativeListDirectoryNamesNoFollow)(env, nullptr, reopenedPath.get(), 1, 255);
    require(javaNames != nullptr && env->GetArrayLength(javaNames) == 1,
        "existing JNI read-list method opens and lists a 0500 O_PATH directory");
    auto onlyName = static_cast<jbyteArray>(env->GetObjectArrayElement(javaNames, 0));
    const auto decodedName = copyBytes(env, onlyName, 255);
    require(decodedName && *decodedName == "keep", "0500 JNI listing returns the complete raw child name");
    env->DeleteLocalRef(onlyName);
    env->DeleteLocalRef(javaNames);
    auto childRestored = QFLI_JNI(nativeSetModeAtNoFollow)(env, nullptr, directory.get(), childName, childSealed, 0700);
    require(childRestored != nullptr, "restore directory mode 0700");
    env->DeleteLocalRef(childRestored);
    env->DeleteLocalRef(childSealed);
    require(QFLI_JNI(nativeUnlinkAtNoFollow)(env, nullptr, directory.get(), childName,
        childIdentity, JNI_TRUE) == JNI_FALSE && statAt(child.get(), "keep", metadata),
        "nonempty directory unlink fails without recursive deletion");
    auto contentIdentity = QFLI_JNI(nativeFstat)(env, nullptr, content.get());
    auto contentName = javaBytes(env, "keep");
    require(contentIdentity != nullptr && QFLI_JNI(nativeUnlinkAtNoFollow)(env, nullptr, child.get(), contentName,
        contentIdentity, JNI_FALSE) == JNI_TRUE, "remove matching child first");
    require(QFLI_JNI(nativeUnlinkAtNoFollow)(env, nullptr, directory.get(), childName, childIdentity, JNI_FALSE) == JNI_FALSE,
        "directory cannot be removed with file flags");
    require(QFLI_JNI(nativeUnlinkAtNoFollow)(env, nullptr, directory.get(), childName, childIdentity, JNI_TRUE) == JNI_TRUE,
        "remove matching empty directory with AT_REMOVEDIR");
    env->DeleteLocalRef(contentName);
    env->DeleteLocalRef(contentIdentity);
    env->DeleteLocalRef(childIdentity);
    env->DeleteLocalRef(childName);

    auto originalName = javaBytes(env, "original.bin");
    auto errorClass = env->FindClass("java/lang/IllegalStateException");
    require(errorClass != nullptr && !env->ExceptionCheck(), "find mutation JNI exception class");
    require(env->ThrowNew(errorClass, "injected JNI failure") == 0, "inject mutation JNI pending exception");
    require(QFLI_JNI(nativeCreateDirectoryAtNoFollow)(env, nullptr, directory.get(), originalName, 0700) < 0 &&
        QFLI_JNI(nativeCreateRegularFileAtNoFollow)(env, nullptr, directory.get(), originalName, 0600) < 0 &&
        QFLI_JNI(nativeSetModeAtNoFollow)(env, nullptr, directory.get(), originalName, identity, 0400) == nullptr &&
        QFLI_JNI(nativeUnlinkAtNoFollow)(env, nullptr, directory.get(), originalName, identity, JNI_FALSE) == JNI_FALSE &&
        QFLI_JNI(nativePwrite)(env, nullptr, file.get(), name, 0, 1, 0) == -1 &&
        QFLI_JNI(nativeFsync)(env, nullptr, file.get()) == JNI_FALSE, "pending JNI exception prevents every mutation");
    require(env->ExceptionCheck(), "mutation methods preserve pending exception");
    env->ExceptionClear();
    env->DeleteLocalRef(errorClass);
    const int before = descriptorCount();
    for (int repeat = 0; repeat < 100; ++repeat) {
        auto currentIdentity = QFLI_JNI(nativeFstat)(env, nullptr, file.get());
        require(currentIdentity != nullptr, "capture the current mode before repeated chmod");
        auto repeated = QFLI_JNI(nativeSetModeAtNoFollow)(env, nullptr, directory.get(), originalName, currentIdentity, 0400);
        env->DeleteLocalRef(currentIdentity);
        require(repeated != nullptr, "repeat fenced file chmod");
        env->DeleteLocalRef(repeated);
        require(createRegularFileAt(directory.get(), "original.bin", 0600) < 0, "repeat exclusive-create failure");
        require(QFLI_JNI(nativeUnlinkAtNoFollow)(env, nullptr, directory.get(), name, identity, JNI_FALSE) == JNI_FALSE,
            "repeat stale-name cleanup failure");
    }
    require(descriptorCount() == before && statDescriptor(file.get(), metadata) && statDescriptor(directory.get(), metadata),
        "success and failure paths close temporary fds without consuming caller fds");
    env->DeleteLocalRef(originalName);
    env->DeleteLocalRef(identity);
    env->DeleteLocalRef(name);
    require(!env->ExceptionCheck(), "identity cases leave no pending JNI exception");
}

void runMutationPartialWriteCases(JNIEnv* env, Fixture& fixture) {
    OwnedFd base(openAbsoluteDirectory(fixture.root));
    OwnedFd file(createRegularFileAt(base.get(), "partial-write", 0600));
    require(file.get() >= 0, "create partial-write fixture");
    struct rlimit previousLimit {};
    require(::getrlimit(RLIMIT_FSIZE, &previousLimit) == 0, "read file-size limit");
    struct sigaction previousSignal {}, ignored {};
    ignored.sa_handler = SIG_IGN;
    require(::sigemptyset(&ignored.sa_mask) == 0 && ::sigaction(SIGXFSZ, &ignored, &previousSignal) == 0,
        "temporarily ignore file-size signal");
    struct rlimit bounded = previousLimit;
    bounded.rlim_cur = 3;
    const bool limited = ::setrlimit(RLIMIT_FSIZE, &bounded) == 0;
    auto bytes = javaBytes(env, "abcdef");
    const int partial = limited ? QFLI_JNI(nativePwrite)(env, nullptr, file.get(), bytes, 0, 6, 0) : -1;
    const int refused = limited ? QFLI_JNI(nativePwrite)(env, nullptr, file.get(), bytes, 3, 3, 3) : 0;
    const bool limitRestored = ::setrlimit(RLIMIT_FSIZE, &previousLimit) == 0;
    const bool signalRestored = ::sigaction(SIGXFSZ, &previousSignal, nullptr) == 0;
    env->DeleteLocalRef(bytes);
    require(limited && limitRestored && signalRestored, "restore hosted limit and signal state");
    require(partial == 3 && refused == -1, "real RLIMIT_FSIZE produces positive partial progress then EFBIG failure");
    struct stat metadata {};
    require(statDescriptor(file.get(), metadata) && metadata.st_size == 3, "partial-write bytes are not overstated");
}
} // namespace

int main() {
    JavaVM* vm = nullptr;
    try {
        require(::getuid() != 0 && ::geteuid() != 0,
            "descriptor and 0500 permission tests must run as a non-root hosted user");
        JavaVMOption option {};
        option.optionString = const_cast<char*>("-Xcheck:jni");
        JavaVMInitArgs arguments {};
        arguments.version = JNI_VERSION_1_6;
        arguments.nOptions = 1;
        arguments.options = &option;
        JNIEnv* env = nullptr;
        require(JNI_CreateJavaVM(&vm, reinterpret_cast<void**>(&env), &arguments) == JNI_OK, "start checked JNI host");
        {
            Fixture fixture;
            runConfinementCases(env, fixture);
            const int before = descriptorCount();
            runMutationCreationAndIoCases(env, fixture);
            runMutationIdentityCases(env, fixture);
            runMutationPartialWriteCases(env, fixture);
            require(descriptorCount() == before, "mutation cases release all owned native fds");
        }
        require(vm->DestroyJavaVM() == JNI_OK, "close checked JNI host");
        std::cout << "snapshot_native_confinement_and_jni=pass\n";
        std::cout << "snapshot_native_mutation_and_cleanup=pass\n";
        return 0;
    } catch (const std::exception& error) {
        std::cerr << "snapshot_native_failure=" << error.what() << '\n';
        if (vm != nullptr) vm->DestroyJavaVM();
        return 1;
    }
}
