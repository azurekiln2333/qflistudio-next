# Research: preserved acquisition / Next contract binding review

- Query: Review the preserved-binary draft records against the frozen Next release-gate contract for trust bootstrap, byte/transformation inventories, acquisition-to-runtime/candidate identity, and cycles.
- Scope: internal
- Date: 2026-12-03

## Findings

**No blocker found in the proposed later-amendment design** for the requested trust bootstrap, byte binding, acquisition-to-runtime/candidate identity, or cycle boundaries.

Frozen revision 1 amendment 3 at `2ceb001003b4185b01544242116bb7fb0d07e1e4` does not accept this proposed branch: its runtimeInput requires id, source, buildInputs, producer, outputs and defines only the original source-build model (next-gate-records.schema.json:143-153). The proposal explicitly keeps that contract unchanged and says old contract/verifier pins reject the preserved-acquisition discriminator until a separately reviewed later amendment (preserved-binary-records.schema.json:1-18,473-490; preserved-binary-amendment-draft.md:52-74). This is an adoption prerequisite, consistent with the draft's declared boundary, not a defect in the proposal.

- Trust bootstrap is rooted outside acquisition/candidate records: the input policy is selected by an independently reviewed raw Git descriptor, and names a separately selected implementation-policy descriptor. Acquisition/runtime repeat those descriptors for equality checks (preserved-binary-records.schema.json:122-146,409-422,473-490; preserved-binary-amendment-draft.md:102-133,353-368). The policy example calls its selectors and pins synthetic (preserved-binary-policy.example.json:2-3,45-50).
- Transformation claims use a closed definition and per-ABI references for package input, extraction, dereferenced SDK, exclusions, native mappings, nested data, generation inputs, and staged outputs (preserved-binary-records.schema.json:190-204,312-327,337-345,367-408). The draft requires complete canonical sidecars and independent inspection (preserved-binary-amendment-draft.md:173-254,256-351).
- The signed acquisition subject omits its own archive identity, subject hash, and bundle. It references a completed staging upload. Runtime binds a completed acquisition archive and maps each actual candidate APK member to signed outputs by ABI/path/role/size/hash, with nested data and layout checks (preserved-binary-records.schema.json:329-345,409-453; preserved-binary-amendment-draft.md:173-254,353-380).
- JSON has its own product binding, tied to the enclosing candidate producer and same run/attempt; it requires complete runtime and worker byte-pair records, with independent worker source/build evidence (preserved-binary-records.schema.json:458-490; preserved-binary-amendment-draft.md:386-456).
- The proposal keeps historical source-build evidence separate: history records missing historical closure/attempt/receipt and unestablished reproducibility (preserved-binary-records.schema.json:83-121; preserved-binary-amendment-draft.md:148-171).

## Files found

- E:/MyNewProjects/QFLIProjects/qflistudio-release/.trellis/tasks/12-02-toolchain-signing/research/preserved-binary-records.schema.json — exact object at source commit 4cae11d82149d614887f8d5b762ebf5a2876ef65; blob 56693d6639a0d8018223b6c22fda4e51246c258b.
- .../preserved-binary-policy.example.json — blob 42d05e0de928bfe5d2c63620887ecdfff4138326; explicitly synthetic.
- .../preserved-binary-acquisition.example.json — blob 5c2a81b9aadbde4882b917a98c8d2be585fcdbfe; explicitly synthetic.
- .../preserved-binary-runtime.example.json — blob e80fc2e50be4a2fcfcea75b22c97b1c16468d78c; explicitly synthetic.
- .../preserved-binary-amendment-draft.md — blob 01fb9eaf88d48e6db5fce1c3dd79228845a9cd10; design requirements and later-amendment review gates.
- E:/MyNewProjects/Temp/qflistudio-next-toolchain-contract-20261202/.trellis/tasks/12-02-cross-app-toolchains/release-gate/next-gate-records.schema.json — exact object at contract commit 2ceb001003b4185b01544242116bb7fb0d07e1e4; blob 6a26e4ee516724c7555665e7a5e58bef126e1a20.
- E:/MyNewProjects/QFLIProjects/qflistudio-release/.trellis/spec/index.md — central signing guidance requires selecting successful source runs and preserving provenance.

## External references

- None used; this was a bounded review of the specified immutable Git objects.

## Caveats / Not Found

- No live implementation, independently selected policy descriptor, verified signature, actual transformation inventory, or release evidence was reviewed. The draft marks real caller/signer/verifier/trust-root pins and hosted implementation acceptance as absent (preserved-binary-amendment-draft.md:47-50,579-587). These remain required before any later adoption or use.
- No schema adoption, release acceptance, or green result is inferred.

