package mcjty.rftoolsdim.mixin;

import mcjty.rftoolsdim.dimension.additional.SkyDimletType;
import mcjty.rftoolsdim.dimension.client.RFToolsDimensionSpecialEffects;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRenderer.class)
public abstract class SkyRendererMixin {

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void rftoolsdim$selectSky(ClientLevel level, float partialTicks, Camera camera, SkyRenderState state, CallbackInfo callback) {
        if (state.skybox == DimensionType.Skybox.NONE) {
            return;
        }
        long mask = RFToolsDimensionSpecialEffects.skyMask(level);
        if (SkyDimletType.END.match(mask) || SkyDimletType.BLACK.match(mask)
                || RFToolsDimensionSpecialEffects.skybox(mask) != null) {
            state.skybox = DimensionType.Skybox.END;
            state.endFlashIntensity = 0;
        }
    }

    @Inject(method = "renderEndSky", at = @At("HEAD"), cancellable = true)
    private void rftoolsdim$renderSky(CallbackInfo callback) {
        long mask = RFToolsDimensionSpecialEffects.skyMask();
        if (SkyDimletType.BLACK.match(mask)) {
            ((SkyRenderer) (Object) this).renderSkyDisc(0xff000000);
            callback.cancel();
        } else {
            var sky = RFToolsDimensionSpecialEffects.skybox(mask);
            if (sky != null) {
                sky.renderSky();
                callback.cancel();
            }
        }
    }
}
