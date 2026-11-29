package mcjty.rftoolsdim.setup;

import mcjty.rftoolsdim.RFToolsDim;
import mcjty.rftoolsdim.dimension.additional.DimensionEffect;
import mcjty.rftoolsdim.dimension.additional.DimensionWeather;
import mcjty.rftoolsdim.dimension.data.DimensionCreator;
import mcjty.rftoolsdim.dimension.data.DimensionData;
import mcjty.rftoolsdim.dimension.data.PersistantDimensionManager;
import mcjty.rftoolsdim.dimension.descriptor.CompiledDescriptor;
import mcjty.rftoolsdim.dimension.power.PowerHandler;
import mcjty.rftoolsdim.dimension.terraintypes.AttributeType;
import mcjty.rftoolsdim.dimension.terraintypes.RFToolsChunkGenerator;
import mcjty.rftoolsdim.dimension.tools.DynamicDimensionManager;
import mcjty.rftoolsdim.modules.blob.entities.DimensionalBlobEntity;
import mcjty.rftoolsdim.modules.blob.tools.Spawner;
import mcjty.rftoolsdim.modules.dimlets.DimletConfig;
import mcjty.rftoolsdim.modules.dimlets.data.DimletDictionary;
import mcjty.rftoolsdim.modules.dimlets.data.DimletKey;
import mcjty.rftoolsdim.modules.dimlets.data.DimletSettings;
import mcjty.rftoolsdim.modules.dimlets.network.PacketSendDimletPackages;
import mcjty.rftoolsdim.modules.knowledge.data.KnowledgeManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntitySpawnReason;

public class GameEvents {

    private static MinecraftServer server;
    private final Random random = new Random();
    private final PowerHandler powerHandler = new PowerHandler();

    public static MinecraftServer getServer() {
        return server;
    }

    public static void register() {
        GameEvents handler = new GameEvents();
        ServerLifecycleEvents.SERVER_STARTING.register(current -> server = current);
        ServerLifecycleEvents.SERVER_STARTED.register(handler::loadDimlets);
        ServerLifecycleEvents.SERVER_STOPPED.register(current -> {
            KnowledgeManager.get().clear();
            DimensionCreator.get().clear();
            DimletDictionary.get().reset();
            server = null;
        });
        ServerTickEvents.START_LEVEL_TICK.register(level -> {
            handler.handleSpawning(level);
            if (level.dimension() == Level.OVERWORLD) {
                handler.powerHandler.handlePower(level);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(DynamicDimensionManager::applyScheduledLevelChanges);
        ServerPlayConnectionEvents.JOIN.register((connection, sender, current) -> handler.onLogin(connection.player));
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, oldLevel, level) -> DimensionWeather.syncPlayer(player, level));
    }

    public static boolean configureSpawn(Entity entity, EntitySpawnReason reason) {
        switch (reason) {
            case BREEDING, BUCKET, COMMAND, SPAWN_ITEM_USE, DISPENSER -> {
                return false;
            }
            default -> {
            }
        }
        if (!(entity instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)
                || !(level.getChunkSource().getGenerator() instanceof RFToolsChunkGenerator generator)) {
            return false;
        }
        var descriptor = generator.getDimensionSettings().getRuntimeDescriptor();
        var attributes = descriptor.getAttributeTypes();
        boolean blocked = switch (mob.getType().getCategory()) {
            case MONSTER -> attributes.contains(AttributeType.PEACEFUL) && !descriptor.getExtraMobs().contains(mob.getType());
            case MISC -> false;
            default -> attributes.contains(AttributeType.NO_ANIMALS);
        };
        if (!blocked) {
            DimensionEffect.strengthenMob(mob, descriptor.getMobHealthMultiplier());
        }
        return blocked;
    }

    private void handleSpawning(ServerLevel serverWorld) {
        if (serverWorld.players().isEmpty()) {
            return;
        }
        if (serverWorld.getChunkSource().getGenerator() instanceof RFToolsChunkGenerator chunkGenerator) {
            if (random.nextInt(20) == 10) {
                CompiledDescriptor compiledDescriptor = chunkGenerator.getDimensionSettings().getRuntimeDescriptor();
                DimensionData data = PersistantDimensionManager.get(serverWorld).getData(serverWorld.dimension().identifier());
                if (!compiledDescriptor.getAttributeTypes().contains(AttributeType.NOBLOBS)
                        && !compiledDescriptor.getAttributeTypes().contains(AttributeType.PEACEFUL)) {
                    int count = 0;
                    for (Entity entity : serverWorld.getAllEntities()) {
                        if (entity instanceof DimensionalBlobEntity) {
                            count++;
                        }
                    }

                    if (count < 20) {
                        for (ServerPlayer player : serverWorld.players()) {
                            for (int i = 0; i < 5; i++) {
                                Spawner.spawnOne(serverWorld, player, compiledDescriptor, data, random);
                            }
                        }
                    }
                }
            }
        }
    }

    private void loadDimlets(MinecraftServer server) {
        RFToolsDim.setup.getLogger().info("Reading dimlet packages: ");
        DimletDictionary.get().reset();
        for (String file : DimletConfig.DIMLET_PACKAGES.get()) {
            DimletDictionary.get().readPackage(server.registryAccess(), file);
        }
        KnowledgeManager.get().initializeBlockKnowledge(server.overworld());
        DimensionCreator.get().restoreRuntimeDescriptors(server);
    }

    private void onLogin(ServerPlayer player) {
        DimensionCreator.get().clear();
        PowerHandler.syncOnLogin(player);
        DimensionWeather.syncPlayer(player, player.level());
        // Send over the dimlets to the client
        RFToolsDim.setup.getLogger().info("Client logged in: sending dimlet packages");
        Map<DimletKey, DimletSettings> collected = new HashMap<>();
        DimletDictionary dictionary = DimletDictionary.get();
        for (DimletKey key : dictionary.getDimlets()) {
            collected.put(key, dictionary.getSettings(key));
            if (collected.size() >= 100) {
                RFToolsDimMessages.sendToPlayer(PacketSendDimletPackages.create(player.level(), collected), player);
                collected.clear();
            }
        }
        if (!collected.isEmpty()) {
            RFToolsDimMessages.sendToPlayer(PacketSendDimletPackages.create(player.level(), collected), player);
        }
    }
}
