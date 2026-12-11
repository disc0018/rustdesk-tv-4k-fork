package com.carriez.flutter_hbb;

import android.media.MediaCodec;
import android.media.MediaFormat;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Surface;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.concurrent.atomic.AtomicBoolean;

/** Experimental decoder primitive; it is not connected to a RustDesk session. */
public final class TvSurfaceDecoder implements AutoCloseable {
    public enum Result { QUEUED, NEED_KEY_FRAME, BACKPRESSURE, FAILED }

    private MediaCodec codec;
    private boolean needKeyFrame = true;
    private long lastPresentationUs = -1;
    private boolean loggedOutput;
    private long outputCount;
    private final AtomicBoolean loggedRendered = new AtomicBoolean();

    public String decoderName() { return codec == null ? "" : codec.getName(); }
    public long outputCount() { return outputCount; }
    // Android's codec classification is available from API 29. Do not infer
    // hardware acceleration from a codec name or a successful initialization.
    public String decoderKind() {
        if (codec == null || Build.VERSION.SDK_INT < 29) return "unknown";
        try {
            if (codec.getCodecInfo().isHardwareAccelerated()) return "hardware";
            if (codec.getCodecInfo().isSoftwareOnly()) return "software";
        } catch (RuntimeException ignored) { }
        return "unknown";
    }

    /** All calls, including close, must be serialized by the caller. */
    public boolean start(String mime, int width, int height, Surface surface) {
        return start(mime, width, height, surface, null);
    }

    public boolean start(String mime, int width, int height, Surface surface, Runnable onRendered) {
        if (mime == null || width <= 0 || height <= 0) return false;
        return start(MediaFormat.createVideoFormat(mime, width, height), surface, onRendered);
    }

    /** A MediaExtractor format may contain codec-specific data needed by HEVC. */
    public boolean start(MediaFormat format, Surface surface) {
        return start(format, surface, null);
    }

    public boolean start(MediaFormat format, Surface surface, Runnable onRendered) {
        close();
        if (format == null || !format.containsKey(MediaFormat.KEY_MIME) ||
                !format.containsKey(MediaFormat.KEY_WIDTH) || !format.containsKey(MediaFormat.KEY_HEIGHT)) {
            return false;
        }
        String mime = format.getString(MediaFormat.KEY_MIME);
        int width = format.getInteger(MediaFormat.KEY_WIDTH);
        int height = format.getInteger(MediaFormat.KEY_HEIGHT);
        if ((!"video/av01".equals(mime) && !"video/hevc".equals(mime) && !"video/avc".equals(mime)) ||
                width <= 0 || height <= 0 || surface == null || !surface.isValid()) {
            return false;
        }
        try {
            codec = MediaCodec.createDecoderByType(mime);
            codec.configure(format, surface, null, 0);
            if (onRendered != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                codec.setOnFrameRenderedListener((decoder, pts, time) -> {
                            if (loggedRendered.compareAndSet(false, true))
                                Log.i("RustDeskTvProbe", "decoder rendered callback");
                            onRendered.run();
                        },
                        new Handler(Looper.getMainLooper()));
            }
            codec.start();
            return true;
        } catch (IOException | RuntimeException e) {
            close();
            return false;
        }
    }

    /** presentationUs is caller-normalized local time; buffers must be whole codec access units. */
    public Result submit(byte[] data, boolean keyFrame, long presentationUs) {
        if (codec == null || data == null || data.length == 0 || presentationUs < 0) {
            return Result.FAILED;
        }
        if (needKeyFrame && !keyFrame) return Result.NEED_KEY_FRAME;
        if (presentationUs <= lastPresentationUs) return Result.FAILED;
        try {
            int index = codec.dequeueInputBuffer(0);
            if (index < 0) return Result.BACKPRESSURE;
            ByteBuffer input = codec.getInputBuffer(index);
            if (input == null || data.length > input.capacity()) {
                close();
                return Result.FAILED;
            }
            input.clear();
            input.put(data);
            codec.queueInputBuffer(index, 0, data.length, presentationUs, 0);
            lastPresentationUs = presentationUs;
            needKeyFrame = false;
            return Result.QUEUED;
        } catch (RuntimeException e) {
            close();
            return Result.FAILED;
        }
    }

    /** Release ready output to the surface; a released buffer is not proof of presentation. */
    public boolean drain() {
        if (codec == null) return false;
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        try {
            for (int i = 0; i < 16; i++) {
                int index = codec.dequeueOutputBuffer(info, 0);
                if (index == MediaCodec.INFO_TRY_AGAIN_LATER) return true;
                if (index >= 0) {
                    codec.releaseOutputBuffer(index, true);
                    outputCount++;
                    if (!loggedOutput) {
                        loggedOutput = true;
                        Log.i("RustDeskTvProbe", "decoder released first output");
                    }
                }
            }
            return true;
        } catch (RuntimeException e) {
            close();
            return false;
        }
    }

    @Override public void close() {
        if (codec != null) {
            try { codec.stop(); } catch (IllegalStateException ignored) { }
            try { codec.release(); } catch (IllegalStateException ignored) { }
            codec = null;
        }
        needKeyFrame = true;
        lastPresentationUs = -1;
        loggedOutput = false;
        loggedRendered.set(false);
    }
}
