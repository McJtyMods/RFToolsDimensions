package mcjty.rftoolsdim.dimension.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;

import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

public record SkyboxRenderer(Identifier sides, Identifier topAndBottom) {

    public void renderSky(RenderPass pass) {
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
        draw(pass, buffer.buildOrThrow(), topAndBottom);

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
        draw(pass, buffer.buildOrThrow(), sides);
        }
    }

    private static void draw(RenderPass pass, MeshData mesh, Identifier textureId) {
        var minecraft = Minecraft.getInstance();
        var texture = minecraft.getTextureManager().getTexture(textureId);
        var transforms = RenderSystem.getDynamicUniforms().writeTransform(
                RenderSystem.getModelViewMatrixCopy());
        int indices = mesh.drawState().indexCount();
        var indexBuffer = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        try (mesh; var vertices = RenderSystem.getDevice().createBuffer(() -> "Dimlet sky", GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.END_SKY));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.setUniform("Sampler0", texture.getTextureView(), texture.getSampler());
            pass.setVertexBuffer(0, vertices.slice());
            pass.setIndexBuffer(indexBuffer.getBuffer(indices), indexBuffer.type());
            pass.drawIndexed(indices, 1, 0, 0, 0);
        }
    }
}
