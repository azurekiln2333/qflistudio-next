# Pi 7 remaining independent local lease implementation

Existing Pi 7 is w6D:p6. Lead is w6D:p1. Model must be gpt-6.1-sol.
Your previous UI implementation is saved and source-ready. Resume from disk.

Read temporary AGENTS.md, task design.md and implement.md. Work only in
E:/MyNewProjects/Temp/agent-conversation-ui-20261201/qflistudio-core.
No local execution of builds/tests/analyzers/formatters/install/dependencies/
product/WSL. No Git mutations, extra agents, App or remote changes.

Immediate exclusive source assignment transferred from Pi 3:

- lib/harness/local/exact_local_transcript.dart (new)
- lib/harness/local/local_harness_host.dart

Pi 3 w6D:p4 owns transcript_log_reader.dart, live_log_follower.dart,
log_reader_factory.dart and harness_host.dart. Do not edit those. Pi 4 w6D:p8
owns the three provider parsers. Pi 6 w6D:p7 integrates Herdr through your factory.

Frozen factory:

```dart
Future<LocalTranscriptSessionHandle?> openExactLocalTranscript({
  required HarnessSessionSource source,
  required HarnessSessionInfo info,
});
```

Implement real independently owned exact read-only transcript leases, preserving
the agent/kind/source/value tuple. Unsupported sources return null. Supported
read errors propagate. Do not infer by cwd/title/newest file. Coalesce initial
page and stream loading, retain stable IDs/raw approvals, support real earlier
pages, and pause unnecessary work through setViewActive. Detach releases only
this lease. The process and other views survive.

LocalHarnessHost gains HarnessSessionViewHost.openView and additive
openExactSource(HarnessSessionSource). Preserve legacy cached open. Existing
live PTY sessions remain independently viewable; releasing a new view must not
stop the editor's shared follower or process. Inspect current owner callbacks.

Use Pi 3's reader readPage(filePath,{limit=80,beforeCursor,maxBytes}) and
incremental APIs. Coordinate exact types once directly, then implement. Do not
wait for a perfect broader design. Reader code is landing incrementally.

Your prior owned UI files already use HarnessPagedTranscriptHandle,
HarnessBoundSessionHandle and HarnessSessionActivityHandle. Their earlier-page
overlap/cursor fixes are done. No further broad UI rewrite is requested.

You also exclusively own test/agent_ui/local_session_view_regression_test.dart,
but finish the concrete lease/host implementation first. Pi 8 owns separate
local_harness_regression_test.dart. Save source promptly; report paths/blockers.
