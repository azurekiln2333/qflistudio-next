# Android installed package identity: source handoff

The user authorized continued implementation of the existing cross-app task.
The frozen authority remains revision 1 amendment 3,
`2ceb001003b4185b01544242116bb7fb0d07e1e4`. This unit introduces no wire fields.

## Implemented boundary

- `AndroidToolchainPackageSource.kt` reads installed PackageManager facts without
  loading extension code. Host signer lookup does not require an extension
  manifest. Android API guards keep current-signer and version queries explicit.
- `ToolchainSigner.kt` compares complete current certificate digest sets,
  normalizes before duplicate rejection, and never uses signing history.
- `ToolchainPackageDiscovery.kt` accepts an owner-supplied package allowlist,
  excludes the host, captures canonical package/native paths, and rechecks the
  immutable package identity against current host signers.
- `ToolchainPackageSnapshot.kt` detaches and protects list members. Identity
  includes package/version/update time, current signers, base/split paths, ABI,
  native directory, and the bounded raw installed manifest digest.
- The manifest reader requires exactly one manifest across the installed APK
  set. Invalid or unreadable members fail the entire read. Streaming size and
  CRC checks detect misleading ZIP metadata.

Four JUnit source files contain 44 test definitions. The new
`android-toolchain-host-check.yml` runs Android compilation and these tests on
GitHub-hosted runners, then requires nonzero executed JUnit cases. No local
build, test, analyzer, formatter, installation, or artifact download was run.

## Remaining acceptance

Source handoff is not hosted or device acceptance. Hosted results must identify
the exact implementation commit and workflow run before this unit is called
green. Package capture is not a complete available-toolchain decision: manifest
schema/capabilities, native ELF and ABI proof, asset inventory, launch lease,
supervised execution, and actual Next-UID gates remain separate work. Recheck
does not itself prevent a later package-update race.

The independent snapshot plan is committed at
`9bcb27e6d1ea457aff9dfcd5966689345335ea5e`. Core owns the additive editor buffer
capture seam; Next owns inventory, materialization, and cleanup ownership.
