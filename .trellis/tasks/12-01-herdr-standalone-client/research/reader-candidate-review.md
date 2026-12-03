# In-progress reader checkpoint

Source inspection only, 2026-12-01. These findings refer to the first saved
readPage/readDelta chunk, not a completed owner handoff. Pi 3 owns repairs;
Pi 8 should cover the externally visible cases. No local execution occurred.

- Unchanged stat must not bypass pending bytes/events or offset below file size.
  A bounded append burst must drain fully across successive calls even if the
  producer stops writing. hasMore must cover buffered complete rows too.
- A complete final JSON record without LF is emitted once. A later LF must not
  replay it. Valid UTF-8 with incomplete JSON must remain in carry until complete.
- Initial live cursors require real replacement fences; empty head/anchor/tail
  arrays cannot establish file identity. Preserve exact partial record offsets.
- An earlier page may contain no events while more history exists. It needs an
  advancing cursor rather than hasEarlier=false. This includes metadata-only
  spans, large records, and a small maxBytes window around a within-record cursor.
- When a window starts exactly after LF, retain the first complete record.
  Discard only a genuinely partial prefix, and represent unavailable oversized
  content explicitly. Do not skip all earlier history when the tail is one large
  record with no LF inside the window.
- Keep within-record positions when one JSONL record emits more than one page
  of events. Older paging must return every part once, in source order.
- Pi parent/leaf branch handling remains an acceptance requirement. The reader
  must not flatten unrelated branches from the same source file into one active
  conversation. Preserve the exact branch choice through paging/live updates.
- Avoid claiming bounded UI work merely because file bytes are bounded: the
  parser work also needs a record/event budget and appropriate off-isolate work.

Owner changes may supersede these observations. Re-read the saved final source
before retaining a finding, and use hosted regressions to verify the result.
