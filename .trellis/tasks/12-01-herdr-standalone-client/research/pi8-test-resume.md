# Pi 8 remaining integration regressions

Existing Pi 8 is w6D:pA, model gpt-6.1-sol; lead w6D:p1. Resume from saved task.
Read AGENTS.md and task design/implement. All editing is in temporary Core:
E:/MyNewProjects/Temp/agent-conversation-ui-20261201/qflistudio-core.
No local build/test/analyzer/formatter/install/dependency/product/WSL execution,
Git mutations, production edits or extra agents.

Your remaining exclusive paths:

- test/agent_ui/local_harness_regression_test.dart
- test/agent_ui/agent_workspace_regression_test.dart
- App task research/cloud-validation.md

Do NOT write controller/widget/facade/store/view test files. Pi 1/2/4/5 already
saved four suites. Pi 7 owns local_session_view_regression_test.dart. Lead has
already written App .github/workflows/agent-conversation-ui.yml, so do not edit it.

Save meaningful workspace controller regressions FIRST against existing source:
sync refresh failure clears loading/retries, watch error handled, stop/start
preserves one mutation lane, source.current adopted without duplicate refresh,
authoritative ordering and captured source/target identity remain intact.

Then exact local transcript lease/paging/incremental regressions with real temp
JSONL files where appropriate. Shared declarations in harness_host.dart are on
disk. Pi 3 w6D:p4 owns reader engine; Pi 7 w6D:p6 owns exact_local_transcript.dart
and local_harness_host.dart. Frozen factory:

```dart
Future<LocalTranscriptSessionHandle?> openExactLocalTranscript({
  required HarnessSessionSource source, required HarnessSessionInfo info,
});
```

HarnessPagedTranscriptHandle.readTranscriptPage({limit=80,beforeCursor}) returns
HarnessTranscriptPage(events,beforeCursor,hasEarlier). Preserve raw approvals,
stable IDs, independent detach/activity, exact bindings and errors. Pi 3's
readPage/readDelta implementation is still landing; read concrete names before
calling, coordinate once without long waits. Save available tests incrementally.
No execution has occurred; do not mark any suite passed.
