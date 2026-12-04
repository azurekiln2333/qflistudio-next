# OHOS ordinary-app grant/revoke owner gate

Status: **unsupported gate recorded; no production mapping or amendment adopted**.
This receipt records exact external evidence for the existing A5 grant lifetime
contract. It does not change a field, error code, capability, Core source or
transport schema.

## Immutable source evidence

CPP published the exact OS report at:

- repository: `azurekiln2333/qflistudio-cpp`
- commit: `db7a04a341e9db82744840cf83c352b69897f106`
- path: `.trellis/tasks/12-03-cross-app-toolchains/research/ohos-os-port-evidence.md`
- blob: `b00c2737c4d6c6422e00aa0923cf7f67723a6008`

The report binds these immutable source objects:

- `interface_sdk-js`: `13cee6598da31c0a3354feeee0f0773aac32fb31`
  (the `13` prefix is not an API number); grant and revoke declarations are
  `@systemapi` at the reviewed source lines.
- Other API source: `8a86234f0d542e5062e24e948652f5a484d90904`.
- Official system API documentation: `f41b9345badd47c7ab0c263344cd7f4b5a549afb`.
- Ability runtime source: `a0047a48162ef9b18dd403c14925058d506c3d0f`; its JS
  entrypoints enforce the system-app boundary.

The selected CPP lock is CLT `26.0.0.821`, API 26, archive size
`2347882285` bytes, SHA-256
`58da7359019e9360a8bb82da0cd1d3b3b26fedc338379f257849f2162e3ac1fc`, with lock
blob `0add6d8883e3ba903f43a077c869f748688e3c77`. Historical hosted receipt
`46876342099`, attempt 2, job `143463800649`, records SDK `26.0.0.105`, API 26,
with no overrides. Product target 24 and compatible target 18 do not establish
SDK 24 declarations or compilation. No packaged `sdk-pkg.json`, raw
`uriPermissionManager` hash, ordinary-app revoke run, or restart-recovery run
appears in the inspected CPP records.

## Exact owner decision

Next and Core retain the frozen grant contract: each receiver-owned artifact
grant has its original 900000 ms deadline, independent revocation, and recovery
across restart or epoch loss. Core `ReceiverGrantPorts` and `payload_grants`
semantics remain unchanged: revoke must complete before `revoked=true`, deletion
or record removal; a failed revoke preserves the record and data for retry.

The reviewed ordinary-app route is **unsupported**. Want URI read access,
`fileShare.persistPermission`, closing the input fd, deleting the backing file,
or logical expiry without an OS revoke is not revocation evidence. Core's retry
schedule is not an OS TTL or liveness guarantee. No-op success is forbidden.

Therefore reject publication before grant side effects until an owner supplies
all of the following for a selected CPP SDK and ordinary-app identity:

1. Producer-scoped revocable grant creation.
2. Independent original 900000 ms deadline enforcement.
3. Same-epoch restart recovery without resetting or extending the deadline.
4. Epoch-loss handling that expires safely and revokes before owned deletion.
5. Hosted evidence for grant, revoke failure retention, restart recovery and
   retry, with exact source, SDK, run, attempt and job identities.

Until those facts exist, dependent publication and capabilities remain
unavailable. Existing failure semantics remain in force and no new enum is
introduced. A future ordinary-app API would require a separately reviewed
amendment; this receipt does not select one.

## Evidence limits

This is source and hosted-record evidence only. It does not claim ordinary-app
runtime support, SDK24 support, grant/revoke acceptance, signing, NextUID, Gate N
or Stage C eligibility. No files outside this research record were changed by
the owner-gate decision.
