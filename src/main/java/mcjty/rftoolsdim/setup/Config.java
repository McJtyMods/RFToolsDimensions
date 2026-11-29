package mcjty.rftoolsdim.setup;


import mcjty.lib.modules.Modules;
import mcjty.rftoolsdim.dimension.DimensionConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.config.ModConfig;

public class Config {

    public static final String CATEGORY_GENERAL = "general";


    public static final ModConfigSpec.Builder SERVER_BUILDER = new ModConfigSpec.Builder();
    public static final ModConfigSpec.Builder COMMON_BUILDER = new ModConfigSpec.Builder();
    public static final ModConfigSpec.Builder CLIENT_BUILDER = new ModConfigSpec.Builder();

    public static ModConfigSpec SERVER_CONFIG;
    public static ModConfigSpec COMMON_CONFIG;
    public static ModConfigSpec CLIENT_CONFIG;

    public static void register(ModContainer mod, IEventBus bus, Modules modules) {
        setupGeneralConfig();
        DimensionConfig.init();
        modules.initConfig(bus);

        SERVER_CONFIG = SERVER_BUILDER.build();
        COMMON_CONFIG = COMMON_BUILDER.build();
        CLIENT_CONFIG = CLIENT_BUILDER.build();

        mod.registerConfig(ModConfig.Type.LOCAL, CLIENT_CONFIG);
        mod.registerConfig(ModConfig.Type.SYNCED, COMMON_CONFIG, "rftoolsdim-common.toml");
        mod.registerConfig(ModConfig.Type.SYNCED, SERVER_CONFIG, "rftoolsdim-server.toml");
    }

    private static void setupGeneralConfig() {
        SERVER_BUILDER.comment("General settings").push(CATEGORY_GENERAL);
        CLIENT_BUILDER.comment("General settings").push(CATEGORY_GENERAL);

        SERVER_BUILDER.pop();
        CLIENT_BUILDER.pop();
    }

}
