package mcjty.rftoolsdim.modules.dimensionbuilder.items;

import java.util.ArrayList;
import java.util.function.Consumer;
import net.minecraft.world.item.component.TooltipDisplay;
import mcjty.lib.varia.ComponentFactory;
import mcjty.lib.tooltips.ITooltipSettings;
import mcjty.lib.gui.ManualEntry;
import mcjty.rftoolsbase.tools.ManualHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

public class EmptyDimensionTab extends Item implements ITooltipSettings {

    public EmptyDimensionTab(Item.Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public void appendHoverText(@Nonnull ItemStack stack, @Nullable TooltipContext context, TooltipDisplay display, @Nonnull Consumer<Component> tooltipConsumer, @Nonnull TooltipFlag flagIn) {
        super.appendHoverText(stack, context, display, tooltipConsumer, flagIn);
        List<Component> list = new ArrayList<>();
        // @todo 1.16 better tooltips
        list.add(ComponentFactory.literal(ChatFormatting.YELLOW + "Put this empty dimension tab in a 'Dimension Enscriber'"));
        list.add(ComponentFactory.literal(ChatFormatting.YELLOW + "where you can construct a dimension using dimlets"));
        list.forEach(tooltipConsumer);
    }

    @Override
    public ManualEntry getManualEntry() {
        return ManualHelper.create("rftoolsdim:dimensions/dimension_tabs");
    }

}
