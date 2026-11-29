package mcjty.rftoolsdim.mixin;

import mcjty.rftoolsdim.dimension.additional.MobSpawnState;

import mcjty.rftoolsdim.setup.GameEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Mob.class)
public abstract class MobMixin implements MobSpawnState {

    @Unique
    private boolean rftoolsdim$blocked;

    @Inject(method = "finalizeSpawn", at = @At("RETURN"))
    private void rftoolsdim$configureSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
                                          SpawnGroupData data, CallbackInfoReturnable<SpawnGroupData> callback) {
        rftoolsdim$blocked = GameEvents.configureSpawn((Mob) (Object) this, reason);
    }

    @Override
    public boolean rftoolsdim$isBlocked() {
        return rftoolsdim$blocked;
    }
}
