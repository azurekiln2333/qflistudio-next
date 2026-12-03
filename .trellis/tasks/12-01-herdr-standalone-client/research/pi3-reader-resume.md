# Pi 3 remaining bounded and incremental I/O

Existing Pi 3 is w6D:p4; lead w6D:p1. Model gpt-6.1-sol. Resume saved work.
Read temporary AGENTS.md, task design.md/implement.md and Core agent UI spec.
Target Core: E:/MyNewProjects/Temp/agent-conversation-ui-20261201/qflistudio-core.
No local build/test/analyzer/formatter/install/dependency/product/WSL execution,
Git mutations or extra agents. Source reads/edits and Herdr coordination only.

Your current exclusive scope is harness_host.dart, local/transcript_log_reader.dart,
local/live_log_follower.dart and local/log_reader_factory.dart. Pi 7 w6D:p6 now
owns exact_local_transcript.dart and local_harness_host.dart. Pi 4 w6D:p8 owns
codex_log_reader.dart, claude_code_log_reader.dart and pi_log_reader.dart. Do not
edit their files. Shared interfaces are frozen and mostly saved.

Finish concrete I/O now. The latest readPage is incomplete and has known defects:

- decoded.reverse() is not a Dart List method.
- Limiting a multi-event source row then advancing past its byte offset loses
  the unreturned events. Cursor must retain within-record position.
- Skipping oversized lines silently loses user content. Preserve explicit state
  and expose a truthful oversized-record marker when bounded payload unavailable.
- Do not swallow supported-source FileSystemException as empty successful EOF.
- Preserve a complete valid final record without LF; retain incomplete UTF-8/JSON
  across append and never emit it twice.
- Cursor needs exact source scope and rotation/truncation fencing.

Save LogTranscriptPage and the incremental cursor/result declarations promptly.
Publish exact readDelta/readPage signatures to Pi 7 and Pi 8 w6D:pA. Existing
read API/custom test readers stay compatible. Bounded initial/history I/O and
unchanged-file fast path are essential. Read only appended ranges on poll,
with safe partial carry and rotation reset. Do not repeatedly decode a 512KB
tail or silently discard an append burst. Stable IDs remain source-offset based.

Pi branch parent/leaf selection must stay faithful to the selected source;
coordinate parser metadata with Pi 4. Do not flatten unrelated branches.
Do not invent exact binding from cwd/title/latest log. Errors remain retryable.

Save in concrete chunks, not more broad design. No candidate can be committed
until this engine and Pi 7's exact lease compile together. Hosted execution is
owned by the lead and remains pending.
