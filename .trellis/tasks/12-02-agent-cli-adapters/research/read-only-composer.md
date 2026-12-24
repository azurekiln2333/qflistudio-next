# Agents composer and continuation investigation

## Findings

There are three distinct composer/send gates in canonical Core. Only the first
is the historical local-file gate; the third applies to Studio's built-in Agent,
not local CLI or Herdr.

1. **Local file/history handle:** inventory metadata contains `transcript` but
   not `prompt`; the composer disables both editing and sending. This is backed
   by a hard read-only file handle, not only a UI flag. Both legacy and
   independent history handles throw on `sendPrompt`. Evidence:
   `Core lib/harness/local/local_harness_host.dart:24-49,145-166,204-214,675-692`;
   `Core lib/harness/local/exact_local_transcript.dart:49-69,440-455`;
   UI: `Core lib/harness/ui/hub_chat_view.dart:327-355,452-464,634-653,679-683`.
2. **Live local / legacy Herdr handle without transcript:** `HubSessionView`
   creates no conversation/composer page unless the handle advertises
   `transcript`. Such handles can still advertise prompt and terminal capability.
   Evidence: `Core lib/harness/ui/hub_session_view.dart:319-353`;
   local capabilities: `Core lib/harness/local/local_harness_host.dart:80-116`;
   Herdr capabilities: `Core lib/harness/herdr/herdr_models.dart:139-154`.
3. **Built-in Studio while signed out:** `WorkbenchAgentPane` renders a login
   guide instead of its transcript/composer. This only gates Studio's QFLI-backed
   runtime. Evidence: `Core lib/shell/workbench_agent_pane.dart:113,633-637`;
   host selection: `Core lib/shell/workbench_local_session_view.dart:148-166`.

**Herdr history origin does not disable input.** A Herdr handle always starts
with `terminal`, `prompt`, and `stop`; an exact source-bound transcript adds
`transcript` without removing `prompt`. Sending validates the current pane
binding, then calls the Herdr prompt API. Evidence:
`Core lib/harness/herdr/herdr_models.dart:139-154`;
`Core lib/harness/herdr/herdr_host.dart:275-309,312-340`;
`Core lib/harness/herdr/herdr_session.dart:74-88,179-190`.

## Scope and evidence

- Assigned output: this report only. Lead owns product changes, Git, protocol
  research dispatch and CI.
- App worktree: `E:/MyNewProjects/Temp/qflistudio-next-agent-cli-adapters-20261202`.
- Canonical sibling Core: `E:/MyNewProjects/QFLIProjects/qflistudio-core`.
- Observed App HEAD: `621876b35579eee122c60f5a4717857fa46bd882`.
- Observed Core HEAD: `3145f0bb4ea04b1dbb11741fd6d4b339ce32a32b`.
- The task PRD start SHAs (`685f1fb` / `acf0720`) are older than these observed
  checkouts. Citations below refer to files in the worktree and canonical Core
  paths above.
- `App pubspec.yaml:17-18` declares Core via `../qflistudio-core`. This is the
  declared dependency path; no package resolution was run.
- Read: Codex AGENTS, App worktree AGENTS/workflow, App frontend index,
  process-lifecycle, remote-companion and repository-layout specs; Core AGENTS,
  frontend index, embedded-agent, agent-conversation-ui and process-supervision
  specs.
- Source/text inspection only. No product execution, builds, tests, analysis,
  dependency installs, downloads, cloud dispatch or product-source edits.

## App entry and Core host wiring

### App setup

- `App lib/main.dart:88-96` creates Auth/Project/Settings stores and registers
  Core's default harness-host factory.
- `App lib/main.dart:54` sets `buildStudioToolsTab` on the main Studio profile.
- `App lib/studio_tools_tab.dart:46-60,82-94` adds the Agents tools card and
  invokes Core `openAgentsSurface`. The `RemoteComputerPage.isSupported` check
  controls whether the tools card appears; it is not the history composer gate.
- App's only `qfli_studio_core` path dependency is the sibling declaration at
  `App pubspec.yaml:17-18`.

### Core assembly

- `Core lib/harness/hub/default_harness_hosts.dart:26-58` registers the factory.
  With runtime + project ID it adds `StudioAgentHost`; on desktop it adds
  `LocalHarnessHost` and `HerdrHost`.
- `Core lib/harness/hub/harness_hosts.dart:19-52,92-146` passes project,
  runtime and sign-in facts through `HubHostContext` to a `HarnessHub`.
- `Core lib/editor/editor_page.dart:548-555,660-667` creates the editor hub with
  `runtime`, `projectId` and a signed-in callback.
- For the Home PC/tablet path, `HomeAgentsTab` builds the local/Herdr hosts
  without a project-bound Studio host (`Core lib/harness/ui/home_agents_tab.dart:
  125-148`); it separately reads the Studio session index
  (`:199-218`) and merges discovered, Studio and retained snapshot rows
  (`:286-334`). Persisted Studio index rows advertise transcript + prompt at
  `Core lib/harness/hub/studio_session_index.dart:64-75,87-91`.

### Opening a Home row

`HomeAgentsTab` row callback (`Core lib/harness/ui/home_agents_tab.dart:409-415,
573-581`) -> Core `openAgentSession` (`Core lib/harness/ui/agents_entry.dart:89-114`)
-> PC/tablet independent center overlay for non-remote hosts
-> `_SessionOverlay` / `WorkbenchSessionView`
(`Core lib/harness/ui/agents_entry.dart:283-324`)
-> `WorkbenchLocalSessionView` chooses Studio's pane or an independent external
`HubSessionView` (`Core lib/shell/workbench_local_session_view.dart:148-170`).

For external independent views, `HubSessionView` calls
`HarnessSessionViewHost.openView(session.id)`; for the legacy editor path it calls
`hub.openSession`. That path passes the UI session ID to `host.open`, then uses
the returned handle metadata (`Core lib/harness/ui/hub_session_view.dart:143-173`;
`Core lib/harness/hub/harness_hub.dart:475-509`). The host-returned handle, not
Home's display row, determines actual composer capability.

## Exact local-history gate and store chain

### Discovery and inventory

- `Core lib/harness/local/harness_provider.dart:31-73,199-243` defines an
  executable plus optional `logDirectory`/`logFormat`; built-in Claude, Codex
  and Pi entries configure local log readers. It defines no continuation opener.
- `Core lib/harness/local/provider_registry.dart:67-102,107-131` resolves
  executables, terminal requirements and log directories. These are discovery
  facts, not session resume.
- `Core lib/harness/local/transcript_log_reader.dart:1-6,15-22` describes
  read-only JSONL discovery and bounded transcript reads.
- Claude, Codex and Pi `listSessions` enumerate recent JSONL files and inspect
  file metadata/records:
  `Core lib/harness/local/claude_code_log_reader.dart:26-47`;
  `Core lib/harness/local/codex_log_reader.dart:30-53`;
  `Core lib/harness/local/pi_log_reader.dart:49-73`.
- `Core lib/harness/local/local_harness_host.dart:997-1019` emits the union of
  Studio-owned Mux processes and file-discovered log entries. A file row does
  not establish that this process owns or can resume the recorded provider run.
- `_LogEntry.info` assigns exactly `{transcript}` and preserves provider/source
  metadata (`Core lib/harness/local/local_harness_host.dart:24-49`).

### Both local open branches remain read-only

- Legacy `LocalHarnessHost.open` checks the owned Mux session first; on a miss,
  it refreshes log inventory and creates `_LogSessionHandle`
  (`Core lib/harness/local/local_harness_host.dart:645-692`). The handle returns
  `_entry.info`, has no terminal, and throws for prompt/reply/stop
  (`:145-166,204-232`).
- Independent `openView` likewise checks Mux first. On a miss, it opens the
  selected file and creates `ExactLocalTranscriptLease`
  (`Core lib/harness/local/local_harness_host.dart:697-746`).
  `_LocalTranscriptView` forwards send/reply to the lease (`:235-270`).
- The exact lease rebuilds `HarnessSessionInfo` with only `{transcript}` and
  throws for prompt/reply/stop
  (`Core lib/harness/local/exact_local_transcript.dart:49-69,440-455`).
  `openExactSource` likewise constructs transcript-only metadata
  (`Core lib/harness/local/local_harness_host.dart:749-779`).
- Exact-source resolution accepts only evidenced source tuples; it does not
  choose by cwd, title, newest file, or recency
  (`Core lib/harness/local/exact_source_resolver.dart:24-45,67-105`).

### Live local differs from file history

A process that Studio owns in `StudioMux` has `prompt` with or without transcript;
`_LiveSessionHandle.sendPrompt` calls `MuxSession.sendLine`
(`Core lib/harness/local/local_harness_host.dart:80-116`). The composer works when
that handle also advertises `transcript`. A local provider without a configured
reader may have terminal + prompt but no conversation/composer tab. Transcript
availability is derived from configured reader format + log directory
(`Core lib/harness/local/local_harness_host.dart:1022-1032`). Mux line input is
not protocol-level continuation of an older history ID.

## Exact Hub composer and send pipeline

For an external handle:

`HarnessSessionHandle.info.capabilities`
-> `HubSessionView` creates a conversation page only when `transcript` exists
-> `HubChatView` sets `HubComposer.enabled` from `prompt`
-> `HubComposer` uses `enabled` for both text-field editability and send-button
   readiness
-> `_submit` calls `_send`
-> `_send` checks nonempty text, `_sending == false`, and `prompt`
-> `handle.sendPrompt(body)`.

Evidence: `Core lib/harness/harness_host.dart:108-154,221-238`;
`Core lib/harness/ui/hub_session_view.dart:319-353`;
`Core lib/harness/ui/hub_chat_view.dart:327-355,452-464,607-613,634-684`.

Empty input and an in-flight send are ordinary guards. The external Hub composer
is text-only: `_submit` passes an empty attachments list, and `_send` rejects an
empty body. With prompt capability, its text field is not disabled merely because
a send is in flight. The external composer does not use `idle`/`done`/`working`/
`blocked` status to disable input. `interactiveReady` is parsed from Herdr JSON
but is not consumed by composer capability logic
(`Core lib/harness/herdr/herdr_models.dart:71-94,112,139-154`).

## Herdr: transcript attachment does not turn it read-only

- Legacy `HerdrHost.open` constructs a terminal handle with no transcript
  (`Core lib/harness/herdr/herdr_host.dart:222-269`). It retains prompt
  capability, but the UI has no conversation/composer tab.
- Independent `openView` reads the current pane, optionally opens its exact local
  transcript and creates an independent terminal
  (`Core lib/harness/herdr/herdr_host.dart:275-309`).
- Transcript binding is omitted when `agentSession` is missing/incomplete or its
  agent differs from `agentKind`; supported-source failures propagate instead
  of falling back to another log (`:312-340`).
- `HerdrSessionHandle` adds transcript capability to the Herdr base capabilities
  (`Core lib/harness/herdr/herdr_session.dart:74-88`), preserving prompt.
- Its send checks detachment/stop/rebinding, validates the pane identity, and
  calls `_cli.prompt(exactTarget ? paneId : target, text)` exactly once
  (`Core lib/harness/herdr/herdr_session.dart:179-190`). This is Herdr pane
  control, not the local Claude/Codex/Pi resume protocol.

## Minimal continuation/interface change

Do not change the transcript reader into an executor, and do not merely add
`prompt` to file rows or remove the UI check: both local file handles reject
`sendPrompt`.

The minimum necessary boundary is a provider continuation opener that returns a
program-backed session control for the **same exact provider session identity**.
Keep the current exact reader as a separate paged history view, then compose that
reader with the continuation handle for the shared timeline. The continuation
handle must expose truthful send/stop/approval capabilities and report opening,
ready or unavailable state. Defer startup until a user action when practical;
reading historical messages alone should not start a CLI. Serialize open/send
per exact identity and never silently create a fresh session on resume failure.

Current `HarnessSessionHandle` has `sendPrompt`, `reply`, transcript and stop,
but no resume/open-session method or observable readiness contract
(`Core lib/harness/harness_host.dart:13-43,128-154,221-238`). Add the resume
opener at the provider/host boundary; keep exact `(host, provider, session,
sourceKind, sourceRef)` identity in the returned handle/cursor
(`Core lib/agent_ui/models/agent_session_identity.dart:1-26`). The existing
`HubComposer.enabled` conflates draft editing and execution, so separate
`inputEnabled` from `canSend`/control readiness. History-only records can then
retain editable drafts without advertising a dead send path.

The PRD requires Codex app-server, Claude stream-json, Pi RPC and evidenced ACP
for other supported CLIs. No such local continuation adapters were found in the
inspected Core/App Dart source or the App `companion/` code. Existing local
`launch` is a PTY start (`Core lib/harness/local/local_harness_host.dart:791-828`),
local live send is a terminal line (`:113-116`), and the App companion sidecar is
a separate subsystem. Protocol methods and versions must come from the lead's
versioned protocol research; this report does not invent methods.

## Exclusions and caveats

- The three findings above are presentation gates. Local history has the extra
  backend prohibition, so a UI-only change does not resume it.
- Home's saved snapshot stores no capability or source tuple
  (`Core lib/harness/hub/agents_snapshot.dart:74-86,104-126`). It may preserve a
  stale display row, but the open path uses the returned current host handle;
  the snapshot is not the send gate.
- The app's `companion/remote_agent` sidecar has independent input-control fields
  (`App companion/remote_agent/src/agent/tool-streams.ts:28,233,291`). That is a
  different session surface from the Core Agents Hub composer.
- No local checks were run. No App/Core product source was changed. Only this
  assigned report was written; lead owns implementation, Git and hosted CI.

## Three root conditions (concise)

1. **History handle:** only `transcript`; send disabled and backend throws.
2. **No transcript capability:** conversation/composer tab is not constructed.
3. **Studio signed out:** built-in pane is replaced by the login guide.

Herdr origin alone is not a condition: a bound transcript can retain Herdr's
prompt capability.
