# Pi 1 read-only hosted failure diagnosis

Active task: ../qflistudio-next/.trellis/tasks/12-01-herdr-standalone-client.
Core: E:/MyNewProjects/Temp/agent-conversation-ui-20261201/qflistudio-core.
App: E:/MyNewProjects/Temp/agent-conversation-ui-20261201/qflistudio-next.
Lead: Herdr w6D:p1. Pi 1: w6D:p2. Model: gpt-6.1-sol.

Read both AGENTS files. No local builds, tests, analyzers, formatters, installs,
dependency resolution, product commands, WSL or generated artifacts. No Git
mutations or extra agents. Existing shared UI/resolver ownership is frozen.

New assignment: read-only diagnosis of the sole failing relocated fixture-path
test in Core run 46638292472 on 52a64fd2fb6275f74c03ce8fee147acf272e8b91.
Other full Core jobs (main, legacy, canonical), focused App regressions and both
consumer jobs succeeded. Do not infer that the failure is harmless or flaky.

Job 142610490312 failed test/main_workspace_sessions_test.dart:360:
workspace shrink closes clean tabs, keeps dirty orphans and never writes them back.
Expected session project paths: [cpp]. Actual: [dart, cpp].
Reason: orphaned A must not be written back into the workspace session.

Inspect this test and its real save/refresh path. Determine whether it awaits
an actual completion signal or relies on a short wall-clock delay. Compare the
saved candidate changes with the relevant original code. Do not broaden into
unrelated fixes or weaken the assertion. Send concrete root cause and smallest
repair recommendation to lead via Herdr. No source edits yet.

Remote evidence can be read with:
gh api repos/azurekiln2333/qflistudio-core/actions/jobs/142610490312/logs
Filter the output; do not download artifacts.
