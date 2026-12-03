# Note and C++ implementation scope — December 3, 2026

Authority remains revision 1 amendment 2,
`9e74ae678acf87573700161c38bc83e4aa09334f`. This receipt records the contract
owner's implementation choices within that contract. It adds no wire field,
capability enum, runtime provenance alternative or available profile.

## Note renderer

Section 2 requires the product and extension to use the same pinned runtime
inputs and same-ABI runtime artifacts. If Note selects a standalone renderer,
both its Android product preview path and extension preview path must execute
that shared renderer backend and use identical per-ABI runtime bytes. Sharing
the pure Dart exporter source or a Dart version with Flutter's embedded engine
does not meet that requirement.

The editor and application UI can remain Flutter. The operation exposed as
preview must use the shared backend in both packages. Record the renderer,
runtime and input identities in both inventories. Hosted parity cases must
cover the existing sanitizer, resource policy, heading/anchor behavior, title,
empty/unsaved input and staged relative assets. These cases supplement the
runtime byte comparison and actual Next-UID gate.

This decision approves the shared-backend architecture. It does not select a
standalone VM revision or accept incomplete historical build provenance.

## Initial C++ source actions

The initial profile may advertise source-only compile and run. The existing
`entry` identifies the single translation unit. Relative headers are captured
project inputs under the Next snapshot rules. The request omits `options` or
supplies the empty object `{}`. Any nonempty C++ options object is an accepted,
correlated semantic `bad_request` after the trusted-envelope boundary.

`compile` emits verified reusable output without executing it. `run` compiles
the source entry and then executes the verified result. `argv` contains program
arguments; it does not encode a translation-unit list or compiler switches.
The output descriptor must match actual bytes, the selected ABI and the
existing `native-shared-object` type/run mode.

Multi-translation-unit selection and prior-artifact dispatch require a reviewed
shared interface before support is advertised. This decision does not admit
ELF link-time files into the data inventory or resolve the separate C++
linker-stub admission question.

## Delivery

The decisions were sent to Note `w6S:p1`, C++ `w6J:p1` and Core `w6A:p1`.
Core S3 and Next-UID harness implementation receipts are still outstanding.
This source receipt does not establish device or release acceptance.
