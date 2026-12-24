# Herdr integration gap, December 4, 2026

## Reviewed source

Next main is `6ffe87256c3de717368cbc785aa6cc477c2a620c`. The CLI task branch
merged this main at `0359e200fb9ae5493f670004bdae8e79e1bc3276` without conflicts.
Core CLI accepted merge is `81e0352b78feb4712e2bbef9d005fbdd0d9c8657`; its
main runs `47225247922` and `47225247911` passed seven and two jobs respectively.
Those historical Core results are not a new Next installer receipt.

Next still pins `06d9800e6f42a56c0103599e39118ef10ca881d5` in
`.github/actions/app-setup/action.yml:24`,
`.github/workflows/app-installers.yml:85` and
`.github/workflows/agent-conversation-ui.yml:25`. The lockfile uses a sibling
path dependency and does not record the actual Core Git revision.

## Remaining behavior gaps

At accepted Core `81e0352`, `lib/harness/herdr/herdr_platform_io.dart:47-58`
reads current environment and stored overrides, and `:337-367` resolves launch
invocations with that environment. However, `:460-475` treats the initially
discovered absolute path as an override. A subsequent PATH update therefore
cannot select a new binary while the old one still exists.

`herdr_host.dart:749-763` sends the cached executable directly to PTY attach.
`herdr_terminal.dart` must receive the same fresh invocation environment as
ordinary commands. Missing discovery stays in `_initializing` at host
`:493-522`; explicit provider refresh at `:213` does not retry it.

Next companion has a separate TypeScript execution path. At Next main,
`companion/remote_agent/src/agent/herdr.ts:124-136` caches binary discovery and
`:625-638` caches its runner. The real spawn at `:63-68` inherits process
environment. The Windows assistant reaches this bridge through sidecar;
upgrading Core alone does not repair this path.

## Change boundary and hosted acceptance

Fix discovery where each execution path owns it: shared Dart Herdr host in Core,
and the existing TypeScript Herdr bridge in Next. Preserve manual override
precedence, common installation fallback, existing Unix behavior and shell-free
launch. The Next app continues using the shared settings and protocol adapters.

Regressions must initialize with binary A, change current PATH to B while A
still exists, and prove the next command and PTY attach use B with the same
fresh environment. Also cover changed manual override, missing then installed,
common-directory-only discovery and rejected shell shims. Use injected
filesystem/environment inputs; all test execution belongs on GitHub Actions.

The existing App installers workflow runs companion type checks, tests and E2E
checks on both Ubuntu and Windows. Record the new PR and actual merge revision,
run attempt and job conclusions before claiming this product fix complete.
