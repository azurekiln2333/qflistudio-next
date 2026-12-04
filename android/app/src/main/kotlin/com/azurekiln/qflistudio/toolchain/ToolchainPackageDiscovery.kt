package com.azurekiln.qflistudio.toolchain

import java.util.Locale

/** Package identity only: success does not establish any command or action capability. */
internal class ToolchainPackageDiscovery(
    private val source: ToolchainPackageSource,
    allowedPackageNames: Set<String>,
    private val hostPackageName: String,
) {
    private val allowedPackageNames = allowedPackageNames.toSet()

    fun capture(packageName: String, abi: String): PackageSnapshotResult {
        validateSelection(packageName, abi)?.let { return it }
        return try {
            val host = source.read(hostPackageName)
                ?: return failure(PackageSnapshotResult.Reason.HOST_PACKAGE_UNAVAILABLE)
            val hostSigners = hostSigners(host)
                ?: return failure(PackageSnapshotResult.Reason.HOST_SIGNING_INFO_UNAVAILABLE)
            val facts = source.read(packageName)
                ?: return failure(PackageSnapshotResult.Reason.PACKAGE_NOT_INSTALLED)
            validateFacts(facts, packageName)?.let { return it }
            val snapshot = snapshotFrom(facts, abi)
                ?: return failure(PackageSnapshotResult.Reason.INVALID_PACKAGE_FACTS)
            if (!ToolchainSigner.matchesCurrentSignerSet(hostSigners, snapshot.currentSignerSha256)) {
                return failure(PackageSnapshotResult.Reason.SIGNER_SET_MISMATCH)
            }
            PackageSnapshotResult.Success(snapshot)
        } catch (_: Exception) {
            failure(PackageSnapshotResult.Reason.SOURCE_READ_FAILED)
        }
    }

    /** A changed or removed extension is never rediscovered or retargeted by this call. */
    fun recheck(snapshot: ToolchainPackageSnapshot): PackageSnapshotResult {
        validateSelection(snapshot.packageName, snapshot.abi)?.let { return it }
        return try {
            val host = source.read(hostPackageName)
                ?: return failure(PackageSnapshotResult.Reason.HOST_PACKAGE_UNAVAILABLE)
            val hostSigners = hostSigners(host)
                ?: return failure(PackageSnapshotResult.Reason.HOST_SIGNING_INFO_UNAVAILABLE)
            val facts = source.read(snapshot.packageName)
                ?: return failure(PackageSnapshotResult.Reason.PACKAGE_CHANGED)
            if (validateFacts(facts, snapshot.packageName) != null) {
                return failure(PackageSnapshotResult.Reason.PACKAGE_CHANGED)
            }
            val current = snapshotFrom(facts, snapshot.abi)
                ?: return failure(PackageSnapshotResult.Reason.PACKAGE_CHANGED)
            if (current != snapshot ||
                !ToolchainSigner.matchesCurrentSignerSet(hostSigners, current.currentSignerSha256)
            ) {
                return failure(PackageSnapshotResult.Reason.PACKAGE_CHANGED)
            }
            PackageSnapshotResult.Success(current)
        } catch (_: Exception) {
            failure(PackageSnapshotResult.Reason.SOURCE_READ_FAILED)
        }
    }

    private fun validateSelection(packageName: String, abi: String): PackageSnapshotResult.Failure? = when {
        packageName == hostPackageName -> failure(PackageSnapshotResult.Reason.HOST_PACKAGE_FORBIDDEN)
        packageName !in allowedPackageNames ||
            packageName.length !in MIN_PACKAGE_NAME_BYTES..MAX_PACKAGE_NAME_BYTES ||
            !PACKAGE_NAME.matches(packageName) ->
            failure(PackageSnapshotResult.Reason.PACKAGE_NOT_ALLOWED)
        abi.isBlank() -> failure(PackageSnapshotResult.Reason.INVALID_ABI)
        abi !in SUPPORTED_TOOLCHAIN_ABIS -> failure(PackageSnapshotResult.Reason.UNSUPPORTED_ABI)
        else -> null
    }

    private fun hostSigners(facts: InstalledPackageFacts): List<String>? =
        if (facts.packageName == hostPackageName) {
            ToolchainSigner.normalizedCurrentSignerSet(facts.currentSignerSha256)
        } else {
            null
        }

    private fun validateFacts(
        facts: InstalledPackageFacts,
        packageName: String,
    ): PackageSnapshotResult.Failure? = when {
        facts.packageName != packageName || facts.longVersionCode <= 0L || facts.lastUpdateTime < 0L ->
            failure(PackageSnapshotResult.Reason.INVALID_PACKAGE_FACTS)
        ToolchainSigner.normalizedCurrentSignerSet(facts.currentSignerSha256) == null ->
            failure(PackageSnapshotResult.Reason.SIGNING_INFO_UNAVAILABLE)
        !isSha256(facts.toolchainManifestSha256) -> failure(PackageSnapshotResult.Reason.MANIFEST_UNAVAILABLE)
        else -> null
    }

    private fun snapshotFrom(facts: InstalledPackageFacts, abi: String): ToolchainPackageSnapshot? {
        val signers = ToolchainSigner.normalizedCurrentSignerSet(facts.currentSignerSha256) ?: return null
        val canonicalSource = canonicalPackagePath(facts.sourceDir) ?: return null
        val splits = facts.splitSourceDirs ?: return null
        val canonicalSplits = splits.map { canonicalPackagePath(it) ?: return null }
        if (canonicalSplits.distinct().size != canonicalSplits.size || canonicalSource in canonicalSplits) {
            return null
        }
        val nativeLibraryDir = canonicalNativeLibraryDir(canonicalSource, facts.nativeLibraryDir) ?: return null
        val manifestSha256 = facts.toolchainManifestSha256 ?: return null
        return ToolchainPackageSnapshot(
            packageName = facts.packageName,
            longVersionCode = facts.longVersionCode,
            lastUpdateTime = facts.lastUpdateTime,
            currentSignerSha256 = signers,
            sourceDir = canonicalSource,
            splitSourceDirs = canonicalSplits,
            abi = abi,
            nativeLibraryDir = nativeLibraryDir,
            toolchainManifestSha256 = manifestSha256.lowercase(Locale.ROOT),
        )
    }

    private fun failure(reason: PackageSnapshotResult.Reason) = PackageSnapshotResult.Failure(reason)

    private companion object {
        // The fullmatch admits ASCII only, so accepted string lengths equal decoded UTF-8 bytes.
        const val MIN_PACKAGE_NAME_BYTES = 3
        const val MAX_PACKAGE_NAME_BYTES = 223
        val PACKAGE_NAME = Regex("[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)+")
    }
}

/** The catalog owner supplies IDs; discovery never infers an extension ID from a language. */
internal fun discovery(
    source: ToolchainPackageSource,
    allowedPackageNames: Set<String>,
    hostPackageName: String,
): ToolchainPackageDiscovery = ToolchainPackageDiscovery(source, allowedPackageNames, hostPackageName)
