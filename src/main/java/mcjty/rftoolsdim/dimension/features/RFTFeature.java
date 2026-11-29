package mcjty.rftoolsdim.dimension.features;

import com.mojang.serialization.Codec;
import mcjty.rftoolsdim.RFToolsDim;
import mcjty.rftoolsdim.dimension.DimensionConfig;
import mcjty.rftoolsdim.dimension.descriptor.CompiledDescriptor;
import mcjty.rftoolsdim.dimension.descriptor.CompiledFeature;
import mcjty.rftoolsdim.dimension.features.buildings.BuildingTemplate;
import mcjty.rftoolsdim.dimension.features.buildings.DimletHut;
import mcjty.rftoolsdim.dimension.features.buildings.SpawnHut;
import mcjty.rftoolsdim.dimension.features.buildings.SpawnPlatform;
import mcjty.rftoolsdim.dimension.terraintypes.RFToolsChunkGenerator;
import mcjty.rftoolsdim.dimension.terraintypes.TerrainType;
import mcjty.rftoolsdim.tools.Primes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

import java.util.Collections;
import java.util.List;
import java.util.Set;

public class RFTFeature extends Feature<NoneFeatureConfiguration> {

    public static final ResourceLocation RFTFEATURE_ID = ResourceLocation.fromNamespaceAndPath(RFToolsDim.MODID, "rftfeature");

    public RFTFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        ChunkGenerator generator = context.chunkGenerator();
        BlockPos pos = context.origin();
        RandomSource rand = context.random();
        WorldGenLevel reader = context.level();
        if (generator instanceof RFToolsChunkGenerator chunkGenerator && !chunkGenerator.getDimensionSettings().usesDimensionWorldgen()) {
            CompiledDescriptor compiledDescriptor = chunkGenerator.getDimensionSettings().getCompiledDescriptor();
            Set<CompiledFeature> features = compiledDescriptor.getFeatures();
            if (features.stream().anyMatch(f -> f.getFeatureType().equals(FeatureType.NONE))) {
                // Inhibit all other features
                return false;
            }
            boolean generatedSomething = false;
            int primeIndex = 0;
            for (CompiledFeature feature : features) {
                if (feature.getFeatureType().getFeature().generate(reader, generator, pos,
                        feature.getBlocks(), feature.getFluids(), Primes.PRIMES[primeIndex % Primes.PRIMES.length])) {
                    generatedSomething = true;
                }
                primeIndex++;
            }

            ChunkPos cp = new ChunkPos(pos);
            TerrainType terrainType = compiledDescriptor.getTerrainType();
            List<BlockState> baseBlocks = Collections.singletonList(compiledDescriptor.getBaseBlock());
            if (cp.x == 0 && cp.z == 0) {
                // Spawn platform
                int floorHeight = getFloorHeight(terrainType, reader, cp, Heightmap.Types.WORLD_SURFACE);
                ChunkAccess chunk = reader.getChunk(cp.x, cp.z);

                if (floorHeight < generator.getSeaLevel() || needsHut(chunk, floorHeight)) {
                    SpawnHut.SPAWN_HUT.get().generate(terrainType, reader, new BlockPos(3, floorHeight, 3),
                            baseBlocks, BuildingTemplate.GenerateFlag.PLAIN);
                } else {
                    SpawnPlatform.SPAWN_PLATFORM.get().generate(terrainType, reader, new BlockPos(3, floorHeight, 3),
                            baseBlocks, BuildingTemplate.GenerateFlag.PLAIN);
                }
                generatedSomething = true;
            } else if (!compiledDescriptor.getFeatureControls().contains(FeatureType.NO_DIMLET_BUILDINGS)
                    && rand.nextFloat() < DimensionConfig.DIMLET_HUT_CHANCE.get()) {
                DimletHut.DIMLET_HUT.get().generate(terrainType, reader, new BlockPos(cp.getMinBlockX() + 4, getFloorHeight(terrainType, reader, cp, Heightmap.Types.WORLD_SURFACE),cp.getMinBlockZ() + 4),
                        baseBlocks, BuildingTemplate.GenerateFlag.FILLDOWN_IFNOTVOID);
                generatedSomething = true;
            }

            return generatedSomething;
        }
        return false;
    }

    public static void generateDimensionFeatures(WorldGenLevel level, RFToolsChunkGenerator generator, ChunkPos chunk) {
        var descriptor = generator.getDimensionSettings().getCompiledDescriptor();
        var features = descriptor.getFeatures();
        if (features.stream().anyMatch(feature -> feature.getFeatureType() == FeatureType.NONE)) {
            return;
        }

        BlockPos origin = new BlockPos(chunk.getMinBlockX(), level.getMinBuildHeight(), chunk.getMinBlockZ());
        int index = 0;
        for (var feature : features) {
            long salt = Primes.PRIMES[index % Primes.PRIMES.length] + 31L * feature.getFeatureType().getName().hashCode();
            feature.getFeatureType().getFeature().generate(level, generator, origin,
                    feature.getBlocks(), feature.getFluids(), salt);
            index++;
        }

        if (chunk.x == 0 && chunk.z == 0 || descriptor.getFeatureControls().contains(FeatureType.NO_DIMLET_BUILDINGS)) {
            return;
        }
        var random = RandomSource.create(Mth.getSeed(chunk.x, 0, chunk.z) ^ level.getSeed() ^ 0x2b1f86eb20a3d52dL);
        if (random.nextFloat() < DimensionConfig.DIMLET_HUT_CHANCE.get()) {
            TerrainType terrain = descriptor.getTerrainType();
            int y = getFloorHeight(terrain, level, chunk, Heightmap.Types.WORLD_SURFACE_WG);
            var center = new BlockPos(chunk.getMiddleBlockX(), y - 1, chunk.getMiddleBlockZ());
            if (level.getBlockState(center).isFaceSturdy(level, center, Direction.UP)) {
                DimletHut.DIMLET_HUT.get().generate(terrain, level,
                        new BlockPos(chunk.getMinBlockX() + 4, y, chunk.getMinBlockZ() + 4),
                        List.of(descriptor.getBaseBlock()), BuildingTemplate.GenerateFlag.FILLDOWN_IFNOTVOID);
            }
        }
    }

    public static BlockPos generateArrival(ServerLevel level, RFToolsChunkGenerator generator) {
        ChunkPos spawnChunk = new ChunkPos(0, 0);
        level.getChunk(spawnChunk.x, spawnChunk.z);
        var descriptor = generator.getDimensionSettings().getCompiledDescriptor();
        TerrainType terrain = descriptor.getTerrainType();
        int y = Mth.clamp(getFloorHeight(terrain, level, spawnChunk, Heightmap.Types.WORLD_SURFACE), level.getMinBuildHeight() + 1, level.getMaxBuildHeight() - 7);
        boolean sheltered = terrain == TerrainType.CAVERN || y < generator.getSeaLevel();
        var template = sheltered ? SpawnHut.SPAWN_HUT.get() : SpawnPlatform.SPAWN_PLATFORM.get();
        template.generate(terrain, level, new BlockPos(3, y, 3),
                List.of(descriptor.getBaseBlock()), BuildingTemplate.GenerateFlag.PLAIN);
        return new BlockPos(8, y, 8);
    }

    private boolean needsHut(ChunkAccess chunk, int height) {
        var mpos = new BlockPos.MutableBlockPos();
        for (int y = 1 ; y < 2 ; y++) {
            for (int x = -2 ; x <= 2 ; x++) {
                for (int z = -2 ; z <= 2 ; z++) {
                    if (!chunk.getBlockState(mpos.set(x, height+y, z)).isAir()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static int getFloorHeight(TerrainType type, WorldGenLevel reader, ChunkPos cp, Heightmap.Types heightmap) {
        int height0 = getHeightAt(type, reader, cp, 8, 8, heightmap);
        int height1 = getHeightAt(type, reader, cp, 4, 4, heightmap);
        int height2 = getHeightAt(type, reader, cp, 12, 4, heightmap);
        int height3 = getHeightAt(type, reader, cp, 4, 12, heightmap);
        int height4 = getHeightAt(type, reader, cp, 12, 12, heightmap);
        return (height0 + height1 + height2 + height3 + height4) / 5;
    }

    private static int getHeightAt(TerrainType type, WorldGenLevel reader, ChunkPos cp, int dx, int dz, Heightmap.Types heightmap) {
        int height;
        if (type == TerrainType.CAVERN) {
            height = 128/2; // @todo hardcoded cavern height, (reader.getMinBuildHeight() + reader.getMaxBuildHeight())/2;
            ChunkAccess chunk = reader.getChunk(cp.x, cp.z);
            BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos(cp.getMinBlockX() + dx, 0, cp.getMinBlockZ() + dz);
            while (height > reader.getMinBuildHeight() && chunk.getBlockState(mpos.setY(height)).isAir()) {
                height--;
            }
        } else {
            height = reader.getHeight(heightmap, cp.getMinBlockX() + dx, cp.getMinBlockZ() + dz);
        }
        if (height <= reader.getMinBuildHeight()+2 || height > reader.getMaxBuildHeight()-10) {
            height = 65;
        }
        return height;
    }

}
