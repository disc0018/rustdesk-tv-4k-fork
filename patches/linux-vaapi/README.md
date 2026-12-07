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

An AMD Linux system produced working H.265/AV1 VA-API streams in tests. This
does not establish compatibility with all AMD GPUs, Intel, Windows, Wayland,
or the build environment on a different distribution. Review both patches,
verify the dependency revision and license, and test before use.
