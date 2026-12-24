package com.azurekiln.qflistudio.toolchain

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.Collections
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

/**
 * Reads Core's bundled toolchain catalog from app resources.
 *
 * The catalog is a copy of Core's generated product rows; it never establishes
 * installation or capability support. A missing, malformed or unexpected file
 * fails closed to an empty extension set.
 */
internal object ToolchainCatalogResource {
    const val RESOURCE_NAME = "/qfli-toolchain/catalog.json"
    private const val MAX_BYTES = 64 * 1024
    private const val MAX_DEPTH = 8
    private const val MAX_NODES = 4096
    private const val EXPECTED_SCHEMA = 1L
    private const val EXPECTED_PRODUCTS = 11

    fun extensionPackageIds(stream: InputStream?): Set<String> {
        if (stream == null) return emptySet()
        return try {
            val bytes = readBounded(stream) ?: return emptySet()
            parseExtensionPackageIds(bytes)
        } catch (_: IOException) {
            emptySet()
        } finally {
            try {
                stream.close()
            } catch (_: IOException) {
                // Nothing else owns this stream.
            }
        }
    }

    fun extensionPackageIds(open: (String) -> InputStream?): Set<String> =
        extensionPackageIds(runCatching { open(RESOURCE_NAME) }.getOrNull())

    private fun readBounded(stream: InputStream): ByteArray? {
        val buffer = ByteArray(8 * 1024)
        val output = ByteArrayOutputStream()
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            if (count == 0) continue
            if (output.size() + count > MAX_BYTES) return null
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private fun parseExtensionPackageIds(bytes: ByteArray): Set<String> {
        val parsed = ToolchainStrictJson.parse(
            bytes,
            ToolchainStrictJsonLimits(maxBytes = MAX_BYTES, maxDepth = MAX_DEPTH, maxNodes = MAX_NODES, rejectNul = true),
        )
        val root = (parsed as? ToolchainStrictJsonParseResult.Success)?.value
            as? ToolchainStrictJsonValue.ObjectValue ?: return emptySet()
        if (root.members.keys != setOf("schema", "products")) return emptySet()
        val schema = (root.members["schema"] as? ToolchainStrictJsonValue.IntegerValue)?.value
        if (schema != EXPECTED_SCHEMA) return emptySet()
        val products = (root.members["products"] as? ToolchainStrictJsonValue.ArrayValue)?.values
            ?: return emptySet()
        if (products.size != EXPECTED_PRODUCTS) return emptySet()
        val ids = LinkedHashSet<String>()
        val languages = HashSet<String>()
        for (product in products) {
            val row = product as? ToolchainStrictJsonValue.ObjectValue ?: return emptySet()
            if (row.members.keys != ROW_KEYS) return emptySet()
            val language = row.members.stringOrNull("primaryLanguage") ?: return emptySet()
            val extensionId = row.members.stringOrNull("androidExtensionId") ?: return emptySet()
            if (!languages.add(language)) return emptySet()
            if (!
                extensionId.length in 3..223 &&
                extensionId.startsWith(EXT_PREFIX) &&
                extensionId.endsWith(EXT_SUFFIX) &&
                extensionId.removePrefix(EXT_PREFIX).removeSuffix(EXT_SUFFIX) == language &&
                PACKAGE_NAME.matches(extensionId)
            ) {
                return emptySet()
            }
            if (!ids.add(extensionId)) return emptySet()
        }
        return Collections.unmodifiableSet(ids)
    }

    private fun Map<String, ToolchainStrictJsonValue>.stringOrNull(key: String): String? =
        (this[key] as? ToolchainStrictJsonValue.StringValue)?.value

    private val ROW_KEYS = setOf("id", "primaryLanguage", "androidExtensionId", "ohosBundleName")
    const val EXT_PREFIX = "com.azurekiln.qfli."
    const val EXT_SUFFIX = ".toolchain"
    private val PACKAGE_NAME = Regex("[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)+")
}

/**
 * Pure composition boundary between Core's bundled catalog and the installed
 * package source. Extension IDs come only from the catalog; a package the
 * catalog does not name is never read. Absence of the resource yields an empty
 * allowlist, which discovery reports as PACKAGE_NOT_ALLOWED.
 */
internal fun coreToolchainDiscovery(
    packageSource: ToolchainPackageSource,
    hostPackageName: String,
    openCatalog: (String) -> InputStream?,
): ToolchainPackageDiscovery = ToolchainPackageDiscovery(
    packageSource,
    ToolchainCatalogResource.extensionPackageIds(openCatalog),
    hostPackageName,
)

/** The catalog owner supplies IDs; discovery never infers an extension ID from a language. */
internal fun discovery(
    source: ToolchainPackageSource,
    allowedPackageNames: Set<String>,
    hostPackageName: String,
): ToolchainPackageDiscovery = ToolchainPackageDiscovery(source, allowedPackageNames, hostPackageName)
