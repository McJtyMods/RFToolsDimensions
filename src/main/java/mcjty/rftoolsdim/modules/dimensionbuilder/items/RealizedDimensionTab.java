package mcjty.rftoolsdim.modules.dimensionbuilder.items;

import java.util.ArrayList;
import net.minecraft.core.UUIDUtil;
import java.util.function.Consumer;
import net.minecraft.world.item.component.TooltipDisplay;
import mcjty.lib.varia.ComponentFactory;
import mcjty.lib.varia.LevelTools;
import mcjty.lib.varia.Logging;
import mcjty.lib.varia.SafeClientTools;
import mcjty.rftoolsdim.dimension.data.ClientDimensionData;
import mcjty.rftoolsdim.dimension.data.DimensionData;
import mcjty.rftoolsdim.dimension.data.DimensionSettings;
import mcjty.rftoolsdim.dimension.data.PersistantDimensionManager;
import mcjty.rftoolsdim.dimension.descriptor.CompiledDescriptor;
import mcjty.rftoolsdim.dimension.descriptor.CompiledFeature;
import mcjty.rftoolsdim.dimension.descriptor.DescriptorError;
import mcjty.rftoolsdim.dimension.descriptor.DimensionDescriptor;
import mcjty.rftoolsdim.dimension.terraintypes.RFToolsChunkGenerator;
import mcjty.rftoolsdim.modules.dimensionbuilder.DimensionBuilderModule;
import mcjty.rftoolsdim.modules.dimensionbuilder.data.RealizedTabData;
import mcjty.lib.tooltips.ITooltipSettings;
import mcjty.lib.gui.ManualEntry;
import mcjty.rftoolsbase.tools.ManualHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;
import java.util.Objects;

public class RealizedDimensionTab extends Item implements ITooltipSettings {

    private static final String INSTANCE = "rftoolsdim_instance";

    @Nullable
    public static DimensionData getBoundDimension(Level world, ItemStack stack) {
        RealizedTabData tab = stack.getOrDefault(DimensionBuilderModule.ITEM_REALIZED_TAB_DATA, RealizedTabData.DEFAULT);
        var id = tab.dimension().orElse(null);
        var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        var data = id == null ? null : PersistantDimensionManager.get(world).getData(id);
        var instance = tag.read(INSTANCE, UUIDUtil.CODEC).orElse(null);
        return data != null && Objects.equals(data.getInstanceId(), instance) ? data : null;
    }

    public static void setDimensionInstance(ItemStack stack, @Nullable DimensionData data) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> writeInstance(tag, data));
    }

    private static void writeInstance(CompoundTag tag, @Nullable DimensionData data) {
        if (data != null && data.getInstanceId() != null) {
            tag.store(INSTANCE, UUIDUtil.CODEC, data.getInstanceId());
        } else {
            tag.remove(INSTANCE);
        }
    }

    public RealizedDimensionTab(Item.Properties properties) {
        super(properties.stacksTo(1));
    }

    @Nonnull
    @Override
    public InteractionResult use(Level world, Player player, @Nonnull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if ((!world.isClientSide()) && player.isShiftKeyDown()) {
            RealizedTabData tab = stack.getOrDefault(DimensionBuilderModule.ITEM_REALIZED_TAB_DATA, RealizedTabData.DEFAULT);
            Logging.message(player, tab.descriptor());
            if (tab.dimension().isPresent()) {
                Identifier dimension =  tab.dimension().get();
                DimensionData data = getBoundDimension(world, stack);
                if (data != null) {
                    player.sendSystemMessage(ComponentFactory.literal(ChatFormatting.BLUE + "Energy: " + ChatFormatting.WHITE + data.getEnergy()));
                    DimensionDescriptor descriptor = data.getDescriptor();
                    descriptor.dump(player);
                    player.sendSystemMessage(ComponentFactory.literal("-----------------------------"));
                    DimensionDescriptor randomized = data.getRandomizedDescriptor();
                    randomized.dump(player);
                } else {
                    Logging.warn(player, "This dimension tab is no longer linked to a dimension.");
                    return InteractionResult.SUCCESS;
                }

                ResourceKey<Level> id = LevelTools.getId(dimension);
                ServerLevel serverWorld = ServerLifecycleHooks.getCurrentServer().getLevel(id);
                ChunkGenerator generator = serverWorld == null ? null : serverWorld.getChunkSource().getGenerator();
                if (generator instanceof RFToolsChunkGenerator) {
                    DimensionSettings settings = ((RFToolsChunkGenerator) generator).getDimensionSettings();
                    player.sendSystemMessage(ComponentFactory.literal(ChatFormatting.BLUE + "Seed: " + ChatFormatting.WHITE + settings.getSeed()));
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(@Nonnull ItemStack stack, @Nullable TooltipContext context, TooltipDisplay display, @Nonnull Consumer<Component> tooltipConsumer, @Nonnull TooltipFlag flagIn) {
        super.appendHoverText(stack, context, display, tooltipConsumer, flagIn);
        List<Component> list = new ArrayList<>();
        // @todo 1.16 tooltip system
        RealizedTabData tab = stack.get(DimensionBuilderModule.ITEM_REALIZED_TAB_DATA);
        if (tab != null) {
            Identifier dimension = tab.dimension().orElse(null);
            if (dimension != null) {
                list.add(ComponentFactory.literal("Name: " + dimension.getPath()).withStyle(ChatFormatting.BLUE));
            } else if (tab.name().isPresent()) {
                String name = tab.name().get();
                list.add(ComponentFactory.literal("Name: " + name).withStyle(ChatFormatting.BLUE));
            }

            if (SafeClientTools.isSneaking()) {
                String descriptionString = tab.descriptor();
                String randomizedString = tab.randomized();
                constructDescriptionHelp(list, descriptionString, randomizedString);
            } else {
                list.add(ComponentFactory.literal(ChatFormatting.GREEN + "    <Press Shift>"));
            }

            int ticksLeft = tab.ticksLeft();
            if (ticksLeft == 0) {
                long power = ClientDimensionData.get().getPower(dimension);
                long max = ClientDimensionData.get().getMaxPower(dimension);
                list.add(ComponentFactory.literal("Dimension ready!").withStyle(ChatFormatting.BLUE));
                int maintainCost = tab.rfMaintainCost();
                list.add(ComponentFactory.literal(ChatFormatting.YELLOW + "    Maintenance cost: " + maintainCost + " RF/tick"));
                list.add(ComponentFactory.literal(ChatFormatting.YELLOW + "    Current power: " + power + " (" + max +")"));
            } else {
                int createCost = tab.rfCreateCost();
                int maintainCost = tab.rfMaintainCost();
                int tickCost = tab.tickCost();
                int percentage = 0;
                if (tickCost != 0) {
                    percentage = (tickCost - ticksLeft) * 100 / tickCost;
                }
                list.add(ComponentFactory.literal(ChatFormatting.BLUE + "Dimension progress: " + percentage + "%"));
                list.add(ComponentFactory.literal(ChatFormatting.YELLOW + "    Creation cost: " + createCost + " RF/tick"));
                list.add(ComponentFactory.literal(ChatFormatting.YELLOW + "    Maintenance cost: " + maintainCost + " RF/tick"));
                list.add(ComponentFactory.literal(ChatFormatting.YELLOW + "    Tick cost: " + tickCost + " ticks"));
            }
        }
        list.forEach(tooltipConsumer);
    }

    private void constructDescriptionHelp(List<Component> list, String descriptionString, String randomizedString) {
        DimensionDescriptor descriptor = new DimensionDescriptor();
        descriptor.read(descriptionString);
        DimensionDescriptor randomizedDescriptor = new DimensionDescriptor();
        if (!randomizedString.isEmpty()) {
            randomizedDescriptor.read(randomizedString);
        }
        CompiledDescriptor compiledDescriptor = new CompiledDescriptor();
        try {
            compiledDescriptor.compile(descriptor, randomizedDescriptor);
            if (compiledDescriptor.getTerrainType() != null) {
                list.add(ComponentFactory.literal(ChatFormatting.GREEN + "    Terrain: " + ChatFormatting.WHITE + compiledDescriptor.getTerrainType().getName()));
            }
            if (compiledDescriptor.getBiomeControllerType() != null) {
                list.add(ComponentFactory.literal(ChatFormatting.GREEN + "    Biome Controller: " + ChatFormatting.WHITE + compiledDescriptor.getBiomeControllerType().getName()));
            }
            if (compiledDescriptor.getTimeType() != null) {
                list.add(ComponentFactory.literal(ChatFormatting.GREEN + "    Time: " + ChatFormatting.WHITE + compiledDescriptor.getTimeType().getName()));
            }
            for (var control : compiledDescriptor.getFeatureControls()) {
                list.add(ComponentFactory.literal(ChatFormatting.GREEN + "    Feature: " + ChatFormatting.WHITE + control.getName().replace('_', ' ')));
            }
            for (CompiledFeature feature : compiledDescriptor.getFeatures()) {
                list.add(ComponentFactory.literal(ChatFormatting.GREEN + "    Feature: " + ChatFormatting.WHITE + feature.getFeatureType().getName()));
            }
        } catch (DescriptorError error) {
            list.add(ComponentFactory.literal(ChatFormatting.RED + "Parse error: " + error.getMessage()));
        }
    }

    @Override
    public ManualEntry getManualEntry() {
        return ManualHelper.create("rftoolsdim:dimensions/dimension_tabs");
    }

}
