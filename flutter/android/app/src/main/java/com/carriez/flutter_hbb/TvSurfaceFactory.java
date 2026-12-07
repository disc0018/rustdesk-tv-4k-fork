package com.carriez.flutter_hbb;

import android.content.Context;
import io.flutter.plugin.common.MethodChannel;
import io.flutter.plugin.common.StandardMessageCodec;
import io.flutter.plugin.platform.PlatformView;
import io.flutter.plugin.platform.PlatformViewFactory;
import java.util.Map;

public final class TvSurfaceFactory extends PlatformViewFactory {
    private final MethodChannel channel;
    public TvSurfaceFactory(MethodChannel channel) { super(StandardMessageCodec.INSTANCE); this.channel = channel; }
    @Override public PlatformView create(Context context, int id, Object arguments) {
        Map<?, ?> args = (Map<?, ?>) arguments;
        return new TvSurfaceBridge(context, channel, id, (String) args.get("session"),
                ((Number) args.get("display")).intValue(), ((Number) args.get("width")).intValue(),
                ((Number) args.get("height")).intValue(), (String) args.get("peer"),
                Boolean.TRUE.equals(args.get("av1Test")), Boolean.TRUE.equals(args.get("fastTest")));
    }
}
