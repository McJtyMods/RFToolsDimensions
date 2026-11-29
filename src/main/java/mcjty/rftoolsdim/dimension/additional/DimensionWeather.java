package mcjty.rftoolsdim.dimension.additional;

import mcjty.rftoolsdim.dimension.terraintypes.RFToolsChunkGenerator;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Locale;

public record DimensionWeather(float rain, float thunder) {

    public static final DimensionWeather DEFAULT = new DimensionWeather(-1, -1);

    public enum Preset {
        DEFAULT(-1, -1),
        NO_RAIN(0, -1),
        LIGHT_RAIN(0.5f, -1),
        HARD_RAIN(1, -1),
        NO_THUNDER(-1, 0),
        LIGHT_THUNDER(-1, 0.5f),
        HARD_THUNDER(-1, 1);

        private final float rain;
        private final float thunder;

        Preset(float rain, float thunder) {
            this.rain = rain;
            this.thunder = thunder;
        }
    }

    public static Preset byName(String name) {
        try {
            return Preset.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public DimensionWeather apply(Preset preset) {
        return preset == Preset.DEFAULT ? DEFAULT
                : new DimensionWeather(preset.rain < 0 ? rain : preset.rain, preset.thunder < 0 ? thunder : preset.thunder);
    }

    private static DimensionWeather getOverride(ServerLevel level) {
        if (level.dimensionType().hasSkyLight()
                && level.getChunkSource().getGenerator() instanceof RFToolsChunkGenerator generator) {
            return generator.getDimensionSettings().getRuntimeDescriptor().getWeather();
        }
        return DEFAULT;
    }

    // Dimensions using DerivedLevelData follow the Overworld's weather on axes without a dimlet.
    public static boolean tick(ServerLevel level) {
        DimensionWeather weather = getOverride(level);
        if (weather.equals(DEFAULT)) {
            return false;
        }
        ServerLevel overworld = level.getServer().overworld();
        float rain = weather.rain < 0 ? overworld.getRainLevel(1) : weather.rain;
        float thunder = weather.thunder < 0 ? getThunderStrength(overworld) : weather.thunder;
        float oldRain = level.getRainLevel(1);
        float oldThunder = getThunderStrength(level);
        level.setRainLevel(rain);
        level.setThunderLevel(thunder);
        if (rain != oldRain || thunder != oldThunder && rain > 0) {
            boolean rainStartedOrStopped = (oldRain > 0.2f) != level.isRaining();
            for (ServerPlayer player : level.players()) {
                sendWeather(player, rain, thunder, rainStartedOrStopped);
            }
        }
        return true;
    }

    public static void syncPlayer(ServerPlayer player, ServerLevel level) {
        DimensionWeather weather = getOverride(level);
        if (!weather.equals(DEFAULT)) {
            ServerLevel overworld = level.getServer().overworld();
            sendWeather(player, weather.rain < 0 ? overworld.getRainLevel(1) : weather.rain,
                    weather.thunder < 0 ? getThunderStrength(overworld) : weather.thunder, true);
        }
    }

    private static float getThunderStrength(ServerLevel level) {
        float rain = level.getRainLevel(1);
        return rain == 0 ? 0 : level.getThunderLevel(1) / rain;
    }

    private static void sendWeather(ServerPlayer player, float rain, float thunder, boolean syncRainState) {
        if (syncRainState) {
            var type = rain > 0.2f ? ClientboundGameEventPacket.START_RAINING : ClientboundGameEventPacket.STOP_RAINING;
            player.connection.send(new ClientboundGameEventPacket(type, 0));
        }
        player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, rain));
        player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, thunder));
    }
}
