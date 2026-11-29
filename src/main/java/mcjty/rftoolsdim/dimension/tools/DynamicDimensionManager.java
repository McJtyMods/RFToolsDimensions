package mcjty.rftoolsdim.dimension.tools;

import com.mojang.serialization.Lifecycle;
import mcjty.rftoolsdim.RFToolsDim;
import mcjty.rftoolsdim.compat.RFToolsUtilityCompat;
import mcjty.rftoolsdim.dimension.data.DimensionCreator;
import mcjty.rftoolsdim.dimension.data.PersistantDimensionManager;
import mcjty.rftoolsdim.dimension.terraintypes.RFToolsChunkGenerator;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.BiomeManager;

import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;

import javax.annotation.Nullable;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Creates and retires dynamic levels while keeping the runtime and saved level-stem registries in sync.
 * The original dynamic dimension support was provided by Commoble.
 */
public class DynamicDimensionManager {

    private static final List<ScheduledLevelChange> pendingLevelChanges = new ArrayList<>();

    public static boolean isRegistered(MinecraftServer server, ResourceKey<Level> key) {
        return server.getLevel(key) != null || getLevelStem(server, key) != null;
    }

    public static boolean hasRetainedFiles(MinecraftServer server, ResourceKey<Level> key) {
        return !Files.notExists(server.storageSource.getDimensionPath(key), LinkOption.NOFOLLOW_LINKS);
    }

    @SuppressWarnings("deprecation")
    public static ServerLevel createLevel(MinecraftServer server, ResourceKey<Level> key, LevelStem stem, Consumer<ServerLevel> initialize) {
        if (isRegistered(server, key)) {
            throw new IllegalStateException("Dimension " + key.identifier() + " is already registered");
        }
        if (hasRetainedFiles(server, key)) {
            throw new IllegalStateException(retainedFilesMessage(key.identifier()));
        }

        var registry = replaceStem(server, key, stem);
        var worldData = server.getWorldData();
        ServerLevel level = new ServerLevel(
                server, server.executor, server.storageSource, new DerivedLevelData(worldData, worldData.overworldData()),
                key, stem, false,
                BiomeManager.obfuscateSeed(server.getWorldGenSettings().options().seed()),
                List.of(), false
        );

        try {
            initialize.accept(level);
        } catch (RuntimeException failure) {
            discardFailedLevel(server, level, failure);
            throw failure;
        }

        installStems(server, registry);
        server.forgeGetWorldMap().put(key, level);
        level.getWorldBorder().setAbsoluteMaxSize(server.getAbsoluteMaxWorldSize());
        server.getPlayerList().addWorldborderListener(level);
        server.markWorldsDirty();
        notifyLevelLoaded(level);
        syncClientDimensionLists(key, true);
        return level;
    }

    public static String retainedFilesMessage(Identifier id) {
        return "Dimension " + id + " has saved files. Stop the server and archive dimensions/" + id.getNamespace() + "/" + id.getPath() + " before reusing the name.";
    }

    private static void discardFailedLevel(MinecraftServer server, ServerLevel level, RuntimeException failure) {
        try {
            RFToolsUtilityCompat.removeReceiverDestinations(server.overworld(), level.dimension());
        } catch (RuntimeException cleanupFailure) {
            failure.addSuppressed(cleanupFailure);
        }
        try {
            level.close();
            var path = server.storageSource.getDimensionPath(level.dimension());
            if (Files.exists(path, LinkOption.NOFOLLOW_LINKS)) {
                var archiveRoot = server.storageSource.getLevelPath(LevelResource.ROOT).resolve("rftoolsdim_failed_creations");
                Files.createDirectories(archiveRoot);
                var archive = Files.move(path, archiveRoot.resolve(UUID.randomUUID().toString()));
                RFToolsDim.setup.getLogger().warn("Archived failed creation of {} at {}", level.dimension().identifier(), archive);
            }
        } catch (IOException | RuntimeException cleanupFailure) {
            failure.addSuppressed(cleanupFailure);
        }
    }

    // Schedule changes on the server thread, after Minecraft finishes ticking and iterating its levels.
    public static void runAfterLevelTicks(MinecraftServer server, Runnable change) {
        pendingLevelChanges.add(new ScheduledLevelChange(server, change));
    }

    public static void applyScheduledLevelChanges(MinecraftServer server) {
        if (pendingLevelChanges.isEmpty()) {
            return;
        }
        var changes = List.copyOf(pendingLevelChanges);
        pendingLevelChanges.clear();
        for (var change : changes) {
            if (change.server() == server) {
                try {
                    change.action().run();
                } catch (RuntimeException error) {
                    RFToolsDim.setup.getLogger().error("Could not apply a scheduled dimension change", error);
                }
            }
        }
    }

    public static void requestRetirement(MinecraftServer server, Identifier id, boolean staleOnly, Consumer<RetirementResult> callback) {
        runAfterLevelTicks(server, () -> {
            RetirementResult result;
            try {
                result = retire(server, id, staleOnly);
            } catch (RuntimeException error) {
                RFToolsDim.setup.getLogger().error("Could not retire dimension {}", id, error);
                result = new RetirementResult(false, "Could not retire " + id + ". See the server log.");
            }
            callback.accept(result);
        });
    }

    @SuppressWarnings("deprecation")
    private static RetirementResult retire(MinecraftServer server, Identifier id, boolean staleOnly) {
        if (!RFToolsDim.MODID.equals(id.getNamespace())) {
            return new RetirementResult(false, id + " is outside the RFTools Dimensions namespace.");
        }
        var key = ResourceKey.create(Registries.DIMENSION, id);
        var level = server.getLevel(key);
        var stem = getLevelStem(server, key);
        var metadata = PersistantDimensionManager.get(server.overworld());
        boolean liveRFToolsLevel = level != null && level.getChunkSource().getGenerator() instanceof RFToolsChunkGenerator;
        boolean removeStem = stem != null && stem.generator() instanceof RFToolsChunkGenerator && (level == null || liveRFToolsLevel);

        if (staleOnly && liveRFToolsLevel) {
            return new RetirementResult(false, id + " is still registered as a RFTools dimension.");
        }
        if (!liveRFToolsLevel && !removeStem && metadata.getData(id) == null) {
            return new RetirementResult(false, "No RFTools dimension or stale metadata was found for " + id + ".");
        }
        if (liveRFToolsLevel && (!level.players().isEmpty() || level.getChunkSource().chunkMap.hasWork())) {
            return new RetirementResult(false, id + " is in use. Remove players and chunk tickets, then wait for its chunks to unload.");
        }

        var registry = removeStem ? replaceStem(server, key, null) : null;
        if (liveRFToolsLevel) {
            level.save(null, true, false);
            notifyLevelUnloaded(level);
            server.forgeGetWorldMap().remove(key);
            server.markWorldsDirty();
            try {
                level.close();
            } catch (IOException | RuntimeException error) {
                // A partially closed level cannot safely resume ticking. Retain its files for recovery.
                RFToolsDim.setup.getLogger().error("Error closing retired dimension {}. Restart before archiving its files.", id, error);
            }
        }
        if (registry != null) {
            installStems(server, registry);
        }

        if (liveRFToolsLevel || (level == null && (stem == null || removeStem))) {
            try {
                RFToolsUtilityCompat.removeReceiverDestinations(server.overworld(), key);
            } catch (RuntimeException error) {
                RFToolsDim.setup.getLogger().error("Could not remove receiver destinations for {}", id, error);
            }
        }
        metadata.forget(id);
        DimensionCreator.get().clearDimension(id);
        if (liveRFToolsLevel || removeStem) {
            server.saveEverything(true, true, false);
            syncClientDimensionLists(key, false);
            return new RetirementResult(true, "Retired " + id + ". Its dimension files have been kept.");
        }
        return new RetirementResult(true, "Removed stale RFTools metadata for " + id + ".");
    }

    @Nullable
    private static LevelStem getLevelStem(MinecraftServer server, ResourceKey<Level> key) {
        return server.registryAccess().lookupOrThrow(Registries.LEVEL_STEM).getValue(stemKey(key));
    }

    private static ResourceKey<LevelStem> stemKey(ResourceKey<Level> key) {
        return ResourceKey.create(Registries.LEVEL_STEM, key.identifier());
    }

    private static Registry<LevelStem> replaceStem(MinecraftServer server, ResourceKey<Level> key, @Nullable LevelStem stem) {
        var old = server.registryAccess().lookupOrThrow(Registries.LEVEL_STEM);
        var replacement = new MappedRegistry<>(Registries.LEVEL_STEM, Lifecycle.stable(), false);
        var dimension = stemKey(key);
        for (var entry : old.entrySet()) {
            if (!entry.getKey().equals(dimension)) {
                replacement.register(entry.getKey(), entry.getValue(), old.registrationInfo(entry.getKey()).orElse(RegistrationInfo.BUILT_IN));
            }
        }
        if (stem != null) {
            Registry.register(replacement, dimension, stem);
        }
        return replacement.freeze();
    }

    private static void installStems(MinecraftServer server, Registry<LevelStem> stems) {
        var composite = (RegistryAccess.ImmutableRegistryAccess) server.registries().compositeAccess();
        var registries = new HashMap<ResourceKey<? extends Registry<?>>, Registry<?>>(composite.registries);
        registries.put(Registries.LEVEL_STEM, stems);
        composite.registries = registries;
        var settings = server.getWorldGenSettings();
        settings.dimensions = new WorldDimensions(stems);
        settings.setDirty();
    }

    private static void notifyLevelLoaded(ServerLevel level) {
        try {
            NeoForge.EVENT_BUS.post(new LevelEvent.Load(level));
        } catch (RuntimeException error) {
            RFToolsDim.setup.getLogger().error("Error notifying listeners of dimension creation {}", level.dimension().identifier(), error);
        }
    }

    private static void notifyLevelUnloaded(ServerLevel level) {
        try {
            NeoForge.EVENT_BUS.post(new LevelEvent.Unload(level));
        } catch (RuntimeException error) {
            RFToolsDim.setup.getLogger().error("Error notifying listeners of dimension retirement {}", level.dimension().identifier(), error);
        }
    }

    private static void syncClientDimensionLists(ResourceKey<Level> key, boolean added) {
        try {
            Set<ResourceKey<Level>> dimensions = Set.of(key);
            PacketSyncDimensionListChanges.updateClientDimensionLists(added ? dimensions : Set.of(), added ? Set.of() : dimensions);
        } catch (RuntimeException error) {
            RFToolsDim.setup.getLogger().error("Could not sync dimension {} to clients", key.identifier(), error);
        }
    }

    public record RetirementResult(boolean success, String message) {
    }

    private record ScheduledLevelChange(MinecraftServer server, Runnable action) {
    }
}
