# Shared timeline rework: acceptance and design review

Read-only review for Core w6A:p1. This file is the only artifact written.
No Core source, App source, workflow, Git state or cloud run was changed.

## 0. Scope, sources and observed revisions

| Item | Observed value |
| --- | --- |
| App worktree | `E:/MyNewProjects/Temp/qflistudio-next-agent-cli-adapters-20261202`, branch `feat/agent-cli-adapters`, HEAD `621876b35579eee122c60f5a4717857fa46bd882`. |
| App parent | `685f1fbb3689a05e406934f5d807823474e8f675`. The new commit adds only task documents. |
| Core checkout read | `E:/MyNewProjects/QFLIProjects/qflistudio-core`, branch `main`, HEAD `3145f0bb4ea04b1dbb11741fd6d4b339ce32a32b`. |
| Core pin in the task PRD | `acf0720a4b75f2b27ce800b0f7259be0ae68f0c6`. |
| Difference for the reviewed files | `git diff acf0720… main -- lib/agent_ui test/agent_ui` is empty, so every `lib/agent_ui` line number below applies to both revisions. |
| App → Core link | `App pubspec.yaml:17-18` declares `qfli_studio_core: path: ../qflistudio-core`. No resolution was run. |

`Core lib/agent_ui` has no Flutter-independent copy elsewhere. All shared
timeline code that the request touches is in these 9 files:

```
lib/agent_ui/agent_ui.dart
lib/agent_ui/controllers/agent_conversation_controller.dart
lib/agent_ui/models/agent_conversation_event.dart
lib/agent_ui/models/agent_conversation_page.dart
lib/agent_ui/models/agent_session_identity.dart
lib/agent_ui/widgets/agent_conversation_event_tile.dart
lib/agent_ui/widgets/agent_conversation_text.dart
lib/agent_ui/widgets/agent_conversation_timeline.dart
lib/agent_ui/workspace/*.dart
```

## 1. Verdict against the user's final standard

Current state fails five of the nine requirements outright, passes two, and
partially meets two. Details and the exact blocking line follow each row.

| # | Requirement | Current state | Blocking source |
| --- | --- | --- | --- |
| 1 | No process cards, borders, colour blocks, shadows or rounded corners | **Fails.** Every row is a `Material` with a container colour and 12 px radius. Process rows use `surfaceContainerLow`; user rows use `primaryContainer`. | `agent_conversation_event_tile.dart:93-99` |
| 2 | Centre content at max 760 logical px with responsive narrow padding | **Fails.** The timeline applies a flat `EdgeInsets` and never constrains width. No 760 width constant exists in `Core lib`; the only match is the seconds-per-year literal in `offline_text_tool_pages.dart:258`. | `agent_conversation_timeline.dart:21,279-311`; `hub_chat_view.dart:437`; `chat_transcript.dart:41` |
| 3 | Only user messages may use a light bubble | **Partially passes.** User rows get `primaryContainer`; everything else gets `surfaceContainerLow`. The assistant therefore also has a filled, rounded container, which the standard forbids. | `agent_conversation_event_tile.dart:94-98` |
| 4 | Adjacent same-level process records collapse in two levels with real aggregate facts | **Fails.** Each process row is an independent disclosure. There is no grouping pass, no turn-level container and no aggregate summary over a group. | `agent_conversation_timeline.dart:213-227` builds one row per event; `agent_conversation_event_tile.dart:87-131` has a single `_expanded` flag |
| 5 | Final answer, filename with +/−, errors, pending approval/question stay directly visible and never fold | **Partially passes.** User/assistant text is always built (`_ordinary`), a collapsed tool row still shows its `失败` status label in the header metadata, and `trailing` controls sit outside the disclosure. Folded are the error *message* text, the changed-filename list and the `+/−` counts, so a collapsed `toolResult` or `fileChange` hides exactly the facts the standard names. | `agent_conversation_event_tile.dart:81-84,118-128,138-143,230-280,301-355` |
| 6 | Normal line height, comfortable group and message spacing | **Fails.** Line height is 1.5 and the row gap is 8 px. Both were tuned for the earlier compact request this standard replaces. | `agent_conversation_event_tile.dart:93,291,348` |
| 7 | Running: expand the newest item, collapse it when done | **Fails.** `_expanded` starts from `initiallyExpanded`, which no caller sets, and only changes on a user tap. Nothing reacts to `running → completed`. | `agent_conversation_event_tile.dart:44-45,72-84` |
| 8 | Manual collapse state survives updates | **Passes.** PageStorage keyed by `(widget.key, event.id)` restores a user's choice across row disposal and re-renders, and resets only when `event.id` changes. | `agent_conversation_event_tile.dart:47,56-72,74-79` |

Two further requirements are met today and must not regress:

- Collapsed detail builds nothing: no `Offstage`, no `maintainState`, and no
  live-text listener while collapsed
  (`agent_conversation_event_tile.dart:118-120`, with the only
  `ValueListenableBuilder` inside `_buildDetails` at `:239-244`).
- Two-level disclosure is not possible yet, but the single-level disclosure is
  keyboard-reachable with a ≥44 px header
  (`agent_conversation_event_tile.dart:145-154`).

## 2. Real source locations for the rework

### 2.1 The row container that must lose its card

`agent_conversation_event_tile.dart:87-131` is the whole visual identity of a
row today:

- `:93` `Padding(const EdgeInsets.only(bottom: 8))` — message gap.
- `:94-99` `Material(color: … , borderRadius: BorderRadius.circular(12))`.
- `:104-117` ordinary rows get a 12/10/12/0 label band with a kind title.
- `:118-120` `if (_ordinary || _expanded) _buildDetails(context)` — the passing
  "collapsed builds nothing" rule.
- `:122-128` `trailing` slot, already outside the disclosure.
- `:230-280` `_buildDetails` container, `EdgeInsets.fromLTRB(12, 8, 12, 12)`.

Deleting the `Material` and the radius satisfies requirement 1. To keep a user
bubble, the user branch needs its own decorated container and the assistant and
process branches need none.

### 2.2 Grouping, aggregation and the running rule

- `agent_conversation_timeline.dart:213-227` `_buildRow` is the only place that
  converts one `AgentConversationEvent` into one row. Grouping must be inserted
  here or in a projection above the `SliverList` delegate at `:277-305`.
- `agent_conversation_event_tile.dart:138-144` `_buildHeader` already assembles
  real metadata: status (`:139`), duration (`:140-141`), file summary
  (`:142-143`), and a two-line summary (`:164-171`). The same values can feed a
  group header, so no new data source is needed.
- `agent_conversation_event_tile.dart:384-406` `_fileSummary` already sums
  `additions`/`deletions` but only when *every* file supplies both counts. A
  partial group must print the count of files with unknown counts rather than a
  partial sum. This is the "real aggregate facts" constraint.
- `agent_conversation_event_tile.dart:44-45,72-84` is the whole expansion
  state machine. The running-latest rule needs a new input here, for example
  `isNewestRunning`, plus a rule that a user collapse wins until the status
  leaves `running`.

### 2.3 Visibility of errors, filenames and approvals

- `agent_conversation_event_tile.dart:301-355` `_buildFile` (path plus `+/−`
  at `:302-315`), `:283-299` error colouring and `:249-267` plan steps are all
  rendered only inside `_buildDetails`. The `失败` status word itself is header
  metadata (`:138-143`), which is why `chat_transcript_test.dart:227-235`
  passes with only the error *message* hidden.
- `chat_transcript.dart:944-962` passes a `trailingBuilder` from
  `ChatMessageTile`. Today that slot carries only `AiGeneratedBadge` and
  `_MessageActionsButton`, not errors or changed files.
- `hub_chat_view.dart:438-449` supplies `HubRequestCard` as `trailing`. That is
  why pending approval/question visibility already works for harness
  conversations and not for the built-in path.
- `chat_transcript.dart:489-499` puts `WriteApprovalCard` as a separate sliver
  row, not inside a tile. Approval is therefore already always visible for the
  built-in path; only its card chrome is out of standard
  (`write_approval_card.dart:25-29` uses `Card` with `secondaryContainer`).

A correct implementation lifts errors and changed filenames into an
always-built part of the row, and leaves reasoning text, tool arguments, tool
output and diffs behind disclosure.

### 2.4 Width, padding and spacing

- `agent_conversation_timeline.dart:21` default `EdgeInsets.all(12)`;
  `:279-311` splits that padding across the two slivers. Neither wraps the
  viewport in a max-width box.
- `hub_chat_view.dart:437` overrides padding to `EdgeInsets.all(8)`.
- `chat_transcript.dart:41` keeps its own default `EdgeInsets.all(12)`.
- `workbench_agent_pane.dart:656-681` passes no padding, so it inherits 12.
- `agent_dock.dart:136` and `workbench_agent_pane.dart:686-691` show the pane is
  an 8 px-padded column beside the editor at wide widths, so the *available*
  width in the dock is roughly `agentPaneWidth = 400`
  (`lib/layout/breakpoints.dart:19`). A 760 px centre constraint only bites in
  the standalone Home/Agents view, not in the dock.

Consequence to state in the design: the 760 px rule is a cap, and the dock
narrow case must keep the same visual rhythm without inventing a second
breakpoint. `lib/layout/breakpoints.dart:1-30` is the only allowed place for
new width constants; a `conversationMaxWidth = 760` belongs there.

### 2.5 Nested disclosure that already exists

`lib/chat/thinking_bubble.dart:96-107,159-162` is a second, older disclosure
implementation for reasoning with its own `Material`, radius 12, its own
`Timer.periodic` ticker (`:83-93`) and its own 240 px streaming cap (`:40`). It
is not used by `agent_ui` today (`ThinkingBubble` has no production caller; only
`test/thinking_bubble_test.dart` constructs it). If the rework needs a running
counter, do not copy the ticker; the timeline already avoids per-row tickers
deliberately (`agent_conversation_timeline.dart:206-208` comment, and
`agent_conversation_event_tile.dart:220-227` status icon without animation).

## 3. Data constraints the aggregate summary must respect

The grouping design cannot invent facts. These are the actual guarantees in the
model and the three local readers.

1. **Order is source order, not time order.**
   `models/agent_conversation_event.dart:109-113` states events are ordered by
   source, not by time, and that a live update replaces the whole event with the
   same ID. `at` is optional (`:141`). Any "adjacent" grouping must therefore use
   list adjacency, never timestamp sorting.
2. **`turnId` is optional and provider-shaped.**
   `:143` declares `String? turnId`; `:177` decodes it. Producers:
   `codex_log_reader.dart:142-145` reads `turn_id`/`turnId`;
   `claude_code_log_reader.dart:182-185` reads the same keys;
   `pi_log_reader.dart:187-190` reads the same keys; the built-in path
   `vibe_agent_facade.dart:1144-1193` never sets it. A group keyed only by
   `turnId` would put every built-in tool call in one group. Use
   `turnId` when present, otherwise a user-message boundary, and say so.
3. **`status` can be `unknown` and must not be upgraded.**
   `:301-306` returns `unknown` for unrecognised values and keeps the raw string
   in `rawStatus` (`:153`, decoded at `:187`). The comment at
   `models/agent_conversation_event.dart:20-21` is explicit that an unknown state
   is never presented as completed. A group aggregate must render "状态未知" and
   must not infer success from the absence of errors.
4. **Counts are real or absent, never estimated.**
   `AgentFileChange` uses `int? additions`/`int? deletions`
   (`:72-73`) and the readers only fill them from source integers
   (`codex_log_reader.dart:504-511`, `claude_code_log_reader.dart:427-434`). The
   built-in path supplies paths only (`agent_message_event.dart:33-35`,
   `vibe_agent_facade.dart:1185-1187`). So "+/−" is available for Codex and
   Claude, unavailable for built-in and Pi unless the source has it.
5. **Duration is optional and per record.**
   `:142` `int? durationMs`; readers fill it from `duration_ms`/`durationMs`/
   `wall_time_ms` (`codex_log_reader.dart:462-466`,
   `claude_code_log_reader.dart:388-392`). A group total is a sum of known
   durations only, and must state how many members lack a duration.
6. **`text` is the full payload; `summary` is the display line.**
   `codex_log_reader.dart:133-137` sets `text: detail` and
   `summary: legacyText`. Aggregates must be computed from structured fields
   (`status`, `durationMs`, `files`, `toolName`), never by parsing `text`.
7. **Bounded pages mean a group can be split.**
   `controllers/agent_conversation_controller.dart:44-45` caps pages at 80 and
   200; `:288` merges earlier pages by prepending unseen IDs; `hub_chat_view.dart:22`
   caps the live backlog at 400. A group whose members straddle a page boundary
   must render as two groups with correct individual aggregates, not one group
   with silently missing members.
8. **Event identity is stable and replay replaces in place.**
   `:225-245` `applyLive` replaces by ID and never appends a duplicate. Group
   membership must be derived from IDs, and a replacement must not move a row.
9. **Approval and question identity lives outside the event.**
   `harness_host.dart:179-196` holds `requestId`/`options` on `TranscriptEvent`;
   `hub_chat_view.dart:363-373` de-duplicates answered requests by `requestId`.
   Group-level folding must not swallow those controls.

## 4. Golden screenshot matrix: old vs new

Facts that constrain the matrix:

- No golden test exists anywhere in Core. `matchesGoldenFile` has zero hits in
  `test/`.
- The only image producer is
  `test/screenshots/workbench_screenshots_test.dart`, gated by
  `QFLI_SCREENSHOTS=1` and run by `core-check.yml:416-473` on `ubuntu-24.04`
  after `apt-get install fonts-noto-cjk` (`:431-434`).
- Its current matrix is exactly three sizes × two themes
  (`:84-88`): `1440x900` desktop, `1024x768` desktop, `1180x820` tablet. There
  is **no narrow and no phone row**, so the narrow standard is currently
  unphotographed.
- Captured scenes per configuration (`:155-345`): `welcome`,
  `explorer-projects`, `explorer-files-editor`, `editor-agent`, `settings`,
  `more-menu`. The transcript scene is `editor-agent` and it contains exactly
  one assistant event (`:264-278`).
- Artifact name `workbench-screenshots-<sha>` with path
  `qfli_studio_core/build/screenshots/*.png` (`core-check.yml:465-473`).
  `**/build/` is git-ignored (App `.gitignore:36`), so images live only as
  artifacts.

### Proposed matrix (before → after, same runner, same fonts)

| Axis | Values | Why this value |
| --- | --- | --- |
| Form factor / width | `1440x900` desktop; `1024x768` desktop; `1180x820` tablet; **`760x1024` narrow**; **`390x844` phone-narrow** | Keeps the three existing rows for diffability, adds the two the standard names. 760 is the cap boundary; 390 is the real narrow case where padding must shrink. |
| Theme | `light`, `dark` | Already captured; colour-block removal must be proven in both. |
| Status scene | `running` (last process item expanded, earlier items collapsed), `completed` (everything collapsed), `error` (error row directly visible) | Requirement 7 needs a running capture, requirement 5 needs an error capture. |
| Process density | `1` process record; `3` adjacent same-level records; `12` adjacent records | Proves two-level folding and the "adjacent" rule, and proves a large group stays folded at default. |
| Aggregate facts | group with full `additions`/`deletions`; group with partial counts; group with `status: unknown` | Proves real sums, the unknown-count wording and the no-inference rule from §3. |
| Approval / question | pending approval visible; pending question with 2 and with 4 options | Proves controls stay visible and do not fold. |
| Message mix | user bubble + final assistant answer + folded process group + changed filename with `+n/−n` | This single frame is the acceptance frame for requirements 3, 4 and 5 together. |

### Exact file names to emit

Keep the existing stem convention so old and new are comparable:

```
1440x900-light-<scene>.png        … existing, must stay byte-diffable
760x1024-light-<scene>.png        … new narrow cap
390x844-light-<scene>.png         … new phone-narrow
<w>-<theme>-transcript-mixed.png  … user+final+folded group+filename
<w>-<theme>-transcript-running.png
<w>-<theme>-transcript-error.png
<w>-<theme>-transcript-approval.png
<w>-<theme>-transcript-question-4.png
<w>-<theme>-transcript-group-partial.png
<w>-<theme>-transcript-group-unknown.png
```

Before/after comparison is a single PR comment carrying two artifact links from
the same workflow, one from the base SHA and one from the head SHA. Do not add
committed golden PNGs; `**/build/` is ignored and the repository policy forbids
committing generated images.

### What the screenshot suite must assert, not just capture

Screenshots alone cannot prove requirements 4, 7 and 8. Add widget assertions in
`test/agent_ui/agent_conversation_widgets_test.dart`, which already has the right
harness (`_timelineHost`, `_toggle`, `_details` at `:414-455`):

- No `Material` with a border radius exists for non-user rows: assert the
  absence of `Material` descendants inside a process row, or assert the row's
  decorated box count is zero.
- Max width: at a 1440 px surface, assert the widest row's `getRect().width`
  is ≤ 760, and at 390 px it equals the surface minus the narrow padding.
- Group folding: with 12 adjacent process events, assert one group header, zero
  detail subtrees, and the aggregate text contains the exact file count.
- Running rule: pump a group whose last member is `running`, assert it is
  expanded; replace that member with `completed`, assert it collapsed without a
  tap; repeat with a user collapse in between and assert the user choice holds.
- Always visible: with a collapsed `toolResult` carrying `status: error` and a
  `fileChange` carrying `+12/−3`, assert both texts are found while
  `agent-event-details-*` is absent.

Existing assertions that will break and must be updated deliberately, not
deleted:

| Test | Line | What breaks |
| --- | --- | --- |
| `agent_ui/agent_conversation_widgets_test.dart` "44 pixel header…" | `226-263` | Header key may move to the group header. |
| same file, "collapsed rich rows build neither detail nor live listeners" | `37-116` | Still valid; the toggle key must remain per event ID. |
| same file, "expansion returns after a disposed lazy row" | `193-224` | PageStorage identifier changes if grouping changes the row key. |
| same file, "pending trailing controls act without expanding history" | `118-147` | Grouping must keep the trailing slot outside the disclosure. |
| `chat_transcript_test.dart` "失败" toggle case | `227-235` | Error text becomes always visible, so `expect(find.text('路径超出项目目录'), findsNothing)` at `:229` must flip to `findsOneWidget`, and the tap at `:232` becomes redundant. |
| `agent_file_card_test.dart` `expandTool` helper | `45-55` | Filename becomes always visible, so `expect(details, findsNothing)` before the tap cannot stay as-is; the tap must still open the file. |
| `workbench_agent_pane_test.dart` details absent/present + `12 行` | `327-332` | Same shift for the built-in path; tool output text must stay folded while the filename stays visible. |
| `thinking_bubble_test.dart` streaming-collapse cases | `55-131,211-243` | Applies only if `ThinkingBubble` is re-styled or removed; its 240 px cap and ticker behaviour are asserted there. |

## 5. Risks the implementer must record

1. **Two disclosure implementations.** `ThinkingBubble` and the tile both
   implement reasoning disclosure with different chrome. If the tile absorbs
   reasoning grouping and `ThinkingBubble` stays reachable from any route, the
   standard is violated on that route. `ThinkingBubble` currently has no
   production caller; confirm that before deleting or re-styling it.
2. **Grouping changes lazy-row identity.** `agent_conversation_timeline.dart:117-157`
   anchors the reading position on mounted row contexts keyed by event ID
   (`_visibleAnchor` at `:117`, `_restoreAnchor` at `:139`). A group that
   replaces N rows with 1 changes row heights non-uniformly. The existing
   anchor path must keep working, and the variable-height prepend test
   (`test/agent_ui/agent_conversation_widgets_test.dart:265-300`) must be
   extended to a prepend that merges an earlier page into an existing group.
3. **`applyLive` replaces in place, grouping must too.** A replacement that
   changes a member's `status` may move it between groups. Deriving groups from
   IDs on every build without changing the event list order keeps
   `controller._events` authoritative.
4. **Built-in path lacks `turnId`.** Tool calls from `vibe_agent_facade.dart`
   carry `toolCallId` but no `turnId`, so group boundaries on that path must come
   from user/assistant message positions.
5. **760 px cap inside the 400 px dock is a no-op.** Do not "fix" this by
   widening the dock; `breakpoints.dart:17-19` documents why 400 was chosen.
6. **No colour at all is stricter than "no colour blocks".** Errors still need
   to be distinguishable. Use `colorScheme.error` on text and an icon, not a
   filled container, so requirement 1 and requirement 5 both hold.
7. **`ThinkingBubble` is a second, unreferenced disclosure.** It carries its own
   radius-12 `Material` and a 1 Hz ticker
   (`lib/chat/thinking_bubble.dart:40,83-93,159-162`). Confirm no caller before
   either re-styling it or removing it, otherwise the standard is violated on
   that route.

## 6. Handoff to Core w6A:p1

Ownership: `lib/agent_ui/**` stays with w6A:p1. This review changes nothing
there. Root keeps Git, CI dispatch and the Core PR.

Ordered next steps for w6A:p1:

1. Add `conversationMaxWidth` to `Core lib/layout/breakpoints.dart` and a
   centring wrapper in `agent_conversation_timeline.dart:265-317`. Compose the
   narrow padding from the existing `EdgeInsets` parameter so the two existing
   call sites (`hub_chat_view.dart:437`, `chat_transcript.dart:41`) keep
   compiling.
2. Replace `agent_conversation_event_tile.dart:87-131` container chrome: user
   branch keeps a single light bubble, assistant and process branches render on
   the surface with no decoration.
3. Introduce a group projection above `_buildRow`
   (`agent_conversation_timeline.dart:213-227`) using the §3 rules, and render a
   two-level disclosure with a header that reuses the `_buildHeader` metadata
   (`agent_conversation_event_tile.dart:138-144`) and `_fileSummary` (`:384-406`).
4. Lift error text and changed filenames out of `_buildDetails`
   (`agent_conversation_event_tile.dart:230-355`) into the always-built part,
   keeping reasoning/tool-arguments/tool-output/diff folded.
5. Add the running-latest rule to the expansion state machine
   (`agent_conversation_event_tile.dart:44-45,72-84`) with an explicit
   user-collapse override.
6. Extend `test/agent_ui/agent_conversation_widgets_test.dart` with the
   assertions in §4, and update the six existing assertions listed there.
7. Extend `test/screenshots/workbench_screenshots_test.dart:84-88` with the
   narrow and phone rows and add the scene builders for the matrix in §4.
8. Validate only on GitHub Actions: `core-check` main, canonical, legacy,
   relocated, screenshots; then `core-consumer-check`; then the App focused
   workflow `agent-conversation-ui.yml`. Record exact Core/App SHAs and job
   conclusions.

Acceptance for this request is not met by any hosted run that exists today.
Nothing in this review is a validation result, and no local command was run.
