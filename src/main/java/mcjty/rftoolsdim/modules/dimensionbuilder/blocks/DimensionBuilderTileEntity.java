package mcjty.rftoolsdim.modules.dimensionbuilder.blocks;

import static mcjty.rftoolsdim.setup.Registration.standardBlockProperties;
import net.minecraft.core.RegistryAccess;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.component.DataComponentGetter;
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
import mcjty.rftoolsdim.dimension.descriptor.DimensionDescriptor;
import mcjty.rftoolsdim.dimension.tools.DynamicDimensionManager;
import mcjty.rftoolsdim.modules.dimensionbuilder.DimensionBuilderConfig;
import mcjty.rftoolsdim.modules.dimensionbuilder.DimensionBuilderModule;
import mcjty.rftoolsdim.modules.dimensionbuilder.items.RealizedDimensionTab;
import mcjty.rftoolsdim.modules.dimensionbuilder.data.RealizedTabData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.network.Connection;
import mcjty.lib.setup.Registration;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import mcjty.lib.varia.Lazy;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Random;
import java.util.function.Function;

import static mcjty.lib.api.container.DefaultContainerProvider.container;
import static mcjty.lib.builder.TooltipBuilder.*;
import static mcjty.lib.container.SlotDefinition.specific;

public class DimensionBuilderTileEntity extends TickingTileEntity {

    @GuiValue
    private int errorMode = 0;

    @GuiValue
    private String creationError = "";

    private ItemStack failedTab = ItemStack.EMPTY;
    private boolean creationPending;

    public static final int SLOT_DIMENSION_TAB = 0;

    public static final Lazy<ContainerFactory> CONTAINER_FACTORY = Lazy.of(() -> new ContainerFactory(1)
            .slot(specific(DimensionBuilderTileEntity::isRealizedTab).in().out(),
                    SLOT_DIMENSION_TAB, 28, 24)
            .playerSlots(10, 70));

    private final GenericItemHandler items = GenericItemHandler.create(this, CONTAINER_FACTORY)
            .itemValid((slot, stack) -> isRealizedTab(stack))
            .onUpdate((slot, stack) -> {
                if (stack.isEmpty()) {
                    failedTab = ItemStack.EMPTY;
                }
            })
            .build();
    @Cap(type = CapType.ITEMS_AUTOMATION)
    private static final Function<DimensionBuilderTileEntity, GenericItemHandler> ITEM_CAP = be -> be.items;

    private final GenericEnergyStorage energyStorage = new GenericEnergyStorage(this, true, DimensionBuilderConfig.BUILDER_MAXENERGY.get(), DimensionBuilderConfig.BUILDER_RECEIVEPERTICK.get());
    @Cap(type = CapType.ENERGY)
    private static final Function<DimensionBuilderTileEntity, GenericEnergyStorage> ENERGY_CAP = be -> be.energyStorage;

    @Cap(type = CapType.CONTAINER)
    private static final Function<DimensionBuilderTileEntity, MenuProvider> SCREEN_CAP = be -> new DefaultContainerProvider<GenericContainer>("Dimension Builder")
            .containerSupplier(container(DimensionBuilderModule.CONTAINER_DIMENSION_BUILDER, CONTAINER_FACTORY, be))
            .itemHandler(() -> be.items)
            .energyHandler(() -> be.energyStorage)
            .integerListener(Sync.integer(be::getBuildPercentage, v -> be.clientBuildPercentage = v))
            .setupSync(be);

    private final DefaultInfusable infusableHandler = new DefaultInfusable(DimensionBuilderTileEntity.this);
    @Cap(type = CapType.INFUSABLE)
    private static final Function<DimensionBuilderTileEntity, IInfusable> INFUSABLE_CAP = be -> be.infusableHandler;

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

    public static BaseBlock createBlock(BlockBehaviour.Properties properties) {
        return new BaseBlock(new BlockBuilder().properties(standardBlockProperties(properties))
                .tileEntitySupplier(DimensionBuilderTileEntity::new)
                .infusable()
                .manualEntry(ManualHelper.create("rftoolsbase:dimensions/dimension_builder"))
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
        this.saveClientDataToNBT(nbtTag, level.registryAccess());
        nbtTag.putInt("errorMode", errorMode);
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Nonnull
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        CompoundTag updateTag = super.getUpdateTag(provider);
        updateTag.putInt("errorMode", errorMode);
        return updateTag;
    }

    @Override
    public void onDataPacket(Connection connection, ValueInput input) {
        int oldstate = state;
        int oldError = errorMode;
        super.onDataPacket(connection, input);
        errorMode = (short) input.getIntOr("errorMode", OK);
        if (oldstate != state || oldError != this.errorMode) {
            getLevel().setBlocksDirty(worldPosition, getBlockState(), getBlockState());
        }
    }

    @Override
    public void tickServer() {
        RealizedTabData tab = hasTab();
        ItemStack stack = items.getStackInSlot(SLOT_DIMENSION_TAB);
        if (tab == null || tab.tickCost() == 0) {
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

        if (tab.dimension().isPresent()) {
            maintainDimensionTick(stack);
            setState(0);
        } else if (!creationPending && !ItemStack.matches(failedTab, stack)) {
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

    private int createDimensionTick(ItemStack stack, RealizedTabData tab) {
        String name = tab.name().orElse("");
        int ticksLeft = Math.max(1, tab.ticksLeft());
        String nameError = DimensionCreator.get().getNameError(level, worldPosition, name);
        if (nameError != null) {
            errorMode = ERROR_CREATION;
            creationError = nameError;
            return ticksLeft;
        }
        DimensionCreator.get().markReservedName(level, worldPosition, name);

        float infused = infusableHandler.getInfusedFactor();
        int createCost = (int) (tab.rfCreateCost() * (2.0f - infused) / 2.0f);
        if (energyStorage.getEnergyStored() < createCost) {
            return ticksLeft;
        }
        ticksLeft = Math.max(0, ticksLeft - (random.nextFloat() < infused ? 2 : 1));
        if (ticksLeft > 0) {
            energyStorage.consumeEnergy(createCost);
            stack.set(DimensionBuilderModule.ITEM_REALIZED_TAB_DATA.get(), tab.withTicksLeft(ticksLeft));
            items.setStackInSlot(SLOT_DIMENSION_TAB, stack);
            setChanged();
            return ticksLeft;
        }

        var world = (ServerLevel) level;
        var pendingTab = stack.copy();
        creationPending = true;
        DynamicDimensionManager.runAfterLevelTicks(world.getServer(),
                () -> finishCreation(world, name, pendingTab, tab, createCost));
        return 1;
    }

    private void finishCreation(ServerLevel world, String name, ItemStack stack, RealizedTabData tab, int createCost) {
        var creator = DimensionCreator.get();
        try {
            if (isRemoved() || world.getServer().getLevel(world.dimension()) != world
                    || !ItemStack.matches(stack, items.getStackInSlot(SLOT_DIMENSION_TAB))
                    || !isMachineEnabled() || energyStorage.getEnergyStored() < createCost) {
                return;
            }
            energyStorage.consumeEnergy(createCost);

            var descriptor = new DimensionDescriptor();
            ServerLevel dimension;
            try {
                descriptor.read(tab.descriptor());
                long seed = random.nextLong();
                var randomized = descriptor.createRandomizedDescriptor(new Random(seed));
                dimension = creator.createWorld(world, name, seed, descriptor, randomized, getOwnerUUID(), true);
            } catch (RuntimeException failure) {
                errorMode = ERROR_CREATION;
                String message = failure.getMessage();
                creationError = message == null ? "Dimension creation failed. See the server log." : message;
                RFToolsDim.setup.getLogger().error("Could not create dimension {}", name, failure);
                stack.set(DimensionBuilderModule.ITEM_REALIZED_TAB_DATA.get(), tab.withTicksLeft(1));
                items.setStackInSlot(SLOT_DIMENSION_TAB, stack);
                failedTab = stack.copy();
                setChanged();
                return;
            }

            DimensionData data = PersistantDimensionManager.get(world).getData(dimension.dimension().identifier());
            int maintainCost = creator.getCompiledDescriptor(dimension).getActualPowerCost();
            stack.set(DimensionBuilderModule.ITEM_REALIZED_TAB_DATA.get(), tab.withDimension(data.getId()).withTicksLeft(0).withRfMaintainCost(maintainCost));
            RealizedDimensionTab.setDimensionInstance(stack, data);
            items.setStackInSlot(SLOT_DIMENSION_TAB, stack);
            setState(0);
            setChanged();
        } finally {
            creationPending = false;
            creator.releaseReservedName(world, worldPosition, name);
        }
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
    public void loadClientDataFromNBT(CompoundTag tag, HolderLookup.Provider provider) {
        items.load(tag, "items", provider);
    }

    @Override
    public void saveClientDataToNBT(CompoundTag tag, HolderLookup.Provider provider) {
        items.save(tag, "items", provider);
    }

    public RealizedTabData hasTab() {
        ItemStack itemStack = items.getStackInSlot(SLOT_DIMENSION_TAB);
        if (itemStack.isEmpty()) {
            return null;
        }

        return itemStack.get(DimensionBuilderModule.ITEM_REALIZED_TAB_DATA.get());
    }

    public int getBuildPercentage() {
        if (level.isClientSide()) {
            return clientBuildPercentage;
        } else {
            RealizedTabData tab = hasTab();
            if (tab != null) {
                int ticksLeft = tab.ticksLeft();
                int tickCost = tab.tickCost();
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

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        CompoundTag tag = new CompoundTag();
        HolderLookup.Provider provider = level == null ? RegistryAccess.EMPTY : level.registryAccess();
        energyStorage.save(tag, "energy", provider);
        items.save(tag, "items", provider);
        infusableHandler.save(tag, "infusable");
        output.store(MapCodec.assumeMapUnsafe(CompoundTag.CODEC), tag);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        CompoundTag tag = input.read(MapCodec.assumeMapUnsafe(CompoundTag.CODEC)).orElseGet(CompoundTag::new);
        HolderLookup.Provider provider = input.lookup();
        energyStorage.load(tag, "energy", provider);
        items.load(tag, "items", provider);
        infusableHandler.load(tag, "infusable");
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter input) {
        super.applyImplicitComponents(input);
        energyStorage.applyImplicitComponents(input.get(mcjty.lib.setup.Registration.ITEM_ENERGY.get()));
        items.applyImplicitComponents(input.get(mcjty.lib.setup.Registration.ITEM_INVENTORY.get()));
        infusableHandler.applyImplicitComponents(input.get(mcjty.lib.setup.Registration.ITEM_INFUSABLE.get()));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        energyStorage.collectImplicitComponents(builder);
        items.collectImplicitComponents(builder);
        infusableHandler.collectImplicitComponents(builder);
    }
}
