package mcjty.rftoolsdim.modules.knowledge.data;

import mcjty.lib.varia.TagTools;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

import java.util.HashSet;
import java.util.Set;

public class CommonTags {

    private Set<TagKey<Block>> commonTags = null;

    private void findCommonTags() {
        if (commonTags == null) {
            commonTags = new HashSet<>();
            commonTags.add(BlockTags.SAND);
            commonTags.add(BlockTags.FENCES);
            commonTags.add(TagTools.createBlockTagKey(Identifier.withDefaultNamespace("saplings")));
            commonTags.add(BlockTags.LEAVES);
            commonTags.add(BlockTags.LOGS);
            commonTags.add(BlockTags.RAILS);
            commonTags.add(BlockTags.SLABS);
            commonTags.add(BlockTags.WOOL);
            commonTags.add(BlockTags.WOOL_CARPETS);
            commonTags.add(BlockTags.CROPS);
            commonTags.add(BlockTags.PLANKS);
            commonTags.add(BlockTags.STAIRS);
            commonTags.add(BlockTags.DIRT);
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "glass_blocks")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "glass_panes")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "chests")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "cobblestones")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "netherracks")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "obsidians")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "gravels")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "sandstone_blocks")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "end_stones")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "stones")));

            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "ores")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "ores/coal")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "ores/diamond")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "ores/emerald")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "ores/gold")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "ores/redstone")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "ores/quartz")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "ores/iron")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "ores/lapis")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "ores/copper")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "ores/tin")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "ores/silver")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "ores/manganese")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "ores/platinum")));

            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "storage_blocks/coal")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "storage_blocks/diamond")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "storage_blocks/emerald")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "storage_blocks/gold")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "storage_blocks/redstone")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "storage_blocks/iron")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "storage_blocks/lapis")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "storage_blocks/copper")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "storage_blocks/tin")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "storage_blocks/silver")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "storage_blocks/manganese")));
            commonTags.add(TagTools.createBlockTagKey(Identifier.fromNamespaceAndPath("c", "storage_blocks/platinum")));
        }
    }

    public boolean isCommon(TagKey<Block> id) {
        findCommonTags();
        return commonTags.contains(id);
    }

    public void clear() {
        commonTags = null;
    }
}
