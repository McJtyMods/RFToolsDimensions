package mcjty.rftoolsdim.modules.dimensionbuilder.client;

import com.mojang.blaze3d.vertex.PoseStack;
import mcjty.lib.client.AbstractDynamicBakedModel;
import mcjty.rftoolsdim.RFToolsDim;
import mcjty.rftoolsdim.modules.dimensionbuilder.DimensionBuilderModule;
import mcjty.rftoolsdim.modules.dimensionbuilder.blocks.DimensionBuilderTileEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

public class DimensionBuilderRenderer implements BlockEntityRenderer<DimensionBuilderTileEntity, DimensionBuilderRenderer.State> {

    public static final Identifier STAGES = Identifier.fromNamespaceAndPath(RFToolsDim.MODID, "block/dimensionstages");

    public DimensionBuilderRenderer(BlockEntityRendererProvider.Context context) {
    }

    public static class State extends BlockEntityRenderState {
        boolean hasTab;
        int color;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(DimensionBuilderTileEntity block, State state, float partialTick, Vec3 camera, CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(block, state, partialTick, camera, overlay);
        state.hasTab = block.hasTab() != null;
        state.color = block.getErrorMode() == 0 ? 0x80ffffff : 0x80ff0000;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.hasTab) {
            renderBillboard(pose, collector, camera, STAGES, RenderTypes.translucentMovingBlock(), 1.6f, .4f, state.color);
        }
    }

    public static void renderBillboard(PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera,
                                       Identifier texture, RenderType renderType, float height, float radius, int color) {
        var sprite = AbstractDynamicBakedModel.getTexture(texture);
        pose.pushPose();
        pose.translate(0.5f, height, 0.5f);
        pose.mulPose(camera.orientation);
        collector.submitCustomGeometry(pose, renderType, (captured, vertices) -> {
            vertices.addVertex(captured, -radius, -radius, 0).setUv(sprite.getU0(), sprite.getV1()).setColor(color).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(0, 0, 1);
            vertices.addVertex(captured, radius, -radius, 0).setUv(sprite.getU1(), sprite.getV1()).setColor(color).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(0, 0, 1);
            vertices.addVertex(captured, radius, radius, 0).setUv(sprite.getU1(), sprite.getV0()).setColor(color).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(0, 0, 1);
            vertices.addVertex(captured, -radius, radius, 0).setUv(sprite.getU0(), sprite.getV0()).setColor(color).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(0, 0, 1);
        });
        pose.popPose();
    }

    public static void register() {
        BlockEntityRenderers.register(DimensionBuilderModule.TYPE_DIMENSION_BUILDER.get(), DimensionBuilderRenderer::new);
    }
}
