package mcjty.rftoolsdim.dimension.terraintypes;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;

import java.util.List;
import java.util.Set;

public final class DimletStructureState extends ChunkGeneratorStructureState {

    private final Set<Holder<Biome>> placementBiomes;

    DimletStructureState(RandomState randomState, BiomeSource biomeSource, long levelSeed, ChunkPos origin,
                         List<Holder<StructureSet>> sets, Set<Holder<Biome>> placementBiomes) {
        super(randomState, biomeSource, levelSeed, origin, levelSeed, sets);
        this.placementBiomes = placementBiomes;
    }

    // Include the selected structures in vanilla's placement index and ring calculation.
    // The dimension's biome source still supplies the actual biomes.
    public static Set<Holder<Biome>> placementBiomes(Set<Holder<Biome>> biomes, ChunkGeneratorStructureState state) {
        return state instanceof DimletStructureState dimletState ? dimletState.placementBiomes : biomes;
    }
}
