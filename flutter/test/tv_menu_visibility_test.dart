import 'package:flutter_test/flutter_test.dart';
import 'package:flutter_hbb/mobile/widgets/tv_menu_visibility.dart';

void main() {
  test('only the bottom 48 logical pixels reveal the menu', () {
    expect(tvMenuPointerAtBottom(400, 1080), isFalse);
    expect(tvMenuPointerAtBottom(1031, 1080), isFalse);
    expect(tvMenuPointerAtBottom(1032, 1080), isTrue);
    expect(tvMenuPointerAtBottom(1080, 1080), isTrue);
    expect(tvMenuPointerAtBottom(1081, 1080), isFalse);
    expect(tvMenuPointerAtBottom(0, 0), isFalse);
  });
}
