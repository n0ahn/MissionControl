package dev.missioncontrol.screen;

import dev.missioncontrol.MissionControl;
import dev.missioncontrol.Search;
import dev.missioncontrol.Settings;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/** Just a search bar: type, then press Enter. */
public class PaletteScreen extends UiScreen {
    private final List<AbstractWidget> widgets = new ArrayList<>();
    private List<Settings.Entry> all;
    private List<Settings.Entry> found = List.of();
    private String query = "";
    private boolean dirty = true;

    public PaletteScreen() {
        super("Command palette");
    }

    @Override
    protected void init() {
        all = Settings.all();
        widgets.clear();
        EditBox box = new EditBox(font, width / 2 - 120, 30, 240, 20, Component.literal("Search"));
        box.setHint(Component.literal("Type a setting, then press Enter"));
        box.setValue(query);
        box.setResponder(v -> { query = v; dirty = true; });
        addRenderableWidget(box);
        setInitialFocus(box);
        dirty = true;
    }

    private void refresh() {
        dirty = false;
        widgets.forEach(this::removeWidget);
        widgets.clear();
        found = query.isBlank() ? List.of()
                : all.stream().filter(e -> Search.matches(query, e.words())).limit(6).toList();
        for (int i = 0; i < found.size(); i++) {
            AbstractWidget w = found.get(i).option().createButton(minecraft.options);
            w.setX(width / 2 - 120);
            w.setY(54 + i * 22);
            w.setWidth(240);
            widgets.add(addRenderableWidget(w));
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        if (dirty) refresh();
        g.fill(width / 2 - 128, 22, width / 2 + 128, 62 + found.size() * 22, BG);
        if (!query.isBlank()) {
            g.centeredText(font, "Shift+Enter: search keybinds", width / 2, 68 + found.size() * 22, MUTED);
        }
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!event.isConfirmation() || query.isBlank()) return super.keyPressed(event);
        if (event.hasShiftDown()) {
            minecraft.gui.setScreen(new KeysScreen(null, query));
        } else if (!found.isEmpty() && found.getFirst().value() instanceof Boolean on) {
            // On/off settings flip right away.
            Settings.put(found.getFirst().option(), !on);
            MissionControl.store.used(found.getFirst().id());
            dirty = true;
        } else {
            minecraft.gui.setScreen(new SettingsPage(null, "home", query));
        }
        return true;
    }

    @Override
    public void onClose() {
        minecraft.options.save();
        MissionControl.store.save();
        super.onClose();
    }
}
