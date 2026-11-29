package mcjty.rftoolsdim.dimension.features.instances;

import mcjty.rftoolsdim.dimension.features.IFeature;
import mcjty.rftoolsdim.dimension.terraintypes.RFToolsChunkGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockMatchTest;

import java.util.List;

public class OreGenFeature implements IFeature {

    @Override
    public boolean generate(WorldGenLevel level, ChunkGenerator generator, BlockPos origin,
                            List<BlockState> states, List<BlockState> liquids, long salt) {
        var rftoolsGenerator = (RFToolsChunkGenerator) generator;
        Block base = rftoolsGenerator.getDefaultBlock().getBlock();
        var baseTarget = new BlockMatchTest(base);
        var deepTarget = new BlockMatchTest(Blocks.DEEPSLATE);
        var veins = states.stream().distinct().map(state -> new OreConfiguration(
                base == Blocks.STONE
                        ? List.of(OreConfiguration.target(baseTarget, state), OreConfiguration.target(deepTarget, state))
                        : List.of(OreConfiguration.target(baseTarget, state)),
                9)).toList();

        var chunk = new ChunkPos(origin);
        int minY = Math.max(level.getMinBuildHeight() + 3, -60);
        int maxY = Math.min(level.getMaxBuildHeight() - 3, 60);
        if (minY > maxY) {
            return false;
        }
        var random = RandomSource.create(level.getSeed() ^ Mth.getSeed(chunk.x, 0, chunk.z) ^ salt);
        boolean generated = false;
        for (int attempt = 0; attempt < 12; attempt++) {
            // Keep the ore feature's search and writes within the chunk being generated.
            var pos = new BlockPos(chunk.getMinBlockX() + 4 + random.nextInt(8),
                    Mth.nextInt(random, minY, maxY), chunk.getMinBlockZ() + 4 + random.nextInt(8));
            generated |= Feature.ORE.place(veins.get(random.nextInt(veins.size())), level, generator, random, pos);
        }
        return generated;
    }
}
