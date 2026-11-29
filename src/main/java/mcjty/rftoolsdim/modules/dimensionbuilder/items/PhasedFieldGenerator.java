package mcjty.rftoolsdim.modules.dimensionbuilder.items;

import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import java.util.ArrayList;
import java.util.function.Consumer;
import net.minecraft.world.item.component.TooltipDisplay;
import mcjty.lib.builder.TooltipBuilder;
import mcjty.lib.tooltips.ITooltipSettings;
import mcjty.lib.varia.IEnergyItem;
import mcjty.lib.varia.Tools;
import mcjty.rftoolsdim.dimension.DimensionConfig;
import mcjty.rftoolsdim.dimension.power.PowerHandler;
import mcjty.rftoolsdim.modules.dimensionbuilder.DimensionBuilderConfig;
import mcjty.rftoolsdim.modules.dimensionbuilder.DimensionBuilderModule;
import mcjty.rftoolsdim.modules.dimensionbuilder.data.PhasedFieldGeneratorData;
import mcjty.lib.gui.ManualEntry;
import mcjty.rftoolsbase.tools.ManualHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.common.util.Lazy;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

import static mcjty.lib.builder.TooltipBuilder.*;

public class PhasedFieldGenerator extends Item implements IEnergyItem, ITooltipSettings {

    private final Lazy<TooltipBuilder> tooltipBuilder = Lazy.of(() -> new TooltipBuilder()
            .info(key("message.rftoolsdim.shiftmessage"))
            .infoShift(header(), gold(),
                    TooltipBuilder.parameter("power", this::getEnergyString)));

    private String getEnergyString(ItemStack stack) {
        return Long.toString(PhasedFieldGeneratorData.getEnergy(stack));
    }

    public PhasedFieldGenerator(Item.Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        if (oldStack.isEmpty() != newStack.isEmpty()) {
            return true;
        }
        return oldStack.getItem() != newStack.getItem();
    }

    @Override
    public void appendHoverText(@Nonnull ItemStack stack, @Nullable TooltipContext context, TooltipDisplay display, @Nonnull Consumer<Component> tooltipConsumer, @Nonnull TooltipFlag flagIn) {
        super.appendHoverText(stack, context, display, tooltipConsumer, flagIn);
        List<Component> list = new ArrayList<>();
        tooltipBuilder.get().makeTooltip(Tools.getId(this), stack, list, flagIn);
        list.forEach(tooltipConsumer);
    }

    @Override
    public long receiveEnergyL(ItemStack container, long maxReceive, boolean simulate) {
        long energy = PhasedFieldGeneratorData.getEnergy(container);
        long energyReceived = Math.min(getMaxEnergyStoredL(container) - energy, Math.min(DimensionBuilderConfig.PHASEDFIELD_RECEIVEPERTICK.get(), maxReceive));

        if (!simulate) {
            energy += energyReceived;
            PhasedFieldGeneratorData.setEnergy(container, energy);
        }
        return energyReceived;
    }

    @Override
    public long extractEnergyL(ItemStack container, long maxExtract, boolean simulate) {
        long energy = PhasedFieldGeneratorData.getEnergy(container);
        long energyExtracted = Math.min(energy, Math.min(DimensionBuilderConfig.PHASEDFIELD_CONSUMEPERTICK.get() * PowerHandler.MAXTICKS, maxExtract));

        if (!simulate) {
            energy -= energyExtracted;
            PhasedFieldGeneratorData.setEnergy(container, energy);
        }
        return energyExtracted;
    }

    @Override
    public long getEnergyStoredL(ItemStack container) {
        return PhasedFieldGeneratorData.getEnergy(container);
    }

    @Override
    public long getMaxEnergyStoredL(ItemStack container) {
        return DimensionBuilderConfig.PHASEDFIELD_MAXENERGY.get();
    }

    public static boolean checkValidPhasedFieldGenerator(Player player, boolean consume, int tickCost) {
        Inventory inventory = player.getInventory();
        for (int i = 0 ; i < Inventory.getSelectionSize() ; i++) {
            ItemStack slot = inventory.getItem(i);
            if (!slot.isEmpty() && slot.getItem() == DimensionBuilderModule.PHASED_FIELD_GENERATOR.get()) {
                PhasedFieldGenerator pfg = (PhasedFieldGenerator) slot.getItem();
                int energyStored = pfg.getEnergyStored(slot);
                int toConsume;
                if (DimensionConfig.ENABLE_DYNAMIC_PHASECOST.get()) {
                    toConsume = (int) (PowerHandler.MAXTICKS * tickCost * DimensionConfig.DYNAMIC_PHASECOST_AMOUNT.get());
                } else {
                    toConsume = (int) (PowerHandler.MAXTICKS * DimensionBuilderConfig.PHASEDFIELD_CONSUMEPERTICK.get());
                }
                if (energyStored >= toConsume) {
                    if (consume) {
                        pfg.extractEnergy(slot, toConsume, false);
                    }
                    return true;
                }
            }
        }
        return false;
    }

    public EnergyHandler createEnergyStorage(ItemAccess access) {
        return new EnergyHandler() {

            @Override
            public long getAmountAsLong() {
                ItemResource resource = access.getResource();
                return resource.is(PhasedFieldGenerator.this)
                        ? access.getAmount() * getEnergyStoredL(resource.toStack()) : 0;
            }

            @Override
            public long getCapacityAsLong() {
                return access.getResource().is(PhasedFieldGenerator.this)
                        ? (long) access.getAmount() * DimensionBuilderConfig.PHASEDFIELD_MAXENERGY.get() : 0;
            }

            @Override
            public int insert(int amount, TransactionContext transaction) {
                TransferPreconditions.checkNonNegative(amount);
                ItemResource resource = access.getResource();
                int count = access.getAmount();
                if (count == 0 || !resource.is(PhasedFieldGenerator.this)) {
                    return 0;
                }
                ItemStack container = resource.toStack();
                int inserted = (int) receiveEnergyL(container, amount / count, false);
                if (inserted <= 0) {
                    return 0;
                }
                return inserted * access.exchange(ItemResource.of(container), count, transaction);
            }

            @Override
            public int extract(int amount, TransactionContext transaction) {
                TransferPreconditions.checkNonNegative(amount);
                return 0;
            }
        };
    }

    @Override
    public ManualEntry getManualEntry() {
        return ManualHelper.create("rftoolsdim:dimensions/phased_field_generator");
    }

}
