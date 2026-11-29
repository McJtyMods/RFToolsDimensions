package mcjty.rftoolsdim.dimension.terraintypes;

import com.google.common.base.Suppliers;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import mcjty.rftoolsdim.RFToolsDim;
import mcjty.rftoolsdim.compat.LostCityCompat;
import mcjty.rftoolsdim.dimension.data.DimensionSettings;
import mcjty.rftoolsdim.dimension.features.FeatureType;
import mcjty.rftoolsdim.dimension.features.RFTFeature;
import mcjty.rftoolsdim.dimension.terraintypes.generators.*;
import mcjty.rftoolsdim.tools.PerlinNoiseGenerator14;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

public class RFToolsChunkGenerator extends NoiseBasedChunkGenerator {

    public static final Codec<RFToolsChunkGenerator> CODEC = RecordCodecBuilder.create((instance) -> instance
            .group(RegistryOps.retrieveRegistryLookup(Registries.STRUCTURE).forGetter(ins -> ins.structures),
                    BiomeSource.CODEC.fieldOf("biome_source").forGetter((ins) -> ins.biomeSource),
                    Codec.LONG.fieldOf("seed").stable().forGetter(RFToolsChunkGenerator::getSeed),
                    NoiseGeneratorSettings.CODEC.fieldOf("settings").forGetter((ins) -> ins.settings),
                    DimensionSettings.SETTINGS_CODEC.fieldOf("dimsettings").forGetter(RFToolsChunkGenerator::getDimensionSettings))
            .apply(instance, instance.stable(RFToolsChunkGenerator::new)));

    // Mirror because the one in NoiseBasedChunkGenerator is private
    private final DimensionSettings dimensionSettings;
    private final HolderLookup.RegistryLookup<Structure> structures;
    private final long seed;
    private volatile Set<Structure> structuresWithoutCompatibleBiomes = Set.of();

    private final PerlinNoiseGenerator14 perlinNoise;

    public RFToolsChunkGenerator(HolderLookup.RegistryLookup<Structure> structures,
                                 BiomeSource biomeSource, long seed,
                                 Holder<NoiseGeneratorSettings> settingsSupplier, DimensionSettings dimensionSettings) {
        super(biomeSource, settingsSupplier);
        this.dimensionSettings = dimensionSettings;
        this.structures = structures;
        this.seed = seed;
        this.perlinNoise = new PerlinNoiseGenerator14(seed, 4);
        var originalGenerationSettings = this.generationSettingsGetter;
        var cleanGenerationSettings = new ConcurrentHashMap<Holder<Biome>, BiomeGenerationSettings>();
        this.generationSettingsGetter = biome -> dimensionSettings.getCompiledDescriptor().getFeatureControls().contains(FeatureType.CLEAN)
                ? cleanGenerationSettings.computeIfAbsent(biome, key -> removeOres(originalGenerationSettings.apply(key)))
                : originalGenerationSettings.apply(biome);
        this.featuresPerStep = Suppliers.memoize(() -> {
            var steps = FeatureSorter.buildFeaturesPerStep(List.copyOf(biomeSource.possibleBiomes()), biome -> {
                List<HolderSet<PlacedFeature>> features = getBiomeGenerationSettings(biome).features();
                List<HolderSet<PlacedFeature>> newFeatures = new ArrayList<>();
                for (HolderSet<PlacedFeature> set : features) {
                    // FeatureSorter treats equal placed features as one node. A duplicate adds a cycle.
                    Set<PlacedFeature> seen = new HashSet<>();
                    List<Holder<PlacedFeature>> list = set.stream()
                            .sorted(Comparator.comparing(holder -> holder.unwrapKey().map(ResourceKey::toString).orElse("")))
                            .filter(holder -> seen.add(holder.value()))
                            .toList();
                    newFeatures.add(HolderSet.direct(list));
                }
                return newFeatures;
            }, true);
            // Decoration looks up the original biome entries, including distinct instances equal to a sorted feature.
            return steps.stream().map(step -> new FeatureSorter.StepFeatureData(step.features(), feature -> {
                int index = step.indexMapping().applyAsInt(feature);
                return index >= 0 ? index : step.features().indexOf(feature);
            })).toList();
        });
    }

    private static BiomeGenerationSettings removeOres(BiomeGenerationSettings original) {
        var filtered = new BiomeGenerationSettings.PlainBuilder();
        for (var carving : GenerationStep.Carving.values()) {
            original.getCarvers(carving).forEach(carver -> filtered.addCarver(carving, carver));
        }
        int oreStep = GenerationStep.Decoration.UNDERGROUND_ORES.ordinal();
        for (int step = 0; step < original.features().size(); step++) {
            for (Holder<PlacedFeature> holder : original.features().get(step)) {
                boolean dimensionalShard = holder.unwrapKey().map(key -> {
                    var id = key.location();
                    return "rftoolsbase".equals(id.getNamespace()) && id.getPath().startsWith("dimshard_");
                }).orElse(false);
                if (dimensionalShard || step != oreStep && holder.value().getFeatures()
                        .noneMatch(configured -> configured.feature() == Feature.ORE || configured.feature() == Feature.SCATTERED_ORE)) {
                    filtered.addFeature(step, holder);
                }
            }
        }
        return filtered.build();
    }

    @Override
    public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> structureSets, RandomState randomState, long levelSeed) {
        if (!dimensionSettings.usesDimensionWorldgen()) {
            return super.createState(structureSets, randomState, levelSeed);
        }
        var descriptor = dimensionSettings.getCompiledDescriptor();
        var selections = descriptor.getStructures();
        if (selections.isEmpty() || selections.contains(StructureSelection.DEFAULT)) {
            return super.createState(structureSets, randomState, levelSeed);
        }
        if (selections.contains(StructureSelection.NONE)) {
            return new ChunkGeneratorStructureState(randomState, biomeSource, levelSeed, levelSeed, List.of());
        }
        var sets = StructureSelection.resolve(selections, structures, structureSets, missing ->
                RFToolsDim.setup.getLogger().warn("Dimension {} is missing structure selection {}", dimensionSettings.getDescription(), missing));
        var biomes = biomeSource.possibleBiomes();
        if (descriptor.hasExplicitStructures()) {
            Set<Structure> unrestricted = new HashSet<>();
            Set<Holder<Biome>> placementBiomes = new HashSet<>(biomes);
            for (var set : sets) {
                for (var entry : set.value().structures()) {
                    var structure = entry.structure().value();
                    if (structure.biomes().size() > 0 && structure.biomes().stream().noneMatch(biomes::contains)) {
                        unrestricted.add(structure);
                        structure.biomes().forEach(placementBiomes::add);
                    }
                }
            }
            if (!unrestricted.isEmpty()) {
                structuresWithoutCompatibleBiomes = Set.copyOf(unrestricted);
                return new DimletStructureState(randomState, biomeSource, levelSeed, sets, Set.copyOf(placementBiomes));
            }
        }
        var compatibleSets = sets.stream().filter(set -> set.value().structures().stream()
                .anyMatch(entry -> entry.structure().value().biomes().stream().anyMatch(biomes::contains))).toList();
        return new ChunkGeneratorStructureState(randomState, biomeSource, levelSeed, levelSeed, compatibleSets);
    }

    public static Structure.GenerationContext allowDimletStructureBiome(Structure structure, Structure.GenerationContext context) {
        if (context.chunkGenerator() instanceof RFToolsChunkGenerator generator
                && generator.structuresWithoutCompatibleBiomes.contains(structure)) {
            return new Structure.GenerationContext(context.registryAccess(), context.chunkGenerator(), context.biomeSource(),
                    context.randomState(), context.structureTemplateManager(), context.random(), context.seed(), context.chunkPos(),
                    context.heightAccessor(), biome -> true);
        }
        return context;
    }

    @Nullable
    public static Long initializeLevelSeed(ServerLevel level, ChunkGenerator generator) {
        if (generator instanceof RFToolsChunkGenerator rftools && rftools.dimensionSettings.usesDimensionWorldgen()) {
            long seed = rftools.getSeed();
            level.biomeManager = new BiomeManager(level, BiomeManager.obfuscateSeed(seed));
            return seed;
        }
        return null;
    }

    public static long resolveLevelSeed(long original, @Nullable Long seed) {
        return seed == null ? original : seed;
    }

    public long getSeed() {
        return seed;
    }

    public BlockState getDefaultBlock() {
        return this.settings.value().defaultBlock();
    }

    public PerlinNoiseGenerator14 getPerlinNoise() {
        return perlinNoise;
    }

    private void checkForCities(WorldGenRegion region, TerrainType terrainType) {
        if (LostCityCompat.hasLostCities() && dimensionSettings.getCompiledDescriptor().getAttributeTypes().contains(AttributeType.CITIES)) {
            LostCityCompat.registerDimension(region.getLevel().dimension(), LostCityCompat.getProfile(terrainType));
        }
    }

    @Override
    public void applyCarvers(WorldGenRegion level, long levelSeed, RandomState randomState, BiomeManager biomes,
                             StructureManager structures, ChunkAccess chunk, GenerationStep.Carving carving) {
        super.applyCarvers(level, levelSeed, randomState, biomes, structures, chunk, carving);
        if (dimensionSettings.usesDimensionWorldgen() && carving == GenerationStep.Carving.AIR) {
            // Vanilla decoration can read neighboring chunks. Finish these features before that stage starts.
            RFTFeature.generateDimensionFeatures(level, this, chunk.getPos());
        }
    }

    @Override
    public void buildSurface(WorldGenRegion level, StructureManager structureFeatureManager, RandomState randomState, ChunkAccess chunkAccess) {
        var descriptor = dimensionSettings.getCompiledDescriptor();
        TerrainType terrainType = descriptor.getTerrainType();
        checkForCities(level, terrainType);
        if (terrainType != TerrainType.VOID && terrainType != TerrainType.FLAT
                && !descriptor.getFeatureControls().contains(FeatureType.CLEAN)) {
            super.buildSurface(level, structureFeatureManager, randomState, chunkAccess);
        }
    }

    @Override
    @Nonnull
    public CompletableFuture<ChunkAccess> fillFromNoise(Executor executor, Blender blender, RandomState randomState, StructureManager structureFeatureManager, ChunkAccess chunkAccess) {
        TerrainType terrainType = dimensionSettings.getCompiledDescriptor().getTerrainType();
        return switch (terrainType) {
            case FLAT -> FlatGenerator.fillFromNoise(chunkAccess, this);
            case VOID -> CompletableFuture.completedFuture(chunkAccess);
            case WAVES -> WavesGenerator.fillFromNoise(chunkAccess, this);
            case SPIKES -> SpikesGenerator.fillFromNoise(chunkAccess, this);
            case GRID -> GridGenerator.fillFromNoise(chunkAccess, this);
            case PLATFORMS -> PlatformsGenerator.fillFromNoise(chunkAccess, this);
            case MAZE -> MazeGenerator.fillFromNoise(chunkAccess, this);
            case RAVINE -> RavineGenerator.fillFromNoise(chunkAccess, this);
            default -> super.fillFromNoise(executor, blender, randomState, structureFeatureManager, chunkAccess);
        };
    }

    @Override
    public int getBaseHeight(int pX, int pZ, Heightmap.Types type, LevelHeightAccessor level, RandomState randomState) {
        TerrainType terrainType = dimensionSettings.getCompiledDescriptor().getTerrainType();
        return switch (terrainType) {
            case FLAT -> FlatGenerator.FLATHEIGHT-1;
            case VOID -> level.getMinBuildHeight();
            case WAVES -> WavesGenerator.calculateWaveHeight(pX, pZ);
            case SPIKES -> SpikesGenerator.calculateSpikeHeight(pX, pZ, seed);
            case GRID -> GridGenerator.getBaseHeight(pX, pZ, level);
            case PLATFORMS -> PlatformsGenerator.getBaseHeight(pX, pZ, level, this);
            case MAZE -> MazeGenerator.getBaseHeight(pX, pZ, level);
            case RAVINE -> RavineGenerator.getBaseHeight(pX, pZ, this);
            default -> super.getBaseHeight(pX, pZ, type, level, randomState);
        };
    }

    @Override
    @NotNull
    public NoiseColumn getBaseColumn(int pX, int pZ, LevelHeightAccessor level, RandomState randomState) {
        TerrainType terrainType = dimensionSettings.getCompiledDescriptor().getTerrainType();
        return switch (terrainType) {
            case FLAT -> FlatGenerator.getBaseColumn(pX, pZ, level, this);
            case VOID -> new NoiseColumn(level.getMinBuildHeight(), new BlockState[0]);
            case WAVES -> WavesGenerator.getBaseColumn(pX, pZ, level, this);
            case SPIKES -> SpikesGenerator.getBaseColumn(pX, pZ, level, this);
            case GRID -> GridGenerator.getBaseColumn(pX, pZ, level, this);
            case PLATFORMS -> PlatformsGenerator.getBaseColumn(pX, pZ, level, this);
            case MAZE -> MazeGenerator.getBaseColumn(pX, pZ, level, this);
            case RAVINE -> RavineGenerator.getBaseColumn(pX, pZ, level, this);
            default -> super.getBaseColumn(pX, pZ, level, randomState);
        };
    }

    public DimensionSettings getDimensionSettings() {
        return dimensionSettings;
    }

    @Override
    @Nonnull
    protected Codec<? extends ChunkGenerator> codec() {
        return CODEC;
    }
}
