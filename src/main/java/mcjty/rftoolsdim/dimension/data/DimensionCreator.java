package mcjty.rftoolsdim.dimension.data;

import com.google.gson.JsonParser;
import mcjty.lib.varia.LevelTools;
import mcjty.rftoolsdim.RFToolsDim;
import mcjty.rftoolsdim.compat.LostCityCompat;
import mcjty.rftoolsdim.compat.RFToolsUtilityCompat;
import mcjty.rftoolsdim.dimension.DimensionRegistry;
import mcjty.rftoolsdim.dimension.additional.SkyDimletType;
import mcjty.rftoolsdim.dimension.biomes.RFTBiomeProvider;
import mcjty.rftoolsdim.dimension.descriptor.CompiledDescriptor;
import mcjty.rftoolsdim.dimension.descriptor.DescriptorError;
import mcjty.rftoolsdim.dimension.descriptor.DimensionDescriptor;
import mcjty.rftoolsdim.dimension.noisesettings.NoiseGeneratorSettingsBuilder;
import mcjty.rftoolsdim.dimension.terraintypes.AttributeType;
import mcjty.rftoolsdim.dimension.terraintypes.RFToolsChunkGenerator;
import mcjty.rftoolsdim.dimension.terraintypes.TerrainType;
import mcjty.rftoolsdim.dimension.tools.DynamicDimensionManager;
import mcjty.rftoolsdim.tools.Primes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages runtime handling of a dimension. That includes the compiled descriptors and creation of dimensions
 */
public class DimensionCreator {

    private final Map<ResourceLocation, CompiledDescriptor> compiledDescriptorMap = new HashMap<>();

    // This information can be used by the dimension builder to place the matter receiver if it can't find the commandblock
    // (because it may be overwritten by other things)
    private final Map<ResourceLocation, Integer> platformHeightMap = new ConcurrentHashMap<>();

    // A transient map containing dimension names that are being created (with a timestamp). It's up to the
    // dimension builder to keep this up to date
    private record ReservedName(long reservationTime, BlockPos pos,
                                ResourceKey<Level> world) {

        public static ReservedName create(Level world, BlockPos pos, long reservationTime) {
            return new ReservedName(reservationTime, pos, world.dimension());
        }
    }
    private final Map<String, ReservedName> reservedDimensionNames = new HashMap<>();

    private static final DimensionCreator instance = new DimensionCreator();

    public static DimensionCreator get() {
        return instance;
    }

    public void clear() {
        platformHeightMap.clear();
        compiledDescriptorMap.clear();
    }

    public void clearDimension(ResourceLocation id) {
        platformHeightMap.remove(id);
        compiledDescriptorMap.remove(id);
        reservedDimensionNames.remove(id.getPath());
    }

    /**
     * Get the dimension information for a given world
     */
    public CompiledDescriptor getCompiledDescriptor(@Nullable Level world) {
        if (world == null) {
            return null;
        }
        ResourceKey<Level> type = world.dimension();
        ResourceLocation id = type.location();
        return getCompiledDescriptor(world, id);
    }

    public CompiledDescriptor getCompiledDescriptor(Level overworld, ResourceLocation id) {
        if (!compiledDescriptorMap.containsKey(id)) {
            ServerLevel world = LevelTools.getLevel(overworld, id);
            if (world == null) {
                // No data yet
                return null;
            }
            ChunkGenerator generator = world.getChunkSource().getGenerator();
            if (generator instanceof RFToolsChunkGenerator rftoolsGenerator) {
                CompiledDescriptor compiledDescriptor = rftoolsGenerator.getDimensionSettings().getCompiledDescriptor();
                compiledDescriptorMap.put(id, compiledDescriptor);
            } else {
                RFToolsDim.setup.getLogger().error(id.toString() + " is not a dimension managed by us!");
                return null;
            }
        }
        return compiledDescriptorMap.get(id);
    }

    // Mark a name of a dimension as being reserved for a given time
    public void markReservedName(Level world, BlockPos pos, String name) {
        reservedDimensionNames.put(name, ReservedName.create(world, pos, System.currentTimeMillis()));
    }

    // Function to get the RFTools Dimensions world for the given name. Supports both rftoolsdim:xxx notation
    // as well as just xxx
    public Level getDimWorld(String name) {
        ResourceLocation id = ResourceLocation.parse(name);
        ResourceKey<Level> type = LevelTools.getId(id);
        ServerLevel world = ServerLifecycleHooks.getCurrentServer().getLevel(type);
        if (world == null) {
            if (!name.contains(":")) {
                id = ResourceLocation.fromNamespaceAndPath(RFToolsDim.MODID, name);
                type = LevelTools.getId(id);
                return ServerLifecycleHooks.getCurrentServer().getLevel(type);
            }
        }
        return world;
    }

    public void releaseReservedName(Level world, BlockPos pos, String name) {
        var reserved = reservedDimensionNames.get(name);
        if (reserved != null && reserved.pos().equals(pos) && reserved.world().equals(world.dimension())) {
            reservedDimensionNames.remove(name);
        }
        var id = dimensionId(name);
        if (id != null) {
            platformHeightMap.remove(id);
        }
    }

    @Nullable
    public String getNameError(Level world, @Nullable BlockPos pos, String name) {
        ResourceLocation id = dimensionId(name);
        if (id == null) {
            return "Invalid dimension name: " + name;
        }
        var reserved = reservedDimensionNames.get(name);
        if (reserved != null && System.currentTimeMillis() < reserved.reservationTime() + 10000
                && (!reserved.pos().equals(pos) || !reserved.world().equals(world.dimension()))) {
            return "Another Dimension Builder is using the name " + name + ".";
        }

        var server = world.getServer();
        var key = LevelTools.getId(id);
        if (PersistantDimensionManager.get(world).getData(id) != null || DynamicDimensionManager.isRegistered(server, key)) {
            return "A dimension named " + id + " already exists.";
        }
        return DynamicDimensionManager.hasRetainedFiles(server, key) ? DynamicDimensionManager.retainedFilesMessage(id) : null;
    }

    @Nullable
    private static ResourceLocation dimensionId(String name) {
        for (String segment : name.split("/", -1)) {
            if (segment.isEmpty() || segment.equals(".") || segment.equals("..")) {
                return null;
            }
        }
        return ResourceLocation.tryParse(RFToolsDim.MODID + ":" + name);
    }

    public ServerLevel createWorld(Level world, String name, long seed, DimensionDescriptor descriptor,
                                   DimensionDescriptor randomizedDescriptor, UUID owner, boolean createReceiver) {
        ResourceLocation id = dimensionId(name);
        if (id == null) {
            throw new IllegalArgumentException("Invalid dimension name: " + name);
        }
        var manager = PersistantDimensionManager.get(world);
        if (manager.getData(id) != null || manager.getData(descriptor) != null) {
            throw new IllegalStateException("A dimension already uses the name or dimlets for " + id + ".");
        }

        CompiledDescriptor compiled = new CompiledDescriptor();
        try {
            compiled.compile(descriptor, randomizedDescriptor);
        } catch (DescriptorError error) {
            throw new IllegalArgumentException(error.getMessage(), error);
        }
        compiled.complete();
        TerrainType terrain = compiled.getTerrainType();
        if (terrain == null) {
            throw new IllegalArgumentException("No terrain is available for " + id + ".");
        }

        var server = world.getServer();
        var registries = server.registryAccess();
        var biomes = registries.registryOrThrow(Registries.BIOME);
        for (ResourceLocation biome : compiled.getBiomes()) {
            if (!biomes.containsKey(biome)) {
                throw new IllegalArgumentException("Biome " + biome + " is missing. Restore its mod or datapack, or replace the dimlet.");
            }
        }

        var settings = new DimensionSettings(seed, descriptor, randomizedDescriptor, id, compiled);
        var dimensionType = terrain == TerrainType.CAVERN ? DimensionRegistry.CAVERN_ID : compiled.getTimeType().getDimensionType();
        var type = registries.registryOrThrow(Registries.DIMENSION_TYPE).getHolderOrThrow(ResourceKey.create(Registries.DIMENSION_TYPE, dimensionType));
        var preset = registries.registryOrThrow(Registries.NOISE_SETTINGS).getOrThrow(terrain.getNoiseSettings());
        var generator = new RFToolsChunkGenerator(
                getStructures(server, settings),
                new RFTBiomeProvider(registries.registryOrThrow(Registries.WORLD_PRESET).asLookup(), biomes.asLookup(), settings),
                seed, Holder.direct(adapt(preset, settings)), settings
        );
        generator.validate();

        var key = LevelTools.getId(id);
        long sky = compiled.getSkyDimletTypes();
        if (sky == 0 && terrain == TerrainType.CAVERN) {
            sky = SkyDimletType.BLACK.getMask() | SkyDimletType.BLACKFOG.getMask();
        }
        var data = new DimensionData(id, descriptor, randomizedDescriptor, owner, sky);

        return DynamicDimensionManager.createLevel(server, key, new LevelStem(type, generator), level -> {
            if (compiled.getAttributeTypes().contains(AttributeType.CITIES) && LostCityCompat.hasLostCities()) {
                LostCityCompat.registerDimension(level, key, LostCityCompat.getProfile(terrain));
            }
            if (createReceiver && RFToolsUtilityCompat.teleportationManager != null) {
                placeMatterReceiver(level, name);
            }
            manager.register(data);
        });
    }

    private void placeMatterReceiver(ServerLevel world, String name) {
        // Read the spawn chunk before looking up the recorded platform height.
        for (int y = world.getMaxBuildHeight() - 10; y > world.getMinBuildHeight(); y--) {
            var pos = new BlockPos(8, y, 8);
            if (world.getBlockState(pos).is(Blocks.COMMAND_BLOCK)) {
                requireReceiver(world, pos, name);
                return;
            }
        }
        int y = Mth.clamp(getPlatformHeight(world.dimension().location()), world.getMinBuildHeight(), world.getMaxBuildHeight() - 3);
        var pos = new BlockPos(8, y, 8);
        requireReceiver(world, pos, name);
        world.setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
        world.setBlockAndUpdate(pos.above(2), Blocks.AIR.defaultBlockState());
    }

    private void requireReceiver(ServerLevel world, BlockPos pos, String name) {
        var manager = RFToolsUtilityCompat.teleportationManager;
        if (!manager.createReceiver(world, pos, name, -1) || !name.equals(manager.getReceiverName(world, pos))) {
            throw new IllegalStateException("Could not place the Matter Receiver for " + name + ".");
        }
    }

    public static ServerLevel getOverworld() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server.getLevel(Level.OVERWORLD);
    }

    @NotNull
    private List<Holder<StructureSet>> getStructures(MinecraftServer server, DimensionSettings settings) {
        List<ResourceLocation> structures = settings.getCompiledDescriptor().getStructures();
        List<Holder<StructureSet>> list = new ArrayList<>();
        Primes primes = new Primes();
        for (ResourceLocation structure : structures) {
            if (structure.getPath().equals("none")) {
                list.clear();  // No structures
                break;
            } else if (structure.getPath().equals("default"))  {
                return Collections.emptyList();
            } else {
                var registryName = Registries.STRUCTURE;
                var registry = getOverworld().registryAccess().registryOrThrow(registryName);
                var tagKey = TagKey.create(registryName, structure);
                var tag = registry.getOrCreateTag(tagKey);
                if (tag.size() != 0) {
                    tag.forEach(st -> {
                        StructureSet set = new StructureSet(st, new RandomSpreadStructurePlacement(12, 5, RandomSpreadType.LINEAR, primes.nextIntUnsigned()));
                        list.add(Holder.direct(set));
                    });
                } else {
                    if (BuiltInRegistries.STRUCTURE_TYPE.containsKey(structure)) {
                        server.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(ResourceKey.create(Registries.STRUCTURE, structure)).ifPresent(cfg -> {
                            StructureSet set = new StructureSet(cfg, new RandomSpreadStructurePlacement(12, 5, RandomSpreadType.LINEAR, primes.nextIntUnsigned()));
                            list.add(Holder.direct(set));
                        });
                    }
                }
                server.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).getHolder(ResourceKey.create(Registries.STRUCTURE_SET, structure)).ifPresent(list::add);
            }
        }
        return list;
    }


    private NoiseGeneratorSettings adapt(NoiseGeneratorSettings in, DimensionSettings settings) {
        NoiseGeneratorSettingsBuilder builder = NoiseGeneratorSettingsBuilder.create(in);
        CompiledDescriptor compiledDescriptor = settings.getCompiledDescriptor();

        if (compiledDescriptor.getAttributeTypes().contains(AttributeType.NOOCEANS)) {
            builder.seaLevel(-64);
        }
        if (compiledDescriptor.getAttributeTypes().contains(AttributeType.WATERWORLD)) {
            builder.seaLevel(200);
        }
        if (compiledDescriptor.getTerrainType().isVoidLike()) {
            // No oceans on void style levels
            builder.seaLevel(-64);
        }

        if (compiledDescriptor.getBaseBlock() != null) {
            builder.baseBlock(compiledDescriptor.getBaseBlock());
            SurfaceRules.RuleSource adapted = adaptSurfaceRule(in.surfaceRule(), compiledDescriptor.getBaseBlock());
            builder.ruleSource(adapted);
        }
        builder.liquidBlock(compiledDescriptor.getBaseLiquid());
        return builder.build(settings);
    }

    private SurfaceRules.RuleSource adaptSurfaceRule(SurfaceRules.RuleSource input, BlockState baseBlock) {
        if (input instanceof SurfaceRules.BlockRuleSource) {
            return new SurfaceRules.BlockRuleSource(baseBlock);
        } else if (input instanceof SurfaceRules.SequenceRuleSource sequenceRuleSource) {
            SurfaceRules.SequenceRuleSource output = new SurfaceRules.SequenceRuleSource(new ArrayList<>());
            for (SurfaceRules.RuleSource source : sequenceRuleSource.sequence()) {
                output.sequence().add(adaptSurfaceRule(source, baseBlock));
            }
            return output;
        } else {
            return input;
        }
    }

    // Returns null on success, otherwise an error string.
    public String createDimension(Level world, String name, long seed, String filename, UUID owner) {
        String nameError = getNameError(world, null, name);
        if (nameError != null) {
            return nameError;
        }
        if (!filename.endsWith(".json")) {
            filename += ".json";
        }
        try (InputStream resource = RFToolsDim.class.getResourceAsStream("/data/rftoolsdim/rftdim/" + filename)) {
            if (resource == null) {
                return "Unknown dimension descriptor " + filename + ".";
            }
            var descriptor = new DimensionDescriptor();
            try (var reader = new BufferedReader(new InputStreamReader(resource, StandardCharsets.UTF_8))) {
                descriptor.read(JsonParser.parseReader(reader).getAsJsonArray());
            }
            createWorld(world, name, seed, descriptor, DimensionDescriptor.EMPTY, owner, false);
            return null;
        } catch (IOException | RuntimeException error) {
            RFToolsDim.setup.getLogger().error("Could not create dimension {}", name, error);
            return "Could not create dimension " + name + ". See the server log.";
        }
    }

    public void registerPlatformHeight(ResourceLocation location, int floorHeight) {
        platformHeightMap.put(location, floorHeight);
    }

    public int getPlatformHeight(ResourceLocation location) {
        return platformHeightMap.getOrDefault(location, 65);
    }

}
