# Tool discovery: why Herdr and the agent CLIs do not resolve at runtime

Status: **source diagnosis complete; no source edited.** Task
`12-02-agent-cli-adapters`, branch `feat/agent-cli-adapters`, base commit
`685f1fb` (root). Core sibling read-only at
`E:/MyNewProjects/QFLIProjects/qflistudio-core` @ `3145f0bb4ea04b1dbb11741fd6d4b339ce32a32b`,
owner w6A:p1.

Runtime model: `newapi/gpt-6.1-sol`, thinking `max` (requested). The session that
produced this file reports `PI_MODEL=deepseek-v4.1-flash`
(`PI_REASONING_LEVEL=max`), so the model line is not confirmed for this pane.
The owner must verify with `herdr pane read` before relying on it. No model
fallback was applied: the pane showed no socket error (`ECONNRESET`,
`EADDRINUSE`, `ENOBUFS`, `ECONNREFUSED`), so the documented fallback condition
did not fire.

## Conclusion

There are **two independent resolvers** and both are wrong for this PC, in
different ways.

1. Herdr's locator reads the **inherited process environment** and never the
   registry. The user has `D:\ProgramFiles\herdr-windows-x86_64` in Machine PATH
   and User PATH, so `where herdr` succeeds in a fresh shell. A process started
   by Explorer inherits the environment block captured for that user at logon,
   so a PATH entry appended after logon is invisible to it. The locator then
   falls back to hardcoded directories that do not exist on this PC, and the
   result is "未安装 Herdr" with no way to recover except a restart or a manual
   path setting that has no settings UI.
2. Agent CLIs are resolved by a second locator
   (`ExecutableLocator`) that implements `PATH` plus `PATHEXT` correctly in
   isolation but has no registry read and no override persistence either. It
   also never looks for `gh`, `git` or `node` because those names are absent
   from every provider table.

## Confirmed evidence on this PC

Read with PowerShell, no product code executed.

| Fact | Command result |
| --- | --- |
| Binary exists | `D:\ProgramFiles\herdr-windows-x86_64\herdr.exe`, 26,306,048 bytes |
| Machine PATH holds it | `[Environment]::GetEnvironmentVariable('Path','Machine')` contains `D:\ProgramFiles\herdr-windows-x86_64` |
| User PATH holds it | same value plus `D:\AppData\Local\Programs\herdr-app` and `D:\AppData\Local\Programs\herdr-core` |
| Process PATH holds it twice | `($env:Path -split ';')` matches two `D:\ProgramFiles\herdr-windows-x86_64` entries, 47 entries total |
| `where herdr` resolves | `D:\ProgramFiles\herdr-windows-x86_64\herdr.exe` |
| Registry value name | Machine key value name is `Path`, not `PATH`; value names are case-insensitive in the registry |
| `PATHEXT` | Process `.COM;.EXE;.BAT;.CMD;.VBS;.VBE;.JS;.JSE;.WSF;.WSH;.MSC;.CPL`; Machine lacks `.CPL`; User unset |
| `ProgramFiles` is **not** in the Machine environment key | 36 values, none matching `(?i)program`; `[Environment]::GetEnvironmentVariable('ProgramFiles','Machine')` returns empty |
| `ProgramFiles` in the process | `C:\Program Files`, so only the process copy carries it |
| Hardcoded fallbacks absent | `Test-Path 'C:\Program Files\herdr*'` false; `LOCALAPPDATA\Programs\herdr.exe` false; `herdr-app\herdr.exe` and `herdr-core\herdr.exe` false |
| Installed app dirs | `herdr-app.exe` and `herdr-core.exe` / `hc.exe`; no `herdr.exe` inside either |
| `LOCALAPPDATA` real value | `D:\AppData\Local`, from `HKCU\Volatile Environment`, not from the Machine key |

The last row matters: `ProgramFiles` and `LOCALAPPDATA` are per-logon environment
values. A resolver that reads only the Machine key sees neither.

## Root cause, file:line

Core locator, `lib/harness/herdr/herdr_platform_io.dart`:

| Line | Code | Effect |
| --- | --- | --- |
| `:44` | `final env = environment ?? Platform.environment;` | Only the inherited block. No registry read, no refresh after settings change. |
| `:48` | `final binary = windows ? 'herdr.exe' : 'herdr';` | Extension fixed to `.exe`. A `herdr.cmd` shim can never resolve. |
| `:58-64` | `_findOnPath(binary, ...)` | Uses that fixed name, so `PATHEXT` is bypassed for Herdr. |
| `:191` | `final path = env['PATH'] ?? env['Path'] ?? '';` | The two spellings are the only aliases tried. Both come from the inherited block. |
| `:202` | `_executableNames(name, windows)` | Appends `.exe .cmd .bat .com` in that hardcoded order, ignoring the user's `PATHEXT` order and any extra suffix such as `.CPL`. |
| `:125-139` | `env['ProgramFiles']`, `env['ProgramFiles(x86)']`, `env['LOCALAPPDATA']/Programs`, then `herdr-*` directories | Every base comes from the same inherited block. With `ProgramFiles` absent from the Machine key, a registry-only env would produce nothing. |
| `:140-151` | `LOCALAPPDATA\Programs`, `USERPROFILE\scoop\shims`, `~/.cargo/bin` | All three absent or without `herdr.exe` on this PC. |
| `:113-163` | no `HKCU\Environment` / `HKLM\...\Session Manager\Environment` read | Nothing recovers a PATH entry added after logon. |

Second locator, `lib/harness/local/executable_locator.dart`:

| Line | Code | Effect |
| --- | --- | --- |
| `:47` | `environment ?? Platform.environment` | Same inherited-only source. |
| `:127-129` | `environment['PATH'] ?? ''` | Windows name `Path` is not tried at all; only `PATH`. |
| `:131-141` | `PATHEXT` split, lowercased, `['', ...normalized]` | Correct order handling, but the source is still the inherited block. |
| `:153-163` | registry not read | A post-logon entry is invisible. |
| `:80-105` | `commonDirectories` | Uses `APPDATA`, `LOCALAPPDATA`, `ProgramFiles`; `ProgramFiles` is absent from the Machine key, so only the process copy saves it. |

Cache that turns a stale read into a permanent state:
`lib/harness/herdr/herdr_host.dart:487-490` memoizes `_initializing`, and
`:493-494` calls the locator once. `:210 refreshProviders()` clears only the
provider list, not `_cli` or `_initializing`, so a Herdr that appears later stays
"未安装" until the host is recreated. The local registry does have
`ProviderRegistry.reload()` (`provider_registry.dart:137-141`), but the Herdr
host has no equivalent.

No settings surface writes the override: `herdrPathEnvironmentVariable`
(`herdr_platform_io.dart:29`) is read at `:55`, and the only writer would be the
process environment. `HerdrHost(executablePath: ...)` exists
(`herdr_host.dart:53,64`) but in-tree construction passes no path
(`default_harness_hosts.dart:58`), and no settings key stores one
(`settings_store.dart` has no `herdr` entry).

## Tool coverage against the required list

Required: `herdr, codex, claude, pi, gemini, opencode, qwen, kimi,
cursor-agent, copilot, git, gh, node`.

Herdr itself is resolved by the locator above and by nothing else.

Agent CLIs come from three tables, and each has gaps:

| Tool | `kBuiltInHarnessProviders` (`local/harness_provider.dart:203-245`) | `HerdrCli.agentKinds` (`herdr/herdr_cli.dart:113-135+`) | `HerdrProviderSpec._specs` (`herdr_cli.dart:844-868`) |
| --- | --- | --- | --- |
| codex | `:213-219` | `:116` | `:847` |
| claude | `:205-212` (`detectPaths: ['~/.claude/local/claude']` at `:211`) | `:115` | `:846` |
| pi | `:220-226` | `:114` | `:845` |
| gemini | `:232-236` (id `gemini`) | `:117` | `:848` |
| opencode | `:227-231` | `:124` | `:854-858` |
| qwen | — | `:134` | `:860` |
| kimi | — | `:126` | `:863` |
| cursor-agent | — | `:118` (`cursor`) | `:849-853` (`executable: 'cursor-agent'`) |
| copilot | — | `:125` | `:859` |
| git | — | — | — |
| gh | — | — | — |
| node | — | — | — |
| herdr | locator only | — | — |

Concrete gaps, not style complaints:

- `qwen`, `kimi`, `cursor-agent` and `copilot` are **absent from the local host
  table**, so the built-in local host cannot offer them at all. They exist only
  as Herdr kinds, which requires Herdr to be reachable first.
- `git`, `gh` and `node` appear in **no table**. `git` is probed separately
  through `where git` / `which git` (`services/git_service.dart:12-20`) and
  then re-run by bare name with `runInShell: Platform.isWindows` (`:30-37`).
  `gh` and `node` have no probe and no provider.
- `runner_service.dart:210-217` repeats the `where`/`which` pattern, so the same
  inherited-environment limit applies to every probe path.

## What the fix must cover

The runtime resolver, not just the two locators:

1. **Fresh PATH and PATHEXT per lookup.** Read `HKLM\SYSTEM\CurrentControlSet\
   Control\Session Manager\Environment` and `HKCU\Environment` `Path` /
   `PATHEXT`, expand `%VAR%` against the merged block, and let the registry value
   win over the inherited copy when the registry is newer. Keep the inherited
   values as a fallback so a locked-down registry still resolves.
2. **Per-logon variables.** Merge `HKCU\Volatile Environment` (`USERPROFILE`,
   `LOCALAPPDATA`, `APPDATA`) and `ProgramFiles` /
   `ProgramFiles(x86)` from the registry software keys, because the Machine
   environment key on this PC carries neither.
3. **Case-insensitive key access.** `PATH`/`Path` and `PATHEXT`/`Pathext` are the
   same registry value. `herdr_platform_io.dart:191` and
   `executable_locator.dart:127` must stop being case-sensitive.
4. **`PATHEXT`-driven suffix order** for Herdr too, so a `.cmd` shim resolves and
   the user's suffix order is respected.
5. **Override and settings persistence.** Store the Herdr path, the tool path
   overrides and the chosen resolver state in `SettingsStore` with a version
   field, validate the stored path on load, and surface "刷新 PATH" so a user can
   recover without restarting. `HerdrHost` needs a cache invalidation path that
   clears `_cli` and `_initializing`, the way `ProviderRegistry.reload()`
   already works.
6. **Version and state record persisted.** The Herdr version is already parsed
   (`herdr_cli.dart:181-199`), and `_version` is only in memory
   (`herdr_host.dart:129,153,521`). Persist the resolved path, version, probe
   time and failure reason next to the override, so the UI can show what was
   tried instead of "未安装".

## Boundary notes

- **Core rollout owns `herdr_cli.dart` error mapping only**, not this locator
  (root instruction). The error path is `herdr_cli.dart:584-591`: `spawnError`
  maps to `HerdrFailure.unavailable`, and `ENOENT` gets a fixed
  "找不到 Herdr" message. Nothing here changes discovery; it only reports.
  `:36-39` in `herdr_platform_io.dart` likewise distinguishes `ENOENT` from
  other spawn errors.
- Editing `herdr_platform_io.dart`, `executable_locator.dart`,
  `harness_provider.dart`, `herdr_cli.dart` or `settings_store.dart` means
  editing the core sibling owned by w6A:p1. This task's implement phase must
  coordinate that before any file is written.
- No build, test, analyzer, dependency install, product run or WSL start was
  performed. Evidence above is registry, environment and source reads only.
- Tests that already encode the current behaviour:
  `test/harness_herdr_platform_test.dart:8-48` (explicit path, `QFLI_HERDR_PATH`,
  PATH with quoted entries) and
  `test/harness/local/executable_locator_test.dart:37-131` (PATH order,
  `PATHEXT`, `.cmd` hit). Neither test injects a post-logon PATH change, so the
  real defect is invisible to them.

Owner of this file: independent Pi reviewer, 2026-12-02.
