package net.karto.mc2.dof.shader;

import net.minecraft.util.Mth;

/**
 * The points that fill the focus area, from edge to edge. They are looked at in {@link #PARTS} turns,
 * each one spread over the whole area, because checking every point in every frame would be waste.
 *
 * @param halfWidth  from the center of the screen to the edge of the area, in halves of the screen
 * @param halfHeight same, vertically
 */
record FocusGrid(int columns, int rows, float halfWidth, float halfHeight) {

    static final int PARTS = 4;

    private static final float SPACING = 0.25f; // blocks: a fence post does not fit between two points
    private static final int MAX_POINTS = 272;

    interface PointConsumer {
        void accept(float x, float y);
    }

    /** @param blocksWide what the area covers at the farthest distance it can focus */
    static FocusGrid covering(float halfWidth, float halfHeight, float blocksWide, float blocksHigh) {
        int columns = points(blocksWide);
        int rows = points(blocksHigh);
        if (columns * rows > MAX_POINTS) {
            double scale = Math.sqrt((double) MAX_POINTS / columns / rows);
            columns = Math.max(2, (int) (columns * scale));
            rows = Math.max(2, (int) (rows * scale));
        }
        return new FocusGrid(columns, rows, halfWidth, halfHeight);
    }

    private static int points(float blocks) {
        return Math.clamp((int) Math.ceil(blocks / SPACING) + 1, 2, MAX_POINTS);
    }

    void forEachPoint(int part, PointConsumer consumer) {
        for (int row = part / 2; row < rows; row += 2) {
            for (int column = part % 2; column < columns; column += 2) {
                consumer.accept(
                        halfWidth * (2.0f * column / (columns - 1) - 1.0f),
                        halfHeight * (2.0f * row / (rows - 1) - 1.0f));
            }
        }
    }
}
