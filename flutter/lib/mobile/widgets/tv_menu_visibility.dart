/// The reveal strip is measured in Flutter logical pixels from the bottom.
bool tvMenuPointerAtBottom(double y, double height) =>
    height > 0 && y >= height - 48 && y <= height;
