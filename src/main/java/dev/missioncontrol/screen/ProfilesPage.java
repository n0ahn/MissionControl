package dev.missioncontrol.screen;

import dev.missioncontrol.MissionControl;
import dev.missioncontrol.Profiles;
import dev.missioncontrol.Store;
import java.io.IOException;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

public class ProfilesPage extends Page {
    private static final String[] NAMES = {"PvP", "Building", "Recording", "Survival", "Chill"};
    private String status = "";
    private Profiles.Profile incoming;
    private Profiles.Profile deleting;

    public ProfilesPage(Screen parent) {
        super(parent, "profiles", "");
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        frame(g, mouseX, mouseY);
        Store store = MissionControl.store;
        int x = SIDE + 8, w = width - SIDE - 14;
        g.text(font, "Save the current setup as:", x, 30, MUTED);
        int cx = x;
        for (String name : NAMES) {
            chip(g, name, cx, 42, 54, TEXT, () -> {
                store.profiles.removeIf(p -> p.name.equals(name));
                store.profiles.add(Profiles.capture(name));
                store.save();
                status = "Saved " + name + ".";
            });
            cx += 57;
        }
        int y = 66;
        for (Profiles.Profile p : List.copyOf(store.profiles)) {
            box(g, x, y, w, 20, CARD);
            g.text(font, p.name, x + 8, y + 6, TEXT);
            chip(g, "Load", x + w - 90, y + 2, 40, accent(), () -> load(p));
            chip(g, deleting == p ? "Sure?" : "Delete", x + w - 46, y + 2, 42, DANGER, () -> {
                if (deleting != p) { deleting = p; return; }
                store.profiles.remove(p);
                store.save();
            });
            y += 22;
        }
        y += 4;
        if (store.backup != null) chip(g, "Restore today's backup", x, y, 130, TEXT, () -> load(store.backup));
        chip(g, "Copy share code", x + 134, y, 96, TEXT, () -> {
            minecraft.keyboardHandler.setClipboard(Profiles.shareCode());
            status = "Keybind code copied.";
        });
        y += 20;
        chip(g, incoming == null ? "Paste share code" : "Confirm import", x, y, 130, incoming == null ? TEXT : accent(), () -> {
            if (incoming != null) {
                load(incoming);
                incoming = null;
                return;
            }
            incoming = Profiles.fromCode(minecraft.keyboardHandler.getClipboard());
            status = incoming == null ? "The clipboard has no valid code."
                    : "This will replace " + incoming.keys.size() + " keybinds. Click again.";
        });
        chip(g, "Export cheat sheet", x + 134, y, 96, TEXT, () -> {
            try {
                status = "Saved " + Profiles.cheatSheet().getFileName() + " in your game folder.";
            } catch (IOException e) {
                status = "Could not save the cheat sheet.";
            }
        });
        g.text(font, status, x, y + 22, accent());
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    private void load(Profiles.Profile p) {
        Profiles.apply(p);
        status = "Loaded " + p.name + ". Undo brings the old setup back.";
    }
}
