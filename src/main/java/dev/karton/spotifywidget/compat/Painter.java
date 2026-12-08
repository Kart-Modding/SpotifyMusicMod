package dev.karton.spotifywidget.compat;

import net.minecraft.client.gui.components.Renderable;
//? if >=26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else
/*import net.minecraft.client.gui.GuiGraphics;*/
//? if >=26.4 {
/*import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarrationTrigger;
*///?}

import java.util.function.Consumer;

/**
 * Draws through a {@link Canvas} at its place in a screen's widget order.
 * 26.4 removed {@code addRenderableOnly}, so there it is added with {@code addRenderableWidget}
 * as an inert widget: never focused, never narrated, never hit by the mouse.
 */
//? if >=26.4 {
/*public final class Painter implements Renderable, GuiEventListener, NarratableEntry {
*///?} else
public final class Painter implements Renderable {
    /** Painting that also wants the mouse position in GUI pixels. */
    public interface WithMouse {
        void paint(Canvas canvas, int mouseX, int mouseY);
    }

    private final WithMouse action;

    public Painter(Consumer<Canvas> action) {
        this.action = (canvas, mouseX, mouseY) -> action.accept(canvas);
    }

    public Painter(WithMouse action) {
        this.action = action;
    }

    //? if >=26.4 {
    /*@Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        action.paint(new Canvas(graphics), graphics.mouseX(), graphics.mouseY());
    }

    @Override
    public void setFocused(boolean focused) {
    }

    @Override
    public boolean isFocused() {
        return false;
    }

    @Override
    public NarratableEntry.NarrationPriority narrationPriority(NarrationTrigger trigger) {
        return NarratableEntry.NarrationPriority.NONE;
    }

    @Override
    public void updateNarration(NarrationElementOutput output) {
    }
    *///?} else {
    @Override
    //? if >=26.1 {
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
    //?} else
    /*public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {*/
        action.paint(new Canvas(graphics), mouseX, mouseY);
    }
    //?}
}
