package mcjty.rftoolsdim.modules.workbench.client;

import mcjty.lib.container.GenericContainer;
import mcjty.lib.gui.GenericGuiContainer;
import mcjty.lib.gui.Window;
import mcjty.lib.gui.widgets.Panel;
import mcjty.rftoolsdim.RFToolsDim;
import mcjty.rftoolsdim.modules.workbench.WorkbenchModule;
import mcjty.rftoolsdim.modules.workbench.blocks.KnowledgeHolderTileEntity;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

import javax.annotation.Nonnull;

import static mcjty.lib.gui.widgets.Widgets.positional;

public class GuiHolder extends GenericGuiContainer<KnowledgeHolderTileEntity, GenericContainer> {

    public static final int WIDTH = 256;
    public static final int HEIGHT = 240;

    private static final Identifier iconLocation = Identifier.fromNamespaceAndPath(RFToolsDim.MODID, "textures/gui/knowledgeholder.png");

    public GuiHolder(GenericContainer container, Inventory inventory, Component title) {
        super(container, inventory, title, WorkbenchModule.HOLDER.block().get().getManualEntry());

        setWindowDimensions(WIDTH, HEIGHT);
    }

    @Override
    public void init() {
        super.init();

        Panel toplevel = positional().background(iconLocation);
        toplevel.bounds(leftPos, topPos, imageWidth, imageHeight);

        window = new Window(this, toplevel);
    }

    @Override
    protected void renderBg(@Nonnull GuiGraphicsExtractor graphics, float partialTicks, int x, int y) {
        drawWindow(graphics, partialTicks, x, y);
    }
}
