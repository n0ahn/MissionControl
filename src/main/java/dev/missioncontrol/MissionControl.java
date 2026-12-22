package dev.missioncontrol;

import com.mojang.blaze3d.platform.InputConstants;
import dev.missioncontrol.screen.PaletteScreen;
import dev.missioncontrol.screen.SettingsPage;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.sdl.SDLScancode;

public class MissionControl implements ClientModInitializer {
    public static Store store;

    @Override
    public void onInitializeClient() {
        store = Store.load();
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("missioncontrol", "main"));
        KeyMapping open = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.missioncontrol.open",
                InputConstants.Type.KEYBOARD, SDLScancode.SDL_SCANCODE_O, category));
        KeyMapping palette = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.missioncontrol.palette",
                InputConstants.Type.KEYBOARD, SDLScancode.SDL_SCANCODE_U, category));

        KeyMapping bright = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.missioncontrol.fullbright",
                InputConstants.Type.KEYBOARD, SDLScancode.SDL_SCANCODE_B, category));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.gui.screen() != null) Extras.clear();
            while (bright.consumeClick()) Fullbright.set(Fullbright.mode() + 1);
            while (open.consumeClick()) mc.gui.setScreen(new SettingsPage(null, "home", ""));
            while (palette.consumeClick()) mc.gui.setScreen(new PaletteScreen());
        });
    }
}
