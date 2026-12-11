package com.carriez.flutter_hbb;

import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import androidx.annotation.Keep;
import ffi.FFI;
import io.flutter.plugin.common.MethodChannel;
import io.flutter.plugin.platform.PlatformView;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/** Experimental single-session frame mirror. Flutter's original renderer remains active. */
public final class TvSurfaceBridge implements PlatformView, SurfaceHolder.Callback {
    // At UHD a still-running software fallback may need several seconds to
    // reach the refresh keyframe. The Flutter image stays visible while waiting.
    private static final long FIRST_FRAME_TIMEOUT_MS = 15_000;
    @Keep private static boolean nativeRegister(TvSurfaceBridge sink, String session, int display, String peer, boolean av1HardwareTest, boolean fastTest) {
        return FFI.INSTANCE.tvSurfaceRegister(sink, session, display, peer, av1HardwareTest, fastTest);
    }
    @Keep private static void nativeUnregister(TvSurfaceBridge sink) { FFI.INSTANCE.tvSurfaceUnregister(sink); }
    @Keep private static void nativeSetPresented(TvSurfaceBridge sink, boolean presented) { FFI.INSTANCE.tvSurfaceSetPresented(sink, presented); }
    @Keep private static void nativeReportHealthy(TvSurfaceBridge sink, boolean healthy) { FFI.INSTANCE.tvSurfaceReportHealthy(sink, healthy); }
    @Keep private static void nativeCountRendered(TvSurfaceBridge sink) { FFI.INSTANCE.tvSurfaceCountRendered(sink); }
    static void nativeInjectTestFrame(int codec, byte[] bytes, boolean key, long ptsMs) { FFI.INSTANCE.tvSurfaceInjectTestFrame(codec, bytes, key, ptsMs); }
    private static final class Frame {
        final int codec;
        final byte[] bytes;
        final boolean key;
        final long ptsMs;
        Frame(int codec, byte[] bytes, boolean key, long ptsMs) {
            this.codec = codec; this.bytes = bytes; this.key = key; this.ptsMs = ptsMs;
        }
    }

    private final SurfaceView view;
    private final MethodChannel channel;
    private final int viewId;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final String session;
    private final String peer;
    private final int display;
    private final int width;
    private final int height;
    private final boolean av1Test;
    private final boolean fastTest;
    // Codec replacement can block the decoder thread while the sender still
    // transmits at its previous rate. Keep a bounded burst buffer; overflow
    // fails closed rather than silently dropping dependent compressed frames.
    private static final int FRAME_QUEUE_CAPACITY = 16;
    private final ArrayBlockingQueue<Frame> queue = new ArrayBlockingQueue<>(FRAME_QUEUE_CAPACITY);
    @Keep private final AtomicBoolean stopped = new AtomicBoolean(true);
    private final AtomicBoolean failed = new AtomicBoolean(false);
    private final AtomicBoolean presented = new AtomicBoolean(false);
    private final AtomicBoolean seenSupportedFrame = new AtomicBoolean(false);
    private final AtomicLong lastRenderedMs = new AtomicLong();
    private final AtomicLong lastInputMs = new AtomicLong();
    private final AtomicLong receivedFrames = new AtomicLong();
    private final AtomicLong receivedBytes = new AtomicLong();
    private final AtomicLong renderedFrames = new AtomicLong();
    @Keep private final AtomicLong decoderGeneration = new AtomicLong();
    private final AtomicBoolean registered = new AtomicBoolean(false);
    private final AtomicBoolean disposed = new AtomicBoolean(false);
    private Thread worker;

    TvSurfaceBridge(Context context, MethodChannel channel, int viewId, String session, int display, int width, int height) {
        this(context, channel, viewId, session, display, width, height, "", false, false);
    }
    TvSurfaceBridge(Context context, MethodChannel channel, int viewId, String session, int display, int width, int height, String peer, boolean av1Test, boolean fastTest) {
        this.channel = channel; this.viewId = viewId; this.session = session; this.display = display; this.width = width; this.height = height;
        this.av1Test = av1Test;
        this.fastTest = fastTest;
        this.peer = peer;
        view = new SurfaceView(context);
        view.getHolder().addCallback(this);
    }

    @Override public View getView() { return view; }
    @Override public void dispose() { disposed.set(true); stop(); }
    @Override public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        if (channel == null) {
            android.graphics.Rect surface = holder.getSurfaceFrame();
            android.view.Display display = view.getDisplay();
            String mode = display == null ? "unknown" :
                    display.getMode().getPhysicalWidth() + "x" + display.getMode().getPhysicalHeight();
            Log.i("RustDeskTvProbe", "surface=" + surface.width() + "x" + surface.height() +
                    " view=" + view.getWidth() + "x" + view.getHeight() + " displayMode=" + mode);
        }
    }

    @Override public void surfaceCreated(SurfaceHolder holder) {
        if (Build.VERSION.SDK_INT < 23 || worker != null || failed.get()) { fail(); return; }
        stopped.set(false);
        boolean allowAv1Test = av1Test && hasHardwareAv1();
        if (av1Test) Log.i("RustDeskTvProbe", "AV1 hardware test available=" + allowAv1Test);
        if (!nativeRegister(this, session, display, peer, allowAv1Test, fastTest)) { fail(); return; }
        registered.set(true);
        worker = new Thread(() -> runDecoder(holder), "rustdesk-tv-surface");
        worker.start();
        notifyFlutter("ready");
    }

    private static boolean hasHardwareAv1() {
        if (Build.VERSION.SDK_INT < 29) return false;
        try {
            for (android.media.MediaCodecInfo info :
                    new android.media.MediaCodecList(android.media.MediaCodecList.REGULAR_CODECS).getCodecInfos()) {
                if (info.isEncoder() || info.isSoftwareOnly()) continue;
                for (String type : info.getSupportedTypes())
                    if ("video/av01".equalsIgnoreCase(type)) return true;
            }
        } catch (RuntimeException ignored) { }
        return false;
    }

    @Override public void surfaceDestroyed(SurfaceHolder holder) {
        stop();
        if (!disposed.get()) fail();
    }

    private void stop() {
        synchronized (decoderGeneration) {
            stopped.set(true);
            decoderGeneration.incrementAndGet();
            if (fastTest) nativeSetPresented(this, false);
            registered.set(false);
            nativeUnregister(this);
            queue.clear();
        }
    }

    private void fail() { fail("lifecycle"); }
    private void fail(String reason) {
        synchronized (decoderGeneration) {
            if (failed.compareAndSet(false, true)) {
                Log.i("RustDeskTvProbe", "bridge failure=" + reason);
                stopped.set(true);
                decoderGeneration.incrementAndGet();
                if (fastTest) nativeSetPresented(this, false);
                main.post(() -> { nativeUnregister(this); notifyFlutter("failed", null, reason); });
            }
        }
    }

    private void notifyFlutter(String event) { notifyFlutter(event, null, null); }

    private void notifyFlutter(String event, String decoderKind) { notifyFlutter(event, decoderKind, null); }

    private void notifyFlutter(String event, String decoderKind, String reason) {
        main.post(() -> {
            if (("ready".equals(event) || "presented".equals(event)) && (stopped.get() || failed.get())) return;
            Log.i("RustDeskTvProbe", "bridge event=" + event);
            if (channel == null) {
                return;
            }
            Map<String, Object> args = new HashMap<>();
            args.put("session", session); args.put("display", display); args.put("viewId", viewId);
            if (decoderKind != null) args.put("decoderKind", decoderKind);
            if (reason != null) args.put("reason", reason);
            channel.invokeMethod(event, args, new io.flutter.plugin.common.MethodChannel.Result() {
                @Override public void success(Object result) { Log.i("RustDeskTvProbe", "flutter accepted event=" + event); }
                @Override public void error(String code, String message, Object details) { Log.i("RustDeskTvProbe", "flutter error event=" + event); }
                @Override public void notImplemented() { Log.i("RustDeskTvProbe", "flutter missing handler event=" + event); }
            });
        });
    }

    boolean isRegisteredForProbe() { return registered.get() && !stopped.get(); }

    // Called from Rust's video thread. Never waits for a decoder or the UI thread.
    @Keep public void onEncodedFrame(int codec, byte[] bytes, boolean key, long ptsMs) {
        if (stopped.get() || failed.get()) return;
        if (bytes == null || bytes.length == 0 || bytes.length > 8 * 1024 * 1024) { fail("invalid_frame"); return; }
        receivedFrames.incrementAndGet();
        receivedBytes.addAndGet(bytes.length);
        seenSupportedFrame.set(true);
        if (!queue.offer(new Frame(codec, bytes, key, ptsMs))) {
            Log.i("RustDeskTvProbe", "queue overflow depth=" + queue.size() + " codec=" + codec);
            fail("queue_full");
        }
    }

    @Keep public void onBridgeError() { fail("jni_error"); }
    @Keep public void onQueueOverflow() { fail("upstream_queue_overflow"); }
    @Keep public void onUnsupportedFrame() {
        // VP9 can arrive before AV1 negotiation completes. Only tear down if
        // this surface has already seen a supported stream and it then changes.
        if (seenSupportedFrame.get()) fail("unsupported_codec_switch");
    }

    @Keep private void onDecoderRendered(long generation, String decoderKind) {
        synchronized (decoderGeneration) {
            if (stopped.get() || decoderGeneration.get() != generation) return;
            renderedFrames.incrementAndGet();
            lastRenderedMs.set(SystemClock.uptimeMillis());
            if (presented.compareAndSet(false, true)) {
                if (fastTest) nativeSetPresented(this, true);
                notifyFlutter("presented", decoderKind);
            }
            if (fastTest) nativeCountRendered(this);
        }
    }

    private void runDecoder(SurfaceHolder holder) {
        TvSurfaceDecoder decoder = new TvSurfaceDecoder();
        int activeCodec = 0;
        long lastUs = -1;
        long inputBurstStartMs = 0;
        long statsAtMs = SystemClock.uptimeMillis();
        long prevReceived = 0, prevBytes = 0, prevOutput = 0, prevRendered = 0;
        // TCL Smart TV Pro experimental workaround: some Realtek builds
        // release output without delivering OnFrameRendered callbacks. Keep
        // this device-specific and mark presentation as unconfirmed.
        boolean tclProvisionalSurface = false;
        long firstUnconfirmedOutputMs = 0;
        long codecOutputStart = 0;
        long deadline = SystemClock.uptimeMillis() + FIRST_FRAME_TIMEOUT_MS;
        try {
            while (!stopped.get()) {
                Frame frame = queue.poll(10, TimeUnit.MILLISECONDS);
                if (activeCodec != 0 && !decoder.drain()) { fail("drain"); break; }
                if (!presented.get() && !tclProvisionalSurface && "Smart TV Pro".equals(Build.MODEL)
                        && "OMX.realtek.video.decoder".equals(decoder.decoderName())
                        && decoder.outputCount() > codecOutputStart) {
                    long outputNow = SystemClock.uptimeMillis();
                    if (firstUnconfirmedOutputMs == 0) firstUnconfirmedOutputMs = outputNow;
                    if (decoder.outputCount() - codecOutputStart >= 3 && outputNow - firstUnconfirmedOutputMs >= 1000) {
                        tclProvisionalSurface = true;
                        Log.i("RustDeskTvProbe", "TCL surface uncovered pending rendered callback");
                        notifyFlutter("provisional");
                    }
                }
                if (!presented.get() && SystemClock.uptimeMillis() > deadline) { fail("first_frame_timeout"); break; }
                long now = SystemClock.uptimeMillis();
                if (now - statsAtMs >= 5000) {
                    long rx = receivedFrames.get(), bytes = receivedBytes.get();
                    long output = decoder.outputCount(), rendered = renderedFrames.get();
                    Log.i("RustDeskTvProbe", "interval_ms=" + (now - statsAtMs) +
                            " encoded_frames=" + (rx - prevReceived) + " encoded_bytes=" + (bytes - prevBytes) +
                            " output_frames=" + (output - prevOutput) + " rendered_callbacks=" + (rendered - prevRendered));
                    if (fastTest) {
                        long rxDelta = rx - prevReceived, outputDelta = output - prevOutput, renderDelta = rendered - prevRendered;
                        nativeReportHealthy(this, rxDelta > 0 && outputDelta > 0 && renderDelta > 0 &&
                                outputDelta + 1 >= rxDelta && renderDelta + 1 >= outputDelta && queue.size() <= 1);
                    }
                    statsAtMs = now; prevReceived = rx; prevBytes = bytes; prevOutput = output; prevRendered = rendered;
                }
                if (presented.get() && TvSurfaceWatchdog.outputStalled(
                        now, lastRenderedMs.get(), lastInputMs.get(), inputBurstStartMs)) {
                    fail("output_stalled"); break;
                }
                if (frame == null) continue;
                if (frame.codec != activeCodec) {
                    tclProvisionalSurface = false;
                    firstUnconfirmedOutputMs = 0;
                    codecOutputStart = decoder.outputCount();
                    if (activeCodec != 0) {
                        // Keep the normal renderer available while replacing
                        // the decoder; only a newly presented frame can make
                        // the Surface authoritative again.
                        synchronized (decoderGeneration) {
                            presented.set(false);
                            decoderGeneration.incrementAndGet();
                            if (fastTest) nativeSetPresented(this, false);
                        }
                        lastRenderedMs.set(0);
                        lastInputMs.set(0);
                        inputBurstStartMs = 0;
                        deadline = SystemClock.uptimeMillis() + FIRST_FRAME_TIMEOUT_MS;
                        notifyFlutter("switching");
                    }
                    decoder.close(); activeCodec = 0; lastUs = -1;
                    if (!frame.key) { notifyFlutter("ready"); continue; }
                    String mime = frame.codec == 1 ? "video/av01" : frame.codec == 2 ? "video/hevc" : frame.codec == 3 ? "video/avc" : "";
                    long generation;
                    synchronized (decoderGeneration) {
                        if (stopped.get()) break;
                        generation = decoderGeneration.incrementAndGet();
                    }
                    final java.util.concurrent.atomic.AtomicReference<String> decoderKind =
                            new java.util.concurrent.atomic.AtomicReference<>("unknown");
                    if (!decoder.start(mime, width, height, holder.getSurface(),
                            () -> onDecoderRendered(generation, decoderKind.get()))) { fail("decoder_start"); break; }
                    decoderKind.set(decoder.decoderKind());
                    Log.i("RustDeskTvProbe", "bridge decoder=" + decoder.decoderName());
                    activeCodec = frame.codec;
                }
                long nowUs = SystemClock.uptimeMillis() * 1000;
                long timestampUs = Math.max(nowUs, lastUs + 1);
                TvSurfaceDecoder.Result result;
                // Codec startup can briefly hold all input buffers while its
                // first decoded frame is prepared. Give that bounded startup
                // more time; a presented steady-state stream still uses 100 ms.
                // The overall first-frame watchdog and bounded queue remain.
                long inputStartMs = SystemClock.uptimeMillis();
                long inputDeadline = presented.get()
                        ? inputStartMs + 100
                        : Math.min(deadline, inputStartMs + 1000);
                do {
                    result = decoder.submit(frame.bytes, frame.key, timestampUs);
                    if (result == TvSurfaceDecoder.Result.BACKPRESSURE) {
                        if (!decoder.drain()) { fail("drain_backpressure"); return; }
                        SystemClock.sleep(2);
                    }
                } while (!stopped.get() && result == TvSurfaceDecoder.Result.BACKPRESSURE &&
                        SystemClock.uptimeMillis() < inputDeadline);
                if (result != TvSurfaceDecoder.Result.QUEUED) { fail("submit_" + result.name()); break; }
                long submittedAt = SystemClock.uptimeMillis();
                inputBurstStartMs = TvSurfaceWatchdog.burstStart(
                        submittedAt, lastInputMs.get(), inputBurstStartMs);
                lastInputMs.set(submittedAt);
                lastUs = timestampUs;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            decoder.close();
        }
    }
}
