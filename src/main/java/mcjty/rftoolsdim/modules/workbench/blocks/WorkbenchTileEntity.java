package mcjty.rftoolsdim.modules.workbench.blocks;

import static mcjty.rftoolsdim.setup.Registration.standardBlockProperties;
import net.minecraft.core.RegistryAccess;
import com.mojang.serialization.MapCodec;
import static mcjty.lib.setup.Registration.ITEM_INVENTORY;
import net.minecraft.core.component.DataComponentGetter;
import mcjty.lib.api.container.DefaultContainerProvider;
import mcjty.lib.blockcommands.Command;
import mcjty.lib.blockcommands.ListCommand;
import mcjty.lib.blockcommands.ServerCommand;
import mcjty.lib.blocks.BaseBlock;
import mcjty.lib.blocks.RotationType;
import mcjty.lib.builder.BlockBuilder;
import mcjty.lib.container.ContainerFactory;
import mcjty.lib.container.GenericContainer;
import mcjty.lib.container.GenericItemHandler;
import mcjty.lib.tileentity.Cap;
import mcjty.lib.tileentity.CapType;
import mcjty.lib.tileentity.GenericTileEntity;
import mcjty.lib.typed.Key;
import mcjty.lib.typed.Type;
import mcjty.lib.typed.TypedMap;
import mcjty.lib.varia.LevelTools;
import mcjty.lib.varia.OrientationTools;
import mcjty.rftoolsbase.tools.ManualHelper;
import mcjty.rftoolsdim.modules.dimlets.DimletModule;
import mcjty.rftoolsdim.modules.dimlets.client.DimletClientHelper;
import mcjty.rftoolsdim.modules.dimlets.data.DimletDictionary;
import mcjty.rftoolsdim.modules.dimlets.data.DimletKey;
import mcjty.rftoolsdim.modules.dimlets.data.DimletTools;
import mcjty.rftoolsdim.modules.dimlets.data.DimletType;
import mcjty.rftoolsdim.modules.dimlets.items.DimletItem;
import mcjty.rftoolsdim.modules.dimlets.items.PartItem;
import mcjty.rftoolsdim.modules.knowledge.data.DimletPattern;
import mcjty.rftoolsdim.modules.knowledge.data.KnowledgeKey;
import mcjty.rftoolsdim.modules.knowledge.data.KnowledgeManager;
import mcjty.rftoolsdim.modules.workbench.WorkbenchModule;
import mcjty.rftoolsdim.modules.workbench.network.PacketPatternToClient;
import mcjty.rftoolsdim.setup.RFToolsDimMessages;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.Lazy;
import net.minecraft.util.Prediction;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

import static mcjty.lib.api.container.DefaultContainerProvider.container;
import static mcjty.lib.builder.TooltipBuilder.*;
import static mcjty.lib.container.GenericItemHandler.notslot;
import static mcjty.lib.container.SlotDefinition.generic;
import static mcjty.lib.container.SlotDefinition.specific;
import static mcjty.rftoolsdim.modules.knowledge.data.DimletPattern.PATTERN_DIM;
import static mcjty.rftoolsdim.setup.Registration.DIMENSIONAL_SHARD;

public class WorkbenchTileEntity extends GenericTileEntity {

    public static final int SLOT_EMPTY_DIMLET = 0;
    public static final int SLOT_MEMORY_PART = 1;
    public static final int SLOT_ENERGY_PART = 2;
    public static final int SLOT_ESSENCE = 3;
    public static final int SLOT_OUTPUT = 4;
    public static final int SLOT_PATTERN = 5;

    public static final Lazy<ContainerFactory> CONTAINER_FACTORY = Lazy.of(() -> new ContainerFactory(4 + PATTERN_DIM * PATTERN_DIM + 1)
            .slot(specific(DimletItem::isEmptyDimlet).in().out(), SLOT_EMPTY_DIMLET, 11, 7)
            .slot(specific(s -> s.getItem() instanceof PartItem).in().out(), SLOT_MEMORY_PART, 33, 7)
            .slot(specific(s -> s.getItem() instanceof PartItem).in().out(), SLOT_ENERGY_PART, 55, 7)
            .slot(generic().in().out(), SLOT_ESSENCE, 77, 7)
            .slot(generic().out(), SLOT_OUTPUT, 232, 158 + 18 + 18 + 22)
            .box(specific(WorkbenchTileEntity::isValidPatternItem).in().out(), SLOT_PATTERN, 11, 28, PATTERN_DIM, PATTERN_DIM)
            .playerSlots(11, 158));

    private final GenericItemHandler items = GenericItemHandler.create(this, CONTAINER_FACTORY)
            .itemValid((slot, stack) -> switch (slot) {
                case SLOT_EMPTY_DIMLET -> DimletItem.isEmptyDimlet(stack);
                case SLOT_MEMORY_PART -> stack.getItem() instanceof PartItem;
                case SLOT_ENERGY_PART -> stack.getItem() instanceof PartItem;
                case SLOT_ESSENCE -> true;
                case SLOT_OUTPUT -> DimletItem.isReadyDimlet(stack);
                default -> isValidPatternItem(stack);
            })
            .insertable(notslot(SLOT_OUTPUT))
            .build();
    @Cap(type = CapType.ITEMS_AUTOMATION)
    private static final Function<WorkbenchTileEntity, GenericItemHandler> ITEM_CAP = be -> be.items;

    @Cap(type = CapType.CONTAINER)
    private static final Function<WorkbenchTileEntity, MenuProvider> SCREEN_CAP = be -> new DefaultContainerProvider<GenericContainer>("Dimlet Workbench")
            .containerSupplier(container(WorkbenchModule.CONTAINER_WORKBENCH, CONTAINER_FACTORY, be))
            .itemHandler(() -> be.items)
            .setupSync(be);

    public WorkbenchTileEntity(BlockPos pos, BlockState state) {
        super(WorkbenchModule.TYPE_WORKBENCH.get(), pos, state);
    }

    private static boolean isValidPatternItem(ItemStack stack) {
        Item item = stack.getItem();
        return item == DIMENSIONAL_SHARD.get() || item == DimletModule.COMMON_ESSENCE.get() ||
                item == DimletModule.RARE_ESSENCE.get() ||
                item == DimletModule.LEGENDARY_ESSENCE.get();
    }

    public static BaseBlock createBlock(BlockBehaviour.Properties properties) {
        return new BaseBlock(new BlockBuilder().properties(standardBlockProperties(properties))
                .tileEntitySupplier(WorkbenchTileEntity::new)
                .infusable()
                .manualEntry(ManualHelper.create("rftoolsbase:dimlets/dimlet_workbench"))
                .info(key("message.rftoolsdim.shiftmessage"))
                .infoShift(header(), gold())) {
            @Override
            public RotationType getRotationType() {
                return RotationType.ROTATION;
            }
        };
    }

    private boolean createDimlet() {
        if (!items.getStackInSlot(SLOT_OUTPUT).isEmpty()) {
            return false;
        }

        ItemStack emptyDimlet = items.getStackInSlot(SLOT_EMPTY_DIMLET);
        ItemStack memoryPart = items.getStackInSlot(SLOT_MEMORY_PART);
        ItemStack energyPart = items.getStackInSlot(SLOT_ENERGY_PART);
        ItemStack essenceStack = items.getStackInSlot(SLOT_ESSENCE);
        DimletType type = DimletItem.getType(emptyDimlet);
        if (type == null) {
            return false;
        }
        if (!type.usesKnowledgeSystem()) {
           return false;
        }
        if (memoryPart.isEmpty()) {
            return false;
        }
        if (energyPart.isEmpty()) {
            return false;
        }

        String[] pattern = new String[PATTERN_DIM];
        int slot = SLOT_PATTERN;
        for (int y = 0; y < PATTERN_DIM; y++) {
            StringBuilder p = new StringBuilder();
            for (int x = 0; x < PATTERN_DIM; x++) {
                ItemStack stack = items.getStackInSlot(slot);
                char c = KnowledgeManager.getPatternChar(stack);
                p.append(c);
                slot++;
            }
            pattern[y] = p.toString();
        }

        DimletKey key = DimletDictionary.get().tryCraft(level, type, memoryPart, energyPart, essenceStack, new DimletPattern(pattern));
        if (key == null) {
            return false;
        }
        ItemStack dimletStack = DimletTools.getDimletStack(key);
        if (dimletStack.isEmpty()) {
            return false;
        }

        items.decrStackSize(SLOT_EMPTY_DIMLET, 1);
        items.decrStackSize(SLOT_MEMORY_PART, 1);
        items.decrStackSize(SLOT_ENERGY_PART, 1);
        items.decrStackSize(SLOT_ESSENCE, 1);
        for (int i = SLOT_PATTERN; i < SLOT_PATTERN + PATTERN_DIM * PATTERN_DIM; i++) {
            items.decrStackSize(i, 1);
        }
        items.setStackInSlot(SLOT_OUTPUT, dimletStack);
        return true;
    }

    private void cheatDimlet(Player player, TypedMap params) {
        if (!player.isCreative() && !player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
            return;
        }
        DimletKey key = new DimletKey(DimletType.byName(params.get(PARAM_TYPE)), params.get(PARAM_ID));
        ItemStack dimlet = DimletTools.getDimletStack(key);
        player.getInventory().placeItemBackInInventory(dimlet, Prediction.SERVER_ONLY);
    }

    private void hilightPattern(Player player, DimletKey key) {
        if (!isCraftable(getSupportedKnowledgeKeys(), key)) {
            return;
        }
        ServerLevel overworld = LevelTools.getOverworld(player.level());
        DimletPattern pattern = KnowledgeManager.get().getPattern(overworld, overworld.getSeed(), key);
        if (pattern != null) {
            String[] p = pattern.pattern();
            RFToolsDimMessages.sendToPlayer(PacketPatternToClient.create(p), player);
        }
    }

    private void suggestParts(Player player, DimletKey key) {
        if (!key.type().usesKnowledgeSystem()) {
            return;
        }
        if (!isCraftable(getSupportedKnowledgeKeys(), key)) {
            return;
        }

        tryFindAndFitItem(player, s -> ItemStack.isSameItem(s, DimletTools.getEmptyDimletStack(key.type())), SLOT_EMPTY_DIMLET);
        tryFindAndFitItem(player, s -> ItemStack.isSameItem(s, DimletTools.getNeededMemoryPart(key)), SLOT_MEMORY_PART);
        tryFindAndFitItem(player, s -> ItemStack.isSameItem(s, DimletTools.getNeededEnergyPart(key)), SLOT_ENERGY_PART);
        ItemStack essence = DimletTools.getNeededEssence(key, DimletDictionary.get().getSettings(key));
        if (!essence.isEmpty()) {
            tryFindAndFitItem(player, s -> DimletTools.isFullEssence(s, essence, key.key()), SLOT_ESSENCE);
        } else {
            tryFindAndFitItem(player, s -> false, SLOT_ESSENCE);
        }

        ServerLevel overworld = LevelTools.getOverworld(level);
        DimletPattern pattern = KnowledgeManager.get().getPattern(overworld, overworld.getSeed(), key);
        if (pattern != null) {
            String[] p = pattern.pattern();
            int slotNumber = SLOT_PATTERN;
            for (String value : p) {
                for (int x = 0; x < value.length(); x++) {
                    ItemStack neededPattern = KnowledgeManager.getPatternItem(value.charAt(x));
                    if (!neededPattern.isEmpty()) {
                        tryFindAndFitItem(player, s -> ItemStack.isSameItem(s, neededPattern), slotNumber);
                    } else {
                        tryFindAndFitItem(player, s -> false, slotNumber);
                    }
                    slotNumber++;
                }
            }
        }

        player.inventoryMenu.broadcastChanges();
    }

    private void tryFindAndFitItem(Player player, Predicate<ItemStack> desired, int slotNumber) {
        if (desired.test(items.getStackInSlot(slotNumber))) {
            // Already ok
            return;
        }

        if (!items.getStackInSlot(slotNumber).isEmpty()) {
            // We need to move this item away first
            player.getInventory().placeItemBackInInventory(items.getStackInSlot(slotNumber), Prediction.SERVER_ONLY);
            items.setStackInSlot(slotNumber, ItemStack.EMPTY);
        }

        NonNullList<ItemStack> inventory = player.getInventory().getNonEquipmentItems();
        for (ItemStack itemStack : inventory) {
            if (desired.test(itemStack)) {
                ItemStack copy = itemStack.copy();
                copy.setCount(1);
                items.setStackInSlot(slotNumber, copy);
                itemStack.shrink(1);
                return;
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        CompoundTag tag = new CompoundTag();
        HolderLookup.Provider provider = level == null ? RegistryAccess.EMPTY : level.registryAccess();
        items.save(tag, "items", provider);
        output.store(MapCodec.assumeMapUnsafe(CompoundTag.CODEC), tag);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        CompoundTag tag = input.read(MapCodec.assumeMapUnsafe(CompoundTag.CODEC)).orElseGet(CompoundTag::new);
        HolderLookup.Provider provider = input.lookup();
        items.load(tag, "items", provider);
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter input) {
        super.applyImplicitComponents(input);
        items.applyImplicitComponents(input.get(ITEM_INVENTORY));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        items.collectImplicitComponents(builder);
    }

    public static final Key<String> PARAM_TYPE = new Key<>("type", Type.STRING);
    public static final Key<String> PARAM_ID = new Key<>("id", Type.STRING);

    @ServerCommand
    public static final Command<?> CMD_SUGGESTPARTS = Command.<WorkbenchTileEntity>create("workbench.suggestParts",
            (te, player, params) -> te.suggestParts(player, new DimletKey(DimletType.byName(params.get(PARAM_TYPE)), params.get(PARAM_ID))));
    @ServerCommand
    public static final Command<?> CMD_CHEATDIMLET = Command.<WorkbenchTileEntity>create("workbench.cheatDimlet",
            WorkbenchTileEntity::cheatDimlet);
    @ServerCommand
    public static final Command<?> CMD_HILIGHT_PATTERN = Command.<WorkbenchTileEntity>create("workbench.hilightPattern",
            (te, player, params) -> te.hilightPattern(player, new DimletKey(DimletType.byName(params.get(PARAM_TYPE)), params.get(PARAM_ID))));
    @ServerCommand
    public static final Command<?> CMD_CREATE_DIMLET = Command.<WorkbenchTileEntity>create("workbench.createDimlet",
            (te, player, params) -> te.createDimlet());

    private Set<KnowledgeKey> getSupportedKnowledgeKeys() {
        Set<KnowledgeKey> knownKeys = new HashSet<>();
        for (Direction direction : OrientationTools.DIRECTION_VALUES) {
            BlockEntity tileEntity = level.getBlockEntity(worldPosition.relative(direction));
            if (tileEntity instanceof KnowledgeHolderTileEntity) {
                ((KnowledgeHolderTileEntity) tileEntity).addKnownKnowledgeKeys(knownKeys);
            }
        }
        return knownKeys;
    }

    public List<DimletClientHelper.DimletWithInfo> getDimlets() {
        Set<KnowledgeKey> knownKeys = getSupportedKnowledgeKeys();
        var overworld = LevelTools.getOverworld(level);
        var knowledge = KnowledgeManager.get();
        List<DimletClientHelper.DimletWithInfo> dimlets = new ArrayList<>();
        for (DimletKey dimlet : DimletDictionary.get().getDimlets()) {
            boolean craftable = !knownKeys.isEmpty() && knownKeys.contains(knowledge.getKnowledgeKey(overworld, dimlet));
            dimlets.add(new DimletClientHelper.DimletWithInfo(dimlet, craftable));
        }
        return dimlets;
    }

    private boolean isCraftable(Set<KnowledgeKey> knownKeys, DimletKey dimlet) {
        return knownKeys.contains(KnowledgeManager.get().getKnowledgeKey(LevelTools.getOverworld(level), dimlet));
    }

    @ServerCommand(type = DimletClientHelper.DimletWithInfo.class, serializer = DimletClientHelper.DimletWithInfo.Serializer.class)
    public static final ListCommand<?, ?> CMD_GETDIMLETS = ListCommand.<WorkbenchTileEntity, DimletClientHelper.DimletWithInfo>create("rftoolsdim.workbench.getdimlets",
            (te, player, params) -> te.getDimlets(),
            (te, player, params, list) -> DimletClientHelper.setDimletsOnGui(list));
}
