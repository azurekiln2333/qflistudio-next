package com.azurekiln.qflistudio.toolchain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolchainInstalledManifestDecoderTest {
    @Test
    fun decodesOuterDeclarationsAndPreservesBothCapabilityProfilesExactly() {
        val capabilities = obj(
            "schema" to 1, "protocol" to "qfli-toolchain/1", "revision" to 7,
            "language" to "dart", "languages" to listOf("dart"),
            "platforms" to obj(
                "android" to obj("actions" to listOf(obj("action" to "run", "commands" to emptyList<Any>())),
                    "commands" to obj("dart" to obj("file" to "libdart.so", "kind" to "pie")),
                    "delivery" to "jsonl", "presentation" to "caller", "nestedPath" to false),
                "ohos" to obj("actions" to listOf(obj("action" to "preview")),
                    "commands" to obj(), "delivery" to "final", "presentation" to "receiver", "nestedPath" to true),
            ),
        )
        val manifest = decoded(manifest(
            "capabilities" to capabilities,
            "actions" to listOf("run", "compile"),
            "commands" to obj("dart" to DRIVER),
        ))
        assertEquals(1, manifest.schema)
        assertEquals("android", manifest.platform)
        assertEquals(PACKAGE, manifest.packageName)
        assertEquals(listOf("dart"), manifest.languages)
        assertEquals(listOf(DeclaredManifestAction.RUN, DeclaredManifestAction.COMPILE), manifest.actions)
        assertEquals(mapOf("dart" to DRIVER), manifest.commands)
        assertEquals(2, manifest.nativeFiles.size)
        assertEquals(DeclaredNativeKind.PIE, manifest.driver.kind)
        assertSame(capabilities, manifest.capabilities)
        val profiles = manifest.capabilities.members.getValue("platforms") as ToolchainStrictJsonValue.ObjectValue
        val android = profiles.members.getValue("android") as ToolchainStrictJsonValue.ObjectValue
        val ohos = profiles.members.getValue("ohos") as ToolchainStrictJsonValue.ObjectValue
        val androidAction = (android.members.getValue("actions") as ToolchainStrictJsonValue.ArrayValue).values[0]
            as ToolchainStrictJsonValue.ObjectValue
        val ohosAction = (ohos.members.getValue("actions") as ToolchainStrictJsonValue.ArrayValue).values[0]
            as ToolchainStrictJsonValue.ObjectValue
        assertTrue(androidAction.members.containsKey("commands"))
        assertFalse(ohosAction.members.containsKey("commands"))
        assertEquals(json(emptyList<Any>()), androidAction.members["commands"])
    }

    @Test
    fun capabilitySemanticsAndPackageCatalogAreExplicitlyDeferred() {
        val opaque = obj("unrecognized" to listOf(3, true, null, "λ😀"), "platforms" to obj("ohos" to false))
        val declaration = decoded(manifest("capabilities" to opaque, "packageName" to "a." + "b".repeat(254)))
        assertSame(opaque, declaration.capabilities)
        assertEquals(256, declaration.packageName.length)
        assertTrue(decoded(manifest("capabilities" to obj())).capabilities.members.isEmpty())
        reject(manifest("capabilities" to null), InstalledManifestRejection.WRONG_TYPE, "$.capabilities")
    }

    @Test
    fun reportsOnlySchemaPathsAndUsesFixedMissingKeyOrder() {
        reject(json(null), InstalledManifestRejection.ROOT_NOT_OBJECT, "$")
        reject(obj(), InstalledManifestRejection.MISSING_KEY, "$.schema")
        val value = changed(manifest(), "unknown-secret-/data/private" to "private-value")
        val failure = reject(value, InstalledManifestRejection.UNKNOWN_KEY, "$")
        assertFalse(failure.location.path.contains("secret"))
        reject(manifest("commands" to obj("private command /secret" to DRIVER)),
            InstalledManifestRejection.INVALID_VALUE, "$.commands[0]")
        reject(manifest("schema" to 2), InstalledManifestRejection.UNSUPPORTED_SCHEMA, "$.schema")
        reject(manifest("schema" to "1"), InstalledManifestRejection.WRONG_TYPE, "$.schema")
        reject(manifest("platform" to "ohos"), InstalledManifestRejection.INVALID_VALUE, "$.platform")
    }

    @Test
    fun everyOuterRecordIsClosedAndRequiresEveryField() {
        val complete = manifest("assets" to assets(
            archives = listOf(archive()),
            files = listOf(file(source = obj("archive" to "archive", "entry" to "entry"))),
            links = listOf(link("bin/driver")),
        ))
        val paths = listOf(
            emptyList<Any>(), listOf("driver"), listOf("nativeFiles", 0), listOf("assets"),
            listOf("assets", "archives", 0), listOf("assets", "files", 0),
            listOf("assets", "files", 0, "source"), listOf("assets", "links", 0), listOf("limits"),
        )
        for (path in paths) {
            val record = get(complete, path) as ToolchainStrictJsonValue.ObjectValue
            val location = schemaPath(path)
            reject(replace(complete, path, changed(record, "unexpected-secret" to true)),
                InstalledManifestRejection.UNKNOWN_KEY, location)
            for (key in record.members.keys) {
                val missing = ToolchainStrictJsonValue.ObjectValue(record.members - key)
                reject(replace(complete, path, missing), InstalledManifestRejection.MISSING_KEY, "$location.$key")
            }
            reject(replace(complete, path, json(false)),
                if (path.isEmpty()) InstalledManifestRejection.ROOT_NOT_OBJECT else InstalledManifestRejection.WRONG_TYPE,
                location)
        }
        val directPath = listOf<Any>("assets", "files", 0, "source")
        val direct = manifest("assets" to assets(files = listOf(file())))
        reject(replace(direct, directPath, obj("assetPath" to SOURCE, "archive" to "archive", "entry" to "entry")),
            InstalledManifestRejection.UNKNOWN_KEY, "$.assets.files[0].source")
        reject(replace(direct, directPath, obj("assetPath" to null)),
            InstalledManifestRejection.WRONG_TYPE, "$.assets.files[0].source.assetPath")
    }

    @Test
    fun rejectsWrongScalarAndContainerTypesWithoutCoercion() {
        val fields = listOf("packageName", "toolchainVersion", "languages", "actions", "commands", "driver", "nativeFiles", "assets", "limits")
        for (field in fields) {
            reject(manifest(field to null), InstalledManifestRejection.WRONG_TYPE, "$.$field")
        }
        val complete = manifest("assets" to assets(
            archives = listOf(archive()), files = listOf(file()), links = listOf(link("bin/driver")),
        ))
        val scalarPaths = listOf(
            listOf("driver", "file"), listOf("driver", "kind"),
            listOf("nativeFiles", 0, "file"), listOf("nativeFiles", 0, "abi"),
            listOf("nativeFiles", 0, "kind"), listOf("nativeFiles", 0, "size"), listOf("nativeFiles", 0, "sha256"),
            listOf("assets", "version"), listOf("assets", "archives", 0, "id"),
            listOf("assets", "archives", 0, "assetPath"), listOf("assets", "archives", 0, "abi"),
            listOf("assets", "archives", 0, "size"), listOf("assets", "archives", 0, "sha256"),
            listOf("assets", "files", 0, "path"), listOf("assets", "files", 0, "size"),
            listOf("assets", "files", 0, "sha256"), listOf("assets", "files", 0, "abi"),
            listOf("assets", "links", 0, "path"), listOf("assets", "links", 0, "nativeFile"), listOf("assets", "links", 0, "abi"),
        )
        for (path in scalarPaths) {
            reject(replace(complete, path, json(null)), InstalledManifestRejection.WRONG_TYPE, schemaPath(path))
        }
        for (field in listOf("archives", "files", "links")) {
            val path = listOf<Any>("assets", field)
            reject(replace(complete, path, obj()), InstalledManifestRejection.WRONG_TYPE, schemaPath(path))
        }
        reject(manifest("commands" to obj("dart" to obj("file" to DRIVER, "kind" to "pie"))),
            InstalledManifestRejection.WRONG_TYPE, "$.commands[0]")
    }

    @Test
    fun checksAllTenInclusiveLimitRangesAndPreservesSmallerDeclarations() {
        val ranges = linkedMapOf(
            "assetBytes" to (0L to TWO_GIB), "assetFiles" to (0L to 100_000L),
            "stdinBytes" to (0L to 1_048_576L), "argvCount" to (0L to 64L), "argvBytes" to (0L to 16_384L),
            "timeoutMs" to (1_000L to 120_000L), "eventLineBytes" to (1_024L to 65_536L),
            "retainedOutputBytes" to (1_024L to 131_072L), "artifactBytes" to (0L to 33_554_432L),
            "artifactFiles" to (0L to 64L),
        )
        for ((name, range) in ranges) {
            for (endpoint in listOf(range.first, range.second)) {
                val decoded = decoded(manifest("limits" to limits(name to endpoint)))
                assertEquals(endpoint, limitValue(decoded.limits, name))
            }
            for (outside in listOf(range.first - 1, range.second + 1, Long.MAX_VALUE)) {
                reject(manifest("limits" to limits(name to outside)), InstalledManifestRejection.INVALID_VALUE, "$.limits.$name")
            }
            for (wrongType in listOf<Any?>(null, true, "1", emptyList<Any>(), obj())) {
                reject(manifest("limits" to limits(name to wrongType)), InstalledManifestRejection.WRONG_TYPE, "$.limits.$name")
            }
        }
    }

    @Test
    fun checksNativeSizeAndDigestLexicalEndpoints() {
        for (size in listOf(1L, TWO_GIB)) {
            val manifest = decoded(manifest("nativeFiles" to drivers(size = size)))
            assertEquals(size, manifest.nativeFiles[0].size)
        }
        for (size in listOf(0L, -1L, TWO_GIB + 1, Long.MAX_VALUE)) {
            reject(manifest("nativeFiles" to drivers(size = size)), InstalledManifestRejection.INVALID_VALUE, "$.nativeFiles[0].size")
        }
        for (digest in listOf("A".repeat(64), HASH + "\n", "g".repeat(64), "0".repeat(63), "0".repeat(65))) {
            reject(manifest("nativeFiles" to listOf(native("arm64-v8a", sha256 = digest), native("x86_64"))),
                InstalledManifestRejection.INVALID_VALUE, "$.nativeFiles[0].sha256")
        }
        for (kind in listOf("shared", "data")) {
            reject(manifest("nativeFiles" to listOf(native("arm64-v8a"), native("x86_64", kind = kind))),
                InstalledManifestRejection.INVALID_REFERENCE, "$.driver.file")
        }
        reject(manifest("nativeFiles" to listOf(native("arm64-v8a", kind = "unknown"), native("x86_64"))),
            InstalledManifestRejection.INVALID_VALUE, "$.nativeFiles[0].kind")
    }

    @Test
    fun requiresDriverAndAdvertisedCommandsAsPieInBothAbis() {
        reject(manifest("nativeFiles" to listOf(native("arm64-v8a"))),
            InstalledManifestRejection.INVALID_REFERENCE, "$.driver.file")
        reject(manifest("nativeFiles" to drivers() + native("arm64-v8a")),
            InstalledManifestRejection.DUPLICATE_IDENTITY, "$.nativeFiles[2]")
        reject(manifest("driver" to obj("file" to "libother.so", "kind" to "pie")),
            InstalledManifestRejection.INVALID_VALUE, "$.driver.file")
        reject(manifest("driver" to obj("file" to DRIVER, "kind" to "shared")),
            InstalledManifestRejection.INVALID_VALUE, "$.driver.kind")
        val command = obj("dart" to "libdart.so")
        val arm = native("arm64-v8a", file = "libdart.so")
        reject(manifest("commands" to command, "nativeFiles" to drivers() + arm),
            InstalledManifestRejection.INVALID_REFERENCE, "$.commands[0]")
        for (kind in listOf("shared", "data")) {
            reject(manifest("commands" to command, "nativeFiles" to drivers() + arm + native("x86_64", "libdart.so", kind)),
                InstalledManifestRejection.INVALID_REFERENCE, "$.commands[0]")
        }
        val manifest = decoded(manifest("commands" to command,
            "nativeFiles" to drivers() + arm + native("x86_64", "libdart.so")))
        assertEquals("libdart.so", manifest.commands["dart"])
    }

    @Test
    fun enforcesWholeStringCommandVersionAndActionSyntax() {
        for (name in listOf("", "Dart", "dart\n", "dart/tool", "a".repeat(49))) {
            reject(manifest("commands" to obj(name to DRIVER)), InstalledManifestRejection.INVALID_VALUE, "$.commands[0]")
        }
        for (file in listOf("lib.so", "libdart.so\n", "../libdart.so", "libdart.so/", "lib" + "a".repeat(121) + ".so")) {
            reject(manifest("commands" to obj("dart" to file)), InstalledManifestRejection.INVALID_VALUE, "$.commands[0]")
        }
        assertEquals(DRIVER, decoded(manifest("commands" to obj("a".repeat(48) to DRIVER))).commands.values.single())
        val longestNative = "lib" + "a".repeat(120) + ".so"
        val longestDeclaration = decoded(manifest("commands" to obj("c++.1_-" to longestNative),
            "nativeFiles" to drivers() + native("arm64-v8a", longestNative) + native("x86_64", longestNative)))
        assertEquals(longestNative, longestDeclaration.commands["c++.1_-"])
        for (version in listOf("", "x".repeat(129), "one\n", "é")) {
            reject(manifest("toolchainVersion" to version), InstalledManifestRejection.INVALID_VALUE, "$.toolchainVersion")
        }
        assertEquals(" ".repeat(128), decoded(manifest("toolchainVersion" to " ".repeat(128))).toolchainVersion)
        for (version in listOf("", ".one", "v1\n", "v1+2", "x".repeat(129))) {
            reject(manifest("assets" to changed(assets(), "version" to version)), InstalledManifestRejection.INVALID_VALUE, "$.assets.version")
        }
        assertEquals("a".repeat(128), decoded(manifest("assets" to changed(assets(), "version" to "a".repeat(128)))).assets.version)
        reject(manifest("actions" to listOf("run", "run")), InstalledManifestRejection.DUPLICATE_IDENTITY, "$.actions[1]")
        reject(manifest("actions" to listOf("execute")), InstalledManifestRejection.INVALID_VALUE, "$.actions[0]")
        reject(manifest("actions" to listOf("run\n")), InstalledManifestRejection.INVALID_VALUE, "$.actions[0]")
        reject(manifest("languages" to listOf("dart", "dart")), InstalledManifestRejection.DUPLICATE_IDENTITY, "$.languages[1]")
        reject(manifest("languages" to listOf("")), InstalledManifestRejection.INVALID_VALUE, "$.languages[0]")
        reject(manifest("languages" to listOf(1)), InstalledManifestRejection.WRONG_TYPE, "$.languages[0]")
    }

    @Test
    fun treatsArchiveIdsAsOpaqueExactIdentities() {
        for (id in (0x21..0x7e).map { it.toChar().toString() } + listOf("../x", "A:B", "\\".repeat(64), "\"".repeat(64))) {
            val manifest = decoded(manifest("assets" to assets(
                archives = listOf(archive(id = id)), files = listOf(file(source = obj("archive" to id, "entry" to "entry"))),
            )))
            assertEquals(id, manifest.assets.archives.single().id)
            assertEquals(DeclaredAssetSource.ArchiveEntry(id, "entry"), manifest.assets.files.single().source)
        }
        for (id in listOf("", " ", "a b", "id\n", "\u007f", "é", "x".repeat(65))) {
            reject(manifest("assets" to assets(archives = listOf(archive(id = id)))),
                InstalledManifestRejection.INVALID_VALUE, "$.assets.archives[0].id")
        }
        for (reference in listOf("A", "%2F", "unknown")) {
            reject(manifest("assets" to assets(archives = listOf(archive(id = "/")),
                files = listOf(file(source = obj("archive" to reference, "entry" to "entry"))))),
                InstalledManifestRejection.INVALID_REFERENCE, "$.assets.files[0].source.archive")
        }
    }

    @Test
    fun resolvesEscapedArchiveIdentitiesAndRejectsDecodedDuplicates() {
        fun parsedAssets(idJson: String, referenceJson: String, secondIdJson: String? = null): ToolchainStrictJsonValue {
            val secondArchive = secondIdJson?.let {
                """,{"id":$it,"assetPath":"qfli-toolchain/data/second.zip","abi":"common","size":0,"sha256":"$HASH"}"""
            } ?: ""
            val assetsJson = """
                "assets":{"version":"v1","archives":[
                {"id":$idJson,"assetPath":"$ARCHIVE_PATH","abi":"common","size":0,"sha256":"$HASH"}$secondArchive],
                "files":[{"path":"data/file","size":0,"sha256":"$HASH","abi":"common",
                "source":{"archive":$referenceJson,"entry":"entry"}}],"links":[]}
            """.trimIndent()
            val raw = rawManifest("{}").replace(
                "\"assets\":{\"version\":\"v1\",\"archives\":[],\"files\":[],\"links\":[]}",
                assetsJson,
            )
            val parsed = ToolchainStrictJson.parse(raw.toByteArray(Charsets.UTF_8), parserLimits())
            assertTrue("Expected strict parser success", parsed is ToolchainStrictJsonParseResult.Success)
            return (parsed as ToolchainStrictJsonParseResult.Success).value
        }

        val slashSpellings = listOf("\"/\"", "\"\\/\"", "\"\\u002f\"")
        for (idJson in slashSpellings) {
            for (referenceJson in slashSpellings) {
                val declaration = decoded(parsedAssets(idJson, referenceJson))
                assertEquals("/", declaration.assets.archives.single().id)
                assertEquals(DeclaredAssetSource.ArchiveEntry("/", "entry"), declaration.assets.files.single().source)
            }
        }
        val escaped64 = "\"" + "\\u0021".repeat(64) + "\""
        val declaration = decoded(parsedAssets(escaped64, "\"" + "!".repeat(64) + "\""))
        assertEquals("!".repeat(64), declaration.assets.archives.single().id)
        reject(parsedAssets("\"" + "\\u0021".repeat(65) + "\"", escaped64),
            InstalledManifestRejection.INVALID_VALUE, "$.assets.archives[0].id")
        reject(parsedAssets("\"/\"", "\"/\"", "\"\\u002f\""),
            InstalledManifestRejection.DUPLICATE_IDENTITY, "$.assets.archives[1].id")
    }

    @Test
    fun acceptsNonnegativeLongArchiveSizesWithoutInventingCompressedCeiling() {
        for (size in listOf(0L, TWO_GIB, Long.MAX_VALUE)) {
            assertEquals(size, decoded(manifest("assets" to assets(archives = listOf(archive(size = size))))).assets.archives.single().size)
        }
        reject(manifest("assets" to assets(archives = listOf(archive(size = -1)))),
            InstalledManifestRejection.INVALID_VALUE, "$.assets.archives[0].size")
        reject(manifest("assets" to assets(files = listOf(file(size = -1)))),
            InstalledManifestRejection.INVALID_VALUE, "$.assets.files[0].size")
    }

    @Test
    fun checksArchiveUniquenessAndAbiCompatibility() {
        reject(manifest("assets" to assets(archives = listOf(archive(), archive(assetPath = "qfli-toolchain/other.zip")))),
            InstalledManifestRejection.DUPLICATE_IDENTITY, "$.assets.archives[1].id")
        reject(manifest("assets" to assets(archives = listOf(archive(), archive(id = "other")))),
            InstalledManifestRejection.DUPLICATE_IDENTITY, "$.assets.archives[1].assetPath")
        for (archiveAbi in listOf("arm64-v8a", "x86_64")) {
            for (fileAbi in listOf("common", if (archiveAbi == "arm64-v8a") "x86_64" else "arm64-v8a")) {
                reject(manifest("assets" to assets(archives = listOf(archive(abi = archiveAbi)),
                    files = listOf(file(abi = fileAbi, source = obj("archive" to "archive", "entry" to "entry"))))),
                    InstalledManifestRejection.INVALID_REFERENCE, "$.assets.files[0].source.archive")
            }
            decoded(manifest("assets" to assets(archives = listOf(archive(abi = archiveAbi)),
                files = listOf(file(abi = archiveAbi, source = obj("archive" to "archive", "entry" to "entry"))))))
        }
        reject(manifest("nativeFiles" to listOf(native("armeabi-v7a"), native("x86_64"))),
            InstalledManifestRejection.INVALID_VALUE, "$.nativeFiles[0].abi")
        reject(manifest("assets" to assets(archives = listOf(archive(abi = "all")))),
            InstalledManifestRejection.INVALID_VALUE, "$.assets.archives[0].abi")
        reject(manifest("assets" to assets(files = listOf(file(abi = "all")))),
            InstalledManifestRejection.INVALID_VALUE, "$.assets.files[0].abi")
        reject(manifest("assets" to assets(links = listOf(link("bin", abi = "all")))),
            InstalledManifestRejection.INVALID_VALUE, "$.assets.links[0].abi")
    }

    @Test
    fun allowsConsistentSourceReuseAndRejectsConflictingContentAndArchiveRoles() {
        for (source in listOf(obj("assetPath" to SOURCE), obj("archive" to "archive", "entry" to "entry"))) {
            val base = assets(archives = listOf(archive()), files = listOf(
                file("a", source = source), file("b", source = source),
                file("c", abi = "arm64-v8a", source = source), file("c", abi = "x86_64", source = source),
            ))
            assertEquals(4, decoded(manifest("assets" to base)).assets.files.size)
            for (second in listOf(file("b", size = 1, source = source), file("b", sha256 = "f".repeat(64), source = source))) {
                reject(manifest("assets" to assets(archives = listOf(archive()), files = listOf(file("a", source = source), second))),
                    InstalledManifestRejection.DECLARATION_MISMATCH, "$.assets.files[1].source")
            }
        }
        reject(manifest("assets" to assets(archives = listOf(archive()), files = listOf(file(source = obj("assetPath" to ARCHIVE_PATH))))),
            InstalledManifestRejection.DECLARATION_MISMATCH, "$.assets.files[0].source.assetPath")
    }

    @Test
    fun validatesAllPathsWithUtf8AndComponentBoundaries() {
        val invalid = listOf("", "/a", "C:/a", "c:a", "a\\b", "a//b", "./a", "a/../b", "a/", "a\n", "a\u007f", "a".repeat(241), "é".repeat(121), "😀".repeat(61))
        for (path in invalid) {
            reject(manifest("assets" to assets(files = listOf(file(path)))),
                InstalledManifestRejection.INVALID_VALUE, "$.assets.files[0].path")
            reject(manifest("assets" to assets(archives = listOf(archive()),
                files = listOf(file(source = obj("archive" to "archive", "entry" to path))))),
                InstalledManifestRejection.INVALID_VALUE, "$.assets.files[0].source.entry")
        }
        for (path in listOf("a".repeat(240), "é".repeat(120), "😀".repeat(60), "dir/a:b", "a/".repeat(119) + "a")) {
            assertEquals(path, decoded(manifest("assets" to assets(files = listOf(file(path))))).assets.files.single().path)
        }
        for (path in listOf("data/a", "qfli-toolchain", "qfli-toolchain/", "qfli-toolchain/../a")) {
            reject(manifest("assets" to assets(files = listOf(file(source = obj("assetPath" to path))))),
                InstalledManifestRejection.INVALID_VALUE, "$.assets.files[0].source.assetPath")
        }
    }

    @Test
    fun combinesCommonWithEachAbiAndKeepsExclusiveLayoutsIndependent() {
        val separate = listOf(file("same", abi = "arm64-v8a"), file("same", abi = "x86_64"))
        assertEquals(2, decoded(manifest("assets" to assets(files = separate))).assets.files.size)
        for (abi in listOf("common", "arm64-v8a", "x86_64")) {
            for ((first, second) in listOf("same" to "same", "a" to "a/b", "a/b" to "a")) {
                reject(manifest("assets" to assets(files = listOf(file(first), file(second, abi = abi)))),
                    InstalledManifestRejection.LAYOUT_CONFLICT, "$.assets.files[1].path")
            }
        }
        // Natural string ordering would let a- obscure the ancestor a in a floor lookup.
        for (paths in listOf(listOf("a", "a-", "a/b"), listOf("a-", "a/b", "a"))) {
            reject(manifest("assets" to assets(files = paths.map { file(it) })),
                InstalledManifestRejection.LAYOUT_CONFLICT, "$.assets.files[2].path")
        }
        assertEquals(3, decoded(manifest("assets" to assets(files = listOf(file("a/b"), file("ab"), file("a-"))))).assets.files.size)
    }

    @Test
    fun checksLinkTargetsInEveryMaterializedAbiAndCombinesFileLinkCollisions() {
        val shared = native("arm64-v8a", "libruntime.so", "shared")
        reject(manifest("nativeFiles" to drivers() + shared,
            "assets" to assets(links = listOf(link("sdk/runtime", nativeFile = "libruntime.so")))),
            InstalledManifestRejection.INVALID_REFERENCE, "$.assets.links[0].nativeFile")
        assertEquals(1, decoded(manifest("nativeFiles" to drivers() + shared,
            "assets" to assets(links = listOf(link("sdk/runtime", "arm64-v8a", "libruntime.so"))))).assets.links.size)
        assertEquals(1, decoded(manifest("assets" to assets(links = listOf(link("bin/driver"))))).assets.links.size)
        for (destination in listOf("data", "data/child", "data/child/deeper")) {
            reject(manifest("assets" to assets(files = listOf(file("data/child")), links = listOf(link(destination)))),
                InstalledManifestRejection.LAYOUT_CONFLICT, "$.assets.links[0].path")
        }
        reject(manifest("assets" to assets(links = listOf(link("bin"), link("bin")))),
            InstalledManifestRejection.LAYOUT_CONFLICT, "$.assets.links[1].path")
        reject(manifest("assets" to assets(links = listOf(link("bin", nativeFile = "libmissing.so")))),
            InstalledManifestRejection.INVALID_REFERENCE, "$.assets.links[0].nativeFile")
    }

    @Test
    fun checksSelectedLayoutByteAndFileBudgetsWithoutOverflowOrAbiDoubleCounting() {
        val selected = listOf(file("common", size = 1, source = obj("assetPath" to "qfli-toolchain/common")),
            file("abi", "arm64-v8a", TWO_GIB - 1), file("abi", "x86_64", TWO_GIB - 1))
        val declaration = decoded(manifest("assets" to assets(files = selected), "limits" to limits("assetFiles" to 2)))
        assertEquals(TWO_GIB, declaration.limits.assetBytes)
        assertEquals(TWO_GIB - 1, declaration.assets.files[1].size)
        reject(manifest("assets" to assets(files = selected), "limits" to limits("assetBytes" to TWO_GIB - 1)),
            InstalledManifestRejection.DECLARATION_MISMATCH, "$.assets.files[1].size")
        reject(manifest("assets" to assets(files = selected), "limits" to limits("assetFiles" to 1)),
            InstalledManifestRejection.DECLARATION_MISMATCH, "$.assets.files[1]")
        reject(manifest("assets" to assets(files = listOf(file(size = Long.MAX_VALUE)))),
            InstalledManifestRejection.DECLARATION_MISMATCH, "$.assets.files[0].size")
        reject(manifest("assets" to assets(files = listOf(file())), "limits" to limits("assetFiles" to 0)),
            InstalledManifestRejection.DECLARATION_MISMATCH, "$.assets.files[0]")
        assertEquals(1, decoded(manifest("assets" to assets(links = listOf(link("bin"))),
            "limits" to limits("assetFiles" to 0, "assetBytes" to 0))).assets.links.size)
    }

    @Test
    fun acceptsFullHundredThousandArchivedFileInventory() {
        val files = (0 until 100_000).map { index ->
            file("sdk/file$index", source = obj("archive" to "archive", "entry" to "entry$index"))
        }
        val nativeFiles = drivers() + (0 until 4094).map { native("arm64-v8a", "libfile$it.so", "data") }
        val archives = listOf(archive()) + (1 until 32).map { archive("id$it", "qfli-toolchain/data/archive$it.zip") }
        val links = (0 until 4096).map { link("bin/driver$it") }
        val result = decoded(manifest(
            "languages" to (0 until 16).map { "language$it" },
            "actions" to listOf("compile", "run", "analyze", "validate", "format", "query", "preview"),
            "commands" to (0 until 128).associate { "cmd$it" to DRIVER },
            "nativeFiles" to nativeFiles,
            "assets" to assets(archives = archives, files = files, links = links),
        ))
        assertEquals(100_000, result.assets.files.size)
        assertEquals("sdk/file99999", result.assets.files.last().path)
        assertEquals(100_000L, result.limits.assetFiles)
        assertEquals(4096, result.nativeFiles.size)
        assertEquals(32, result.assets.archives.size)
        assertEquals(4096, result.assets.links.size)
        assertEquals(16, result.languages.size)
        assertEquals(7, result.actions.size)
        assertEquals(128, result.commands.size)
    }

    @Test
    fun enforcesInventoryCountCeilingsBeforeRowDecoding() {
        reject(manifest("languages" to emptyList<Any>()), InstalledManifestRejection.INVALID_VALUE, "$.languages")
        reject(manifest("languages" to List(17) { "language$it" }), InstalledManifestRejection.INVALID_VALUE, "$.languages")
        reject(manifest("actions" to List(8) { "run" }), InstalledManifestRejection.INVALID_VALUE, "$.actions")
        reject(manifest("commands" to (0..128).associate { "a$it" to DRIVER }), InstalledManifestRejection.INVALID_VALUE, "$.commands")
        reject(manifest("nativeFiles" to emptyList<Any>()), InstalledManifestRejection.INVALID_VALUE, "$.nativeFiles")
        reject(manifest("nativeFiles" to List(4097) { obj() }), InstalledManifestRejection.INVALID_VALUE, "$.nativeFiles")
        reject(manifest("assets" to assets(archives = List(33) { obj() })), InstalledManifestRejection.INVALID_VALUE, "$.assets.archives")
        reject(manifest("assets" to assets(files = List(100_001) { obj() })), InstalledManifestRejection.INVALID_VALUE, "$.assets.files")
        reject(manifest("assets" to assets(links = List(4097) { obj() })), InstalledManifestRejection.INVALID_VALUE, "$.assets.links")
    }

    @Test
    fun checksManualAstScalarsThroughoutCapabilitiesAndObjectKeys() {
        for (text in listOf("\u0000", "\ud800", "\udc00", "a\ud800b")) {
            reject(manifest("capabilities" to obj("deep" to listOf(obj("text" to text)))),
                InstalledManifestRejection.INVALID_VALUE, "$")
            reject(manifest("capabilities" to obj(text to "value")), InstalledManifestRejection.INVALID_VALUE, "$")
        }
        val value = obj("\u0001\u007f😀" to "\u0001\u007f😀")
        assertSame(value, decoded(manifest("capabilities" to value)).capabilities)
    }

    @Test
    fun countsFullCapabilityDepthIncludingManuallyConstructedAst() {
        fun capabilityWithLeafDepth(depth: Int): ToolchainStrictJsonValue.ObjectValue {
            var leaf: ToolchainStrictJsonValue = json("leaf")
            repeat(depth - 3) { leaf = ToolchainStrictJsonValue.ArrayValue(listOf(leaf)) }
            return obj("value" to leaf)
        }
        decoded(manifest("capabilities" to capabilityWithLeafDepth(64)))
        reject(manifest("capabilities" to capabilityWithLeafDepth(65)), InstalledManifestRejection.RESOURCE_LIMIT, "$")
    }

    @Test
    fun countsFullCapabilityNodeBudgetIncludingRepeatedValueInstances() {
        val baseline = manifest("capabilities" to obj("nodes" to emptyList<Any>()))
        val padding = ToolchainInstalledManifestDecoder.MAX_VALUE_NODES - countNodes(baseline)
        val repeated = json(false)
        decoded(manifest("capabilities" to obj("nodes" to ToolchainStrictJsonValue.ArrayValue(List(padding) { repeated }))))
        reject(manifest("capabilities" to obj("nodes" to ToolchainStrictJsonValue.ArrayValue(List(padding + 1) { repeated }))),
            InstalledManifestRejection.RESOURCE_LIMIT, "$")
    }

    @Test
    fun boundsManualScalarBytesWithoutClaimingRawImageEvidence() {
        val capability = obj("padding" to "x".repeat(TOOLCHAIN_MANIFEST_MAX_BYTES.toInt()))
        reject(manifest("capabilities" to capability), InstalledManifestRejection.RESOURCE_LIMIT, "$")
    }

    @Test
    fun detachesCallerContainersAndRejectsAllCollectionMutation() {
        val sourceItems = mutableListOf<ToolchainStrictJsonValue>(json("first"))
        val capabilityMembers = linkedMapOf<String, ToolchainStrictJsonValue>("items" to ToolchainStrictJsonValue.ArrayValue(sourceItems))
        val capability = ToolchainStrictJsonValue.ObjectValue(capabilityMembers)
        val sourceLanguages = mutableListOf("dart")
        val sourceCommands = linkedMapOf("dart" to DRIVER)
        val value = manifest("languages" to sourceLanguages, "commands" to sourceCommands, "capabilities" to capability,
            "actions" to listOf("run"), "assets" to assets(archives = listOf(archive()), files = listOf(file()), links = listOf(link("bin"))))
        val manifest = decoded(value)
        sourceItems.clear()
        capabilityMembers.clear()
        sourceLanguages.clear()
        sourceCommands.clear()
        assertEquals(listOf("dart"), manifest.languages)
        assertEquals(mapOf("dart" to DRIVER), manifest.commands)
        assertEquals(json(listOf("first")), manifest.capabilities.members["items"])
        val lists: List<List<*>> = listOf(manifest.languages, manifest.actions, manifest.nativeFiles,
            manifest.assets.archives, manifest.assets.files, manifest.assets.links)
        for (list in lists) {
            assertThrows(UnsupportedOperationException::class.java) { (list as MutableList<*>).clear() }
        }
        assertThrows(UnsupportedOperationException::class.java) { (manifest.commands as MutableMap<*, *>).clear() }
        assertThrows(UnsupportedOperationException::class.java) { (manifest.capabilities.members as MutableMap<*, *>).clear() }
        val items = manifest.capabilities.members.getValue("items") as ToolchainStrictJsonValue.ArrayValue
        assertThrows(UnsupportedOperationException::class.java) { (items.values as MutableList<*>).clear() }
        assertEquals("data/file", manifest.assets.files.single().path)
        assertEquals(2, manifest.nativeFiles.size)
    }

    @Test
    fun parserRejectsEscapedEquivalentNestedKeysBeforeDecoderCanLoseEvidence() {
        val valid = rawManifest("""{"platforms":{"android":{},"ohos":{"marker":"kept"}}}""")
        val parsed = ToolchainStrictJson.parse(valid.toByteArray(Charsets.UTF_8), parserLimits())
        assertTrue(parsed is ToolchainStrictJsonParseResult.Success)
        val declaration = decoded((parsed as ToolchainStrictJsonParseResult.Success).value)
        assertTrue(declaration.capabilities.members.containsKey("platforms"))
        for (capabilities in listOf(
            """{"platforms":{"android":{},"ohos":{"marker":1,"\u006darker":2}}}""",
            """{"a":1,"\u0061":2}""",
        )) {
            val syntax = ToolchainStrictJson.parse(rawManifest(capabilities).toByteArray(Charsets.UTF_8), parserLimits())
            assertEquals(ToolchainStrictJsonParseResult.Failure(ToolchainStrictJsonParseResult.Reason.DUPLICATE_KEY), syntax)
        }
        val repeatedDriver = valid.replace("\"kind\":\"pie\"}", "\"kind\":\"pie\",\"\\u006bind\":\"pie\"}")
        assertEquals(ToolchainStrictJsonParseResult.Failure(ToolchainStrictJsonParseResult.Reason.DUPLICATE_KEY),
            ToolchainStrictJson.parse(repeatedDriver.toByteArray(Charsets.UTF_8), parserLimits()))
        val unknownField = valid.replace("\"schema\":1", "\"schema\":1,\"unknown\":true")
        val unknownParsed = ToolchainStrictJson.parse(unknownField.toByteArray(Charsets.UTF_8), parserLimits())
            as ToolchainStrictJsonParseResult.Success
        reject(unknownParsed.value, InstalledManifestRejection.UNKNOWN_KEY, "$")
    }

    private fun manifest(vararg changes: Pair<String, Any?>): ToolchainStrictJsonValue.ObjectValue = changed(obj(
        "schema" to 1, "platform" to "android", "packageName" to PACKAGE, "languages" to listOf("dart"),
        "toolchainVersion" to "1.0", "capabilities" to obj(), "actions" to emptyList<Any>(), "commands" to obj(),
        "driver" to obj("file" to DRIVER, "kind" to "pie"), "nativeFiles" to drivers(),
        "assets" to assets(), "limits" to limits(),
    ), *changes)

    private fun native(abi: String, file: String = DRIVER, kind: String = "pie", size: Long = 1, sha256: String = HASH) =
        obj("file" to file, "abi" to abi, "kind" to kind, "size" to size, "sha256" to sha256)

    private fun drivers(size: Long = 1) = listOf(native("arm64-v8a", size = size), native("x86_64", size = size))

    private fun assets(
        archives: List<ToolchainStrictJsonValue> = emptyList(),
        files: List<ToolchainStrictJsonValue> = emptyList(),
        links: List<ToolchainStrictJsonValue> = emptyList(),
    ) = obj("version" to "v1", "archives" to archives, "files" to files, "links" to links)

    private fun archive(id: String = "archive", assetPath: String = ARCHIVE_PATH, abi: String = "common", size: Long = 0) =
        obj("id" to id, "assetPath" to assetPath, "abi" to abi, "size" to size, "sha256" to HASH)

    private fun file(
        path: String = "data/file", abi: String = "common", size: Long = 0, sha256: String = HASH,
        source: ToolchainStrictJsonValue = obj("assetPath" to SOURCE),
    ) = obj("path" to path, "size" to size, "sha256" to sha256, "abi" to abi, "source" to source)

    private fun link(path: String, abi: String = "common", nativeFile: String = DRIVER) =
        obj("path" to path, "nativeFile" to nativeFile, "abi" to abi)

    private fun limits(vararg changes: Pair<String, Any?>) = changed(obj(
        "assetBytes" to TWO_GIB, "assetFiles" to 100_000, "stdinBytes" to 1_048_576,
        "argvCount" to 64, "argvBytes" to 16_384, "timeoutMs" to 120_000,
        "eventLineBytes" to 65_536, "retainedOutputBytes" to 131_072,
        "artifactBytes" to 33_554_432, "artifactFiles" to 64,
    ), *changes)

    private fun limitValue(limits: DeclaredToolchainLimits, key: String): Long = when (key) {
        "assetBytes" -> limits.assetBytes
        "assetFiles" -> limits.assetFiles
        "stdinBytes" -> limits.stdinBytes
        "argvCount" -> limits.argvCount
        "argvBytes" -> limits.argvBytes
        "timeoutMs" -> limits.timeoutMs
        "eventLineBytes" -> limits.eventLineBytes
        "retainedOutputBytes" -> limits.retainedOutputBytes
        "artifactBytes" -> limits.artifactBytes
        "artifactFiles" -> limits.artifactFiles
        else -> error("Unknown test key")
    }

    private fun obj(vararg members: Pair<String, Any?>): ToolchainStrictJsonValue.ObjectValue =
        ToolchainStrictJsonValue.ObjectValue(members.associateTo(LinkedHashMap()) { it.first to json(it.second) })

    private fun json(value: Any?): ToolchainStrictJsonValue = when (value) {
        null -> ToolchainStrictJsonValue.NullValue
        is ToolchainStrictJsonValue -> value
        is String -> ToolchainStrictJsonValue.StringValue(value)
        is Int -> ToolchainStrictJsonValue.IntegerValue(value.toLong())
        is Long -> ToolchainStrictJsonValue.IntegerValue(value)
        is Boolean -> ToolchainStrictJsonValue.BooleanValue(value)
        is List<*> -> ToolchainStrictJsonValue.ArrayValue(value.map { json(it) })
        is Map<*, *> -> ToolchainStrictJsonValue.ObjectValue(value.entries.associateTo(LinkedHashMap()) { (key, item) -> key as String to json(item) })
        else -> error("Unsupported test value")
    }

    private fun changed(value: ToolchainStrictJsonValue.ObjectValue, vararg changes: Pair<String, Any?>): ToolchainStrictJsonValue.ObjectValue {
        val members = value.members.toMutableMap()
        changes.forEach { (key, item) -> members[key] = json(item) }
        return ToolchainStrictJsonValue.ObjectValue(members)
    }

    private fun get(value: ToolchainStrictJsonValue, path: List<Any>): ToolchainStrictJsonValue {
        if (path.isEmpty()) return value
        val child = when (val key = path.first()) {
            is String -> (value as ToolchainStrictJsonValue.ObjectValue).members.getValue(key)
            is Int -> (value as ToolchainStrictJsonValue.ArrayValue).values[key]
            else -> error("Unsupported test path")
        }
        return get(child, path.drop(1))
    }

    private fun replace(value: ToolchainStrictJsonValue, path: List<Any>, replacement: ToolchainStrictJsonValue): ToolchainStrictJsonValue {
        if (path.isEmpty()) return replacement
        return when (val key = path.first()) {
            is String -> {
                val members = (value as ToolchainStrictJsonValue.ObjectValue).members.toMutableMap()
                members[key] = replace(members.getValue(key), path.drop(1), replacement)
                ToolchainStrictJsonValue.ObjectValue(members)
            }
            is Int -> {
                val values = (value as ToolchainStrictJsonValue.ArrayValue).values.toMutableList()
                values[key] = replace(values[key], path.drop(1), replacement)
                ToolchainStrictJsonValue.ArrayValue(values)
            }
            else -> error("Unsupported test path")
        }
    }

    private fun schemaPath(path: List<Any>): String = "$" + path.joinToString("") {
        when (it) { is String -> ".$it"; is Int -> "[$it]"; else -> error("Unsupported test path") }
    }

    private fun countNodes(value: ToolchainStrictJsonValue): Int = 1 + when (value) {
        is ToolchainStrictJsonValue.ObjectValue -> value.members.values.sumOf { countNodes(it) }
        is ToolchainStrictJsonValue.ArrayValue -> value.values.sumOf { countNodes(it) }
        else -> 0
    }

    private fun decoded(value: ToolchainStrictJsonValue): DecodedInstalledManifest {
        val result = ToolchainInstalledManifestDecoder.decode(value)
        assertTrue("Expected Decoded, got ${if (result is InstalledManifestDecodeResult.Rejected) "${result.reason} at ${result.location.path}" else result}",
            result is InstalledManifestDecodeResult.Decoded)
        return (result as InstalledManifestDecodeResult.Decoded).manifest
    }

    private fun reject(value: ToolchainStrictJsonValue, reason: InstalledManifestRejection, path: String): InstalledManifestDecodeResult.Rejected {
        val result = ToolchainInstalledManifestDecoder.decode(value)
        assertTrue("Expected Rejected at $path", result is InstalledManifestDecodeResult.Rejected)
        result as InstalledManifestDecodeResult.Rejected
        assertEquals(reason, result.reason)
        assertEquals(path, result.location.path)
        return result
    }

    private fun parserLimits() = ToolchainStrictJsonLimits(TOOLCHAIN_MANIFEST_MAX_BYTES.toInt(), 64, 1_048_576, true)

    private fun rawManifest(capabilities: String): String = """
        {"schema":1,"platform":"android","packageName":"$PACKAGE","languages":["dart"],
        "toolchainVersion":"1","capabilities":$capabilities,"actions":[],"commands":{},
        "driver":{"file":"$DRIVER","kind":"pie"},
        "nativeFiles":[{"file":"$DRIVER","abi":"arm64-v8a","kind":"pie","size":1,"sha256":"$HASH"},
        {"file":"$DRIVER","abi":"x86_64","kind":"pie","size":1,"sha256":"$HASH"}],
        "assets":{"version":"v1","archives":[],"files":[],"links":[]},
        "limits":{"assetBytes":2147483648,"assetFiles":100000,"stdinBytes":1048576,"argvCount":64,
        "argvBytes":16384,"timeoutMs":120000,"eventLineBytes":65536,"retainedOutputBytes":131072,
        "artifactBytes":33554432,"artifactFiles":64}}
    """.trimIndent()

    private companion object {
        const val PACKAGE = "com.azurekiln.qfli.dart.toolchain"
        const val DRIVER = "libqfli_toolchain.so"
        const val SOURCE = "qfli-toolchain/data/source"
        const val ARCHIVE_PATH = "qfli-toolchain/data/archive.zip"
        const val HASH = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
        const val TWO_GIB = 2_147_483_648L
    }
}
