import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';

class TrackedSurface extends StatefulWidget {
  const TrackedSurface({super.key, required this.onDispose});
  final VoidCallback onDispose;
  @override
  State<TrackedSurface> createState() => _TrackedSurfaceState();
}

class _TrackedSurfaceState extends State<TrackedSurface> {
  @override
  void dispose() {
    widget.onDispose();
    super.dispose();
  }
  @override
  Widget build(BuildContext context) => const SizedBox();
}

void main() {
  testWidgets('overlay and surface survive input wrapper changes', (tester) async {
    final overlayKey = GlobalKey<OverlayState>();
    final surfaceKey = GlobalKey();
    var disposals = 0;
    var mouse = false;
    final entry = OverlayEntry(builder: (_) {
      final surface = TrackedSurface(key: surfaceKey, onDispose: () => disposals++);
      return mouse ? surface : GestureDetector(child: surface);
    });
    Widget build(bool focused) {
      final overlay = Overlay(key: overlayKey, initialEntries: [entry]);
      return MaterialApp(home: focused ? FocusScope(child: overlay) : overlay);
    }
    await tester.pumpWidget(build(false));
    final original = surfaceKey.currentState;
    expect(original, isNotNull);
    await tester.pumpWidget(build(true));
    expect(surfaceKey.currentState, same(original));
    mouse = true;
    entry.markNeedsBuild();
    await tester.pump();
    expect(surfaceKey.currentState, same(original));
    expect(disposals, 0);
    await tester.pumpWidget(const SizedBox());
    expect(disposals, 1);
  });
}
