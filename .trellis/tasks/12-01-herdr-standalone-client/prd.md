# Shared Agent conversation UI for PC and tablets

## Requirements

Provide an editor-independent Agent page for PC/tablets. Apply the same
collapsible message timeline to all Agent surfaces: built-in Studio, local
providers, remote providers and Herdr. Herdr is one source, not the universal
conversation identity. Reuse existing remote pairing and connections.

Show ordinary user/assistant messages and collapsible recorded reasoning,
execution plans, tools/results and file changes. Summaries include real
durations/states and file additions/deletions when supplied. Expand to available
details. Never fabricate reasoning, elapsed time or unavailable metadata.

Keep reusable UI in one independent Core directory, without remote_control or
editor dependencies. Inject connections/operations through external adapters.
Place Herdr workspaces above Agents; preserve workspace/tab/pane server order.
Use real open/focus/prompt/split/resize/swap/move/zoom operations and truthful
capability states. Preserve terminal access as a supported fallback.

## Delivery priority

User correction: optimize LOCAL sessions first. All eight Pi work on the local
path in wave 1. Remote backend/protocol/screens are deferred until local loading
and shared presentation have passed their cloud regression gate. Do not spend
wave 1 on remote implementation. Existing remote connections remain the planned
integration for wave 2.

## Session-loading performance

The user reports severe lag and explicitly requests optimization. Trace
discovery, initial read, parsing, transport and rendering. Avoid whole-history
reads, repeated decoding and eager hidden-detail layout. Open a bounded recent
page, load older pages on demand and apply incremental live events. Preserve
scroll position, drafts, identity, message actions and source fidelity.

## Acceptance

- All supported Agent surfaces share collapsible conversation rendering.
- PC/tablet Agent entry works without starting an editor.
- Herdr order and operations use authoritative metadata and exact targets.
- Session binding uses agent_session identity, never cwd/title/latest-file.
- Long history opens from bounded recent data and supports backward paging.
- Late responses cannot overwrite a newer session; live replay is deduplicated.
- Expansion survives updates; invisible details do not perform costly layout.
- Existing edit/resend/attachments/approval, ownership and phone routing survive.
- GitHub-hosted checks record exact App/Core revisions and actual conclusions.
- Cloud checks do not imply physical-device or production-signing acceptance.

## Execution constraints

User authorized planning followed immediately by eight existing Pi in workspace
w6D, all gpt-6.1-sol, without another approval stop. Lead alone owns Git writes.

No local build/test/analyzer/formatter/install/dependency/product execution,
caches, downloaded artifacts, WSL or containers. Source edits, Git operations,
text/metadata inspection and Herdr coordination are allowed. Validation runs
only on GitHub-hosted Actions. Keep artifacts on GitHub.

Temporary worktrees only under E:/MyNewProjects/Temp/. Preserve existing
worktrees, stashes, old roots, private backups, WSL and unrelated canonical files.
