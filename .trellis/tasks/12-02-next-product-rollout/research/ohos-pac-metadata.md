# OpenHarmony App Pack `pac.json` metadata contract

## Finding

The root `pac.json` is an optional App Pack metadata member. The pinned OpenHarmony packing-tool source documents its exact filename and how App Pack includes it. It does **not** define a privacy-manifest schema. The inspector accepts only the exact root member name, bounds its decoded size, and requires syntactically valid UTF-8 JSON. It does not assign meaning to the JSON fields.

## Official source receipts

Repository: [`openharmony/developtools_packing_tool`](https://github.com/openharmony/developtools_packing_tool)

Immutable source commit: [`b2aa3f6abcdb0f2d3a63f5220019465e412fe22a`](https://github.com/openharmony/developtools_packing_tool/commit/b2aa3f6abcdb0f2d3a63f5220019465e412fe22a)

- `README_zh.md:80-99` documents `--pac-json-path` as an optional App Pack argument and requires the input filename to be `pac.json`.
- `README_zh.md:117-131` documents the same optional argument for `multiApp`. It states that the final APP contains this file only when supplied through `--pac-json-path`; a `pac.json` inside an input APP is not copied into the final APP.
- `packing_tool/frameworks/include/constants.h:109-124` defines the parameter key `pac-json-path` and archive member name `pac.json`.
- `packing_tool/frameworks/src/app_packager.cpp:508-519` validates the input filename against `pac.json`.
- `packing_tool/frameworks/src/app_packager.cpp:748-778` adds the supplied file to the APP archive under the root member name `pac.json`.
- `packing_tool/frameworks/src/app_packager.cpp:700-728` adds HAP members by basename at APP root.

The [official OpenHarmony package-structure documentation](https://github.com/openharmony/docs/blob/f41b9345badd47c7ab0c263344cd7f4b5a549afb/en/application-dev/quick-start/application-package-structure-stage.md#L47-L56), at immutable docs commit [`f41b9345badd47c7ab0c263344cd7f4b5a549afb`](https://github.com/openharmony/docs/commit/f41b9345badd47c7ab0c263344cd7f4b5a549afb), describes an App Pack as the `.app` release package, with `pack.info` describing HAP/HSP members and application/module identity. It does not specify a `pac.json` payload schema.

## Bounded acceptance

`tool/ci/check_ohos_app.py` permits exactly one optional `pac.json` at APP root, alongside the existing root `pack.info`, optional `pack.res`, and sole entry HAP. It rejects a renamed, case-changed or nested `pac.json`, duplicate names, unsafe/non-regular ZIP members, every other unexplained root payload, and all signing records/bytes.

For `pac.json`, the inspector requires a nonempty file no larger than 1 MiB both by archive metadata and streamed decoded bytes. It requires UTF-8 JSON, rejects duplicate object keys and non-standard numeric constants, but does not impose an unverified application-specific schema. The file is not an entry HAP payload member, so it is not excluded from the standalone-HAP versus packaged-HAP member comparison.

The hosted regression cases cover absent and present metadata, generic object and array JSON (no invented schema), malformed/duplicate JSON, encoding errors, size limits, exact root name, duplicate/case-colliding names, symlinks, unrelated/signing members, HAP payload equality, and ABI/signing checks remaining active.

## Failure evidence motivating the repair

GitHub run [`46826755775`](https://github.com/azurekiln2333/qflistudio-next/actions/runs/46826755775), OHOS job `143283870891`, built both unsigned packages and passed the earlier HAP/native checks. The inspector then rejected the official App Pack output solely because root `pac.json` was not in its member allowlist: `APP contains unexplained or signing members outside entry HAP and metadata: 'pac.json'`. This repair changes the owned inspector and hosted tests only. The lead agent owns all Git, push, PR, CI dispatch and polling operations.
