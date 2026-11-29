package mcjty.rftoolsdim.modules.dimensionbuilder.blocks;

import mcjty.lib.api.container.DefaultContainerProvider;
import mcjty.lib.api.infusable.DefaultInfusable;
import mcjty.lib.api.infusable.IInfusable;
import mcjty.lib.bindings.GuiValue;
import mcjty.lib.blocks.BaseBlock;
import mcjty.lib.blocks.RotationType;
import mcjty.lib.builder.BlockBuilder;
import mcjty.lib.container.ContainerFactory;
import mcjty.lib.container.GenericContainer;
import mcjty.lib.container.GenericItemHandler;
import mcjty.lib.tileentity.Cap;
import mcjty.lib.tileentity.CapType;
import mcjty.lib.tileentity.GenericEnergyStorage;
import mcjty.lib.tileentity.TickingTileEntity;
import mcjty.lib.varia.Sync;
import mcjty.rftoolsbase.tools.ManualHelper;
import mcjty.rftoolsdim.RFToolsDim;
import mcjty.rftoolsdim.dimension.data.DimensionCreator;
import mcjty.rftoolsdim.dimension.data.DimensionData;
import mcjty.rftoolsdim.dimension.data.PersistantDimensionManager;
import mcjty.rftoolsdim.dimension.descriptor.CompiledDescriptor;
import mcjty.rftoolsdim.dimension.descriptor.DimensionDescriptor;
import mcjty.rftoolsdim.dimension.power.PowerHandler;
import mcjty.rftoolsdim.modules.dimensionbuilder.DimensionBuilderConfig;
import mcjty.rftoolsdim.modules.dimensionbuilder.DimensionBuilderModule;
import mcjty.rftoolsdim.modules.dimensionbuilder.items.RealizedDimensionTab;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.util.Lazy;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Random;

import static mcjty.lib.api.container.DefaultContainerProvider.container;
import static mcjty.lib.builder.TooltipBuilder.*;
import static mcjty.lib.container.SlotDefinition.specific;

public class DimensionBuilderTileEntity extends TickingTileEntity {

    @GuiValue
    private int errorMode = 0;

    @GuiValue
    private String creationError = "";

    private ItemStack failedTab = ItemStack.EMPTY;

    public static final int SLOT_DIMENSION_TAB = 0;

    public static final Lazy<ContainerFactory> CONTAINER_FACTORY = Lazy.of(() -> new ContainerFactory(1)
            .slot(specific(DimensionBuilderTileEntity::isRealizedTab).in().out(),
                    SLOT_DIMENSION_TAB, 28, 24)
            .playerSlots(10, 70));

    @Cap(type = CapType.ITEMS_AUTOMATION)
    private final GenericItemHandler items = GenericItemHandler.create(this, CONTAINER_FACTORY)
            .itemValid((slot, stack) -> isRealizedTab(stack))
            .onUpdate((slot, stack) -> {
                if (stack.isEmpty()) {
                    failedTab = ItemStack.EMPTY;
                }
            })
            .build();

    @Cap(type = CapType.ENERGY)
    private final GenericEnergyStorage energyStorage = new GenericEnergyStorage(this, true, DimensionBuilderConfig.BUILDER_MAXENERGY.get(), DimensionBuilderConfig.BUILDER_RECEIVEPERTICK.get());

    @Cap(type = CapType.CONTAINER)
    private final Lazy<MenuProvider> screenHandler = Lazy.of(() -> new DefaultContainerProvider<GenericContainer>("Dimension Builder")
            .containerSupplier(container(DimensionBuilderModule.CONTAINER_DIMENSION_BUILDER, CONTAINER_FACTORY,this))
            .itemHandler(() -> items)
            .energyHandler(() -> energyStorage)
            .integerListener(Sync.integer(this::getBuildPercentage, v -> clientBuildPercentage = v))
            .setupSync(this));

    @Cap(type = CapType.INFUSABLE)
    private final IInfusable infusableHandler = new DefaultInfusable(DimensionBuilderTileEntity.this);

    // For usage in the gui
    private int clientBuildPercentage = 0;

    private int state = 0;          // For front state

    public static final short OK = 0;
    public static final short ERROR_NOOWNER = -1;
    public static final short ERROR_TOOMANYDIMENSIONS = -2;
    public static final short ERROR_COLLISION = -3;
    public static final short ERROR_CREATION = -4;


    public DimensionBuilderTileEntity(BlockPos pos, BlockState state) {
        super(DimensionBuilderModule.TYPE_DIMENSION_BUILDER.get(), pos, state);
    }

    public static BaseBlock createBlock() {
        return new BaseBlock(new BlockBuilder()
                .tileEntitySupplier(DimensionBuilderTileEntity::new)
                .infusable()
                .manualEntry(ManualHelper.create("rftoolsdim:dimensions/dimension_builder"))
                .info(key("message.rftoolsdim.shiftmessage"))
                .infoShift(header(), gold())) {
            @Override
            public RotationType getRotationType() {
                return RotationType.ROTATION;
            }
        };
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        CompoundTag nbtTag = new CompoundTag();
        this.saveClientDataToNBT(nbtTag);
        nbtTag.putInt("errorMode", errorMode);
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Nonnull
    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag updateTag = super.getUpdateTag();
        updateTag.putInt("errorMode", errorMode);
        return updateTag;
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet) {
        int oldstate = state;
        int oldError = errorMode;
        super.onDataPacket(net, packet);
        errorMode = (short) packet.getTag().getInt("errorMode");
        if (oldstate != state || oldError != this.errorMode) {
            getLevel().setBlocksDirty(worldPosition, getBlockState(), getBlockState());
        }
    }

    @Override
    public void tickServer() {
        CompoundTag tab = hasTab();
        ItemStack stack = items.getStackInSlot(SLOT_DIMENSION_TAB);
        if (tab == null) {
            failedTab = ItemStack.EMPTY;
            errorMode = OK;
            creationError = "";
            setState(-1);
            return;
        }

        if (!isMachineEnabled()) {
            setState(-1);
            return;
        }

        if (tab.contains("dimension")) {
            maintainDimensionTick(stack);
            setState(0);
        } else if (failedTab != stack) {
            errorMode = OK;
            creationError = "";
            setState(createDimensionTick(stack, tab));
        }
    }

    private void maintainDimensionTick(ItemStack stack) {
        DimensionData data = RealizedDimensionTab.getBoundDimension(level, stack);
        if (data == null || DimensionCreator.get().getCompiledDescriptor(level, data.getId()) == null) {
            errorMode = ERROR_CREATION;
            creationError = "This dimension tab is stale. Extract its dimlets in the Enscriber.";
            return;
        }
        errorMode = OK;
        creationError = "";
        long energy = data.getEnergy();
        long rf = Math.min(energyStorage.getEnergy(), data.getMaxEnergy(level) - energy);
        energyStorage.consumeEnergy(rf);
        data.setEnergy(level, energy + rf);
        PersistantDimensionManager.get(level).save();
    }

    private static final Random random = new Random();

    private int createDimensionTick(ItemStack stack, CompoundTag tab) {
        String name = tab.getString("name");
        int ticksLeft = Math.max(1, tab.getInt("ticksLeft"));
        String nameError = DimensionCreator.get().getNameError(level, worldPosition, name);
        if (nameError != null) {
            errorMode = ERROR_CREATION;
            creationError = nameError;
            return ticksLeft;
        }
        DimensionCreator.get().markReservedName(level, worldPosition, name);

        float infused = infusableHandler.getInfusedFactor();
        int createCost = (int) (tab.getInt("rfCreateCost") * (2.0f - infused) / 2.0f);
        if (energyStorage.getEnergyStored() < createCost) {
            return ticksLeft;
        }
        energyStorage.consumeEnergy(createCost);
        ticksLeft = Math.max(0, ticksLeft - (random.nextFloat() < infused ? 2 : 1));
        if (ticksLeft > 0) {
            tab.putInt("ticksLeft", ticksLeft);
            setChanged();
            return ticksLeft;
        }

        var descriptor = new DimensionDescriptor();
        ServerLevel dimension;
        try {
            descriptor.read(tab.getString("descriptor"));
            long seed = random.nextLong();
            var randomized = descriptor.createRandomizedDescriptor(new Random(seed));
            dimension = DimensionCreator.get().createWorld(level, name, seed, descriptor, randomized, getOwnerUUID(), true);
        } catch (RuntimeException failure) {
            failedTab = stack;
            errorMode = ERROR_CREATION;
            String message = failure.getMessage();
            creationError = message == null ? "Dimension creation failed. See the server log." : message;
            RFToolsDim.setup.getLogger().error("Could not create dimension {}", name, failure);
            DimensionCreator.get().releaseReservedName(level, worldPosition, name);
            ticksLeft = 1;
            tab.putInt("ticksLeft", ticksLeft);
            setChanged();
            return ticksLeft;
        }

        DimensionData data = PersistantDimensionManager.get(level).getData(dimension.dimension().location());
        int maintainCost = DimensionCreator.get().getCompiledDescriptor(dimension).getActualPowerCost();
        tab.putString("dimension", data.getId().toString());
        tab.putInt("ticksLeft", 0);
        tab.putInt("rfMaintainCost", maintainCost);
        RealizedDimensionTab.setDimensionInstance(stack, data);
        setChanged();
        return 0;
    }

    public OperationType getState() {
        return OperationType.values()[state];
    }

    private void setState(int ticksLeft) {
        int oldstate = state;
        if (ticksLeft == 0) {
            state = 0;
        } else if (ticksLeft == -1) {
            state = 1;
        } else if (((ticksLeft >> 2) & 1) == 0) {
            state = 2;
        } else {
            state = 3;
        }
        if (oldstate != state) {
            setChanged();
        }
    }

    @Override
    public void loadClientDataFromNBT(CompoundTag tagCompound) {
        loadItemHandlerCap(tagCompound);
    }

    @Override
    public void saveClientDataToNBT(CompoundTag tagCompound) {
        saveItemHandlerCap(tagCompound);
    }

    public CompoundTag hasTab() {
        ItemStack itemStack = items.getStackInSlot(SLOT_DIMENSION_TAB);
        if (itemStack.isEmpty()) {
            return null;
        }

        return itemStack.getTag();
    }

    public int getBuildPercentage() {
        if (level.isClientSide) {
            return clientBuildPercentage;
        } else {
            CompoundTag tag = hasTab();
            if (tag != null) {
                int ticksLeft = tag.getInt("ticksLeft");
                int tickCost = tag.getInt("tickCost");
                if (tickCost == 0) {
                    return 0;
                }
                return (tickCost - ticksLeft) * 100 / tickCost;
            } else {
                return 0;
            }
        }
    }

    public int getErrorMode() {
        return errorMode;
    }

    public String getCreationError() {
        return creationError;
    }

    public static boolean isRealizedTab(ItemStack stack) {
        return stack.getItem() == DimensionBuilderModule.REALIZED_DIMENSION_TAB.get();
    }

    @Override
    protected boolean needsRedstoneMode() {
        return true;
    }

    public enum OperationType implements StringRepresentable {
        CHARGING("charging"),
        EMPTY("empty"),
        BUILDING1("building1"),
        BUILDING2("building2");

        private final String name;

        OperationType(String name) {
            this.name = name;
        }


        @Override
        @Nonnull
        public String getSerializedName() {
            return name;
        }
    }

}
