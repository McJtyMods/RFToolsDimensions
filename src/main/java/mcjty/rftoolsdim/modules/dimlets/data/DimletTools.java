package mcjty.rftoolsdim.modules.dimlets.data;

import mcjty.lib.varia.Tools;
import mcjty.rftoolsdim.compat.LostCityCompat;
import mcjty.rftoolsdim.dimension.AdminDimletType;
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
import mcjty.rftoolsdim.modules.dimlets.DimletModule;
import mcjty.rftoolsdim.modules.dimlets.items.DimletItem;
import mcjty.rftoolsdim.modules.essences.EssencesModule;
import mcjty.rftoolsdim.modules.essences.blocks.BiomeAbsorberTileEntity;
import mcjty.rftoolsdim.modules.essences.blocks.BlockAbsorberTileEntity;
import mcjty.rftoolsdim.modules.essences.blocks.FluidAbsorberTileEntity;
import mcjty.rftoolsdim.modules.essences.blocks.StructureAbsorberTileEntity;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Objects;

public class DimletTools {

    // Use client side!
    public static String getDimletDescription(ItemStack stack) {
        DimletKey key = getDimletKey(stack);
        if (key == null) {
            return "<Unknown>";
        } else {
            return getReadableName(key);
        }
    }

    // Use client side!
    public static String getDimletRarity(ItemStack stack) {
        DimletKey key = getDimletKey(stack);
        if (key == null) {
            return "<Unknown>";
        } else {
            DimletSettings settings = DimletDictionary.getClient().getSettings(key);
            if (settings != null) {
                DimletRarity rarity = settings.getRarity();
                return rarity.name();
            } else {
                return "<Unknown>";
            }
        }
    }

    // Use client side!
    public static String getDimletCost(ItemStack stack) {
        DimletKey key = getDimletKey(stack);
        if (key == null) {
            return "<Unknown>";
        } else {
            DimletSettings settings = DimletDictionary.getClient().getSettings(key);
            if (settings != null) {
                int createCost = settings.getCreateCost();
                int maintainCost = settings.getMaintainCost();
                int tickCost = settings.getTickCost();
                AttributeType attribute = key.type() == DimletType.ATTRIBUTE ? AttributeType.byName(key.key()) : null;
                String maintain = attribute != null && attribute.isEfficiency() && maintainCost < 0
                        ? maintainCost + "%" : Integer.toString(maintainCost);
                return "C " + createCost + ", M " + maintain + ", T " + tickCost;
            } else {
                return "<Unknown>";
            }
        }
    }

    private static DimletItem getDimletItem(DimletType type) {
        return switch (type) {
            case TERRAIN -> DimletModule.TERRAIN_DIMLET.get();
            case ATTRIBUTE -> DimletModule.ATTRIBUTE_DIMLET.get();
            case BIOME_CONTROLLER -> DimletModule.BIOME_CONTROLLER_DIMLET.get();
            case BIOME_CATEGORY -> DimletModule.BIOME_CATEGORY_DIMLET.get();
            case BIOME -> DimletModule.BIOME_DIMLET.get();
            case FEATURE -> DimletModule.FEATURE_DIMLET.get();
            case STRUCTURE -> DimletModule.STRUCTURE_DIMLET.get();
            case TIME -> DimletModule.TIME_DIMLET.get();
            case BLOCK -> DimletModule.BLOCK_DIMLET.get();
            case TAG -> DimletModule.TAG_DIMLET.get();
            case FLUID -> DimletModule.FLUID_DIMLET.get();
            case DIGIT -> DimletModule.DIGIT_DIMLET.get();
            case ADMIN -> DimletModule.ADMIN_DIMLET.get();
            case SKY -> DimletModule.SKY_DIMLET.get();
            case MOB -> DimletModule.MOB_DIMLET.get();
            case WEATHER -> DimletModule.WEATHER_DIMLET.get();
            case EFFECT -> DimletModule.EFFECT_DIMLET.get();
        };
    }

    private static DimletItem getEmptyDimletItem(DimletType type) {
        return switch (type) {
            case TERRAIN -> DimletModule.EMPTY_TERRAIN_DIMLET.get();
            case ATTRIBUTE -> DimletModule.EMPTY_ATTRIBUTE_DIMLET.get();
            case BIOME_CONTROLLER -> DimletModule.EMPTY_BIOME_CONTROLLER_DIMLET.get();
            case BIOME_CATEGORY -> DimletModule.EMPTY_BIOME_CATEGORY_DIMLET.get();
            case BIOME -> DimletModule.EMPTY_BIOME_DIMLET.get();
            case FEATURE -> DimletModule.EMPTY_FEATURE_DIMLET.get();
            case STRUCTURE -> DimletModule.EMPTY_STRUCTURE_DIMLET.get();
            case TIME -> DimletModule.EMPTY_TIME_DIMLET.get();
            case BLOCK -> DimletModule.EMPTY_BLOCK_DIMLET.get();
            case TAG -> DimletModule.EMPTY_TAG_DIMLET.get();
            case SKY -> DimletModule.EMPTY_SKY_DIMLET.get();
            case MOB -> DimletModule.EMPTY_MOB_DIMLET.get();
            case WEATHER -> DimletModule.EMPTY_WEATHER_DIMLET.get();
            case EFFECT -> DimletModule.EMPTY_EFFECT_DIMLET.get();
            case FLUID -> DimletModule.EMPTY_FLUID_DIMLET.get();
            case DIGIT -> null;
            case ADMIN -> null;
        };
    }

    @Nullable
    public static DimletKey getDimletKey(ItemStack stack) {
        if (stack.getItem() instanceof DimletItem) {
            DimletType type = ((DimletItem) stack.getItem()).getType();
            if (type != null) {
                DimletData data = stack.get(DimletModule.ITEM_DIMLET_DATA);
                if (data != null) {
                    String name = data.name();
                    return new DimletKey(type, name);
                }
            }
        }
        return null;
    }

    @Nonnull
    public static ItemStack getDimletStack(DimletKey key) {
        DimletItem item = getDimletItem(key.type());
        ItemStack stack = new ItemStack(item);
        stack.set(DimletModule.ITEM_DIMLET_DATA, new DimletData(key.key()));
        return stack;
    }

    @Nonnull
    public static ItemStack getEmptyDimletStack(DimletType type) {
        DimletItem item = getEmptyDimletItem(type);
        return new ItemStack(item);
    }

    public static ItemStack getNeededMemoryPart(DimletKey key) {
        return getNeededMemoryPart(DimletDictionary.get().getSettings(key));
    }

    public static ItemStack getNeededMemoryPart(@Nullable DimletSettings settings) {
        if (settings == null) {
            return ItemStack.EMPTY;
        }
        return switch (settings.getRarity()) {
            case COMMON -> new ItemStack(DimletModule.PART_MEMORY_0.get());
            case UNCOMMON -> new ItemStack(DimletModule.PART_MEMORY_1.get());
            case RARE -> new ItemStack(DimletModule.PART_MEMORY_2.get());
            case LEGENDARY -> new ItemStack(DimletModule.PART_MEMORY_3.get());
        };
    }

    public static ItemStack getNeededEnergyPart(DimletKey key) {
        return getNeededEnergyPart(DimletDictionary.get().getSettings(key));
    }

    public static ItemStack getNeededEnergyPart(@Nullable DimletSettings settings) {
        if (settings == null) {
            return ItemStack.EMPTY;
        }
        return switch (settings.getRarity()) {
            case COMMON -> new ItemStack(DimletModule.PART_ENERGY_0.get());
            case UNCOMMON -> new ItemStack(DimletModule.PART_ENERGY_1.get());
            case RARE -> new ItemStack(DimletModule.PART_ENERGY_2.get());
            case LEGENDARY -> new ItemStack(DimletModule.PART_ENERGY_3.get());
        };
    }

    public static ItemStack getNeededEssence(DimletKey key, @Nonnull DimletSettings settings) {
        if (!settings.getEssence().isEmpty()) {
            return settings.getEssence();
        }
        return switch (key.type()) {
            case TERRAIN -> ItemStack.EMPTY;
            case ATTRIBUTE -> ItemStack.EMPTY;
            case BIOME_CONTROLLER -> ItemStack.EMPTY;
            case BIOME_CATEGORY -> ItemStack.EMPTY;
            case BIOME -> new ItemStack(EssencesModule.BIOME_ABSORBER_ITEM.get());
            case FEATURE -> ItemStack.EMPTY;
            case STRUCTURE -> new ItemStack(EssencesModule.STRUCTURE_ABSORBER_ITEM.get());
            case TIME -> ItemStack.EMPTY;
            case BLOCK -> new ItemStack(EssencesModule.BLOCK_ABSORBER_ITEM.get());
            case TAG -> ItemStack.EMPTY;
            case FLUID -> new ItemStack(EssencesModule.FLUID_ABSORBER_ITEM.get());
            case DIGIT -> ItemStack.EMPTY;
            case ADMIN -> ItemStack.EMPTY;
            case SKY, MOB, WEATHER, EFFECT -> ItemStack.EMPTY;
        };
    }


    // Use client side!
    public static String getReadableName(DimletKey dimletKey) {
        return switch (dimletKey.type()) {
            case TERRAIN -> dimletKey.key().toLowerCase();
            case ATTRIBUTE -> dimletKey.key().toLowerCase();
            case BIOME_CONTROLLER -> dimletKey.key().toLowerCase();
            case BIOME_CATEGORY -> dimletKey.key().toLowerCase();
            case BIOME -> getReadableNameBiome(dimletKey);
            case SKY -> dimletKey.key().toLowerCase();
            case MOB, WEATHER, EFFECT -> getRuntimeDimletName(dimletKey.key());
            case FEATURE -> dimletKey.key().toLowerCase();
            case STRUCTURE -> getReadableNameStructure(dimletKey.key());
            case TIME -> dimletKey.key().toLowerCase();
            case BLOCK -> getReadableNameBlock(dimletKey);
            case TAG -> dimletKey.key().toLowerCase();
            case FLUID -> getReadableNameFluid(dimletKey);
            case DIGIT -> dimletKey.key();
            case ADMIN -> dimletKey.key();
        };
    }

    private static String getRuntimeDimletName(String key) {
        int colon = key.indexOf(':');
        return key.substring(colon + 1).replace('_', ' ').replace("@", " ");
    }

    private static String getReadableNameStructure(String key) {
        boolean tag = key.startsWith("#");
        var id = ResourceLocation.tryParse(tag ? key.substring(1) : key);
        return id == null ? key : (tag ? "#" : "") + id.getPath();
    }

    @NotNull
    private static String getReadableNameFluid(DimletKey dimletKey) {
        Fluid fluid = Tools.getFluid(ResourceLocation.parse(dimletKey.key()));
        if (fluid != null) {
            String modName = Tools.getModName(fluid);
            if ("minecraft".equalsIgnoreCase(modName)) {
                return I18n.get(fluid.defaultFluidState().createLegacyBlock().getBlock().getDescriptionId());
            } else {
                return I18n.get(fluid.defaultFluidState().createLegacyBlock().getBlock().getDescriptionId())
                        + " (" + modName + ")";
            }
        }
        return "<Invalid " + dimletKey.key() + ">";
    }

    @NotNull
    private static String getReadableNameBlock(DimletKey dimletKey) {
        Block block = Tools.getBlock(ResourceLocation.parse(dimletKey.key()));
        if (block != null) {
            String modName = Tools.getModName(block);
            if ("minecraft".equalsIgnoreCase(modName)) {
                return I18n.get(block.getDescriptionId());
            } else {
                return I18n.get(block.getDescriptionId()) + " (" + modName + ")";
            }
        }
        return "<Invalid " + dimletKey.key() + ">";
    }

    @NotNull
    private static String getReadableNameBiome(DimletKey dimletKey) {
        ResourceLocation id = ResourceLocation.parse(dimletKey.key());
        String trans = "biome." + id.getNamespace() + "." + id.getPath();
        return I18n.get(trans);
    }

    public static boolean isFullEssence(ItemStack stack, ItemStack desired, String desiredKey) {
        if (ItemStack.isSameItem(stack, desired)) {
            if (stack.getItem() == EssencesModule.BIOME_ABSORBER_ITEM.get()) {
                ResourceLocation biome = BiomeAbsorberTileEntity.getBiome(stack);
                if (Objects.equals(desiredKey, biome == null ? null : biome.toString())) {
                    return BiomeAbsorberTileEntity.getProgress(stack) >= 100;
                }
            } else if (stack.getItem() == EssencesModule.BLOCK_ABSORBER_ITEM.get()) {
                ResourceLocation block = BlockAbsorberTileEntity.getBlock(stack);
                if (Objects.equals(desiredKey, block == null ? null : block.toString())) {
                    return BlockAbsorberTileEntity.getProgress(stack) >= 100;
                }
            } else if (stack.getItem() == EssencesModule.FLUID_ABSORBER_ITEM.get()) {
                ResourceLocation fluid = FluidAbsorberTileEntity.getFluid(stack);
                if (Objects.equals(desiredKey, fluid == null ? null : fluid.toString())) {
                    return FluidAbsorberTileEntity.getProgress(stack) >= 100;
                }
            } else if (stack.getItem() == EssencesModule.STRUCTURE_ABSORBER_ITEM.get()) {
                ResourceLocation structure = StructureAbsorberTileEntity.getStructure(stack);
                return structure != null && structure.equals(ResourceLocation.tryParse(desiredKey))
                        && StructureAbsorberTileEntity.getProgress(stack) >= 100;
            } else {
                return true;
            }
        }
        return false;
    }

    public static boolean isOwnerDimlet(DimletKey dimletKey) {
        return dimletKey != null && dimletKey.type() == DimletType.ADMIN && dimletKey.key().equals(AdminDimletType.OWNER.name().toLowerCase());
    }

    public static boolean isValidDimlet(RegistryAccess access, DimletKey key) {
        String name = key.key();
        ResourceLocation id = ResourceLocation.tryParse(name);
        return switch (key.type()) {
            case BIOME -> id != null && access.registryOrThrow(Registries.BIOME).containsKey(id);
            // The bundled, unqualified categories are legacy selectors.
            case BIOME_CATEGORY -> id != null && (!name.contains(":") || access.registryOrThrow(Registries.BIOME)
                    .getTag(TagKey.create(Registries.BIOME, id)).filter(tag -> tag.size() > 0).isPresent());
            case BLOCK -> id != null && !BuiltInRegistries.BLOCK.get(id).defaultBlockState().isAir();
            case FLUID -> id != null && !BuiltInRegistries.FLUID.get(id).defaultFluidState().createLegacyBlock().isAir();
            case TAG -> id != null && BuiltInRegistries.BLOCK.getTag(TagKey.create(Registries.BLOCK, id))
                    .filter(tag -> tag.size() > 0).isPresent();
            case STRUCTURE -> isValidStructure(access, name);
            case TERRAIN -> TerrainType.byName(name) != null;
            case ATTRIBUTE -> AttributeType.byName(name) != null && (!name.equals("cities") || LostCityCompat.hasLostCities());
            case BIOME_CONTROLLER -> BiomeControllerType.byName(name) != null;
            case TIME -> TimeType.byName(name) != null;
            case FEATURE -> FeatureType.byName(name) != null;
            case SKY -> SkyDimletType.byName(name) != null;
            case MOB -> DimensionMobs.NONE.equals(name) || DimensionMobs.findSpawnableMob(name) != null;
            case WEATHER -> DimensionWeather.byName(name) != null;
            case EFFECT -> DimensionEffect.isValid(name);
            case ADMIN -> AdminDimletType.byName(name) != null;
            case DIGIT -> name.length() == 1 && name.charAt(0) >= '0' && name.charAt(0) <= '9';
        };
    }

    private static boolean isValidStructure(RegistryAccess access, String name) {
        String selection = StructureSelection.normalize(name);
        if (selection == null) {
            return false;
        }
        if (StructureSelection.isMode(selection)) {
            return true;
        }
        boolean tagOnly = selection.startsWith("#");
        ResourceLocation id = ResourceLocation.parse(tagOnly ? selection.substring(1) : selection);
        var structures = access.registryOrThrow(Registries.STRUCTURE);
        return (!tagOnly && (structures.containsKey(id) || access.registryOrThrow(Registries.STRUCTURE_SET).containsKey(id)))
                || structures.getTag(TagKey.create(Registries.STRUCTURE, id)).filter(tag -> tag.size() > 0).isPresent();
    }
}
