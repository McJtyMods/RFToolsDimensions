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
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buffer.addVertex(pose, -v, v, -v).setUv(0, 0);
        buffer.addVertex(pose, v,  v, -v).setUv(1, 0);
        buffer.addVertex(pose, v,  v, v).setUv(1, 1);
        buffer.addVertex(pose, -v, v, v).setUv(0, 1);
        buffer.addVertex(pose, -v, -v, v).setUv(0, 0);
        buffer.addVertex(pose, v,  -v, v).setUv(1, 0);
        buffer.addVertex(pose, v,  -v, -v).setUv(1, 1);
        buffer.addVertex(pose, -v, -v, -v).setUv(0, 1);
        BufferUploader.drawWithShader(buffer.buildOrThrow());

        RenderSystem.setShaderTexture(0, sides);
        buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buffer.addVertex(pose, -v, -v, -v).setUv(0, 0);
        buffer.addVertex(pose, v,  -v, -v).setUv(1, 0);
        buffer.addVertex(pose, v,   v, -v).setUv(1, 1);
        buffer.addVertex(pose, -v,  v, -v).setUv(0, 1);
        buffer.addVertex(pose, -v,  v, v).setUv(1, 1);
        buffer.addVertex(pose, v,   v, v).setUv(0, 1);
        buffer.addVertex(pose, v,  -v, v).setUv(0, 0);
        buffer.addVertex(pose, -v, -v, v).setUv(1, 0);
        buffer.addVertex(pose, v, v,  -v).setUv(1, 1);
        buffer.addVertex(pose, v, -v, -v).setUv(1, 0);
        buffer.addVertex(pose, v, -v,  v).setUv(0, 0);
        buffer.addVertex(pose, v, v,   v).setUv(0, 1);
        buffer.addVertex(pose, -v, v,   v).setUv(1, 1);
        buffer.addVertex(pose, -v, -v,  v).setUv(1, 0);
        buffer.addVertex(pose, -v, -v, -v).setUv(0, 0);
        buffer.addVertex(pose, -v, v,  -v).setUv(0, 1);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }
}
