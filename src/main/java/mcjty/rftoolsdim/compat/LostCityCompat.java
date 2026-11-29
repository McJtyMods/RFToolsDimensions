package mcjty.rftoolsdim.compat;

import mcjty.rftoolsdim.RFToolsDim;
import java.lang.reflect.Method;
import net.fabricmc.loader.api.FabricLoader;
import mcjty.rftoolsdim.dimension.terraintypes.TerrainType;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

public class LostCityCompat {

    private static Object api;
    private static Method registerDimension;

    public static void register() {
        if (!FabricLoader.getInstance().isModLoaded("lostcities")) {
            return;
        }
        try {
            var mod = Class.forName("mcjty.lostcities.LostCities");
            var apiType = Class.forName("mcjty.lostcities.api.ILostCities");
            api = mod.getField("lostCitiesImp").get(null);
            registerDimension = apiType.getMethod("registerDimension", ServerLevel.class, ResourceKey.class, String.class);
        } catch (ReflectiveOperationException e) {
            RFToolsDim.setup.getLogger().warn("Could not initialize Lost Cities integration", e);
        }
    }

    public static boolean hasLostCities() {
        return registerDimension != null;
    }

    public static void registerDimension(ServerLevel level, ResourceKey<Level> key, String profile) {
        try {
            registerDimension.invoke(api, level, key, profile);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not register a Lost Cities dimension", e);
        }
    }

    public static String getProfile(TerrainType terrainType) {
        return switch (terrainType) {
            case CAVERN -> "cavern";
            default -> "default";
        };
    }

}
