# Research: iOS fixture cancellation handoff

- Query: Determine why the pinned simulator fixture reads the VM URI but has not produced a LaunchResult after FakeAsync settlement.
- Scope: mixed; incomplete investigation handed to ios_zone_fix
- Date: 2026-12-03

## Findings

Investigation stopped at the parent agent's request. The ios_zone_fix agent owns the exact cause and implementation. This note records observations only; it does not approve a fixture repair.

### Files found

- `tool/ci/flutter_ios_log_start_test.dart.template`: fixture tests using the actual simulator reader and ProtocolDiscovery.
- `tool/ci/prepare_ios_log_reader.py`: pinned simulator-only production adaptation; read-only in this investigation.
- `.trellis/tasks/12-01-herdr-standalone-client/prd.md`: cloud-only validation and lead-only Git ownership.
- `.trellis/workflow.md`: durable research requirement and role isolation.

### Code observations

- The current template observes `opening` in `Zone.root` and then returns the future from `fakeAsync`: lines 168-189, 221-235, 260-277, and 296-309.
- `_settle` flushes microtasks, advances zero-duration timers, and flushes microtasks again: template lines 429-435.
- The invalid built-bundle fixture retains its FakeAsync instance, returns `opening`, and awaits outside the fake callback: template lines 354-378.
- The template checks the actual authentication-bearing URI, file freshness, and absence of unified-log processes: template lines 159-165, 192-195, 209-217, and 240-245.
- The bounded-read fixture supplies a 64 KiB first line and waits for separate 50 ms ticks: template lines 254-274.

### Evidence inherited from the preceding research context

The preceding context reported CI run `47045473626`, job `144044060357`, revision `f0827f7`: 56 passed and 6 failed. Its log observations were: the valid URI was read on the first production poll; listener presence became false; the periodic timer count became zero; the result observer remained null. Oversized-line and rejected-bundle cases also stalled at cancellation. These logs were not re-read after compaction.

The preceding context identified `ProtocolDiscovery._stopScrapingLogs()` as awaiting the URI controller close and then the device subscription cancel. It also found shared completed-null futures in Dart cancellation code. The exact queue transition was not established.

### External references and versions

- Flutter pin: `ab2912035e160d9cad6306df307576da6128ebdb`.
- Flutter source: `packages/flutter_tools/lib/src/protocol_discovery.dart` at that pin.
- Dart pin: `fa8c1270c374c1346931583a17c3b7f278d3822d`.
- Dart source: `sdk/lib/async/stream_impl.dart` at that pin.
- Source references were carried from the preceding context. No claim of completed source verification is made by this handoff.

### Related specs and task contracts

- Task PRD requires hosted validation and preserves immutable App/Core revisions and actual conclusions.
- Repository AGENTS.md requires all builds, tests, analyzers, dependency resolution, and packaging to run only on GitHub-hosted runners.
- Scope preserves production 50 ms polling, 64 KiB reads, fresh launch files, authentication-bearing URI, no additional process, and invalid-bundle checks.

## Caveats / Not Found

- The root cause remains unresolved in this note. ios_zone_fix is the assigned owner for the exact queue/cancellation diagnosis.
- A root-zone observer alone was not established as a fix for internal awaits that retain the fake zone.
- No code, production script, Git state, CI configuration, or test execution was changed by this researcher.
- No arbitrary settling loop or mocked discovery is recommended.
