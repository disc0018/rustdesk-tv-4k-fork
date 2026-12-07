/// Identifies a Flutter view eligible to receive a native Surface event.
class TvSurfaceEventTarget {
  const TvSurfaceEventTarget(this.session, this.display, this.viewId);
  final String session;
  final int? display;
  final int? viewId;
}

/// Returns a target only when the event unambiguously belongs to one view.
int? tvSurfaceEventTargetIndex(
    List<TvSurfaceEventTarget> targets, String method, Map args) {
  final viewId = args['viewId'];
  if (viewId is! int) return null;
  int? match;
  for (var i = 0; i < targets.length; i++) {
    final target = targets[i];
    if (args['session'] != target.session || args['display'] != target.display ||
        !(viewId == target.viewId || (target.viewId == null && method == 'ready'))) {
      continue;
    }
    if (match != null) return null;
    match = i;
  }
  return match;
}

/// Classification applies only after the native rendered callback.
String tvRendererPresentedStatus(Object? decoderKind) {
  switch (decoderKind) {
    case 'hardware': return 'HW';
    case 'software': return 'SW';
    default: return '?';
  }
}

/// Keep a previously visible surface unobscured while its codec is replaced.
/// A cold start still shows fallback, and failure always returns to it.
bool tvSurfaceVisibleAfterEvent(bool visible, String event) {
  switch (event) {
    case 'provisional':
    case 'presented': return true;
    case 'failed': return false;
    default: return visible;
  }
}

/// Retry one lifecycle loss per background transition, never decoder failures.
bool tvSurfaceShouldRetryAfterResume({required bool resumed,
    required bool failed, required String? reason,
    required int backgroundEpoch, required int retriedEpoch}) =>
    resumed && failed && reason == 'lifecycle' && backgroundEpoch > retriedEpoch;
