package mcjty.rftoolsdim.modules.various;

import mcjty.lib.blocks.RBlock;
import mcjty.lib.datagen.DataGen;
import mcjty.lib.datagen.Dob;
import mcjty.lib.modules.IModule;
import mcjty.rftoolsdim.modules.dimlets.lootmodifier.EndermanLootModifier;
import mcjty.rftoolsdim.modules.dimlets.lootmodifier.LootTableCondition;
import mcjty.rftoolsdim.modules.various.blocks.ActivityProbeBlock;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Holder;
import java.util.Optional;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.loot.LootTableIdCondition;

import java.util.Set;

import static mcjty.lib.datagen.DataGen.has;
import static mcjty.rftoolsdim.setup.Registration.registerSimpleBlock;
import static mcjty.lib.datagen.model.ModelProvider.BLOCK_FOLDER;

public class VariousModule implements IModule {

    public static final RBlock<ActivityProbeBlock, BlockItem, BlockEntity> ACTIVITY_PROBE = registerSimpleBlock("activity_probe", ActivityProbeBlock::new);

    @Override
    public void init(FMLCommonSetupEvent event) {
    }

    @Override
    public void initClient(FMLClientSetupEvent event) {

    }

    @Override
    public void initConfig(IEventBus bus) {
    }

    @Override
    public void initDatagen(DataGen dataGen, HolderLookup.Provider provider) {
        dataGen.add(
                Dob.builder()
                        .glm("enderman_extra", () -> new EndermanLootModifier(Optional.of(Holder.direct(
                                LootTableIdCondition.builder(EntityTypes.ENDERMAN.getDefaultLootTable().orElseThrow().identifier()).build()
                        )), IGlobalLootModifier.DEFAULT_PRIORITY, 0.1f, 0.02f, 0.002f, 0f, 0.02f, 0.005f, 0.0001f, 0.00001f))
                        .glm("chest_extra", () -> new EndermanLootModifier(Optional.of(Holder.direct(
                                new LootTableCondition(Set.of(
                                        BuiltInLootTables.VILLAGE_CARTOGRAPHER.identifier(),
                                        BuiltInLootTables.VILLAGE_PLAINS_HOUSE.identifier(),
                                        BuiltInLootTables.VILLAGE_TOOLSMITH.identifier(),
                                        BuiltInLootTables.DESERT_PYRAMID.identifier(),
                                        BuiltInLootTables.RUINED_PORTAL.identifier(),
                                        BuiltInLootTables.SHIPWRECK_TREASURE.identifier(),
                                        BuiltInLootTables.JUNGLE_TEMPLE.identifier(),
                                        BuiltInLootTables.SIMPLE_DUNGEON.identifier(),
                                        BuiltInLootTables.ABANDONED_MINESHAFT.identifier()
                                ))
                        )), IGlobalLootModifier.DEFAULT_PRIORITY, 0.05f, 0.01f, 0.001f, 0f, 0.02f, 0.005f, 0.0001f, 0.00001f))
                        .glm("chest_extraplus", () -> new EndermanLootModifier(Optional.of(Holder.direct(
                                new LootTableCondition(Set.of(
                                        BuiltInLootTables.STRONGHOLD_LIBRARY.identifier(),
                                        BuiltInLootTables.BASTION_TREASURE.identifier(),
                                        BuiltInLootTables.ANCIENT_CITY.identifier(),
                                        BuiltInLootTables.END_CITY_TREASURE.identifier(),
                                        BuiltInLootTables.PILLAGER_OUTPOST.identifier(),
                                        BuiltInLootTables.BURIED_TREASURE.identifier(),
                                        BuiltInLootTables.WOODLAND_MANSION.identifier()
                                ))
                        )), IGlobalLootModifier.DEFAULT_PRIORITY, 0.1f, 0.02f, 0.002f, 0.001f, 0.04f, 0.01f, 0.0002f, 0.00002f))
        );
        dataGen.add(
                Dob.blockBuilder(ACTIVITY_PROBE)
                        .ironPickaxeTags()
                        .parentedItem("block/activity_probe")
                        .simpleLoot()
                        .blockState(p -> p.singleTextureBlock(ACTIVITY_PROBE.block().get(), BLOCK_FOLDER + "/activity_probe", "block/activity_probe"))
                        .shaped(builder -> builder
                                        .define('F', mcjty.rftoolsbase.modules.various.VariousModule.MACHINE_FRAME.get())
                                        .define('s', mcjty.rftoolsbase.modules.various.VariousModule.DIMENSIONALSHARD.get())
                                        .define('C', mcjty.rftoolsbase.modules.various.VariousModule.INFUSED_ENDERPEARL.get())
                                        .unlockedBy("shard", has(mcjty.rftoolsbase.modules.various.VariousModule.DIMENSIONALSHARD.get())),
                                "sCs", "CFC", "sCs")
        );
    }
}
