package com.azurekiln.qflistudio.toolchain

import java.io.File
import java.io.IOException
import java.util.Collections

/** Package identity only, with detached immutable lists; not an available-toolchain claim. */
internal class ToolchainPackageSnapshot(
    val packageName: String,
    val longVersionCode: Long,
    val lastUpdateTime: Long,
    /** SHA-256 digests for the installed APK's current signers, in sorted order. */
    currentSignerSha256: List<String>,
    val sourceDir: String,
    splitSourceDirs: List<String>,
    val abi: String,
    /** Canonical path returned by the installed package's ApplicationInfo. */
    val nativeLibraryDir: String,
    /** SHA-256 of the bounded, raw installed assets/qfli-toolchain/manifest.json bytes. */
    val toolchainManifestSha256: String,
) {
    val currentSignerSha256: List<String> = Collections.unmodifiableList(currentSignerSha256.toList())
    val splitSourceDirs: List<String> = Collections.unmodifiableList(splitSourceDirs.toList())

    override fun equals(other: Any?): Boolean =
        other is ToolchainPackageSnapshot &&
            packageName == other.packageName &&
            longVersionCode == other.longVersionCode &&
            lastUpdateTime == other.lastUpdateTime &&
            currentSignerSha256 == other.currentSignerSha256 &&
            sourceDir == other.sourceDir &&
            splitSourceDirs == other.splitSourceDirs &&
            abi == other.abi &&
            nativeLibraryDir == other.nativeLibraryDir &&
            toolchainManifestSha256 == other.toolchainManifestSha256

    override fun hashCode(): Int {
        var result = packageName.hashCode()
        result = 31 * result + longVersionCode.hashCode()
        result = 31 * result + lastUpdateTime.hashCode()
        result = 31 * result + currentSignerSha256.hashCode()
        result = 31 * result + sourceDir.hashCode()
        result = 31 * result + splitSourceDirs.hashCode()
        result = 31 * result + abi.hashCode()
        result = 31 * result + nativeLibraryDir.hashCode()
        return 31 * result + toolchainManifestSha256.hashCode()
    }
}

/** Current, installed facts obtained without loading the extension's application code. */
internal data class InstalledPackageFacts(
    val packageName: String,
    val longVersionCode: Long,
    val lastUpdateTime: Long,
    /** Digests are represented as a list so duplicate signer records remain detectable. */
    val currentSignerSha256: List<String>?,
    val sourceDir: String?,
    val splitSourceDirs: List<String>?,
    val nativeLibraryDir: String?,
    /** Null means the installed APK set did not contain one unambiguous bounded manifest. */
    val toolchainManifestSha256: String?,
)

/** Reads installed Android package facts; implementations must fail closed on ambiguous data. */
internal fun interface ToolchainPackageSource {
    fun read(packageName: String): InstalledPackageFacts?
}

/** Fail-closed outcome of capturing or rechecking an installed package snapshot. */
internal sealed class PackageSnapshotResult {
    data class Success(val snapshot: ToolchainPackageSnapshot) : PackageSnapshotResult()

    data class Failure(val reason: Reason) : PackageSnapshotResult()

    enum class Reason {
        HOST_PACKAGE_FORBIDDEN,
        HOST_PACKAGE_UNAVAILABLE,
        HOST_SIGNING_INFO_UNAVAILABLE,
        INVALID_ABI,
        INVALID_PACKAGE_FACTS,
        MANIFEST_UNAVAILABLE,
        PACKAGE_CHANGED,
        PACKAGE_NOT_ALLOWED,
        PACKAGE_NOT_INSTALLED,
        SIGNER_SET_MISMATCH,
        SIGNING_INFO_UNAVAILABLE,
        SOURCE_READ_FAILED,
        UNSUPPORTED_ABI,
    }
}

/** Canonicalizes filesystem paths without depending on whether their target exists. */
internal fun canonicalPackagePath(path: String?): String? {
    if (path.isNullOrBlank() || '\u0000' in path) return null
    return try {
        val file = File(path)
        if (!file.isAbsolute) null else file.canonicalFile.path.takeIf(String::isNotBlank)
    } catch (_: IOException) {
        null
    } catch (_: RuntimeException) {
        null
    }
}

internal fun isSha256(value: String?): Boolean =
    value != null && SHA256_PATTERN.matches(value)

/** Keeps the installed native directory inside the base APK's package install directory. */
internal fun canonicalNativeLibraryDir(sourceDir: String?, nativeLibraryDir: String?): String? {
    val canonicalSource = canonicalPackagePath(sourceDir) ?: return null
    val installRoot = File(canonicalSource).parentFile ?: return null
    if (installRoot.parentFile == null) return null
    val canonicalRoot = canonicalPackagePath(installRoot.path) ?: return null
    val canonicalNative = canonicalPackagePath(nativeLibraryDir) ?: return null
    val rootPath = File(canonicalRoot).toPath()
    val nativePath = File(canonicalNative).toPath()
    return canonicalNative.takeIf { nativePath != rootPath && nativePath.startsWith(rootPath) }
}

private val SHA256_PATTERN = Regex("[0-9a-fA-F]{64}")
internal const val TOOLCHAIN_MANIFEST_ENTRY: String = "assets/qfli-toolchain/manifest.json"
internal const val TOOLCHAIN_MANIFEST_MAX_BYTES: Long = 32L * 1024L * 1024L

internal val SUPPORTED_TOOLCHAIN_ABIS: Set<String> = setOf("arm64-v8a", "x86_64")
