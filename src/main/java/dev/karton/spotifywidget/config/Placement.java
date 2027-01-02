package dev.karton.spotifywidget.config;

/**
 * Turns a position picked in an editor into settings, one axis at a time. Boxes are where the part
 * sits now, as {x0, y0, x1, y1} in GUI pixels. Positions are kept on the screen.
 */
public final class Placement {
    private static final int HOTBAR_HALF_WIDTH = 91;
    /** Height the held item text can reach above the bottom of the screen when a mod adds lines to it. */
    private static final int ITEM_TEXT_REACH = 100;
    /** The item name itself and a gap below it. */
    private static final int ITEM_NAME_ROOM = 13;

    private Placement() {
    }

    public static void widgetX(HudConfig config, int[] box, double x, int screenWidth) {
        int width = box[2] - box[0];
        double left = clamp(x, screenWidth - width);
        if (config.layout == WidgetLayout.HOTBAR) {
            // Anchored to the middle of the hotbar, not to a corner
            config.hotbarShift = (int) Math.round(config.hotbarShift + (left - box[0]) / config.scale);
            return;
        }
        boolean onLeft = left + width / 2.0 < screenWidth / 2.0;
        config.corner = corner(onLeft, config.corner.top());
        config.offsetX = Math.max(0, (int) Math.round((onLeft ? left : screenWidth - left - width) / config.scale));
    }

    public static void widgetY(HudConfig config, int[] box, double y, int screenHeight) {
        int height = box[3] - box[1];
        double top = clamp(y, screenHeight - height);
        if (config.layout == WidgetLayout.HOTBAR) {
            config.offsetY = (int) Math.round(config.offsetY + (box[1] - top) / config.scale);
            return;
        }
        boolean onTop = top + height / 2.0 < screenHeight / 2.0;
        config.corner = corner(config.corner.left(), onTop);
        config.offsetY = Math.max(0, (int) Math.round((onTop ? top : screenHeight - top - height) / config.scale));
    }

    public static void lyricsX(HudConfig config, int[] box, double x, int screenWidth) {
        config.lyricsShift += (int) Math.round(clamp(x, screenWidth - (box[2] - box[0])) - box[0]);
    }

    public static void lyricsY(HudConfig config, int[] box, double y, int screenHeight) {
        config.lyricsHeight += (int) Math.round(box[1] - clamp(y, screenHeight - (box[3] - box[1])));
    }

    /**
     * Distance from the bottom of the screen to the top of the held item name, raised from the given one if the
     * lyrics sit right above the hotbar. The lyrics box is measured from the middle of the bottom edge.
     */
    public static int itemName(int[] lyrics, int base) {
        boolean overHotbar = lyrics[0] < HOTBAR_HALF_WIDTH && lyrics[2] > -HOTBAR_HALF_WIDTH;
        if (!overHotbar || -lyrics[3] >= ITEM_TEXT_REACH) return base;
        return Math.max(base, ITEM_NAME_ROOM - lyrics[1]);
    }

    private static HudCorner corner(boolean left, boolean top) {
        return top ? (left ? HudCorner.TOP_LEFT : HudCorner.TOP_RIGHT)
                : (left ? HudCorner.BOTTOM_LEFT : HudCorner.BOTTOM_RIGHT);
    }

    private static double clamp(double value, int max) {
        return Math.max(0, Math.min(value, max));
    }
}
