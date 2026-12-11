package com.carriez.flutter_hbb;

import android.app.Activity;
import android.content.res.AssetFileDescriptor;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.Window;
import ffi.FFI;
import java.nio.ByteBuffer;
import java.util.concurrent.atomic.AtomicBoolean;

/** Local synthetic video-to-Surface test. No RustDesk session or network is involved. */
public final class TvSurfaceProbeActivity extends Activity implements SurfaceHolder.Callback {
    private static final String TAG = "RustDeskTvProbe";
    private static int nativeProbeState() { return FFI.INSTANCE.tvSurfaceProbeState(); }
    private static void nativeProbeOverflow(String session) { FFI.INSTANCE.tvSurfaceProbeOverflow(session); }
    private final AtomicBoolean stopped = new AtomicBoolean(true);
    private Thread worker;
    private TvSurfaceBridge bridge;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (getIntent().getBooleanExtra("identity", false)) {
            System.loadLibrary("rustdesk");
            runIdentityTest();
            finish();
            return;
        }
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN |
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        if (getIntent().getBooleanExtra("jni", false)) {
            System.loadLibrary("rustdesk");
            stopped.set(false);
            bridge = new TvSurfaceBridge(this, null, -1, "tv-synthetic-probe", 0, 1920, 1080);
            setContentView(bridge.getView());
            worker = new Thread(this::injectSynthetic, "tv-jni-probe");
            worker.start();
            return;
        }
        SurfaceView view = new SurfaceView(this);
        view.getHolder().addCallback(this);
        setContentView(view);
    }

    private void runIdentityTest() {
        TvSurfaceBridge oldSink = new TvSurfaceBridge(this, null, -1, "old", 0, 1920, 1080, "old", false, true);
        TvSurfaceBridge newSink = new TvSurfaceBridge(this, null, -2, "new", 0, 1920, 1080, "new", false, true);
        try {
            java.lang.reflect.Method register = TvSurfaceBridge.class.getDeclaredMethod("nativeRegister", TvSurfaceBridge.class, String.class, int.class, String.class, boolean.class, boolean.class);
            java.lang.reflect.Method unregister = TvSurfaceBridge.class.getDeclaredMethod("nativeUnregister", TvSurfaceBridge.class);
            java.lang.reflect.Method presented = TvSurfaceBridge.class.getDeclaredMethod("nativeSetPresented", TvSurfaceBridge.class, boolean.class);
            java.lang.reflect.Method rendered = TvSurfaceBridge.class.getDeclaredMethod("nativeCountRendered", TvSurfaceBridge.class);
            java.lang.reflect.Method healthy = TvSurfaceBridge.class.getDeclaredMethod("nativeReportHealthy", TvSurfaceBridge.class, boolean.class);
            for (java.lang.reflect.Method m : new java.lang.reflect.Method[]{register, unregister, presented, rendered, healthy}) m.setAccessible(true);
            if (!(Boolean) register.invoke(null, oldSink, "old", 0, "old", false, true)) throw new IllegalStateException("old register");
            presented.invoke(null, oldSink, true);
            unregister.invoke(null, oldSink);
            if (!(Boolean) register.invoke(null, newSink, "new", 0, "new", false, true)) throw new IllegalStateException("new register");
            presented.invoke(null, newSink, true);
            presented.invoke(null, oldSink, false);
            rendered.invoke(null, oldSink);
            healthy.invoke(null, oldSink, true);
            unregister.invoke(null, oldSink);
            if (nativeProbeState() != 1) throw new IllegalStateException("stale callback changed new sink");
            presented.invoke(null, newSink, false);
            java.lang.reflect.Field stoppedField = TvSurfaceBridge.class.getDeclaredField("stopped");
            java.lang.reflect.Field generationField = TvSurfaceBridge.class.getDeclaredField("decoderGeneration");
            stoppedField.setAccessible(true);
            generationField.setAccessible(true);
            ((java.util.concurrent.atomic.AtomicBoolean) stoppedField.get(newSink)).set(false);
            ((java.util.concurrent.atomic.AtomicLong) generationField.get(newSink)).set(2);
            java.lang.reflect.Method onRendered = TvSurfaceBridge.class.getDeclaredMethod("onDecoderRendered", long.class, String.class);
            onRendered.setAccessible(true);
            onRendered.invoke(newSink, 1L, "hardware");
            if (nativeProbeState() != 0) throw new IllegalStateException("stale decoder generation presented");
            onRendered.invoke(newSink, 2L, "hardware");
            if (nativeProbeState() != 5) throw new IllegalStateException("current decoder callback ignored");
            healthy.invoke(null, newSink, true);
            if (nativeProbeState() != 7) throw new IllegalStateException("current sink callbacks ignored");
            nativeProbeOverflow("old");
            if (nativeProbeState() != 7) throw new IllegalStateException("other session overflow changed sink");
            nativeProbeOverflow("new");
            if (nativeProbeState() != 0) throw new IllegalStateException("current sink overflow did not stop surface");
            unregister.invoke(null, newSink);
            Log.i(TAG, "surface identity test PASS");
        } catch (Exception | LinkageError e) {
            Log.e(TAG, "surface identity test FAILED", e);
        } finally {
            oldSink.dispose();
            newSink.dispose();
        }
    }

    @Override public void surfaceCreated(SurfaceHolder holder) {
        if (worker != null) return;
        stopped.set(false);
        worker = new Thread(() -> decode(holder), "tv-surface-probe");
        worker.start();
    }

    @Override public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) { }

    @Override public void surfaceDestroyed(SurfaceHolder holder) {
        stopped.set(true);
    }

    @Override protected void onDestroy() {
        stopped.set(true);
        if (bridge != null) bridge.dispose();
        super.onDestroy();
    }

    private void injectSynthetic() {
        String mime = getIntent().getBooleanExtra("avc", false) ? "video/avc" : getIntent().getBooleanExtra("av1", false) ? "video/av01" : "video/hevc";
        String assetName = mime.equals("video/avc") ? "tv_probe_avc.mp4" : mime.equals("video/av01") ? "tv_probe_av1.mp4" : "tv_probe_hevc.mp4";
        int codec = mime.equals("video/avc") ? 3 : mime.equals("video/av01") ? 1 : 2;
        MediaExtractor extractor = new MediaExtractor();
        try (AssetFileDescriptor asset = getAssets().openFd(assetName)) {
            extractor.setDataSource(asset.getFileDescriptor(), asset.getStartOffset(), asset.getLength());
            int track = -1;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                if (mime.equals(extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME))) { track = i; break; }
            }
            if (track < 0) throw new IllegalStateException("No test track");
            MediaFormat trackFormat = extractor.getTrackFormat(track);
            extractor.selectTrack(track);
            long deadline = SystemClock.uptimeMillis() + 4000;
            while (!stopped.get() && !bridge.isRegisteredForProbe() && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(10);
            if (!bridge.isRegisteredForProbe()) throw new IllegalStateException("Bridge not registered");
            ByteBuffer input = ByteBuffer.allocate(4 * 1024 * 1024);
            int submitted = 0;
            while (!stopped.get() && extractor.getSampleTrackIndex() >= 0) {
                input.clear();
                int size = extractor.readSampleData(input, 0);
                if (size < 0) break;
                byte[] sample = new byte[size]; input.position(0); input.get(sample);
                boolean key = (extractor.getSampleFlags() & MediaExtractor.SAMPLE_FLAG_SYNC) != 0;
                if ((codec == 2 || codec == 3) && key) {
                    for (int i = 1; i >= 0; i--) {
                        String name = "csd-" + i;
                        if (!trackFormat.containsKey(name)) continue;
                        ByteBuffer config = trackFormat.getByteBuffer(name);
                        if (config == null) continue;
                        ByteBuffer copy = config.duplicate();
                        byte[] packet = new byte[copy.remaining() + sample.length];
                        int configSize = copy.remaining();
                        copy.get(packet, 0, configSize);
                        System.arraycopy(sample, 0, packet, configSize, sample.length);
                        sample = packet;
                    }
                }
                TvSurfaceBridge.nativeInjectTestFrame(codec, sample, key, extractor.getSampleTime() / 1000);
                submitted++;
                extractor.advance();
                SystemClock.sleep(200);
            }
            Log.i(TAG, "synthetic JNI " + mime + " submitted=" + submitted);
        } catch (Exception | LinkageError e) {
            Log.e(TAG, "synthetic JNI test failed", e);
        } finally {
            extractor.release();
        }
    }

    private void decode(SurfaceHolder holder) {
        MediaExtractor extractor = new MediaExtractor();
        TvSurfaceDecoder decoder = new TvSurfaceDecoder();
        int submitted = 0;
        String mime = getIntent().getBooleanExtra("avc", false) ? "video/avc" : getIntent().getBooleanExtra("av1", false) ? "video/av01" : "video/hevc";
        String assetName = mime.equals("video/avc") ? "tv_probe_avc.mp4" : mime.equals("video/av01") ? "tv_probe_av1.mp4" : "tv_probe_hevc.mp4";
        try (AssetFileDescriptor asset = getAssets().openFd(assetName)) {
            for (MediaCodecInfo info : new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos()) {
                if (info.isEncoder()) continue;
                for (String type : info.getSupportedTypes()) {
                    if (mime.equalsIgnoreCase(type)) {
                        boolean supports1080p = info.getCapabilitiesForType(type).getVideoCapabilities().isSizeSupported(1920, 1080);
                        String hardware = Build.VERSION.SDK_INT >= 29 ? String.valueOf(info.isHardwareAccelerated()) : "unknown";
                        Log.i(TAG, "decoder=" + info.getName() + " mime=" + mime + " 1080p=" + supports1080p + " hardware=" + hardware);
                    }
                }
            }
            extractor.setDataSource(asset.getFileDescriptor(), asset.getStartOffset(), asset.getLength());
            int track = -1;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                if (mime.equals(extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME))) {
                    track = i;
                    break;
                }
            }
            if (track < 0 || stopped.get()) throw new IllegalStateException("No test track or surface");
            extractor.selectTrack(track);
            MediaFormat format = extractor.getTrackFormat(track);
            if (!decoder.start(format, holder.getSurface())) throw new IllegalStateException("Decoder start failed");
            Log.i(TAG, "selected decoder=" + decoder.decoderName());
            ByteBuffer input = ByteBuffer.allocate(4 * 1024 * 1024);
            long firstPts = extractor.getSampleTime();
            long startMs = SystemClock.uptimeMillis();
            while (!stopped.get() && extractor.getSampleTrackIndex() >= 0) {
                long samplePts = extractor.getSampleTime();
                long targetMs = startMs + Math.max(0, (samplePts - firstPts) / 1000);
                while (!stopped.get() && SystemClock.uptimeMillis() < targetMs) {
                    if (!decoder.drain()) throw new IllegalStateException("Decoder output failed");
                    SystemClock.sleep(10);
                }
                input.clear();
                int size = extractor.readSampleData(input, 0);
                if (size < 0) break;
                byte[] sample = new byte[size];
                input.position(0);
                input.get(sample);
                boolean key = (extractor.getSampleFlags() & MediaExtractor.SAMPLE_FLAG_SYNC) != 0;
                TvSurfaceDecoder.Result result;
                long deadline = SystemClock.uptimeMillis() + 2000;
                do {
                    if (!decoder.drain()) throw new IllegalStateException("Decoder output failed");
                    result = decoder.submit(sample, key, samplePts + 1);
                    if (result == TvSurfaceDecoder.Result.BACKPRESSURE) SystemClock.sleep(10);
                } while (!stopped.get() && result == TvSurfaceDecoder.Result.BACKPRESSURE &&
                        SystemClock.uptimeMillis() < deadline);
                if (result != TvSurfaceDecoder.Result.QUEUED) throw new IllegalStateException("Decoder input " + result);
                submitted++;
                extractor.advance();
            }
            long deadline = SystemClock.uptimeMillis() + 1000;
            while (!stopped.get() && SystemClock.uptimeMillis() < deadline) {
                if (!decoder.drain()) throw new IllegalStateException("Decoder final output failed");
                SystemClock.sleep(10);
            }
            Log.i(TAG, "synthetic " + mime + " submitted=" + submitted + " dimensions=" +
                    format.getInteger(MediaFormat.KEY_WIDTH) + "x" + format.getInteger(MediaFormat.KEY_HEIGHT));
            // Hold the final surface until the user leaves the test activity.
            while (!stopped.get()) SystemClock.sleep(50);
        } catch (Exception e) {
            Log.e(TAG, "synthetic " + mime + " test failed", e);
        } finally {
            decoder.close();
            extractor.release();
        }
    }
}
