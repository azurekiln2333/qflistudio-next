# Design and frozen integration contract

CURRENT WAVE: LOCAL FIRST. Remote adapter/protocol work below is deferred to
wave 2. Pi 5 now owns lib/session storage; Pi 6 local Herdr only; Pi 7 local
harness/shell only. implement.md contains authoritative current ownership.

## Boundary

Core lib/agent_ui/ owns provider-neutral models/controllers/widgets/workspace
presentation. It must not import remote_control, harness, vibe_coding or editor.
Adapters live outside agent_ui and depend inward. App companion owns transport
and source normalization. Reuse authentication, pairing and existing services.

ChatTranscript already owns live text, actions and scroll retention. Adopt
shared rows while preserving those behaviors. Other harness/remote surfaces
adopt the same timeline. Do not construct a second editor to host this page.

## Event API (Pi 1 owns)

File lib/agent_ui/models/agent_conversation_event.dart:

```dart
enum AgentEventKind { user, assistant, reasoning, plan, toolCall, toolResult,
  fileChange, approval, system, unknown }
enum AgentEventStatus { queued, running, completed, error, cancelled, unknown }
class AgentPlanStep {
  const AgentPlanStep({required this.text,
    this.status = AgentEventStatus.unknown});
  final String text;
  final AgentEventStatus status;
}
class AgentFileChange {
  const AgentFileChange({required this.path, this.additions, this.deletions,
    this.diff});
  final String path;
  final int? additions, deletions;
  final String? diff;
}
class AgentConversationEvent {
  const AgentConversationEvent({required this.id, required this.kind,
    this.text = '', this.summary, this.status = AgentEventStatus.unknown,
    this.at, this.durationMs, this.turnId, this.parentId, this.toolCallId,
    this.toolName, this.plan = const [], this.files = const [],
    this.detailsAvailable = false});
  final String id, text;
  final AgentEventKind kind;
  final AgentEventStatus status;
  final String? summary, turnId, parentId, toolCallId, toolName;
  final DateTime? at;
  final int? durationMs;
  final List<AgentPlanStep> plan;
  final List<AgentFileChange> files;
  final bool detailsAvailable;
}
```

Add copyWith/JSON helpers without breaking constructors. Stable IDs survive
replay. Null timing/count means unknown, not zero. Preserve unknown content.

AgentConversationPage has events, nullable beforeCursor, hasEarlier.
AgentSessionIdentity has required hostId/providerId/sessionId, collision-safe
key and optional sourceRef/sourceKind. Controller owns generation fencing,
bounded paging, stable-ID replacement and loading/errors, never processes.

## Presentation API (Pi 2 owns)

lib/agent_ui/widgets/agent_conversation_timeline.dart:
AgentConversationTimeline({key, required List<AgentConversationEvent> events,
required String sessionKey, bool hasEarlier=false, bool loadingEarlier=false,
VoidCallback? onLoadEarlier, ValueChanged<String>? onOpenFile,
ValueListenable<String>? Function(String)? liveTextOf,
EdgeInsets padding=const EdgeInsets.all(12)}).

lib/agent_ui/widgets/agent_conversation_event_tile.dart:
AgentConversationEventTile({key, required AgentConversationEvent event,
bool initiallyExpanded=false, ValueChanged<String>? onOpenFile,
ValueListenable<String>? liveText}).

Ordinary messages stay readable. Reasoning/plans/tools/files collapse by
default. Stable event/session keys retain expansion on update and reset on
session changes. Lazy list and detail creation, 44px touch targets, keyboard
support, no row timers, no Markdown/diff layout for collapsed bodies. Update
live text at row granularity. Preserve prepend reading position and bottom-follow.

## Adapters and wire

Pi 3 adds optional AgentConversationEvent? conversationEvent to TranscriptEvent,
preserving existing required fields. Rich local Codex/Claude/Pi readers retain
event identity/tool pairing/recorded reasoning/plans/files/duration.

Pi 4 maps AgentMessageView outside agent_ui and adopts shared tiles while
preserving user message actions, attachments, approvals and existing scroll.

The deferred remote wave publishes an additive wire contract. Event
wire fields mirror the above names; dates ISO 8601, enums as above. Cursors
are opaque, scoped to exact host/provider/session. Reuse request IDs and
subscriptions. Bound reads by bytes/records before decoding. Preserve optional
details with explicit paging/detail retrieval; no arbitrary file-path APIs.

Pi 6 preserves Herdr agent_session.agent/kind/source/value. Bind exact active
session, including Pi branch/leaf semantics; never newest-by-cwd/title matching.
Server workspace/tab/pane order and topology remain authoritative. Operations
target explicit identities. Maintain leases/generation fencing. Multiple panes
must not steal subscriptions. UI lives inside agent_ui; adapters remain outside.

Pi 7 adapts local harness events into the shared timeline and connects an
editor-independent PC/tablet entry using existing connection ownership.

## Local harness paging and ownership

The lead confirmed these additive names for Pi 3, Pi 6 and Pi 7:

- HarnessSessionViewHost.openView(String sessionId) returns an independently
  detachable HarnessSessionHandle. Legacy cached open remains compatible.
- HarnessTranscriptPage({required List<TranscriptEvent> events,
  String? beforeCursor, bool hasEarlier=false}) preserves raw approval fields.
- HarnessPagedTranscriptHandle.readTranscriptPage({String? beforeCursor,
  int limit=80}) returns Future<HarnessTranscriptPage>. A null cursor reads the
  recent tail. Other cursors are exclusive and scoped to the exact source.
- HarnessSessionSource preserves agent, kind, source and value verbatim.
- HarnessBoundSessionHandle exposes sessionIdentity.
- HarnessSessionActivityHandle.setViewActive(bool active) controls view work.
- lib/harness/local/exact_local_transcript.dart exposes
  Future<LocalTranscriptSessionHandle?> openExactLocalTranscript({required
  HarnessSessionSource source, required HarnessSessionInfo info}). Unsupported
  sources return null. Supported-source read errors propagate. The factory
  preserves the exact binding and creates an independent read-only lease.
  LocalHarnessHost.openExactSource(HarnessSessionSource source) is additive.

Automatic live growth is bounded separately from user-requested older history.
When the live cap is reached, show an explicit newer-output action. Preserve
the visible rows and reading position. Never silently evict loaded history.
The exact-source local opener must be implemented before Herdr advertises a
working structured transcript path; a terminal-only placeholder is insufficient.

## Performance and compatibility

Inspect discovery/read/parse/payload/projection/layout separately. Prefer bounded
tail reads, incremental append offsets, deduplicated concurrent opens and
off-isolate large decoding where appropriate. Handle file truncation/rotation,
partial records, oversized records and A-B-A races. Do not silently lose content.
Record source evidence and cloud tests. No local benchmark or product execution.

Keep phone routes and old consumers compatible through additive contracts.
Retain terminal fallback without passing ANSI text off as structured reasoning.
Integrate Core candidate first, then exact App CORE_REF. Cloud checks validate
that immutable pair; physical-device performance remains separately unverified.
