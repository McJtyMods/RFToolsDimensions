package mcjty.rftoolsdim.dimension.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.blaze3d.buffers.GpuBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

public record SkyboxRenderer(Identifier sides, Identifier topAndBottom) {

    public void renderSky() {
        Matrix4f pose = new Matrix4f();
        float v = 100.0f;

        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        buffer.addVertex(pose, -v, v, -v).setUv(0, 0).setColor(-1);
        buffer.addVertex(pose, v,  v, -v).setUv(1, 0).setColor(-1);
        buffer.addVertex(pose, v,  v, v).setUv(1, 1).setColor(-1);
        buffer.addVertex(pose, -v, v, v).setUv(0, 1).setColor(-1);
        buffer.addVertex(pose, -v, -v, v).setUv(0, 0).setColor(-1);
        buffer.addVertex(pose, v,  -v, v).setUv(1, 0).setColor(-1);
        buffer.addVertex(pose, v,  -v, -v).setUv(1, 1).setColor(-1);
        buffer.addVertex(pose, -v, -v, -v).setUv(0, 1).setColor(-1);
        draw(buffer.buildOrThrow(), topAndBottom);

        buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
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

    private static void draw(MeshData mesh, Identifier textureId) {
        var minecraft = Minecraft.getInstance();
        var target = minecraft.getMainRenderTarget();
        var texture = minecraft.getTextureManager().getTexture(textureId);
        var transforms = RenderSystem.getDynamicUniforms().writeTransform(
                RenderSystem.getModelViewMatrix(), new Vector4f(1), new Vector3f(), new Matrix4f());
        int indices = mesh.drawState().indexCount();
        var indexBuffer = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        try (mesh; var vertices = RenderSystem.getDevice().createBuffer(() -> "Dimlet sky", GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
             var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                     () -> "Dimlet sky", target.getColorTextureView(), OptionalInt.empty(),
                     target.getDepthTextureView(), OptionalDouble.empty())) {
            pass.setPipeline(RenderPipelines.END_SKY);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.bindTexture("Sampler0", texture.getTextureView(), texture.getSampler());
            pass.setVertexBuffer(0, vertices);
            pass.setIndexBuffer(indexBuffer.getBuffer(indices), indexBuffer.type());
            pass.drawIndexed(0, 0, indices, 1);
        }
    }
}
