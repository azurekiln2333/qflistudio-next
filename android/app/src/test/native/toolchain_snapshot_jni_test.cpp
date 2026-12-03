// Hosted Linux/JDK test: execute the production syscalls and JNI marshalling, without Android mocks.
#include "../../main/cpp/toolchain_snapshot_jni.cpp"

#include <cstdlib>
#include <filesystem>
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
} // namespace

int main() {
    JavaVM* vm = nullptr;
    try {
        require(::getuid() != 0, "confinement tests must run as a non-root hosted user");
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
        }
        require(vm->DestroyJavaVM() == JNI_OK, "close checked JNI host");
        std::cout << "snapshot_native_confinement_and_jni=pass\n";
        return 0;
    } catch (const std::exception& error) {
        std::cerr << "snapshot_native_failure=" << error.what() << '\n';
        if (vm != nullptr) vm->DestroyJavaVM();
        return 1;
    }
}
