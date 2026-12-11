# Experimental Linux VA-API sender patches

These are source patches from an experimental RustDesk 1.5.3 sender, not an
enabled feature of this checkout. `rustdesk-vaapi.patch` adds Linux VA-API
linking, AV1 hardware-frame packaging and hardware-encoder selection with AOM
fallback. `hwcodec-vaapi.patch` enables HEVC and AV1 VA-API encoder probing in
the separate `rustdesk-org/hwcodec` dependency at commit `ec38eba`.

The patches were extracted from tested local experiments. The RustDesk patch
passes `git apply --unidiff-zero --check` against this alpha source state; the dependency
patch was checked against the corresponding modified hwcodec working tree.
They have not yet been integrated into a portable reproducible build recipe.
In particular, the RustDesk build must be directed to a patched hwcodec source
and linked against compatible FFmpeg, libva and drivers. Do not use absolute
paths from another machine as a dependency specification.

## Linux alpha build provenance

The Linux alpha sender was built from RustDesk TV source `41f4807` with the
two patches in this directory and the `tv-encoder-status`, `hwcodec` and
`flutter` Cargo features. The generated bridge files used by that build match
the files committed in source revision `204b47935`. The `hwcodec` dependency
was checked out at `ec38ebaf2454269d4c5668a57e3813c6e5541be7`, with
`hwcodec-vaapi.patch` applied, and selected as a local Cargo path dependency;
this also removed its Git source line from the build's `Cargo.lock`. Use your
own relative or absolute checkout path instead of another machine's path.

The FFmpeg 7.1.1 vcpkg port used for the Linux build is included as
`vcpkg-overlay-ffmpeg/`; it enables VA-API on Linux and specifies the FFmpeg
source revision and patches. The vcpkg port files are distributed under their
included `VCPKG-LICENCE.txt`. The build environment used vcpkg revision
`9e593bb18ea69cc5095e012465dcd675a822ed0d`, Rust 1.75.0 and Flutter 3.24.5.
The recorded FFmpeg configuration enabled VA-API and its AV1 and HEVC
encoders; GPL, nonfree and version-3 options were disabled.
The Linux runtime bundle includes a compatible libva runtime and uses its
launcher to find it. These details document what was used, not a fully tested
clean-room build recipe; other libraries, toolchain configuration and drivers
are still needed.

An AMD Linux system produced working H.265/AV1 VA-API streams in tests. This
does not establish compatibility with all AMD GPUs, Intel, Windows, Wayland,
or the build environment on a different distribution. Review both patches,
verify the dependency revision and license, and test before use.
