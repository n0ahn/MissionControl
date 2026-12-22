package dev.missioncontrol.mixin;

import dev.missioncontrol.MissionControl;
import dev.missioncontrol.screen.Page;
import dev.missioncontrol.screen.SettingsPage;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Opens MissionControl wherever the game would open the Options menu. */
@Mixin(Gui.class)
public class GuiMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen missioncontrol$replace(Screen next) {
        if (next instanceof OptionsScreen && MissionControl.store != null
                && MissionControl.store.replaceMenu && !Page.isClassic(next)) {
            return new SettingsPage(((Gui) (Object) this).screen(), "home", "");
        }
        return next;
    }
}
