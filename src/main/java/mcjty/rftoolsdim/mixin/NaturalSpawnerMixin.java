package mcjty.rftoolsdim.mixin;

import mcjty.rftoolsdim.dimension.terraintypes.AttributeType;
import mcjty.rftoolsdim.dimension.terraintypes.RFToolsChunkGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashSet;

@Mixin(NaturalSpawner.class)
public abstract class NaturalSpawnerMixin {

    @Inject(method = "mobsAt", at = @At("RETURN"), cancellable = true)
    private static void rftoolsdim$adjustSpawns(ServerLevel level, StructureManager structures, ChunkGenerator generator,
                                               MobCategory category, BlockPos pos, Holder<Biome> biome,
                                               CallbackInfoReturnable<WeightedList<MobSpawnSettings.SpawnerData>> callback) {
        if (!(generator instanceof RFToolsChunkGenerator rftoolsGenerator)) {
            return;
        }
        var descriptor = rftoolsGenerator.getDimensionSettings().getRuntimeDescriptor();
        var attributes = descriptor.getAttributeTypes();
        boolean monsters = category == MobCategory.MONSTER;
        if (!monsters && category != MobCategory.MISC && attributes.contains(AttributeType.NO_ANIMALS)) {
            callback.setReturnValue(WeightedList.of());
            return;
        }
        var extra = descriptor.getExtraMobs();
        boolean peaceful = monsters && attributes.contains(AttributeType.PEACEFUL);
        if (extra.isEmpty() && !peaceful) {
            return;
        }
        var spawns = WeightedList.<MobSpawnSettings.SpawnerData>builder();
        var present = new HashSet<EntityType<?>>();
        for (var entry : callback.getReturnValue().unwrap()) {
            var type = entry.value().type();
            if (!peaceful || extra.contains(type)) {
                spawns.add(entry.value(), entry.weight());
                present.add(type);
            }
        }
        for (var mob : extra) {
            if (mob.getCategory() == category && present.add(mob)) {
                spawns.add(new MobSpawnSettings.SpawnerData(mob, 1, 3), 20);
            }
        }
        callback.setReturnValue(spawns.build());
    }
}
