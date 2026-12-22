package dev.missioncontrol.mixin;

import dev.missioncontrol.Fullbright;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightmapRenderStateExtractor.class)
public class LightmapMixin {
    @Inject(method = "extract", at = @At("TAIL"))
    private void missioncontrol$brighten(LightmapRenderState state, float partialTick, CallbackInfo ci) {
        float light = Fullbright.strength();
        if (!state.needsUpdate || light <= 0) return;
        state.ambientColor = new Vector3f(light, light, light);
        state.darknessEffectScale = 0;
        if (light >= 1) state.bossOverlayWorldDarkening = 0;
    }
}
