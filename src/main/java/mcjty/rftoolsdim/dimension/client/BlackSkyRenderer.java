package mcjty.rftoolsdim.dimension.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.GameRenderer;

public class BlackSkyRenderer {

    public void renderSky() {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        float size = 400.0f;
        buffer.addVertex(-size, -size, -100).setColor(0, 0, 0, 255);
        buffer.addVertex(size, -size, -100).setColor(0, 0, 0, 255);
        buffer.addVertex(size, size, -100).setColor(0, 0, 0, 255);
        buffer.addVertex(-size, size, -100).setColor(0, 0, 0, 255);

        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }
}
