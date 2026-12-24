# Command-line tool settings UI research

## Scope and evidence

This is source-based interface research for the Core Settings route, persisted tool settings and App/Core ownership. It does not implement the probe service, protocol adapters or read-only-history behavior. No production source changed.

Reviewed source pins:

- App: `azurekiln2333/qflistudio-next` at `685f1fbb3689a05e406934f5d807823474e8f675`.
- Core: `azurekiln2333/qflistudio-core` at `acf0720a4b75f2b27ce800b0f7259be0ae68f0c6`.
- The App installer workflow pins this Core revision as `CORE_REF` at `.github/workflows/app-installers.yml:85` and the Java receiver as `JAVA_REF` at `:87`. Those pins are build inputs, not per-machine CLI discovery results.

Each source file cited below was checked against its immutable repository revision. The App/Core worktrees have other active work; use these pins, not unrelated working-tree status, when interpreting findings.

## Source findings

| Source | Evidence | Consequence for the UI boundary |
| --- | --- | --- |
| Core `lib/pages/settings_page.dart` | `SettingsPage` accepts the shared `SettingsStore`, optional auth/project stores and `showAi` (`:31-46`). It lays out seven fixed category indices for the large-screen rail and matching body (`:58-59`, `:268-298`, `:503-516`). Account and AI sections have explicit gates (`:65-77`, `:396-429`). | Add one row to the existing **Editor** section that opens a dedicated command-line-tools page. This reuses current navigation and avoids shifting the fixed category-index mapping. Keep the existing auth and AI visibility gates unchanged. |
| Core Settings entry points | Profile opens `SettingsPage` with the shared stores (`lib/pages/profile_page.dart:68-79`). Editor does the same (`lib/editor/editor_page.dart:2516-2525`). The large-screen workbench constructs `SettingsPage` with the same Settings store (`lib/shell/large_screen_workbench.dart:256-261`). | Put Settings navigation in Core. One route then serves Profile, Editor and PC/tablet; do not create an App-only duplicate page. |
| Core `lib/store/settings_store.dart` | `SettingsStore` accepts an injectable `storageFile` (`:57-64`), reads JSON in `load()` (`:142-234`), resolves `settings.json` under `AppPaths.storageDirectory()` (`:237-241`) and queues serialized writes in `_persist()` (`:243-291`). It tolerates absent fields and its setters persist changes (`:381-429`). | Keep UI persistence behind typed store methods. Append optional keys to the existing version-1 settings JSON; old settings files then retain their defaults. Preserve the queued writer and never let widgets write the file directly. |
| Core app storage and backup | `AppPaths.storageDirectory()` caches an application data root (`lib/services/app_paths.dart:38-91`). `AppPrivateRoots.resolve()` limits the roots to verified app-private directories (`lib/services/app_private_roots.dart:11-40`); `AppBackupCodec.exportFile()` recursively archives those roots (`lib/services/app_backup_codec.dart:20-46`). | The existing Settings JSON is a suitable place for small overrides and saved result metadata. Do not persist PATH snapshots, command output, credentials or a second ad hoc cache directory. |
| Existing Core executable lookup | `ExecutableLocator` snapshots the supplied environment at construction, defaulting to `Platform.environment` (`lib/harness/local/executable_locator.dart:33-49`). It splits PATH (`:70-74`), reads PATHEXT on Windows (`:128-142`) and locates configured paths/names (`:156-205`). | The probe owner must supply a fresh environment/PATH view on each manual redetection. Do not assume a long-lived locator refreshes itself. The exact Windows environment merge belongs to the p2 discovery investigation. |
| Existing Core provider registry | `ProviderRegistry` loads `qfli_harness_providers.json` under app storage (`lib/harness/local/provider_registry.dart:1-5,38-48,102-134,143-180`). `HarnessProviderSpec` stores executable, args, env, transcript locations, terminal requirement and enabled state (`lib/harness/local/harness_provider.dart:33-73,75-130`). It does not expose a typed config save/update method. Its built-in list is Claude, Codex, Pi, OpenCode, Gemini, ZCode, dsh and shell (`harness_provider.dart:200-245`), not the requested 13-row CLI catalog. | Do not silently save a new override only in `settings.json` while the LocalHarnessHost continues reading the older provider JSON: that would create two conflicting override sources. Use `SettingsStore` as the canonical override source and pass that same instance to the local registry, with the explicit precedence **manual override > legacy provider-config executable > PATH/default lookup**. Preserve the legacy args, env, transcript and custom-provider fields when loading. Ask the probe owner to use the same effective override. |
| Existing Core host API | `LocalHarnessHost` creates a `ProviderRegistry` by default (`lib/harness/local/local_harness_host.dart:540-554`). Its `providers()` method calls `_ensureStarted()` and reads registry results (`:638-642`); `_start()` loads the registry and creates `StudioMux` (`:961-995`). The default host factory adds LocalHarnessHost only on desktop (`lib/harness/hub/default_harness_hosts.dart:35-58`); mobile visibility filtering is in `lib/harness/hub/harness_hub.dart:154-164`. | Do not populate Settings from `LocalHarnessHost.providers()`: opening Settings would initialize PTY/mux and host state. Keep all 13 settings rows visible on mobile and show `unsupportedPlatform` without spawning a CLI. Probe each desktop tool through the separately owned service. |
| App/Core composition | App creates one `SettingsStore`, passes it to `QfliApp`, registers the default host factory and calls `AppBootstrap` (`lib/main.dart:87-105,199-205`). App sets product identity in `StudioProfile` (`:33-57`). Core owns the settings routes and receives the same store through the application and workbench. | Keep the catalog, page and persisted user preferences in Core. Wire the existing Settings instance to LocalHarnessHost through `HubHostContext.settings`; do not add another App settings instance or parallel product-specific UI. |

## Proposed files and contracts

Core owns these UI/settings files. The p2 owner retains the probe implementation; this report does not assign probe source files to itself.

1. Add `lib/pages/command_line_tools_page.dart`. It renders one canonical row for each ID from the task PRD, in this order: `herdr`, `codex`, `claude`, `pi`, `gemini`, `opencode`, `qwen`, `kimi`, `cursor-agent`, `copilot`, `git`, `gh`, `node`.
2. Add one `命令行工具` entry in the existing Editor section in `lib/pages/settings_page.dart`. Navigate to the dedicated page with the existing `SettingsStore` and probe/controller dependency.
3. Add catalog and typed result contracts under `lib/harness/local/command_line_tool.dart`. Keep the fixed 13-tool catalog independent of the shorter harness provider list.
4. Add a UI-facing probe seam in the same discovery boundary, or use the p2-owned probe contract. A candidate seam is `Future<CommandLineToolResult> detect(CommandLineToolSpec tool, {String? overridePath})`, plus `redetect(id)` and `redetectAll()` on a controller. The service owns fresh environment resolution and path/version probes; widgets and SettingsStore never launch CLI sessions.
5. Extend `SettingsStore` with typed per-tool override and last-result accessors/setters. Pass the same `SettingsStore` from `HubHostContext.settings` into `LocalHarnessHost`, then into `ProviderRegistry`, so saved overrides govern local launch. Keep typed detection results separate from override values. Use optional JSON fields; `settings.json` version 1 reads absent fields with defaults.
6. Merge any legacy `qfli_harness_providers.json` entry when loading. Use the explicit precedence shown above. Do not delete or rewrite unrelated custom providers or their args/env/transcript settings when saving an override.

Suggested UI result fields:

```text
CommandLineToolSpec: id, label, default executable names, desktop support
CommandLineToolResult: id, effectivePath?, detectedPath?, version?,
  discoveryStatus, source (system | manualOverride), checkedAt?, diagnosticCode?
```

The p2 probe owner defines executable aliases, version arguments, timeout limits and concrete diagnostic codes. At the UI boundary, distinguish at least `checking`, `available`, `notFound`, `invalidOverride`, `versionUnavailable`, `probeFailed` and `unsupportedPlatform`. Do not show adapter authentication, protocol or session errors as discovery failures.

## Row and page behavior

- Open the page with all 13 rows present. Each row directly displays tool label/ID, effective path, detected/manual source, version and status. Do not hide path, version or state behind a tap or expander.
- Display persisted results immediately and include their `checkedAt`. Show a clear state for never checked. Do not automatically launch an interactive agent on page open.
- Render path fields with explicit `保存覆盖`, `清除覆盖` and `重新检测` actions. Add a page-level `全部重新检测` action. Saving an override preserves the previous detection result until a new detection completes.
- Persist a completed result and timestamp separately from the override. If detection fails, retain the user's entered override so the user can correct it. Never persist PATH snapshots, raw command output, credentials or transcripts.
- Keep all 13 rows on Android, iOS and HarmonyOS, with an explicit `unsupportedPlatform` state. Core's desktop predicate is `AppPaths.isDesktop` (`lib/services/app_paths.dart:251-253`).
- Let the Settings page own navigation and visible save/checking feedback. Let the probe service own discovery, paths and versions. Let agent adapters own authentication, protocol and sessions. Do not collapse these states into one `available` indicator.

## Existing provider-config integration constraint

The user requires manual path overrides and saved detection results. The current local registry already accepts user executable overrides from `qfli_harness_providers.json`, but `ProviderRegistry` has only load/reload and no typed writer. A new Settings-only override that does not reach the launch registry would look saved while the CLI adapter keeps using the old executable. Before implementation, root should keep the new SettingsStore value canonical, add a narrow typed injection/update path to ProviderRegistry, and retain the stated precedence over the legacy provider JSON. The probe must receive the same effective override as launch.

`LocalHarnessHost.providers()` cannot serve as the page's discovery source: it awaits `_ensureStarted()`, whose startup loads the provider registry and creates the PTY/mux. Settings must call the side-effect-bounded probe seam directly and remain independent of host/session construction.

## Review boundary

This is read-only interface research for the Settings UI and storage boundary. The p2 service, p8 protocol and p9 read-only-composer owners retain their scopes. No local build, test, analysis, lint, dependency command, product execution or agent dispatch was run. Only `research/tool-settings-ui.md` was written; root owns production edits, Git, commits and cloud CI.
