package mcjty.rftoolsdim.modules.essences;

import mcjty.lib.blocks.BaseBlock;
import mcjty.lib.blocks.RBlock;
import mcjty.lib.datagen.DataGen;
import mcjty.lib.datagen.Dob;
import mcjty.lib.modules.IModule;
import mcjty.rftoolsdim.modules.essences.blocks.BiomeAbsorberTileEntity;
import mcjty.rftoolsdim.modules.essences.blocks.BlockAbsorberTileEntity;
import mcjty.rftoolsdim.modules.essences.blocks.FluidAbsorberTileEntity;
import mcjty.rftoolsdim.modules.essences.blocks.StructureAbsorberTileEntity;
import mcjty.rftoolsdim.modules.essences.data.BiomeAbsorberData;
import mcjty.rftoolsdim.modules.essences.data.BlockFluidAbsorberData;
import mcjty.rftoolsdim.modules.essences.data.StructureAbsorberData;
import mcjty.rftoolsdim.setup.Config;
import mcjty.rftoolsdim.setup.Registration;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.Identifier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import mcjty.lib.container.AttachmentTypes;
import mcjty.lib.setup.DeferredHolder;
import mcjty.lib.setup.DeferredItem;

import java.util.function.Supplier;

import static mcjty.lib.datagen.DataGen.has;
import static mcjty.rftoolsdim.setup.Registration.*;
import static mcjty.lib.datagen.model.ModelProvider.BLOCK_FOLDER;

public class EssencesModule implements IModule {

    public static final RBlock<BaseBlock, BlockItem, BlockAbsorberTileEntity> BLOCK_ABSORBER = RBLOCKS.registerBlock("block_absorber",
            BlockAbsorberTileEntity.class,
            BlockAbsorberTileEntity::createBlock,
            (block, properties) -> new BlockItem(block.get(), properties.useBlockDescriptionPrefix()),
            BlockAbsorberTileEntity::new);
    public static final DeferredItem<BlockItem> BLOCK_ABSORBER_ITEM = BLOCK_ABSORBER.item();
    public static final Supplier<BlockEntityType<BlockAbsorberTileEntity>> TYPE_BLOCK_ABSORBER = BLOCK_ABSORBER.be();

    public static final RBlock<BaseBlock, BlockItem, FluidAbsorberTileEntity> FLUID_ABSORBER = RBLOCKS.registerBlock("fluid_absorber",
            FluidAbsorberTileEntity.class,
            FluidAbsorberTileEntity::createBlock,
            (block, properties) -> new BlockItem(block.get(), properties.useBlockDescriptionPrefix()),
            FluidAbsorberTileEntity::new);
    public static final DeferredItem<BlockItem> FLUID_ABSORBER_ITEM = FLUID_ABSORBER.item();
    public static final Supplier<BlockEntityType<FluidAbsorberTileEntity>> TYPE_FLUID_ABSORBER = FLUID_ABSORBER.be();

    public static final RBlock<BaseBlock, BlockItem, BiomeAbsorberTileEntity> BIOME_ABSORBER = RBLOCKS.registerBlock("biome_absorber",
            BiomeAbsorberTileEntity.class,
            BiomeAbsorberTileEntity::createBlock,
            (block, properties) -> new BlockItem(block.get(), properties.useBlockDescriptionPrefix()),
            BiomeAbsorberTileEntity::new);
    public static final DeferredItem<BlockItem> BIOME_ABSORBER_ITEM = BIOME_ABSORBER.item();
    public static final Supplier<BlockEntityType<BiomeAbsorberTileEntity>> TYPE_BIOME_ABSORBER = BIOME_ABSORBER.be();

    public static final RBlock<BaseBlock, BlockItem, StructureAbsorberTileEntity> STRUCTURE_ABSORBER = RBLOCKS.registerBlock("structure_absorber",
            StructureAbsorberTileEntity.class,
            StructureAbsorberTileEntity::createBlock,
            (block, properties) -> new BlockItem(block.get(), properties.useBlockDescriptionPrefix()),
            StructureAbsorberTileEntity::new);
    public static final DeferredItem<BlockItem> STRUCTURE_ABSORBER_ITEM = STRUCTURE_ABSORBER.item();
    public static final Supplier<BlockEntityType<StructureAbsorberTileEntity>> TYPE_STRUCTURE_ABSORBER = STRUCTURE_ABSORBER.be();

    public static final AttachmentType<BiomeAbsorberData> BIOME_ABSORBER_DATA = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath("rftoolsdim", "biome_absorber_data"),
            builder -> builder.initializer(() -> BiomeAbsorberData.DEFAULT).persistent(BiomeAbsorberData.CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BiomeAbsorberData>> ITEM_BIOME_ABSORBER_DATA = COMPONENTS.registerComponentType(
            "biome_absorber_data",
            builder -> builder
                    .persistent(BiomeAbsorberData.CODEC)
                    .networkSynchronized(BiomeAbsorberData.STREAM_CODEC));

    public static final AttachmentType<BlockFluidAbsorberData> BLOCKFLUID_ABSORBER_DATA = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath("rftoolsdim", "blockfluid_absorber_data"),
            builder -> builder.initializer(() -> BlockFluidAbsorberData.DEFAULT).persistent(BlockFluidAbsorberData.CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BlockFluidAbsorberData>> ITEM_BLOCKFLUID_ABSORBER_DATA = COMPONENTS.registerComponentType(
            "blockfluid_absorber_data",
            builder -> builder
                    .persistent(BlockFluidAbsorberData.CODEC)
                    .networkSynchronized(BlockFluidAbsorberData.STREAM_CODEC));

    public static final AttachmentType<StructureAbsorberData> STRUCTURE_ABSORBER_DATA = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath("rftoolsdim", "structure_absorber_data"),
            builder -> builder.initializer(() -> StructureAbsorberData.DEFAULT).persistent(StructureAbsorberData.CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<StructureAbsorberData>> ITEM_STRUCTURE_ABSORBER_DATA = COMPONENTS.registerComponentType(
            "structure_absorber_data",
            builder -> builder
                    .persistent(StructureAbsorberData.CODEC)
                    .networkSynchronized(StructureAbsorberData.STREAM_CODEC));

    @Override
    public void init() {
        AttachmentTypes.remember(BIOME_ABSORBER_DATA);
        AttachmentTypes.remember(BLOCKFLUID_ABSORBER_DATA);
        AttachmentTypes.remember(STRUCTURE_ABSORBER_DATA);
    }

    @Override
    public void initClient() {
    }

    @Override
    public void initConfig() {
        EssencesConfig.init(Config.SERVER_BUILDER, Config.CLIENT_BUILDER);
    }

    @Override
    public void initDatagen(DataGen dataGen, HolderLookup.Provider provider) {
        dataGen.add(
                Dob.blockBuilder(BLOCK_ABSORBER)
                        .ironPickaxeTags()
                        .parentedItem("block/block_absorber")
                        .standardLoot(ITEM_BLOCKFLUID_ABSORBER_DATA.get())
                        .blockState(p -> p.singleTextureBlock(BLOCK_ABSORBER.block().get(), BLOCK_FOLDER + "/block_absorber", "block/blockabsorber"))
                        .shaped(builder -> builder
                                        .define('s', mcjty.rftoolsbase.modules.various.VariousModule.DIMENSIONALSHARD.get())
                                        .define('C', Blocks.SPONGE)
                                        .define('u', Blocks.SLIME_BLOCK)
                                        .unlockedBy("sponge", has(Blocks.SPONGE)),
                                "usu", "sCs", "usu"),
                Dob.blockBuilder(FLUID_ABSORBER)
                        .ironPickaxeTags()
                        .parentedItem("block/fluid_absorber")
                        .standardLoot(ITEM_BLOCKFLUID_ABSORBER_DATA.get())
                        .blockState(p -> p.singleTextureBlock(FLUID_ABSORBER.block().get(), BLOCK_FOLDER + "/fluid_absorber", "block/fluidabsorber"))
                        .shaped(builder -> builder
                                        .define('s', mcjty.rftoolsbase.modules.various.VariousModule.DIMENSIONALSHARD.get())
                                        .define('C', Blocks.SPONGE)
                                        .define('u', Blocks.SLIME_BLOCK)
                                        .unlockedBy("sponge", has(Blocks.SPONGE)),
                                "uWu", "sCs", "usu"),
                Dob.blockBuilder(BIOME_ABSORBER)
                        .ironPickaxeTags()
                        .parentedItem("block/biome_absorber")
                        .standardLoot(ITEM_BIOME_ABSORBER_DATA.get())
                        .blockState(p -> p.singleTextureBlock(BIOME_ABSORBER.block().get(), BLOCK_FOLDER + "/biome_absorber", "block/biomeabsorber"))
                        .shaped(builder -> builder
                                        .define('s', mcjty.rftoolsbase.modules.various.VariousModule.DIMENSIONALSHARD.get())
                                        .define('C', Blocks.SPONGE)
                                        .define('u', ItemTags.LEAVES)
                                        .unlockedBy("sponge", has(Blocks.SPONGE)),
                                "usu", "sCs", "usu"),
                Dob.blockBuilder(STRUCTURE_ABSORBER)
                        .ironPickaxeTags()
                        .parentedItem("block/structure_absorber")
                        .standardLoot(ITEM_STRUCTURE_ABSORBER_DATA.get())
                        .blockState(p -> p.singleTextureBlock(STRUCTURE_ABSORBER.block().get(), BLOCK_FOLDER + "/structure_absorber", "block/structureabsorber"))
                        .shaped(builder -> builder
                                        .define('s', mcjty.rftoolsbase.modules.various.VariousModule.DIMENSIONALSHARD.get())
                                        .define('C', Blocks.SPONGE)
                                        .define('u', ItemTags.STONE_BRICKS)
                                        .unlockedBy("sponge", has(Blocks.SPONGE)),
                                "usu", "sCs", "usu")
        );
    }
}
