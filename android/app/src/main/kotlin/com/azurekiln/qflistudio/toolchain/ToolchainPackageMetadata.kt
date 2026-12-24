package com.azurekiln.qflistudio.toolchain

import java.nio.file.Files

/**
 * Installed toolchain metadata under the `com.azurekiln.qfli.toolchain.` prefix.
 *
 * Read through PackageManager without loading extension code. Every value is a
 * string; JSON values stay in their exact declared encoding.
 */
internal data class ToolchainPackageMetadata(
    val protocol: String,
    val language: String,
    val version: String,
    val actionsJson: String,
    val commandsJson: String,
    val assetsVersion: String,
    val manifestAssetPath: String,
) {
    val hasProtocol: Boolean get() = protocol == PROTOCOL

    companion object {
        const val PREFIX = "com.azurekiln.qfli.toolchain."
        const val PROTOCOL = "qfli-toolchain/1"
        const val MAX_VALUE_BYTES = 16 * 1024
        const val MAX_AGGREGATE_BYTES = 32 * 1024
        const val PROTOCOL_KEY = PREFIX + "protocol"
        const val LANGUAGE_KEY = PREFIX + "language"
        const val VERSION_KEY = PREFIX + "version"
        const val ACTIONS_KEY = PREFIX + "actions"
        const val COMMANDS_KEY = PREFIX + "commands"
        const val ASSETS_VERSION_KEY = PREFIX + "assetsVersion"
        const val MANIFEST_KEY = PREFIX + "manifest"
        const val EXPECTED_MANIFEST = "qfli-toolchain/manifest.json"

        private val VERSION_PATTERN = Regex("^[\\x20-\\x7e]{1,128}$")
        private val ASSETS_VERSION_PATTERN = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$")
        private val LANGUAGE_PATTERN = Regex("^[a-z][a-z0-9-]{0,31}$")
        private val PUBLIC_COMMAND_PATTERN = Regex("^[a-z][a-z0-9+._-]{0,47}$")
        private val NATIVE_BASENAME_PATTERN = Regex("^lib[A-Za-z0-9][A-Za-z0-9+._-]{0,119}\\.so$")

        /** Reads the seven required keys from an already-fetched metadata map. */
        fun from(bundle: Map<String, String>?): ToolchainPackageMetadata? {
            if (bundle == null || bundle.size != REQUIRED_KEYS.size || bundle.keys != REQUIRED_KEYS) return null
            val values = bundle.values
            if (values.any { it.toByteArray(Charsets.UTF_8).size > MAX_VALUE_BYTES }) return null
            val aggregate = values.sumOf { it.toByteArray(Charsets.UTF_8).size.toLong() }
            if (aggregate > MAX_AGGREGATE_BYTES) return null
            val metadata = ToolchainPackageMetadata(
                protocol = bundle.getValue(PROTOCOL_KEY),
                language = bundle.getValue(LANGUAGE_KEY),
                version = bundle.getValue(VERSION_KEY),
                actionsJson = bundle.getValue(ACTIONS_KEY),
                commandsJson = bundle.getValue(COMMANDS_KEY),
                assetsVersion = bundle.getValue(ASSETS_VERSION_KEY),
                manifestAssetPath = bundle.getValue(MANIFEST_KEY),
            )
            if (metadata.protocol != PROTOCOL || metadata.manifestAssetPath != EXPECTED_MANIFEST) return null
            if (!VERSION_PATTERN.matches(metadata.version)) return null
            if (!ASSETS_VERSION_PATTERN.matches(metadata.assetsVersion)) return null
            if (!LANGUAGE_PATTERN.matches(metadata.language)) return null
            return metadata
        }

        /**
         * Parses the declared `commands` metadata object into public-name -> lib
         * basename pairs. Malformed or grammar-violating entries fail closed.
         */
        fun parseCommands(commandsJson: String): Map<String, String>? {
            val parsed = ToolchainStrictJson.parse(
                commandsJson.toByteArray(Charsets.UTF_8),
                ToolchainStrictJsonLimits(
                    maxBytes = MAX_VALUE_BYTES,
                    maxDepth = 4,
                    maxNodes = 1024,
                    rejectNul = true,
                ),
            ) as? ToolchainStrictJsonParseResult.Success ?: return null
            val root = parsed.value as? ToolchainStrictJsonValue.ObjectValue ?: return null
            if (root.members.size > 128) return null
            val result = LinkedHashMap<String, String>()
            for ((name, raw) in root.members) {
                val file = (raw as? ToolchainStrictJsonValue.StringValue)?.value ?: return null
                if (!PUBLIC_COMMAND_PATTERN.matches(name)) return null
                if (!NATIVE_BASENAME_PATTERN.matches(file)) return null
                result[name] = file
            }
            return result
        }

        val REQUIRED_KEYS: Set<String> = setOf(
            PROTOCOL_KEY, LANGUAGE_KEY, VERSION_KEY, ACTIONS_KEY, COMMANDS_KEY, ASSETS_VERSION_KEY, MANIFEST_KEY,
        )
    }
}

/**
 * Snapshot builder for the registry: turns validated metadata, the verified
 * selected-ABI native inventory and the installed native directory into one
 * [ToolchainCommandSnapshot].
 */
internal object ToolchainRegistrySnapshots {
    /**
     * [nativeFiles] must be the selected-ABI inventory of `pie` native files from
     * the verified manifest. A command whose target is absent, non-PIE or
     * outside the selected ABI invalidates the whole snapshot instead of being
     * silently dropped.
     */
    fun build(
        lease: ToolchainLease,
        nativeLibraryDirectory: String,
        commandsMetadataJson: String,
        nativeFiles: Iterable<ToolchainCommandNativeFile>,
    ): ToolchainCommandSnapshot? {
        val declared = ToolchainPackageMetadata.parseCommands(commandsMetadataJson) ?: return null
        val inventory = nativeFiles.toList()
        val commands = LinkedHashMap<String, ToolchainCommand>()
        for ((name, file) in declared) {
            val entry = inventory.singleOrNull { it.file == file && it.abi == lease.abi } ?: return null
            if (entry.kind != "pie") return null
            commands[name] = ToolchainCommand(file = file, kind = "pie")
        }
        return ToolchainCommandSnapshot(
            lease = lease,
            nativeLibraryDirectory = nativeLibraryDirectory,
            commands = commands,
            nativeFiles = inventory,
        )
    }
}

