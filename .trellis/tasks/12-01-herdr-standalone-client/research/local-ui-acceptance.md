# Local PC/tablet Agent and conversation acceptance

## Candidate and evidence state

- App: `2c1275c421450fc154d58acea3f146624a2c9810`
- Core: `cc67ceafc97cf20df07b4868946a5ff875815e8d`
- Local UI acceptance source is the Core commit above. App uses that exact Core pin.
- App focused workflow `46656458358` succeeded on the App SHA. Its local conversation regression job `142674162796` completed successfully. Hosted log reports `00:44 +691: All tests passed!`; formatting, provider-neutral import boundary, and analysis steps also succeeded.
- Core `core-check` run `46654460206` succeeded with all seven jobs. This includes complete main, legacy, canonical, relocated, screenshot, and negative fixture-root checks.
- Core `core-consumer-check` run `46654460207` succeeded with both official Flutter and OHOS consumer jobs.
- These are GitHub-hosted results for the revisions above. They are not physical-device acceptance.

## User route: open Agents without opening an editor

On a PC or tablet:

1. Open QFLI Studio to the workbench.
2. Select **Agents** in the workbench activity rail, or press `Ctrl+Shift+A`.
3. The Agents panel lists sessions by host. Use search if needed.
4. Select a local session to open it in the center session view.
5. Select a Herdr workspace from the Herdr workspace control above the Agents panel. Select a workspace, tab, and pane to view its conversation.
6. Use the session header close control to close the view. Closing detaches that view; it does not stop the Agent.

The local PC/tablet path uses a session-only workbench center. It does not register or open a project, does not start an editor, and does not rely on `cwd`, title, or newest-log matching to establish transcript identity. Phone routing remains on the pre-existing route and is not the PC/tablet standalone route.

## Source-backed behavior

### Entry and ownership

`lib/harness/ui/agents_entry.dart` routes local non-remote sessions in a large-screen workbench directly into a retained center overlay. The overlay keeps one state across A-B-A selection. `WorkbenchLocalSessionView` keys views by host/provider/session/source reference, keeps up to three recent local views, preserves each composer draft, marks hidden views inactive, and disposes its owned drafts after child listeners detach. It opens independent `openView` leases rather than using the hub's single legacy `activeHandle`.

Herdr workspace panes are rendered by `WorkbenchHerdrWorkspaceView` as independently leased views. Pane identity includes the source session key, and the selected source binding is checked by the host before the transcript is exposed. `AgentWorkspaceView` retains a bounded set of visited panes and preserves the server-provided workspace/tab/pane order and layout. Workspace actions target explicit pane and tab IDs.

### Shared conversation rows

- Built-in Studio messages pass through `ChatMessageTile` to `AgentConversationEventTile` while preserving built-in message actions, AI labels, file actions, approval cards, and prompt metadata.
- Local harness and Herdr structured transcript events use `HubChatView` and `AgentConversationTimeline`.
- Ordinary user and assistant messages remain expanded. Reasoning, plans, tools/results, file changes, and other rich rows start collapsed. Expanding a row builds its details; collapsing removes those details. Expansion is keyed to session and event identity.
- Tool headers display provider labels, status icons, semantic status labels, and supplied duration/state. Hidden output, arguments, diffs, and file paths are not rendered until expansion. Pending controls can remain outside collapsed historical details.
- Built-in user message actions remain in the message menu. Edit/resend are available only for settled user messages when the run is not busy; copy remains available. File cards remain actionable after expansion.

### Reading, touch and keyboard

`AgentConversationTimeline` uses lazy slivers, session-scoped disclosure storage, row-level live text, and a stable center for earlier-page prepends. It follows newly arriving content only when the reader is already at the bottom. Earlier history can load without intentionally jumping the existing reading anchor.

Rich row headers have a minimum 44 logical-pixel target and support tap, Enter, and Space. Workbench row/header controls use device-family sizes; Herdr focus and operation controls expose 44-pixel targets. The existing built-in composer continues to reserve touch targets and accommodate the software keyboard. The phone editor/sidebar path and its navigation tests remain in the hosted focused suite.

### Drafts and retained views

Local session drafts are owned by the workbench local-session view and scoped to exact session keys. A-B-A selection reuses retained views until the three-view retention bound evicts the least-recently visited view. Hidden views stop transcript layout and activity work, but continue to retain final stream output for display on return. Each view releases only its own lease; detach is not stop.

## Hosted regression coverage

The 691-test App focused suite includes the local conversation UI, reader, identity, and view-lease regressions plus existing phone/editor compatibility suites. Relevant covered contracts include:

- Independent exact-source opening, source mismatch rejection, detach-only cleanup, and exact Herdr session identities.
- Separate view leases, stable event IDs, independent detach, hidden activity, buffered final events, late-response fencing, and exact source-tuple cursor separation.
- PC/tablet entry without editor/project registration, retained editor identity where an editor already exists, source-compatible phone navigation, and replacement of a shared hub.
- A-B-A local view retention, draft retention, hidden output delivery, and view cleanup.
- Lazy row creation, collapsed body/listener absence, expansion persistence across updates and disposed lazy rows, and disclosure reset on session change.
- Running/completed/error status, tool label and summary, lazy tool output/file details, and built-in approval/action preservation.
- Enter/Space/touch disclosure activation, 44-pixel headers, variable-height prepend anchor preservation, bottom-follow behavior, and live row updates.
- Built-in chat and harness transcript navigation, retained editor behavior, and existing send/edit/resend/file action tests.

The complete Core gate additionally covers workspace order, explicit Herdr mutation targets, bounded reader pages, append continuation, Pi branch identity, Codex exact-source resolution, reader leases, and consumer compatibility.

## Explicit limits and unresolved acceptance

- **Physical-device UX and latency remain unverified.** The hosted screenshot job and widget tests run on GitHub-hosted runners. They do not prove touch feel, keyboard focus behavior across real OS keyboards, layout on specific PC/tablet hardware, scroll performance, or large-session latency on a device.
- **Remote conversation integration is deferred.** Existing paired-computer routes remain, but the new remote backend/protocol/shared remote screens are not claimed as part of this local-first candidate.
- **Install/package gate failed on the exact pair.** App installer run
  `46656500538` attempt 2 is terminal `failure` for App
  `2c1275c421450fc154d58acea3f146624a2c9810` and Core
  `cc67ceafc97cf20df07b4868946a5ff875815e8d`.
  Fifteen required jobs succeeded. macOS arm64 job `142692130026` and x86_64
  job `142692130340` were cancelled at `2026-12-01T14:10:35Z`; both have an
  empty `runner_name` and no steps, so neither started build, signing, nor
  packaging. Their runner-acquisition/capacity annotations indicate hosted
  runner availability, not a source or product build failure. iOS integration
  job `142692130489` failed at `2026-12-01T14:30:16Z`: setup, simulator boot,
  and app launch succeeded, then the integration step timed out after 20 minutes
  waiting for the Flutter VM Service port. The workflow's publish job was
  skipped. This attempt is not a full package pass. Do not duplicate the rerun;
  the owner must decide the next scoped action after review of the iOS timeout.
- **Signing is not accepted.** The produced iOS and OHOS artifacts are unsigned; production signing remains outside this evidence.
- Existing stored tool/history text still has an 8-Ki-character tail limit, and expanded details render selectable plain text. These are known product limits, not claims that full output/diff retrieval exists.

## Evidence separation

1. **Source evidence:** the immutable Core/App revisions and paths above establish the intended routes, bindings, controls, and ownership contracts.
2. **Hosted evidence:** runs `46656458358`, `46654460206`, and `46654460207` passed the listed correctness and consumer gates. Installer run `46656500538` attempt 2 failed: its iOS integration timed out after app launch, and both macOS DMG jobs were cancelled before receiving a runner. A repaired candidate/package acceptance is pending. A hosted pass validates code on its runner, not hardware interaction or production signing.
3. **Physical-device acceptance:** not performed or inferred. Test a representative PC and tablet before asserting device UX, keyboard behavior, latency, or release readiness.
