package mcjty.rftoolsdim.mixin;

import mcjty.rftoolsdim.dimension.client.RFToolsDimensionSpecialEffects;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {

    @Inject(method = "setupFog", at = @At("RETURN"))
    private void rftoolsdim$applyFog(Camera camera, int viewDistance, DeltaTracker delta,
                                    float darken, ClientLevel level, CallbackInfoReturnable<FogData> callback) {
        if (camera.getFluidInCamera() == FogType.NONE && !(camera.entity() instanceof LivingEntity living
                && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS)))) {
            RFToolsDimensionSpecialEffects.applyFog(callback.getReturnValue(), RFToolsDimensionSpecialEffects.skyMask(level));
        }
    }
}
