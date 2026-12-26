package com.azurekiln.qflistudio.toolchain

import java.util.Collections

/** Outer declarations only. Decoding establishes no package trust, payload proof or readiness. */
internal class DecodedInstalledManifest private constructor(
    val schema: Int,
    val platform: String,
    val packageName: String,
    languages: List<String>,
    val toolchainVersion: String,
    /** Complete immutable subtree for later Core validation; not canonical bytes or raw evidence. */
    val capabilities: ToolchainStrictJsonValue.ObjectValue,
    actions: List<DeclaredManifestAction>,
    commands: Map<String, String>,
    val driver: DeclaredManifestDriver,
    nativeFiles: List<DeclaredNativeFile>,
    val assets: DeclaredManifestAssets,
    val limits: DeclaredToolchainLimits,
) {
    val languages: List<String> = immutableManifestList(languages)
    val actions: List<DeclaredManifestAction> = immutableManifestList(actions)
    val commands: Map<String, String> = Collections.unmodifiableMap(LinkedHashMap(commands))
    val nativeFiles: List<DeclaredNativeFile> = immutableManifestList(nativeFiles)

    internal companion object {
        fun create(
            packageName: String,
            languages: List<String>,
            toolchainVersion: String,
            capabilities: ToolchainStrictJsonValue.ObjectValue,
            actions: List<DeclaredManifestAction>,
            commands: Map<String, String>,
            driver: DeclaredManifestDriver,
            nativeFiles: List<DeclaredNativeFile>,
            assets: DeclaredManifestAssets,
            limits: DeclaredToolchainLimits,
        ): DecodedInstalledManifest = DecodedInstalledManifest(
            1, "android", packageName, languages, toolchainVersion, capabilities,
            actions, commands, driver, nativeFiles, assets, limits,
        )
    }
}

internal enum class DeclaredManifestAction(val wireValue: String) {
    COMPILE("compile"), RUN("run"), ANALYZE("analyze"), VALIDATE("validate"),
    FORMAT("format"), QUERY("query"), PREVIEW("preview"),
}

internal enum class ManifestAndroidAbi(val wireValue: String) {
    ARM64_V8A("arm64-v8a"), X86_64("x86_64"),
}

internal enum class ManifestAssetAbi(val wireValue: String) {
    COMMON("common"), ARM64_V8A("arm64-v8a"), X86_64("x86_64"),
}

internal enum class DeclaredNativeKind(val wireValue: String) {
    PIE("pie"), SHARED("shared"), DATA("data"),
}

internal data class DeclaredManifestDriver internal constructor(
    val file: String,
    val kind: DeclaredNativeKind,
)

internal data class DeclaredNativeFile internal constructor(
    val file: String,
    val abi: ManifestAndroidAbi,
    val kind: DeclaredNativeKind,
    val size: Long,
    val sha256: String,
)

internal class DeclaredManifestAssets private constructor(
    val version: String,
    archives: List<DeclaredAssetArchive>,
    files: List<DeclaredAssetFile>,
    links: List<DeclaredLayoutLink>,
) {
    val archives: List<DeclaredAssetArchive> = immutableManifestList(archives)
    val files: List<DeclaredAssetFile> = immutableManifestList(files)
    val links: List<DeclaredLayoutLink> = immutableManifestList(links)

    internal companion object {
        fun create(
            version: String,
            archives: List<DeclaredAssetArchive>,
            files: List<DeclaredAssetFile>,
            links: List<DeclaredLayoutLink>,
        ): DeclaredManifestAssets = DeclaredManifestAssets(version, archives, files, links)
    }
}

internal data class DeclaredAssetArchive internal constructor(
    val id: String,
    val assetPath: String,
    val abi: ManifestAssetAbi,
    val size: Long,
    val sha256: String,
)

internal data class DeclaredAssetFile internal constructor(
    val path: String,
    val size: Long,
    val sha256: String,
    val abi: ManifestAssetAbi,
    val source: DeclaredAssetSource,
)

internal sealed class DeclaredAssetSource {
    data class Direct internal constructor(val assetPath: String) : DeclaredAssetSource()
    data class ArchiveEntry internal constructor(val archive: String, val entry: String) : DeclaredAssetSource()
}

internal data class DeclaredLayoutLink internal constructor(
    val path: String,
    val nativeFile: String,
    val abi: ManifestAssetAbi,
)

internal data class DeclaredToolchainLimits internal constructor(
    val assetBytes: Long,
    val assetFiles: Long,
    val stdinBytes: Long,
    val argvCount: Long,
    val argvBytes: Long,
    val timeoutMs: Long,
    val eventLineBytes: Long,
    val retainedOutputBytes: Long,
    val artifactBytes: Long,
    val artifactFiles: Long,
)

internal sealed class InstalledManifestDecodeResult {
    class Decoded internal constructor(val manifest: DecodedInstalledManifest) : InstalledManifestDecodeResult()
    class Rejected internal constructor(
        val reason: InstalledManifestRejection,
        val location: InstalledManifestLocation,
    ) : InstalledManifestDecodeResult()
}

/** Local reasons, not wire error codes. No partial declaration is returned on rejection. */
internal enum class InstalledManifestRejection {
    ROOT_NOT_OBJECT, RESOURCE_LIMIT, MISSING_KEY, UNKNOWN_KEY, WRONG_TYPE,
    UNSUPPORTED_SCHEMA, INVALID_VALUE, DUPLICATE_IDENTITY, INVALID_REFERENCE,
    LAYOUT_CONFLICT, DECLARATION_MISMATCH,
}

/** Decoder-generated schema fields and array/map ordinals only; never input keys or values. */
internal data class InstalledManifestLocation internal constructor(val path: String)

private fun <T> immutableManifestList(values: List<T>): List<T> =
    Collections.unmodifiableList(ArrayList(values))
