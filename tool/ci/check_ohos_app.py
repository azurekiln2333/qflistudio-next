#!/usr/bin/env python3
"""Inspect unsigned OHOS HAP/APP pairs against source and native contracts.

App Pack may add pack.info, pack.res, and optional pac.json metadata at the
APP root. Bound the metadata and compare all HAP payload bytes.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import os
from pathlib import Path
import stat
import struct
import sys
import tempfile
import zipfile
import zlib

import check_git_payload as payload
from strip_ohos_signing import ProfileError, json5_to_json

ABI = "arm64-v8a"
MAX_ARCHIVE_BYTES = 512 * 1024 * 1024
MAX_DECODED_BYTES = 1024 * 1024 * 1024
MAX_ENTRIES = 20000
MAX_APP_METADATA_BYTES = 1024 * 1024
MAX_APP_METADATA_DEPTH = 64  # Count the outermost object/array as one container.
CHUNK = 1024 * 1024


class InspectionError(ValueError):
    """The package pair does not satisfy the unsigned release contract."""


def unique_object(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise InspectionError(f"duplicate JSON key: {key}")
        result[key] = value
    return result


def parse_json(data: bytes | str, label: str):
    def reject_nonstandard_constant(value):
        raise ValueError(f"non-standard JSON constant: {value}")

    try:
        return json.loads(data, object_pairs_hook=unique_object,
                          parse_constant=reject_nonstandard_constant)
    except InspectionError as error:
        raise InspectionError(f"{label}: {error}") from error
    except RecursionError as error:
        raise InspectionError(f"{label}: JSON nesting exceeds parser limit") from error
    except (ValueError, UnicodeError) as error:
        raise InspectionError(f"{label}: invalid JSON: {error}") from error


def read_json(data: bytes | str, label: str) -> dict:
    try:
        result = json.loads(data, object_pairs_hook=unique_object)
    except (ValueError, UnicodeError) as error:
        raise InspectionError(f"{label}: invalid JSON: {error}") from error
    if not isinstance(result, dict):
        raise InspectionError(f"{label}: expected a JSON object")
    return result


def check_metadata_json_depth(document: str, label: str) -> None:
    """Enforce the metadata container limit before invoking the JSON decoder.

    Count arrays and objects, but not delimiters in quoted/escaped text. The
    decoder still validates syntax; its recursion limit is not our depth policy.
    """
    depth = 0
    in_string = False
    escaped = False
    for char in document:
        if in_string:
            if escaped:
                escaped = False
            elif char == "\\":
                escaped = True
            elif char == '"':
                in_string = False
        elif char == '"':
            in_string = True
        elif char in "[{":
            depth += 1
            if depth > MAX_APP_METADATA_DEPTH:
                raise InspectionError(
                    f"{label}: JSON nesting exceeds {MAX_APP_METADATA_DEPTH} containers"
                )
        elif char in "]}":
            depth -= 1


def check_optional_app_metadata(archive, files, name: str, label: str) -> None:
    info = files.get(name)
    if info is None:
        return
    if not 0 < info.file_size <= MAX_APP_METADATA_BYTES:
        raise InspectionError(
            f"{label}/{name}: metadata must be nonempty and at most "
            f"{MAX_APP_METADATA_BYTES} bytes"
        )
    data = bytearray()
    with archive.open(info) as stream:
        while chunk := stream.read(min(CHUNK, MAX_APP_METADATA_BYTES + 1 - len(data))):
            data.extend(chunk)
            if len(data) > MAX_APP_METADATA_BYTES:
                raise InspectionError(
                    f"{label}/{name}: decoded metadata exceeds "
                    f"{MAX_APP_METADATA_BYTES} bytes"
                )
    if len(data) != info.file_size:
        raise InspectionError(f"{label}/{name}: decoded metadata size mismatch")
    try:
        document = data.decode("utf-8-sig")
    except UnicodeError as error:
        raise InspectionError(f"{label}/{name}: expected UTF-8 JSON metadata") from error
    check_metadata_json_depth(document, f"{label}/{name}")
    parse_json(document, f"{label}/{name}")


def check_profile(path: Path) -> None:
    profile = read_json(json5_to_json(path.read_text(encoding="utf-8-sig")), str(path))
    app = profile.get("app")
    if not isinstance(app, dict) or app.get("signingConfigs") != []:
        raise InspectionError("app.signingConfigs must be exactly []")
    products = app.get("products")
    if not isinstance(products, list) or not products:
        raise InspectionError("app.products must be a nonempty list")
    for product in products:
        if not isinstance(product, dict) or "signingConfig" in product:
            raise InspectionError("products must not reference a signingConfig")


def file_digest(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        while chunk := stream.read(CHUNK):
            digest.update(chunk)
    return digest.hexdigest()


def check_unsigned_layout(path: Path, archive: zipfile.ZipFile) -> None:
    """Reject signing blocks, prefixes and trailers outside ordinary ZIP records.

    OHOS signing inserts an opaque block before the central directory. A ZIP
    reader alone accepts that gap. Require contiguous local records instead.
    """
    position = 0
    with path.open("rb") as stream:
        for info in sorted(archive.infolist(), key=lambda item: item.header_offset):
            if info.header_offset != position:
                raise InspectionError(f"{path.name}: non-ZIP/signing bytes before {info.filename}")
            stream.seek(position)
            header = stream.read(30)
            if len(header) != 30:
                raise InspectionError(f"{path.name}: truncated local ZIP header")
            fields = struct.unpack("<4s5H3I2H", header)
            if fields[0] != b"PK\x03\x04" or fields[2] != info.flag_bits:
                raise InspectionError(f"{path.name}: inconsistent local ZIP header")
            name = stream.read(fields[9]).decode("utf-8" if fields[2] & 0x800 else "cp437")
            if name != info.filename or fields[3] != info.compress_type:
                raise InspectionError(f"{path.name}: local/central member mismatch")
            position += 30 + fields[9] + fields[10] + info.compress_size
            if fields[2] & 8:
                if (fields[6] not in (0, info.CRC)
                        or fields[7] not in (0, 0xFFFFFFFF, info.compress_size)
                        or fields[8] not in (0, 0xFFFFFFFF, info.file_size)):
                    raise InspectionError(f"{path.name}: inconsistent local ZIP sizes")
                stream.seek(position)
                descriptor = stream.read(24)
                prefix = 4 if descriptor.startswith(b"PK\x07\x08") else 0
                zip64 = (fields[7] == 0xFFFFFFFF or fields[8] == 0xFFFFFFFF
                         or info.compress_size > 0xFFFFFFFF or info.file_size > 0xFFFFFFFF)
                if zip64:
                    valid = (len(descriptor) >= prefix + 20
                             and struct.unpack("<IQQ", descriptor[prefix:prefix + 20])
                             == (info.CRC, info.compress_size, info.file_size))
                    width = 20
                else:
                    valid = (len(descriptor) >= prefix + 12
                             and struct.unpack("<III", descriptor[prefix:prefix + 12])
                             == (info.CRC, info.compress_size, info.file_size))
                    width = 12
                if not valid:
                    raise InspectionError(f"{path.name}: invalid ZIP data descriptor")
                position += prefix + width
            elif (fields[6] != info.CRC or fields[7] != info.compress_size
                  or fields[8] != info.file_size):
                raise InspectionError(f"{path.name}: local/central CRC or size mismatch")
        if position != archive.start_dir:
            raise InspectionError(f"{path.name}: signing or unexplained bytes before central directory")
        size = path.stat().st_size
        stream.seek(max(0, size - 65557))
        tail = stream.read()
        end = tail.rfind(b"PK\x05\x06")
        if end < 0 or len(tail) - end < 22:
            raise InspectionError(f"{path.name}: missing ZIP end record")
        record = struct.unpack("<4s4H2IH", tail[end:end + 22])
        if record[1] or record[2] or record[3] != record[4]:
            raise InspectionError(f"{path.name}: multi-disk ZIP is not supported")
        if end + 22 + record[7] != len(tail):
            raise InspectionError(f"{path.name}: trailing signing or unexplained bytes")
        if record[4] != len(archive.infolist()) or record[6] != archive.start_dir:
            raise InspectionError(f"{path.name}: inconsistent ZIP directory")
        central_end = size - len(tail) + end
        if record[5] + record[6] != central_end:
            raise InspectionError(f"{path.name}: unexplained central-directory bytes")


def zip_members(path: Path, archive: zipfile.ZipFile) -> dict[str, zipfile.ZipInfo]:
    if path.stat().st_size > MAX_ARCHIVE_BYTES:
        raise InspectionError(f"{path.name}: archive exceeds {MAX_ARCHIVE_BYTES} bytes")
    infos = archive.infolist()
    if not infos or len(infos) > MAX_ENTRIES:
        raise InspectionError(f"{path.name}: invalid ZIP member count")
    files, seen, prefixes = {}, set(), {}
    decoded = 0
    for info in infos:
        raw = info.filename
        name = raw[:-1] if info.is_dir() else raw
        parts = name.split("/")
        if (not name or raw != info.orig_filename or "\\" in name or ":" in name
                or any(ord(char) < 32 or ord(char) == 127 for char in name)
                or any(part in ("", ".", "..") for part in parts)):
            raise InspectionError(f"{path.name}: unsafe ZIP member {raw!r}")
        key = name.casefold()
        if key in seen:
            raise InspectionError(f"{path.name}: duplicate ZIP member {name!r}")
        seen.add(key)
        for count in range(1, len(parts) + 1):
            prefix = "/".join(parts[:count])
            folded = prefix.casefold()
            if folded in prefixes and prefixes[folded] != prefix:
                raise InspectionError(f"{path.name}: case-colliding ZIP member {name!r}")
            prefixes[folded] = prefix
        mode = stat.S_IFMT(info.external_attr >> 16)
        if mode not in (0, stat.S_IFDIR if info.is_dir() else stat.S_IFREG):
            raise InspectionError(f"{path.name}: non-regular ZIP member {name!r}")
        if info.flag_bits & 1:
            raise InspectionError(f"{path.name}: encrypted ZIP member {name!r}")
        if not info.is_dir():
            decoded += info.file_size
            if info.file_size > MAX_ARCHIVE_BYTES or decoded > MAX_DECODED_BYTES:
                raise InspectionError(f"{path.name}: decoded ZIP size exceeds limit")
            files[name] = info
    for name in files:
        if any("/".join(name.split("/")[:index]) in files
               for index in range(1, len(name.split("/")))):
            raise InspectionError(f"{path.name}: conflicting ZIP member {name!r}")
    check_unsigned_layout(path, archive)
    return files


def member_json(archive, files, name, label):
    if name not in files or not 0 < files[name].file_size <= 2 * CHUNK:
        raise InspectionError(f"{label}: missing, empty or oversized {name}")
    return read_json(archive.read(files[name]), f"{label}/{name}")


def identity(document: dict, expected: dict, label: str) -> None:
    app, module = document.get("app"), document.get("module")
    if not isinstance(app, dict) or any(app.get(key) != expected[key] for key in expected):
        raise InspectionError(f"{label}: bundle/version differs from expected source")
    if type(app.get("versionCode")) is not int:
        raise InspectionError(f"{label}: versionCode must be an integer")
    if not isinstance(module, dict) or (module.get("name"), module.get("type")) != ("entry", "entry"):
        raise InspectionError(f"{label}: expected the unique entry module of type entry")
    if app.get("debug") is True or module.get("debug") is True:
        raise InspectionError(f"{label}: debug payload in release package")
    if module.get("deliveryWithInstall") is not True or module.get("installationFree") is not False:
        raise InspectionError(f"{label}: entry delivery/install flags differ from the source module")


def check_pack_info(document: dict, expected: dict, label: str) -> None:
    summary = document.get("summary")
    app = summary.get("app") if isinstance(summary, dict) else None
    version = app.get("version") if isinstance(app, dict) else None
    if (not isinstance(app, dict) or app.get("bundleName") != expected["bundleName"]
            or not isinstance(version, dict) or type(version.get("code")) is not int
            or (version.get("name"), version.get("code"))
            != (expected["versionName"], expected["versionCode"])):
        raise InspectionError(f"{label}: pack.info bundle/version mismatch")
    modules = summary.get("modules")
    if not isinstance(modules, list) or len(modules) != 1 or not isinstance(modules[0], dict):
        raise InspectionError(f"{label}: pack.info must contain exactly one module")
    distro = modules[0].get("distro")
    if not isinstance(distro, dict) or (distro.get("moduleName"), distro.get("moduleType")) != ("entry", "entry"):
        raise InspectionError(f"{label}: pack.info must describe entry of type entry")
    packages = document.get("packages")
    if (not isinstance(packages, list) or len(packages) != 1
            or not isinstance(packages[0], dict)
            or packages[0].get("moduleType") != "entry"
            or packages[0].get("name") != "entry-default"):
        raise InspectionError(f"{label}: pack.info must list the default entry package")


def member_digests(archive, files):
    result = {}
    for name, info in sorted(files.items()):
        digest = hashlib.sha256()
        count = 0
        with archive.open(info) as stream:
            while chunk := stream.read(CHUNK):
                count += len(chunk)
                if count > info.file_size or count > MAX_ARCHIVE_BYTES:
                    raise InspectionError(f"oversized decoded member: {name}")
                digest.update(chunk)
        if count != info.file_size:
            raise InspectionError(f"truncated decoded member: {name}")
        result[name] = (count, digest.hexdigest())
    return result


def inspect_hap(path: Path, expected: dict, *, require_pack: bool = False) -> dict:
    with zipfile.ZipFile(path) as archive:
        files = zip_members(path, archive)
        identity(member_json(archive, files, "module.json", path.name), expected, path.name)
        if any(name.lower().endswith((".hap", ".hsp", ".app")) for name in files):
            raise InspectionError(f"{path.name}: nested module package inside entry HAP")
        abis = {name.split("/")[1] for name in files if name.startswith("libs/") and name.count("/") >= 2}
        if abis != {ABI}:
            raise InspectionError(f"{path.name}: ABI set {sorted(abis)} differs from [{ABI}]")
        for library in ("libflutter.so", "libapp.so", "libqfli_git.so"):
            if not files.get(f"libs/{ABI}/{library}") or files[f"libs/{ABI}/{library}"].file_size < 64:
                raise InspectionError(f"{path.name}: missing or truncated {library}")
        for name in files:
            if name.startswith("libs/") and name.endswith(".so"):
                with archive.open(files[name]) as stream:
                    header = stream.read(64)
                if (len(header) < 64 or header[5:7] != b"\x01\x01"
                        or int.from_bytes(header[16:18], "little") != 3):
                    raise InspectionError(f"{path.name}: {name} is not a little-endian ELF shared library")
                payload.check_elf(header, ABI)
        pack = None
        if "pack.info" in files or require_pack:
            pack = member_json(archive, files, "pack.info", path.name)
            check_pack_info(pack, expected, path.name)
        members = member_digests(archive, files)
    # Only validated packaging metadata is excluded, never code or resources.
    comparable = {key: value for key, value in members.items() if key != "pack.info"}
    encoded = json.dumps(comparable, ensure_ascii=True, sort_keys=True, separators=(",", ":")).encode()
    return {"members": comparable, "payload_sha256": hashlib.sha256(encoded).hexdigest(),
            "member_count": len(members), "pack_info": pack}


def inspect_pair(hap: Path, app: Path, profile: Path, app_config: Path,
                 bundle_name: str, version_name: str, contract: Path,
                 lock_path: Path, plugin_root: Path, cacert_sha256: str, nm: str) -> dict:
    check_profile(profile)
    source = read_json(json5_to_json(app_config.read_text(encoding="utf-8-sig")), str(app_config)).get("app")
    if not isinstance(source, dict):
        raise InspectionError("source app config has no app object")
    expected = {key: source.get(key) for key in ("bundleName", "versionName", "versionCode")}
    if (expected["bundleName"] != bundle_name or expected["versionName"] != version_name
            or type(expected["versionCode"]) is not int or expected["versionCode"] <= 0):
        raise InspectionError("source bundle/version does not match workflow expectations")
    for path in (hap, app):
        if not path.is_file() or path.is_symlink() or path.stat().st_size == 0:
            raise InspectionError(f"missing, empty or linked package: {path}")
        if path.name.lower().endswith(("-signed.hap", "-signed.app")):
            raise InspectionError(f"signed package filename: {path.name}")
    lock = payload.load_lock(lock_path, contract)
    if lock.get("apiVersion") != 3:
        raise InspectionError("qfli_git native API must remain 3")
    expected_ca = payload.lock_cacert(lock, plugin_root)
    if expected_ca != cacert_sha256.lower():
        raise InspectionError("configured CA digest differs from pinned plugin")
    standalone = inspect_hap(hap, expected)
    with zipfile.ZipFile(app) as archive:
        files = zip_members(app, archive)
        modules = [name for name in files if name.lower().endswith((".hap", ".hsp"))]
        if len(modules) != 1 or not modules[0].endswith(".hap") or "/" in modules[0]:
            raise InspectionError("APP must contain exactly one root entry HAP and no HSP")
        entry_name = modules[0]
        allowed_metadata = {"pack.info", "pack.res", "pac.json"}
        unexplained = sorted(set(files) - {entry_name} - allowed_metadata)
        if unexplained:
            shown = [repr(name[:160] + ("…" if len(name) > 160 else ""))
                     for name in unexplained[:20]]
            omitted = len(unexplained) - len(shown)
            suffix = f"; {omitted} more omitted" if omitted else ""
            raise InspectionError(
                "APP contains unexplained or signing members outside entry HAP and metadata: "
                + ", ".join(shown) + suffix
            )
        if "pack.res" in files and (files["pack.res"].file_size == 0
                                     or files["pack.res"].file_size > 16 * 1024 * 1024):
            raise InspectionError("APP pack.res is empty or oversized")
        check_optional_app_metadata(archive, files, "pac.json", app.name)
        pack = member_json(archive, files, "pack.info", app.name)
        check_pack_info(pack, expected, app.name)
        member_digests(archive, files)
        with tempfile.TemporaryDirectory(prefix="qfli-ohos-app-") as work:
            nested = Path(work) / "entry.hap"
            with archive.open(files[entry_name]) as source_stream, nested.open("xb") as destination:
                while chunk := source_stream.read(CHUNK):
                    destination.write(chunk)
            inside = inspect_hap(nested, expected, require_pack=True)
            if inside["pack_info"] != pack:
                raise InspectionError("nested pack.info differs from outer APP pack.info")
            if standalone["members"] != inside["members"]:
                raise InspectionError("standalone and APP entry HAP decoded member digests differ")
            for package in (hap, nested):
                payload.check("ohos", package, ABI, contract, expected_ca, nm, lock)
    return {"schema": 1, "bundleName": bundle_name, "versionName": version_name,
            "versionCode": expected["versionCode"], "module": "entry", "abi": ABI,
            "appEntry": entry_name, "hapSha256": file_digest(hap),
            "appSha256": file_digest(app), "payloadSha256": standalone["payload_sha256"],
            "hapMembers": standalone["member_count"], "appHapMembers": inside["member_count"],
            "gitNativeApi": 3, "gitCacertSha256": expected_ca, "signingConfigs": [],
            "unsignedZipLayout": True}


def main(argv=None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--profile", required=True, type=Path)
    parser.add_argument("--check-profile-only", action="store_true")
    for name in ("hap", "app", "app-config", "contract", "lock", "plugin-root", "report"):
        parser.add_argument(f"--{name}", type=Path)
    for name in ("bundle-name", "version-name", "cacert-sha256", "nm"):
        parser.add_argument(f"--{name}")
    args = parser.parse_args(argv)
    if not args.check_profile_only:
        for name in ("hap", "app", "app_config", "contract", "lock", "plugin_root",
                     "bundle_name", "version_name", "cacert_sha256", "nm"):
            if getattr(args, name) is None:
                parser.error(f"--{name.replace('_', '-')} is required for package inspection")
    try:
        if args.check_profile_only:
            check_profile(args.profile)
            print("PASS app.signingConfigs=[]; no product signing identity")
            return 0
        if not Path(args.nm).is_file() or not os.access(args.nm, os.X_OK):
            raise InspectionError(f"llvm-nm is missing or not executable: {args.nm}")
        if args.report and args.report.resolve() in {
            value.resolve() for value in (args.hap, args.app, args.profile, args.app_config,
                                          args.contract, args.lock)
        }:
            raise InspectionError("report path must not overwrite an inspection input")
        facts = inspect_pair(args.hap, args.app, args.profile, args.app_config,
                             args.bundle_name, args.version_name, args.contract,
                             args.lock, args.plugin_root, args.cacert_sha256, args.nm)
        if args.report:
            with args.report.open("x", encoding="utf-8", newline="\n") as stream:
                json.dump(facts, stream, indent=2, sort_keys=True)
                stream.write("\n")
        print("PASS OHOS unsigned HAP+APP: " + json.dumps(facts, sort_keys=True))
        return 0
    except (InspectionError, payload.PayloadError, ProfileError, OSError, ValueError,
            RuntimeError, UnicodeError, zipfile.BadZipFile, struct.error, zlib.error) as error:
        print(f"check_ohos_app: {error}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
