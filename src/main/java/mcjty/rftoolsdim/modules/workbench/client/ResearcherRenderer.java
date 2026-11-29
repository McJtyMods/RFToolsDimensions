package mcjty.rftoolsdim.modules.workbench.client;

import com.mojang.blaze3d.vertex.PoseStack;
import mcjty.lib.client.CustomRenderTypes;
import mcjty.lib.client.RenderHelper;
import mcjty.rftoolsdim.RFToolsDim;
import mcjty.rftoolsdim.modules.dimensionbuilder.client.DimensionBuilderRenderer;
import mcjty.rftoolsdim.modules.workbench.WorkbenchModule;
import mcjty.rftoolsdim.modules.workbench.blocks.ResearcherTileEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public class ResearcherRenderer implements BlockEntityRenderer<ResearcherTileEntity, ResearcherRenderer.State> {

    public static final Identifier LIGHT = Identifier.fromNamespaceAndPath(RFToolsDim.MODID, "block/light");

    public ResearcherRenderer(BlockEntityRendererProvider.Context context) {
    }

    public static class State extends BlockEntityRenderState {
        ItemStack stack;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ResearcherTileEntity block, State state, float partialTick, Vec3 camera, CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(block, state, partialTick, camera, overlay);
        state.stack = block.getResearchStack().copy();
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.stack.isEmpty()) {
            pose.pushPose();
            pose.translate(.5f, 1.05f, .5f);
            pose.scale(.5f, .5f, .5f);
            RenderHelper.rotateYP(pose, System.currentTimeMillis() / 45 % 360);
            RenderHelper.renderStaticFixed(pose, collector, state.stack, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            pose.popPose();
            DimensionBuilderRenderer.renderBillboard(pose, collector, camera, LIGHT, CustomRenderTypes.TRANSLUCENT_ADD, 1.05f, .35f, 0x80ffffff);
        }
    }

    public static void register() {
        BlockEntityRenderers.register(WorkbenchModule.TYPE_RESEARCHER.get(), ResearcherRenderer::new);
    }
}
