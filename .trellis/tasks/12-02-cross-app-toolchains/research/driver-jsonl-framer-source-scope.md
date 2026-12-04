# Driver JSONL framing source unit

The existing cross-app task authorizes this additive private Kotlin unit.
Authority is amendment 6 at `b3c53351fd01cc3dd6996aa910e9bbbaa302098d`;
its event grammar and transport limits remain unchanged from amendment 5.
The source base is main `a0432acb2e45c242a730c59ebbf6bdb9380d451b`.

## Boundary

Next has installed-package and snapshot foundations, but no bounded incremental
driver stdout framer. Implement only `ToolchainDriverJsonlFrameDecoder.kt` and
its focused Kotlin test file in the existing toolchain package. This unit
receives caller-owned byte slices and synchronously emits complete strings.
It performs no process launch, I/O, catalog activation, channel wiring or
product-route change. No runtime availability follows from its acceptance.

The constructor accepts an effective frame ceiling of 1024 through 65536
bytes including LF. The fixed transport ceilings remain 1048576 total bytes
and 8192 completed frames. Count partial input and delimiters. Retain at most
one bounded unfinished frame; do not copy a whole input chunk or accumulate
output lists. Decode each complete frame as strict UTF-8 across arbitrary
input chunk boundaries. Emit its exact contents excluding LF without trimming,
normalization or replacement decoding. Rejection is sticky.

The single-owner API accepts `feed(bytes, offset, length, emit)` and `finish()`.
Synchronous callback or reentrant misuse must not replay emitted frames or
leave an apparently usable decoder. Empty-stream EOF is framing-complete,
so the later owner can classify the explicit preaccept no-JSONL rejection.
EOF with a partial frame is a framing failure. Framing-complete is not a
protocol terminal or a successful run.

JSON syntax, blank-line/BOM/CR validity, event field closure, sequence, exact
session/lease matching, terminal requirements and exit agreement remain the
later event decoder's responsibility. The manifest-specific integer-only
`ToolchainStrictJson` parser is not adopted as an event parser by this change.
The supervisor remains responsible for cancellation and confirmed cleanup
after transport rejection.

## Review and hosted validation

Tests must exercise split multibyte characters, each delimiter boundary,
several frames per chunk, exact and excessive frame/stream/count limits,
malformed UTF-8, partial EOF, bounded no-LF input, terminal API state and
callback failure/reentrancy. Existing host CI discovers package tests and
requires executed JUnit cases. No workflow change is needed.

Root owns source review, commit, PR, hosted results and final main receipt.
The implementation worker owns only the two named Kotlin files. Local build,
test, lint, dependency installation and artifact downloads remain prohibited.
The Next-UID two-APK, API29/4 KiB and actual 16 KiB runtime gates, uploader and
attestation verifier remain separate unfinished units.
