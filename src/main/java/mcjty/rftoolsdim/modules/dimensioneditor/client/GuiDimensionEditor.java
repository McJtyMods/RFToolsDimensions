package mcjty.rftoolsdim.modules.dimensioneditor.client;

import mcjty.lib.container.GenericContainer;
import mcjty.lib.gui.GenericGuiContainer;
import mcjty.lib.gui.Window;
import mcjty.lib.gui.widgets.EnergyBar;
import mcjty.lib.gui.widgets.ImageLabel;
import mcjty.lib.gui.widgets.Label;
import mcjty.lib.gui.widgets.Panel;
import mcjty.rftoolsdim.RFToolsDim;
import mcjty.rftoolsdim.modules.dimensioneditor.DimensionEditorModule;
import mcjty.rftoolsdim.modules.dimensioneditor.blocks.DimensionEditorTileEntity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Items;

import javax.annotation.Nonnull;

import static mcjty.lib.gui.widgets.Widgets.*;

public class GuiDimensionEditor extends GenericGuiContainer<DimensionEditorTileEntity, GenericContainer> {
    public static final int WIDTH = 180;
    public static final int HEIGHT = 152;

    private EnergyBar energyBar;
    private ImageLabel arrow;
    private Label percentage;
    private Label status;

    private static final ResourceLocation iconLocation = ResourceLocation.fromNamespaceAndPath(RFToolsDim.MODID, "textures/gui/dimensioneditor.png");
    private static final ResourceLocation iconGuiElements = ResourceLocation.fromNamespaceAndPath(RFToolsDim.MODID, "textures/gui/guielements.png");

    public GuiDimensionEditor(GenericContainer container, Inventory inventory, Component title) {
        super(container, inventory, title, DimensionEditorModule.DIMENSION_EDITOR.block().get().getManualEntry());

        imageWidth = WIDTH;
        imageHeight = HEIGHT;
    }

    @Override
    public void init() {
        super.init();

        energyBar = new EnergyBar().vertical().hint(10, 7, 8, 54).showText(false);

        arrow = new ImageLabel().image(iconGuiElements, 192, 0).hint(90, 26, 16, 16);

        status = label(30, 53, 150, 16, "").color(0xff0000);
        status.visible(false);

        percentage = label(80, 43, 40, 16, "0%");

        Panel toplevel = positional().background(iconLocation).children(energyBar, arrow, percentage, status);
        toplevel.bounds(leftPos, topPos, imageWidth, imageHeight);

        window = new Window(this, toplevel);
    }

    @Override
    protected void renderBg(@Nonnull GuiGraphics graphics, float partialTicks, int x, int y) {
        DimensionEditorTileEntity te = getBE();
        int pct = te != null ? te.getEditPercentage() : 0;
        if (pct > 0) {
            arrow.image(iconGuiElements, 144, 0);
        } else {
            arrow.image(iconGuiElements, 192, 0);
        }
        percentage.text(pct + "%");

        String error = te == null ? "" : te.getEditError();
        Slot slot = menu.getSlot(DimensionEditorTileEntity.SLOT_INJECTINPUT);
        percentage.visible(error.isEmpty());
        boolean retiring = slot.getItem().is(Items.TNT) && pct > 0;
        status.text(error.isEmpty() ? "Destroying dimension!" : "Edit blocked (hover)");
        status.tooltips();
        if (!error.isEmpty()) {
            status.tooltips(error);
        }
        status.visible(retiring || !error.isEmpty());

        drawWindow(graphics, partialTicks, x, y);
        updateEnergyBar(energyBar);
    }
}
