package dev.missioncontrol;

import com.google.gson.Gson;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class Profiles {
    public static class Profile {
        public String name = "";
        public Map<String, String> settings = new LinkedHashMap<>();
        public Map<String, String> keys = new LinkedHashMap<>();
        public List<Store.Bind> binds = new ArrayList<>();
    }

    private static final String PREFIX = "BS1:";

    public static Profile capture(String name) {
        Profile p = new Profile();
        p.name = name;
        for (Settings.Entry e : Settings.all()) {
            Object v = e.value();
            if (v instanceof Enum<?> en) p.settings.put(e.id(), en.name());
            else if (v instanceof Boolean || v instanceof Integer || v instanceof Double || v instanceof String) {
                p.settings.put(e.id(), v.toString());
            }
        }
        for (KeyMapping m : Minecraft.getInstance().options.keyMappings) p.keys.put(m.getName(), m.saveString());
        p.binds.addAll(MissionControl.store.binds);
        return p;
    }

    /** Applies a profile and remembers the old state for Undo. */
    public static void apply(Profile p) {
        Profile before = capture("undo");
        History.push(() -> load(before));
        load(p);
    }

    private static void load(Profile p) {
        Minecraft mc = Minecraft.getInstance();
        for (Settings.Entry e : Settings.all()) {
            String text = p.settings.get(e.id());
            if (text == null) continue;
            try {
                Object v = e.value();
                if (v instanceof Boolean) Settings.put(e.option(), Boolean.parseBoolean(text));
                else if (v instanceof Integer) Settings.put(e.option(), Integer.parseInt(text));
                else if (v instanceof Double) Settings.put(e.option(), Double.parseDouble(text));
                else if (v instanceof String) Settings.put(e.option(), text);
                else if (v instanceof Enum<?> en) {
                    for (Object c : en.getDeclaringClass().getEnumConstants()) {
                        if (((Enum<?>) c).name().equals(text)) Settings.put(e.option(), c);
                    }
                }
            } catch (RuntimeException ignored) { }
        }
        loadKeys(p);
        mc.options.save();
    }

    private static void loadKeys(Profile p) {
        for (KeyMapping m : Minecraft.getInstance().options.keyMappings) {
            String key = p.keys.get(m.getName());
            if (key == null) continue;
            try {
                m.setKey(InputConstants.getKey(key));
            } catch (RuntimeException ignored) { }
        }
        if (p.binds != null) {
            MissionControl.store.binds = new ArrayList<>(p.binds.stream()
                    .filter(b -> b != null && b.action() != null).toList());
        }
        KeyMapping.resetMapping();
        Minecraft.getInstance().options.save();
        MissionControl.store.save();
    }

    /** Keybinds only, as a short text to send to a friend. */
    public static String shareCode() {
        Profile p = capture("shared");
        p.settings.clear();
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (GZIPOutputStream zip = new GZIPOutputStream(bytes)) {
                zip.write(new Gson().toJson(p).getBytes(StandardCharsets.UTF_8));
            }
            return PREFIX + Base64.getEncoder().encodeToString(bytes.toByteArray());
        } catch (IOException e) {
            return "";
        }
    }

    /** Returns null if the text is not a valid code. */
    public static Profile fromCode(String code) {
        if (code == null || !code.startsWith(PREFIX) || code.length() > 100_000) return null;
        try (GZIPInputStream zip = new GZIPInputStream(new ByteArrayInputStream(
                Base64.getDecoder().decode(code.substring(PREFIX.length()).trim())))) {
            Profile p = new Gson().fromJson(new String(zip.readNBytes(500_000), StandardCharsets.UTF_8), Profile.class);
            if (p == null || p.keys == null) return null;
            p.settings = new LinkedHashMap<>();
            return p;
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** A printable page listing every bound action. */
    public static Path cheatSheet() throws IOException {
        StringBuilder html = new StringBuilder("<meta charset='utf-8'><title>Keybinds</title><style>"
                + "body{font:15px sans-serif;background:#14161c;color:#fff;columns:3 260px;padding:24px}"
                + "h2{color:#5ad1c8;font-size:16px}p{display:flex;justify-content:space-between;margin:4px 0}"
                + "b{background:#282d39;border-radius:5px;padding:1px 8px}</style>");
        String group = "";
        KeyMapping[] mappings = Minecraft.getInstance().options.keyMappings.clone();
        java.util.Arrays.sort(mappings, java.util.Comparator.comparing(m -> m.getCategory().label().getString()));
        for (KeyMapping m : mappings) {
            List<String> keys = new ArrayList<>();
            if (!m.isUnbound()) keys.add(m.getTranslatedKeyMessage().getString());
            for (Store.Bind b : MissionControl.store.binds) {
                if (b.action().equals(m.getName())) keys.add((b.ctrl() ? "Ctrl+" : "") + (b.shift() ? "Shift+" : "")
                        + (b.alt() ? "Alt+" : "") + Extras.key(b).getDisplayName().getString());
            }
            if (keys.isEmpty()) continue;
            String next = m.getCategory().label().getString();
            if (!next.equals(group)) html.append("<h2>").append(escape(group = next)).append("</h2>");
            html.append("<p>").append(escape(Component.translatable(m.getName()).getString()))
                    .append("<b>").append(escape(String.join(", ", keys))).append("</b></p>");
        }
        Path file = FabricLoader.getInstance().getGameDir().resolve("keybind-cheatsheet.html");
        Files.writeString(file, html);
        return file;
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
