package mcjty.rftoolsdim.dimension.client;

import mcjty.rftoolsdim.dimension.data.ClientDimensionData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;

public class OverlayRenderer {

    public static void render(RenderGuiOverlayEvent.Post event) {
        var level = Minecraft.getInstance().level;
        if (level == null || event.getOverlay() != VanillaGuiOverlay.SLEEP_FADE.type()) {
            return;
        }
        var data = ClientDimensionData.get().getClientData(level.dimension().location());
        if (data.power() < 0 || data.max() <= 0) {
            return;
        }
        float fraction = (float) data.power() / data.max();
        if (fraction < 0.1f) {
            var graphics = event.getGuiGraphics();
            int alpha = Math.round((0.1f - fraction) * 9 * 255);
            graphics.fill(RenderType.guiOverlay(), 0, 0, graphics.guiWidth(), graphics.guiHeight(), alpha << 24 | 0x330000);
        }
    }
}
