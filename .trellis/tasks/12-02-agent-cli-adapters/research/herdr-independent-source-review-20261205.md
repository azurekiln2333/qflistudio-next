# Research: Independent Herdr discovery and launch review

- Query: Review Core and companion changes for argument preservation, PATH priority, immutable launch snapshots, registry failure fallback, concurrent probe caching, and compile/type pitfalls.
- Scope: internal; source-only review of the Core and Next temporary worktrees.
- Date: 2026-12-05

## Findings

Two blocking source findings remain in Next commit `15a57624f8517b4dc83270ed4ac8ec1259e742ce`. Core was reviewed through commit `45d33c7f0c42270e012bb58358a9d7d89d57f7c3` without a compile/API blocker found by source inspection.

### P2: Partial registry read failure drops inherited PATH segments

`companion/remote_agent/src/agent/herdr-environment.ts:181-195` normalizes thrown/timed-out registry reads to `undefined`. Lines 222-223 and 252-255 replace inherited PATH whenever either Machine or User PATH succeeds, using only the successful registry pieces. If Machine PATH fails, User PATH is `C:\user`, and inherited PATH is `C:\machine;C:\user`, the snapshot is `C:\user`; machine-installed executables disappear from lookup and the child environment.

The task design requires inherited field fallback on registry failure (`.trellis/tasks/12-02-agent-cli-adapters/design.md:106`). The query abstraction currently cannot distinguish a missing value from a failed read. Preserve this distinction and use inherited PATH when a required scope failed. Add Machine-fails/User-succeeds and User-fails/Machine-succeeds cases. Current coverage at `test/herdr-environment.test.ts:165-177` exercises all scopes unavailable, not partial success.

### P2: Concurrent command leaves an older ready cache after a failed forced refresh

`companion/remote_agent/src/agent/herdr.ts:613` serves a previous TTL cache. The generation check at line 626 suppresses a probe cache update after any concurrent command increments generation at line 722, but does not invalidate the older cache.

Sequence: obtain ready cache A; start a forced probe; launch a concurrent `workspaces()` command; let the probe return a failed status. The forced probe caller receives unavailable, while a subsequent `socketPath()` or unforced `availability()` reads ready A with its socket and `canControl` until TTL expires. Invalidate or version the older cache when suppressing publication.

The concurrency regression at `test/herdr.test.ts:298-339` verifies binary/environment pairing but never checks cache publication afterward. Add ready-cache -> failing forced probe plus concurrent command -> subsequent socket path absent and controls unavailable.

### Passing source checks

- Core host wrapper preserves the first CLI argument (`lib/harness/herdr/herdr_host.dart:543-549`) and runner removes only the historical executable (`herdr_platform_io.dart:365-370`).
- Core resolver named constructor arguments exist (`lib/harness/cli_tools/cli_tool_resolver.dart:345-370`), and snapshot/invocation types match the new usage.
- Core command and PTY paths consume a prepared invocation and environment (`herdr_platform_io.dart:334-382`; `herdr_host.dart:786-805`).
- Next materializes one environment before asynchronous file checks (`companion/remote_agent/src/agent/herdr.ts:231-241`) and retains the runner per local launch (`:721-732`, `:778-788`).
- Next PATH candidates precede common directories (`companion/remote_agent/src/agent/herdr-environment.ts:299-315`), explicit choices do not fall back (`herdr.ts:209-216`), and `.cmd`/`.bat` launches fail before runner construction (`:238-240`).
- New tests cover PATH changes with the old binary still present, missing-to-installed recovery, explicit override precedence, PTY environment refresh, argument integrity, shell-shim rejection, and discovery coalescing.

## Files found

- `lib/harness/herdr/herdr_host.dart` (Core): initialization retries, provider refresh, CLI argument wrapper, and PTY invocation preparation.
- `lib/harness/herdr/herdr_platform_io.dart` (Core): per-launch environment/path preparation and process execution.
- `lib/harness/herdr/herdr_platform_stub.dart` (Core): browser API parity for the new methods.
- `lib/harness/herdr/herdr_terminal.dart` (Core): optional environment forwarding to the PTY factory.
- `test/harness_herdr_host_test.dart` and `test/harness_herdr_runner_test.dart` (Core): initialization, path, environment, argument, and disposal regressions.
- `companion/remote_agent/src/agent/herdr-environment.ts` (Next): live registry snapshot, variable expansion, lookup order, and registry bounds.
- `companion/remote_agent/src/agent/herdr.ts` (Next): discovery, immutable launch pairing, availability caching, and native spawn.
- `companion/remote_agent/test/herdr-environment.test.ts` and `test/herdr.test.ts` (Next): deterministic registry/process/launch regression tests.

## Related specs

- `.trellis/workflow.md`: persist research and keep changes scoped.
- `.trellis/tasks/12-02-agent-cli-adapters/design.md:106-110`: fresh environment, inherited fallback, manual path precedence, and invocation binding.
- Core `.trellis/spec/backend/process-supervision.md`: managed process ownership and output subscription ordering.
- Backend indexes and quality/error-handling guides were inspected; generic placeholders add no task-specific contract.

## External references

None. This bounded review uses repository source and task contracts only.

## Caveats / Not Found

- No local builds, tests, analyzers, formatters, dependency installation, real registry/process probes, or artifact downloads ran. Hosted CI must validate Dart/TypeScript compilation and execute the regression suites.
- No source files or Git metadata were written by this review. This research note is the only review-owned write.
- Core PTY preparation now propagates resolution errors before PTY creation; this fails closed and was not classified as a blocker because an invalid/missing executable would also prevent the snapshot CLI from operating.
- Parent owns implementation corrections, commits, PR, and hosted CI follow-up.

## Closure review: 2026-12-05

Disposition: **PASS — both P2 findings closed by source inspection.** The original findings above are preserved as historical evidence. This closure is limited to the two fixes and six added regression cases in the working-tree diff against HEAD `5f8fb14f85a83be30424548ea0d5b85546e88d6a`; it is not a broader review.

- Registry fallback finding: CLOSED. `companion/remote_agent/src/agent/herdr-environment.ts:21-28` introduces explicit value/missing/unavailable states. The native reader uses one bounded whole-key PATH read at line 87, and snapshot queries consume it at line 207. Lines 248-249 retain the full inherited combined PATH when either scope is unavailable, while a readable scope without PATH permits the other fresh scope. The executable lookup therefore retains inherited machine/user paths on partial failure.
- Availability cache finding: CLOSED. `companion/remote_agent/src/agent/herdr.ts:616` clears the old cache before joining/starting an actual refresh. The existing generation fence can suppress publication without exposing an older ready record. A later availability request probes again if concurrent command resolution suppressed that result.

Six added regression cases match the reported failures and preservation boundaries:

1. `companion/remote_agent/test/herdr-environment.test.ts:80`: missing, empty and unavailable native PATH reads remain distinguishable, with one whole-key command per request.
2. `:139-158`, Machine failure case: inherited combined PATH, source label, merged child environment and executable discovery are preserved.
3. `:139-158`, User failure case: the same assertions preserve the inherited combined PATH.
4. `:160-173`, Machine missing case: a readable scope with no PATH uses the other fresh scope instead of stale inherited PATH.
5. `:160-173`, User missing case: the same fresh-scope behavior is retained.
6. `companion/remote_agent/test/herdr.test.ts:341-391`: a ready cache, failed forced status probe and concurrent command cannot restore a stale socket or controls. Assertions cover calls during refresh, the next availability request and the socket-path cache; status count 3 proves the suppressed refresh is followed by a new probe.

No source/Git changes or local validation were performed during closure. Hosted type checks and test execution remain the validation gate owned by the parent.
