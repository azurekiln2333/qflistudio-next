# Execution

1. Finish active iOS repair and its exact-source GitHub gate. README preparation proceeds independently.
2. Read global AGENTS, repository AGENTS, workflow and applicable specs. Confirm lead gpt-6-astra ultra and Pi gpt-6.1-sol max.
3. Pi4 writes English README. Pi3 preserves developer notes. Pi2 translates Simplified Chinese after English. Pi5 translates Taiwan Traditional Chinese after the first two. Lead reviews and commits each file separately.
4. Inspect old README links and existing Chinese lint workflow. Move tracked translations with git mv if present. Run validation only on GitHub.
5. Audit next policy/Trellis/UI copy and package contracts. Assign disjoint Pi ownership before edits.
6. Add unsigned OHOS APP output and release artifact manifest; retain APK output. Commit each coherent change, push and open a PR.
7. Follow every CI directly through gh. Read failed logs, repair and rerun until required PR workflows succeed.
8. Integrate, record exact main/run/artifact evidence and reconcile obsolete branches with archive tags. Move completed Temp worktrees with git worktree move to ARecyclerBin.
9. Verify final main-only refs, empty open PR list, and all final-main workflow conclusions success.

## Ownership

| Worker | Current exclusive file or responsibility |
| --- | --- |
| Lead | Git, PR, cloud polling, task records and final review |
| Pi1 | Active iOS helper-path hosted guard, then review |
| Pi2 | docs/README.zh-CN.md |
| Pi3 | docs/development.md |
| Pi4 | README.md |
| Pi5 | docs/README.zh-TW.md |
| Pi6 | Active iOS evidence and narrow fixes |
| Pi7 | Read-only packaging/branch inventory |
| Pi8 | Core PR trigger handoff and hosted checks |
