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

- core-check run 46631716813: in progress when first inspected.
- core-consumer-check run 46631717125: in progress when first inspected.
- Focused App workflow pins this exact Core source. App SHA/run follows its push.

No local formatter, analyzer, test, build or dependency command was executed.
Cloud formatting diffs may be read as source text from logs and applied locally.
Build artifacts, SDKs and caches stay on GitHub. Device latency and signing
acceptance remain unverified.
