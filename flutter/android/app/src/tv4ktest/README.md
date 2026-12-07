# Android TV test application and probe

With `ORG_GRADLE_PROJECT_tv4kTest=true`, this source set creates a separately
named debug package. `TvSurfaceProbeActivity` decodes local synthetic 1080p
fixtures to a `SurfaceView`; it does not connect to RustDesk or exercise the
session bridge. Select AV1 with the `av1` boolean intent extra; HEVC is the
default. Codec capabilities and submitted-frame counts are logged under
`RustDeskTvProbe`, without frame contents or session data.

The two MP4 fixtures are synthetic FFmpeg `testsrc2` output (1920x1080,
5 fps, 1 second, YUV420). They can be regenerated with FFmpeg using
`-f lavfi -i 'testsrc2=size=1920x1080:rate=5:duration=1'`: for HEVC use
`-c:v libx265 -preset ultrafast -x265-params
'pools=2:frame-threads=1:keyint=5:min-keyint=5:bframes=0:log-level=error'
-pix_fmt yuv420p -tag:v hvc1`; for AV1 use `-c:v libaom-av1 -cpu-used 8
-row-mt 1 -threads 4 -lag-in-frames 0 -g 5 -pix_fmt yuv420p`. Write outputs
to the corresponding files in `assets/`.

The test source set can also be used for an optimized test APK when
`ORG_GRADLE_PROJECT_tv4kTest=true` is set. Both test variants use the separate
`.tv4ktest` application ID and the local Android debug signing key. The
optimized variant is not debuggable, but it is still an experimental alpha,
not an official signed release. JNI callback methods must remain available by
name after R8 shrinking; see `proguard-rules`.

The experimental session mirror is a separate build-time opt-in:
`--dart-define=TV_SURFACE_TEST=true`. Its fast path can pause redundant
software decoding after confirmed Surface presentation and resume it on
fallback. Real HEVC and AV1 sessions were tested on the Fire TV at 1080p;
codec switching, input handling, recovery under sustained load, and physical
4K presentation require further tests. Successful fixture playback alone is
not a RustDesk stream test.
