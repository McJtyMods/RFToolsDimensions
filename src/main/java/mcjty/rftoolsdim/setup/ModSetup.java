package mcjty.rftoolsdim.setup;

import mcjty.lib.setup.DefaultModSetup;
import mcjty.rftoolsdim.commands.ModCommands;
import mcjty.rftoolsdim.compat.LostCityCompat;
import mcjty.rftoolsdim.dimension.features.RFTFeature;
import mcjty.rftoolsdim.modules.dimlets.lootmodifier.DimletLoot;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.GenerationStep;

public class ModSetup extends DefaultModSetup {

    @Override
    public void init() {
        super.init();
        GameEvents.register();
        DimletLoot.register();
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> ModCommands.register(dispatcher));
        BiomeModifications.addFeature(BiomeSelectors.all(), GenerationStep.Decoration.TOP_LAYER_MODIFICATION,
                ResourceKey.create(Registries.PLACED_FEATURE, RFTFeature.RFTFEATURE_ID));
    }

    @Override
    protected void setupModCompat() {
        LostCityCompat.register();
    }
}
