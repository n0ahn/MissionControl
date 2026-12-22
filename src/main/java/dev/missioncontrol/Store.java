package dev.missioncontrol;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;

public class Store {
    /** An additional key or combo for an action. */
    public record Bind(String action, boolean mouse, int code, boolean ctrl, boolean shift, boolean alt) {
        public boolean combo() { return ctrl || shift || alt; }
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("missioncontrol.json");

    public List<Bind> binds = new ArrayList<>();
    public Set<String> favorites = new LinkedHashSet<>();
    public List<String> recent = new ArrayList<>();
    public Set<String> seenActions = new LinkedHashSet<>();
    public boolean iso = true;
    public boolean replaceMenu = true;
    public int accent = 0;
    public int fullbright = 0;
    public boolean twoColumns = true;
    public List<Profiles.Profile> profiles = new ArrayList<>();
    public Profiles.Profile backup;
    public long backupDay;

    static Store load() {
        // Carry over settings saved under the mod's old name.
        Path old = FILE.resolveSibling("bettersettings.json");
        if (!Files.exists(FILE) && Files.exists(old)) {
            try {
                Files.copy(old, FILE);
            } catch (IOException ignored) { }
        }
        try {
            if (Files.exists(FILE)) {
                Store s = GSON.fromJson(Files.readString(FILE), Store.class);
                if (s != null) return s;
            }
        } catch (IOException | RuntimeException e) {
            // Keep the unreadable file so nothing is lost on the next save.
            try {
                Files.move(FILE, FILE.resolveSibling("missioncontrol.json.bak"),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) { }
        }
        return new Store();
    }

    public void used(String id) {
        recent.remove(id);
        recent.add(0, id);
        while (recent.size() > 12) recent.remove(recent.size() - 1);
    }

    public void save() {
        try {
            Files.writeString(FILE, GSON.toJson(this));
        } catch (IOException e) {
            org.slf4j.LoggerFactory.getLogger("missioncontrol").error("Could not save", e);
        }
    }
}
