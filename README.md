# RustDesk TV 4K — experimental video path

## Wozu ist diese Version?

**Ein hardwarebeschleunigter 4K-Remote-Desktop-Client für geeignete TV-Boxen und TV-Sticks: So kann ein Fernseher mit RustDesk als Thin Client für einen entfernten Rechner dienen. Der Client macht die vorhandene Hardware-Decodierung von Fire TV 4K und Google TV für RustDesk nutzbar – abhängig von Gerät und unterstütztem Codec.**

Einige Google-TV- und Fire-TV-Geräte können 4K-Videos abspielen, stellen ihre Apps aber nur in Full HD dar. Der normale RustDesk-Client zeichnet den entfernten Bildschirm über diese App-Oberfläche. Auf solchen Geräten kann der Desktop deshalb nicht in echtem 4K angezeigt werden – selbst wenn der entfernte Rechner 4K sendet.

Unsere experimentelle Version nutzt stattdessen einen eigenen Videoausgang mit Hardware-Decodierung, ähnlich wie Moonlight. So soll die 4K-Fähigkeit geeigneter TV-Geräte auch für den entfernten Desktop nutzbar werden. H.264, H.265 und AV1 werden auf unterstützter Hardware verwendet. **Welche Geräte tatsächlich 4K ausgeben, muss noch einzeln getestet werden.**

Mit einer Bluetooth-Tastatur und einer Maus kann eine geeignete TV-Box so als einfacher Arbeitsplatz für einen entfernten Rechner dienen; die Unterstützung hängt vom jeweiligen Gerät und seiner Android-Version ab.

**Getestete AV1-Hardware-Decodierung:** Amazon Fire TV Stick 4K Max (2. Generation) und TCL 43T7B mit Google TV. Bei beiden Geräten wurde ein RustDesk-AV1-Stream über den Hardware-Decoder wiedergegeben. Der Codecwechsel während einer laufenden Sitzung bereitet auf dem TCL noch Probleme; eine native 4K-Ausgabe am Bildschirm ist separat zu prüfen.

Die **64-Bit-ARM-Version** wurde außerdem auf einem Motorola Razr 50 Ultra mit AV1 getestet. Dabei kam eine frühere Testversion zum Einsatz; die neueste ARM64-Alpha ist auf diesem Gerät noch nicht erneut geprüft.

Die Version ist eine unabhängige Alpha und kein offizielles RustDesk-Release. Fertige Alpha-Downloads sind noch nicht öffentlich verfügbar.

**An unofficial RustDesk fork for using a remote desktop on Android TV and Fire TV, with an experimental video path designed for high-resolution TV output.**

[Deutsch](#deutsch) · [Technical details and build notes](ALPHA.md) · [Original RustDesk project](https://github.com/rustdesk/rustdesk)

## Why this fork?

RustDesk's existing Android client draws the remote desktop through the Flutter canvas rather than using a dedicated native video surface like streaming clients such as Moonlight. On some platforms this path may not benefit from hardware decoding in the same way. On some Google TV and Fire TV devices, the Android interface is rendered at 1080p even when the device can output 4K video. On those devices, a desktop drawn through that 1080p interface cannot be displayed in native 4K detail, even if the incoming stream is 4K.

This fork adds an experimental native Android video surface and uses MediaCodec to decode H.264, H.265 and AV1 in hardware where supported. This makes the hardware video path available to RustDesk's remote desktop and can allow a higher output resolution on compatible TVs. **Hardware decoding and actual 4K output depend on the device, codec and display mode; receiving a 4K stream alone does not prove that the screen is displaying 4K.**

RustDesk still supplies the remote desktop connection and input. This is not a Sunshine/Moonlight stream: the new part is how the Android client decodes and displays RustDesk's video. The original renderer remains available as a fallback.

## Sender compatibility and AMD Linux

The TV client can connect to an ordinary RustDesk sender; installing our sender changes is not required for the TV video path. The sender still decides how to encode video. Our optional sender-status extension adds the information needed for the TV overlay to distinguish HW/HW, SW/HW and other combinations; with an unmodified sender, its encoder status may be unknown.

In a Windows test with an AMD GPU, H.265 hardware encoding worked with a 4K source in the normal RustDesk sender. Our Windows sender change was made to report the encoder status to the client, not to enable H.265. AV1 hardware encoding under Windows remains untested.

During testing on our AMD Ryzen AI Max+ 395 Ubuntu system, the normal RustDesk Linux sender did not use the GPU's AV1 hardware encoder even though the hardware supports it. With our separate experimental VA-API patches, that system successfully sent H.265 and AV1 using hardware encoding. We tested 4K source streams with H.264, H.265 and AV1; the 4K tests do not by themselves establish native 4K output on the TV. This is an observation about our configuration, not a claim about every RustDesk version or Linux setup. The patches are optional, are not enabled by default, and do not yet have a fully reproducible portable build. See [the Linux sender patch notes](patches/linux-vaapi/README.md).

## What is included?

- Experimental hardware decoding of H.264, H.265 and AV1 where the Android device supports it; fallback to the original renderer.
- Optional display of sender encoding and receiver decoding status as HW, SW or unknown when the information is available. Sender status requires a compatible sender; unknown is not a hardware/software diagnosis.
- Android TV launcher entry, a workaround for the German physical `<|>` key, and TV-oriented menu controls.
- Separate experimental Linux VA-API sender patches; they are not applied by default.

## Alpha status

An Amazon Fire TV Stick 4K Max (2nd generation) and a TCL 43T7B Google TV have displayed RustDesk AV1 video using hardware decoding. An optimized 32-bit test build is running on the TCL. An earlier ARM64 build was also tested with AV1 on a Motorola Razr 50 Ultra; the latest ARM64 alpha has not yet been retested there. Devices, codecs and resolutions still need broader testing; physical 4K output on every tested TV has not been established.

On the TCL, switching codecs during a session can overflow the video queue and cause a software fallback. Reconnecting restored hardware decoding in our tests. The FPS display can also undercount on this device. These are experimental builds, not an official RustDesk release. No alpha binaries are publicly released yet; upstream RustDesk downloads do not contain these changes. See [ALPHA.md](ALPHA.md) for precise test results, limitations and build information.

## Deutsch

**Ein inoffizieller RustDesk-Fork für Android TV und Fire TV mit einem experimentellen Videopfad für hochauflösende TV-Ausgabe.**

Der bisherige Android-Client von RustDesk zeichnet den entfernten Desktop über den Flutter-Canvas. Er verwendet dafür keine eigene native Videofläche wie etwa der Streaming-Client Moonlight. Auf manchen Plattformen kann dieser Darstellungsweg die Hardware-Decodierung nicht auf die gleiche Weise nutzen. Bei einigen Google-TV- und Fire-TV-Geräten wird die Android-Oberfläche nur in Full HD dargestellt, obwohl das Gerät 4K-Videos ausgeben kann. Auf diesen Geräten ist eine native 4K-Darstellung des über die Full-HD-Oberfläche gezeichneten Desktops nicht möglich – auch dann nicht, wenn der empfangene Stream bereits 4K hat.

Unser Fork ergänzt eine experimentelle native Android-Videofläche und nutzt MediaCodec, um H.264, H.265 und AV1 auf unterstützten Geräten per Hardware zu decodieren. Damit steht RustDesk der Hardware-Videopfad zur Verfügung; auf geeigneten Fernsehern kann das eine höhere Ausgabeauflösung ermöglichen. **Ob Hardware-Decodierung und tatsächliche 4K-Ausgabe funktionieren, hängt von Gerät, Codec und Anzeigemodus ab und muss separat geprüft werden.**

Die Verbindung und Bedienung bleiben RustDesk. Es ist kein Sunshine-/Moonlight-Stream; geändert wird die Darstellung des RustDesk-Videos auf Android. Die bisherige Darstellung bleibt als Rückfallmöglichkeit erhalten.

**Sender und AMD unter Linux:** Der TV-Client funktioniert grundsätzlich auch mit einem normalen RustDesk-Sender; unsere Senderänderungen sind für den TV-Videopfad nicht erforderlich. Der Sender entscheidet weiterhin über die Codierung. Unsere optionale Erweiterung übermittelt zusätzlich den Encoderstatus für Anzeigen wie `HW/HW` oder `SW/HW`; bei einem unveränderten Sender kann dieser Status unbekannt bleiben.

In einem Windows-Test mit einer AMD-GPU lief H.265 mit einer 4K-Quelle bereits im normalen RustDesk-Sender mit Hardware-Encoding. Unsere Windows-Anpassung ergänzt die Übermittlung des Encoderstatus für die Anzeige; sie war für H.265 nicht erforderlich. AV1-Hardware-Encoding unter Windows ist noch nicht getestet.

Bei unserem AMD Ryzen AI Max+ 395 unter Ubuntu fiel uns auf, dass der normale RustDesk-Linux-Sender den vorhandenen AV1-Hardware-Encoder nicht nutzte, obwohl die GPU AV1-Encoding unterstützt. Mit separaten experimentellen VA-API-Patches konnten wir auf diesem System H.265 und AV1 per Hardware senden. Wir haben H.264, H.265 und AV1 jeweils mit einer 4K-Quelle getestet; das allein belegt noch keine native 4K-Ausgabe am Fernseher. Das ist eine Beobachtung unserer Konfiguration und keine Aussage über jede RustDesk-Version oder jedes Linux-System. Die Patches sind optional und nicht standardmäßig aktiviert; Details stehen in den [Linux-Sender-Hinweisen](patches/linux-vaapi/README.md).

Zusätzlich enthält der Fork eine experimentelle HW-/SW-Anzeige für Sender und Empfänger sowie TV-Menüanpassungen. Für physische Tastaturen gibt es eine Korrektur für die deutsche `<|>`-Taste; optional kann die Menü-Taste als Super-Taste an den entfernten Rechner gesendet werden. Tasten, die das TV-Betriebssystem abfängt, erreichen die App gegebenenfalls nicht. Separate Linux-VA-API-Patches für den Sender sind ebenfalls enthalten.

**Stand:** Hardware-Wiedergabe wurde auf Fire TV und TCL Google TV getestet. Auf dem TCL kann der Codecwechsel während der Sitzung noch auf Software zurückfallen; erneutes Verbinden half im Test. Eine ältere ARM64-Version lief auf dem Motorola Razr 50 Ultra. Die Ergebnisse und Einschränkungen stehen in [ALPHA.md](ALPHA.md). Fertige Alpha-Downloads sind noch nicht öffentlich verfügbar.

## Source and licence

This independent project is based on [RustDesk](https://github.com/rustdesk/rustdesk), developed by its respective contributors. It is not affiliated with or endorsed by the RustDesk project. The upstream [AGPL-3.0 licence](LICENCE) applies; the licence does not grant rights to upstream trademarks. The original README is preserved for reference in [README-UPSTREAM.md](README-UPSTREAM.md); its links and release downloads refer to upstream RustDesk, not this fork.
