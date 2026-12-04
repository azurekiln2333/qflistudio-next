"""Hosted regressions for unsigned OHOS HAP/APP packaging.

Fixtures model OpenHarmony pack.info and merged module.json, not a hand-built
alternative APP layout. Package fixtures mock llvm-nm symbol output; focused
metadata tests also inject decoder and resource-limit failures. The native
payload, contract, CA, ZIP and digest checks execute unchanged.
"""
from __future__ import annotations

import contextlib
import hashlib
import io
import json
from pathlib import Path
import stat
import struct
import sys
import tempfile
import unittest
from unittest import mock
import warnings
import zipfile
import zlib

sys.path.insert(0, str(Path(__file__).resolve().parent))
import check_git_payload as payload
import check_ohos_app as inspector

BUNDLE = "com.azurekiln.qflistudio"
VERSION = "5.0.14"
CODE = 5000014
CA = b"test CA bundle\n"
EXPORTS = ["qg_api_version", "qg_clone_with_progress"]


def elf(machine=183):
    header = bytearray(64)
    header[:7] = b"\x7fELF\x02\x01\x01"
    header[16:20] = struct.pack("<HH", 3, machine)
    return bytes(header)


def zip_bytes(entries, compression=zipfile.ZIP_DEFLATED, date=(2026, 1, 1, 0, 0, 0)):
    output = io.BytesIO()
    with warnings.catch_warnings():
        warnings.simplefilter("ignore", UserWarning)
        with zipfile.ZipFile(output, "w", compression=compression) as archive:
            for name, value in entries:
                info = name if isinstance(name, zipfile.ZipInfo) else zipfile.ZipInfo(name, date)
                info.compress_type = compression
                archive.writestr(info, value)
    return output.getvalue()


class PackageFixture:
    def __init__(self, root):
        self.root = root
        self.hap = root / "entry-default-unsigned.hap"
        self.app = root / "ohos-default-unsigned.app"
        self.profile = root / "build-profile.json5"
        self.app_config = root / "source-app.json5"
        self.contract = root / "native_contract.json"
        self.plugin = root / "plugin"
        (self.plugin / "assets").mkdir(parents=True)
        (self.plugin / "assets/cacert.pem").write_bytes(CA)
        self.profile.write_text(json.dumps({"app": {"signingConfigs": [], "products": [{"name": "default"}]}}))
        self.expected = {"bundleName": BUNDLE, "versionName": VERSION, "versionCode": CODE}
        self.app_config.write_text(json.dumps({"app": self.expected}))
        self.contract.write_text(json.dumps({"apiVersion": 3, "requiredExports": EXPORTS}))
        self.lock = self.plugin / "native_libs.lock.json"
        self.lock.write_text(json.dumps({"schemaVersion": 2, "apiVersion": 3,
                                         "requiredExports": EXPORTS,
                                         "contractSha256": hashlib.sha256(self.contract.read_bytes()).hexdigest()}))
        self.module = {"app": dict(self.expected),
                       "module": {"name": "entry", "type": "entry",
                                  "deliveryWithInstall": True, "installationFree": False}}
        self.pack = {"summary": {"app": {"bundleName": BUNDLE, "version": {"name": VERSION, "code": CODE}},
                                 "modules": [{"distro": {"moduleName": "entry", "moduleType": "entry"}}]},
                     "packages": [{"name": "entry-default", "moduleType": "entry"}]}
        self.entries = [("module.json", json.dumps(self.module).encode()),
                        ("libs/arm64-v8a/libflutter.so", elf()),
                        ("libs/arm64-v8a/libapp.so", elf()),
                        ("libs/arm64-v8a/libqfli_git.so", elf()),
                        ("resources/rawfile/flutter_assets/packages/qfli_git/assets/cacert.pem", CA),
                        ("ets/modules.abc", b"compiled entry program")]
        self.save()

    def nested_hap_bytes(self, nested=None):
        nested = list(self.entries if nested is None else nested)
        nested.append(("pack.info", json.dumps(self.pack).encode()))
        return zip_bytes(nested, compression=zipfile.ZIP_STORED, date=(2026, 2, 2, 0, 0, 0))

    def save(self, standalone=None, nested=None, outer=None, standalone_pack=False, metadata=()):
        standalone = list(self.entries if standalone is None else standalone)
        if standalone_pack:
            standalone.append(("pack.info", json.dumps(self.pack).encode()))
        self.hap.write_bytes(zip_bytes(standalone))
        nested_bytes = self.nested_hap_bytes(nested)
        self.app.write_bytes(zip_bytes(outer if outer is not None else [
            ("entry-default-unsigned.hap", nested_bytes),
            ("pack.info", json.dumps(self.pack).encode()),
        ] + list(metadata)))

    def inspect(self):
        return inspector.inspect_pair(self.hap, self.app, self.profile, self.app_config,
                                      BUNDLE, VERSION, self.contract, self.lock, self.plugin,
                                      hashlib.sha256(CA).hexdigest(), "/hosted/llvm-nm")


class OhosAppTests(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name)
        self.fixture = PackageFixture(self.root)
        self.symbols = mock.patch.object(payload, "defined_symbols", return_value=set(EXPORTS))
        self.mock_symbols = self.symbols.start()
        self.addCleanup(self.symbols.stop)

    def assert_invalid(self, text):
        with self.assertRaises((inspector.InspectionError, payload.PayloadError, zipfile.BadZipFile)) as caught:
            self.fixture.inspect()
        self.assertIn(text, str(caught.exception))

    def test_different_zip_compression_and_added_pack_info_preserve_payload(self):
        facts = self.fixture.inspect()
        self.assertEqual(facts["abi"], "arm64-v8a")
        self.assertEqual(facts["versionCode"], CODE)
        self.assertEqual(facts["appEntry"], "entry-default-unsigned.hap")
        self.assertEqual(facts["appHapMembers"], facts["hapMembers"] + 1)
        self.assertEqual(len(facts["payloadSha256"]), 64)
        self.assertNotEqual(facts["hapSha256"], facts["appSha256"])
        self.assertEqual(self.mock_symbols.call_count, 2)

    def test_standalone_pack_info_is_validated(self):
        self.fixture.save(standalone_pack=True)
        self.assertEqual(self.fixture.inspect()["bundleName"], BUNDLE)

    def test_unsafe_member_names_fail_in_both_haps(self):
        for name in ("../outside", "/absolute", "a//b", "a/./b", "a\\b", "C:/escape", "a\x00b"):
            with self.subTest(name=name):
                # ZIP writers truncate NUL; use a control byte retained in the fixture.
                name = name.replace("\x00", "\x01")
                self.fixture.save(standalone=self.fixture.entries + [(name, b"x")])
                self.assert_invalid("unsafe ZIP member")

    def test_unsafe_outer_member_fails(self):
        self.fixture.save(outer=[("../entry.hap", b"x"), ("pack.info", b"{}")])
        self.assert_invalid("unsafe ZIP member")

    def test_duplicate_hap_member_fails(self):
        self.fixture.save(standalone=self.fixture.entries + [self.fixture.entries[0]])
        self.assert_invalid("duplicate ZIP member")

    def test_duplicate_outer_entry_fails(self):
        self.fixture.save(outer=[("entry.hap", b"x"), ("entry.hap", b"x"), ("pack.info", b"{}")])
        self.assert_invalid("duplicate ZIP member")

    def test_case_colliding_prefix_fails(self):
        self.fixture.save(standalone=self.fixture.entries + [("Assets/a", b"x"), ("assets/b", b"x")])
        self.assert_invalid("case-colliding ZIP member")

    def test_file_directory_collision_fails(self):
        self.fixture.save(standalone=self.fixture.entries + [("extra", b"x"), ("extra/a", b"x")])
        self.assert_invalid("conflicting ZIP member")

    def test_symlink_zip_member_fails(self):
        link = zipfile.ZipInfo("linked")
        link.create_system = 3
        link.external_attr = (stat.S_IFLNK | 0o777) << 16
        self.fixture.save(standalone=self.fixture.entries + [(link, b"target")])
        self.assert_invalid("non-regular ZIP member")

    def test_duplicate_json_keys_fail(self):
        entries = [(name, b'{"app":{},"app":{}}' if name == "module.json" else value)
                   for name, value in self.fixture.entries]
        self.fixture.save(standalone=entries)
        self.assert_invalid("duplicate JSON key")

    def test_extra_hsp_fails(self):
        self.fixture.save(outer=[("entry.hap", b"x"), ("library.hsp", b"x"), ("pack.info", b"{}")])
        self.assert_invalid("exactly one root entry HAP and no HSP")

    def test_optional_root_pac_json_preserves_payload_and_native_checks(self):
        baseline = self.fixture.inspect()
        # The upstream option defines a filename, not a privacy-manifest schema.
        for pac in (b'{"toolMetadata":{"value":true}}', b'["opaque metadata",true]',
                    b"{}", b"\xef\xbb\xbf{}"):
            with self.subTest(pac=pac):
                self.mock_symbols.reset_mock()
                self.fixture.save(metadata=[("pac.json", pac)])
                facts = self.fixture.inspect()
                self.assertEqual(facts["payloadSha256"], baseline["payloadSha256"])
                self.assertEqual(facts["hapSha256"], baseline["hapSha256"])
                self.assertNotEqual(facts["appSha256"], baseline["appSha256"])
                self.assertEqual(facts["abi"], "arm64-v8a")
                self.assertEqual(self.mock_symbols.call_count, 2)

    def test_optional_root_pac_json_must_be_valid_unique_json(self):
        cases = (
            (b"", "metadata must be nonempty"),
            (b" ", "pac.json: invalid JSON"),
            (b"{not-json}", "pac.json: invalid JSON"),
            (b"{} trailing", "pac.json: invalid JSON"),
            (b'{"value":[}', "pac.json: invalid JSON"),
            (b'{"value":"unterminated}', "pac.json: invalid JSON"),
            (b'{"key":1,"key":2}', "pac.json: duplicate JSON key"),
            (b'{"nested":{"key":1,"key":2}}', "pac.json: duplicate JSON key"),
            (b'{"value":NaN}', "non-standard JSON constant"),
            (b'{"value":Infinity}', "non-standard JSON constant"),
            (b'{"value":-Infinity}', "non-standard JSON constant"),
            (bytes([255]), "pac.json: expected UTF-8 JSON metadata"),
            ("{}".encode("utf-16"), "pac.json: expected UTF-8 JSON metadata"),
        )
        for pac, error in cases:
            with self.subTest(pac=pac):
                self.fixture.save(metadata=[("pac.json", pac)])
                self.assert_invalid(error)

    def test_optional_root_pac_json_container_depth_boundary(self):
        limit = inspector.MAX_APP_METADATA_DEPTH
        self.assertEqual(limit, 64)
        baseline = self.fixture.inspect()
        for container in ("arrays", "objects", "mixed"):
            for depth in (limit - 1, limit, limit + 1):
                with self.subTest(container=container, depth=depth):
                    document = b"null"
                    for level in range(depth):
                        if container == "arrays" or (container == "mixed" and level % 2 == 0):
                            document = b"[" + document + b"]"
                        else:
                            document = b'{"nested":' + document + b"}"
                    self.fixture.save(metadata=[("pac.json", document)])
                    self.mock_symbols.reset_mock()
                    if depth <= limit:
                        facts = self.fixture.inspect()
                        self.assertEqual(facts["payloadSha256"], baseline["payloadSha256"])
                        self.assertEqual(self.mock_symbols.call_count, 2)
                    else:
                        self.assert_invalid(f"pac.json: JSON nesting exceeds {limit} containers")
                        self.mock_symbols.assert_not_called()

    def test_optional_root_pac_json_excessive_depth_fails_before_decoder(self):
        # Reproduce the hosted Python 3.13 case without relying on its parser limit.
        self.fixture.save(metadata=[("pac.json", b"[" * 1100 + b"]" * 1100)])
        with mock.patch.object(inspector, "parse_json") as decoder:
            self.assert_invalid(
                f"pac.json: JSON nesting exceeds {inspector.MAX_APP_METADATA_DEPTH} containers"
            )
        decoder.assert_not_called()
        self.mock_symbols.assert_not_called()

    def test_optional_root_pac_json_quoted_delimiters_do_not_count_as_nesting(self):
        baseline = self.fixture.inspect()
        document = json.dumps({
            "[{" * 128: "}]" * 128,
            "escaped_quotes": '"[{' * 128,
            "backslashes_before_quote": "\\" * 3 + '"[{' * 128,
            "trailing_backslash": "[{" * 128 + "\\",
        }).encode()
        # The outer arrays plus this object reach exactly the container limit.
        wrappers = inspector.MAX_APP_METADATA_DEPTH - 1
        document = b"[" * wrappers + document + b"]" * wrappers
        self.fixture.save(metadata=[("pac.json", document)])
        self.mock_symbols.reset_mock()
        facts = self.fixture.inspect()
        self.assertEqual(facts["payloadSha256"], baseline["payloadSha256"])
        self.assertEqual(self.mock_symbols.call_count, 2)

    def test_metadata_decoder_recursion_error_is_labeled(self):
        with mock.patch.object(inspector.json, "loads", side_effect=RecursionError("decoder limit")):
            with self.assertRaises(inspector.InspectionError) as caught:
                inspector.parse_json("[]", "test.app/pac.json")
        self.assertEqual(str(caught.exception), "test.app/pac.json: JSON nesting exceeds parser limit")

    def test_optional_root_pac_json_size_boundary(self):
        with mock.patch.object(inspector, "MAX_APP_METADATA_BYTES", 8):
            self.fixture.save(metadata=[("pac.json", b"{}" + b" " * 6)])
            self.assertEqual(self.fixture.inspect()["abi"], "arm64-v8a")
            self.fixture.save(metadata=[("pac.json", b"{}" + b" " * 7)])
            self.assert_invalid("metadata must be nonempty and at most 8 bytes")

    def test_pac_json_is_only_accepted_at_root_with_exact_name(self):
        for name in ("metadata/pac.json", "PAC.json", "pac.JSON", "pac.json.bin"):
            with self.subTest(name=name):
                self.fixture.save(metadata=[(name, b"{}")])
                self.assert_invalid(repr(name))

    def test_duplicate_and_case_colliding_pac_json_members_fail(self):
        for names in (("pac.json", "pac.json"), ("pac.json", "PAC.json")):
            with self.subTest(names=names):
                self.fixture.save(metadata=[(names[0], b"{}"), (names[1], b"{}")])
                self.assert_invalid("duplicate ZIP member")

    def test_symlink_pac_json_fails(self):
        link = zipfile.ZipInfo("pac.json")
        link.create_system = 3
        link.external_attr = (stat.S_IFLNK | 0o777) << 16
        self.fixture.save(metadata=[(link, b"{}")])
        self.assert_invalid("non-regular ZIP member")

    def test_optional_metadata_stream_enforces_decoded_size(self):
        with mock.patch.object(inspector, "MAX_APP_METADATA_BYTES", 8), \
                mock.patch.object(inspector, "CHUNK", 3):
            info = mock.Mock(file_size=1)
            archive = mock.Mock()
            archive.open.return_value = io.BytesIO(b'{"value":true}')
            with self.assertRaisesRegex(inspector.InspectionError, "decoded metadata exceeds 8 bytes"):
                inspector.check_optional_app_metadata(archive, {"pac.json": info},
                                                      "pac.json", "test.app")

    def test_pac_json_does_not_allow_other_root_payloads_or_signing_files(self):
        for name in ("unexpected.bin", "encrypt.json", "release.p7b", "release.cer",
                     "release.pem", "another.app"):
            with self.subTest(name=name):
                self.fixture.save(metadata=[("pac.json", b"{}"), (name, b"x")])
                self.assert_invalid(repr(name))

    def test_pac_json_inside_entry_hap_is_not_excluded_from_payload_equality(self):
        self.fixture.save(nested=self.fixture.entries + [("pac.json", b"{}")],
                          metadata=[("pac.json", b"{}")])
        self.assert_invalid("decoded member digests differ")

    def test_root_pac_json_does_not_bypass_nested_hap_or_abi_validation(self):
        changed = [(name, b"changed" if name == "ets/modules.abc" else value)
                   for name, value in self.fixture.entries]
        self.fixture.save(nested=changed, metadata=[("pac.json", b"{}")])
        self.assert_invalid("decoded member digests differ")
        x64 = self.fixture.entries + [("libs/x86_64/libflutter.so", elf(62))]
        self.fixture.save(standalone=x64, nested=x64, metadata=[("pac.json", b"{}")])
        self.assert_invalid("ABI set")

    def test_root_pac_json_does_not_bypass_unsigned_layout(self):
        self.fixture.save(metadata=[("pac.json", b"{}")])
        with self.fixture.app.open("ab") as stream:
            stream.write(b"unexpected signature")
        self.assert_invalid("trailing signing")

    def test_root_pac_json_does_not_bypass_nested_hap_signing_check(self):
        nested = self.fixture.nested_hap_bytes() + b"unexpected signature"
        self.fixture.save(outer=[
            ("entry-default-unsigned.hap", nested),
            ("pack.info", json.dumps(self.fixture.pack).encode()),
            ("pac.json", b"{}"),
        ])
        self.assert_invalid("trailing signing or unexplained bytes")

    def test_extra_hap_fails(self):
        self.fixture.save(outer=[("entry.hap", b"x"), ("feature.hap", b"x"), ("pack.info", b"{}")])
        self.assert_invalid("exactly one root entry HAP and no HSP")

    def test_hap_cannot_be_hidden_in_subdirectory(self):
        self.fixture.save(outer=[("modules/entry.hap", b"x"), ("pack.info", b"{}")])
        self.assert_invalid("exactly one root entry HAP and no HSP")

    def test_unexplained_outer_payload_fails(self):
        self.fixture.save(outer=[("entry.hap", b"x"), ("pack.info", b"{}"), ("unexpected.bin", b"x")])
        self.assert_invalid("unexpected.bin")

    def test_missing_outer_pack_info_fails(self):
        self.fixture.save(outer=[("entry.hap", b"x")])
        self.assert_invalid("missing, empty or oversized pack.info")

    def test_mismatched_bundle_version_and_entry_fail(self):
        for target, key, value in (("app", "bundleName", "com.other.app"),
                                   ("app", "versionName", "5.0.13"),
                                   ("app", "versionCode", CODE - 1),
                                   ("app", "versionCode", True),
                                   ("module", "name", "feature"),
                                   ("module", "type", "feature")):
            with self.subTest(target=target, key=key):
                module = json.loads(json.dumps(self.fixture.module))
                module[target][key] = value
                entries = [(name, json.dumps(module).encode() if name == "module.json" else data)
                           for name, data in self.fixture.entries]
                self.fixture.save(nested=entries)
                self.assert_invalid("bundle/version" if target == "app" else "unique entry")

    def test_source_version_must_match_workflow(self):
        self.fixture.app_config.write_text(json.dumps({"app": dict(self.fixture.expected, versionName="5.0.13")}))
        self.assert_invalid("source bundle/version")

    def test_wrong_pack_info_version_fails(self):
        self.fixture.pack["summary"]["app"]["version"]["code"] -= 1
        self.fixture.save()
        self.assert_invalid("pack.info bundle/version")

    def test_pack_info_cannot_claim_extra_modules(self):
        self.fixture.pack["summary"]["modules"].append({"distro": {"moduleName": "feature"}})
        self.fixture.save()
        self.assert_invalid("exactly one module")

    def test_changed_code_bytes_fail(self):
        entries = [(name, b"different program" if name == "ets/modules.abc" else value)
                   for name, value in self.fixture.entries]
        self.fixture.save(nested=entries)
        self.assert_invalid("decoded member digests differ")

    def test_changed_member_set_fails(self):
        self.fixture.save(nested=self.fixture.entries + [("extra.dat", b"x")])
        self.assert_invalid("decoded member digests differ")

    def test_x64_payload_is_rejected_even_if_both_packages_match(self):
        entries = self.fixture.entries + [("libs/x86_64/libflutter.so", elf(62))]
        self.fixture.save(standalone=entries, nested=entries)
        self.assert_invalid("ABI set")

    def test_wrong_arm64_elf_machine_fails(self):
        entries = [(name, elf(62) if name.endswith("libapp.so") else value)
                   for name, value in self.fixture.entries]
        self.fixture.save(standalone=entries, nested=entries)
        self.assert_invalid("machine is")

    def test_missing_flutter_runtime_fails(self):
        entries = [(name, value) for name, value in self.fixture.entries if not name.endswith("libflutter.so")]
        self.fixture.save(standalone=entries, nested=entries)
        self.assert_invalid("missing or truncated libflutter.so")

    def test_missing_native_exports_still_fail(self):
        self.mock_symbols.return_value = {EXPORTS[0]}
        self.assert_invalid("lacks required exports")

    def test_changed_native_ca_still_fails(self):
        entries = [(name, b"wrong CA" if name.endswith("cacert.pem") else value)
                   for name, value in self.fixture.entries]
        self.fixture.save(standalone=entries, nested=entries)
        self.assert_invalid("SHA-256 is")

    def test_native_lock_api_cannot_be_downgraded(self):
        contract = {"apiVersion": 2, "requiredExports": EXPORTS}
        self.fixture.contract.write_text(json.dumps(contract))
        lock = json.loads(self.fixture.lock.read_text())
        lock.update(apiVersion=2, contractSha256=hashlib.sha256(self.fixture.contract.read_bytes()).hexdigest())
        self.fixture.lock.write_text(json.dumps(lock))
        self.assert_invalid("native API must remain 3")

    def test_signing_configs_must_remain_empty(self):
        for app in ({"products": [{}]}, {"signingConfigs": [{"name": "release"}], "products": [{}]},
                    {"signingConfigs": [], "products": [{"signingConfig": "release"}]}):
            with self.subTest(app=app):
                self.fixture.profile.write_text(json.dumps({"app": app}))
                self.assert_invalid("signingConfig")

    def test_profile_check_is_read_only_and_accepts_supported_json5(self):
        text = "{\n// runner must not rewrite this\n'app': {'signingConfigs': [], 'products': [{'name': 'default',}],},}\n"
        self.fixture.profile.write_text(text)
        inspector.check_profile(self.fixture.profile)
        self.assertEqual(self.fixture.profile.read_text(), text)

    def test_signed_filename_fails(self):
        signed = self.root / "entry-default-signed.hap"
        self.fixture.hap.rename(signed)
        self.fixture.hap = signed
        self.assert_invalid("signed package filename")

    def test_appended_signing_bytes_fail(self):
        with self.fixture.app.open("ab") as stream:
            stream.write(b"unexpected signature")
        self.assert_invalid("trailing signing")

    def test_signing_block_before_central_directory_fails(self):
        data = self.fixture.hap.read_bytes()
        end = data.rfind(b"PK\x05\x06")
        central = struct.unpack_from("<I", data, end + 16)[0]
        block = b"opaque signing block"
        changed = bytearray(data[:central] + block + data[central:])
        struct.pack_into("<I", changed, end + len(block) + 16, central + len(block))
        self.fixture.hap.write_bytes(changed)
        self.assert_invalid("signing or unexplained bytes")

    def test_corrupt_member_crc_fails(self):
        data = bytearray(self.fixture.hap.read_bytes())
        with zipfile.ZipFile(io.BytesIO(data)) as archive:
            info = archive.getinfo("ets/modules.abc")
            offset = info.header_offset
            name_len, extra_len = struct.unpack_from("<HH", data, offset + 26)
            data[offset + 30 + name_len + extra_len] ^= 0xFF
        self.fixture.hap.write_bytes(data)
        with self.assertRaises((zipfile.BadZipFile, RuntimeError, inspector.InspectionError, OSError, zlib.error)):
            self.fixture.inspect()

    def test_file_digest_uses_chunked_sha256(self):
        data = b"payload across several reads"
        path = self.root / "digest-input"
        path.write_bytes(data)
        with mock.patch.object(inspector, "CHUNK", 3):
            self.assertEqual(inspector.file_digest(path), hashlib.sha256(data).hexdigest())
        self.assertNotIn("hashlib.file_digest", Path(inspector.__file__).read_text())

    def test_streamed_zip_data_descriptors_pass(self):
        class NonSeeking(io.BytesIO):
            def seekable(self):
                return False

            def seek(self, *args):
                raise io.UnsupportedOperation("stream is not seekable")

        output = NonSeeking()
        with zipfile.ZipFile(output, "w", compression=zipfile.ZIP_DEFLATED) as archive:
            for name, value in self.fixture.entries:
                archive.writestr(name, value)
        self.fixture.hap.write_bytes(output.getvalue())
        self.assertEqual(self.fixture.inspect()["abi"], "arm64-v8a")

    def test_entry_delivery_flags_are_checked(self):
        module = json.loads(json.dumps(self.fixture.module))
        module["module"]["deliveryWithInstall"] = False
        entries = [(name, json.dumps(module).encode() if name == "module.json" else value)
                   for name, value in self.fixture.entries]
        self.fixture.save(nested=entries)
        self.assert_invalid("delivery/install flags")

    def test_cli_profile_only(self):
        with contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(inspector.main(["--profile", str(self.fixture.profile), "--check-profile-only"]), 0)

    def test_missing_package_is_failure(self):
        self.fixture.app.unlink()
        self.assert_invalid("missing, empty or linked package")

    def test_decoded_size_limit_is_enforced(self):
        with mock.patch.object(inspector, "MAX_DECODED_BYTES", 64):
            self.assert_invalid("decoded ZIP size exceeds limit")


class WorkflowContractTests(unittest.TestCase):
    def test_workflow_uses_arm64_flutter_wrapper_for_both_packages(self):
        source = (Path(__file__).resolve().parents[2] / ".github/workflows/app-installers.yml").read_text()
        ohos = source.split("\n  ohos:\n", 1)[1].split("\n  publish-release:\n", 1)[0]
        self.assertIn("TARGET_PLATFORM=ohos-arm64", ohos)
        self.assertIn('--target-platform "$TARGET_PLATFORM"', ohos)
        self.assertIn('--dart-define="QFLI_GITHUB_CLIENT_ID=$QFLI_GITHUB_CLIENT_ID"', ohos)
        self.assertIn('flutter build hap "${build_args[@]}"', ohos)
        self.assertIn('flutter build app "${build_args[@]}"', ohos)
        self.assertNotIn("hvigorw --mode project", ohos)
        self.assertIn('"$RUNNER_TEMP/package/$hap_name" "$RUNNER_TEMP/package/$app_name"', ohos)
        self.assertEqual(ohos.count("bash tool/ci/stage_artifact.sh"), 1)
        self.assertIn("check_ohos_app.py", ohos)
        self.assertIn("check_git_payload.py", ohos)
        self.assertIn("plugin_provenance.py --require-release-ready", ohos)
        self.assertIn("--check-profile-only", ohos)
        self.assertNotIn("strip_ohos_signing.py ohos/", ohos)
        self.assertIn("qflistudio-${{ env.APP_VERSION }}-ohos-arm64", ohos)
        self.assertIn("QFLIStudioN-$APP_VERSION-ohos-arm64-unsigned.app", ohos)


if __name__ == "__main__":
    unittest.main()
