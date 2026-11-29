package mcjty.rftoolsdim.mixin;

import mcjty.rftoolsdim.dimension.terraintypes.DimletStructureState;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.Set;

@Mixin(ChunkGeneratorStructureState.class)
public abstract class ChunkGeneratorStructureStateMixin {

    @ModifyVariable(method = "generatePositions", at = @At("STORE"), ordinal = 0)
    private Set<Holder<Biome>> rftoolsdim$placementBiomes(Set<Holder<Biome>> biomes) {
        return DimletStructureState.placementBiomes(biomes, (ChunkGeneratorStructureState) (Object) this);
    }
}
