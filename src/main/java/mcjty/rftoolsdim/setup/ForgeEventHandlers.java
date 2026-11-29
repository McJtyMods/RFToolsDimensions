package mcjty.rftoolsdim.setup;

import mcjty.rftoolsdim.RFToolsDim;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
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
        if (!event.getLevel().isClientSide) {
            // This should be in PotentialSpawns but that doesn't appear to be working correctly
            handleSpawning(event);

            if (event.getLevel().dimension() == Level.OVERWORLD) {
                powerHandler.handlePower(event.getLevel());
            }
        }
    }

    private void handleSpawning(LevelTickEvent.Pre event) {
        if (event.getLevel().isClientSide) {
            return;
        }
        ServerLevel serverWorld = (ServerLevel) event.getLevel();
        if (serverWorld.players().isEmpty()) {
            return;
        }
        if (serverWorld.getChunkSource().getGenerator() instanceof RFToolsChunkGenerator chunkGenerator) {
            if (random.nextInt(20) == 10) {
                CompiledDescriptor compiledDescriptor = chunkGenerator.getDimensionSettings().getRuntimeDescriptor();
                DimensionData data = PersistantDimensionManager.get(serverWorld).getData(serverWorld.dimension().location());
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
        DynamicDimensionManager.retireScheduledDimensions(event.getServer());
    }

    @SubscribeEvent
    public void onFinalizeSpawn(FinalizeSpawnEvent event) {
        switch (event.getSpawnType()) {
            case BREEDING, BUCKET, COMMAND, SPAWN_EGG, DISPENSER -> {
                return;
            }
        }

        ServerLevel level = event.getLevel().getLevel();
        if (level.getChunkSource().getGenerator() instanceof RFToolsChunkGenerator generator) {
            var attributes = generator.getDimensionSettings().getRuntimeDescriptor().getAttributeTypes();
            MobCategory category = event.getEntity().getType().getCategory();
            boolean blocked = switch (category) {
                case MONSTER -> attributes.contains(AttributeType.PEACEFUL);
                case MISC -> false;
                default -> attributes.contains(AttributeType.NO_ANIMALS);
            };
            if (blocked) {
                event.setSpawnCancelled(true);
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
        DimensionCreator.get().restoreRuntimeDescriptors(event.getServer());
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        // Send over the dimlets to the client
        RFToolsDim.setup.getLogger().info("Client logged in: sending dimlet packages");
        Map<DimletKey, DimletSettings> collected = new HashMap<>();
        DimletDictionary dictionary = DimletDictionary.get();
        for (DimletKey key : dictionary.getDimlets()) {
            collected.put(key, dictionary.getSettings(key));
            if (collected.size() >= 100) {
                RFToolsDimMessages.sendToPlayer(PacketSendDimletPackages.create(collected), event.getEntity());
                collected.clear();
            }
        }
        if (!collected.isEmpty()) {
            RFToolsDimMessages.sendToPlayer(PacketSendDimletPackages.create(collected), event.getEntity());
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
