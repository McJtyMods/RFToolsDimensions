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
import mcjty.rftoolsdim.dimension.features.RFTFeature;
import mcjty.rftoolsdim.dimension.noisesettings.NoiseGeneratorSettingsBuilder;
import mcjty.rftoolsdim.dimension.power.PowerHandler;
import mcjty.rftoolsdim.dimension.terraintypes.AttributeType;
import mcjty.rftoolsdim.dimension.terraintypes.RFToolsChunkGenerator;
import mcjty.rftoolsdim.dimension.terraintypes.StructureSelection;
import mcjty.rftoolsdim.dimension.terraintypes.TerrainType;
import mcjty.rftoolsdim.dimension.tools.DynamicDimensionManager;
import mcjty.rftoolsdim.modules.decorative.DecorativeModule;
import mcjty.rftoolsdim.modules.dimlets.data.DimletKey;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import javax.annotation.Nullable;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Manages runtime handling of a dimension. That includes the compiled descriptors and creation of dimensions
 */
public class DimensionCreator {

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
        reservedDimensionNames.clear();
    }

    public void clearDimension(ResourceLocation id) {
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
        DimensionSettings settings = getDimensionSettings(overworld, id);
        return settings == null ? null : settings.getRuntimeDescriptor();
    }

    @Nullable
    private DimensionSettings getDimensionSettings(Level level, ResourceLocation id) {
        ServerLevel world = LevelTools.getLevel(level, id);
        if (world != null && world.getChunkSource().getGenerator() instanceof RFToolsChunkGenerator generator) {
            return generator.getDimensionSettings();
        }
        return null;
    }

    public void restoreRuntimeDescriptors(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        for (DimensionData data : PersistantDimensionManager.get(overworld).getData().values()) {
            DimensionSettings settings = getDimensionSettings(overworld, data.getId());
            if (settings != null) {
                settings.refreshRuntimeDescriptor(data.getInjectedDimlets());
            }
        }
    }

    public int injectDimlet(Level level, DimensionData data, DimletKey dimlet) {
        DimensionSettings settings = Objects.requireNonNull(getDimensionSettings(level, data.getId()));
        List<DimletKey> injected = new ArrayList<>(data.getInjectedDimlets());
        injected.add(dimlet);
        CompiledDescriptor descriptor = settings.refreshRuntimeDescriptor(injected);
        data.addInjectedDimlet(dimlet);
        long maxPower = PowerHandler.calculateMaxDimensionPower(descriptor);
        if (data.getEnergy() > maxPower) {
            data.setEnergy(level, maxPower);
        }
        PersistantDimensionManager.get(level).save();
        return descriptor.getActualPowerCost();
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
            compiled.validateSelections();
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

        var structures = registries.registryOrThrow(Registries.STRUCTURE).asLookup();
        if (!compiled.getStructures().isEmpty() && compiled.getStructures().stream().noneMatch(StructureSelection::isMode)) {
            StructureSelection.resolve(compiled.getStructures(), structures, registries.registryOrThrow(Registries.STRUCTURE_SET).asLookup(),
                    missing -> {
                        throw new IllegalArgumentException("Structure, tag or set " + missing
                                + " is missing or empty. Restore its mod or datapack, or replace the dimlet.");
                    });
        }

        var settings = new DimensionSettings(seed, descriptor, randomizedDescriptor, id, compiled);
        var dimensionType = terrain == TerrainType.CAVERN ? switch (compiled.getTimeType()) {
            case DAY -> DimensionRegistry.CAVERN_DAY_ID;
            case NIGHT -> DimensionRegistry.CAVERN_NIGHT_ID;
            case NORMAL -> DimensionRegistry.CAVERN_ID;
        } : compiled.getTimeType().getDimensionType();
        var type = registries.registryOrThrow(Registries.DIMENSION_TYPE).getHolderOrThrow(ResourceKey.create(Registries.DIMENSION_TYPE, dimensionType));
        var preset = registries.registryOrThrow(Registries.NOISE_SETTINGS).getOrThrow(terrain.getNoiseSettings());
        var generator = new RFToolsChunkGenerator(
                structures,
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
            BlockPos receiver = RFTFeature.generateArrival(level, generator);
            if (createReceiver && RFToolsUtilityCompat.teleportationManager != null) {
                requireReceiver(level, receiver, name);
            } else {
                level.setBlockAndUpdate(receiver, DecorativeModule.DIMENSIONAL_BLANK.block().get().defaultBlockState());
            }
            manager.register(data);
        });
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

    private NoiseGeneratorSettings adapt(NoiseGeneratorSettings in, DimensionSettings settings) {
        NoiseGeneratorSettingsBuilder builder = NoiseGeneratorSettingsBuilder.create(in);
        CompiledDescriptor compiledDescriptor = settings.getCompiledDescriptor();

        if (compiledDescriptor.getAttributeTypes().contains(AttributeType.WATERWORLD)) {
            builder.seaLevel(200).aquifersEnabled(false);
        } else if (compiledDescriptor.getAttributeTypes().contains(AttributeType.NOOCEANS)
                || !compiledDescriptor.getTerrainType().supportsOceans()) {
            builder.seaLevel(in.noiseSettings().minY()).aquifersEnabled(false);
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
}
