package mcjty.rftoolsdim.modules.dimensionbuilder.items;

import mcjty.lib.gui.ManualEntry;
import mcjty.lib.tooltips.ITooltipSettings;
import mcjty.lib.varia.ComponentFactory;
import mcjty.lib.varia.LevelTools;
import mcjty.lib.varia.Logging;
import mcjty.lib.varia.SafeClientTools;
import mcjty.rftoolsbase.tools.ManualHelper;
import mcjty.rftoolsdim.dimension.data.ClientDimensionData;
import mcjty.rftoolsdim.dimension.data.DimensionData;
import mcjty.rftoolsdim.dimension.data.DimensionSettings;
import mcjty.rftoolsdim.dimension.data.PersistantDimensionManager;
import mcjty.rftoolsdim.dimension.descriptor.CompiledDescriptor;
import mcjty.rftoolsdim.dimension.descriptor.CompiledFeature;
import mcjty.rftoolsdim.dimension.descriptor.DescriptorError;
import mcjty.rftoolsdim.dimension.descriptor.DimensionDescriptor;
import mcjty.rftoolsdim.dimension.terraintypes.RFToolsChunkGenerator;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraftforge.server.ServerLifecycleHooks;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;
import java.util.Objects;

public class RealizedDimensionTab extends Item implements ITooltipSettings {

    private static final String INSTANCE = "rftoolsdim_instance";

    @Nullable
    public static DimensionData getBoundDimension(Level world, ItemStack stack) {
        var tag = stack.getTag();
        if (tag == null) {
            return null;
        }
        var id = tag.contains("dimension") ? ResourceLocation.tryParse(tag.getString("dimension")) : null;
        var data = id == null ? null : PersistantDimensionManager.get(world).getData(id);
        var instance = tag.hasUUID(INSTANCE) ? tag.getUUID(INSTANCE) : null;
        return data != null && Objects.equals(data.getInstanceId(), instance) ? data : null;
    }

    public static void setDimensionInstance(ItemStack stack, @Nullable DimensionData data) {
        writeInstance(stack.getOrCreateTag(), data);
    }

    private static void writeInstance(CompoundTag tag, @Nullable DimensionData data) {
        if (data != null && data.getInstanceId() != null) {
            tag.putUUID(INSTANCE, data.getInstanceId());
        } else {
            tag.remove(INSTANCE);
        }
    }

    public RealizedDimensionTab() {
        super(new Item.Properties().stacksTo(1));
    }

    @Nonnull
    @Override
    public InteractionResultHolder<ItemStack> use(Level world, Player player, @Nonnull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if ((!world.isClientSide) && player.isShiftKeyDown()) {
            CompoundTag tagCompound = stack.getTag();
            if (tagCompound == null) {
                return InteractionResultHolder.success(stack);
            }
            Logging.message(player, tagCompound.getString("descriptor"));
            if (tagCompound.contains("dimension")) {
                String dimension = tagCompound.getString("dimension");
                DimensionData data = getBoundDimension(world, stack);
                if (data != null) {
                    player.displayClientMessage(ComponentFactory.literal(ChatFormatting.BLUE + "Energy: " + ChatFormatting.WHITE + data.getEnergy()), false);
                    DimensionDescriptor descriptor = data.getDescriptor();
                    descriptor.dump(player);
                    player.displayClientMessage(ComponentFactory.literal("-----------------------------"), false);
                    DimensionDescriptor randomized = data.getRandomizedDescriptor();
                    randomized.dump(player);
                } else {
                    Logging.warn(player, "This dimension tab is no longer linked to a dimension.");
                    return InteractionResultHolder.success(stack);
                }

                ResourceKey<Level> id = LevelTools.getId(dimension);
                ServerLevel serverWorld = ServerLifecycleHooks.getCurrentServer().getLevel(id);
                ChunkGenerator generator = serverWorld == null ? null : serverWorld.getChunkSource().getGenerator();
                if (generator instanceof RFToolsChunkGenerator) {
                    DimensionSettings settings = ((RFToolsChunkGenerator) generator).getDimensionSettings();
                    player.displayClientMessage(ComponentFactory.literal(ChatFormatting.BLUE + "Seed: " + ChatFormatting.WHITE + settings.getSeed()), false);
                }
            }
        }
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(@Nonnull ItemStack stack, @Nullable Level worldIn, @Nonnull List<Component> list, @Nonnull TooltipFlag flagIn) {
        super.appendHoverText(stack, worldIn, list, flagIn);
        // @todo 1.16 tooltip system
        CompoundTag tagCompound = stack.getTag();
        if (tagCompound != null) {
            ResourceLocation dimension = tagCompound.contains("dimension") ? new ResourceLocation(tagCompound.getString("dimension")) : null;
            if (dimension != null) {
                list.add(ComponentFactory.literal("Name: " + dimension.getPath()).withStyle(ChatFormatting.BLUE));
            } else if (tagCompound.contains("name")) {
                String name = tagCompound.getString("name");
                list.add(ComponentFactory.literal("Name: " + name).withStyle(ChatFormatting.BLUE));
            }

            if (SafeClientTools.isSneaking()) {
                String descriptionString = tagCompound.getString("descriptor");
                String randomizedString = tagCompound.getString("randomized");
                constructDescriptionHelp(list, descriptionString, randomizedString);
            } else {
                list.add(ComponentFactory.literal(ChatFormatting.GREEN + "    <Press Shift>"));
            }

            int ticksLeft = tagCompound.getInt("ticksLeft");
            if (ticksLeft == 0) {
                long power = ClientDimensionData.get().getPower(dimension);
                long max = ClientDimensionData.get().getMaxPower(dimension);
                list.add(ComponentFactory.literal("Dimension ready!").withStyle(ChatFormatting.BLUE));
                int maintainCost = tagCompound.getInt("rfMaintainCost");
                list.add(ComponentFactory.literal(ChatFormatting.YELLOW + "    Maintenance cost: " + maintainCost + " RF/tick"));
                list.add(ComponentFactory.literal(ChatFormatting.YELLOW + "    Current power: " + power + " (" + max +")"));
            } else {
                int createCost = tagCompound.getInt("rfCreateCost");
                int maintainCost = tagCompound.getInt("rfMaintainCost");
                int tickCost = tagCompound.getInt("tickCost");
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
