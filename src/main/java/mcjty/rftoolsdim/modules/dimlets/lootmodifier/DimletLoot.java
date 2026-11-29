package mcjty.rftoolsdim.modules.dimlets.lootmodifier;

import mcjty.rftoolsdim.modules.dimlets.data.DimletDictionary;
import mcjty.rftoolsdim.modules.dimlets.data.DimletKey;
import mcjty.rftoolsdim.modules.dimlets.data.DimletRarity;
import mcjty.rftoolsdim.modules.dimlets.data.DimletTools;
import mcjty.rftoolsdim.modules.knowledge.items.LostKnowledgeItem;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import java.util.List;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;

import java.util.Set;

public class DimletLoot {

    private static final ResourceKey<LootTable> ENDERMAN = ResourceKey.create(Registries.LOOT_TABLE, Identifier.withDefaultNamespace("entities/enderman"));
    private static final Set<ResourceKey<LootTable>> CHESTS = Set.of(
            BuiltInLootTables.VILLAGE_CARTOGRAPHER, BuiltInLootTables.VILLAGE_PLAINS_HOUSE,
            BuiltInLootTables.VILLAGE_TOOLSMITH, BuiltInLootTables.DESERT_PYRAMID, BuiltInLootTables.RUINED_PORTAL,
            BuiltInLootTables.SHIPWRECK_TREASURE, BuiltInLootTables.JUNGLE_TEMPLE, BuiltInLootTables.SIMPLE_DUNGEON,
            BuiltInLootTables.ABANDONED_MINESHAFT);
    private static final Set<ResourceKey<LootTable>> RICH_CHESTS = Set.of(
            BuiltInLootTables.STRONGHOLD_LIBRARY, BuiltInLootTables.BASTION_TREASURE, BuiltInLootTables.ANCIENT_CITY,
            BuiltInLootTables.END_CITY_TREASURE, BuiltInLootTables.PILLAGER_OUTPOST, BuiltInLootTables.BURIED_TREASURE,
            BuiltInLootTables.WOODLAND_MANSION);
    private static final DimletLoot ENDERMAN_DROPS = new DimletLoot(.1f, .02f, .002f, 0, .02f, .005f, .0001f, .00001f);
    private static final DimletLoot CHEST_DROPS = new DimletLoot(.05f, .01f, .001f, 0, .02f, .005f, .0001f, .00001f);
    private static final DimletLoot RICH_CHEST_DROPS = new DimletLoot(.1f, .02f, .002f, .001f, .04f, .01f, .0002f, .00002f);

    public static void register() {
        LootTableEvents.MODIFY_DROPS.register((table, context, drops) -> {
            var key = table.unwrapKey().orElse(null);
            if (key == ENDERMAN) {
                ENDERMAN_DROPS.addDrops(drops, context);
            } else if (key != null && CHESTS.contains(key)) {
                CHEST_DROPS.addDrops(drops, context);
            } else if (key != null && RICH_CHESTS.contains(key)) {
                RICH_CHEST_DROPS.addDrops(drops, context);
            }
        });
    }

    private final float commonKnowledgeChance;
    private final float uncommonKnowledgeChance;
    private final float rareKnowledgeChance;
    private final float legendaryKnowledgeChance;
    private final float commonDimletChance;
    private final float uncommonDimletChance;
    private final float rareDimletChance;
    private final float legendaryDimletChance;

    public DimletLoot(float commonKnowledgeChance,
                                float uncommonKnowledgeChance, float rareKnowledgeChance, float legendaryKnowledgeChance,
                                float commonDimletChance, float uncommonDimletChance, float rareDimletChance, float legendaryDimletChance) {
        this.commonKnowledgeChance = commonKnowledgeChance;
        this.uncommonKnowledgeChance = uncommonKnowledgeChance;
        this.rareKnowledgeChance = rareKnowledgeChance;
        this.legendaryKnowledgeChance = legendaryKnowledgeChance;
        this.commonDimletChance = commonDimletChance;
        this.uncommonDimletChance = uncommonDimletChance;
        this.rareDimletChance = rareDimletChance;
        this.legendaryDimletChance = legendaryDimletChance;
    }

    private void addDrops(List<ItemStack> generatedLoot, LootContext context) {
        RandomSource random = context.getRandom();

        spawnKnowledge(generatedLoot, context, random, commonKnowledgeChance, DimletRarity.COMMON);
        spawnKnowledge(generatedLoot, context, random, uncommonKnowledgeChance, DimletRarity.UNCOMMON);
        spawnKnowledge(generatedLoot, context, random, rareKnowledgeChance, DimletRarity.RARE);
        spawnKnowledge(generatedLoot, context, random, legendaryKnowledgeChance, DimletRarity.LEGENDARY);
        spawnDimlet(generatedLoot, context, random, commonDimletChance, DimletRarity.COMMON);
        spawnDimlet(generatedLoot, context, random, uncommonDimletChance, DimletRarity.UNCOMMON);
        spawnDimlet(generatedLoot, context, random, rareDimletChance, DimletRarity.RARE);
        spawnDimlet(generatedLoot, context, random, legendaryDimletChance, DimletRarity.LEGENDARY);

    }

    private void spawnKnowledge(List<ItemStack> generatedLoot, LootContext context, RandomSource random, float chance, DimletRarity rarity) {
        if (random.nextFloat() < chance) {
            ItemStack stack = LostKnowledgeItem.createUnresearchedLostKnowledge(rarity);
            if (!stack.isEmpty()) {
                generatedLoot.add(stack);
            }
        }
    }

    private void spawnDimlet(List<ItemStack> generatedLoot, LootContext context, RandomSource random, float chance, DimletRarity rarity) {
        if (random.nextFloat() < chance) {
            DimletKey key = DimletDictionary.get().getRandomDimlet(rarity, random);
            if (key != null) {
                generatedLoot.add(DimletTools.getDimletStack(key));
            }
        }
    }
}
