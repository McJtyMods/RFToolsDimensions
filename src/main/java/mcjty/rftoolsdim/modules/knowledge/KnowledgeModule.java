package mcjty.rftoolsdim.modules.knowledge;

import mcjty.lib.datagen.DataGen;
import mcjty.lib.datagen.Dob;
import mcjty.lib.modules.IModule;
import mcjty.rftoolsdim.modules.dimlets.data.DimletRarity;
import mcjty.rftoolsdim.modules.knowledge.data.KnowledgeManager;
import mcjty.rftoolsdim.modules.knowledge.data.LostKnowledgeData;
import mcjty.rftoolsdim.modules.knowledge.items.LostKnowledgeItem;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

import static mcjty.lib.datagen.DataGen.has;
import static mcjty.rftoolsdim.RFToolsDim.tab;
import static mcjty.rftoolsdim.setup.Registration.COMPONENTS;
import static mcjty.rftoolsdim.setup.Registration.ITEMS;

public class KnowledgeModule implements IModule {

    public static final DeferredItem<LostKnowledgeItem> COMMON_LOST_KNOWLEDGE = ITEMS.register("common_lost_knowledge", tab(properties -> new LostKnowledgeItem(properties, DimletRarity.COMMON)));
    public static final DeferredItem<LostKnowledgeItem> UNCOMMON_LOST_KNOWLEDGE = ITEMS.register("uncommon_lost_knowledge", tab(properties -> new LostKnowledgeItem(properties, DimletRarity.UNCOMMON)));
    public static final DeferredItem<LostKnowledgeItem> RARE_LOST_KNOWLEDGE = ITEMS.register("rare_lost_knowledge", tab(properties -> new LostKnowledgeItem(properties, DimletRarity.RARE)));
    public static final DeferredItem<LostKnowledgeItem> LEGENDARY_LOST_KNOWLEDGE = ITEMS.register("legendary_lost_knowledge", tab(properties -> new LostKnowledgeItem(properties, DimletRarity.LEGENDARY)));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<LostKnowledgeData>> ITEM_LOST_KNOWLEDGE_DATA = COMPONENTS.registerComponentType(
            "lost_knowledge_data",
            builder -> builder
                    .persistent(LostKnowledgeData.CODEC)
                    .networkSynchronized(LostKnowledgeData.STREAM_CODEC));

    public KnowledgeModule() {
        NeoForge.EVENT_BUS.addListener(this::onTagsUpdated);
        NeoForge.EVENT_BUS.addListener(this::onServerStopped);
    }

    private void onTagsUpdated(TagsUpdatedEvent event) {
        if (event.getUpdateCause() == TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) {
            KnowledgeManager.get().clearCatalog();
        } else {
            KnowledgeManager.getClient().clearCatalog();
        }
    }

    private void onServerStopped(ServerStoppedEvent event) {
        KnowledgeManager.get().clear();
    }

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
                Dob.itemBuilder(COMMON_LOST_KNOWLEDGE)
                        .generatedItem("item/common_lost_knowledge"),
                Dob.itemBuilder(UNCOMMON_LOST_KNOWLEDGE)
                        .generatedItem("item/uncommon_lost_knowledge")
                        .shaped(builder -> builder
                                        .define('u', COMMON_LOST_KNOWLEDGE.get())
                                        .unlockedBy("knowledge", has(COMMON_LOST_KNOWLEDGE.get())),
                                "uuu", "uuu", "uuu"),
                Dob.itemBuilder(RARE_LOST_KNOWLEDGE)
                        .generatedItem("item/rare_lost_knowledge")
                        .shaped(builder -> builder
                                        .define('u', UNCOMMON_LOST_KNOWLEDGE.get())
                                        .unlockedBy("knowledge", has(COMMON_LOST_KNOWLEDGE.get())),
                                "uuu", "uuu", "uuu"),
                Dob.itemBuilder(LEGENDARY_LOST_KNOWLEDGE)
                        .generatedItem("item/legendary_lost_knowledge")
                        .shaped(builder -> builder
                                        .define('u', RARE_LOST_KNOWLEDGE.get())
                                        .unlockedBy("knowledge", has(COMMON_LOST_KNOWLEDGE.get())),
                                "uuu", "uuu", "uuu")
        );
    }
}
