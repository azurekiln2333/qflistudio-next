# Phone and large-screen workbench contracts

## 1. Scope / Trigger

Apply when changing app entry routing, retained editors, desktop/tablet chrome,
GitHub entry points, device classification, or Windows directory drops.
Implementation lives in sibling Core/App worktrees. Device acceptance remains
separate from cloud compilation and widget tests.

## 2. Signatures

- `QfliApp(formFactor: AppFormFactor?, githubController: GitHubAuthController?)`
  owns its default GitHub controller; injected controllers remain caller-owned.
- `resolveAppFormFactor(operatingSystem, displaySize, channel?)` resolves once
  at app entry. Desktop systems always return desktop. Native mobile reports
  phone/tablet. Fallback uses full display logical short side >= 600.
- `RetainedEditorController.activeSessionKey` and `resumeSession(key)` restore
  the exact session, including a saved workspace of the same primary project.
- `LargeScreenController.registerFiles(owner, WidgetBuilder)` exposes the real
  editor's file explorer. It owns presentation only, never a second editor.
- `HomeTab(embedded: false, showAgentsScope: true, onOpenProfile: null)` preserves
  phone defaults. The workbench uses embedded=true and showAgentsScope=false.
- `GitHubScope(controller, child)` shares authentication with Profile and Home.
- `DesktopFolderDrop(store, onOpen, onError, channel?).start()/dispose()` connects
  native intake to existing project registration and retained editor opening.

## 3. Contracts

- Phone retains Home-to-editor navigation. Desktop/tablet use the workbench as
  MaterialApp.home, with the retained editor host inside its center. Root
  dialogs therefore cover the whole workbench. Phone keeps its existing host.
- Window width only changes sidebar presentation. Narrow tablet/desktop windows
  remain workbenches. The resizable 208dp-default left rail and one center content region
  never become a phone project-list route. WorkbenchTheme is scoped below the
  app's common theme.
- The left rail holds 项目 / 会话 / 工具 / 教程, then the favourite projects,
  then 设置 and 我的 at the bottom. The center region swaps its content per
  activity; the rail does not move. A hidden body excludes input, focus and
  semantics and disables tickers.
- Utility pages hide, rather than close, the active retained session. Profile
  is reached from the bottom avatar; returning restores its exact session key.
- The phone home drops the old 历史 / 全部 / 收藏 / 云项目 / Agents / GitHub
  tab row. The phone top bar keeps the title QFLIStudioN plus a search button,
  with a 项目 / 工作区 toggle row directly under it, then a filter bar above
  one project list ordered 等你 / 在跑 / 其他.
- GitHub connection controls live in Profile. GitHub repositories merge into
  the project list and the add-project flow; GitHub is not a first-level home
  tab. Known expired connections keep a reconnect entry. Explicit disconnect
  keeps the saved position and local projects.
- `github_project_links.json` stores version=1 and links from `github.com:<id>`
  to local project IDs. It never stores tokens, URLs containing credentials or
  paths. Registry relocation therefore does not invalidate project identity.
- Native `qflistudio/form_factor`: `getFormFactor` returns phone/tablet. Unknown
  replies and missing bridges use the full-display fallback. Android maximum
  window metrics are a classification approximation; foldables need devices.
- Native `qflistudio/folder_drop`: Dart `takePending` returns queued batches and
  arms live delivery. Native `incoming` carries `{id: String, paths: List<String>}`.
  Native `rejected` carries `{message: String}`. IDs are unique per process.
  Registration uses the actual Flutter HWND; successful OleInitialize calls,
  including S_FALSE, must be balanced. Revoke before destroying the window.
- Intake registers original directories without copying/moving/deleting them.
  Same-batch duplicate paths open once; a later drop reopens the existing
  project. Registration alone does not open an editor.

## 4. Validation & Error Matrix

| Input/state | Required result |
| --- | --- |
| Desktop window resized below breakpoint | Same editor/rail; overlay sidebar |
| Project and saved workspace share primary project | Resume exact session key |
| Missing/invalid form-factor reply | Full display fallback; startup proceeds |
| Invalid/expired stored GitHub token | Reconnect entry; no clone credential |
| Explicit GitHub disconnect | Hide tab; preserve order and local checkout |
| Mapping write fails after clone | Keep clone; never delete successful files |
| Repeated native batch ID | Ignore replay |
| Repeated path in a later batch | Reuse project and reopen retained session |
| One directory cannot register | Report error; preserve source/current editor |
| Service disposed during registration | No subsequent UI callback |

## 5. Good / Base / Bad Cases

Base: phone opens a project through Home using existing navigation.
Good: tablet opens A, edits unsaved text, opens B, returns to A, opens Profile,
then resumes the same controller, selection and file tree after window resize.
Bad: selecting a rail icon pushes another workbench, constructs a second
editor, classifies a narrow iPad as a phone, or deletes a failed drop source.

## 6. Required cloud checks

Keep existing phone assertions; inject AppFormFactor.phone where a test
specifically exercises phone navigation on a desktop CI host. Cover both
desktop/tablet workbench identity, dirty buffers, selection, sidebar retention,
utility return and close cleanup in retained_editor_test.dart. Cover native
channel fallback, delayed startup drops, repeated directory opens, malformed
batches and disposal. Cover GitHub tab insertion/removal/order, inline list,
Profile authorization lifecycle and credential-free project link persistence.
Run native platform builds for Windows/iOS/Android/OHOS. Do not describe these
as Explorer drag or tablet touch acceptance; those still require real devices.

Await project identity and completion of the editor transition in widget
fixtures. During the fade both editors are onstage. After a project-list tap,
allow real filesystem I/O through `tester.runAsync`; fixed frame pumping does
not complete the directory-existence check. Assert retained editor and terminal
controller identity after returning to a project, Profile and resized windows.
Dispose semantics handles before the test callback returns; addTearDown runs
after the binding's outstanding-handle invariant.

## 7. Wrong vs Correct

Wrong: `MediaQuery.width < 600 ? HomePage() : Workbench()`.
Correct: resolve device family once; use width only to lay out its shell.

Wrong: deduplicate folder paths for the whole process, suppressing future opens.
Correct: deduplicate within each batch, reuse registry identity on later drops.

Wrong: instantiate GitHubAuthController independently in Profile and Home.
Correct: root owns one controller; views never dispose or cancel another view's
repository operation.

The center, compact scrim and sidebar Positioned children must each have a
stable key. Inserting an unkeyed Positioned scrim ahead of an unkeyed sidebar
reuses the wrong slot and disposes the file tree during resize. Keep the
existing desktop/tablet file-tree identity assertions across both breakpoints.

## 8. Workbench new layout (task 12-26-workbench-ui)

Supersedes earlier layout rules where they conflict. The old 80dp NavigationRail
with an MD3 capsule indicator, the 300dp shared sidebar holding the project
list, the `ExplorerPage { projects, files }` sidebar switch, and
GitHub-as-a-home-tab are all retired. Behaviour
contracts (one retained editor, retained sessions, folder-drop intake, retained
identity, GitHub auth, form factor, zoom) are unchanged.

#### 1. Scope / Trigger
Apply to desktop/tablet shell layout, the left rail, the always-visible top
centred input, the self-drawn title bar, the center project table, the right
side stack, retained center overlays and width tiers. Phone navigation,
presentation and form-factor resolution are unchanged.

#### 2. Signatures
- `WorkbenchActivity.values`: `projects, agents, tools, tutorial, settings, profile`. The rail shows 项目 / 会话 / 工具 / 教程 in the top group, the favourite projects under a section header, and 设置 / 我的 at the bottom. Activity values are not renamed; presentation maps them onto the rail.
- `LargeScreenController.showProjects()`, `showFiles()`, `toggleSidebar()` keep their behaviour: opening a project swaps the center content and never constructs a second editor. The centre project table is the default visible centre when no project is open.
- `showCenterOverlay(WidgetBuilder)` / `closeCenterOverlay()` retain the existing editor host behind a standalone conversation.
- Owner-bound `bindProjectActions` / `unbindProjectActions` forward creation, folder, clone and recent-project commands to the existing retained Home owner. Unbind only the matching owner.
- `LargeScreenWorkbench(..., formFactor: AppFormFactor?)`, `LargeScreenScope(..., formFactor: AppFormFactor?)`, `LargeScreenScope.isDesktop(context)` propagate the resolved family for presentation. Native platform remains the default for bare module fixtures. Native harness capability/auto-registration decisions still use the actual platform, not injected visual density.
- `WorkbenchTheme.from(base, formFactor: ...)`, `WorkbenchProjectsPanel`, `WorkbenchProjectRow`, `WorkbenchFocusOutline` own workbench-only visuals.
- `shortcutLabel(...)` supplies platform labels. Native `MenuItemButton.shortcut` carries keyboard metadata.

#### 3. Contracts
- Real-data only: render only what has a real data source. A cell with no data stays blank; a whole block with no data source is not rendered. Never fabricate a value, a preview, a step or a count to fill the layout. This is the standing principle for every block below.
- One retained editor host remains authoritative. Menu items and keyboard shortcuts do not count as duplicate entries. Project clicks must open/resume the exact retained session key and clear center overlays, including same-project and promoted-workspace cases. `showWorkspace()` alone is not a project-open transition.
- Shell layout is one grid: a resizable left rail (default 208dp), a 52dp self-drawn title bar across the top of the main region, the centre content, and a resizable right side stack (default 292dp). Width only changes presentation; it never becomes a phone route.
- The desktop home header carries a 项目 / 工作区 toggle in the main-region title position (the phone keeps it as a row above the filter bar; it defaults to whichever was shown last). In 工作区 the table columns become 名字、成员、在做的事、这台电脑、最近; in 项目 they are the seven project columns.
- The left rail lists icon-then-label on one row (icon on the left, label in the middle, count on the right, never stacked above the label). The selected item uses a light-mint fill. The rail holds 项目 / 会话 / 工具 / 教程, then a 收藏 section header with the favourite projects (ring avatar + name, unpushed count when present), then 设置 / 我的 pinned at the bottom. The rail does not move when the centre content changes.
- The title bar is 52dp high and fully self-drawn: the product mark plus the word QFLIStudioN on the left (never shortened to QFLI), the always-visible centred input in the middle (placeholder 「找项目，或者说一件要做的事」, Ctrl K hint on its right edge), and minimize / maximize / close on the right. Its background matches the page with no divider line. The empty area drags the window; double-clicking it toggles maximize/restore. The centred input is always shown, not revealed only by Ctrl K. Per platform: Windows shows hover snap on maximize, resizable edges, and never overflows the screen when maximized; macOS keeps the system traffic lights; Linux follows the desktop button placement, defaulting to the right.
- The centre project home is one white card (corner radius 8) on the page background. Its header row has the large word 项目, then the filter chips 全部 / 收藏 / 没推送 / 没备份 / 没下载 / 复刻来的 (selected chip uses a light-mint fill), then a solid mint 说件事 button on the right. Below the header a 等你 section lays out up to three cards across; each card is 260 to 420 wide, so a row that cannot hold three holds two and the rest wrap, never squeezed; below that is the project table. The table has a real header with fixed, top-aligned columns: 项目、在做的事、这台电脑、分支、大小、备份或来源、最近. All rows share one proportional column set that stretches with the main region, following the preview ratios rather than hard pixels; when the main region drops under 760 the table keeps only 项目、在做的事、这台电脑、最近. 大小 is right-aligned; 分支 uses a monospace face; a hovered row gets a light fill and swaps 最近 for the terminal / download / more icons. A cell with no data stays blank; it never guesses. Rows use real registry facts (`LocalCopyStatus` for 这台电脑).
- A 等你 card carries the ring avatar, the title and 「项目名，状态」 with the status in its colour, then the content that has data (成品画面 / 两个选项 / 失败日志), then bottom buttons (primary solid, secondary light). A card section with no data source renders nothing rather than an empty placeholder.
- The right side stack renders only sections backed by real data. 进度 shows the title, the project name, the step count in the corner, and the step list with done steps ticked and the current step timed; without a step source this card is not rendered. 在哪跑 lists each device icon, name and agent count, greying the offline ones. 线上 is not rendered this phase. When the right stack is collapsed, the button that reopens it stays visible (never inside a zero-width container) and shows the live progress summary.
- Both side columns are resizable by dragging the divider: the left rail runs 180 minimum, 208 default, 320 maximum; the right stack runs 260 minimum, 292 default, 420 maximum; the centre main region keeps a 640 minimum. Dragging stops at any limit, never overlapping or overflowing another column. As the window narrows, the right column shrinks to its minimum first, then the left, and only then the four width tiers collapse further. Widening restores the widths the user dragged. The 64dp icon strip and the drawer are not draggable. The divider stays quiet until hovered, when it shows a left-right arrow over a 6-wide grab area; double-clicking restores the default width. Dragged widths persist on this machine and re-open next time, re-clamped to the current window on load. The editor file tree keeps its own 220 to 480 drag width; it is not removed with the old sidebar.
- The window drags by its edges and corners on Windows, macOS and Linux, with a 900x560 minimum; if the usable screen is smaller, the screen wins. The aspect ratio is not locked and system edge snapping must keep working. Growing wider gives the extra width to the centre main region, leaving the side columns at the widths the user dragged; growing taller gives the extra height to the lists, keeping the title bar 52, row heights, buttons and card heights unchanged. Shrinking collapses per the four tiers, never squashing, overlapping or overflowing any element; text that does not fit uses an ellipsis, and a too-short left rail scrolls its middle while 设置 and 我的 stay pinned at the bottom. Dragging relayouts live with no flicker or white gaps. The last window size and position are remembered and re-opened on screen.
- Four width tiers (values live in `Breakpoints`): >=1280 shows rail 208 + centre + right 292; 1100–1280 shows rail 208 + centre, with the right stack collapsed to the visible top-right progress button opening a floating panel; 720–1100 collapses the rail to a 64dp icon strip and the table keeps only 项目、在做的事、这台电脑、最近; <720 turns the rail into a drawer and the table into two-line rows, still PC styling. Tablets use this PC layout.
- Project rows and table rows keep hover, selected, focus and drop-target states. Hidden bodies exclude focus/input/semantics and disable tickers. Key centre/scrim/sidebar slots and owner-keyed panels to preserve State during resizing.
- Colors use ColorScheme roles. State overlays are hover 8%, pressed/focus 10%, plus a focus ring on custom controls. The corner radius is the single `QfliTokens.radius` (8); no gradients or coloured shadows. Glass appears in only three desktop places: the command palette, context menus and dialogs; the right side stack and the rail stay flat.
- Workbench editor omits phone AppBar, quick bar, default symbols, file/session switch and collapsed Agent rail. Symbols react live to `largeScreenSymbolBar`. Editor `_toggleExplorer` still calls `shell.showFiles()`. Popup/status notifications do not clear a conversation. Editing/Git/cloud/online-terminal/content/close actions and Agent New Session/Stop All stay reachable through More. Stop All enablement updates while the menu is open. Status diagnostics are read-only beside the single Problems action.
- Shell shortcuts: platform Ctrl/Cmd+B, Ctrl/Cmd+K, Shift+E, Shift+A, comma. Ctrl/Cmd+K focuses the centred input / opens the command palette. Up/down arrows, Enter and Space operate the focused list. Esc closes overlays and returns one level. Project commands: Shift+N / O / Shift+G reuse existing Home services. Editor terminal/panel/Agent/tab/new-file/F5 commands use the PRD table; W/J/L remain terminal-owned during prompt focus. Remove child L only when an Agent action exists; save delegates to page persistence.
- Utility pages hide rather than destroy editor state. Settings is 240dp list-detail with only the selected category in detail <=720dp. Profile content <=720dp. Tutorial/example and ToolsBrowser grids use 280dp minimum cards and 16dp gaps. ToolsBrowser workbench layout does not write phone density/column preferences; phone controls/rendering remain intact.
- Tooltips wait 500ms. Floating notices are centered within the center region and <=480dp; place the shell messenger's root Scaffold inside that region. Preserve per-editor messengers.

#### 4. Validation / Error Matrix
| State | Expected |
| --- | --- |
| No project | Centre project table; no project-required popup |
| Open same/other project | Exact requested retained session; centre swaps to editor; overlay cleared |
| Promoted workspace / utility return | Exact saved key and buffer/tree/terminal identity |
| Incidental editor notification | Overlay and centre content unchanged |
| Window across a width tier | Same file-panel State, keyed slots, no new editor; right stack collapses to the visible progress button |
| Right stack collapsed | Reopen button stays visible and shows the live summary |
| Rail / right column dragged to min, max, past a limit | Width clamps at the limit; no overlap or overflow |
| Column divider double-clicked | Column restores its default width |
| Column widened, window shrunk then restored | Column keeps its dragged width; tiers collapse in the set order |
| Window below 900x560 | Tiers collapse with no squash, overlap or overflow; text ellipsizes |
| Workspace toggle switched | Table columns swap to 名字、成员、在做的事、这台电脑、最近 |
| Table cell with no data source | Cell left blank; no fabricated value |
| Editor hidden or medium Agent selected | Remove root selection overlay and detach its listeners |
| No Agent product | Source L keeps line selection; no reserved no-op chord |
| Title bar drag / double-click | Window drags / toggles maximize; maximize never overflows the screen |
| Tools density compact / saved two columns | Workbench auto-grid; phone preference unchanged |
| Injected tablet on desktop CI | Standard/padded touch chrome; native capabilities unchanged |

#### 5. Good / Base / Bad Cases
Base: phone opens projects through existing Home navigation. Good: edit A, open B, return to exact A/workspace key, resize across a width tier and recover the same buffers/tree/terminal, collapse and reopen the right stack from its visible button. Bad: stacking the rail icon above its label, a headerless centre table, a fabricated table cell, a second editor, an unkeyed scrim, a reopen button hidden in a zero-width container, or a swallowed unavailable shortcut.

#### 6. Required Cloud Checks
Run new workbench, editor-cleanup, Agents-entry/view/visual, intake, settings/zoom, tools-grid and screenshot suites plus the full original suite. Preserve phone assertions; inject `AppFormFactor.phone` only when a phone fixture needs it. Cover overlay render/retention/detach in the actual shell and replacement shared hubs in an already-mounted editor. Compare the four width tiers (desktop 1360x860 and 1200x860, plus a narrow tier and a tablet tier), light/dark, plus the window-size captures 900x560, 1100x700, 1360x860 and 1920x1080 with no overflow error, and one capture with both side columns dragged to their maximum. Exercise the column drag: drag each side column to its minimum, its maximum and past a limit, double-click to restore the default, then widen a column, shrink the window and restore it. Update any test that still asserts the retired 80dp rail, capsule indicator, 300dp sidebar or GitHub home tab to the new layout instead of keeping the old layout alive for the test. Phone pixel parity, native OS chords, touch targets, IME, window-drag/snap still require device evidence.

#### 7. Wrong / Correct
Wrong: route `showFiles()` through a separate Files rail entry; correct: opening a project swaps the centre content to the existing retained editor.
Wrong: use native desktop detection for an injected tablet's visual density; correct: propagate resolved form factor through the existing scope while retaining native detection for capability decisions.
Wrong: assume Offstage hides a root ContextMenuController overlay; correct: explicitly close it when retained visibility/tickers/medium-pane visibility changes.
Wrong: reveal the centred input only on Ctrl K; correct: keep it always visible in the title bar and let Ctrl K focus it.
Wrong: hide the right-stack reopen button inside a zero-width container; correct: keep it visible with the live progress summary.

### Sessions

#### Routing contracts
`resolveSessionProject(..., workbench: true)` enables strict resolution. Local desktop roots reuse exact registered local projects or register the original existing directory with `ProjectStore.addExisting`; never copy/move or choose an unrelated root. Remote paths never match local roots. Preserve legacy phone resolver defaults. Missing/unusable/failed registration opens `WorkbenchSessionView(row, hub, onClose)` in the existing center overlay, never the project-required dialog.

#### Handle lifecycle
Standalone views serialize replacement opens with generations, expose reason/retry, detach only their matching active handle and never stop sessions or close a newer shared-hub handle. Overlay wrappers follow replacement shared hubs and dispose only owned fallback hubs. Normal workbench/Home callers reuse their owned shared hub. Filesystem widget entry work must complete in `tester.runAsync`.

#### Adaptive intake
Gate visuals on mounted LargeScreenScope, not viewport width. Attachment menu stays open for multi-select and returns paths only after confirm; Escape/outside/cancel returns null without consuming drafts or changing ownership. Focus a menu item for Escape. Assert localized native shortcut text, not a nonexistent accelerator-label wrapper. Phone keeps AttachmentPickerSheet. ShareIntakeHost may launch above the scope through navigatorKey.currentContext: discover the mounted scope in that navigator subtree without registering inherited dependencies on visited InheritedElements. Workbench intake uses a centered <=560dp dialog with the same typed choices/cancellation retention; phone keeps its sheet.

### Zoom

#### Signatures / persistence
`SettingsStore.largeScreenSymbolBar` / `setLargeScreenSymbolBar`: default false. `uiScale` / `setUiScale`: 0.5–2.0, rounded 0.1 steps, serialized persistence. `UiZoom(settings, enabled, mouseWheelEnabled, child)` is outermost in MaterialApp.builder and observes changes without rebuilding MaterialApp.

#### Geometry / input / validation
Divide MediaQuery size, padding, viewPadding and viewInsets by scale, lay out at reduced size, then transform from top-left. At 1.0 omit Transform but retain the same keyed navigator subtree. Narrow early FocusManager handling reserves only platform zoom chords so editors/terminal cannot swallow them; unregister on disposal. Register modified desktop wheel signals before descendant scrollables; plain wheel scrolls normally, tablet wheel does not zoom. Feedback lasts one second. Phone disables layer/shortcuts and ignores saved desktop zoom. Verify bounds/persistence, aliases, focused-child priority, scaled taps/drags/selections/insets/dialogs, navigator/focus identity across 100%, and listener/timer cleanup. Native OS/IME behavior still requires devices.

### Screenshots and verification

#### Screenshot contract
Screenshot jobs run in GitHub Actions and never gate merging. Output goes to `build/screenshots/<size>-<theme>-<scene>.png`. Sizes follow the four width tiers: desktop 1360x860 and 1200x860, a narrow tier, a tablet tier, and phone 390x844, each in light and dark. Each desktop capture is rendered side by side with `preview/index.html` at the same size for owner review before any interface PR merges.

Use real bundled RobotoMono faces, SDK MaterialIcons and Noto CJK. Register actual UI glyph fonts rather than leaving Ahem. Isolate PathProvider and temporary project/settings/auth data; use real QfliApp/shell/editor controls with deterministic host fixtures, never native process discovery. At each scene assert the destination and required public control; missing navigation must fail instead of silently capturing the previous scene. Await filesystem readiness and image conversion/encoding in tester.runAsync; bounded frame pumping avoids permanent spinners. Keep host/editor ownership cleanup deterministic and do not recreate editors to navigate scenes.

#### Verification policy
No local flutter test/build/emulators/VMs/WSL for this task. Allowed local checks: dependency resolution, explicit changed-file formatting, full-package analysis and Git/static inspection. Cloud full suite and PNG/device review remain separate acceptance gates. Do not suppress warnings to reach clean analysis. Integration removed two baseline infos with braces/import-only edits; no runtime change was intended.
