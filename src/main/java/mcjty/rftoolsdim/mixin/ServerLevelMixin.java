package mcjty.rftoolsdim.mixin;

import mcjty.rftoolsdim.dimension.additional.MobSpawnState;

import mcjty.rftoolsdim.dimension.additional.DimensionWeather;
import mcjty.rftoolsdim.dimension.terraintypes.RFToolsChunkGenerator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {

    @Unique
    private Long rftoolsdim$seed;

    // The generator is available here, before ServerChunkCache creates its noise and structure state.
    @ModifyVariable(method = "<init>", at = @At("STORE"), ordinal = 0)
    private ChunkGenerator rftoolsdim$initializeSeed(ChunkGenerator generator) {
        rftoolsdim$seed = RFToolsChunkGenerator.initializeLevelSeed((ServerLevel) (Object) this, generator);
        return generator;
    }

    @Inject(method = "getSeed", at = @At("HEAD"), cancellable = true)
    private void rftoolsdim$getSeed(CallbackInfoReturnable<Long> callback) {
        if (rftoolsdim$seed != null) {
            callback.setReturnValue(rftoolsdim$seed);
        }
    }

    @Inject(method = "advanceWeatherCycle", at = @At("HEAD"), cancellable = true)
    private void rftoolsdim$advanceWeatherCycle(CallbackInfo callback) {
        if (DimensionWeather.tick((ServerLevel) (Object) this)) {
            callback.cancel();
        }
    }

    @Inject(method = "addEntity", at = @At("HEAD"), cancellable = true)
    private void rftoolsdim$filterSpawns(Entity entity, CallbackInfoReturnable<Boolean> callback) {
        if (entity instanceof MobSpawnState spawn && spawn.rftoolsdim$isBlocked()) {
            callback.setReturnValue(false);
        }
    }
}
