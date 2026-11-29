package mcjty.rftoolsdim.modules.workbench.blocks;

import static mcjty.rftoolsdim.setup.Registration.standardBlockProperties;
import net.minecraft.core.RegistryAccess;
import com.mojang.serialization.MapCodec;
import static mcjty.lib.setup.Registration.ITEM_INVENTORY;
import static mcjty.lib.setup.Registration.ITEM_ENERGY;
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
import mcjty.rftoolsbase.tools.ManualHelper;
import mcjty.rftoolsdim.modules.dimlets.data.DimletDictionary;
import mcjty.rftoolsdim.modules.dimlets.data.DimletKey;
import mcjty.rftoolsdim.modules.dimlets.data.DimletRarity;
import mcjty.rftoolsdim.modules.dimlets.data.DimletTools;
import mcjty.rftoolsdim.modules.dimlets.items.DimletItem;
import mcjty.rftoolsdim.modules.essences.EssencesModule;
import mcjty.rftoolsdim.modules.essences.blocks.BiomeAbsorberTileEntity;
import mcjty.rftoolsdim.modules.essences.blocks.BlockAbsorberTileEntity;
import mcjty.rftoolsdim.modules.essences.blocks.FluidAbsorberTileEntity;
import mcjty.rftoolsdim.modules.essences.blocks.StructureAbsorberTileEntity;
import mcjty.rftoolsdim.modules.knowledge.data.KnowledgeKey;
import mcjty.rftoolsdim.modules.knowledge.items.LostKnowledgeItem;
import mcjty.rftoolsdim.modules.workbench.WorkbenchConfig;
import mcjty.rftoolsdim.modules.workbench.WorkbenchModule;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.util.Lazy;

import javax.annotation.Nonnull;
import java.util.function.Function;

import static mcjty.lib.api.container.DefaultContainerProvider.container;
import static mcjty.lib.builder.TooltipBuilder.*;
import static mcjty.lib.container.GenericItemHandler.slot;
import static mcjty.lib.container.SlotDefinition.generic;
import static mcjty.lib.container.SlotDefinition.specific;

public class ResearcherTileEntity extends TickingTileEntity {

    public static final int SLOT_IN = 0;
    public static final int SLOT_OUT = 1;

    @GuiValue
    private int progress;

    private ItemStack researchInput = ItemStack.EMPTY;

    public static final Lazy<ContainerFactory> CONTAINER_FACTORY = Lazy.of(() -> new ContainerFactory(2)
            .slot(specific(ResearcherTileEntity::isResearchable).in(), SLOT_IN, 64, 24)
            .slot(generic().out(), SLOT_OUT, 118, 24)
            .playerSlots(10, 70));

    private final IInfusable infusable = new DefaultInfusable(ResearcherTileEntity.this);
    @Cap(type = CapType.INFUSABLE)
    private static final Function<ResearcherTileEntity, IInfusable> INFUSABLE_CAP = be -> be.infusable;

    private final GenericEnergyStorage energyStorage = new GenericEnergyStorage(this, true, WorkbenchConfig.RESEARCHER_MAXENERGY.get(),
            WorkbenchConfig.RESEARCHER_ENERGY_INPUT_PERTICK.get());
    @Cap(type = CapType.ENERGY)
    private static final Function<ResearcherTileEntity, GenericEnergyStorage> ENERGY_CAP = be -> be.energyStorage;

    private final GenericItemHandler items = GenericItemHandler.create(this, CONTAINER_FACTORY)
            .itemValid((slot, stack) -> isResearchable(stack))
            .insertable(slot(SLOT_IN))
            .build();
    public ItemStack getResearchStack() {
        return items.getStackInSlot(SLOT_IN);
    }

    @Cap(type = CapType.ITEMS_AUTOMATION)
    private static final Function<ResearcherTileEntity, GenericItemHandler> ITEM_CAP = be -> be.items;

    @Cap(type = CapType.CONTAINER)
    private static final Function<ResearcherTileEntity, MenuProvider> SCREEN_CAP = be -> new DefaultContainerProvider<GenericContainer>("Knowledge Holder")
            .containerSupplier(container(WorkbenchModule.CONTAINER_RESEARCHER, CONTAINER_FACTORY, be))
            .energyHandler(() -> be.energyStorage)
            .itemHandler(() -> be.items)
            .setupSync(be);

    public static final VoxelShape SLAB = Shapes.box(0f, 0f, 0f, 1f, 0.5f, 1f);

    public ResearcherTileEntity(BlockPos pos, BlockState state) {
        super(WorkbenchModule.TYPE_RESEARCHER.get(), pos, state);
    }

    private static boolean isResearchable(ItemStack stack) {
        Item item = stack.getItem();
        if (item instanceof LostKnowledgeItem) {
            KnowledgeKey key = LostKnowledgeItem.getKnowledgeKey(stack);
            return key == null;
        } else if (item == EssencesModule.BLOCK_ABSORBER_ITEM.get()) {
            return true;
        } else if (item == EssencesModule.FLUID_ABSORBER_ITEM.get()) {
            return true;
        } else if (item == EssencesModule.BIOME_ABSORBER_ITEM.get()) {
            return true;
        } else if (item == EssencesModule.STRUCTURE_ABSORBER_ITEM.get()) {
            return true;
        } else if (DimletItem.isReadyDimlet(stack)) {
            DimletKey dimletKey = DimletTools.getDimletKey(stack);
            if (dimletKey == null) {
                return false;
            }
            return dimletKey.type().usesKnowledgeSystem();
        }
        return false;
    }

    public static BaseBlock createBlock(BlockBehaviour.Properties properties) {
        return new BaseBlock(new BlockBuilder().properties(standardBlockProperties(properties))
                .tileEntitySupplier(ResearcherTileEntity::new)
                .infusable()
                .manualEntry(ManualHelper.create("rftoolsbase:dimlets/researcher"))
                .info(key("message.rftoolsdim.shiftmessage"))
                .infoShift(header(), gold())) {
            @Override
            public RotationType getRotationType() {
                return RotationType.NONE;
            }

            @SuppressWarnings("deprecation")
            @Nonnull
            @Override
            public VoxelShape getShape(@Nonnull BlockState state, @Nonnull BlockGetter worldIn, @Nonnull BlockPos pos, @Nonnull CollisionContext context) {
                return SLAB;
            }
        };
    }

    @Override
    protected void tickServer() {
        ItemStack stack = items.getStackInSlot(SLOT_IN);
        // Track the item being researched, ignoring stack size and temporary slot probes from the menu.
        if (!ItemStack.isSameItemSameComponents(researchInput, stack)) {
            researchInput = stack.copyWithCount(1);
            progress = getMaxProgress();
        }
        if (stack.isEmpty() || !items.getStackInSlot(SLOT_OUT).isEmpty()) {
            return;
        }

        long consume = (long) (WorkbenchConfig.RESEARCHER_USE_PER_TICK.get() / (1 + infusable.getInfusedFactor() / 3.0f));
        if (energyStorage.getEnergy() >= consume) {
            progress--;
            if (progress <= 0) {
                research();
                markDirtyClient();
            }
            energyStorage.consumeEnergy(consume);
            markDirtyQuick();
        }
    }

    public void research() {
        ItemStack stack = items.getStackInSlot(SLOT_IN);
        if (!stack.isEmpty()) {
            Item item = stack.getItem();
            if (item instanceof LostKnowledgeItem) {
                researchKnowledge((LostKnowledgeItem) item);
            } else if (item == EssencesModule.BLOCK_ABSORBER_ITEM.get()) {
                researchBlockAbsorber(stack);
            } else if (item == EssencesModule.FLUID_ABSORBER_ITEM.get()) {
                researchFluidAbsorber(stack);
            } else if (item == EssencesModule.BIOME_ABSORBER_ITEM.get()) {
                researchBiomeAbsorber(stack);
            } else if (item == EssencesModule.STRUCTURE_ABSORBER_ITEM.get()) {
                researchStructureAbsorber(stack);
            } else if (DimletItem.isReadyDimlet(stack)) {
                researchDimlet(stack);
            }
            progress = getMaxProgress();
        }
    }

    private void researchDimlet(ItemStack stack) {
        DimletKey key = DimletTools.getDimletKey(stack);
        if (key != null) {
            ItemStack researched = LostKnowledgeItem.createLostKnowledge(level, key);
            items.setStackInSlot(SLOT_OUT, researched);
        }
        items.decrStackSize(SLOT_IN, 1);
    }

    private void researchBiomeAbsorber(ItemStack stack) {
        Identifier biomeId = BiomeAbsorberTileEntity.getBiome(stack);
        if (biomeId != null) {
            DimletKey key = DimletDictionary.get().getBiomeDimlet(biomeId.toString());
            if (key != null) {
                int absorberProgress = BiomeAbsorberTileEntity.getProgress(stack);
                if (level.getRandom().nextInt(100) < absorberProgress) {
                    ItemStack researched = LostKnowledgeItem.createLostKnowledge(level, key);
                    items.setStackInSlot(SLOT_OUT, researched);
                }
            }
        }
        items.decrStackSize(SLOT_IN, 1);
    }

    private void researchBlockAbsorber(ItemStack stack) {
        Identifier blockId = BlockAbsorberTileEntity.getBlock(stack);
        if (blockId != null) {
            DimletKey key = DimletDictionary.get().getBlockDimlet(blockId.toString());
            if (key != null) {
                int absorberProgress = BlockAbsorberTileEntity.getProgress(stack);
                if (level.getRandom().nextInt(100) < absorberProgress) {
                    ItemStack researched = LostKnowledgeItem.createLostKnowledge(level, key);
                    items.setStackInSlot(SLOT_OUT, researched);
                }
            }
        }
        items.decrStackSize(SLOT_IN, 1);
    }

    private void researchFluidAbsorber(ItemStack stack) {
        Identifier fluidId = FluidAbsorberTileEntity.getFluid(stack);
        if (fluidId != null) {
            DimletKey key = DimletDictionary.get().getFluidDimlet(fluidId.toString());
            if (key != null) {
                int absorberProgress = FluidAbsorberTileEntity.getProgress(stack);
                if (level.getRandom().nextInt(100) < absorberProgress) {
                    ItemStack researched = LostKnowledgeItem.createLostKnowledge(level, key);
                    items.setStackInSlot(SLOT_OUT, researched);
                }
            }
        }
        items.decrStackSize(SLOT_IN, 1);
    }

    private void researchStructureAbsorber(ItemStack stack) {
        Identifier structureId = StructureAbsorberTileEntity.getStructure(stack);
        if (structureId != null) {
            DimletKey key = DimletDictionary.get().getStructureDimlet(structureId.toString());
            if (key != null) {
                int absorberProgress = StructureAbsorberTileEntity.getProgress(stack);
                if (level.getRandom().nextInt(100) < absorberProgress) {
                    ItemStack researched = LostKnowledgeItem.createLostKnowledge(level, key);
                    items.setStackInSlot(SLOT_OUT, researched);
                }
            }
        }
        items.decrStackSize(SLOT_IN, 1);
    }

    private void researchKnowledge(LostKnowledgeItem item) {
        DimletRarity rarity = item.getRarity();
        ItemStack researched = LostKnowledgeItem.createRandomLostKnowledge(level, rarity, level.getRandom());
        items.setStackInSlot(SLOT_OUT, researched);
        items.decrStackSize(SLOT_IN, 1);
    }

    public int getProgress() {
        return progress;
    }

    public int getProgressPercentage() {
        int max = getMaxProgress();
        return (max - progress) * 100 / max;
    }

    private int getMaxProgress() {
        int p = WorkbenchConfig.RESEARCH_TIME.get();
        return (int) (p / (1 + infusable.getInfusedFactor()));
    }

    @Override
    public void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        CompoundTag tag = input.read(MapCodec.assumeMapUnsafe(CompoundTag.CODEC)).orElseGet(CompoundTag::new);
        HolderLookup.Provider provider = input.lookup();
        progress = tag.getIntOr("progress", 0);
        energyStorage.load(tag, "energy", provider);
        items.load(tag, "items", provider);
        researchInput = items.getStackInSlot(SLOT_IN).copyWithCount(1);
    }

    @Override
    public void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        CompoundTag tag = new CompoundTag();
        HolderLookup.Provider provider = level == null ? RegistryAccess.EMPTY : level.registryAccess();
        ItemStack stack = items.getStackInSlot(SLOT_IN);
        tag.putInt("progress", ItemStack.isSameItemSameComponents(researchInput, stack) ? progress : getMaxProgress());
        energyStorage.save(tag, "energy", provider);
        items.save(tag, "items", provider);
        output.store(MapCodec.assumeMapUnsafe(CompoundTag.CODEC), tag);
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter input) {
        super.applyImplicitComponents(input);
        energyStorage.applyImplicitComponents(input.get(ITEM_ENERGY));
        items.applyImplicitComponents(input.get(ITEM_INVENTORY));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        energyStorage.collectImplicitComponents(builder);
        items.collectImplicitComponents(builder);
    }
    @Override
    public void saveClientDataToNBT(CompoundTag tag, HolderLookup.Provider provider) {
        // Item is required at client side because it is rendered in world
        items.save(tag, "items", provider);
    }

    @Override
    public void loadClientDataFromNBT(CompoundTag tag, HolderLookup.Provider provider) {
        items.load(tag, "items", provider);
    }

}
