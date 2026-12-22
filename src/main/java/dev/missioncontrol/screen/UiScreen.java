package dev.missioncontrol.screen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Shared look: flat controls that register their own click areas while drawing. */
abstract class UiScreen extends Screen {
    static final int BG = 0xE614161C, CARD = 0xFF1F232D, HOVER = 0xFF2C3240,
            ACCENT = 0xFF5AD1C8, TEXT = 0xFFFFFFFF, MUTED = 0xFF8A91A3, DANGER = 0xFFE0606C;

    private record Zone(int x, int y, int w, int h, Runnable action) { }

    private final List<Zone> zones = new ArrayList<>();
    protected int mx, my;

    UiScreen(String title) {
        super(Component.literal(title));
    }

    protected void beginFrame(int mouseX, int mouseY) {
        zones.clear();
        mx = mouseX;
        my = mouseY;
    }

    protected boolean over(int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    protected void zone(int x, int y, int w, int h, Runnable action) {
        zones.add(new Zone(x, y, w, h, action));
    }

    protected int accent() {
        int[] colors = {0xFF5AD1C8, 0xFF8C7BFF, 0xFFFFB454, 0xFF6FD36F};
        return colors[Math.floorMod(dev.missioncontrol.MissionControl.store.accent, colors.length)];
    }

    /** A filled box with softened corners. */
    protected static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        g.fill(x + 1, y, x + w - 1, y + h, color);
        g.fill(x, y + 1, x + 1, y + h - 1, color);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    protected void chip(GuiGraphicsExtractor g, String label, int x, int y, int w, int color, Runnable action) {
        box(g, x, y, w, 16, over(x, y, w, 16) ? HOVER : 0xFF282D39);
        g.centeredText(font, font.plainSubstrByWidth(label, w - 4), x + w / 2, y + 4, color);
        zone(x, y, w, 16, action);
    }

    protected void toggle(GuiGraphicsExtractor g, int x, int y, boolean on, Runnable action) {
        g.fill(x, y + 3, x + 22, y + 13, on ? accent() : 0xFF444A58);
        int knob = on ? x + 13 : x + 1;
        g.fill(knob, y + 4, knob + 8, y + 12, TEXT);
        zone(x, y, 22, 16, action);
    }

    protected boolean clickZones(MouseButtonEvent event) {
        for (int i = zones.size() - 1; i >= 0; i--) {
            Zone z = zones.get(i);
            if (event.x() >= z.x && event.y() >= z.y && event.x() < z.x + z.w && event.y() < z.y + z.h) {
                z.action.run();
                return true;
            }
        }
        return false;
    }
}
