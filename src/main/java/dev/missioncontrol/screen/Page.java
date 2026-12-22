package dev.missioncontrol.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.missioncontrol.MissionControl;
import dev.missioncontrol.History;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** The shared frame: sidebar, search bar, undo and done. */
public abstract class Page extends UiScreen {
    protected static final int SIDE = 92;
    /** Vanilla Options screens the player asked for, which must not be replaced. */
    private static final Set<Screen> CLASSIC = Collections.newSetFromMap(new WeakHashMap<>());

    public static boolean isClassic(Screen screen) { return CLASSIC.contains(screen); }

    protected final Screen parent;
    protected final String page;
    protected String query;
    protected int scroll;
    private final long opened = System.currentTimeMillis();

    protected Page(Screen parent, String page, String query) {
        super("Mission Control");
        this.parent = parent;
        this.page = page;
        this.query = query;
    }

    @Override
    protected void init() {
        EditBox search = new EditBox(font, SIDE + 8, 5, Math.min(170, width - SIDE - 170), 16, Component.literal("Search"));
        search.setHint(Component.literal("Search everything..."));
        search.setValue(query);
        search.setResponder(v -> {
            query = v;
            scroll = 0;
            queryChanged();
        });
        addRenderableWidget(search);
        setInitialFocus(search);
    }

    protected void queryChanged() { }

    protected void columnsChanged() { }

    private void go(Screen screen) {
        MissionControl.store.save();
        minecraft.gui.setScreen(screen);
    }

    private void nav(GuiGraphicsExtractor g, String id, String label, int y, int h, Runnable action) {
        boolean current = page.equals(id);
        if (current || over(0, y, SIDE, h)) box(g, 4, y, SIDE - 8, h, current ? 0xFF2C3240 : 0xFF222733);
        if (current) g.fill(4, y + 2, 6, y + h - 2, accent());
        g.text(font, label, 11, y + (h - 8) / 2, current ? TEXT : MUTED);
        zone(0, y, SIDE, h, action);
    }

    /** Draws the background and sidebar. Call first in every page. */
    protected void frame(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        beginFrame(mouseX, mouseY);
        g.fill(0, 0, width, height, 0xF0111319);
        g.fill(0, 0, SIDE, height, 0xFF171A22);
        g.text(font, "Mission", 7, 8, TEXT);
        g.text(font, "Control", 7 + font.width("Mission "), 8, accent());
        // A short accent sweep when a page opens.
        float t = Math.min(1f, (System.currentTimeMillis() - opened) / 250f);
        g.fill(SIDE, 0, SIDE + (int) ((width - SIDE) * t * (2 - t)), 2, accent());

        String[][] items = {{"home", "Home"}, {"video", "Graphics"}, {"audio", "Sound"}, {"controls", "Controls"},
                {"keyboard", "Keyboard"}, {"chat", "Chat"}, {"access", "Accessibility"},
                {"packs", "Resource packs"}, {"profiles", "Profiles"}, {"other", "More"}};
        int h = Math.max(15, Math.min(21, (height - 28) / items.length));
        int y = 24;
        for (String[] item : items) {
            String id = item[0];
            nav(g, id, item[1], y, h - 2, () -> {
                if (id.equals("packs")) openPacks();
                else go(switch (id) {
                    case "keyboard" -> new KeysScreen(parent, "");
                    case "profiles" -> new ProfilesPage(parent);
                    default -> new SettingsPage(parent, id, "");
                });
            });
            y += h;
        }
        if (!page.equals("profiles")) {
            boolean two = MissionControl.store.twoColumns;
            chip(g, two ? "2 columns" : "1 column", width - 156, 5, 54, TEXT, () -> {
                MissionControl.store.twoColumns = !two;
                MissionControl.store.save();
                scroll = 0;
                columnsChanged();
            });
        }
        chip(g, "Undo", width - 98, 5, 42, History.isEmpty() ? MUTED : TEXT, this::undo);
        chip(g, "Done", width - 52, 5, 46, accent(), this::onClose);
    }

    protected void undo() { History.undo(); }

    /** Minecraft's own pack screen: it handles ordering, dropped files and warnings. */
    private void openPacks() {
        go(new PackSelectionScreen(minecraft.getResourcePackRepository(), repository -> {
            minecraft.options.updateResourcePacks(repository);
            minecraft.gui.setScreen(this);
        }, minecraft.getResourcePackDirectory(), Component.translatable("resourcePack.title")));
    }

    protected void openSkin() { go(new SkinCustomizationScreen(this, minecraft.options)); }

    protected void openLanguage() {
        go(new LanguageSelectScreen(this, minecraft.options, minecraft.getLanguageManager()));
    }

    protected void openMods() {
        go(com.terraformersmc.modmenu.api.ModMenuApi.createModsScreen(this));
    }

    /** Online options, difficulty, credits and the like still live in the vanilla menu. */
    protected void openClassic() {
        OptionsScreen classic = new OptionsScreen(this, minecraft.options);
        CLASSIC.add(classic);
        go(classic);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && clickZones(event)) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void onClose() {
        minecraft.options.save();
        MissionControl.store.save();
        minecraft.gui.setScreen(parent);
    }
}
