package mcjty.rftoolsdim.modules.dimensioneditor.blocks;

import static mcjty.rftoolsdim.setup.Registration.standardBlockProperties;
import net.minecraft.core.RegistryAccess;
import com.mojang.serialization.MapCodec;
import static mcjty.lib.setup.Registration.ITEM_INVENTORY;
import static mcjty.lib.setup.Registration.ITEM_INFUSABLE;
import static mcjty.lib.setup.Registration.ITEM_ENERGY;
import net.minecraft.core.component.DataComponentGetter;
import mcjty.lib.api.container.DefaultContainerProvider;
import mcjty.lib.api.infusable.DefaultInfusable;
import mcjty.lib.api.infusable.IInfusable;
import mcjty.lib.api.power.ItemEnergy;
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
import mcjty.lib.varia.Broadcaster;
import mcjty.lib.varia.LevelTools;
import mcjty.lib.varia.Tools;
import mcjty.rftoolsbase.tools.ManualHelper;
import mcjty.rftoolsdim.compat.RFToolsUtilityCompat;
import mcjty.rftoolsdim.dimension.additional.SkyDimletType;
import mcjty.rftoolsdim.dimension.data.DimensionCreator;
import mcjty.rftoolsdim.dimension.data.DimensionData;
import mcjty.rftoolsdim.dimension.terraintypes.AttributeType;
import mcjty.rftoolsdim.dimension.tools.DynamicDimensionManager;
import mcjty.rftoolsdim.modules.dimensionbuilder.DimensionBuilderModule;
import mcjty.rftoolsdim.modules.dimensionbuilder.blocks.DimensionBuilderTileEntity;
import mcjty.rftoolsdim.modules.dimensionbuilder.items.RealizedDimensionTab;
import mcjty.rftoolsdim.modules.dimensionbuilder.data.RealizedTabData;
import mcjty.rftoolsdim.modules.dimensioneditor.DimensionEditorConfig;
import mcjty.rftoolsdim.modules.dimensioneditor.DimensionEditorModule;
import mcjty.rftoolsdim.modules.dimlets.data.DimletDictionary;
import mcjty.rftoolsdim.modules.dimlets.data.DimletKey;
import mcjty.rftoolsdim.modules.dimlets.data.DimletSettings;
import mcjty.rftoolsdim.modules.dimlets.data.DimletTools;
import mcjty.rftoolsdim.modules.dimlets.items.DimletItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.levelgen.Heightmap;
import mcjty.lib.varia.Lazy;

import javax.annotation.Nonnull;
import java.util.UUID;
import java.util.function.Function;

import static mcjty.lib.api.container.DefaultContainerProvider.container;
import static mcjty.lib.builder.TooltipBuilder.*;
import static mcjty.lib.container.SlotDefinition.specific;

public class DimensionEditorTileEntity extends TickingTileEntity {

    public static final EnumProperty<DimensionBuilderTileEntity.OperationType> OPERATIONTYPE = EnumProperty.create("operationtype", DimensionBuilderTileEntity.OperationType.class);

    public static final int SLOT_INJECTINPUT = 0;
    public static final int SLOT_DIMENSIONTARGET = 1;

    public static final Lazy<ContainerFactory> CONTAINER_FACTORY = Lazy.of(() -> new ContainerFactory(2)
            .slot(specific(DimensionEditorTileEntity::isValidInput).in().out(), SLOT_INJECTINPUT, 64, 24)
            .slot(specific(DimensionBuilderTileEntity::isRealizedTab).in().out(), SLOT_DIMENSIONTARGET, 118, 24)
            .playerSlots(10, 70));

    private final GenericItemHandler items = GenericItemHandler.create(this, CONTAINER_FACTORY)
            .itemValid((slot, stack) -> {
                if (slot == SLOT_DIMENSIONTARGET) {
                    return DimensionBuilderTileEntity.isRealizedTab(stack);
                } else {
                    return isValidInput(stack);
                }
            })
            .build();
    @Cap(type = CapType.ITEMS_AUTOMATION)
    private static final Function<DimensionEditorTileEntity, GenericItemHandler> ITEM_CAP = be -> be.items;

    private final GenericEnergyStorage energyStorage = new GenericEnergyStorage(this, true, DimensionEditorConfig.EDITOR_MAXENERGY.get(), DimensionEditorConfig.EDITOR_RECEIVEPERTICK.get());
    @Cap(type = CapType.ENERGY)
    private static final Function<DimensionEditorTileEntity, GenericEnergyStorage> ENERGY_CAP = be -> be.energyStorage;

    @Cap(type = CapType.CONTAINER)
    private static final Function<DimensionEditorTileEntity, MenuProvider> SCREEN_CAP = be -> new DefaultContainerProvider<GenericContainer>("Dimension Editor")
            .containerSupplier(container(DimensionEditorModule.CONTAINER_DIMENSION_EDITOR, CONTAINER_FACTORY, be))
            .itemHandler(() -> be.items)
            .energyHandler(() -> be.energyStorage)
            .setupSync(be);

    private final DefaultInfusable infusable = new DefaultInfusable(DimensionEditorTileEntity.this);
    @Cap(type = CapType.INFUSABLE)
    private static final Function<DimensionEditorTileEntity, IInfusable> INFUSABLE_CAP = be -> be.infusable;

    @GuiValue
    private int editPercentage = 0;

    @GuiValue
    private String editError = "";

    private ItemStack editingInput = ItemStack.EMPTY;
    private ItemStack editingTab = ItemStack.EMPTY;

    private int ticksLeft = -1;
    private int ticksCost = -1;
    private int rfPerTick = -1;
    private int state = 0;          // For front state

    public DimensionEditorTileEntity(BlockPos pos, BlockState state) {
        super(DimensionEditorModule.TYPE_DIMENSION_EDITOR.get(), pos, state);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        CompoundTag tag = new CompoundTag();
        HolderLookup.Provider provider = level == null ? RegistryAccess.EMPTY : level.registryAccess();
        energyStorage.save(tag, "energy", provider);
        items.save(tag, "items", provider);
        infusable.save(tag, "infusable");
        output.store(MapCodec.assumeMapUnsafe(CompoundTag.CODEC), tag);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        CompoundTag tag = input.read(MapCodec.assumeMapUnsafe(CompoundTag.CODEC)).orElseGet(CompoundTag::new);
        HolderLookup.Provider provider = input.lookup();
        energyStorage.load(tag, "energy", provider);
        items.load(tag, "items", provider);
        infusable.load(tag, "infusable");
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter input) {
        super.applyImplicitComponents(input);
        energyStorage.applyImplicitComponents(input.get(ITEM_ENERGY.get()));
        items.applyImplicitComponents(input.get(ITEM_INVENTORY.get()));
        infusable.applyImplicitComponents(input.get(ITEM_INFUSABLE.get()));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        energyStorage.collectImplicitComponents(builder);
        items.collectImplicitComponents(builder);
        infusable.collectImplicitComponents(builder);
    }

    public static BaseBlock createBlock(BlockBehaviour.Properties properties) {
        return new BaseBlock(new BlockBuilder().properties(standardBlockProperties(properties))
                .tileEntitySupplier(DimensionEditorTileEntity::new)
                .infusable()
                .manualEntry(ManualHelper.create("rftoolsbase:dimensions/dimension_editor"))
                .info(key("message.rftoolsdim.shiftmessage"))
                .infoShift(header(), gold())) {
            @Override
            public RotationType getRotationType() {
                return RotationType.ROTATION;
            }

            @Override
            protected void createBlockStateDefinition(@Nonnull StateDefinition.Builder<Block, BlockState> builder) {
                super.createBlockStateDefinition(builder);
                builder.add(OPERATIONTYPE);
            }
        };
    }

    private static boolean isValidInput(ItemStack stack) {
        return isMatterReceiver(stack) || getInjectableDimlet(stack) != null
                || (isTNT(stack) && DimensionEditorConfig.TNT_CAN_DESTROY_DIMENSION.get());
    }

    private static DimletKey getInjectableDimlet(ItemStack stack) {
        DimletKey key = DimletItem.isReadyDimlet(stack) ? DimletTools.getDimletKey(stack) : null;
        if (key == null) {
            return null;
        }
        return switch (key.type()) {
            case SKY -> SkyDimletType.byName(key.key()) != null ? key : null;
            case MOB, WEATHER, EFFECT -> key;
            case ATTRIBUTE -> {
                AttributeType attribute = AttributeType.byName(key.key());
                yield attribute != null && attribute.isRuntimeAttribute() ? key : null;
            }
            default -> null;
        };
    }

    public int getEditPercentage() {
        return editPercentage;
    }

    public String getEditError() {
        return editError;
    }

    @Override
    public void tickServer() {
        ItemStack input = items.getStackInSlot(SLOT_INJECTINPUT);
        ItemStack dimensionTab = items.getStackInSlot(SLOT_DIMENSIONTARGET);
        editError = "";
        if (input.isEmpty() || dimensionTab.isEmpty()) {
            stopInjecting();
            return;
        }

        DimensionData data = RealizedDimensionTab.getBoundDimension(level, dimensionTab);
        if (data == null) {
            rejectEdit("This dimension tab is no longer linked to a dimension.");
            return;
        }
        var descriptor = DimensionCreator.get().getCompiledDescriptor(level, data.getId());
        boolean receiver = isMatterReceiver(input);
        boolean tnt = isTNT(input);
        DimletKey dimlet = getInjectableDimlet(input);
        DimletSettings settings = dimlet == null ? null : DimletDictionary.get().getSettings(dimlet);

        if (tnt && !DimensionEditorConfig.TNT_CAN_DESTROY_DIMENSION.get()) {
            rejectEdit("Dimension retirement is disabled.");
            return;
        }
        UUID owner = data.getOwner();
        if (tnt && owner == null && level.getServer().isPublished()) {
            rejectEdit("The dimension has no recorded owner. A server operator can retire it.");
            return;
        }
        if (owner != null && (tnt || dimlet != null) && !owner.equals(getOwnerUUID())) {
            rejectEdit("The Editor and the dimension must have the same owner.");
            return;
        }
        if (!tnt && descriptor == null) {
            rejectEdit("This dimension is not loaded.");
            return;
        }
        if (!receiver && !tnt) {
            if (settings == null || !settings.isDimlet()) {
                rejectEdit("This dimlet cannot be injected.");
                return;
            }
            boolean alreadyApplied = switch (dimlet.type()) {
                case SKY -> {
                    long sky = data.getSkyTypes();
                    yield SkyDimletType.byName(dimlet.key()).applyInjection(sky) == sky;
                }
                case ATTRIBUTE -> {
                    AttributeType attribute = AttributeType.byName(dimlet.key());
                    yield !attribute.isEfficiency() && descriptor.getAttributeTypes().contains(attribute);
                }
                case MOB, WEATHER, EFFECT -> descriptor.hasRuntimeDimlet(dimlet);
                default -> false;
            };
            if (alreadyApplied) {
                rejectEdit("This dimlet is already active.");
                return;
            }
        }

        if (!ItemStack.matches(editingInput, input) || !ItemStack.matches(editingTab, dimensionTab)) {
            editingInput = input.copy();
            editingTab = dimensionTab.copy();
            if (receiver) {
                ticksCost = 1000;
                rfPerTick = 200;
            } else if (tnt) {
                ticksCost = 600;
                rfPerTick = 10;
            } else {
                ticksCost = Math.max(1, settings.getTickCost());
                rfPerTick = Math.max(0, settings.getCreateCost());
            }
            ticksLeft = ticksCost;
            editPercentage = 0;
            setState();
            return;
        }

        int cost = (int) (rfPerTick * (2.0f - infusable.getInfusedFactor()) / 2.0f);
        if (energyStorage.getEnergyStored() < cost) {
            return;
        }
        energyStorage.consumeEnergy(cost);
        if (--ticksLeft > 0) {
            editPercentage = (int) ((ticksCost - ticksLeft) * 100L / ticksCost);
            setState();
            setChanged();
            return;
        }

        if (tnt) {
            retireDimension(data, dimensionTab, input);
        } else if (receiver) {
            ServerLevel dimension = LevelTools.getLevel(level, data.getId());
            if (dimension != null && installReceiver(dimension, input)) {
                items.decrStackSize(SLOT_INJECTINPUT, 1);
            } else {
                rejectEdit("The Matter Receiver could not be placed.");
                return;
            }
        } else {
            int maintainCost = DimensionCreator.get().injectDimlet(level, data, dimlet);
            var tab = dimensionTab.getOrDefault(DimensionBuilderModule.ITEM_REALIZED_TAB_DATA.get(), RealizedTabData.DEFAULT);
            dimensionTab.set(DimensionBuilderModule.ITEM_REALIZED_TAB_DATA.get(), tab.withRfMaintainCost(maintainCost));
            items.setStackInSlot(SLOT_DIMENSIONTARGET, dimensionTab);
            items.decrStackSize(SLOT_INJECTINPUT, 1);
        }
        stopInjecting();
        setChanged();
    }

    private boolean installReceiver(ServerLevel dimension, ItemStack input) {
        var manager = RFToolsUtilityCompat.teleportationManager;
        if (manager == null || !(input.getItem() instanceof BlockItem itemBlock)) {
            return false;
        }
        int y = findSuitableEmptySpot(dimension, 8, 8);
        BlockPos pos = new BlockPos(8, y == -1 ? dimension.getHeight() / 2 : y + 1, 8);
        String name = RFToolsUtilityCompat.getReceiverName(input);
        ItemEnergy itemEnergy = input.get(ITEM_ENERGY.get());
        long energy = itemEnergy == null ? 0 : itemEnergy.energy();
        if (!manager.createReceiver(dimension, pos, name, (int) energy)
                || !name.equals(manager.getReceiverName(dimension, pos))) {
            return false;
        }
        BlockState state = dimension.getBlockState(pos);
        itemBlock.getBlock().setPlacedBy(dimension, pos, state, null, input);
        dimension.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_NEIGHBORS);
        dimension.setBlock(pos.above(2), Blocks.AIR.defaultBlockState(), Block.UPDATE_NEIGHBORS);
        return true;
    }

    private void rejectEdit(String message) {
        editError = message;
        stopInjecting();
    }

    private void retireDimension(DimensionData data, ItemStack dimensionTab, ItemStack input) {
        ItemStack tabToRetire = dimensionTab.copy();
        ItemStack retirementInput = input.copy();
        DynamicDimensionManager.requestRetirement(level.getServer(), data.getId(), false, result -> {
            if (!isRemoved()) {
                if (result.success() && ItemStack.matches(items.getStackInSlot(SLOT_DIMENSIONTARGET), tabToRetire)
                        && ItemStack.matches(items.getStackInSlot(SLOT_INJECTINPUT), retirementInput)) {
                    items.decrStackSize(SLOT_INJECTINPUT, 1);
                    var tab = dimensionTab.getOrDefault(DimensionBuilderModule.ITEM_REALIZED_TAB_DATA.get(), RealizedTabData.DEFAULT);
                    dimensionTab.set(DimensionBuilderModule.ITEM_REALIZED_TAB_DATA.get(),
                            tab.withDimension(null).withTicksLeft(tab.tickCost()));
                    RealizedDimensionTab.setDimensionInstance(dimensionTab, null);
                    items.setStackInSlot(SLOT_DIMENSIONTARGET, dimensionTab);
                    setChanged();
                }
                Broadcaster.broadcast(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), result.message(), 10);
            }
        });
    }

    public static int findSuitableEmptySpot(Level world, int x, int z) {
        int y = world.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        if (y == -1) {
            return -1;
        }
        if (y == 0) {
            y = 65;
        }

        y--;            // y should now be at a solid or liquid block.

        if (y > world.getHeight() - 5) {
            y = world.getHeight() / 2;
        }


        BlockState state = world.getBlockState(new BlockPos(x, y + 1, z));
        while (state.liquid()) {
            y++;
            if (y > world.getHeight() - 10) {
                return -1;
            }
            state = world.getBlockState(new BlockPos(x, y + 1, z));
        }

        return y;
    }

    private static boolean isMatterReceiver(ItemStack itemStack) {
        return "rftoolsutility:matter_receiver".equals(Tools.getId(itemStack).toString());
    }

    private static boolean isTNT(ItemStack itemStack) {
        return itemStack.getItem() == Items.TNT;
    }

    private void stopInjecting() {
        editingInput = ItemStack.EMPTY;
        editingTab = ItemStack.EMPTY;
        ticksLeft = -1;
        editPercentage = 0;
        setState();
    }

    private void setState() {
        int oldstate = state;
        if (ticksLeft == -1) {
            state = 1;
        } else if (((ticksLeft >> 2) & 1) == 0) {
            state = 2;
        } else {
            state = 3;
        }
        if (oldstate != state) {
            level.setBlock(worldPosition, getBlockState().setValue(OPERATIONTYPE, DimensionBuilderTileEntity.OperationType.values()[state]), Block.UPDATE_ALL);
            setChanged();
        }
    }


}
