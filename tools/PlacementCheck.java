import dev.karton.spotifywidget.config.HudConfig;
import dev.karton.spotifywidget.config.HudCorner;
import dev.karton.spotifywidget.config.Placement;
import dev.karton.spotifywidget.config.WidgetLayout;

/**
 * Self-check for moving the widget and lyrics. From the project root, after :26.3.x-fabric:compileJava:
 * javac -cp versions/26.3.x-fabric/build/classes/java/main -d build/placement-check tools/PlacementCheck.java
 * java -cp "build/placement-check;versions/26.3.x-fabric/build/classes/java/main;gson.jar" PlacementCheck
 * (use : instead of ; outside Windows. gson.jar is any Gson 2 jar, for example from the Gradle cache)
 */
public final class PlacementCheck {
    private static final int WIDTH = 640;
    private static final int HEIGHT = 360;

    public static void main(String[] args) {
        HudConfig config = new HudConfig();
        config.layout = WidgetLayout.CLASSIC;
        config.scale = 2f;
        int[] box = {12, 12, 112, 52};
        // Twice, since editors send the same position every frame
        for (int i = 0; i < 2; i++) {
            Placement.widgetX(config, box, 500, WIDTH);
            Placement.widgetY(config, box, 300, HEIGHT);
            same(HudCorner.BOTTOM_RIGHT, config.corner);
            same(20, config.offsetX);
            same(10, config.offsetY);
            box = new int[]{500, 300, 600, 340};
        }
        Placement.widgetX(config, box, 20, WIDTH);
        same(HudCorner.BOTTOM_LEFT, config.corner);
        same(10, config.offsetX);
        Placement.widgetY(config, box, 8, HEIGHT);
        same(HudCorner.TOP_LEFT, config.corner);
        same(4, config.offsetY);
        // Off the screen
        Placement.widgetX(config, box, 9999, WIDTH);
        Placement.widgetY(config, box, -50, HEIGHT);
        same(HudCorner.TOP_RIGHT, config.corner);
        same(0, config.offsetX);
        same(0, config.offsetY);

        config.layout = WidgetLayout.HOTBAR;
        config.hotbarShift = 0;
        Placement.widgetX(config, new int[]{270, 280, 370, 320}, 290, WIDTH);
        Placement.widgetY(config, new int[]{290, 280, 390, 320}, 260, HEIGHT);
        same(10, config.hotbarShift);
        same(10, config.offsetY);

        box = new int[]{220, 200, 420, 240};
        Placement.lyricsX(config, box, 200, WIDTH);
        Placement.lyricsY(config, box, 230, HEIGHT);
        same(-20, config.lyricsShift);
        same(-30, config.lyricsHeight);
        box = new int[]{200, 230, 400, 270};
        Placement.lyricsX(config, box, 200, WIDTH);
        Placement.lyricsY(config, box, 230, HEIGHT);
        same(-20, config.lyricsShift);
        same(-30, config.lyricsHeight);
        Placement.lyricsX(config, box, 9999, WIDTH);
        Placement.lyricsY(config, box, 9999, HEIGHT);
        same(220, config.lyricsShift);
        same(-120, config.lyricsHeight);

        // Lyrics at their normal place, from the middle of the bottom edge: the item name goes right above them
        same(128, Placement.itemName(new int[]{-100, -115, 100, -76}, 59));
        // Beside the hotbar, far above it, or lower than the name: it stays
        same(59, Placement.itemName(new int[]{91, -115, 291, -76}, 59));
        same(59, Placement.itemName(new int[]{-100, -139, 100, -100}, 59));
        same(59, Placement.itemName(new int[]{-100, -39, 100, 0}, 59));
        System.out.println("ok");
    }

    private static void same(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError("expected " + expected + " but got " + actual);
    }
}
