package mcjty.rftoolsdim.modules.knowledge.data;

import mcjty.lib.varia.LevelTools;
import mcjty.rftoolsdim.RFToolsDim;
import mcjty.rftoolsdim.dimension.TimeType;
import mcjty.rftoolsdim.dimension.additional.SkyDimletType;
import mcjty.rftoolsdim.dimension.biomes.BiomeControllerType;
import mcjty.rftoolsdim.dimension.features.FeatureType;
import mcjty.rftoolsdim.dimension.terraintypes.AttributeType;
import mcjty.rftoolsdim.dimension.terraintypes.TerrainType;
import mcjty.rftoolsdim.modules.dimlets.DimletModule;
import mcjty.rftoolsdim.modules.dimlets.data.DimletDictionary;
import mcjty.rftoolsdim.modules.dimlets.data.DimletKey;
import mcjty.rftoolsdim.modules.dimlets.data.DimletRarity;
import mcjty.rftoolsdim.modules.dimlets.data.DimletSettings;
import mcjty.rftoolsdim.modules.dimlets.data.DimletType;
import mcjty.rftoolsdim.setup.Registration;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.CommonLevelAccessor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;

import javax.annotation.Nullable;
import java.util.*;

import static mcjty.rftoolsdim.modules.knowledge.data.PatternBuilder.*;

public class KnowledgeManager {

    private long worldSeed = -1;    // To validate that the patterns are still ok

    // All patterns by knowledge key
    private Map<KnowledgeKey, DimletPattern> patterns = null;
    // All patterns that are actually used by dimlets
    private final Map<DimletRarity, List<KnowledgeKey>> knownPatterns = new HashMap<>();
    // All patterns with their corresponding reason (if any)
    private final Map<KnowledgeKey, String> keyReasons = new HashMap<>();

    private static final KnowledgeManager INSTANCE = new KnowledgeManager(DimletDictionary.get());
    private static final KnowledgeManager CLIENT = new KnowledgeManager(DimletDictionary.getClient());

    private final DimletDictionary dictionary;
    private final Map<TagKey<Block>, Integer> blockTagScores = new HashMap<>();
    private final Map<String, ResourceLocation> clientBlockKnowledgeTags = new HashMap<>();
    private final Map<DimletKey, KnowledgeKey> knowledgeKeys = new HashMap<>();
    private final Map<DimletRarity, Map<String, Set<KnowledgeKey>>> legacyBlockKeys = new EnumMap<>(DimletRarity.class);

    private final CommonTags commonTags = new CommonTags();

    private KnowledgeManager(DimletDictionary dictionary) {
        this.dictionary = dictionary;
    }

    public static KnowledgeManager getClient() {
        return CLIENT;
    }

    public static KnowledgeManager get() {
        return INSTANCE;
    }

    public void clear() {
        clearCatalog();
        clientBlockKnowledgeTags.clear();
        patterns = null;
        worldSeed = -1;
    }

    public void clearCatalog() {
        blockTagScores.clear();
        knowledgeKeys.clear();
        legacyBlockKeys.clear();
        keyReasons.clear();
        knownPatterns.clear();
    }

    public void initializeBlockKnowledge(ServerLevel overworld) {
        BlockKnowledgeData data = BlockKnowledgeData.get(overworld);
        for (DimletKey key : dictionary.getDimlets()) {
            if (key.type() == DimletType.BLOCK) {
                data.getOrAssign(key.key(), this::findBlockKnowledgeTags);
            }
        }
    }

    public void receiveBlockKnowledgeTags(Map<String, ResourceLocation> tags) {
        clientBlockKnowledgeTags.putAll(tags);
        knowledgeKeys.clear();
    }

    private void resolve(long seed) {
        if (seed != worldSeed || patterns == null) {
            worldSeed = seed;
            patterns = RandomPatternCreator.createRandomPatterns(seed);
        }
    }

    public static ItemStack getPatternItem(char p) {
        return switch (p) {
            case EMPTY -> ItemStack.EMPTY;
            case SHARD -> new ItemStack(Registration.DIMENSIONAL_SHARD.get());
            case LEV0 -> new ItemStack(DimletModule.COMMON_ESSENCE.get());
            case LEV1 -> new ItemStack(DimletModule.RARE_ESSENCE.get());
            case LEV2 -> new ItemStack(DimletModule.LEGENDARY_ESSENCE.get());
            default -> ItemStack.EMPTY;
        };
    }

    public static char getPatternChar(ItemStack stack) {
        if (stack.isEmpty()) {
            return EMPTY;
        }
        Item item = stack.getItem();
        if (item == Registration.DIMENSIONAL_SHARD.get()) {
            return SHARD;
        }
        if (item == DimletModule.COMMON_ESSENCE.get()) {
            return LEV0;
        }
        if (item == DimletModule.RARE_ESSENCE.get()) {
            return LEV1;
        }
        if (item == DimletModule.LEGENDARY_ESSENCE.get()) {
            return LEV2;
        }
        return EMPTY;
    }

    @Nullable
    public String getKnowledgeSetReason(CommonLevelAccessor level, DimletKey key) {
        return switch (key.type()) {
            case TERRAIN -> null;
            case ATTRIBUTE -> null;
            case BIOME_CONTROLLER -> null;
            case BIOME_CATEGORY -> null;
            case BIOME -> getReasonBiome(level, key);
            case STRUCTURE -> key.key();
            case FEATURE -> null;
            case SKY, MOB, WEATHER, EFFECT -> null;
            case TIME -> null;
            case DIGIT -> null;
            case ADMIN -> null;
            case BLOCK -> getReasonBlock(level, key);
            case TAG -> ResourceLocation.parse(key.key()).getPath();
            case FLUID -> ResourceLocation.parse(key.key()).getNamespace();
        };
    }

    @Nullable
    private String getReasonBiome(CommonLevelAccessor level, DimletKey key) {
        ResourceLocation rl = ResourceLocation.parse(key.key());
        Biome biome = level.registryAccess().registryOrThrow(Registries.BIOME).get(rl);
        if (biome != null) {
            return getMostImportantIsTag(level, rl);
        }
        return null;
    }

    @Nullable
    private String getMostImportantIsTag(CommonLevelAccessor level, ResourceLocation rl) {
        return level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(ResourceKey.create(Registries.BIOME, rl))
                .tags()
                .filter(t -> t.location().getPath().startsWith("is_"))
                .sorted(Comparator.comparing(o -> o.location().getPath()))
                .findFirst()
                .map(k -> k.location().toString())
                .orElse(null);
    }

    @Nullable
    private String getReasonBlock(CommonLevelAccessor level, DimletKey key) {
        ResourceLocation tag = getBlockKnowledgeTag(level, key);
        return tag == null ? null : tag.toString();
    }

    private KnowledgeSet getKnowledgeSet(CommonLevelAccessor level, DimletKey key) {
        return switch (key.type()) {
            case TERRAIN -> TerrainType.byName(key.key()).getSet();
            case ATTRIBUTE -> AttributeType.byName(key.key()).getSet();
            case BIOME_CONTROLLER -> BiomeControllerType.byName(key.key()).getSet();
            case BIOME_CATEGORY -> getBiomeCategoryKnowledgeSet(key);
            case BIOME -> getBiomeKnowledgeSet(level, key);
            case STRUCTURE -> getStructureKnowledgeSet(key);
            case FEATURE -> FeatureType.byName(key.key()).getSet();
            case TIME -> TimeType.byName(key.key()).getSet();
            case BLOCK -> getBlockKnowledgeSet(level, key);
            case TAG -> getTagKnowledgeSet(key);
            case SKY -> getSkyKnowledgeSet(key);
            case MOB, WEATHER, EFFECT -> setForHash(key.key().hashCode());
            case FLUID -> getFluidKnowledgeSet(key);
            case DIGIT -> KnowledgeSet.SET1;
            case ADMIN -> KnowledgeSet.SET1;
        };
    }

    private KnowledgeSet getSkyKnowledgeSet(DimletKey key) {
        SkyDimletType skyType = SkyDimletType.byName(key.key());
        if (skyType == null) {
            return KnowledgeSet.SET1;
        }
        return skyType.getKnowledgeSet();
    }

    private KnowledgeSet getFluidKnowledgeSet(DimletKey key) {
        return setForHash(ResourceLocation.parse(key.key()).getNamespace().hashCode());
    }

    private KnowledgeSet getBiomeCategoryKnowledgeSet(DimletKey key) {
        // @todo 1.19 is this a good way?
        return setForHash(key.key().hashCode());
//        Biome.BiomeCategory category = Biome.BiomeCategory.byName(key.key());
//        return KnowledgeSet.values()[category.ordinal() % KnowledgeSet.values().length];
    }

    /// Create a knowledge set based on the most important tag for a given block
    private KnowledgeSet getTagKnowledgeSet(DimletKey key) {
        // These tag dimlets kept their recipes when NeoForge renamed the tags.
        String recipeTag = switch (key.key()) {
            case "c:ores" -> "forge:ores";
            case "c:glass_blocks" -> "forge:glass";
            default -> key.key();
        };
        return setForHash(ResourceLocation.parse(recipeTag).hashCode());
    }

    private KnowledgeSet getBlockKnowledgeSet(CommonLevelAccessor level, DimletKey key) {
        ResourceLocation tag = getBlockKnowledgeTag(level, key);
        return tag == null ? KnowledgeSet.SET1 : setForHash(tag.hashCode());
    }

    @Nullable
    public ResourceLocation getBlockKnowledgeTag(CommonLevelAccessor level, DimletKey key) {
        if (level instanceof ServerLevel serverLevel) {
            List<ResourceLocation> tags = BlockKnowledgeData.get(serverLevel).getOrAssign(key.key(), this::findBlockKnowledgeTags);
            return tags.isEmpty() ? null : tags.get(0);
        }
        return clientBlockKnowledgeTags.get(key.key());
    }

    // Save tied tags too, so knowledge from older versions can still unlock its recipe groups.
    private List<ResourceLocation> findBlockKnowledgeTags(String id) {
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
        List<ResourceLocation> best = new ArrayList<>();
        int bestScore = -1;
        for (TagKey<Block> tag : block.builtInRegistryHolder().tags().toList()) {
            int score = scoreBlockTag(tag);
            if (score > bestScore) {
                best.clear();
                bestScore = score;
            }
            if (score == bestScore) {
                best.add(tag.location());
            }
        }
        best.sort(Comparator.naturalOrder());
        return List.copyOf(best);
    }

    private int scoreBlockTag(TagKey<Block> tag) {
        return blockTagScores.computeIfAbsent(tag,
                id -> BuiltInRegistries.BLOCK.getTag(id).map(blocks -> blocks.size()).orElse(0) + (commonTags.isCommon(id) ? 10 : 0));
    }

    private KnowledgeSet getStructureKnowledgeSet(DimletKey key) {
        String name = key.key();
        if (name.startsWith("#")) {
            return setForHash(name.hashCode());
        }
        return setForHash(ResourceLocation.parse(name).hashCode());
    }

    private KnowledgeSet setForHash(int hash) {
        KnowledgeSet[] sets = KnowledgeSet.values();
        return sets[(int) (Math.abs((long) hash) % sets.length)];
    }

    // Older knowledge saved the tag path as a hint. Include tags that tied for the best score.
    public Set<KnowledgeKey> getLegacyBlockKeys(Level level, DimletRarity rarity, String tagPath) {
        return legacyBlockKeys.computeIfAbsent(rarity, ignored -> new HashMap<>())
                .computeIfAbsent(tagPath, path -> findLegacyBlockKeys(LevelTools.getOverworld(level), rarity, path));
    }

    private Set<KnowledgeKey> findLegacyBlockKeys(ServerLevel overworld, DimletRarity rarity, String tagPath) {
        BlockKnowledgeData data = BlockKnowledgeData.get(overworld);
        Set<KnowledgeKey> keys = new HashSet<>();
        for (DimletKey dimlet : dictionary.getDimlets()) {
            if (dimlet.type() != DimletType.BLOCK || dictionary.getSettings(dimlet).getRarity() != rarity) {
                continue;
            }
            List<ResourceLocation> tags = data.getOrAssign(dimlet.key(), this::findBlockKnowledgeTags);
            if (tags.stream().anyMatch(tag -> tag.getPath().equals(tagPath))) {
                keys.add(getKnowledgeKey(overworld, dimlet));
            }
        }
        return Set.copyOf(keys);
    }

    /// Create a knowledge set based on the category of a biome
    private KnowledgeSet getBiomeKnowledgeSet(CommonLevelAccessor level, DimletKey key) {
        ResourceLocation rl = ResourceLocation.parse(key.key());
        Biome biome = level.registryAccess().registryOrThrow(Registries.BIOME).get(rl);
        if (biome == null) {
            RFToolsDim.setup.getLogger().error("Biome '" + key.key() + "' is missing!");
            return KnowledgeSet.SET1;
        }
        // @todo 1.19 is this right?
        return setForHash(key.key().hashCode());
//        Biome.BiomeCategory category = Biome.getBiomeCategory(Holder.direct(biome));
//        return KnowledgeSet.values()[category.ordinal() % KnowledgeSet.values().length];
    }

    @Nullable
    public KnowledgeKey getKnowledgeKey(CommonLevelAccessor level, DimletKey key) {
        return knowledgeKeys.computeIfAbsent(key, dimlet -> {
            DimletSettings settings = dictionary.getSettings(dimlet);
            return settings == null ? null : new KnowledgeKey(dimlet.type(), settings.getRarity(), getKnowledgeSet(level, dimlet));
        });
    }

    @Nullable
    public DimletPattern getPattern(CommonLevelAccessor level, long seed, DimletKey key) {
        KnowledgeKey kkey = getKnowledgeKey(level, key);
        if (kkey == null) {
            return null;
        }
        resolve(seed);
        return patterns.get(kkey);
    }

    @Nullable
    public String getReason(Level world, KnowledgeKey key) {
        getKnownPatterns(world, key.rarity());
        return keyReasons.get(key);
    }

    public List<KnowledgeKey> getKnownPatterns(Level world, DimletRarity rarity) {
        return knownPatterns.computeIfAbsent(rarity, ignored -> {
            ServerLevel overworld = LevelTools.getOverworld(world);
            Set<KnowledgeKey> distinct = new LinkedHashSet<>();
            for (DimletKey key : dictionary.getDimlets().stream().sorted().toList()) {
                DimletSettings settings = dictionary.getSettings(key);
                if (!key.type().usesKnowledgeSystem() || settings.getRarity() != rarity) {
                    continue;
                }
                KnowledgeKey kkey = getKnowledgeKey(overworld, key);
                distinct.add(kkey);
                if (!keyReasons.containsKey(kkey)) {
                    String reason = getKnowledgeSetReason(overworld, key);
                    if (reason != null) {
                        keyReasons.put(kkey, reason);
                    }
                }
            }
            RFToolsDim.setup.getLogger().info("Patterns for rarity {}: {}", rarity.name(), distinct.size());
            return List.copyOf(distinct);
        });
    }
}
