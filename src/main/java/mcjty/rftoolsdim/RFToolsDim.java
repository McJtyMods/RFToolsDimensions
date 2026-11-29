package mcjty.rftoolsdim;

import mcjty.lib.modules.Modules;
import mcjty.rftoolsdim.modules.blob.BlobModule;
import mcjty.rftoolsdim.modules.decorative.DecorativeModule;
import mcjty.rftoolsdim.modules.dimensionbuilder.DimensionBuilderModule;
import mcjty.rftoolsdim.modules.dimensioneditor.DimensionEditorModule;
import mcjty.rftoolsdim.modules.dimlets.DimletModule;
import mcjty.rftoolsdim.modules.enscriber.EnscriberModule;
import mcjty.rftoolsdim.modules.essences.EssencesModule;
import mcjty.rftoolsdim.modules.knowledge.KnowledgeModule;
import mcjty.rftoolsdim.modules.various.VariousModule;
import mcjty.rftoolsdim.modules.workbench.WorkbenchModule;
import mcjty.rftoolsdim.setup.Config;
import mcjty.rftoolsdim.setup.ModSetup;
import mcjty.rftoolsdim.setup.RFToolsDimMessages;
import mcjty.rftoolsdim.setup.Registration;
import net.fabricmc.api.ModInitializer;
import net.minecraft.world.item.Item;
import team.reborn.energy.api.EnergyStorage;

import java.util.function.Function;

public class RFToolsDim implements ModInitializer {

    public static final String MODID = "rftoolsdim";
    public static RFToolsDim instance;
    public static final ModSetup setup = new ModSetup();
    public final Modules modules = new Modules();

    @Override
    public void onInitialize() {
        instance = this;
        modules.register(new VariousModule());
        modules.register(new DimensionBuilderModule());
        modules.register(new DimensionEditorModule());
        modules.register(new DimletModule());
        modules.register(new EnscriberModule());
        modules.register(new WorkbenchModule());
        modules.register(new BlobModule());
        modules.register(new KnowledgeModule());
        modules.register(new EssencesModule());
        modules.register(new DecorativeModule());

        Config.register(modules);
        Registration.register();
        RFToolsDimMessages.registerMessages();
        setup.init();
        modules.init();
        setup.registerBlockCapabilities(Registration.RBLOCKS);
        EnergyStorage.ITEM.registerForItems((stack, context) ->
                DimensionBuilderModule.PHASED_FIELD_GENERATOR.get().createEnergyStorage(context),
                DimensionBuilderModule.PHASED_FIELD_GENERATOR.get());
    }

    public static <T extends Item> Function<Item.Properties, T> tab(Function<Item.Properties, T> factory) {
        return properties -> setup.tab(() -> factory.apply(properties)).get();
    }
}
