pub mod config;
pub mod fs;
pub mod keyboard;
pub mod platform;
pub mod protos;

pub use protos::message as message_proto;

#[cfg(test)]
mod tv_encoder_protocol_tests {
    use super::message_proto::VideoFrame;
    use protobuf::Message;

    #[test]
    fn encoder_status_is_optional_and_roundtrips() {
        // display=2 is valid wire data from the pre-extension schema.
        let legacy_wire = [0x70, 0x02];
        let legacy = VideoFrame::parse_from_bytes(&legacy_wire).unwrap();
        assert_eq!(legacy.display, 2);
        assert_eq!(legacy.tv_encoder_kind, 0);
        let old_frame = VideoFrame::new();
        let old_wire = old_frame.write_to_bytes().unwrap();
        assert_eq!(VideoFrame::parse_from_bytes(&old_wire).unwrap().tv_encoder_kind, 0);
        for kind in [1, 2, 99] {
            let mut frame = VideoFrame::new();
            frame.tv_encoder_kind = kind;
            assert_eq!(VideoFrame::parse_from_bytes(&frame.write_to_bytes().unwrap()).unwrap().tv_encoder_kind, kind);
        }
    }
}
