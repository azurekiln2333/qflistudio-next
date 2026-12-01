# Local loading investigation

## Scope and dispatch

The user explicitly corrected priority to local first on 2026-12-01. All eight
Pi in Herdr workspace w6D were switched to gpt-6.1-sol. Each model switch was
confirmed from the pane output, then each assignment was submitted. A later
inventory showed all eight in working state. No extra panes were created.

Only the paired temporary roots under E:/MyNewProjects/Temp/ are implementation
targets. The lead owns Git/cloud dispatch. Workers may edit assigned source and
tests, but may not execute local validation or product commands.

## Source evidence before changes

- lib/harness/local/live_log_follower.dart: poll calls reader.read every two
  seconds, even without a file change. maxEvents=2000; default reader tail is
  512KB. Event IDs deduplicate after read/decode, so unchanged polls repeat work.
- lib/harness/local/transcript_log_reader.dart: initial read is already a
  bounded tail. Avoid claiming the entire local provider file is always read.
- lib/session/agent_session.dart: FileAgentSessionStore already overrides
  readTail/readBefore and reverse-scans messages. History decoding already uses
  compute above a size threshold. Preserve these improvements and inspect the
  remaining repeated scans/large record traversal instead of replacing them.
- lib/harness/local/local_harness_host.dart and herdr/herdr_host.dart cache
  handles by session. Calling host.open directly does not create independent
  view ownership. Standalone routes need explicit leases before detach.
- Pi 7 identified PC/tablet openAgentSession resolving/registering a project
  before selecting its overlay. A local session-only entry can avoid starting
  an editor; phone and remote entry routing remain unchanged in this wave.

These are source findings, not measured latency. No local benchmark was run.

Pi 4 also traced repeated built-in presentation work: VibeAgentFacade.messages
allocates combined immutable lists on getters, _sync reprojects the full
controller message list on status/tool notification, and liveTextOf scans the
message-ID map for each row. ChatMessageTile eagerly constructs tool output
and changed-file details. The planned fixes cache snapshots, retain unchanged
projections, use direct live lookup and lazily construct collapsed detail.

Pi 4 found a correctness issue in allocating restored message IDs from the
visible tail length. New messages must not collide with older persisted IDs.
The persistence/reopen regression must cover this alongside paging performance.

## Additive coordination decisions

- TranscriptEvent gains optional AgentConversationEvent? conversationEvent;
  existing required fields and old fallback rendering stay compatible.
- Timeline and tile may accept Widget? Function(BuildContext,
  AgentConversationEvent)? trailingBuilder. Pending question/approval controls
  stay visible without requiring detail expansion.
- Local/session identity must survive A-B-A changes and independent view
  disposal. Opening a page must not detach another retained view.
- Remote implementation is deferred until the local wave's cloud gate.
- HarnessSessionViewHost.openView is an additive independent-view contract.
  Legacy open remains compatible. Hosts own the underlying session; releasing
  a view lease cannot stop another view's follower/terminal subscription.
- PC/tablet retains at most three local views. Draft snapshots survive view
  eviction. Hidden views do not paint transcript updates or run UI timers.

## Hosted validation

Core core-check already runs on every pushed branch, using the pinned OHOS
Flutter SDK. It checks changed-file formatting, analysis and the full test
suite. Formatting changes are emitted as source diff text in cloud logs.
The App focused workflow will validate the exact immutable App/Core pair.
No source candidate has passed these gates yet.

## Candidate checkpoint, 2026-12-01

Pi 2 completed the shared timeline, tile and incremental text source. Pi 4
completed the built-in adapter, cached facade/controller snapshots and durable
message IDs. Its four facade/file-store regression cases are written but have
not executed. Pi 6 and Pi 7 completed the local workspace/entry changes and
source fixes for binding, lease ownership, visibility and terminal completion.

The local paging declarations started landing in harness_host.dart. The lead
confirmed HarnessPagedTranscriptHandle.readTranscriptPage and
HarnessTranscriptPage with Pi 7. Reader implementation and exact-source Herdr
binding remain integration blockers until saved and reviewed together.

The lead reassigned controller and widget regression files to Pi 1 and Pi 2.
Pi 8 owns the remaining integration cases and focused cloud workflow. This
reuses the original eight Pi and preserves exclusive file ownership.

Known limits: existing persisted tool/history bodies retain their 8Ki-character
tail limit. No full-output retrieval was added. Shared expanded details render
selectable plain text, including diffs. Missing detail payloads are explicit.
The unused legacy VibeCodingPanel remains unchanged. Physical-device latency
has not been measured. No cloud candidate has run at this checkpoint.
