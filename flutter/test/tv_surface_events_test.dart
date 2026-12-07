import 'package:flutter_test/flutter_test.dart';
import 'package:flutter_hbb/mobile/widgets/tv_surface_events.dart';

void main() {
  test('only one lifecycle loss is retried after each return', () {
    bool retry(bool resumed, bool failed, String? reason, int epoch, int tried) =>
        tvSurfaceShouldRetryAfterResume(resumed: resumed, failed: failed,
            reason: reason, backgroundEpoch: epoch, retriedEpoch: tried);
    expect(retry(false, true, 'lifecycle', 1, 0), isFalse);
    expect(retry(true, true, 'lifecycle', 1, 0), isTrue);
    expect(retry(true, true, 'lifecycle', 1, 1), isFalse);
    expect(retry(true, true, 'first_frame_timeout', 1, 0), isFalse);
    expect(retry(true, false, 'lifecycle', 1, 0), isFalse);
    expect(retry(true, true, 'lifecycle', 2, 1), isTrue);
  });
  test('codec switch preserves a visible surface until presentation or failure', () {
    var visible = false;
    visible = tvSurfaceVisibleAfterEvent(visible, 'switching');
    expect(visible, isFalse);
    visible = tvSurfaceVisibleAfterEvent(visible, 'presented');
    expect(visible, isTrue);
    visible = tvSurfaceVisibleAfterEvent(visible, 'switching');
    expect(visible, isTrue);
    visible = tvSurfaceVisibleAfterEvent(visible, 'presented');
    expect(visible, isTrue);
    visible = tvSurfaceVisibleAfterEvent(visible, 'switching');
    visible = tvSurfaceVisibleAfterEvent(visible, 'failed');
    expect(visible, isFalse);
  });

  test('classifies a presented decoder without guessing', () {
    expect(tvRendererPresentedStatus('hardware'), 'HW');
    expect(tvRendererPresentedStatus('software'), 'SW');
    expect(tvRendererPresentedStatus(null), '?');
    expect(tvRendererPresentedStatus('other'), '?');
  });

  test('provisional surface becomes visible and failure restores fallback', () {
    expect(tvSurfaceVisibleAfterEvent(false, 'provisional'), isTrue);
    expect(tvSurfaceVisibleAfterEvent(true, 'failed'), isFalse);
  });

  test('routes events only to the matching session, display and view', () {
    const targets = [
      TvSurfaceEventTarget('first', 0, 7),
      TvSurfaceEventTarget('second', 1, 8),
    ];
    expect(tvSurfaceEventTargetIndex(targets, 'failed',
        {'session': 'first', 'display': 0, 'viewId': 7}), 0);
    expect(tvSurfaceEventTargetIndex(targets, 'failed',
        {'session': 'second', 'display': 1, 'viewId': 8}), 1);
    expect(tvSurfaceEventTargetIndex(targets, 'failed',
        {'session': 'first', 'display': 1, 'viewId': 7}), isNull);
    expect(tvSurfaceEventTargetIndex(targets, 'presented',
        {'session': 'first', 'display': 0, 'viewId': 9}), isNull);
  });

  test('rejects missing and ambiguous view identities', () {
    const pending = [TvSurfaceEventTarget('first', 0, null)];
    expect(tvSurfaceEventTargetIndex(pending, 'presented',
        {'session': 'first', 'display': 0}), isNull);
    expect(tvSurfaceEventTargetIndex(pending, 'ready',
        {'session': 'first', 'display': 0, 'viewId': 9}), 0);
    expect(tvSurfaceEventTargetIndex([pending[0], pending[0]], 'ready',
        {'session': 'first', 'display': 0, 'viewId': 9}), isNull);
  });
}
