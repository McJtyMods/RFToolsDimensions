package mcjty.rftoolsdim.dimension.client;

import com.mojang.blaze3d.systems.RenderSystem;
import mcjty.rftoolsdim.RFToolsDim;
import mcjty.rftoolsdim.dimension.additional.SkyDimletType;
import mcjty.rftoolsdim.dimension.data.ClientDimensionData;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.material.FogType;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nonnull;

public class RFToolsDimensionSpecialEffects extends DimensionSpecialEffects {

    private final BlackSkyRenderer blackSky = new BlackSkyRenderer();
    private final SkyboxRenderer infernalSky = new SkyboxRenderer(ResourceLocation.fromNamespaceAndPath(RFToolsDim.MODID, "textures/sky/redlines.png"),
            ResourceLocation.fromNamespaceAndPath(RFToolsDim.MODID, "textures/sky/redlines.png"));
    private final SkyboxRenderer starsSky = new SkyboxRenderer(
            ResourceLocation.fromNamespaceAndPath(RFToolsDim.MODID, "textures/sky/stars1.png"),
            ResourceLocation.fromNamespaceAndPath(RFToolsDim.MODID, "textures/sky/stars1a.png"));
    private final SkyboxRenderer nebulaSky = new SkyboxRenderer(
            ResourceLocation.fromNamespaceAndPath(RFToolsDim.MODID, "textures/sky/stars3.png"),
            ResourceLocation.fromNamespaceAndPath(RFToolsDim.MODID, "textures/sky/stars3a.png"));

    private static final Vec3 RED_FOG = new Vec3(1, 0, 0);
    private static final Vec3 BLACK_FOG = new Vec3(0, 0, 0);
    private static final Vec3 WHITE_FOG = new Vec3(1, 1, 1);

    public RFToolsDimensionSpecialEffects() {
        super(192.0f, true, SkyType.NORMAL, false, false);
    }

    @Override
    public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f modelViewMatrix, Camera camera, Matrix4f projectionMatrix, boolean isFoggy, Runnable setupFog) {
        long skyMask = ClientDimensionData.get().getClientData(level.dimension().location()).skyDimletTypes();
        boolean black = SkyDimletType.BLACK.match(skyMask);
        boolean infernal = SkyDimletType.INFERNAL.match(skyMask);
        boolean stars = SkyDimletType.STARS.match(skyMask);
        boolean nebula = SkyDimletType.NEBULA.match(skyMask);
        if (!black && !infernal && !stars && !nebula) {
            return false;
        }
        FogType fluid = camera.getFluidInCamera();
        if (isFoggy || fluid == FogType.LAVA || fluid == FogType.POWDER_SNOW
                || camera.getEntity() instanceof LivingEntity living && (living.hasEffect(MobEffects.BLINDNESS)
                || living.hasEffect(MobEffects.DARKNESS))) {
            return false;
        }

        setupFog.run();
        var previousShader = RenderSystem.getShader();
        float[] previousColor = RenderSystem.getShaderColor().clone();
        int previousTexture = RenderSystem.getShaderTexture(0);
        boolean depthWrite = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        RenderSystem.depthMask(false);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        try {
            if (black) {
                blackSky.renderSky();
            } else if (infernal) {
                infernalSky.renderSky(modelViewMatrix);
            } else {
                (stars ? starsSky : nebulaSky).renderSky(modelViewMatrix);
            }
        } finally {
            RenderSystem.setShader(() -> previousShader);
            RenderSystem.setShaderColor(previousColor[0], previousColor[1], previousColor[2], previousColor[3]);
            RenderSystem.setShaderTexture(0, previousTexture);
            RenderSystem.depthMask(depthWrite);
        }
        return true;
    }

    @Override
    @Nonnull
    public SkyType skyType() {
        long skyMask = getSkyMask();
        if (SkyDimletType.END.match(skyMask)) {
            return SkyType.END;
        }
        return SkyType.NORMAL;
    }

    @Override
    public float getCloudHeight() {
        long skyMask = getSkyMask();
        if (SkyDimletType.NOCLOUDS.match(skyMask)) {
            return Float.NaN;
        } else {
            return super.getCloudHeight();
        }
    }

    private long getSkyMask() {
        var level = Minecraft.getInstance().level;
        return level == null ? 0L : ClientDimensionData.get().getClientData(level.dimension().location()).skyDimletTypes();
    }

    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 vec, float bright) {
        long skyMask = getSkyMask();
        if (SkyDimletType.REDFOG.match(skyMask) || SkyDimletType.THICKREDFOG.match(skyMask)) {
            return RED_FOG;
        } else if (SkyDimletType.BLACKFOG.match(skyMask) || SkyDimletType.THICKBLACKFOG.match(skyMask)) {
            return BLACK_FOG;
        } else if (SkyDimletType.WHITEFOG.match(skyMask) || SkyDimletType.THICKWHITEFOG.match(skyMask)) {
            return WHITE_FOG;
        } else {
            return vec.multiply(bright * 0.94F + 0.06F, bright * 0.94F + 0.06F, bright * 0.91F + 0.09F);
        }
    }

    @Override
    public boolean isFoggyAt(int x, int z) {
        long skyMask = getSkyMask();
        return SkyDimletType.THICKREDFOG.match(skyMask) || SkyDimletType.THICKBLACKFOG.match(skyMask) || SkyDimletType.THICKWHITEFOG.match(skyMask);
    }
}
