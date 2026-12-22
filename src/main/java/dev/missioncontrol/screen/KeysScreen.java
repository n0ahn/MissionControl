package dev.missioncontrol.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.missioncontrol.MissionControl;
import dev.missioncontrol.Extras;
import dev.missioncontrol.History;
import dev.missioncontrol.Search;
import dev.missioncontrol.Store;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.sdl.SDLScancode;

public class KeysScreen extends Page {
    private static final String[] KEY_FILTERS = {"All", "Conflicts", "Unbound", "Changed", "New"};
    private int keyFilter;
    private String category;
    private final List<String> fresh = new ArrayList<>();
    private InputConstants.Key selected;
    private KeyMapping capture, dragging;
    private boolean adding, finding;
    private int loneModifier = -1;
    private double pressX, pressY;
    private record Cap(InputConstants.Key key, int x, int y, int w, int h) { }
    private final List<Cap> caps = new ArrayList<>();

    public KeysScreen(Screen parent, String query) {
        super(parent, "keyboard", query);
    }

    @Override
    protected void init() {
        super.init();
        Store store = MissionControl.store;
        boolean firstRun = store.seenActions.isEmpty();
        for (KeyMapping m : minecraft.options.keyMappings) {
            if (store.seenActions.add(m.getName()) && !firstRun) fresh.add(m.getName());
        }
        store.save();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        caps.clear();
        frame(g, mouseX, mouseY);
        keys(g);
        super.extractRenderState(g, mouseX, mouseY, delta);
        if (dragging != null) g.text(font, label(dragging), mouseX + 8, mouseY, accent());
    }

    // ---- Keys tab ----

    private String label(KeyMapping m) {
        return Component.translatable(m.getName()).getString();
    }

    private List<Store.Bind> extras(KeyMapping m) {
        return MissionControl.store.binds.stream().filter(b -> b.action().equals(m.getName())).toList();
    }

    private List<KeyMapping> on(InputConstants.Key key) {
        List<KeyMapping> list = new ArrayList<>();
        for (KeyMapping m : minecraft.options.keyMappings) {
            boolean primary = !m.isUnbound() && m.saveString().equals(key.getName());
            if (primary || extras(m).stream().anyMatch(b -> Extras.key(b).equals(key))) list.add(m);
        }
        return list;
    }

    /** Vanilla's rules decide whether two bindings can collide; two untouched defaults are not flagged. */
    private boolean conflicted(KeyMapping m) {
        if (!m.isUnbound()) {
            for (KeyMapping other : minecraft.options.keyMappings) {
                if (other != m && m.same(other) && !(m.isDefault() && other.isDefault())) return true;
            }
        }
        for (Store.Bind b : extras(m)) {
            if (MissionControl.store.binds.stream().anyMatch(o -> !o.action().equals(b.action())
                    && Extras.key(o).equals(Extras.key(b)) && o.ctrl() == b.ctrl()
                    && o.shift() == b.shift() && o.alt() == b.alt())) return true;
            if (!b.combo() && on(Extras.key(b)).size() > 1) return true;
        }
        return false;
    }

    private String bindText(KeyMapping m) {
        List<String> parts = new ArrayList<>();
        if (!m.isUnbound()) parts.add(m.getTranslatedKeyMessage().getString());
        for (Store.Bind b : extras(m)) {
            parts.add((b.ctrl() ? "Ctrl+" : "") + (b.shift() ? "Shift+" : "") + (b.alt() ? "Alt+" : "")
                    + Extras.key(b).getDisplayName().getString());
        }
        return parts.isEmpty() ? "-" : String.join(", ", parts);
    }

    private void keys(GuiGraphicsExtractor g) {
        int x = SIDE + 6, w = width - SIDE - 12;
        g.fill(x, 29, x + 7, 36, 0xFF2A2F3B);
        g.text(font, "Free", x + 10, 29, MUTED);
        g.fill(x + 38, 29, x + 45, 36, 0xFF23706B);
        g.text(font, "Used", x + 48, 29, MUTED);
        g.fill(x + 78, 29, x + 85, 36, 0xFF8E3440);
        g.text(font, "Clash", x + 88, 29, MUTED);
        chip(g, MissionControl.store.iso ? "ISO" : "ANSI", width - 40, 24, 34, TEXT, () -> {
            MissionControl.store.iso = !MissionControl.store.iso;
            MissionControl.store.save();
        });
        chip(g, finding ? "Press a key" : "Find a key", width - 110, 24, 66, finding ? accent() : TEXT, () -> {
            finding = true;
            setFocused(null);
        });

        float u = Math.min(22f, w / 18.5f);
        int rowH = Math.max(13, Math.min(20, (height - 150) / 6));
        String[][] layout = keyboard(MissionControl.store.iso);
        for (int r = 0; r < layout.length; r++) {
            float cx = x + (w - 18.5f * u) / 2;
            for (String spec : layout[r]) {
                String[] p = spec.split(":");
                float size = p.length > 1 ? Float.parseFloat(p[1]) : 1;
                if (!p[0].equals("_")) {
                    InputConstants.Key key = InputConstants.Type.KEYBOARD.getOrCreate(scancode(p[0]));
                    cap(g, key, key.getDisplayName().getString(), (int) cx, 40 + r * rowH, (int) (size * u) - 2, rowH - 2);
                }
                cx += size * u;
            }
        }
        int mouseRow = 40 + layout.length * rowH;
        int[] buttons = {InputConstants.MOUSE_BUTTON_LEFT, InputConstants.MOUSE_BUTTON_MIDDLE,
                InputConstants.MOUSE_BUTTON_RIGHT, InputConstants.MOUSE_BUTTON_4, InputConstants.MOUSE_BUTTON_5};
        String[] names = {"Left", "Middle", "Right", "Side 1", "Side 2"};
        g.text(font, "Mouse", x, mouseRow + 2, MUTED);
        for (int i = 0; i < buttons.length; i++) {
            cap(g, InputConstants.Type.MOUSE.getOrCreate(buttons[i]), names[i], x + 36 + i * 42, mouseRow, 40, 12);
        }
        panel(g, x, mouseRow + 16, w);
    }

    /** Everything below the keyboard: what is selected, and the action cards. */
    private void panel(GuiGraphicsExtractor g, int x, int y, int w) {
        box(g, x, y, w, height - y - 4, 0xFF191D26);
        if (capture != null) {
            g.centeredText(font, "Press the new key for " + label(capture), x + w / 2, y + 14, accent());
            g.centeredText(font, "Hold Ctrl, Shift or Alt for a combo. Esc cancels.", x + w / 2, y + 28, MUTED);
            return;
        }
        if (selected == null) {
            g.text(font, "Click a key to inspect it, or a card to rebind it.", x + 6, y + 5, MUTED);
        } else {
            String name = selected.getDisplayName().getString();
            g.text(font, name, x + 6, y + 5, accent());
            int cx = x + 12 + font.width(name);
            List<KeyMapping> used = on(selected);
            if (used.isEmpty()) g.text(font, "is free. Click a card to put it here.", cx, y + 5, MUTED);
            for (KeyMapping m : used) {
                int size = Math.min(100, font.width(label(m)) + 18);
                if (cx + size > x + w - 20) break;
                chip(g, font.plainSubstrByWidth(label(m), size - 14) + " \u2715", cx, y + 1, size, TEXT, () -> remove(m, selected));
                cx += size + 3;
            }
            chip(g, "\u2715", x + w - 18, y + 1, 16, MUTED, () -> selected = null);
        }

        List<String> groups = groups();
        String group = category == null ? "All actions" : category;
        chip(g, "<", x + 4, y + 19, 14, TEXT, () -> step(groups, -1));
        chip(g, group, x + 20, y + 19, 100, accent(), () -> step(groups, 1));
        chip(g, ">", x + 122, y + 19, 14, TEXT, () -> step(groups, 1));
        chip(g, KEY_FILTERS[keyFilter], x + 140, y + 19, 56, keyFilter == 0 ? MUTED : accent(), () -> {
            keyFilter = (keyFilter + 1) % KEY_FILTERS.length;
            scroll = 0;
        });

        List<KeyMapping> list = new ArrayList<>();
        for (KeyMapping m : minecraft.options.keyMappings) {
            String own = m.getCategory().label().getString();
            if (query.isBlank() && category != null && !own.equals(category)) continue;
            if (!query.isBlank() && !Search.matches(query, label(m) + " " + own)) continue;
            boolean keep = switch (keyFilter) {
                case 1 -> conflicted(m);
                case 2 -> m.isUnbound() && extras(m).isEmpty();
                case 3 -> !m.isDefault() || !extras(m).isEmpty();
                case 4 -> fresh.contains(m.getName());
                default -> true;
            };
            if (keep) list.add(m);
        }
        int columns = MissionControl.store.twoColumns && w >= 300 ? 2 : 1, top = y + 39;
        int rows = Math.max(1, (height - top - 6) / 22);
        scroll = Math.max(0, Math.min(scroll, (list.size() + columns - 1) / columns - rows));
        int cw = (w - 8) / columns;
        for (int i = scroll * columns; i < Math.min(list.size(), (scroll + rows) * columns); i++) {
            int at = i - scroll * columns;
            action(g, list.get(i), x + 4 + at % columns * cw, top + at / columns * 22, cw - 3);
        }
        int total = (list.size() + columns - 1) / columns;
        if (total > rows) g.text(font, "Scroll " + (scroll + 1) + "/" + (total - rows + 1), x + w - 56, y + 23, MUTED);
        if (list.isEmpty()) g.text(font, "No actions match.", x + 6, top + 4, MUTED);
    }

    private void action(GuiGraphicsExtractor g, KeyMapping m, int x, int y, int w) {
        boolean clash = conflicted(m);
        box(g, x, y, w, 20, over(x, y, w, 20) ? HOVER : CARD);
        boolean bound = !m.isUnbound() || !extras(m).isEmpty();
        boolean changed = !m.isDefault() || !extras(m).isEmpty();
        zone(x, y, w, 20, () -> {
            dragging = m;
            pressX = mx;
            pressY = my;
        });
        // Buttons are laid out from the right; clear and reset only show when they would do something.
        int right = x + w - 2;
        if (bound) {
            right -= 14;
            chip(g, "\u2715", right, y + 2, 14, DANGER, () -> clear(m));
            if (over(right, y + 2, 14, 16)) g.text(font, "Remove all keys", SIDE + 128, 29, DANGER);
            right -= 2;
        }
        if (changed) {
            right -= 14;
            chip(g, "\u21ba", right, y + 2, 14, MUTED, () -> change(m, () -> {
                m.setKey(m.getDefaultKey());
                MissionControl.store.binds.removeIf(b -> b.action().equals(m.getName()));
            }));
            right -= 2;
        }
        right -= 14;
        chip(g, "+", right, y + 2, 14, TEXT, () -> {
            capture = m;
            adding = true;
            setFocused(null);
        });
        int capW = Math.min(columns() == 1 ? 120 : 52, w / 3);
        right -= capW + 2;
        g.text(font, font.plainSubstrByWidth(label(m), right - x - 8), x + 5, y + 6, clash ? DANGER : TEXT);
        chip(g, bound ? bindText(m) : "None", right, y + 2, capW, clash ? DANGER : bound ? accent() : MUTED, () -> {
            capture = m;
            adding = false;
            setFocused(null);
        });
    }

    private int columns() {
        return MissionControl.store.twoColumns && width - SIDE - 12 >= 300 ? 2 : 1;
    }

    private void clear(KeyMapping m) {
        change(m, () -> {
            m.setKey(InputConstants.UNKNOWN);
            MissionControl.store.binds.removeIf(b -> b.action().equals(m.getName()));
        });
    }

    private void remove(KeyMapping m, InputConstants.Key key) {
        change(m, () -> {
            if (m.saveString().equals(key.getName())) m.setKey(InputConstants.UNKNOWN);
            MissionControl.store.binds.removeIf(b -> b.action().equals(m.getName()) && Extras.key(b).equals(key));
        });
    }

    private List<String> groups() {
        List<String> all = new ArrayList<>();
        all.add(null);
        for (KeyMapping m : minecraft.options.keyMappings) {
            String name = m.getCategory().label().getString();
            if (!all.contains(name)) all.add(name);
        }
        return all;
    }

    private void step(List<String> groups, int by) {
        category = groups.get(Math.floorMod(groups.indexOf(category) + by, groups.size()));
        scroll = 0;
    }

    private void cap(GuiGraphicsExtractor g, InputConstants.Key key, String text, int x, int y, int w, int h) {
        List<KeyMapping> used = on(key);
        int color = used.isEmpty() ? 0xFF2A2F3B : used.stream().anyMatch(this::conflicted) ? 0xFF8E3440 : 0xFF23706B;
        if (key.equals(selected)) color = 0xFFB08A2E;
        g.fill(x, y, x + w, y + h, over(x, y, w, h) ? 0xFF556070 : color);
        g.centeredText(font, font.plainSubstrByWidth(text, w - 2), x + w / 2, y + (h - 8) / 2, TEXT);
        if (over(x, y, w, h) && !used.isEmpty()) {
            g.text(font, font.plainSubstrByWidth(String.join(", ", used.stream().map(this::label).toList()),
                    Math.max(40, width - SIDE - 240)), SIDE + 128, 29, accent());
        }
        zone(x, y, w, h, () -> selected = key);
        caps.add(new Cap(key, x, y, w, h));
    }

    /** Applies a binding change and remembers how to undo it. */
    private void change(KeyMapping m, Runnable edit) {
        InputConstants.Key before = InputConstants.getKey(m.saveString());
        List<Store.Bind> binds = new ArrayList<>(MissionControl.store.binds);
        History.push(() -> {
            m.setKey(before);
            MissionControl.store.binds = binds;
            saveKeys();
        });
        edit.run();
        saveKeys();
    }

    private void saveKeys() {
        KeyMapping.resetMapping();
        minecraft.options.save();
        MissionControl.store.save();
    }

    private void assign(KeyMapping m, boolean add, InputConstants.Key key, boolean mouse) {
        boolean ctrl = Extras.ctrl(), shift = Extras.shift(), alt = Extras.alt();
        // A modifier bound on its own is a plain key, not part of a combo.
        if (!mouse && isModifier(key.getValue())) ctrl = shift = alt = false;
        boolean combo = ctrl || shift || alt;
        Store.Bind bind = new Store.Bind(m.getName(), mouse, key.getValue(), ctrl, shift, alt);
        change(m, () -> {
            if (!add) {
                MissionControl.store.binds.removeIf(b -> b.action().equals(m.getName()));
                m.setKey(combo ? InputConstants.UNKNOWN : key);
                if (combo) MissionControl.store.binds.add(bind);
            } else if (m.isUnbound() && !combo) {
                m.setKey(key);
            } else if (!MissionControl.store.binds.contains(bind)) {
                MissionControl.store.binds.add(bind);
            }
        });
    }

    // ---- Input ----

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (capture != null) {
            assign(capture, adding, InputConstants.Type.MOUSE.getOrCreate(event.button()), true);
            capture = null;
            return true;
        }
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && clickZones(event)) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging != null) {
            KeyMapping m = dragging;
            dragging = null;
            if (Math.abs(event.x() - pressX) + Math.abs(event.y() - pressY) <= 6) {
                if (selected != null) assign(m, true, selected, isMouseKey(selected));
                else {
                    capture = m;
                    adding = false;
                    setFocused(null);
                }
            } else {
                // Only key caps accept a drop.
                for (Cap c : caps) {
                    if (event.x() >= c.x && event.y() >= c.y && event.x() < c.x + c.w && event.y() < c.y + c.h) {
                        assign(m, false, c.key, isMouseKey(c.key));
                        break;
                    }
                }
            }
            return true;
        }
        return super.mouseReleased(event);
    }

    private static boolean isMouseKey(InputConstants.Key key) {
        return key.getName().startsWith("key.mouse");
    }

    private static boolean isModifier(int code) {
        return code >= SDLScancode.SDL_SCANCODE_LCTRL && code <= SDLScancode.SDL_SCANCODE_RGUI;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (capture == null && !finding) return super.keyPressed(event);
        if (event.isEscape()) {
            capture = null;
            finding = false;
            return true;
        }
        InputConstants.Key key = InputConstants.getKey(event);
        if (finding) {
            selected = key;
            finding = false;
            scroll = 0;
        } else if (isModifier(key.getValue())) {
            loneModifier = key.getValue();
        } else {
            assign(capture, adding, key, false);
            capture = null;
            loneModifier = -1;
        }
        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        InputConstants.Key key = InputConstants.getKey(event);
        if (capture != null && key.getValue() == loneModifier) {
            assign(capture, adding, key, false);
            capture = null;
            loneModifier = -1;
            return true;
        }
        return super.keyReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        scroll = Math.max(0, scroll - (int) Math.signum(vertical) * 2);
        return true;
    }

    // ---- Keyboard layout: "name:width", "_" is a gap ----

    private static String[][] keyboard(boolean iso) {
        String[] f = "ESCAPE _ F1 F2 F3 F4 _:0.5 F5 F6 F7 F8 _:0.5 F9 F10 F11 F12 _:0.5 PRINTSCREEN SCROLLLOCK PAUSE".split(" ");
        String[] n = "GRAVE 1 2 3 4 5 6 7 8 9 0 MINUS EQUALS BACKSPACE:2 _:0.5 INSERT HOME PAGEUP".split(" ");
        String[] q = ("TAB:1.5 Q W E R T Y U I O P LEFTBRACKET RIGHTBRACKET " + (iso ? "_:1.5" : "BACKSLASH:1.5")
                + " _:0.5 DELETE END PAGEDOWN").split(" ");
        String[] a = ("CAPSLOCK:1.75 A S D F G H J K L SEMICOLON APOSTROPHE "
                + (iso ? "NONUSHASH RETURN:1.25" : "RETURN:2.25")).split(" ");
        String[] z = ((iso ? "LSHIFT:1.25 NONUSBACKSLASH" : "LSHIFT:2.25")
                + " Z X C V B N M COMMA PERIOD SLASH RSHIFT:2.75 _:1.5 UP").split(" ");
        String[] s = "LCTRL:1.25 LGUI:1.25 LALT:1.25 SPACE:6.25 RALT:1.25 RGUI:1.25 _:1.25 RCTRL:1.25 _:0.5 LEFT DOWN RIGHT".split(" ");
        return new String[][] {f, n, q, a, z, s};
    }

    private static int scancode(String name) {
        try {
            return SDLScancode.class.getField("SDL_SCANCODE_" + name).getInt(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(name, e);
        }
    }
}
