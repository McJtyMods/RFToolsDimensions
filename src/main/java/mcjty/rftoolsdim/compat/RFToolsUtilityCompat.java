package mcjty.rftoolsdim.compat;

import mcjty.rftoolsbase.api.screens.IScreenModuleRegistry;
import mcjty.rftoolsbase.api.teleportation.ITeleportationManager;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.WorldGenLevel;

public class RFToolsUtilityCompat {

    public static ITeleportationManager teleportationManager;

    public static void registerTeleportation(ITeleportationManager manager, IScreenModuleRegistry screens) {
        teleportationManager = manager;
    }

    public static void createTeleporter(WorldGenLevel reader, BlockPos pos, String name) {
        if (teleportationManager != null) {
            teleportationManager.createReceiver(reader.getLevel(), pos, name, -1);
        }
    }

    public static void createTeleporter(WorldGenLevel reader, BlockPos pos, String name, int power) {
        if (teleportationManager != null) {
            teleportationManager.createReceiver(reader.getLevel(), pos, name, power);
        }
    }

    public static String getReceiverName(ItemStack stack) {
        if (teleportationManager != null) {
            return teleportationManager.getReceiverName(stack);
        }
        return "";
    }

    public static void removeReceiverDestinations(Level level, ResourceKey<Level> key) {
        if (teleportationManager != null) {
            teleportationManager.removeReceiverDestinations(level, key);
        }
    }

}
