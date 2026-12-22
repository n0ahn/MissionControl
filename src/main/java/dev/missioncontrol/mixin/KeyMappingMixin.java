package dev.missioncontrol.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import dev.missioncontrol.Extras;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyMapping.class)
public class KeyMappingMixin {
    @Inject(method = "click", at = @At("HEAD"), cancellable = true)
    private static void missioncontrol$click(InputConstants.Key key, CallbackInfo ci) {
        if (Extras.click(key)) ci.cancel();
    }

    @Inject(method = "set", at = @At("HEAD"), cancellable = true)
    private static void missioncontrol$set(InputConstants.Key key, boolean state, CallbackInfo ci) {
        if (Extras.set(key, state)) ci.cancel();
    }
}
