package dev.missioncontrol.screen;

import dev.missioncontrol.MissionControl;
import dev.missioncontrol.Fullbright;
import net.fabricmc.loader.api.FabricLoader;
import dev.missioncontrol.History;
import dev.missioncontrol.Profiles;
import dev.missioncontrol.Search;
import dev.missioncontrol.Settings;
import dev.missioncontrol.Store;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;

public class SettingsPage extends Page {
    private static final int ROW = 28, TOP = 70;
    /** Section -> setting ids. Anything not listed shows up under Other, so nothing is lost. */
    private static final Map<String, Map<String, String>> LAYOUT = new LinkedHashMap<>();

    private static void section(String page, String title, String ids) {
        LAYOUT.computeIfAbsent(page, k -> new LinkedHashMap<>()).put(title, ids);
    }

    static {
        section("video", "Lighting", "gamma");
        section("video", "Performance", "graphicsPreset renderDistance simulationDistance framerateLimit enableVsync inactivityFpsLimit prioritizeChunkUpdates");
        section("video", "Display", "fullscreen exclusiveFullscreen guiScale fov preferredGraphicsBackend");
        section("video", "Quality", "particles cloudStatus cloudRange ambientOcclusion biomeBlendRadius mipmapLevels entityShadows entityDistanceScaling improvedTransparency textureFiltering maxAnisotropyBit cutoutLeaves weatherRadius chunkSectionFadeInTime vignette menuBackgroundBlurriness");
        section("controls", "Mouse", "sensitivity invertMouseX invertYMouse rawMouseInput mouseWheelSensitivity discreteMouseScroll touchscreen allowCursorChanges");
        section("controls", "Movement", "toggleCrouch toggleSprint toggleAttack toggleUse autoJump sprintWindow rotateWithMinecart");
        section("controls", "Inventory", "operatorItemsTab");
        section("chat", "Chat", "chatVisibility chatColors chatLinks chatLinksPrompt chatOpacity chatScale chatWidth chatHeightFocused chatHeightUnfocused chatLineSpacing chatDelay autoSuggestions hideMatchedNames onlyShowSecureChat saveChatDrafts reducedDebugInfo");
        section("access", "Vision", "highContrast highContrastBlockOutline textBackgroundOpacity backgroundForChatOnly darknessEffectScale glintSpeed glintStrength damageTiltStrength panoramaSpeed darkMojangStudiosBackground");
        section("access", "Motion", "bobView fovEffectScale screenEffectScale hideLightningFlash hideSplashTexts");
        section("access", "Narrator and subtitles", "narrator narratorHotkey showSubtitles notificationDisplayTime");
    }

    private final List<Settings.Entry> entries = new ArrayList<>();
    private final List<AbstractWidget> widgets = new ArrayList<>();
    private final List<Settings.Entry> shown = new ArrayList<>();
    private final Map<String, Object> last = new HashMap<>();
    private final Map<String, Long> edited = new HashMap<>();
    private boolean dirty = true;
    private int tab;

    public SettingsPage(Screen parent, String page, String query) {
        super(parent, page, query);
    }

    @Override
    protected void init() {
        super.init();
        if (entries.isEmpty()) {
            entries.addAll(Settings.all());
            entries.forEach(e -> last.put(e.id(), e.value()));
            // One automatic backup per day, taken before anything is touched.
            long today = LocalDate.now().toEpochDay();
            if (MissionControl.store.backupDay != today) {
                MissionControl.store.backup = Profiles.capture("Automatic backup");
                MissionControl.store.backupDay = today;
                MissionControl.store.save();
            }
        }
        widgets.clear();
        dirty = true;
    }

    @Override
    protected void queryChanged() { dirty = true; }

    @Override
    protected void columnsChanged() { dirty = true; }

    private static String pageOf(Settings.Entry e) {
        if (e.id().startsWith("volume ")) return "audio";
        for (var page : LAYOUT.entrySet()) {
            for (String ids : page.getValue().values()) {
                if ((" " + ids + " ").contains(" " + e.id() + " ")) return page.getKey();
            }
        }
        return "other";
    }

    /** The section tabs of this page, each with its settings. */
    private Map<String, List<Settings.Entry>> sections() {
        Map<String, List<Settings.Entry>> result = new LinkedHashMap<>();
        Store store = MissionControl.store;
        if (page.equals("home")) {
            result.put("Favorites", entries.stream().filter(e -> store.favorites.contains(e.id())).toList());
            result.put("Recent", store.recent.stream()
                    .flatMap(id -> entries.stream().filter(e -> e.id().equals(id))).toList());
            result.put("Changed", entries.stream().filter(Settings.Entry::changed).toList());
        } else if (LAYOUT.containsKey(page)) {
            LAYOUT.get(page).forEach((title, ids) -> result.put(title, java.util.Arrays.stream(ids.split(" "))
                    .flatMap(id -> entries.stream().filter(e -> e.id().equals(id))).toList()));
        } else {
            result.put(page.equals("audio") ? "Volume and sound" : "Everything else",
                    entries.stream().filter(e -> pageOf(e).equals(page)).toList());
        }
        return result;
    }

    private String section() {
        List<String> names = new ArrayList<>(sections().keySet());
        return names.get(Math.min(tab, names.size() - 1));
    }

    private int columns() { return MissionControl.store.twoColumns && width - SIDE >= 300 ? 2 : 1; }
    private int cell() { return (width - SIDE - 12) / columns(); }

    private void rebuild() {
        dirty = false;
        widgets.forEach(this::removeWidget);
        widgets.clear();
        shown.clear();
        List<Settings.Entry> items = query.isBlank() ? sections().get(section())
                : entries.stream().filter(e -> Search.matches(query, e.words())).toList();
        int columns = columns(), rows = Math.max(1, (height - TOP - 16) / ROW);
        scroll = Math.max(0, Math.min(scroll, (items.size() + columns - 1) / columns - rows));
        for (int i = scroll * columns; i < Math.min(items.size(), (scroll + rows) * columns); i++) {
            int at = i - scroll * columns;
            AbstractWidget w = items.get(i).option().createButton(minecraft.options);
            w.setX(SIDE + 8 + at % columns * cell() + 19);
            w.setY(TOP + at / columns * ROW);
            w.setWidth(cell() - 43);
            shown.add(items.get(i));
            widgets.add(addRenderableWidget(w));
        }
    }

    @Override
    public void tick() {
        long now = System.currentTimeMillis();
        for (Settings.Entry e : entries) {
            Object old = last.get(e.id()), value = e.value();
            if (Objects.equals(old, value)) continue;
            if (now - edited.getOrDefault(e.id(), 0L) > 1000) {
                History.push(() -> Settings.put(e.option(), old));
            }
            edited.put(e.id(), now);
            last.put(e.id(), value);
            MissionControl.store.used(e.id());
        }
    }

    @Override
    protected void undo() {
        super.undo();
        entries.forEach(e -> last.put(e.id(), e.value()));
        dirty = true;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        if (dirty) rebuild();
        frame(g, mouseX, mouseY);
        Store store = MissionControl.store;
        int x = SIDE + 8;
        String help = "";
        if (query.isBlank()) {
            int cx = x, i = 0;
            for (String name : sections().keySet()) {
                int w = font.width(name) + 12, index = i++;
                chip(g, name, cx, 27, w, index == tab ? accent() : MUTED, () -> {
                    tab = index;
                    scroll = 0;
                    dirty = true;
                });
                if (index == tab) g.fill(cx + 3, 44, cx + w - 3, 45, accent());
                cx += w + 4;
            }
            if (page.equals("home") || section().equals("Lighting")) {
                g.text(font, "Fullbright", x, 53, TEXT);
                for (int m = 0; m < Fullbright.NAMES.length; m++) {
                    int mode = m, bx = x + 58 + m * 42;
                    boolean on = Fullbright.mode() == m;
                    chip(g, Fullbright.NAMES[m], bx, 49, 40, on ? accent() : MUTED, () -> Fullbright.set(mode));
                    if (on) g.fill(bx + 3, 66, bx + 37, 67, accent());
                    if (over(bx, 49, 40, 16)) help = Fullbright.HELP[m];
                }
            } else if (section().equals("Performance")) {
                g.text(font, "Preset", x, 53, TEXT);
                chip(g, "Max FPS", x + 40, 49, 52, TEXT, () -> preset(6, 5, "MINIMAL", false));
                chip(g, "Balanced", x + 96, 49, 52, TEXT, () -> preset(12, 8, "DECREASED", true));
                chip(g, "Pretty", x + 152, 49, 44, TEXT, () -> preset(20, 12, "ALL", true));
                g.text(font, minecraft.getFps() + " FPS", width - 52, 53, accent());
            }
        } else {
            g.text(font, "Results for \u201c" + query + "\u201d", x, 31, MUTED);
        }
        if (page.equals("home")) {
            chip(g, "Theme", width - 50, 27, 44, accent(), () -> {
                store.accent = (store.accent + 1) % 4;
                store.save();
            });
        }
        for (int i = 0; i < shown.size(); i++) {
            Settings.Entry e = shown.get(i);
            int cx = x + i % columns() * cell(), y = TOP + i / columns() * ROW + 2;
            boolean favorite = store.favorites.contains(e.id());
            chip(g, favorite ? "\u2605" : "\u2606", cx, y, 17, favorite ? accent() : MUTED, () -> {
                if (!store.favorites.remove(e.id())) store.favorites.add(e.id());
                store.save();
                dirty = true;
            });
            if (e.changed()) chip(g, "\u21ba", cx + cell() - 22, y, 17, DANGER, () -> {
                e.reset();
                tick();
                dirty = true;
            });
            if (over(cx, y - 2, cell(), ROW)) help = e.help();
        }
        if (shown.isEmpty()) {
            g.text(font, page.equals("home") ? "Star a setting to pin it here." : "Nothing found.", x, TOP + 6, MUTED);
        }
        if (page.equals("other") && query.isBlank()) {
            int y = height - 34;
            chip(g, "Skin", x, y, 44, TEXT, this::openSkin);
            chip(g, "Language", x + 48, y, 60, TEXT, this::openLanguage);
            chip(g, "Classic menu", x + 112, y, 76, TEXT, this::openClassic);
            if (FabricLoader.getInstance().isModLoaded("modmenu")) chip(g, "Mods", x + 192, y, 40, TEXT, this::openMods);
            g.text(font, "Replace Options", x, y - 14, MUTED);
            toggle(g, x + font.width("Replace Options") + 6, y - 18, store.replaceMenu, () -> {
                store.replaceMenu = !store.replaceMenu;
                store.save();
            });
        }
        super.extractRenderState(g, mouseX, mouseY, delta);
        if (!help.isEmpty()) g.text(font, font.plainSubstrByWidth(help, width - SIDE - 14), x, height - 11, MUTED);
    }

    private void preset(int render, int simulation, String particles, boolean shadows) {
        Profiles.Profile p = new Profiles.Profile();
        p.settings.put("renderDistance", String.valueOf(render));
        p.settings.put("simulationDistance", String.valueOf(simulation));
        p.settings.put("particles", particles);
        p.settings.put("entityShadows", String.valueOf(shadows));
        p.binds = null;
        Profiles.apply(p);
        entries.forEach(e -> last.put(e.id(), e.value()));
        dirty = true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        scroll = Math.max(0, scroll - (int) Math.signum(vertical));
        dirty = true;
        return true;
    }
}
