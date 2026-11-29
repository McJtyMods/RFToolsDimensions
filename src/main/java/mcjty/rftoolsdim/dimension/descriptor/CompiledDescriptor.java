package mcjty.rftoolsdim.dimension.descriptor;

import mcjty.lib.varia.TagTools;
import mcjty.lib.varia.Tools;
import mcjty.rftoolsdim.RFToolsDim;
import mcjty.rftoolsdim.dimension.AdminDimletType;
import mcjty.rftoolsdim.dimension.DimensionConfig;
import mcjty.rftoolsdim.dimension.TimeType;
import mcjty.rftoolsdim.dimension.additional.SkyDimletType;
import mcjty.rftoolsdim.dimension.biomes.BiomeControllerType;
import mcjty.rftoolsdim.dimension.features.FeatureType;
import mcjty.rftoolsdim.dimension.terraintypes.AttributeType;
import mcjty.rftoolsdim.dimension.terraintypes.StructureSelection;
import mcjty.rftoolsdim.dimension.terraintypes.TerrainType;
import mcjty.rftoolsdim.modules.dimlets.data.DimletDictionary;
import mcjty.rftoolsdim.modules.dimlets.data.DimletKey;
import mcjty.rftoolsdim.modules.dimlets.data.DimletSettings;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;

import java.util.*;

import static mcjty.rftoolsdim.dimension.descriptor.DescriptorError.Code.*;
import static mcjty.rftoolsdim.dimension.descriptor.DescriptorError.ERROR;

/**
 * Read a DimletDescriptor and store it in a more conveniant manner
 */
public class CompiledDescriptor {

    private TerrainType terrainType = null;
    private final Set<AttributeType> attributeTypes = EnumSet.noneOf(AttributeType.class);
    private BlockState baseBlock = null;
    private BlockState baseLiquid = null;

    private final Set<AdminDimletType> adminDimletTypes = EnumSet.noneOf(AdminDimletType.class);
    private final Set<CompiledFeature> features;
    private final boolean dimensionWorldgen;
    private BiomeControllerType biomeControllerType = null;
    private final Set<TagKey<Biome>> biomeCategories = new HashSet<>();
    private final List<ResourceLocation> biomes = new ArrayList<>();
    private final List<String> structures = new ArrayList<>();
    private long skyDimletTypes = 0;
    private TimeType timeType = null;

    private int createCostPerTick = 0;
    private int maintainCostPerTick = 0;
    private int randomizedCostPerTick = 0;
    private int actualTickCost = 0;

    public CompiledDescriptor() {
        this(true);
    }

    public CompiledDescriptor(boolean dimensionWorldgen) {
        this.dimensionWorldgen = dimensionWorldgen;
        features = dimensionWorldgen ? new LinkedHashSet<>() : new HashSet<>();
    }

    /**
     * Compile this descriptor
     */
    public void compile(DimensionDescriptor descriptor, DimensionDescriptor randomizedDescriptor) throws DescriptorError {
        createCostPerTick = 10; // @todo 1.16 make configurable
        maintainCostPerTick = 10;   // @todo 1.16 make configurable
        randomizedCostPerTick = 0;
        actualTickCost = 100;       // @todo make configurable

        List<ResourceLocation> collectedTags = new ArrayList<>();
        List<BlockState> collectedBlocks = new ArrayList<>();
        List<BlockState> collectedFluids = new ArrayList<>();
        Set<AttributeType> collectedAttributes = EnumSet.noneOf(AttributeType.class);

        for (DimletKey dimlet : descriptor.getDimlets()) {
            handleDimlet(collectedTags, collectedBlocks, collectedFluids, collectedAttributes, dimlet);
        }
        int originalMaintainCost = maintainCostPerTick;
        maintainCostPerTick = 0;
        for (DimletKey dimlet : randomizedDescriptor.getDimlets()) {
            handleDimlet(collectedTags, collectedBlocks, collectedFluids, collectedAttributes, dimlet);
        }
        randomizedCostPerTick = maintainCostPerTick;
        maintainCostPerTick = originalMaintainCost;

        if (adminDimletTypes.contains(AdminDimletType.CHEATER)) {
            createCostPerTick = 0;
            maintainCostPerTick = 0;
            randomizedCostPerTick = 0;
            actualTickCost = 1;
        }

        if (!collectedBlocks.isEmpty()) {
            throw ERROR(DANGLING_BLOCKS);
        }
        if (!collectedFluids.isEmpty()) {
            throw ERROR(DANGLING_FLUIDS);
        }
        if (!collectedAttributes.isEmpty()) {
            throw ERROR(DANGLING_ATTRIBUTES);
        }
        if (!collectedTags.isEmpty()) {
            throw ERROR(DANGLING_TAGS);
        }
    }

    public void validateSelections() throws DescriptorError {
        if (structures.stream().anyMatch(StructureSelection::isMode) && structures.stream().distinct().count() > 1) {
            throw ERROR(CONFLICTING_STRUCTURES);
        }
        if (attributeTypes.contains(AttributeType.WATERWORLD)) {
            if (attributeTypes.contains(AttributeType.NOOCEANS)) {
                throw ERROR(CONFLICTING_OCEANS);
            }
            if (terrainType != null && !terrainType.supportsOceans()) {
                throw ERROR(WATERWORLD_TERRAIN);
            }
        }
        if (baseLiquid != null && terrainType != null
                && (!terrainType.supportsOceans() || attributeTypes.contains(AttributeType.NOOCEANS))) {
            throw ERROR(TERRAIN_FLUID);
        }
        if (features.size() > 1 && features.stream().anyMatch(feature -> feature.getFeatureType() == FeatureType.NONE)) {
            throw ERROR(CONFLICTING_FEATURES);
        }
        for (var feature : features) {
            var type = feature.getFeatureType();
            if (feature.hasExplicitFluids() && !type.supportsFluid()) {
                throw ERROR(FEATURE_FLUID);
            }
            if (type == FeatureType.NONE && feature.hasExplicitBlocks()) {
                throw ERROR(FEATURE_NONE_BLOCK);
            }
        }
    }

    public void complete() {
        if (timeType == null) {
            timeType = TimeType.NORMAL;
        }
        if (biomeControllerType == null) {
            biomeControllerType = BiomeControllerType.SINGLE;
        }
        if (baseBlock == null) {
            baseBlock = Tools.getBlock(new ResourceLocation(DimensionConfig.DEFAULT_BASE_BLOCK.get())).defaultBlockState();
        }
        if (baseLiquid == null) {
            baseLiquid = Tools.getBlock(new ResourceLocation(DimensionConfig.DEFAULT_BASE_FLUID.get())).defaultBlockState();
        }
    }

    private void handleDimlet(List<ResourceLocation> collectedTags, List<BlockState> collectedBlocks, List<BlockState> collectedFluids, Set<AttributeType> collectedAttributes, DimletKey dimlet) throws DescriptorError {
        DimletSettings settings = DimletDictionary.get().getSettings(dimlet);
        if (settings != null) {
            createCostPerTick += settings.getCreateCost();
            actualTickCost += settings.getTickCost();
            maintainCostPerTick += settings.getMaintainCost();
        }
        String name = dimlet.key();
        switch (dimlet.type()) {
            case TERRAIN:
                handleDimletTerrain(collectedTags, collectedBlocks, collectedFluids, collectedAttributes, name);
                break;
            case ATTRIBUTE: {
                AttributeType type = AttributeType.byName(dimlet.key());
                if (type == null) {
                    throw ERROR(BAD_ATTRIBUTE, name);
                }
                collectedAttributes.add(type);
                break;
            }
            case DIGIT:
                break;
            case ADMIN: {
                AdminDimletType type = AdminDimletType.byName(dimlet.key());
                if (type == null) {
                    throw ERROR(BAD_ADMIN_TYPE, name);
                }
                adminDimletTypes.add(type);
                break;
            }
            case BIOME_CONTROLLER:
                if (biomeControllerType != null) {
                    throw ERROR(ONLY_ONE_BIOME_CONTROLLER);
                }
                biomeControllerType = BiomeControllerType.byName(name);
                if (biomeControllerType == null) {
                    throw ERROR(BAD_BIOME_CONTROLLER, name);
                }
                break;
            case BIOME_CATEGORY:
                biomeCategories.add(TagKey.create(Registries.BIOME, new ResourceLocation(name)));
                break;
            case BIOME:
                biomes.add(new ResourceLocation(name));
                break;
            case STRUCTURE: {
                String selection = StructureSelection.normalize(name);
                if (selection == null) {
                    throw ERROR(BAD_STRUCTURE, name);
                }
                structures.add(selection);
                break;
            }
            case SKY: {
                SkyDimletType skyDimletType = SkyDimletType.byName(name);
                if (skyDimletType != null) {
                    skyDimletTypes |= skyDimletType.getMask();
                }
                break;
            }
            case TIME: {
                if (timeType != null) {
                    throw ERROR(ONLY_ONE_TIME);
                }
                timeType = TimeType.byName(name);
                if (timeType == null) {
                    throw ERROR(BAD_TIME, name);
                }
                break;
            }
            case FEATURE: {
                handleDimletTerrain(collectedTags, collectedBlocks, collectedFluids, name);
                break;
            }
            case TAG: {
                collectedTags.add(new ResourceLocation(name));
                break;
            }
            case BLOCK: {
                Block block = Tools.getBlock(new ResourceLocation(name));
                if (block == null) {
                    throw ERROR(BAD_BLOCK, name);
                }
                collectedBlocks.add(block.defaultBlockState());
                break;
            }

            case FLUID: {
                Fluid fluid = Tools.getFluid(new ResourceLocation(name));
                if (fluid == null) {
                    throw ERROR(BAD_FLUID, name);
                }
                BlockState blockState = fluid.defaultFluidState().createLegacyBlock();
                if (blockState != null && !blockState.isAir()) {
                    collectedFluids.add(blockState);
                } else {
                    throw ERROR(FLUID_HAS_NO_BLOCK, name);
                }
                break;
            }
        }
    }

    private void handleDimletTerrain(List<ResourceLocation> collectedTags, List<BlockState> collectedBlocks, List<BlockState> collectedFluids, String name) throws DescriptorError {
        FeatureType feature = FeatureType.byName(name);
        if (feature == null) {
            throw ERROR(BAD_FEATURE, name);
        }
        CompiledFeature compiledFeature = new CompiledFeature(feature, !collectedTags.isEmpty() || !collectedBlocks.isEmpty(), !collectedFluids.isEmpty());

        for (ResourceLocation rl : collectedTags) {
            List<BlockState> tagBlocks = new ArrayList<>();
            for (Holder<Block> holder : TagTools.getBlocksForTag(rl)) {
                tagBlocks.add(holder.value().defaultBlockState());
            }
            if (dimensionWorldgen) {
                tagBlocks.sort(Comparator.comparing(Tools::getId));
            }
            collectedBlocks.addAll(tagBlocks);
        }
        collectedTags.clear();

        compiledFeature.getBlocks().addAll(collectedBlocks);
        collectedBlocks.clear();
        if (compiledFeature.getBlocks().isEmpty()) {
            compiledFeature.getBlocks().add(Tools.getBlock(new ResourceLocation(DimensionConfig.DEFAULT_BASE_BLOCK.get())).defaultBlockState());
        }

        compiledFeature.getFluids().addAll(collectedFluids);
        collectedFluids.clear();
        if (compiledFeature.getFluids().isEmpty()) {
            compiledFeature.getFluids().add(Tools.getBlock(new ResourceLocation(DimensionConfig.DEFAULT_BASE_FLUID.get())).defaultBlockState());
        }

        features.add(compiledFeature);
    }

    private void handleDimletTerrain(List<ResourceLocation> collectedTags, List<BlockState> collectedBlocks, List<BlockState> collectedFluids, Set<AttributeType> collectedAttributes, String name) throws DescriptorError {
        if (terrainType != null) {
            throw ERROR(ONLY_ONE_TERRAIN);
        }
        terrainType = TerrainType.byName(name);
        if (terrainType == null) {
            throw ERROR(BAD_TERRAIN_TYPE, name);
        }

        if (!collectedTags.isEmpty()) {
            throw ERROR(NO_TAGS);
        }
        if (collectedBlocks.size() > 1) {
            throw ERROR(ONLY_ONE_BLOCK);
        }
        if (collectedBlocks.isEmpty()) {
            baseBlock = Tools.getBlock(new ResourceLocation(DimensionConfig.DEFAULT_BASE_BLOCK.get())).defaultBlockState();
        } else {
            baseBlock = collectedBlocks.iterator().next();
        }
        collectedBlocks.clear();

        attributeTypes.addAll(collectedAttributes);
        collectedAttributes.clear();

        if (collectedFluids.size() > 1) {
            throw ERROR(ONLY_ONE_FLUID, name);
        } else if (collectedFluids.size() == 1) {
            baseLiquid = collectedFluids.get(0);
            collectedFluids.clear();
        }
    }

    public void log(String header) {
        header = "--------------------------------------------------\n" + header;
        header += "\n    TERRAIN: " + terrainType.getName();
        header += "\n    TIME: " + timeType.getName();
        header += "\n    SKY: " + SkyDimletType.getDescription(skyDimletTypes);
        header += "\n    LIQUID: " + Tools.getId(baseLiquid).toString();
        if (baseBlock != null) {
            header += "\n    BLOCK: " + Tools.getId(baseBlock).toString();
        }
        for (AdminDimletType type : adminDimletTypes) {
            header += "\n    ADMIN: " + type.getName();
        }
        for (AttributeType type : attributeTypes) {
            header += "\n    ATTR: " + type.getName();
        }
        header += "\n    BIOME CTRL: " + biomeControllerType.getName();
        for (ResourceLocation biome : biomes) {
            header += "\n        BIOME: " + biome.toString();
        }
        for (TagKey<Biome> category : biomeCategories) {
            header += "\n        CATEGORY: " + category.location().toString();
        }
        for (String structure : structures) {
            header += "\n    STRUCTURE: " + structure;
        }
        for (CompiledFeature feature : features) {
            header += "\n    FEATURE: " + feature.getFeatureType().getName();
            for (BlockState block : feature.getBlocks()) {
                header += "\n        BLOCK: " + Tools.getId(block).toString();
            }
            for (BlockState fluid : feature.getFluids()) {
                header += "\n        LIQUID: " + Tools.getId(fluid).toString();
            }
        }

        header += "\n--------------------------------------------------";
        RFToolsDim.setup.getLogger().info(header);
    }

    public long getSkyDimletTypes() {
        return skyDimletTypes;
    }

    public TimeType getTimeType() {
        return timeType;
    }

    public TerrainType getTerrainType() {
        return terrainType;
    }

    public Set<AttributeType> getAttributeTypes() {
        return attributeTypes;
    }

    public List<String> getStructures() {
        return structures;
    }

    public Set<AdminDimletType> getAdminDimletTypes() {
        return adminDimletTypes;
    }

    public BlockState getBaseLiquid() {
        return baseLiquid;
    }

    public int getCreateCostPerTick() {
        return createCostPerTick;
    }

    public int getActualTickCost() {
        return actualTickCost;
    }

    /**
     * Get the actual cost per tick after accounting for efficiency dimlets
     */
    public int getActualPowerCost() {
        return maintainCostPerTick + (int)(randomizedCostPerTick * DimensionConfig.RANDOMIZED_DIMLET_COST_FACTOR.get());
    }

    public int getMaintainCostPerTick() {
        return maintainCostPerTick;
    }

    public BlockState getBaseBlock() {
        return baseBlock;
    }

    public Set<CompiledFeature> getFeatures() {
        return features;
    }

    public BiomeControllerType getBiomeControllerType() {
        return biomeControllerType;
    }

    public List<ResourceLocation> getBiomes() {
        return biomes;
    }

    public Set<TagKey<Biome>> getBiomeCategories() {
        return biomeCategories;
    }
}
