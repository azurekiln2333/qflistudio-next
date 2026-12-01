# Pi 6 exact-source integration resume

Lead is Herdr w6D:p1. You are the existing Pi 6 in w6D:p7, gpt-6.1-sol.
Your prior session reached its turn limit. Saved work remains on disk.

Read AGENTS.md in both temporary roots and the active task's design.md and
implement.md. Work only in the temporary Core repository:
E:/MyNewProjects/Temp/agent-conversation-ui-20261201/qflistudio-core.

No local builds, tests, analyzers, formatters, dependency/install commands,
product execution, WSL, generated artifacts, Git mutations or extra agents.
Use source reads/edits and Herdr coordination only. Lead owns Git and CI.

Your exclusive production scope remains lib/agent_ui/workspace/** and
lib/harness/herdr/**. All prior workspace/lease fixes are already saved. Do
not reimplement or broadly review them. No remote_control or App edits.

Finish one remaining integration: HerdrHost must open the exact recorded local
transcript through the frozen Pi 3 factory, while preserving pane commands and
terminal access. Pi 3 w6D:p4 owns local/** and harness_host.dart. It is writing:

```dart
// lib/harness/local/exact_local_transcript.dart
Future<LocalTranscriptSessionHandle?> openExactLocalTranscript({
  required HarnessSessionSource source,
  required HarnessSessionInfo info,
});
```

Use a platform-conditional adapter in your owned Herdr directory, following the
existing platform pattern. Preserve agent_session.agent/kind/source/value
exactly in HarnessSessionSource. Null means unsupported source only; supported
read errors must propagate. No cwd/title/newest-file inference. No terminal text
masquerading as structured events. Use an independently owned read-only lease.

harness_host.dart now declares HarnessHostKind, conversationEvent,
HarnessSessionSource, HarnessSessionInfo.source, HarnessSessionViewHost,
HarnessBoundSessionHandle, HarnessSessionActivityHandle,
HarnessPagedTranscriptHandle and LocalTranscriptSessionHandle.
HerdrSessionHandle already has transcriptHandle delegation code on disk.

Preserve the selected source acceptance guard and fresh validation before pane
mutations. Detach only owned resources. Ensure failures after opening one
resource release it. Existing legacy cached open behavior remains compatible.

Save the adapter and host integration promptly. Tell lead the changed paths,
any missing upstream implementation, and source-ready status. All execution and
performance claims remain pending GitHub-hosted checks.
