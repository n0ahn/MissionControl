package dev.missioncontrol;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.sounds.SoundSource;

/** Every vanilla setting, discovered from the Options class so none are left out. */
public final class Settings {
    public record Entry(String id, OptionInstance<?> option, String name, String words, String help) {
        public Object value() { return option.get(); }

        private Object initial() {
            try {
                Field f = OptionInstance.class.getDeclaredField("initialValue");
                f.setAccessible(true);
                return f.get(option);
            } catch (ReflectiveOperationException e) {
                return value();
            }
        }

        public boolean changed() { return !Objects.equals(value(), initial()); }
        public void reset() { put(option, initial()); }
    }

    @SuppressWarnings("unchecked")
    public static <T> void put(OptionInstance<T> option, Object value) {
        option.set((T) value);
    }

    /** Extra words people might search for. */
    private static final Map<String, String> SYNONYMS = Map.ofEntries(
            Map.entry("gamma", "brightness light dark"),
            Map.entry("fov", "field of view zoom wide"),
            Map.entry("framerateLimit", "fps max frame rate lag"),
            Map.entry("enableVsync", "tearing fps"),
            Map.entry("renderDistance", "chunks view far lag fps"),
            Map.entry("guiScale", "interface size ui hud"),
            Map.entry("sensitivity", "mouse speed aim"),
            Map.entry("bobView", "shake camera walking motion sickness"),
            Map.entry("fullscreen", "window screen"),
            Map.entry("showSubtitles", "captions text sound"));

    private static final Map<String, String> HELP = Map.ofEntries(
            Map.entry("renderDistance", "How far you can see. Big effect on performance."),
            Map.entry("simulationDistance", "How far the world stays active. Affects performance."),
            Map.entry("framerateLimit", "Highest frame rate the game will draw."),
            Map.entry("enableVsync", "Syncs frames to your screen. Stops tearing, can add input delay."),
            Map.entry("gamma", "Makes dark areas easier to see. No performance cost."),
            Map.entry("fov", "How wide your view is."),
            Map.entry("guiScale", "Size of menus and the HUD."),
            Map.entry("particles", "Amount of particle effects. Fewer can help performance."),
            Map.entry("entityDistanceScaling", "How far away mobs and items are drawn."),
            Map.entry("biomeBlendRadius", "Smooths colors between biomes. Costs performance when building chunks."),
            Map.entry("sensitivity", "How fast the camera turns with the mouse."),
            Map.entry("bobView", "Camera movement while walking."),
            Map.entry("autoJump", "Jumps up single blocks for you."),
            Map.entry("fovEffectScale", "How much speed effects change your view."),
            Map.entry("screenEffectScale", "Strength of nausea and portal distortion."));

    public static List<Entry> all() {
        Options options = Minecraft.getInstance().options;
        List<Entry> list = new ArrayList<>();
        for (Field field : Options.class.getDeclaredFields()) {
            if (!OptionInstance.class.isAssignableFrom(field.getType())) continue;
            try {
                field.setAccessible(true);
                add(list, options, field.getName(), (OptionInstance<?>) field.get(options));
            } catch (ReflectiveOperationException | RuntimeException ignored) { }
        }
        for (SoundSource source : SoundSource.values()) {
            add(list, options, "volume " + source.name().toLowerCase(Locale.ROOT),
                    options.getSoundSourceOptionInstance(source));
        }
        list.sort(java.util.Comparator.comparing(e -> e.name().toLowerCase(Locale.ROOT)));
        return list;
    }

    private static void add(List<Entry> list, Options options, String id, OptionInstance<?> option) {
        if (option == null || list.stream().anyMatch(e -> e.option() == option)) return;
        // The widget label reads "Name: value", which gives us the translated name.
        String label = option.createButton(options).getMessage().getString();
        int colon = label.indexOf(':');
        String name = colon > 0 ? label.substring(0, colon) : label;
        String spaced = id.replaceAll("([a-z])([A-Z])", "$1 $2");
        list.add(new Entry(id, option, name, name + " " + spaced + " " + SYNONYMS.getOrDefault(id, ""),
                HELP.getOrDefault(id, "")));
    }
}
