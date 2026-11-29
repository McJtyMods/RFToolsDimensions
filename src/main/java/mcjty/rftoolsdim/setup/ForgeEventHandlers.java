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
import net.minecraft.util.random.Weighted;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.bus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class ForgeEventHandlers {

    private final Random random = new Random();
    private final PowerHandler powerHandler = new PowerHandler();

    private static int counter = 50;

    @SubscribeEvent
    public void onNeighborNotify(BlockEvent.NeighborNotifyEvent event) {
        // UGLY HACK to prevent stack overflow in rftools dimensions with block updates
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            if (serverLevel.getChunkSource().getGenerator() instanceof RFToolsChunkGenerator) {
                counter--;
                if (counter < 0) {
                    counter = 50;
                    StackTraceElement[] stacktrace = Thread.currentThread().getStackTrace();
                    if (stacktrace.length > 400) {
                        RFToolsDim.setup.getLogger().warn("Canceled a possible stackoverflow: " + stacktrace.length);
                        event.setCanceled(true);
                        counter = 1;    // Force to check sooner
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public void onWorldTick(LevelTickEvent.Pre event) {
        if (!event.getLevel().isClientSide()) {
            // This should be in PotentialSpawns but that doesn't appear to be working correctly
            handleSpawning(event);

            if (event.getLevel().dimension() == Level.OVERWORLD) {
                powerHandler.handlePower(event.getLevel());
            }
        }
    }

    private void handleSpawning(LevelTickEvent.Pre event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        ServerLevel serverWorld = (ServerLevel) event.getLevel();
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
                    for (Entity entity : serverWorld.getEntities().getAll()) {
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

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        DynamicDimensionManager.applyScheduledLevelChanges(event.getServer());
    }

    @SubscribeEvent
    public void onPotentialSpawns(LevelEvent.PotentialSpawns event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !(level.getChunkSource().getGenerator() instanceof RFToolsChunkGenerator generator)) {
            return;
        }
        var descriptor = generator.getDimensionSettings().getRuntimeDescriptor();
        var category = event.getMobCategory();
        var mobs = descriptor.getExtraMobs();
        var attributes = descriptor.getAttributeTypes();
        if (category == MobCategory.MONSTER && attributes.contains(AttributeType.PEACEFUL)) {
            for (var spawn : List.copyOf(event.getSpawnerDataList())) {
                if (!mobs.contains(spawn.value().type())) {
                    event.removeSpawnerData(spawn);
                }
            }
        } else if (category != MobCategory.MONSTER && category != MobCategory.MISC
                && attributes.contains(AttributeType.NO_ANIMALS)) {
            List.copyOf(event.getSpawnerDataList()).forEach(event::removeSpawnerData);
            return;
        }
        for (var mob : mobs) {
            if (mob.getCategory() == category && event.getSpawnerDataList().stream().noneMatch(spawn -> spawn.value().type() == mob)) {
                event.addSpawnerData(new Weighted<>(new MobSpawnSettings.SpawnerData(mob, UniformInt.of(1, 3)), 20));
            }
        }
    }

    @SubscribeEvent
    public void onFinalizeSpawn(FinalizeSpawnEvent event) {
        switch (event.getSpawnType()) {
            case BREEDING, BUCKET, COMMAND, SPAWN_ITEM_USE, DISPENSER -> {
                return;
            }
        }

        ServerLevel level = event.getLevel().getLevel();
        if (level.getChunkSource().getGenerator() instanceof RFToolsChunkGenerator generator) {
            var descriptor = generator.getDimensionSettings().getRuntimeDescriptor();
            var attributes = descriptor.getAttributeTypes();
            var mob = event.getEntity();
            MobCategory category = mob.getType().getCategory();
            boolean blocked = switch (category) {
                case MONSTER -> attributes.contains(AttributeType.PEACEFUL) && !descriptor.getExtraMobs().contains(mob.getType());
                case MISC -> false;
                default -> attributes.contains(AttributeType.NO_ANIMALS);
            };
            if (blocked) {
                event.setSpawnCancelled(true);
            } else if (!event.isSpawnCancelled()) {
                DimensionEffect.strengthenMob(mob, descriptor.getMobHealthMultiplier());
            }
        }
    }

    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        RFToolsDim.setup.getLogger().info("Reading dimlet packages: ");
        DimletDictionary.get().reset();
        for (String file : DimletConfig.DIMLET_PACKAGES.get()) {
            DimletDictionary.get().readPackage(event.getServer().registryAccess(), file);
        }
        KnowledgeManager.get().initializeBlockKnowledge(event.getServer().overworld());
        DimensionCreator.get().restoreRuntimeDescriptors(event.getServer());
    }

    @SubscribeEvent
    public void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            DimensionWeather.syncPlayer(player, player.level());
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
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

    //    private MobSpawnInfo.Spawners blobEntry = null;
//
//    @SubscribeEvent
//    public void onPotentialSpawn(WorldEvent.PotentialSpawns event) {
//        IWorld ilevel = event.getLevel();
//        if (iworld instanceof World) {
//            if (blobEntry == null) {
//                blobEntry = new MobSpawnInfo.Spawners(BlobModule.DIMENSIONAL_BLOB.get(), 300, 6, 20);
//            }
//            if (RFToolsDim.MODID.equals(((World) iworld).getDimensionKey().getLocation().getNamespace())) {
//                event.getList().add(blobEntry);
//            }
//        }
//
//    }

//    private static List<MobSpawnInfo.Spawners> mobsAt(ServerWorld world, StructureManager structureManager, ChunkGenerator generator, EntityClassification entityClassification, BlockPos pos, @Nullable Biome biome) {
//        return ((entityClassification == EntityClassification.MONSTER)
//                && (world.getBlockState(pos.down()).getBlock() == Blocks.NETHER_BRICKS)
//                && structureManager.getStructureStart(pos, false, Structure.FORTRESS).isValid())
//                ? Structure.FORTRESS.getSpawnList()
//                : generator.getMobsAt((biome != null)
//                            ? biome
//                            : world.getBiome(pos),
//                    structureManager, entityClassification, pos);
//    }
//
}
