package com.carriez.flutter_hbb;

import java.util.Map;

/** Correct Flutter 3.24's physical mapping for the Linux ISO 102nd key. */
final class TvIsoKeyboardMapping {
    private static final long ISO_SCAN_CODE = 86L;
    private static final long BACKSLASH_HID = 0x00070031L;
    private static final long ISO_BACKSLASH_HID = 0x00070064L;

    static void install(Map<Long, Long> scanCodeToPhysical) {
        // Do not override a future Flutter mapping or an unrelated key.
        if (Long.valueOf(BACKSLASH_HID).equals(scanCodeToPhysical.get(ISO_SCAN_CODE))) {
            scanCodeToPhysical.put(ISO_SCAN_CODE, ISO_BACKSLASH_HID);
        }
    }

    private TvIsoKeyboardMapping() {}
}
