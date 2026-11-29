package mcjty.rftoolsdim.dimension.descriptor;

import mcjty.lib.varia.TagTools;
import mcjty.lib.varia.Tools;
import mcjty.rftoolsdim.RFToolsDim;
import mcjty.rftoolsdim.dimension.AdminDimletType;
import mcjty.rftoolsdim.dimension.DimensionConfig;
import mcjty.rftoolsdim.dimension.TimeType;
import mcjty.rftoolsdim.dimension.additional.DimensionEffect;
import mcjty.rftoolsdim.dimension.additional.DimensionMobs;
import mcjty.rftoolsdim.dimension.additional.DimensionWeather;
import mcjty.rftoolsdim.dimension.additional.SkyDimletType;
import mcjty.rftoolsdim.dimension.biomes.BiomeControllerType;
import mcjty.rftoolsdim.dimension.features.FeatureType;
import mcjty.rftoolsdim.dimension.terraintypes.AttributeType;
import mcjty.rftoolsdim.dimension.terraintypes.StructureSelection;
import mcjty.rftoolsdim.dimension.terraintypes.TerrainType;
import mcjty.rftoolsdim.modules.dimlets.data.DimletDictionary;
import mcjty.rftoolsdim.modules.dimlets.data.DimletKey;
import mcjty.rftoolsdim.modules.dimlets.data.DimletSettings;
import mcjty.rftoolsdim.modules.dimlets.data.DimletType;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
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
    private final Set<FeatureType> featureControls = EnumSet.noneOf(FeatureType.class);
    private final Set<EntityType<?>> extraMobs = new LinkedHashSet<>();
    private final Map<Identifier, Integer> mobEffects = new LinkedHashMap<>();
    private DimensionWeather weather = DimensionWeather.DEFAULT;
    private int mobHealthMultiplier = 1;
    private String invalidRuntimeDimlet;
    private final boolean dimensionWorldgen;
    private BiomeControllerType biomeControllerType = null;
    private final Set<TagKey<Biome>> biomeCategories = new HashSet<>();
    private final List<Identifier> biomes = new ArrayList<>();
    private final List<String> structures = new ArrayList<>();
    private long skyDimletTypes = 0;
    private TimeType timeType = null;

    private int createCostPerTick = 0;
    private int maintainCostPerTick = 0;
    private int randomizedCostPerTick = 0;
    private int efficiencyBonus = 0;
    private int actualTickCost = 0;
    private boolean explicitStructures;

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
        efficiencyBonus = 0;
        actualTickCost = 100;       // @todo make configurable

        List<Identifier> collectedTags = new ArrayList<>();
        List<BlockState> collectedBlocks = new ArrayList<>();
        List<BlockState> collectedFluids = new ArrayList<>();
        Set<AttributeType> collectedAttributes = EnumSet.noneOf(AttributeType.class);

        for (DimletKey dimlet : descriptor.getDimlets()) {
            handleDimlet(collectedTags, collectedBlocks, collectedFluids, collectedAttributes, dimlet);
        }
        explicitStructures = !structures.isEmpty();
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
        if (baseBlock != null && !TerrainType.isSuitableBaseBlock(baseBlock)) {
            throw ERROR(UNSUITABLE_BASE_BLOCK, Tools.getId(baseBlock).toString());
        }
        if (invalidRuntimeDimlet != null) {
            throw ERROR(BAD_RUNTIME_DIMLET, invalidRuntimeDimlet);
        }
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
            baseBlock = DimensionConfig.getDefaultBaseBlock();
        }
        if (baseLiquid == null) {
            baseLiquid = DimensionConfig.getDefaultBaseFluid();
        }
    }

    private void handleDimlet(List<Identifier> collectedTags, List<BlockState> collectedBlocks, List<BlockState> collectedFluids, Set<AttributeType> collectedAttributes, DimletKey dimlet) throws DescriptorError {
        DimletSettings settings = DimletDictionary.get().getSettings(dimlet);
        if (settings != null) {
            createCostPerTick += settings.getCreateCost();
            actualTickCost += settings.getTickCost();
            addMaintenanceCost(dimlet, settings.getMaintainCost());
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
                if (type.isRuntimeAttribute()) {
                    attributeTypes.add(type);
                } else {
                    collectedAttributes.add(type);
                }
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
                biomeCategories.add(TagKey.create(Registries.BIOME, Identifier.parse(name)));
                break;
            case BIOME:
                biomes.add(Identifier.parse(name));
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
            case MOB, WEATHER, EFFECT:
                if (!applyRuntimeDimlet(dimlet)) {
                    invalidRuntimeDimlet = name;
                }
                break;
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
                collectedTags.add(Identifier.parse(name));
                break;
            }
            case BLOCK: {
                Block block = Tools.getBlock(Identifier.parse(name));
                if (block == null) {
                    throw ERROR(BAD_BLOCK, name);
                }
                collectedBlocks.add(block.defaultBlockState());
                break;
            }

            case FLUID: {
                Fluid fluid = Tools.getFluid(Identifier.parse(name));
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

    private void handleDimletTerrain(List<Identifier> collectedTags, List<BlockState> collectedBlocks, List<BlockState> collectedFluids, String name) throws DescriptorError {
        FeatureType feature = FeatureType.byName(name);
        if (feature == null) {
            throw ERROR(BAD_FEATURE, name);
        }
        if (feature.isControl()) {
            if (!collectedTags.isEmpty() || !collectedBlocks.isEmpty() || !collectedFluids.isEmpty()) {
                throw ERROR(FEATURE_CONTROL_MODIFIER);
            }
            featureControls.add(feature);
            return;
        }
        CompiledFeature compiledFeature = new CompiledFeature(feature, !collectedTags.isEmpty() || !collectedBlocks.isEmpty(), !collectedFluids.isEmpty());

        for (Identifier rl : collectedTags) {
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
            compiledFeature.getBlocks().add(feature == FeatureType.OREGEN
                    ? Blocks.IRON_ORE.defaultBlockState() : DimensionConfig.getDefaultBaseBlock());
        }

        compiledFeature.getFluids().addAll(collectedFluids);
        collectedFluids.clear();
        if (compiledFeature.getFluids().isEmpty()) {
            compiledFeature.getFluids().add(DimensionConfig.getDefaultBaseFluid());
        }

        features.add(compiledFeature);
    }

    private void handleDimletTerrain(List<Identifier> collectedTags, List<BlockState> collectedBlocks, List<BlockState> collectedFluids, Set<AttributeType> collectedAttributes, String name) throws DescriptorError {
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
            baseBlock = DimensionConfig.getDefaultBaseBlock();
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
        for (Identifier biome : biomes) {
            header += "\n        BIOME: " + biome.toString();
        }
        for (TagKey<Biome> category : biomeCategories) {
            header += "\n        CATEGORY: " + category.location().toString();
        }
        for (String structure : structures) {
            header += "\n    STRUCTURE: " + structure;
        }
        for (FeatureType control : featureControls) {
            header += "\n    FEATURE: " + control.getName();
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

    public boolean hasExplicitStructures() {
        return explicitStructures;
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

    public void applyInjectedDimlet(DimletKey dimlet) {
        if (!applyRuntimeDimlet(dimlet)) {
            return;
        }
        DimletSettings settings = DimletDictionary.get().getSettings(dimlet);
        if (settings != null) {
            addMaintenanceCost(dimlet, settings.getMaintainCost());
        }
    }

    private boolean applyRuntimeDimlet(DimletKey dimlet) {
        String name = dimlet.key();
        switch (dimlet.type()) {
            case MOB -> {
                if (DimensionMobs.NONE.equals(name)) {
                    extraMobs.clear();
                } else {
                    EntityType<?> mob = DimensionMobs.findSpawnableMob(name);
                    if (mob == null) {
                        return false;
                    }
                    extraMobs.add(mob);
                }
            }
            case WEATHER -> {
                DimensionWeather.Preset preset = DimensionWeather.byName(name);
                if (preset == null) {
                    return false;
                }
                weather = weather.apply(preset);
            }
            case EFFECT -> {
                switch (name) {
                    case DimensionEffect.NONE -> {
                        mobEffects.clear();
                        mobHealthMultiplier = 1;
                    }
                    case DimensionEffect.STRONG_MOBS -> mobHealthMultiplier = Math.max(mobHealthMultiplier, 2);
                    case DimensionEffect.BRUTAL_MOBS -> mobHealthMultiplier = 5;
                    default -> {
                        DimensionEffect effect = DimensionEffect.parse(name);
                        if (effect == null) {
                            return false;
                        }
                        mobEffects.merge(effect.id(), effect.amplifier(), Math::max);
                    }
                }
            }
            case ATTRIBUTE -> {
                AttributeType type = AttributeType.byName(name);
                if (type == null || !type.isRuntimeAttribute()) {
                    return false;
                }
                attributeTypes.add(type);
            }
            case SKY -> {
                SkyDimletType type = SkyDimletType.byName(name);
                if (type == null) {
                    return false;
                }
                skyDimletTypes = type.applyInjection(skyDimletTypes);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    public boolean hasRuntimeDimlet(DimletKey dimlet) {
        String name = dimlet.key();
        return switch (dimlet.type()) {
            case MOB -> DimensionMobs.NONE.equals(name) ? extraMobs.isEmpty() : extraMobs.contains(DimensionMobs.findSpawnableMob(name));
            case WEATHER -> weather.equals(weather.apply(DimensionWeather.byName(name)));
            case EFFECT -> switch (name) {
                case DimensionEffect.NONE -> mobEffects.isEmpty() && mobHealthMultiplier == 1;
                case DimensionEffect.STRONG_MOBS -> mobHealthMultiplier >= 2;
                case DimensionEffect.BRUTAL_MOBS -> mobHealthMultiplier >= 5;
                default -> {
                    DimensionEffect effect = DimensionEffect.parse(name);
                    yield effect != null && mobEffects.getOrDefault(effect.id(), -1) >= effect.amplifier();
                }
            };
            default -> false;
        };
    }

    public Set<EntityType<?>> getExtraMobs() {
        return extraMobs;
    }

    public DimensionWeather getWeather() {
        return weather;
    }

    public Map<Identifier, Integer> getMobEffects() {
        return mobEffects;
    }

    public int getMobHealthMultiplier() {
        return mobHealthMultiplier;
    }

    public Set<FeatureType> getFeatureControls() {
        return featureControls;
    }

    private void addMaintenanceCost(DimletKey dimlet, int cost) {
        AttributeType attribute = dimlet.type() == DimletType.ATTRIBUTE ? AttributeType.byName(dimlet.key()) : null;
        if (attribute != null && attribute.isEfficiency() && cost < 0) {
            efficiencyBonus = (int) Math.min(90L, efficiencyBonus - (long) cost);
        } else {
            maintainCostPerTick += cost;
        }
    }

    public int getActualPowerCost() {
        if (adminDimletTypes.contains(AdminDimletType.CHEATER)) {
            return 0;
        }
        int cost = Math.max(0, maintainCostPerTick
                + (int) (randomizedCostPerTick * DimensionConfig.getRandomizedDimletCostFactor()));
        if (efficiencyBonus == 0) {
            return cost;
        }
        return (int) Math.max(Math.min(10, cost), ((long) cost * (100 - efficiencyBonus) + 99) / 100);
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

    public List<Identifier> getBiomes() {
        return biomes;
    }

    public Set<TagKey<Biome>> getBiomeCategories() {
        return biomeCategories;
    }
}
