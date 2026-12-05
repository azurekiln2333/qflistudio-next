# Saved session and provider inventory

Date: 2026-12-02. Task `.trellis/tasks/12-02-agent-cli-adapters`. Read-only source audit.

Scope: for each saved source or provider trace, record the `listSessions` path as CLI command or as file inventory, the opening and historical-fallback route, and who owns authentication. Programmatic listing wins over file scanning wherever the protocol supports it. File inventory is the fallback only.

Method: file and package inspection on this PC, plus official upstream sources read through the GitHub API. No local build, test, analyzer, dependency install, product run, WSL start or download. No product source edit.

## Run-time state readback

| Item | Value | Evidence |
| --- | --- | --- |
| Pi model in this pane | `deepseek-v4.1-flash`, provider `newapi` | `PI_MODEL=deepseek-v4.1-flash`, `PI_PROVIDER=newapi` |
| Reasoning level | `max` | `PI_REASONING_LEVEL=max` |
| Required model | `newapi/gpt-6.1-sol` | `AGENTS.md` Herdr section |
| Session file | `~/.pi/agent/sessions/--E--MyNewProjects-QFLIProjects-qflistudio-next--/2026-12-02T04-27-09-698Z_01a23501-a401-76f8-bc76-cbb18f2a2dff.jsonl` | `PI_SESSION_FILE` |

The fallback model is active in this session. Socket errors do not authorize a model switch, so root restores `newapi/gpt-6.1-sol` with `/model newapi/gpt-6.1-sol` in this pane before the next task starts. A sub-agent cannot change its own model.

## Contract the app already implements

`HarnessHost` is the single host contract. The UI depends on it and never on a provider CLI.

| Member | Meaning | Evidence |
| --- | --- | --- |
| `watchSessions()` | Live session list per host | `qflistudio-core/lib/harness/harness_host.dart:247` |
| `open(sessionId)` | Open an existing session | `harness_host.dart:249` |
| `launch(request)` | Start a new session | `harness_host.dart:250` |
| `HarnessSessionHandle.sendPrompt` / `reply` / `stop` / `detach` | Prompt, approval reply, end, leave | `harness_host.dart:231-238` |
| `HarnessPagedTranscriptHandle.readTranscriptPage` / `loadEarlier` | Bounded history paging | `harness_host.dart:80-92` |
| `HarnessSessionSource` | Opaque `agent` / `kind` / `source` / `value` tuple | `harness_host.dart:13-45` |
| `HarnessCapability` | `transcript`, `terminal`, `prompt`, `approve`, `stop` | `harness_host.dart:108` |

`listSessions` is currently a per-log-reader method, not a host method. Readers declare it in `TranscriptLogReader.listSessions` (`transcript_cursor_engine.dart:184`) and the local host consumes it at `local_harness_host.dart:886`.

## Provider matrix

| Provider | Saved trace location | Listing route | Protocol listing support | Opening / resume route | Auth owner |
| --- | --- | --- | --- | --- | --- |
| Claude Code | `~/.claude/projects/<encoded-path>/*.jsonl` | File inventory | No list method found in published sources; `--resume` is a TUI picker | `--resume`, `--continue`, `--session-id`, `-p --resume` for print mode | CLI owns it (Claude login) |
| Codex | `~/.codex/sessions/YYYY/MM/DD/rollout-*.jsonl` | `thread/list` over app-server | Yes | `thread/resume` over app-server | CLI owns it (ChatGPT login or API key) |
| Pi | `~/.pi/agent/sessions/--<path>--/<timestamp>_<session-id>.jsonl` | File inventory, because RPC has no list command | No list command | `switch_session` with `sessionPath` | CLI owns it (`pi` login) |
| ACP agents | Agent-defined. Not read by this app today | `session/list` | Yes, capability-gated | `session/load` for full history, `session/resume` for a bare resume | Agent owns it through `authenticate`, or a terminal login method |

## Codex

### Saved trace on this PC

- Root is `~/.codex/sessions`, declared as `logDirectory` in `harness_provider.dart:214-218`.
- Layout is `sessions/YYYY/MM/DD/rollout-*.jsonl`, documented in `codex_log_reader.dart:3-5`.
- The reader walks at most depth 4 and 40 files, newest first: `codex_log_reader.dart:36-40`, `transcript_log_reader.dart` `recentJsonlFiles` applies `maxDepth`.
- Each file becomes a `LogSessionRef` with id `log:codex:<relative path>`: `codex_log_reader.dart:70-75`, `transcript_log_reader.dart` `logSessionId`.
- A parallel index exists at `~/.codex/session_index.jsonl` with `id`, `thread_name`, `updated_at`. This app does not read it.

### Programmatic listing through app-server

App-server is a JSON-RPC surface over stdio. Confirmed client methods from the published schema:

| Method | Purpose | Evidence |
| --- | --- | --- |
| `thread/list` | Enumerate saved threads | `codex-rs/app-server-protocol/schema/json/ClientRequest.json` |
| `thread/read` | Read one thread | Same schema |
| `thread/start` | Start a thread | Same schema |
| `thread/resume` | Resume a saved thread | Same schema |
| `thread/fork` | Fork a thread | Same schema |
| `turn/start` | Start a turn | Same schema |
| `turn/steer` | Steer a running turn | Same schema |
| `turn/interrupt` | Interrupt a turn | Same schema |
| `account/read` | Read the signed-in account | Same schema |
| `account/login`, `account/logout` | Account session control | Same schema |

Official sources, pinned to the schema the product targets:

- Protocol schema at tag `rust-v0.173.0` (commit `fcff6f6317b59220fa4a928b10c8f75cc706960d`): `https://github.com/openai/codex/blob/rust-v0.173.0/codex-rs/app-server-protocol/schema/json/v2/ThreadListParams.json` and `.../schema/json/ClientRequest.json`.
- Behaviour: `https://github.com/openai/codex/blob/rust-v0.173.0/codex-rs/app-server/README.md`.
- The same file on `main` carries the same list filters, so the contract is not a pinned-only artifact.

Behaviour the app must honor, read from the pinned README and schema:

- `thread/list` takes `currentAccountOnly` and scopes history to the current account: README `:57-73`.
- Listing is paginated. `nextCursor: null` is the only exhaustion signal: README `:67`, `:79`.
- `thread/list` returns `readStates` for the returned page: README `:98`.
- Resume, start and fork must be followed by `thread/read` to reach history: README section "Thread read state".
- `includedThreadIds` and `excludedThreadIds` each accept up to 100 ids. Invalid ids or more than 100 entries return `-32602`: README `:59-63`.
- Duplicates count toward the 100-entry limit. They do not fail: README `:64`, schema description "Up to 100 entries; invalid IDs or a larger list are rejected, never truncated".
- Unknown but well-formed ids are not an error. An id absent from the index simply produces no match: README `:70-71`, "IDs absent from its index produce no match". `-32602` applies to invalid ids, not unknown ones.
- Exclusions win when an id appears in both arrays, and the same filters must be resent with each cursor: README `:68-69`.
- Older servers ignore `includedThreadIds`, so a client must establish support before treating a missing match as a deletion: README `:72-73`.
- `useStateDbOnly: true` restricts listing to the state DB and returns `-32603` when the DB cannot serve the query: README `:75-77`.

`-32603` is not proof that history is exhausted. Callers retry: README `:78-79`.

### Who owns authentication

The Codex CLI owns it. `~/.codex/` holds `config.toml`, `auth`-dependent state and `installation_id`; the app never reads a token. The README documents two CLI login modes: ChatGPT sign-in, or an API key.

### What this app does today

Core does **not** open a Codex protocol session. `lib/harness` contains no `app-server`, `thread/` or `initialize` reference. Two separate routes exist today, and they must not be conflated.

| Route | Transport | State | Evidence |
| --- | --- | --- | --- |
| Core `LocalHarnessHost` session list | Reads `~/.codex/sessions/**/rollout-*.jsonl` from disk | File inventory. Read-only history projection | `codex_log_reader.dart:30-47` |
| Core `LocalHarnessHost` launch | Starts `codex` in a PTY launcher | TUI only. No protocol control | `local_harness_host.dart:792-830` |
| Companion `CodexBridge` | JSON-RPC over a WebSocket tunnel to the Desktop daemon | Full protocol control: list, read, resume, prompt, approve, interrupt | `companion/remote_agent/src/agent/codex-rpc.ts:1-2`, `:56-67`, `:98-104` |

The companion does not spawn a fresh app-server. It connects to the already-running Codex Desktop daemon and relays bytes:

1. It requires `~/.codex/app-server-control/app-server-control.sock` and fails with `Codex Desktop daemon 未运行` when absent: `codex-rpc.ts:58-59`.
2. It spawns only `codex app-server proxy --sock <sock>`: `codex-rpc.ts:61`.
3. It wraps the child's stdio in a `Duplex` and speaks WebSocket over it, `ws://localhost/`: `codex-rpc.ts:65-66`. The socket is a byte tunnel, not JSONL. The file states this at `:1-2`.
4. It performs `initialize` with `capabilities.experimentalApi: true`, reads `userAgent`, then sends `initialized`: `codex-rpc.ts:98-105`.
5. It gates write control on daemon version, requiring at least `0.160`: `codex-rpc.ts:100-103`. Older or unknown daemons stay read-only rather than assuming control.

Consequence: a new Core adapter must not reuse the Desktop proxy path for local sessions. For local use it launches its own app-server process over stdio. The proxy route stays a companion-only concern for an already-running Desktop daemon.

### Methods the companion calls, and their schema status

| Method | Called at | In pinned `0.173.0` schema | Note |
| --- | --- | --- | --- |
| `initialize`, `initialized` | `codex-rpc.ts:98`, `:104` | Yes | Handshake |
| `thread/list` | `codex.ts:52` | Yes | Uses `useStateDbOnly: true`, `sortKey`, `limit`, `cursor` |
| `thread/read` | `codex.ts:60` | Yes | `includeTurns: false` for metadata only |
| `thread/turns/list` | `codex.ts:66` | Yes | Turn paging, `itemsView: 'full'` |
| `thread/resume` | `codex.ts:93` | Yes | `excludeTurns: true` |
| `turn/interrupt` | `codex.ts:134` | Yes | Turn control |
| `project/list` | `codex.ts:44` | **No** | Absent from both `rust-v0.173.0` and `main`. See gap below |

### Verified gap: `project/list` and `projectId`

`codex.ts:44` calls `project/list`, and `:54` passes `projectId` to `thread/list`. Neither exists in the published protocol:

- Listing every client method in the pinned `ClientRequest.json` yields no `project/*` method. The `*/list` methods present are `app/list`, `experimentalFeature/list`, `hooks/list`, `mcpServerStatus/list`, `model/list`, `modelProvider/list`, `permissionProfile/list`, `plugin/list`, `skills/list`, `thread/list` and `threadSection/list`.
- `ThreadListParams` at `rust-v0.173.0` has 17 top-level properties. `projectId` is not one of them, and `main` is the same.
- Only `ProjectChangedNotification` exists, which is a server notification rather than a request method.

So that companion path either targets an unmapped vendor surface or is dead code with respect to this protocol version. A Core adapter must not copy `project/list` or `projectId`. Project grouping has to be derived from `cwd` or `threadSection/list`, which does exist.

### Remote protocol versus local inventory

| Capability | Local file inventory (Core today) | Remote protocol (companion) |
| --- | --- | --- |
| Session list source | Filesystem walk of `~/.codex/sessions` | `thread/list` with pagination |
| Freshness | 20-second timer plus manual refresh | Server push plus `thread/readState/changed` broadcast |
| Read state, unread marks | Not available | `readStates` in the list response |
| Account scoping | Not available | `currentAccountOnly` |
| Approval handling | Display only, no reply path | `serverRequest` replies plus `serverRequest/resolved` |
| Control | None beyond the TUI | Prompt, steer, interrupt, resume |
| Works without Desktop | Yes | No. Needs a running daemon and its socket |

A future Core adapter has to declare which of these two it implements per platform. On platforms where the Desktop daemon never runs, inventory remains the only available listing route.

## Pi

### Saved trace on this PC

- Root is `~/.pi/agent/sessions`, declared in `harness_provider.dart:221-225`.
- Layout is `--<path>--/<timestamp>_<session-id>.jsonl`, with `<path>` derived by stripping the leading separator and replacing `/`, `\` and `:` with `-`. Official: `docs/session-format.md:11-14` in the installed package, mirrored at `https://github.com/earendil-works/pi/blob/main/docs/session-format.md`.
- The first line is `{"type":"session",...}` metadata with `id`, `cwd`, `version`. Entries form a tree through `id`/`parentId`: `session-format.md:66-75`.
- The reader selects the leaf and walks ancestry: `pi_log_reader.dart:29-46`, `selectsRecordBranch` and `branchRecord`.
- Injection risk is already handled: record text is treated as data, and the reader skips the `session` header line for branch links.

### RPC surface and its verified gap

Pi exposes an RPC mode: `pi --mode rpc` with JSON on stdin and session events on stdout. Official: `docs/rpc.md:15-18`, `docs/rpc-commands.md`.

Confirmed session-related commands from `docs/rpc-commands.md`: `new_session` (`:130`), `get_state` (`:155`), `get_messages` (`:188`), `get_session_stats` (`:526`), `export_html` (`:569`), `switch_session` (`:592`), `fork` (`:610`), `clone` (`:638`), `get_fork_messages` (`:666`), `get_entries` (`:689`), `get_tree` (`:719`), `get_last_assistant_text` (`:747`), `set_session_name` (`:767`), plus `abort` (`:94`), `bash` (`:449`), `abort_bash` (`:511`), `compact` (`:367`).

Verified gap: there is no session-list command. Searching the full installed `docs/` tree for `list_sessions`, `listSessions`, `sessions_list` and "list sessions" returns no match. `switch_session` requires an explicit `sessionPath`:

```json
{"type": "switch_session", "sessionPath": "/path/to/session.jsonl"}
```

Evidence: `docs/rpc-commands.md:592-608`.

The interactive picker `pi --resume` or `/resume` is a TUI feature, not an RPC command: `docs/sessions.md:10-21`. So Pi listing must stay file inventory until upstream adds a list command.

### Which model answers a session

A session can carry `model_change` entries, and assistant messages name the physical model. Evidence: `session-format.md:99-102`. Inventory must read the model from the log, not from a global setting.

## Claude Code

### Saved trace on this PC

- Root is `~/.claude/projects`, declared in `harness_provider.dart:206-211`, with detect path `~/.claude/local/claude` at `harness_provider.dart:210`.
- Layout is `<encoded-path>/*.jsonl`, documented at `claude_code_log_reader.dart:3-8`. The reader walks depth 2 and 40 files.
- Titles come from a `summary` record when present, otherwise from `cwd`: `claude_code_log_reader.dart:61-66`.
- No `requestId` is produced, because Claude Code keeps permission prompts inside its TUI and does not write them to the log: `claude_code_log_reader.dart:7-8`. The UI therefore shows no approval button for Claude.

### Encrypted or redacted content

`redacted_thinking` and other unknown blocks are kept as opaque `unknown` events with the raw block source. The reader never converts encrypted or redacted bytes into readable reasoning. Evidence: `claude_code_log_reader.dart:330-338`.

### Listing and resume: verification status

No list method is published. Verified searches:

- The installed package ships `README.md`, `sdk-tools.d.ts`, `cli-wrapper.cjs` and `bin/claude.exe`. There is no bundled CLI reference and no `CHANGELOG.md`.
- `sdk-tools.d.ts` describes tool inputs and outputs only. A search for `session_id`, `resume`, `--print` and `stream-json` finds no CLI flag declarations.
- `cli-wrapper.cjs` accepts no `resume`, `continue`, `--print` or `stream-json` flag handling.
- `anthropics/claude-code` has no `docs/` directory at repository root. The published docs live at `code.claude.com/docs`.

What the official changelog does confirm, read from `https://github.com/anthropics/claude-code/blob/main/CHANGELOG.md`:

| Flag or command | Confirmed behaviour | Changelog line |
| --- | --- | --- |
| `--resume` | Resumes a saved session. Interactively it is a picker | `:41`, `:866`, `:936`, `:1163`, `:1371` |
| `--continue` | Resumes the most recent session | `:46`, `:93`, `:866` |
| `-p --resume` | Print mode resume. This is the programmatic route | `:41`, `:93`, `:1135` |
| `--session-id` | Sets a custom session id, and combines with `--resume` or `--continue` | `:2965`, `:11355` |
| `--fork-session` | Forks while resuming | `:11355` |
| `claude attach <name>`, `claude logs <name>` | Attaches to or reads a background session by name or id | `:4123` |
| `claude agents` | Lists background agent sessions with status | `:1349`, `:2129`, `:2134` |
| `claude rm` | Removes a session from the list without deleting it | `:2193` |

No published statement confirms a machine-readable session enumeration command. Until one is read, Claude listing stays file inventory in this app, and resume uses `claude -p --resume <id>` or `--continue`.

## ACP agents

ACP is a JSON-RPC protocol between an editor and an agent. Official sources: `https://github.com/agentclientprotocol/agent-client-protocol`, schema at `agent-client-protocol-schema/src/v1/agent.rs`.

### Confirmed agent-side methods

Read from `agent-client-protocol-schema/src/v1/agent.rs`, method-name constants near `:6892-6946`:

| Method | Purpose |
| --- | --- |
| `initialize` | Handshake and capability exchange |
| `authenticate` | Pick an advertised auth method |
| `auth/status` | Read current auth state |
| `logout` | Clear auth |
| `providers/list`, `providers/set`, `providers/disable` | Provider selection |
| `session/new` | New session |
| `session/load` | Load a session with previous messages |
| `session/resume` | Resume without returning previous messages |
| `session/list` | List sessions |
| `session/delete`, `session/archive`, `session/unarchive` | Lifecycle |
| `session/status`, `session/options`, `session/set_mode`, `session/set_config_option`, `session/set_title` | State and configuration |
| `session/prompt`, `session/cancel` | Turn control |
| `session/fork`, `session/close` | Branching and teardown |

### Capability gating

`SessionCapabilities` fields gate each session method. `list`, `delete`, `additionalDirectories` and `systemPrompt` are optional. An omitted or null field means the agent does not advertise support, while `{}` means it does. `session/list` therefore must be gated on `sessionCapabilities.list` from the `initialize` response.

`session/resume` is separately gated: it is available only when the agent supports `sessionCapabilities.resume`, and it returns no previous messages. `session/load` is the route that returns history.

### Listing contract

`session/list` takes `cwd` (absolute path), `cursor` and an unstable `archived` filter. The response paginates through `nextCursor`. Clients keep the same filter values while following the cursor. The `archived` filter is only valid when the agent advertises `sessionCapabilities.archive`.

### Authentication ownership

The agent owns credentials. `authenticate` takes a `method_id` that must appear in the `initialize` response. `AuthMethod` has two shapes: `agent`, where the agent handles the flow itself, and `terminal`, where the client runs the agent program interactively with extra `args` and `env`. An agent with several accounts should list one method per account.

Consequence for this app: an ACP host may call `session/list` directly instead of scanning files, and must handle the agent-advertised auth methods rather than storing credentials itself.

## Opening and historical fallback, as implemented

| Path | Behaviour | Evidence |
| --- | --- | --- |
| Explicit file binding | Accepts `kind` in `file`/`jsonl`/`session_file` with `source` in `local`/`file`/`jsonl`/`session_file`. Requires an absolute path and a readable regular file | `exact_source_resolver.dart:21-22`, `:59-60` |
| Herdr Pi path | Requires `kind: path`, `source: herdr:pi` and a `.jsonl` extension | `exact_source_resolver.dart:61-79` |
| Herdr Codex id | Requires a 36-character UUID, an exact filename suffix and a matching `session_meta.payload.id` | `exact_source_resolver.dart:81-101`, `_isCodexFilename`, `_validateCodexMetadata` |
| Ambiguity | Two matching Codex files throw instead of picking one | `exact_source_resolver.dart` `_findCodexFile` |
| Claude by id | Returns null. The project-directory encoding scheme is never guessed | `exact_source_resolver.dart:104-106` |
| Exact readers refuse discovery | A bound reader throws on `listSessions` | `claude_code_log_reader.dart:31-35`, `codex_log_reader.dart:31-35`, `pi_log_reader.dart:50-54` |
| Bounded search budgets | 50000 entries, depth 4, fail rather than return partial results | `exact_source_resolver.dart:23-24`, `:151`, `:158` |

## Executable discovery

Resolution order is fixed: configured absolute path, then provider `detectPaths`, then `PATH`, then platform install directories. Windows completes names through `PATHEXT` and defaults to `.COM;.EXE;.BAT;.CMD` when the variable is absent. Evidence: `executable_locator.dart:150-190`, `extensions` getter, `_probeInDirectory`.

The launcher then uses the resolved absolute path so every child process skips a second PATH walk: `executable_locator.dart:26-30`, `ResolvedHarnessProvider.launchSpec`.

Terminal requirement is enforced before launch. A provider with `requiresTerminal` fails when the backend allocates no PTY: `local_harness_host.dart:808-813`, `harness_provider.dart:70`.

## Session-list refresh loop

The local host never asks a provider CLI what sessions exist. It rebuilds the list from files on a timer and on demand:

- `refreshLogSessions()` walks every resolved provider that declares `hasTranscript`, builds a reader, and calls `listSessions(maxSessions: maxLogSessions)`: `local_harness_host.dart:871-899`.
- Failures degrade to warnings instead of breaking the panel: `FileSystemException` and `FormatException` are caught at `local_harness_host.dart:894-898`.
- Refresh runs every `logRefreshInterval`, default 20 seconds: `local_harness_host.dart:546`, `:954-957`.
- The provider registry reloads from disk: `provider_registry.dart:103` `load()`, `:137-140` `reload()`.

Consequence for this task: every provider that gains a protocol list command must be routed ahead of the file walk, and the file walk must remain the fallback for providers without such a command.

## Open questions

| Question | How it is answered |
| --- | --- |
| Whether `thread/list` covers archived threads | Read the `archived` filter semantics in `ThreadListParams` at the pinned tag |
| Whether Claude publishes a machine-readable session list | Read `code.claude.com/docs` CLI reference |
| Whether `project/list` is a documented vendor extension | Confirm with the Codex Desktop release notes, or drop it from the adapter |
| Which ACP agents this product should ship | Decide in design, not in this inventory |
| Which local platforms can host an app-server process | Desktop stdio child processes with a writable `CODEX_HOME`; JSON-RPC app-server does not require a PTY |
