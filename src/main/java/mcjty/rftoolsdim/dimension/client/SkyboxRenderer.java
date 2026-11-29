package mcjty.rftoolsdim.dimension.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.PrimitiveTopology;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;

import java.util.OptionalDouble;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

public record SkyboxRenderer(Identifier sides, Identifier topAndBottom) {

    public void renderSky() {
        Matrix4f pose = new Matrix4f();
        float v = 100.0f;

        try (ByteBufferBuilder topBuffer = new ByteBufferBuilder(8 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize());
             ByteBufferBuilder sideBuffer = new ByteBufferBuilder(16 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
        BufferBuilder buffer = new BufferBuilder(topBuffer, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        buffer.addVertex(pose, -v, v, -v).setUv(0, 0).setColor(-1);
        buffer.addVertex(pose, v,  v, -v).setUv(1, 0).setColor(-1);
        buffer.addVertex(pose, v,  v, v).setUv(1, 1).setColor(-1);
        buffer.addVertex(pose, -v, v, v).setUv(0, 1).setColor(-1);
        buffer.addVertex(pose, -v, -v, v).setUv(0, 0).setColor(-1);
        buffer.addVertex(pose, v,  -v, v).setUv(1, 0).setColor(-1);
        buffer.addVertex(pose, v,  -v, -v).setUv(1, 1).setColor(-1);
        buffer.addVertex(pose, -v, -v, -v).setUv(0, 1).setColor(-1);
        draw(buffer.buildOrThrow(), topAndBottom);

        buffer = new BufferBuilder(sideBuffer, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        buffer.addVertex(pose, -v, -v, -v).setUv(0, 0).setColor(-1);
        buffer.addVertex(pose, v,  -v, -v).setUv(1, 0).setColor(-1);
        buffer.addVertex(pose, v,   v, -v).setUv(1, 1).setColor(-1);
        buffer.addVertex(pose, -v,  v, -v).setUv(0, 1).setColor(-1);
        buffer.addVertex(pose, -v,  v, v).setUv(1, 1).setColor(-1);
        buffer.addVertex(pose, v,   v, v).setUv(0, 1).setColor(-1);
        buffer.addVertex(pose, v,  -v, v).setUv(0, 0).setColor(-1);
        buffer.addVertex(pose, -v, -v, v).setUv(1, 0).setColor(-1);
        buffer.addVertex(pose, v, v,  -v).setUv(1, 1).setColor(-1);
        buffer.addVertex(pose, v, -v, -v).setUv(1, 0).setColor(-1);
        buffer.addVertex(pose, v, -v,  v).setUv(0, 0).setColor(-1);
        buffer.addVertex(pose, v, v,   v).setUv(0, 1).setColor(-1);
        buffer.addVertex(pose, -v, v,   v).setUv(1, 1).setColor(-1);
        buffer.addVertex(pose, -v, -v,  v).setUv(1, 0).setColor(-1);
        buffer.addVertex(pose, -v, -v, -v).setUv(0, 0).setColor(-1);
        buffer.addVertex(pose, -v, v,  -v).setUv(0, 1).setColor(-1);
        draw(buffer.buildOrThrow(), sides);
        }
    }

    private static void draw(MeshData mesh, Identifier textureId) {
        var minecraft = Minecraft.getInstance();
        var target = minecraft.gameRenderer.mainRenderTarget();
        var texture = minecraft.getTextureManager().getTexture(textureId);
        var transforms = RenderSystem.getDynamicUniforms().writeTransform(
                RenderSystem.getModelViewMatrixCopy());
        int indices = mesh.drawState().indexCount();
        var indexBuffer = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        try (mesh; var vertices = RenderSystem.getDevice().createBuffer(() -> "Dimlet sky", GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
             var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                     () -> "Dimlet sky", target.getColorTextureView(), Optional.empty(),
                     target.getDepthTextureView(), OptionalDouble.empty())) {
            pass.setPipeline(RenderPipelines.END_SKY);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.bindTexture("Sampler0", texture.getTextureView(), texture.getSampler());
            pass.setVertexBuffer(0, vertices.slice());
            pass.setIndexBuffer(indexBuffer.getBuffer(indices), indexBuffer.type());
            pass.drawIndexed(indices, 1, 0, 0, 0);
        }
    }
}
