# Hosted candidate evidence

## Foundation candidate

Core source: 263642506cdba3938164de44be498bff6814dc71.
Commit: feat(agent-ui): share conversation timeline and cache local sessions.
Branch: feat/agent-conversation-ui.

This candidate contains the reusable conversation models/controller/widgets,
neutral workspace UI, built-in chat/vibe adaptation and session store optimization.
Four new suites cover controller, widgets, facade persistence and store tails.
The local harness reader, independent entry and Herdr integration are still in
progress and are not part of this first commit. This is not final acceptance.

- core-check run 46631716813: failure. Main check and three full-suite path
  variants failed; screenshots and missing/invalid-root checks succeeded.
- core-consumer-check run 46631717125: success. Official and OHOS consumers
  both succeeded on the exact foundation Core revision.
- Focused App SHA: 7d300fa64e1e1dadb2685762ab65d85b8f32b1fd.
- Focused App run 46631916718: failure, 508 tests passed and four failed.
  The import boundary and Core analysis succeeded. Formatting required changes.

The focused failures concern old tool labels/failure detail, tool status key,
and automatic earlier-page loading. The complete Core suite also found old
thinking/file-card selectors in existing integration tests. Owners are repairing
actual regressions and adapting explicit expansion assertions to intentional
collapsed detail; no assertions may simply be deleted to make a gate pass.

The lead read the formatting diff from the hosted job log and applied it to
16 unchanged foundation source/test files. The source patch remains outside
the repository under the approved Temp root. No build artifact was fetched.
This repair and remaining local reader integration require a new exact run.

Metadata inspection of the active Herdr workspace confirmed two real bindings:
Pi uses agent=pi, kind=path, source=herdr:pi and an absolute JSONL path; Codex
uses agent=codex, kind=id, source=herdr:codex and its exact session UUID. The
first exact-source factory accepted only synthetic file-kind bindings and
would have fallen back to terminals for both. Pi 1 owns exact source resolution,
Pi 7 integrates the resolved file path while retaining the original tuple, and
Pi 8 adds cloud regressions. No cwd/title/latest-log matching is permitted.

No local formatter, analyzer, test, build or dependency command was executed.

## Foundation repair candidate

Core source: b43c530a19a6411a28e8187a35401bfb1a73f27d.
Commit: fix(agent-ui): preserve tool status and expanded conversation actions.
This includes the hosted formatting patch, visible provider tool labels and
status, and existing regression updates that explicitly expand lazy details.
The paging test reaches the real minimum instead of relying on a fixed drag.
No production scroll behavior changed. The focused workflow now includes the
file-card, reasoning and narrow-editor tests that failed in the complete suite.
The reader/Herdr/standalone integration is still separate and uncommitted.
New hosted runs are required; first-candidate consumer success is not acceptance
of this repair or the in-progress integration.

App source: 95a16714c7ad2f613058ee937cded293ad18f0ab.
- core-check: 46636702673, initially in progress.
- core-consumer-check: 46636702685, initially in progress.
- Focused Agent conversation UI: 46636845692, initially in progress.
Cloud formatting diffs may be read as source text from logs and applied locally.
Build artifacts, SDKs and caches stay on GitHub. Device latency and signing
acceptance remain unverified.

Terminal results for the repair pair:
- Focused run 46636845692 passed its regression suite and import boundary.
  Formatting and analysis failed. The three analyzer warnings were direct
  protected hasListeners accesses in thinking_bubble_test.dart.
- Core run 46636702673 passed its main test step, screenshots and negative
  fixture-root checks. Formatting and analysis failed; analysis also stopped
  the three complete-suite fixture-path jobs.
- Consumer run 46636702685 passed both official and OHOS jobs.

Core source 52a64fd2fb6275f74c03ce8fee147acf272e8b91 applies the six-file
formatting diff emitted by focused run 46636845692 and uses a test notifier
subclass to expose listener presence without protected-member violations.
No local formatter or validation command was run. The integration remains
uncommitted while reader owners finish source and branch handling.
