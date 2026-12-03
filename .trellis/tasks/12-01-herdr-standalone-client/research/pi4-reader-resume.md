# Pi 4 provider parser assignment after session recovery

You are existing Pi 4, Herdr w6D:p8, gpt-6.1-sol. Lead is w6D:p1.
Your built-in chat/vibe implementation and facade regression are complete and
saved. Do not change those files now. Your old session reached its turn limit.

Read both temporary AGENTS.md files, task design.md/implement.md and Core
.trellis/spec/frontend/agent-conversation-ui.md. All source editing happens in:
E:/MyNewProjects/Temp/agent-conversation-ui-20261201/qflistudio-core.

Exclusive NEW assignment, transferred from Pi 3:

- lib/harness/local/codex_log_reader.dart
- lib/harness/local/claude_code_log_reader.dart
- lib/harness/local/pi_log_reader.dart

Pi 3 w6D:p4 retains shared I/O, pagination, exact-source handles, host, follower
and harness_host.dart. Do not edit those files. Pi 8 owns reader regression
tests. No other source/test edits, Git mutations, extra agents or local builds,
tests, analyzers, formatters, dependency/install/product/WSL commands.

Shared reader contract already saved:

```dart
List<TranscriptEvent> parseRecord(String text, String base, int offset);
```

Implement that public override in each reader. Keep existing read/list APIs and
use the same parser for read. Every TranscriptEvent may carry the additive
AgentConversationEvent? conversationEvent field. Read actual frozen event types
under lib/agent_ui/models before constructing values.

Preserve stable source offset IDs, raw approval request/options and legacy
fields. Map actual recorded user/assistant/reasoning/tool call/result, supplied
plan/file/timing/status fields. Preserve tool IDs for pairing. Keep full available
text in rich events; do not reduce details to old summarizeText output. Never
invent timing, private reasoning, approval IDs or source identity. Preserve
unknown source content explicitly where appropriate.

Pi 3 owns branch selection and byte bounds. Coordinate exact Pi parent/leaf
metadata needs directly before adding a competing branch algorithm. Tell Pi 3
when each parseRecord override is saved so its engine can use it. Save in small
chunks and report source-ready. All execution remains pending hosted checks.
