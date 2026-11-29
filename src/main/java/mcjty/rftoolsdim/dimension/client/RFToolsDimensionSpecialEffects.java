package mcjty.rftoolsdim.dimension.client;

import mcjty.rftoolsdim.RFToolsDim;
import mcjty.rftoolsdim.dimension.additional.SkyDimletType;
import mcjty.rftoolsdim.dimension.data.ClientDimensionData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.resources.Identifier;

public final class RFToolsDimensionSpecialEffects {

    private static final SkyboxRenderer INFERNAL = textures("redlines", "redlines");
    private static final SkyboxRenderer STARS = textures("stars1", "stars1a");
    private static final SkyboxRenderer NEBULA = textures("stars3", "stars3a");

    private RFToolsDimensionSpecialEffects() {
    }

    public static long skyMask(ClientLevel level) {
        return level == null ? 0 : ClientDimensionData.get().getClientData(level.dimension().identifier()).skyDimletTypes();
    }

    public static long skyMask() {
        return skyMask(Minecraft.getInstance().level);
    }

    public static SkyboxRenderer skybox(long mask) {
        if (SkyDimletType.INFERNAL.match(mask)) {
            return INFERNAL;
        }
        if (SkyDimletType.STARS.match(mask)) {
            return STARS;
        }
        return SkyDimletType.NEBULA.match(mask) ? NEBULA : null;
    }

    public static void applyFog(FogData fog, long mask) {
        boolean thick = SkyDimletType.THICKREDFOG.match(mask) || SkyDimletType.THICKBLACKFOG.match(mask)
                || SkyDimletType.THICKWHITEFOG.match(mask);
        if (SkyDimletType.REDFOG.match(mask) || SkyDimletType.THICKREDFOG.match(mask)) {
            fog.color.set(1, 0, 0, 1);
        } else if (SkyDimletType.BLACKFOG.match(mask) || SkyDimletType.THICKBLACKFOG.match(mask)) {
            fog.color.set(0, 0, 0, 1);
        } else if (SkyDimletType.WHITEFOG.match(mask) || SkyDimletType.THICKWHITEFOG.match(mask)) {
            fog.color.set(1, 1, 1, 1);
        }
        if (thick) {
            fog.environmentalStart = Math.min(fog.environmentalStart, 2);
            fog.environmentalEnd = Math.min(fog.environmentalEnd, 32);
        }
    }

    private static SkyboxRenderer textures(String sides, String caps) {
        return new SkyboxRenderer(Identifier.fromNamespaceAndPath(RFToolsDim.MODID, "textures/sky/" + sides + ".png"),
                Identifier.fromNamespaceAndPath(RFToolsDim.MODID, "textures/sky/" + caps + ".png"));
    }
}
