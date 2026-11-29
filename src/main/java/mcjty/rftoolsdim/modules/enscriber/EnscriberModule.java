package mcjty.rftoolsdim.modules.enscriber;

import net.minecraft.client.gui.screens.MenuScreens;
import mcjty.lib.blocks.BaseBlock;
import mcjty.lib.blocks.RBlock;
import mcjty.lib.container.GenericContainer;
import mcjty.lib.datagen.DataGen;
import mcjty.lib.datagen.Dob;
import mcjty.lib.modules.IModule;
import mcjty.rftoolsbase.modules.various.VariousModule;
import mcjty.rftoolsdim.modules.dimlets.DimletModule;
import mcjty.rftoolsdim.modules.enscriber.blocks.EnscriberTileEntity;
import mcjty.rftoolsdim.modules.enscriber.client.GuiEnscriber;
import mcjty.rftoolsdim.setup.Config;
import mcjty.rftoolsdim.setup.Registration;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.function.Supplier;

import static mcjty.lib.datagen.DataGen.has;
import static mcjty.rftoolsdim.setup.Registration.*;

public class EnscriberModule implements IModule {

    public static final RBlock<BaseBlock, BlockItem, EnscriberTileEntity> ENSCRIBER = RBLOCKS.registerBlock("enscriber",
            EnscriberTileEntity.class,
            EnscriberTileEntity::createBlock,
            (block, properties) -> new BlockItem(block.get(), properties.useBlockDescriptionPrefix()),
            EnscriberTileEntity::new);
    public static final Supplier<BlockEntityType<EnscriberTileEntity>> TYPE_ENSCRIBER = ENSCRIBER.be();
    public static final Supplier<MenuType<GenericContainer>> CONTAINER_ENSCRIBER = CONTAINERS.register("enscriber", GenericContainer::createContainerType);

    @Override
    public void init() {

    }

    @Override
    public void initClient() {
        registerMenuScreens();
    }

    private void registerMenuScreens() {
        MenuScreens.register(CONTAINER_ENSCRIBER.get(), GuiEnscriber::new);
    }

    @Override
    public void initConfig() {
        EnscriberConfig.init(Config.SERVER_BUILDER, Config.CLIENT_BUILDER);
    }

    @Override
    public void initDatagen(DataGen dataGen, HolderLookup.Provider provider) {
        dataGen.add(
                Dob.blockBuilder(ENSCRIBER)
                        .ironPickaxeTags()
                        .parentedItem("block/enscriber")
                        .standardLoot()
                        .blockState(p -> p.orientedBlock(ENSCRIBER.block().get(), p.frontBasedModel("enscriber", p.modLoc("block/dimensionenscriber"))))
                        .shaped(builder -> builder
                                        .define('F', mcjty.rftoolsbase.modules.various.VariousModule.MACHINE_FRAME.get())
                                        .define('C', Blocks.CRAFTING_TABLE)
                                        .define('u', DimletModule.EMPTY_DIMLET.get())
                                        .unlockedBy("frame", has(VariousModule.MACHINE_FRAME.get())),
                                "pup", "CFC", "pup")
        );
    }
}
