package mcjty.rftoolsdim.modules.dimensionbuilder.client;

import mcjty.lib.varia.SafeClientTools;
import mcjty.rftoolsdim.dimension.data.ClientDimensionData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;

public class ClientHelpers {

    public static String getDimensionName(ItemStack stack) {
        Level world = SafeClientTools.getClientWorld();
        if (world == null) {
            return "";
        }
        return world.dimension().identifier().getPath();
    }

    public static String getPowerString(ItemStack s) {
        Level world = SafeClientTools.getClientWorld();
        if (world == null) {
            return "";
        }
        Identifier id = world.dimension().identifier();
        long power = ClientDimensionData.get().getPower(id);
        long max = ClientDimensionData.get().getMaxPower(id);
        return power == -1 ? "<n.a.>" : power + " (" + max + ")";
    }

}
