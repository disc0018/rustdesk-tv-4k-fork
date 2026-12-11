# Pre-generated upstream bridge for TV CI

This archive contains the `bridge-artifact` from the official RustDesk GitHub
Actions run 47815638796 (upstream commit 1eb550422). It was downloaded without
running the code generator. The current integration has the same
`src/flutter_ffi.rs`, `hbb_common` submodule revision and bridge workflow as
that upstream commit. The dependency lockfiles differ (upstream version bump
and removal of a Windows-only dependency). Treat the resulting builds as
experimental and verify them on devices.

`SHA256SUMS` pins the archive, bridge source, lockfiles and bridge workflow at
the integration revision. CI deliberately fails if any of these inputs change:
a future upstream update must obtain and verify a matching upstream bridge
artifact and update the pins. These pins detect changes; they do not prove ABI
compatibility. Never run `flutter_rust_bridge_codegen` as part of this workflow.

The CI APKs use a temporary debug signing key and are not published as releases.
They cannot be assumed to update an existing installation signed by another key.
