package mcjty.rftoolsdim.dimension.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

public record SkyboxRenderer(ResourceLocation sides, ResourceLocation topAndBottom) {

    public void renderSky(Matrix4f pose) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        float v = 100.0f;

        RenderSystem.setShaderTexture(0, topAndBottom);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buffer.vertex(pose, -v, v, -v).uv(0, 0).endVertex();
        buffer.vertex(pose, v,  v, -v).uv(1, 0).endVertex();
        buffer.vertex(pose, v,  v, v).uv(1, 1).endVertex();
        buffer.vertex(pose, -v, v, v).uv(0, 1).endVertex();
        buffer.vertex(pose, -v, -v, v).uv(0, 0).endVertex();
        buffer.vertex(pose, v,  -v, v).uv(1, 0).endVertex();
        buffer.vertex(pose, v,  -v, -v).uv(1, 1).endVertex();
        buffer.vertex(pose, -v, -v, -v).uv(0, 1).endVertex();
        BufferUploader.drawWithShader(buffer.end());

        RenderSystem.setShaderTexture(0, sides);
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buffer.vertex(pose, -v, -v, -v).uv(0, 0).endVertex();
        buffer.vertex(pose, v,  -v, -v).uv(1, 0).endVertex();
        buffer.vertex(pose, v,   v, -v).uv(1, 1).endVertex();
        buffer.vertex(pose, -v,  v, -v).uv(0, 1).endVertex();
        buffer.vertex(pose, -v,  v, v).uv(1, 1).endVertex();
        buffer.vertex(pose, v,   v, v).uv(0, 1).endVertex();
        buffer.vertex(pose, v,  -v, v).uv(0, 0).endVertex();
        buffer.vertex(pose, -v, -v, v).uv(1, 0).endVertex();
        buffer.vertex(pose, v, v,  -v).uv(1, 1).endVertex();
        buffer.vertex(pose, v, -v, -v).uv(1, 0).endVertex();
        buffer.vertex(pose, v, -v,  v).uv(0, 0).endVertex();
        buffer.vertex(pose, v, v,   v).uv(0, 1).endVertex();
        buffer.vertex(pose, -v, v,   v).uv(1, 1).endVertex();
        buffer.vertex(pose, -v, -v,  v).uv(1, 0).endVertex();
        buffer.vertex(pose, -v, -v, -v).uv(0, 0).endVertex();
        buffer.vertex(pose, -v, v,  -v).uv(0, 1).endVertex();
        BufferUploader.drawWithShader(buffer.end());
    }
}
