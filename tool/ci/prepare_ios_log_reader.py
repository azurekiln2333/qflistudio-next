#!/usr/bin/env python3
"""Apply a pinned, simulator-only Flutter tool workaround on hosted runners.

Flutter issue 181771 describes the async onListen/startApp ordering race.
This does not change the engine, plugin fixture, or packaged applications.
Restore the source and invalidate the tool snapshot before SDK cache saving.
"""

import argparse
import hashlib
import os
from pathlib import Path
import subprocess


REVISION = "ab2912035e160d9cad6306df307576da6128ebdb"
SOURCE = "packages/flutter_tools/lib/src/ios/simulators.dart"
BLOB = "1971dda0d9ac300d57be248e4ec3bae7ab3f327a"


def replace_once(text, old, new):
    if text.count(old) != 1:
        raise RuntimeError(f"expected one pinned source match: {old!r}")
    return text.replace(old, new, 1)


def patched_source(original):
    text = original.decode("utf-8")
    text = replace_once(
        text,
        """    if (debuggingOptions.debuggingEnabled) {
      vmServiceDiscovery = ProtocolDiscovery.vmService(
        getLogReader(app: package),""",
        """    if (debuggingOptions.debuggingEnabled) {
      final DeviceLogReader logReader = getLogReader(app: package);
      vmServiceDiscovery = ProtocolDiscovery.vmService(
        logReader,""",
    )
    text = replace_once(
        text,
        """        logger: globals.logger,
      );
    }

    // Launch the updated application in the simulator.""",
        """        logger: globals.logger,
      );
      // The broadcast onListen callback cannot await process initialization.
      // Share that initialization and await it before the app can emit its URI.
      // https://github.com/flutter/flutter/issues/181771
      if (logReader is _IOSSimulatorLogReader) {
        try {
          await logReader._start();
          globals.printTrace('[qfli-ios] Log reader initialized before app launch');
        } on Exception catch (error) {
          await vmServiceDiscovery.cancel();
          globals.printError('Simulator log reader initialization failed: $error');
          return LaunchResult.failed();
        }
      }
    }

    // Launch the updated application in the simulator.""",
    )
    text = replace_once(
        text,
        "  Future<void> _start() async {\n",
        """  Future<void>? _startFuture;

  Future<void> _start() => _startFuture ??= _startLogging();

  Future<void> _startLogging() async {
""",
    )
    text = replace_once(
        text,
        "  void _stop() {\n    _deviceProcess?.kill();",
        "  void _stop() {\n    _startFuture = null;\n    _deviceProcess?.kill();",
    )
    return text.encode("utf-8")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--sdk-root", type=Path, required=True)
    parser.add_argument("--restore", action="store_true")
    args = parser.parse_args()
    if (os.environ.get("GITHUB_ACTIONS") != "true"
            or os.environ.get("RUNNER_ENVIRONMENT") != "github-hosted"):
        raise SystemExit("This workaround may run only on a GitHub-hosted runner")
    root = args.sdk_root.resolve(strict=True)
    revision = subprocess.check_output(
        ["git", "-C", str(root), "rev-parse", "HEAD"], text=True,
    ).strip()
    if revision != REVISION:
        raise SystemExit(f"unsupported Flutter revision: {revision}")
    original = subprocess.check_output(
        ["git", "-C", str(root), "show", f"HEAD:{SOURCE}"],
    )
    blob = hashlib.sha1(
        f"blob {len(original)}\0".encode() + original, usedforsecurity=False,
    ).hexdigest()
    if blob != BLOB:
        raise SystemExit(f"unexpected simulator source blob: {blob}")
    patched = patched_source(original)
    path = root / SOURCE
    current = path.read_bytes()
    if current not in (original, patched):
        raise SystemExit("refusing to overwrite another Flutter source change")
    desired = original if args.restore else patched
    path.write_bytes(desired)
    # HEAD remains pinned, so Flutter's revision stamp alone cannot see this edit.
    for name in ("flutter_tools.snapshot", "flutter_tools.stamp"):
        (root / "bin" / "cache" / name).unlink(missing_ok=True)
    print(f"flutter_revision={revision}")
    print(f"simulator_source_sha256={hashlib.sha256(desired).hexdigest()}")
    print("simulator_log_start_workaround=" + ("restored" if args.restore else "applied"))


if __name__ == "__main__":
    main()
