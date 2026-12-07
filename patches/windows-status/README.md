# Windows x86-64 sender alpha

The Windows alpha sender is an unsigned portable build of the TV encoder-status
experiment. It does not add H.265 or AV1 hardware encoding to RustDesk. Its
optional `tv-encoder-status` feature reports whether the active sender encoder
is hardware or software to a compatible TV client; an unmodified client can
continue to connect normally.

The build used the same application source and generated bridge files as
public revision `204b47935`. The private CI revision added only the reference
workflow included here as `build-reference.yml`. It used Windows Server 2022,
Rust 1.75, Flutter 3.24.5, vcpkg revision
`9e593bb18ea69cc5095e012465dcd675a822ed0d` and Rust features
`tv-encoder-status,hwcodec,vram,flutter`. The workflow runs
`build.py --portable --flutter --skip-portable-pack --hwcodec --vram` with
`TV_ENCODER_STATUS=1`. It also fetches the RustDesk custom Flutter engine as
specified in the workflow; external releases and toolchains can change, so
this is not a guarantee of byte-for-byte reproducibility.

The recorded vcpkg build log identifies FFmpeg 7.1.1 with the `amf`, `nvcodec`
and `qsv` features; its configure options include `--enable-gpl` and do not
include `--enable-nonfree`. The sender package includes FFmpeg licence texts
and dependency notices; the complete third-party licence review remains open.

The exact Windows alpha was installed on the test laptop and a TV client
connected to it. Hardware/software status is sent with video frames and may
remain unknown until frames arrive. It has not been tested across Intel GPUs
or on every Windows configuration. The portable app may use the existing
RustDesk configuration and service; do not overwrite a working installation
without an independent access route and a backup.
