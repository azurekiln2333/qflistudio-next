// Copied into the pinned Flutter tools test tree by GitHub Actions only.
import 'dart:async';

import 'package:file/memory.dart';
import 'package:flutter_tools/src/base/file_system.dart';
import 'package:flutter_tools/src/base/io.dart';
import 'package:flutter_tools/src/base/logger.dart';
import 'package:flutter_tools/src/base/platform.dart';
import 'package:flutter_tools/src/base/process.dart';
import 'package:flutter_tools/src/build_info.dart';
import 'package:flutter_tools/src/device.dart';
import 'package:flutter_tools/src/ios/application_package.dart';
import 'package:flutter_tools/src/ios/devices.dart';
import 'package:flutter_tools/src/ios/plist_parser.dart';
import 'package:flutter_tools/src/ios/simulators.dart';
import 'package:flutter_tools/src/macos/xcode.dart';
import 'package:test/fake.dart';

import '../../src/common.dart';
import '../../src/context.dart';
import '../../src/fake_process_manager.dart';
import '../../src/fakes.dart';

void main() {
  late MemoryFileSystem fileSystem;
  late FakeProcessManager processes;
  late FakePlistParser plist;
  late BufferLogger logger;
  late Xcode xcode;

  setUp(() {
    fileSystem = MemoryFileSystem.test();
    processes = FakeProcessManager.empty();
    plist = FakePlistParser()..setProperty('CFBundleIdentifier', 'test.bundle');
    logger = BufferLogger.test();
    xcode = Xcode.test(processManager: processes);
  });

  final overrides = <Type, Generator>{
    FileSystem: () => fileSystem,
    ProcessManager: () => processes,
    PlistParser: () => plist,
    Logger: () => logger,
    Xcode: () => xcode,
    Platform: () => FakePlatform(operatingSystem: 'macos'),
  };

  for (final preSubscribed in <bool>[false, true]) {
    testUsingContext(
      preSubscribed
          ? 'qfli shares initialization with an existing log subscriber'
          : 'qfli waits for simulator log initialization before launch',
      () async {
        final sdkGate = Completer<int>();
        final processExit = Completer<void>();
        final control = _Control();
        final device = _DelayedSimulator(sdkGate, control, logger);
        final Directory directory = fileSystem.currentDirectory;
        final package = PrebuiltIOSApp(
          projectBundleId: 'test.bundle',
          bundleName: 'Runner.app',
          uncompressedBundle: directory,
          applicationPackage: directory,
        );
        var starts = 0;
        processes.addCommand(const FakeCommand(command: <String>['which', 'sysctl']));
        processes.addCommand(const FakeCommand(
          command: <String>['sysctl', 'hw.optional.arm64'],
          exitCode: 1,
        ));
        processes.addCommand(FakeCommand(
          command: <Pattern>[
            'xcrun', 'simctl', 'spawn', 'test-device', 'log', 'stream',
            '--style', 'json', '--predicate', RegExp('.*'),
          ],
          completer: processExit,
          onRun: (_) { starts += 1; },
        ));
        final reader = device.getLogReader(app: package) as SharedIOSDeviceLogReader;
        final StreamSubscription<String>? subscription =
            preSubscribed ? reader.logLines.listen((_) {}) : null;
        control.onLaunch = () {
          reader.addLogToStream(
            'The Dart VM service is listening on http://127.0.0.1:12345/token=/',
          );
        };
        final Future<LaunchResult> opening = device.startApp(
          package,
          prebuiltApplication: true,
          debuggingOptions: DebuggingOptions.enabled(_buildInfo),
        );
        // The SDK query begins synchronously from the actual reader onListen.
        await device.queryStarted.future;
        await Future<void>.delayed(Duration.zero);
        final launchedBeforeReady = control.launches != 0;
        sdkGate.complete(18);
        try {
          final LaunchResult result = await opening;
          expect(launchedBeforeReady, isFalse,
              reason: 'qfli launch preceded log initialization');
          expect(result.started, isTrue,
              reason: 'launches=${control.launches}, starts=$starts; '
                  'errors=${logger.errorText}; trace=${logger.traceText}');
          expect(result.vmServiceUri, Uri.parse('http://127.0.0.1:12345/token=/'));
          expect(control.launches, 1);
          expect(starts, 1);
          expect(processes, hasNoRemainingExpectations);
        } finally {
          await subscription?.cancel();
          reader.dispose();
          processExit.complete();
        }
      },
      overrides: overrides,
    );
  }

  testUsingContext('qfli rejects failed log initialization without launching', () async {
    final sdkGate = Completer<int>();
    final control = _Control();
    final device = _DelayedSimulator(sdkGate, control, logger);
    final Directory directory = fileSystem.currentDirectory;
    final package = PrebuiltIOSApp(
      projectBundleId: 'test.bundle',
      bundleName: 'Runner.app',
      uncompressedBundle: directory,
      applicationPackage: directory,
    );
    final Future<LaunchResult> opening = device.startApp(
      package,
      prebuiltApplication: true,
      debuggingOptions: DebuggingOptions.enabled(_buildInfo),
    );
    await device.queryStarted.future;
    sdkGate.completeError(Exception('injected SDK lookup failure'));
    final LaunchResult result = await opening;
    expect(result.started, isFalse);
    expect(control.launches, 0);
    expect(logger.errorText, contains('injected SDK lookup failure'));
  }, overrides: overrides);
}

const _buildInfo = BuildInfo(
  BuildMode.debug, null,
  treeShakeIcons: false,
  packageConfigPath: '.dart_tool/package_config.json',
);

class _DelayedSimulator extends IOSSimulator {
  _DelayedSimulator(this.sdkGate, SimControl control, Logger logger)
      : super('test-device', cpuArch: CpuArch.x64, name: 'iPhone',
            simulatorCategory: 'iOS 18.5', simControl: control, logger: logger);

  final Completer<int> sdkGate;
  final queryStarted = Completer<void>();

  @override
  Future<int> get sdkMajorVersion {
    if (!queryStarted.isCompleted) {
      queryStarted.complete();
    }
    return sdkGate.future;
  }
}

class _Control extends Fake implements SimControl {
  int launches = 0;
  void Function()? onLaunch;

  @override
  Future<RunResult> install(String deviceId, String appPath) async =>
      RunResult(ProcessResult(0, 0, '', ''), <String>['install']);

  @override
  Future<RunResult> launch(String deviceId, String appIdentifier,
      [List<String>? launchArgs]) async {
    launches += 1;
    onLaunch?.call();
    return RunResult(ProcessResult(0, 0, '', ''), <String>['launch']);
  }
}
