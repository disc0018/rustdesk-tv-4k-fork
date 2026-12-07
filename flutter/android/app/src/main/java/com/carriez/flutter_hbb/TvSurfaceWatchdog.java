package com.carriez.flutter_hbb;

/** Time-only policy; no frame contents or session data. */
final class TvSurfaceWatchdog {
    private static final long INPUT_ACTIVE_MS = 1500;
    private static final long OUTPUT_TIMEOUT_MS = 3000;

    static long burstStart(long now, long lastInput, long currentStart) {
        return lastInput == 0 || now - lastInput >= INPUT_ACTIVE_MS ? now : currentStart;
    }

    static boolean outputStalled(long now, long lastRendered, long lastInput, long burstStart) {
        return lastInput != 0 && now - lastInput < INPUT_ACTIVE_MS &&
                now - Math.max(lastRendered, burstStart) > OUTPUT_TIMEOUT_MS;
    }
    private TvSurfaceWatchdog() {}
}
