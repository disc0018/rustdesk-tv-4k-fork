# RustDesk TV 4K — experimental video path

**An unofficial RustDesk fork for using a remote desktop on Android TV and Fire TV, with an experimental video path designed for high-resolution TV output.**

[Deutsch](#deutsch) · [Technical details and build notes](ALPHA.md) · [Original RustDesk project](https://github.com/rustdesk/rustdesk)

## Why this fork?

On some TV devices, the Android interface renders at 1080p even though the TV can display 4K video. The regular RustDesk interface can therefore limit the resolution at which the remote image is drawn. This fork experiments with sending the decoded remote image directly to an Android video surface using MediaCodec, instead of drawing each image through the Flutter canvas. On compatible devices this can allow the video path to use a higher output resolution. **Actual 4K output depends on the device, display mode and connection; receiving a 4K stream alone does not prove that the screen is displaying 4K.**

RustDesk still supplies the remote desktop connection and input. This is not a Sunshine/Moonlight stream: the new part is how the Android client decodes and displays RustDesk's video. The original renderer remains available as a fallback.

## What is included?

- Experimental hardware decoding of H.264, H.265 and AV1 where the Android device supports it; fallback to the original renderer.
- Optional display of sender encoding and receiver decoding status as HW, SW or unknown when the information is available. Sender status requires a compatible sender; unknown is not a hardware/software diagnosis.
- Android TV launcher entry, a workaround for the German physical `<|>` key, and TV-oriented menu controls.
- Separate experimental Linux VA-API sender patches; they are not applied by default.

## Alpha status

A Fire TV Stick 4K Max and a TCL Google TV have displayed remote video using hardware decoding. An optimized 32-bit test build is running on the TCL. An earlier ARM64 build was also tested on a Motorola Razr 50 Ultra. Devices, codecs and resolutions still need broader testing; physical 4K output on every tested TV has not been established.

On the TCL, switching codecs during a session can overflow the video queue and cause a software fallback. Reconnecting restored hardware decoding in our tests. The FPS display can also undercount on this device. These are experimental builds, not an official RustDesk release. No alpha binaries are publicly released yet; upstream RustDesk downloads do not contain these changes. See [ALPHA.md](ALPHA.md) for precise test results, limitations and build information.

## Deutsch

**Ein inoffizieller RustDesk-Fork für Android TV und Fire TV mit einem experimentellen Videopfad für hochauflösende TV-Ausgabe.**

Manche Fernseher und TV-Sticks stellen ihre Android-Oberfläche nur in Full HD dar, obwohl sie 4K-Videos ausgeben können. Die normale RustDesk-Oberfläche kann dadurch die Darstellung des entfernten Desktops begrenzen. Unser Ansatz gibt das empfangene Bild über eine Android-Videofläche und den Hardware-Decoder aus, statt es über die Flutter-Oberfläche zu zeichnen. So kann auf geeigneten Geräten eine höhere Ausgabeauflösung möglich werden. **Ob tatsächlich 4K am Bildschirm ankommt, hängt vom Gerät und Anzeigemodus ab und muss separat geprüft werden.**

Die Verbindung und Bedienung bleiben RustDesk. Es ist kein Sunshine-/Moonlight-Stream; geändert wird die Darstellung des RustDesk-Videos auf Android. Die bisherige Darstellung bleibt als Rückfallmöglichkeit erhalten.

Zusätzlich enthält der Fork eine experimentelle HW-/SW-Anzeige für Sender und Empfänger, TV-Menüanpassungen und eine Korrektur für die deutsche `<|>`-Taste. Separate Linux-VA-API-Patches für den Sender sind ebenfalls enthalten.

**Stand:** Hardware-Wiedergabe wurde auf Fire TV und TCL Google TV getestet. Auf dem TCL kann der Codecwechsel während der Sitzung noch auf Software zurückfallen; erneutes Verbinden half im Test. Eine ältere ARM64-Version lief auf dem Motorola Razr 50 Ultra. Die Ergebnisse und Einschränkungen stehen in [ALPHA.md](ALPHA.md). Fertige Alpha-Downloads sind noch nicht öffentlich verfügbar.

## Source and licence

This independent project is based on [RustDesk](https://github.com/rustdesk/rustdesk), developed by its respective contributors. It is not affiliated with or endorsed by the RustDesk project. The upstream [AGPL-3.0 licence](LICENCE) applies; the licence does not grant rights to upstream trademarks. The original README is preserved for reference in [README-UPSTREAM.md](README-UPSTREAM.md); its links and release downloads refer to upstream RustDesk, not this fork.
