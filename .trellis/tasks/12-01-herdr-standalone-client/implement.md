# Execution and ownership

## Workspaces

App: E:/MyNewProjects/Temp/agent-conversation-ui-20261201/qflistudio-next
Core: E:/MyNewProjects/Temp/agent-conversation-ui-20261201/qflistudio-core
Both branch: feat/agent-conversation-ui
Lead: Herdr w6D:p1. Eight existing Pi: all gpt-6.1-sol.
Task: App .trellis/tasks/12-01-herdr-standalone-client/

Workers read AGENTS.md/specs and task docs. Canonical roots are read-only.
No commits/pushes/pulls/branch changes/worktrees/local validation/extra agents.
Reply in your pane with changed paths, rationale, blockers and unverified checks.
Use explicit Herdr IDs for authorized coordination. Do not cross file ownership.

## Current wave: LOCAL FIRST

The user explicitly requires local loading to be optimized before remote work.
All eight assignments below belong to the local wave. No remote source edits
in this wave. Remote integration from design.md is wave 2, after local cloud
checks. Prioritize concrete local bottlenecks and visible local Agent routes.

## Eight assignments

| Pi | Pane | Exclusive write scope |
| --- | --- | --- |
| 1 | w6D:p2 | Core lib/agent_ui/models/**, controllers/**, agent_ui.dart, README.md: frozen event API, identity, bounded paging/merge controller. |
| 2 | w6D:p9 | Core lib/agent_ui/widgets/**: shared lazy timeline, collapsible rich rows, scroll/expansion/live rendering. |
| 3 | w6D:p4 | Core lib/harness/local/**, lib/harness/harness_host.dart: rich local readers, bounded/incremental loading, optional conversationEvent. |
| 4 | w6D:p8 | Core lib/chat/**, lib/vibe_coding/**: built-in adapter and shared rows, preserve actions/attachments/approvals; trace store hot paths, request extra ownership before editing. |
| 5 | w6D:p3 | Core lib/session/**: built-in session storage/read/paging performance. Audit actual open path, avoid whole-history work and repeated decoding, preserve persistence and oversized-record correctness. Coordinate runtime with Pi 4. |
| 6 | w6D:p7 | Core lib/agent_ui/workspace/**, lib/harness/herdr/**: LOCAL Herdr workspace UI, authoritative order, exact session identity, real operations. Remove existing remote model coupling via local neutral contract if necessary. No remote_control edits. |
| 7 | w6D:p6 | Core lib/harness/ui/**, lib/shell/**: shared LOCAL harness conversation timeline, independent PC/tablet entry, retained session loading and local UI performance. Coordinate Herdr source with Pi 6. No remote edits. |
| 8 | w6D:pA | Core test/agent_ui/**, test/harness/**, test/session/** and focused existing chat/session test files; App .github/workflows/agent-conversation-ui.yml and task research/cloud-validation.md: LOCAL performance/correctness regression tests and hosted workflow. No execution or cloud dispatch locally. |

Lead owns policies/planning/top-level integration/CORE_REF/Git/cloud dispatch.
All workers may read source. Publish shared contracts early. Request ownership
changes from lead before modifying another worker's files.

Candidate test ownership update, 2026-12-01:

- Pi 1 exclusively owns test/agent_ui/agent_conversation_controller_test.dart.
- Pi 2 exclusively owns test/agent_ui/agent_conversation_widgets_test.dart.
- Pi 4 exclusively owns test/agent_ui/local_facade_regression_test.dart.
- Pi 5 exclusively owns test/agent_ui/local_store_tail_regression_test.dart.
- Pi 8 owns the remaining local harness/workspace regressions and cloud evidence.
  The four paths above are excluded from its write scope.
- Lead owns .github/workflows/agent-conversation-ui.yml after the connection
  recovery checkpoint. Pi 8 must not edit it.
- Pi 4 additionally owns local/codex_log_reader.dart,
  local/claude_code_log_reader.dart and local/pi_log_reader.dart. These three
  files are excluded from Pi 3's write scope. Pi 3 retains shared reader I/O,
  follower, log_reader_factory.dart and harness_host.dart.
- Pi 7 takes local/exact_local_transcript.dart and local/local_harness_host.dart
  from Pi 3, plus exclusive test/agent_ui/local_session_view_regression_test.dart.
  This splits the remaining I/O engine from view lease ownership.
- No additional agents are used.

Cloud repair ownership, 2026-12-01:

- Lead applied the formatting source patch emitted by hosted run 46631916718.
  No formatter was run locally.
- Pi 1 owns lib/chat/chat_transcript.dart for the automatic earlier-page
  request regression. Models and controller remain frozen.
- Pi 2 owns shared widget repairs, lib/chat/agent_message_event.dart,
  test/chat_transcript_test.dart, test/workbench_agent_pane_test.dart and
  test/thinking_bubble_test.dart. Preserve meaningful collapse/status behavior.
- Pi 5 owns test/agent_file_card_test.dart, test/editor_agent_navigation_test.dart
  and test/editor_agent_quick_bar_sync_test.dart for explicit expansion and
  preserved file actions. Store production and regression source remain frozen.
- Pi 4 continues only the three provider parsers. Pi 3 and Pi 7 retain their
  shared reader and exact lease scopes. Pi 6 and Pi 8 retain integration scopes.
- Paging diagnosis was test geometry: a fixed drag no longer reached the top
  after row heights changed. Keep production scroll behavior unchanged and
  make the regression navigate to the actual start.
- Pi 1 now exclusively owns local/exact_source_resolver.dart. Its additive
  resolveExactLocalTranscriptSource(source:, homeDirectory:) helper returns
  ResolvedLocalTranscriptSource(format, filePath). Pi 7 integrates the helper
  without changing source identity. Pi 8 covers real Herdr tuple forms.
- Pi 6 additionally owns test/harness_herdr_host_test.dart for exact default
  and injected reader opening, binding rejection, independent lease cleanup
  and authoritative ordering. No other worker may edit that root test.
- Pi 5 now exclusively owns local/live_log_follower.dart and its existing
  test/harness/local/live_log_follower_test.dart. Pi 3 retains the shared reader,
  harness declarations and factory, excluding the follower.
- Pi 2 now owns test/agent_ui/local_session_view_regression_test.dart instead
  of Pi 7. Pi 7 finishes the exact lease and local host; its prior UI stays frozen.
- Pi 4 owns new test/agent_ui/local_provider_parser_regression_test.dart and
  the small optional super.source constructor plumbing in its three parsers.
- Lead subsequently owns the small exact-reader discovery guard and its
  parser regression after Pi 4's source-ready handoff. Bound readers reject
  discovery before I/O instead of stamping their identity onto neighbor files.
- Lead takes transcript_log_reader.dart, log_reader_factory.dart and
  harness_host.dart after interrupting Pi 3's unsaved engine work. Pi 3 freezes
  those files and becomes a read-only reviewer. Pi 5 retains follower ownership.
- After the integration snapshot, lead owns the missing follower-test wrapper,
  hosted nullable-handle/import repairs and cursor-generation repairs. Pi 8
  reopens only local_harness_regression_test.dart for same-size middle rewrite
  regressions. All other source ownership remains frozen.
- Pi 1 reopens only test/main_workspace_sessions_test.dart to replace fixed
  wall-clock polling after unmount with WorkspaceStore.settle(), preserving
  both exact persisted and in-memory owner assertions. No editor/store edits.
- Hosted integration repair: lead owns pi_log_reader.dart and
  claude_code_log_reader.dart for recognized session-header filtering after
  Pi 7's relay reached its turn limit without a write. Pi 6
  reopens herdr_host.dart, herdr_session.dart and harness_herdr_host_test.dart
  for legacy terminal timeouts. Lead owns hosted workflow formatting-diff
  preservation even when one source file has a parse error.
- After b828433 hosted run, lead applied the GitHub formatting diff for 31
  files. Pi 5 reopens only follower source/tests; Pi 2 owns screenshot finder
  and local-session/agents-entry/workbench-session test fixture repairs;
  Pi 8 owns local_harness_regression_test.dart stalled lease diagnostics.
  Lead retains exact_local_transcript.dart and shared engine ownership.
- Lead now owns the remaining agents_entry_workbench_test.dart and
  workbench_session_view_test.dart fixture repairs, plus temporary phase
  diagnostics in local_harness_regression_test.dart. Pi 2 and Pi 8 confirmed
  no competing edits. Pi 5 is frozen after its stream-delivery repair.
  Pi 6 reviews the lease stall read-only; all production ownership stays frozen.
- Lead repaired large_screen_workbench_cleanup_test.dart with the same private
  independent host capability, and main_workspace_sessions_test.dart with
  completion-signal-driven fake/real-time draining. Both are in the focused
  gate. Temporary lease diagnostics are removed. All local correctness gates
  pass on Core cc67cea; package validation and integration remain outstanding.

## Sequence and gates

1. Freeze docs, preserve rules in both temporary roots, verify eight models.
2. Immediately dispatch all assignments. Prioritize session-loading performance.
3. Review concrete source evidence, interfaces, identity/cursor isolation, lazy
   rendering, preserved actions, real operations and phone compatibility.
4. Commit/push Core candidate to GitHub. Pin App to its exact SHA, commit/push.
5. Dispatch existing/focused GitHub-hosted checks. Read jobs/logs remotely only.
6. Repair failures through source edits/new commits. Never run local validation.
7. Record revisions/run IDs/job conclusions and device/signing limitations.
   Integrate only after required cloud gates pass.

## Cloud regression matrix

- Controller: A-B-A races, failed/retried opens, stable-ID replay, bounded pages.
- Widgets: collapse/expand, hidden details not built, expansion on update,
  session reset, prepend anchor, bottom following, touch/keyboard.
- Built-in: edit/resend/raw attachments, pending approvals, live streaming.
- Readers: malformed/oversized/partial JSONL, rotation, bounded initial read,
  append updates, Pi branch identity, tool pairing, recorded reasoning.
- Remote wave 2, deferred: exact binding, scoped cursors, stale responses, shared subscriptions,
  authenticated access, unsupported capabilities, bounded request processing.
- Herdr: authoritative order; exact targets for split/resize/move/swap/zoom;
  failures cannot mutate unrelated panes.
- Entry: independent PC/tablet Agent route and unchanged phone ownership.
- Dependency guard: agent_ui has no remote_control/harness/vibe/editor imports.

All formatting/analyzers/builds/tests run only in GitHub Actions. Do not treat
source inspection as test execution or claim a stale green run validates changes.
