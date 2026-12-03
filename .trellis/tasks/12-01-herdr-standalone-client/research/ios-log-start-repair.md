# Simulator VM-service startup follow-up

## Direct lead evidence, 2026-12-02 Asia/Shanghai

GitHub run `46679263746` completed with failure at `2026-12-01T15:51:58Z`.
It used App `de9fba430f529b4e06f74375b5c033a597027a64` and Core
`cc67ceafc97cf20df07b4868946a5ff875815e8d`. Seventeen required jobs passed.
The only failed required job was iOS integration `142756103630`.
Both macOS DMG jobs succeeded. The publication job was intentionally skipped.

The iOS job used Xcode 16.4, simulator SDK 18.5, and the matching iOS 18.5
iPhone 16 runtime. The native build succeeded. `simctl launch` returned PID
18444. Flutter then waited for the VM service from `15:37:29.364031Z` until
the integration step timed out. No named flow assertion or setup marker ran.
The previous runtime-selection change therefore did not resolve the failure.

The built Info.plist contains the Dart VM Bonjour service and local-network
description. The post-timeout process scan was truncated and unified-log
capture timed out. Those observations do not establish an app crash or a
plugin defect. Artifact `15507436717` remains on GitHub, SHA-256
`53441025e85665c24a9edb78e1c5b9b9182c9eb50b200ec69242e5b8a47dbc40`.

## Source-backed hypothesis and change boundary

Pinned Flutter `ab2912035e160d9cad6306df307576da6128ebdb` starts
`_IOSSimulatorLogReader._start` through an async broadcast `onListen` callback.
`IOSSimulator.startApp` subscribes, then launches without awaiting that startup.
The failed log shows launch starting before the log-stream command. A VM-service
announcement can be lost in that interval. Flutter issue 181771 describes this
same race. PR 183448 proposed a broader fix but was closed without merging;
that proposal is evidence to inspect, not an accepted upstream patch.

The lead's runner-only workaround changes only the pinned simulator source:

- Share a single initialization future between the listener and `startApp`.
- Await initialization before `simctl launch`; fail if initialization fails.
- Preserve existing stream parsing, engine, plugin, fixture and test assertions.
- Require the exact framework revision and source Git blob before applying.
- Invalidate the tool snapshot and restore source/snapshot state before cache save.
- Run upstream simulator tests and a delayed-start regression on GitHub.

An optional observer records the exact launched PID's process, listening ports
and stack after a 60-second VM-service wait. It does not attach a debugger,
restart the app, change the test verdict or increase the timeout. Its subprocesses
are bounded and cleaned up. Diagnostic files remain GitHub artifacts.

This is a controlled correction of a concrete tool ordering defect. It is not
yet proof that the defect caused this run's hang. The next hosted result must
show the initialization marker, VM-service connection, named flow assertions
and a successful job before acceptance. Another timeout requires inspecting
the new process evidence and continuing the repair.

## Primary sources

- https://github.com/flutter/flutter/issues/181771
- https://github.com/flutter/flutter/pull/183448
- Flutter pinned source `packages/flutter_tools/lib/src/ios/simulators.dart`,
  Git blob `1971dda0d9ac300d57be248e4ec3bae7ab3f327a`.

No local validation, dependency installation, product command, WSL execution
or artifact download was performed. Source review is not hosted acceptance.

## Hosted tool regression proof

App `0464ac64abf0fae3a153a8493aab0faeb69e5fbd`, focused run
`46718323257`, job `142896733176`: **success**. The patched tool and test
fixture analyze with no issues. Fifty-three simulator tests pass, including
delayed initialization, one shared initialization with an existing subscriber,
and failure-before-launch. The exact original source is restored and verified.
The same ordering test then fails on original source with the required
`qfli launch preceded log initialization` assertion. This negative control
proves the test detects the original ordering defect.

Patched simulator source SHA-256:
`584df6beb84e0289098adb2206ed624533b2523258e63b4ff6d49f1f4575568d`.
Restored source SHA-256:
`8fd87b3480cd84dbed924eb1e067b04466e53282cea5959dc7e17895ab3a4a55`.

Earlier hosted fixture failures were corrected without changing the production
workaround: `cf75283` omitted a test import; `0995883` and `284321a` omitted
fake host-architecture probes required before xcrun. The latter run's captured
error identified `which sysctl` as the missing expected command. Job success
above supersedes those fixture failures. Actual iOS integration remains the
next required gate.
