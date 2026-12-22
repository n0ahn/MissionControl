package dev.missioncontrol;

import net.minecraft.client.Minecraft;

public final class Fullbright {
    public static final String[] NAMES = {"Off", "Soft", "Full", "Auto"};
    public static final String[] HELP = {
            "Normal Minecraft lighting.",
            "Lifts dark areas but keeps some shading.",
            "Everything is fully lit.",
            "Fully lit only while you are standing somewhere dark."};

    public static int mode() {
        return Math.floorMod(MissionControl.store.fullbright, NAMES.length);
    }

    public static void set(int mode) {
        MissionControl.store.fullbright = Math.floorMod(mode, NAMES.length);
        MissionControl.store.save();
    }

    /** Minimum ambient light to apply, 0 for none. */
    public static float strength() {
        if (MissionControl.store == null) return 0;
        return switch (mode()) {
            case 1 -> 0.4f;
            case 2 -> 1f;
            case 3 -> {
                var player = Minecraft.getInstance().player;
                yield player != null && player.level().getMaxLocalRawBrightness(player.blockPosition()) < 8 ? 1f : 0f;
            }
            default -> 0f;
        };
    }
}
