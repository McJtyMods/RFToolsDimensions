package mcjty.rftoolsdim.mixin;

import com.mojang.renderpearl.api.commands.RenderPass;
import mcjty.rftoolsdim.dimension.additional.SkyDimletType;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Shadow;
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

    @Shadow
    private void renderSkyDisc(RenderPass pass, Vector3fc skyColor) {
        throw new AssertionError();
    }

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
    private void rftoolsdim$renderSky(RenderPass pass, CallbackInfo callback) {
        long mask = RFToolsDimensionSpecialEffects.skyMask();
        if (SkyDimletType.BLACK.match(mask)) {
            renderSkyDisc(pass, new Vector3f());
            callback.cancel();
        } else {
            var sky = RFToolsDimensionSpecialEffects.skybox(mask);
            if (sky != null) {
                sky.renderSky(pass);
                callback.cancel();
            }
        }
    }
}
