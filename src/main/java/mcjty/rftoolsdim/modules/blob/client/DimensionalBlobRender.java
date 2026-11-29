package mcjty.rftoolsdim.modules.blob.client;


import com.mojang.blaze3d.vertex.PoseStack;
import mcjty.rftoolsdim.RFToolsDim;
import mcjty.rftoolsdim.modules.blob.entities.DimensionalBlobEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import mcjty.rftoolsdim.modules.dimlets.data.DimletRarity;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import javax.annotation.Nonnull;

public class DimensionalBlobRender extends LivingEntityRenderer<DimensionalBlobEntity, DimensionalBlobRender.State, DimensionalBlobModel> {

    private static final Identifier TEXTURE_COMMON = Identifier.fromNamespaceAndPath(RFToolsDim.MODID, "textures/entity/dimensional_blob_common.png");
    private static final Identifier TEXTURE_RARE = Identifier.fromNamespaceAndPath(RFToolsDim.MODID, "textures/entity/dimensional_blob_rare.png");
    private static final Identifier TEXTURE_LEGENDARY = Identifier.fromNamespaceAndPath(RFToolsDim.MODID, "textures/entity/dimensional_blob_legendary.png");

    public DimensionalBlobRender(EntityRendererProvider.Context context) {
        super(context, new DimensionalBlobModel(context.getModelSet().bakeLayer(DimensionalBlobModel.BLOB_LAYER)), 0.8f);
    }

    public static class State extends LivingEntityRenderState {
        DimletRarity rarity;
        float blobScale;
        float squish;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(DimensionalBlobEntity entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.rarity = entity.getRarity();
        state.blobScale = entity.getBlobScale();
        state.squish = Mth.lerp(partialTick, entity.prevSquishFactor, entity.squishFactor);
    }

    /**
     * Returns the location of an entity's texture. Doesn't seem to be called unless you call Render.bindEntityTexture.
     */
    @Override
    @Nonnull
    public Identifier getTextureLocation(State state) {
        return switch (state.rarity) {
            case COMMON -> TEXTURE_COMMON;
            case UNCOMMON -> TEXTURE_COMMON;  // Cannot happen
            case RARE -> TEXTURE_RARE;
            case LEGENDARY -> TEXTURE_LEGENDARY;
        };
    }


    @Override
    protected boolean shouldShowName(DimensionalBlobEntity entity, double distance) {
        return entity.hasCustomName() && super.shouldShowName(entity, distance);
    }

    @Override
    protected void scale(State state, PoseStack matrixStackIn) {
        matrixStackIn.scale(0.999F, 0.999F, 0.999F);
        matrixStackIn.translate(0.0D, 0.301F, 0.0D);
        float f1 = 2.0f * state.blobScale;
        float f2 = state.squish / (f1 * 0.5F + 1.0F);
        float f3 = 1.0F / (f2 + 1.0F);
        matrixStackIn.scale(f3 * f1, 1.0F / f3 * f1, f3 * f1);
    }
}
