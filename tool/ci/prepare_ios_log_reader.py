#!/usr/bin/env python3
"""Apply a pinned, simulator-only Flutter tool workaround on hosted runners.

Flutter issue 181771 describes the async onListen/startApp ordering race.
QFLI_IOS_SIMULATOR_STDIO_DIR opts only the exact plugin fixture into fresh
per-launch stdout/stderr files. No log subscription readiness is assumed.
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
        "    ProtocolDiscovery? vmServiceDiscovery;\n",
        """    // Only the pinned integration fixture opts in to launch-bound host files.
    // Fresh files retain an early URI even when the log consumer starts later.
    QfliSimulatorStdioLogReader? qfliStdioReader;
    final stdioRoot = globals.platform.environment['QFLI_IOS_SIMULATOR_STDIO_DIR'] ?? '';
    final bool useQfliStdio = debuggingOptions.debuggingEnabled &&
        package.id == 'com.example.qfliGitExample' &&
        stdioRoot.isNotEmpty;
    String? bundleIdentifier;
    if (useQfliStdio) {
      final String plistPath = globals.fs.path.join(package.simulatorBundlePath, 'Info.plist');
      try {
        bundleIdentifier = globals.plistParser.getValueFromFile<String>(
          plistPath,
          PlistParser.kCFBundleIdentifierKey,
        );
      } on Exception catch (error) {
        globals.printError('$error');
        return LaunchResult.failed();
      }
      if (bundleIdentifier == null) {
        globals.printError(
          'Invalid prebuilt iOS app. Info.plist does not contain bundle identifier',
        );
        return LaunchResult.failed();
      }
      if (bundleIdentifier != 'com.example.qfliGitExample') {
        globals.printError('Simulator stdio capture requires the exact plugin fixture bundle');
        return LaunchResult.failed();
      }
    }
    if (useQfliStdio) {
      try {
        qfliStdioReader = QfliSimulatorStdioLogReader(directory: stdioRoot, name: name);
        _logReaders[package]?.dispose();
        _logReaders[package] = qfliStdioReader;
        globals.printTrace('[qfli-ios] Launch-bound stdio: ${qfliStdioReader.stdoutFile.parent.path}');
      } on Exception catch (error) {
        globals.printError('Simulator stdio capture initialization failed: $error');
        return LaunchResult.failed();
      }
    }

    ProtocolDiscovery? vmServiceDiscovery;
""",
    )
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
      if (qfliStdioReader != null) {
        globals.printTrace(
          '[qfli-ios] Discovery initialized; stdio listener='
          '${qfliStdioReader.linesController.hasListener}',
        );
      }
      // Process startup alone does not acknowledge the unified-log subscription.
      // The opt-in fixture uses persistent stdio instead; retain prior ordering
      // for all other simulator launches (Flutter issue 181771).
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
    # Anchor cleanup to the original plist read, not the shared error message.
    text = replace_once(
        text,
        """      final String plistPath = globals.fs.path.join(package.simulatorBundlePath, 'Info.plist');
      final String? bundleIdentifier = globals.plistParser.getValueFromFile<String>(
        plistPath,
        PlistParser.kCFBundleIdentifierKey,
      );
      if (bundleIdentifier == null) {
        globals.printError(
          'Invalid prebuilt iOS app. Info.plist does not contain bundle identifier',
        );
        return LaunchResult.failed();
      }""",
        """      bundleIdentifier ??= globals.plistParser.getValueFromFile<String>(
        globals.fs.path.join(package.simulatorBundlePath, 'Info.plist'),
        PlistParser.kCFBundleIdentifierKey,
      );
      if (bundleIdentifier == null) {
        globals.printError(
          'Invalid prebuilt iOS app. Info.plist does not contain bundle identifier',
        );
        await vmServiceDiscovery?.cancel();
        qfliStdioReader?.dispose();
        return LaunchResult.failed();
      }""",
    )
    text = replace_once(
        text,
        """      await _simControl.launch(id, bundleIdentifier, launchArguments);
    } on Exception catch (error) {
      globals.printError('$error');
      return LaunchResult.failed();
    }
""",
        """      if (qfliStdioReader == null) {
        await _simControl.launch(id, bundleIdentifier, launchArguments);
      } else {
        globals.printTrace('[qfli-ios] Awaiting stdio launch');
        await _simControl.launchWithStdio(
          id,
          bundleIdentifier,
          launchArguments,
          qfliStdioReader.stdoutFile.path,
          qfliStdioReader.stderrFile.path,
        );
        globals.printTrace('[qfli-ios] Stdio launch completed');
      }
    } on Exception catch (error) {
      await vmServiceDiscovery?.cancel();
      qfliStdioReader?.dispose();
      globals.printError('$error');
      return LaunchResult.failed();
    }
""",
    )
    text = replace_once(
        text,
        "  Future<RunResult> stopApp(String deviceId, String appIdentifier) async {\n",
        """  // Redirect app descriptors before launch, without a blocking --console.
  Future<RunResult> launchWithStdio(
    String deviceId,
    String appIdentifier,
    List<String> launchArgs,
    String stdoutPath,
    String stderrPath,
  ) async {
    try {
      return await _processUtils.run(<String>[
        ..._xcode.xcrunCommand(),
        'simctl',
        'launch',
        '--stdout=$stdoutPath',
        '--stderr=$stderrPath',
        deviceId,
        appIdentifier,
        ...launchArgs,
      ], throwOnError: true, environment: <String, String>{
        // The iOS engine logs its VM URI through syslog. Mirror it into the
        // launch-owned stderr file, as Flutter's devicectl console path does.
        'SIMCTL_CHILD_OS_ACTIVITY_DT_MODE': 'enable',
      });
    } on ProcessException catch (exception) {
      throwToolExit('Unable to launch $appIdentifier on $deviceId:\\n$exception');
    }
  }

  Future<RunResult> stopApp(String deviceId, String appIdentifier) async {
""",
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
    text = replace_once(
        text,
        "class _IOSSimulatorDevicePortForwarder extends DevicePortForwarder {\n",
        r"""// A narrow transport for the exact hosted plugin integration launch. It
// preserves ProtocolDiscovery parsing and the VM's authentication token.
@visibleForTesting
class QfliSimulatorStdioLogReader extends SharedIOSDeviceLogReader {
  QfliSimulatorStdioLogReader({required String directory, required this.name}) {
    if (!globals.fs.path.isAbsolute(directory)) {
      throw FileSystemException('Simulator stdio directory must be absolute', directory);
    }
    final Directory root = globals.fs.directory(directory)..createSync(recursive: true);
    final Directory launch = root.createTempSync('launch-');
    stdoutFile = launch.childFile('stdout.log')..writeAsBytesSync(<int>[]);
    stderrFile = launch.childFile('stderr.log')..writeAsBytesSync(<int>[]);
    _cursors = <_QfliStdioCursor>[
      _QfliStdioCursor(stdoutFile),
      _QfliStdioCursor(stderrFile),
    ];
    addLogInterceptor(LogInterceptor(
      identifier: 'uiscene_crash',
      pattern: RegExp(r'UIScene life\s?cycle is required'),
      action: (String message) => throwToolExit(kUISceneMigrationRequiredError),
      excludeFromStream: false,
    ));
  }

  late final File stdoutFile;
  late final File stderrFile;
  late final List<_QfliStdioCursor> _cursors;

  @override
  final String name;

  late final _linesController = StreamController<String>.broadcast(
    onListen: _start,
    onCancel: _stop,
  );
  Timer? _timer;
  var _disposed = false;

  @override
  StreamController<String> get linesController => _linesController;

  @override
  Stream<String> get logLines => _linesController.stream;

  void _start() {
    if (_disposed) {
      return;
    }
    globals.printTrace('[qfli-ios] Stdio reader subscribed');
    poll();
    if (!_disposed) {
      // Scheduling only: file bytes, not a sleep, establish readiness.
      _timer = Timer.periodic(const Duration(milliseconds: 50), (_) => poll());
    }
  }

  // Each tick reads at most 64 KiB from each launch-owned file. A line is
  // bounded to 64 KiB and each file to 8 MiB; violations fail discovery.
  @visibleForTesting
  void poll() {
    if (_disposed || !_linesController.hasListener) {
      globals.printTrace(
        '[qfli-ios] Stdio poll skipped: disposed=$_disposed, '
        'listener=${_linesController.hasListener}',
      );
      return;
    }
    try {
      for (final _QfliStdioCursor cursor in _cursors) {
        final int previousOffset = cursor.offset;
        cursor.read((String line) {
          globals.printTrace(
            '[qfli-ios] Stdio line: file=${cursor.file.path}, '
            'length=${line.length}, '
            'vmAnnouncement=${line.contains('The Dart VM service is listening on ')}',
          );
          addLogToStream(line);
        });
        if (cursor.offset != previousOffset) {
          globals.printTrace(
            '[qfli-ios] Stdio read: file=${cursor.file.path}, '
            'offset=$previousOffset->${cursor.offset}, pending=${cursor.pending.length}',
          );
        }
      }
    } on Exception catch (error) {
      // ProtocolDiscovery treats reader completion without a URI as failure.
      globals.printError('Simulator stdio capture failed: $error');
      dispose();
    }
  }

  void _stop() {
    _timer?.cancel();
    _timer = null;
  }

  @override
  void dispose() {
    if (_disposed) {
      return;
    }
    _disposed = true;
    _stop();
    unawaited(_linesController.close());
    // Keep launch files on the runner for the job's diagnostics artifact.
  }

  @override
  Future<void> provideVmService(FlutterVmService connectedVmService) async {}
}

class _QfliStdioCursor {
  _QfliStdioCursor(this.file);

  final File file;
  int offset = 0;
  final pending = <int>[];

  void read(void Function(String) emit) {
    final RandomAccessFile handle = file.openSync();
    try {
      final int length = handle.lengthSync();
      if (length < offset || length > 8 * 1024 * 1024) {
        throw FileSystemException('Launch stdio truncated or exceeded 8 MiB', file.path);
      }
      handle.setPositionSync(offset);
      final List<int> bytes = handle.readSync(math.min(length - offset, 64 * 1024));
      offset += bytes.length;
      for (final byte in bytes) {
        if (byte == 10) {
          if (pending.isNotEmpty && pending.last == 13) {
            pending.removeLast();
          }
          emit(utf8AllowMalformed.decode(pending));
          pending.clear();
        } else {
          pending.add(byte);
          if (pending.length > 64 * 1024) {
            throw FileSystemException('Launch stdio line exceeded 64 KiB', file.path);
          }
        }
      }
    } finally {
      handle.closeSync();
    }
  }
}

class _IOSSimulatorDevicePortForwarder extends DevicePortForwarder {
""",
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
