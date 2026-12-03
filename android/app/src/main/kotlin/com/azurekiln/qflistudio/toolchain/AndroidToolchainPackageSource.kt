package com.azurekiln.qflistudio.toolchain

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/** Adds installed manifest identity to injected PackageManager facts, without loading app code. */
internal class AndroidToolchainPackageSource(
    private val packageManagerFacts: ToolchainPackageSource,
    private val hostPackageName: String,
    private val manifestReader: (String, List<String>) -> String? = ::installedToolchainManifestSha256,
) : ToolchainPackageSource {
    constructor(context: Context) : this(
        AndroidPackageManagerFacts(context.applicationContext.packageManager),
        context.applicationContext.packageName,
    )

    override fun read(packageName: String): InstalledPackageFacts? {
        if (packageName.isBlank()) return null
        val facts = packageManagerFacts.read(packageName) ?: return null
        if (facts.packageName != packageName) return null
        val splits = facts.splitSourceDirs?.toList()
        // Host signer lookup never touches its APKs or requires an extension manifest.
        val manifestSha256 = if (packageName != hostPackageName && facts.sourceDir != null && splits != null) {
            manifestReader(facts.sourceDir, splits)
        } else {
            null
        }
        return facts.copy(
            currentSignerSha256 = facts.currentSignerSha256?.toList(),
            splitSourceDirs = splits,
            toolchainManifestSha256 = manifestSha256,
        )
    }
}

/** API-level adaptation is kept out of the pure discovery and manifest reader. */
private class AndroidPackageManagerFacts(
    private val packageManager: PackageManager,
) : ToolchainPackageSource {
    override fun read(packageName: String): InstalledPackageFacts? {
        val info = try {
            getPackageInfo(packageName)
        } catch (_: PackageManager.NameNotFoundException) {
            return null
        }
        val application = info.applicationInfo
        return InstalledPackageFacts(
            packageName = info.packageName.orEmpty(),
            longVersionCode = installedVersionCode(info),
            lastUpdateTime = info.lastUpdateTime,
            currentSignerSha256 = currentSigners(info),
            sourceDir = application?.sourceDir,
            splitSourceDirs = application?.splitSourceDirs?.toList() ?: emptyList(),
            nativeLibraryDir = application?.nativeLibraryDir,
            toolchainManifestSha256 = null,
        )
    }

    private fun getPackageInfo(packageName: String): PackageInfo {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, flags)
        }
    }

    private fun currentSigners(info: PackageInfo): List<String>? {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // Even for one signer, history is not the current APK certificate identity.
            info.signingInfo?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        } ?: return null
        return ToolchainSigner.signerDigests(signatures.map { it.toByteArray() }.toTypedArray())
    }

    private fun installedVersionCode(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
}

/**
 * Hashes one exact raw manifest across the installed base/split APK set. An absent entry in
 * one APK is allowed; an invalid entry, unreadable APK, or second entry is never skipped.
 */
internal fun installedToolchainManifestSha256(sourceDir: String, splitSourceDirs: List<String>): String? {
    return try {
        val paths = (listOf(sourceDir) + splitSourceDirs).map { path ->
            canonicalPackagePath(path) ?: return null
        }
        if (paths.distinct().size != paths.size) return null
        var digest: String? = null
        for (path in paths) {
            val apk = File(path)
            if (!apk.isFile) return null
            when (val result = manifestDigest(apk)) {
                ManifestEntry.Absent -> Unit
                ManifestEntry.Invalid -> return null
                is ManifestEntry.Present -> {
                    if (digest != null) return null
                    digest = result.sha256
                }
            }
        }
        digest
    } catch (_: IOException) {
        null
    } catch (_: RuntimeException) {
        null
    }
}

private fun manifestDigest(apk: File): ManifestEntry {
    ZipFile(apk).use { zip ->
        var manifest: ZipEntry? = null
        val entries = zip.entries()
        while (entries.hasMoreElements()) {
            val entry = entries.nextElement()
            if (entry.name == TOOLCHAIN_MANIFEST_ENTRY) {
                if (manifest != null) return ManifestEntry.Invalid
                manifest = entry
            }
        }
        val entry = manifest ?: return ManifestEntry.Absent
        if (entry.isDirectory || entry.size <= 0L || entry.size > TOOLCHAIN_MANIFEST_MAX_BYTES) {
            return ManifestEntry.Invalid
        }
        val hash = MessageDigest.getInstance("SHA-256")
        val crc = CRC32()
        var total = 0L
        zip.getInputStream(entry).use { input ->
            val buffer = ByteArray(MANIFEST_BUFFER_BYTES)
            while (true) {
                // Read at most the bound plus one, regardless of the ZIP's declared size.
                val count = input.read(
                    buffer,
                    0,
                    minOf(buffer.size.toLong(), TOOLCHAIN_MANIFEST_MAX_BYTES - total + 1L).toInt(),
                )
                if (count < 0) break
                if (count == 0) return ManifestEntry.Invalid
                if (count.toLong() > TOOLCHAIN_MANIFEST_MAX_BYTES - total) return ManifestEntry.Invalid
                total += count.toLong()
                hash.update(buffer, 0, count)
                crc.update(buffer, 0, count)
            }
        }
        if (total != entry.size || crc.value != entry.crc) return ManifestEntry.Invalid
        return ManifestEntry.Present(hash.digest().toLowerHex())
    }
}

private sealed class ManifestEntry {
    data object Absent : ManifestEntry()
    data object Invalid : ManifestEntry()
    data class Present(val sha256: String) : ManifestEntry()
}

private const val MANIFEST_BUFFER_BYTES = 16 * 1024
