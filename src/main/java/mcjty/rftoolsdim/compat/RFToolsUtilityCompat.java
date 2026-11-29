package mcjty.rftoolsdim.compat;

import mcjty.rftoolsbase.api.teleportation.ITeleportationManager;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.WorldGenLevel;
import net.neoforged.fml.InterModComms;
import net.neoforged.fml.ModList;

import java.util.function.Function;

public class RFToolsUtilityCompat {

    public static void register() {
        if (ModList.get().isLoaded("rftoolsutility")) {
            registerInternal();
        }
    }

    private static boolean registered = false;
    public static ITeleportationManager teleportationManager = null;

    private static void registerInternal() {
        if (registered) {
            return;
        }
        registered = true;
        InterModComms.sendTo("rftoolsutility", "getTeleportationManager", GetTeleportationManager::new);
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

    public static class GetTeleportationManager implements Function<ITeleportationManager, Void> {

        @Override
        public Void apply(ITeleportationManager tm) {
            RFToolsUtilityCompat.teleportationManager = tm;
            return null;
        }
    }
}
