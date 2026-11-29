package mcjty.rftoolsdim.mixin;

import mcjty.rftoolsdim.dimension.additional.SkyDimletType;
import mcjty.rftoolsdim.dimension.client.RFToolsDimensionSpecialEffects;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {

    @Shadow
    @Final
    private LevelRenderState levelRenderState;

    @Inject(method = "extractLevel", at = @At("RETURN"))
    private void rftoolsdim$disableClouds(CallbackInfo callback) {
        if (SkyDimletType.NOCLOUDS.match(RFToolsDimensionSpecialEffects.skyMask())) {
            levelRenderState.cloudColor = 0;
        }
    }
}
