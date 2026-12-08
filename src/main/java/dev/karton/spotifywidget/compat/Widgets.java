package dev.karton.spotifywidget.compat;

import net.minecraft.client.gui.components.AbstractWidget;

/** 26.4 made {@code AbstractWidget.visible} protected, behind isVisible/setVisible. */
public final class Widgets {
    private Widgets() {
    }

    public static boolean visible(AbstractWidget widget) {
        //? if >=26.4 {
        /*return widget.isVisible();*/
        //?} else
        return widget.visible;
    }

    public static void visible(AbstractWidget widget, boolean visible) {
        //? if >=26.4 {
        /*widget.setVisible(visible);*/
        //?} else
        widget.visible = visible;
    }
}
