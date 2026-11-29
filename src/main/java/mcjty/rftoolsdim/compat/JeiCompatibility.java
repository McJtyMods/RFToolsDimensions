package mcjty.rftoolsdim.compat;

import mcjty.rftoolsdim.RFToolsDim;
import mcjty.rftoolsdim.modules.dimlets.DimletModule;
import mcjty.rftoolsdim.modules.dimlets.data.DimletKey;
import mcjty.rftoolsdim.modules.dimlets.data.DimletTools;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import javax.annotation.Nonnull;

@JeiPlugin
public class JeiCompatibility implements IModPlugin {


    @Nonnull
    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(RFToolsDim.MODID, "jeiplugin");
    }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        registration.registerSubtypeInterpreter(VanillaTypes.ITEM_STACK, DimletModule.ATTRIBUTE_DIMLET.get(), DimletInterpreter.INSTANCE);
        registration.registerSubtypeInterpreter(VanillaTypes.ITEM_STACK, DimletModule.TERRAIN_DIMLET.get(), DimletInterpreter.INSTANCE);
        registration.registerSubtypeInterpreter(VanillaTypes.ITEM_STACK, DimletModule.FLUID_DIMLET.get(), DimletInterpreter.INSTANCE);
        registration.registerSubtypeInterpreter(VanillaTypes.ITEM_STACK, DimletModule.FEATURE_DIMLET.get(), DimletInterpreter.INSTANCE);
        registration.registerSubtypeInterpreter(VanillaTypes.ITEM_STACK, DimletModule.MOB_DIMLET.get(), DimletInterpreter.INSTANCE);
        registration.registerSubtypeInterpreter(VanillaTypes.ITEM_STACK, DimletModule.WEATHER_DIMLET.get(), DimletInterpreter.INSTANCE);
        registration.registerSubtypeInterpreter(VanillaTypes.ITEM_STACK, DimletModule.EFFECT_DIMLET.get(), DimletInterpreter.INSTANCE);
        registration.registerSubtypeInterpreter(VanillaTypes.ITEM_STACK, DimletModule.BIOME_DIMLET.get(), DimletInterpreter.INSTANCE);
        registration.registerSubtypeInterpreter(VanillaTypes.ITEM_STACK, DimletModule.BIOME_CONTROLLER_DIMLET.get(), DimletInterpreter.INSTANCE);
        registration.registerSubtypeInterpreter(VanillaTypes.ITEM_STACK, DimletModule.BLOCK_DIMLET.get(), DimletInterpreter.INSTANCE);
        registration.registerSubtypeInterpreter(VanillaTypes.ITEM_STACK, DimletModule.TIME_DIMLET.get(), DimletInterpreter.INSTANCE);
        registration.registerSubtypeInterpreter(VanillaTypes.ITEM_STACK, DimletModule.DIGIT_DIMLET.get(), DimletInterpreter.INSTANCE);
        registration.registerSubtypeInterpreter(VanillaTypes.ITEM_STACK, DimletModule.ADMIN_DIMLET.get(), DimletInterpreter.INSTANCE);
    }

    public static class DimletInterpreter implements ISubtypeInterpreter<ItemStack> {

        public static final DimletInterpreter INSTANCE = new DimletInterpreter();

        @Override
        public @Nullable Object getSubtypeData(ItemStack ingredient, UidContext context) {
            DimletKey key = DimletTools.getDimletKey(ingredient);
            return key == null ? "null" : key.key();
        }

        @Override
        public String getLegacyStringSubtypeInfo(ItemStack ingredient, UidContext context) {
            return "";
        }
    }
}
