# README integration review — 2026-12-03

The user authorized immediate documentation-only integration of `docs/user-readmes`.
Original reviewed tip: `4fa3779562059019d3d7051d60a07fdf72da7807`.
Integration base: `a22773e89f6a04bfcb3006342c10da84fd1217cb`.

- Reviewed `README.md`, `docs/README.zh-CN.md`, `docs/README.zh-TW.md` and `docs/development.md` against product-rollout PRD section 5.
- The branch's five original unique commits contain only Markdown and Trellis task records. Rebase onto the integration base completed without conflicts.
- All three READMEs retain the same product title, section order, eight features, six platforms, five startup steps, four limitations and related projects.
- Aligned the Java startup wording and reduced each privacy section to two sentences. Preserved the detailed session data lifecycle and personal-page facts in developer documentation.
- Independent source review confirmed current app behavior against the integration base and pinned Core `8e031313ffc8d531c5a6b4d131f721f35da04c86`, including twenty project templates and more than fifty utilities.
- All relative file links in the four reviewed documents resolve. The existing screenshots remain unchanged. The Android and OHOS labels both resolve to `QFLIStudioN`.
- Added the user README content policy to `AGENTS.md`. No workflow or product source changes are included.
- No local builds, tests, lint, format, dependency operations or artifact downloads were run. The existing installer workflow's push paths exclude these documentation files, so this change alone does not trigger an installer run.

After pushing main, delete the README branch and detach/move its worktree into `E:/MyNewProjects/Temp/ARecyclerBin/`. Preserve the untracked packaging/UI review notes with that worktree. Record the resulting remote main SHA and observed Actions status in the coordinator pane.
