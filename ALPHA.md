# RustDesk TV video path: source alpha

This is an experimental source alpha based on RustDesk 1.5.3. It explores a
hardware-decoded Android video surface for remote desktops. It is not an
official RustDesk release or a production-ready build. Experimental Android
APKs are available in the [alpha release](https://github.com/disc0018/rustdesk-tv-4k-fork/releases/tag/v0.1.0-alpha.1).

## Scope

- Android test client: an opt-in MediaCodec surface path for H.264, H.265 and
  AV1, with the existing software renderer as fallback. The Android test
  application uses a separate package ID. Availability depends on the device,
  decoder, codec, resolution and Android version.
- The optional `tv-encoder-status` feature adds an experimental per-frame
  encoder-status field. Clients display unknown when the sender cannot report
  its active encoder. This protocol extension is not an upstream standard.
- `patches/linux-vaapi/` contains separate experimental Linux sender patches
  and their dependency patch. They are **not applied by default** to this
  Android-focused source tree. Read that directory's README before building.
- The Android test client includes a physical ISO keyboard workaround for
  scan code 86 (the German `<|>` key), preserving the separate `#` key. An
  optional `TV_MENU_SUPER_TEST` mapping lets the physical Menu key send Super
  to the remote desktop where the TV OS intercepts the usual Super key. TV
  menu visibility changes are included. Keys intercepted by the TV OS before
  reaching the app cannot be forwarded by this mapping.
- The separate test app declares an Android TV launcher activity and banner so
  compatible TV launchers can list it as `RustDesk TV Test`.
- The separate test app can be built in optimized mode using the test build
  property. This variant uses a local debug signing key and is experimental;
  it is not an official release. JNI callback names are retained through R8.

## Observed tests and limits

- Fire TV Stick 4K Max (2nd generation, 32-bit ARM): H.264, H.265 and AV1 hardware decoding
  and remote desktop sessions were tested; source resolution and physical
  output resolution must be measured independently.
- TCL 43T7B Google TV (32-bit ARM, Realtek decoder): 4K AV1 and H.265 hardware
  decoding worked after reconnecting. A live codec switch can fill the
  compressed-frame queue and cause a software fallback; reconnecting has
  restored hardware decoding in testing.
- Motorola Razr 50 Ultra (ARM64): the optimized alpha was reported by the user
  to run on the device. An earlier debug APK was also reported to work with
  AV1, including a live codec switch; that earlier build does not contain every
  change in this source snapshot.
- An experimental Linux AMD sender was observed encoding AV1 and H.265 through
  VA-API. Other Linux GPU vendors and Windows sender combinations need testing.
- On the TCL, render callbacks undercount displayed frames. The FPS overlay is
  therefore unreliable; `?` for the sender indicates missing or unavailable
  status rather than proof of software encoding. 6K source dimensions caused
  a hardware decoder failure in testing.
- There is no claim of broad device coverage, endurance, multi-session or
  security validation. Test with noncritical systems and keep a working
  alternative remote-access path.

## Building and feedback

The preserved upstream [build instructions](README-UPSTREAM.md#build) remain the starting point. The
test application uses the `tv4ktest` Android source set and the optional
`tv-bridge-test` feature. The experimental build switches and examples are
documented in `flutter/android/app/src/tv4ktest/README.md`. Android 32-bit ARM
and ARM64 must be built and tested separately. The source alpha does not yet
provide a complete reproducible, cross-platform release build recipe.

For this alpha the generated Flutter-Rust bridge files are included so that
the tested bridge is available to clean checkouts; they correspond to the
checked-in `src/flutter_ffi.rs`. They were produced using the existing
development toolchain and copied into the build, not regenerated during the
alpha build. Set `TV_ENCODER_STATUS=1` when using `build.py` to compile the
optional sender-status feature.

The verified Android debug builds used Rust 1.75.0, cargo-ndk 3.1.2, Flutter
3.24.5/Dart 3.5.4, Android NDK 28.2.13676358, and vcpkg revision
`9e593bb18`. They used Rust features `flutter,hwcodec,tv-bridge-test,tv-encoder-status`
and the Flutter flags `TV_SURFACE_TEST`, `TV_SURFACE_HYBRID`,
`TV_SURFACE_AV1_TEST`, `TV_SURFACE_FAST_TEST`, `TV_MENU_SUPER_TEST` and
`TV_MENU_FADE_TEST`. The build environment had separate preinstalled vcpkg
dependencies for ARMv7 and ARM64, and copied each target's native library and
NDK `libc++_shared.so` into the corresponding Android `jniLibs` directory.
Do not treat these details alone as a complete clean-room build recipe.
An optimized ARMv7 test build using the same native libraries was also tested
on the TCL: a MediaCodec-rendered remote image was observed and the software
decoder paused. Memory figures depend on workload and runtime state.

Please report device model, Android and app versions, sender OS and GPU, codec,
resolution, transport, whether the issue occurs after a fresh connection or a
live switch, and relevant sanitized logs. Do not include passwords, server
keys, public IP addresses, personal information or session content.

The upstream project's [AGPL-3.0 license](LICENCE) applies. This source alpha
does not grant any rights to upstream names, logos or trademarks.
