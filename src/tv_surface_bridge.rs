//! Optional Android-only encoded-frame mirror. The normal renderer stays active.
use base::message_proto::{video_frame, VideoFrame};
use jni::{
    objects::{GlobalRef, JClass, JObject, JString, JValue},
    sys::{jboolean, jint},
    JNIEnv, JavaVM,
};
use std::sync::{
    atomic::{AtomicBool, Ordering},
    Arc, Mutex,
};

struct Sink {
    vm: JavaVM,
    object: GlobalRef,
    session: String,
    peer: String,
    display: usize,
    av1_hardware_test: bool,
    fast_test: bool,
    #[cfg(feature = "tv-bridge-test")]
    ever_presented: AtomicBool,
}

lazy_static::lazy_static! {
    static ref SINK: Mutex<Option<Arc<Sink>>> = Mutex::new(None);
}
static ACTIVE: AtomicBool = AtomicBool::new(false);
#[cfg(feature = "tv-bridge-test")]
static PRESENTED: AtomicBool = AtomicBool::new(false);
#[cfg(feature = "tv-bridge-test")]
static HEALTHY_INTERVAL: AtomicBool = AtomicBool::new(false);
#[cfg(feature = "tv-bridge-test")]
static RENDERED_COUNT: std::sync::atomic::AtomicUsize = std::sync::atomic::AtomicUsize::new(0);

pub fn is_active() -> bool {
    ACTIVE.load(Ordering::Acquire)
}

#[cfg(feature = "tv-bridge-test")]
pub fn av1_test_for_peer(peer: &str) -> bool {
    SINK.lock().ok().and_then(|sink| sink.as_ref().map(|s|
        s.av1_hardware_test && !peer.is_empty() && s.peer == peer)).unwrap_or(false)
}

#[cfg(feature = "tv-bridge-test")]
pub fn fast_for_session(session: &str, display: usize) -> bool {
    SINK.lock().ok().and_then(|sink| sink.as_ref().map(|s|
        s.fast_test && s.session == session && s.display == display && PRESENTED.load(Ordering::Acquire))).unwrap_or(false)
}

// Mark a received codec transition before the replacement frame enters the
// worker queue. This prevents FPS feedback from restoring the old rate while
// the Java decoder is still initializing. A stale or unrelated sink is ignored.
#[cfg(feature = "tv-bridge-test")]
pub fn begin_codec_switch(session: &str, display: usize) -> bool {
    if let Ok(sink) = SINK.lock() {
        if sink.as_ref().map(|s| s.fast_test && s.session == session && s.display == display).unwrap_or(false)
            && PRESENTED.load(Ordering::Acquire) {
            PRESENTED.store(false, Ordering::Release);
            HEALTHY_INTERVAL.store(false, Ordering::Release);
            RENDERED_COUNT.store(0, Ordering::Release);
            return true;
        }
    }
    false
}

// After a Surface has presented once, a codec switch temporarily clears
// PRESENTED. Keep the software decoder paused until the replacement Surface
// presents or the bridge unregisters/fails; never apply this at cold start.
#[cfg(feature = "tv-bridge-test")]
pub fn fast_or_switching_for_session(session: &str, display: usize) -> bool {
    SINK.lock().ok().and_then(|sink| sink.as_ref().map(|s|
        s.fast_test && s.session == session && s.display == display &&
            crate::tv_rate_policy::keep_fast_during_switch(true, s.ever_presented.load(Ordering::Acquire)))).unwrap_or(false)
}

#[cfg(feature = "tv-bridge-test")]
pub fn fast_pending_for_session(session: &str, display: usize) -> bool {
    SINK.lock().ok().and_then(|sink| sink.as_ref().map(|s|
        s.fast_test && s.session == session && s.display == display && !PRESENTED.load(Ordering::Acquire))).unwrap_or(false)
}

#[cfg(feature = "tv-bridge-test")]
pub fn consume_healthy_interval(session: &str, display: usize) -> bool {
    SINK.lock().ok().and_then(|sink| sink.as_ref().map(|s|
        s.fast_test && s.session == session && s.display == display && PRESENTED.load(Ordering::Acquire)
            && HEALTHY_INTERVAL.swap(false, Ordering::AcqRel))).unwrap_or(false)
}

#[cfg(feature = "tv-bridge-test")]
pub fn take_rendered_count(session: &str, display: usize) -> Option<usize> {
    SINK.lock().ok().and_then(|sink| sink.as_ref().and_then(|s|
        (s.fast_test && s.session == session && s.display == display && PRESENTED.load(Ordering::Acquire))
            .then(|| RENDERED_COUNT.swap(0, Ordering::AcqRel))))
}

#[cfg(feature = "tv-bridge-test")]
#[no_mangle]
pub extern "system" fn Java_com_carriez_flutter_1hbb_TvSurfaceBridge_nativeCountRendered(
    env: JNIEnv, _class: JClass, object: JObject,
) {
    if let Ok(sink) = SINK.lock() {
        if sink.as_ref().map(|s| s.fast_test && env.is_same_object(s.object.as_obj(), &object).unwrap_or(false)).unwrap_or(false)
            && PRESENTED.load(Ordering::Acquire) {
            RENDERED_COUNT.fetch_add(1, Ordering::Relaxed);
        }
    }
}

#[cfg(feature = "tv-bridge-test")]
#[no_mangle]
pub extern "system" fn Java_com_carriez_flutter_1hbb_TvSurfaceBridge_nativeSetPresented(
    env: JNIEnv, _class: JClass, object: JObject, presented: jboolean,
) {
    if let Ok(sink) = SINK.lock() {
        if sink.as_ref().map(|s| s.fast_test && env.is_same_object(s.object.as_obj(), &object).unwrap_or(false)).unwrap_or(false) {
            if presented != 0 {
                if let Some(s) = sink.as_ref() { s.ever_presented.store(true, Ordering::Release); }
            }
            PRESENTED.store(presented != 0, Ordering::Release);
            if presented == 0 {
                HEALTHY_INTERVAL.store(false, Ordering::Release);
                RENDERED_COUNT.store(0, Ordering::Release);
            }
        }
    }
}

#[cfg(feature = "tv-bridge-test")]
#[no_mangle]
pub extern "system" fn Java_com_carriez_flutter_1hbb_TvSurfaceBridge_nativeReportHealthy(
    env: JNIEnv, _class: JClass, object: JObject, healthy: jboolean,
) {
    if let Ok(sink) = SINK.lock() {
        if sink.as_ref().map(|s| s.fast_test && env.is_same_object(s.object.as_obj(), &object).unwrap_or(false)).unwrap_or(false)
            && PRESENTED.load(Ordering::Acquire) && healthy != 0 {
            HEALTHY_INTERVAL.store(true, Ordering::Release);
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_carriez_flutter_1hbb_TvSurfaceBridge_nativeRegister(
    mut env: JNIEnv,
    _class: JClass,
    object: JObject,
    session: JString,
    display: jint,
    peer: JString,
    av1_hardware_test: jboolean,
    fast_test: jboolean,
) -> jboolean {
    if display < 0 {
        return 0;
    }
    let result = (|| -> jni::errors::Result<()> {
        let session: String = env.get_string(&session)?.into();
        let peer: String = env.get_string(&peer)?.into();
        if session.is_empty() {
            return Err(jni::errors::Error::NullPtr("session"));
        }
        let sink = Sink {
            vm: env.get_java_vm()?,
            object: env.new_global_ref(object)?,
            session,
            peer,
            display: display as usize,
            av1_hardware_test: av1_hardware_test != 0,
            fast_test: fast_test != 0,
            #[cfg(feature = "tv-bridge-test")]
            ever_presented: AtomicBool::new(false),
        };
        if let Ok(mut current) = SINK.lock() {
            if current.is_some() {
                return Err(jni::errors::Error::NullPtr("active sink"));
            }
            *current = Some(Arc::new(sink));
            ACTIVE.store(true, Ordering::Release);
            Ok(())
        } else {
            Err(jni::errors::Error::NullPtr("sink mutex"))
        }
    })();
    if result.is_ok() {
        1
    } else {
        0
    }
}

#[no_mangle]
pub extern "system" fn Java_com_carriez_flutter_1hbb_TvSurfaceBridge_nativeUnregister(
    env: JNIEnv,
    _class: JClass,
    object: JObject,
) {
    if let Ok(mut current) = SINK.lock() {
        if current
            .as_ref()
            .and_then(|sink| env.is_same_object(sink.object.as_obj(), &object).ok())
            .unwrap_or(false)
        {
            ACTIVE.store(false, Ordering::Release);
            #[cfg(feature = "tv-bridge-test")]
            { PRESENTED.store(false, Ordering::Release); HEALTHY_INTERVAL.store(false, Ordering::Release); RENDERED_COUNT.store(0, Ordering::Release); }
            *current = None;
        }
    }
}

pub fn forward(session: &str, display: usize, frame: &VideoFrame) {
    let (codec, frames) = match &frame.union {
        Some(video_frame::Union::Av1s(frames)) => (1, Some(frames)),
        Some(video_frame::Union::H265s(frames)) => (2, Some(frames)),
        Some(video_frame::Union::H264s(frames)) => (3, Some(frames)),
        Some(_) => (0, None),
        None => return,
    };
    let sink = {
        let Ok(current) = SINK.lock() else { return };
        let Some(sink) = current.as_ref() else { return };
        Arc::clone(sink)
    };
    if sink.session != session || sink.display != display {
        return;
    }
    let Ok(mut env) = sink.vm.attach_current_thread_as_daemon() else {
        return;
    };
    let Some(frames) = frames else {
        // A switch to a codec that this surface cannot render must tear down
        // the mirror; otherwise a previous AV1/HEVC frame can remain frozen.
        let _ = env.call_method(sink.object.as_obj(), "onUnsupportedFrame", "()V", &[]);
        if env.exception_check().unwrap_or(false) {
            let _ = env.exception_clear();
        }
        return;
    };
    for frame in &frames.frames {
        let result: jni::errors::Result<()> = env.with_local_frame(4, |env| {
            let data = if frame.data.len() > 8 * 1024 * 1024 {
                &[][..]
            } else {
                frame.data.as_ref()
            };
            let bytes = env.byte_array_from_slice(data)?;
            env.call_method(
                sink.object.as_obj(),
                "onEncodedFrame",
                "(I[BZJ)V",
                &[
                    JValue::Int(codec),
                    JValue::Object(bytes.as_ref()),
                    JValue::Bool(u8::from(frame.key)),
                    JValue::Long(frame.pts),
                ],
            )?;
            Ok(())
        });
        if result.is_err() {
            if env.exception_check().unwrap_or(false) {
                let _ = env.exception_clear();
            }
            let _ = env.call_method(sink.object.as_obj(), "onBridgeError", "()V", &[]);
            if env.exception_check().unwrap_or(false) {
                let _ = env.exception_clear();
            }
            break;
        }
    }
}

#[cfg(feature = "tv-bridge-test")]
pub fn fail_on_queue_overflow(session: &str, display: usize) {
    let sink = {
        let Ok(current) = SINK.lock() else { return };
        let Some(sink) = current.as_ref() else { return };
        if sink.session != session || sink.display != display { return; }
        Arc::clone(sink)
    };
    let Ok(mut env) = sink.vm.attach_current_thread_as_daemon() else { return };
    if env.call_method(sink.object.as_obj(), "onQueueOverflow", "()V", &[]).is_err()
        && env.exception_check().unwrap_or(false) {
        let _ = env.exception_clear();
    }
}

#[cfg(feature = "tv-bridge-test")]
#[no_mangle]
pub extern "system" fn Java_com_carriez_flutter_1hbb_TvSurfaceProbeActivity_nativeProbeState(
    _env: JNIEnv, _class: JClass,
) -> jint {
    let Ok(_sink) = SINK.lock() else { return -1 };
    (PRESENTED.load(Ordering::Acquire) as jint)
        | ((HEALTHY_INTERVAL.load(Ordering::Acquire) as jint) << 1)
        | ((RENDERED_COUNT.load(Ordering::Acquire).min(255) as jint) << 2)
}

#[cfg(feature = "tv-bridge-test")]
#[no_mangle]
pub extern "system" fn Java_com_carriez_flutter_1hbb_TvSurfaceProbeActivity_nativeProbeOverflow(
    mut env: JNIEnv, _class: JClass, session: JString,
) {
    let Ok(session) = env.get_string(&session) else { return };
    let session: String = session.into();
    fail_on_queue_overflow(&session, 0);
}

#[cfg(feature = "tv-bridge-test")]
#[no_mangle]
pub extern "system" fn Java_com_carriez_flutter_1hbb_TvSurfaceBridge_nativeInjectTestFrame(
    env: JNIEnv,
    _class: JClass,
    codec: jint,
    bytes: jni::objects::JByteArray,
    key: jboolean,
    pts_ms: jni::sys::jlong,
) {
    use base::message_proto::{EncodedVideoFrame, EncodedVideoFrames};
    let Ok(data) = env.convert_byte_array(bytes) else {
        return;
    };
    let packet = EncodedVideoFrame {
        data: data.into(),
        key: key != 0,
        pts: pts_ms,
        ..Default::default()
    };
    let frames = EncodedVideoFrames {
        frames: vec![packet].into(),
        ..Default::default()
    };
    let mut frame = VideoFrame::new();
    match codec {
        1 => frame.set_av1s(frames),
        2 => frame.set_h265s(frames),
        3 => frame.set_h264s(frames),
        _ => return,
    }
    forward("tv-synthetic-probe", 0, &frame);
}
