package mcjty.rftoolsdim.modules.knowledge.data;

import mcjty.lib.worlddata.AbstractWorldData;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/** Keeps the block recipe groups when the set of loaded mods or block tags changes. */
final class BlockKnowledgeData extends AbstractWorldData<BlockKnowledgeData> {

    private static final String NAME = "rftoolsdim_block_knowledge";

    private final Map<String, List<ResourceLocation>> tagsByBlock = new HashMap<>();

    private BlockKnowledgeData() {
    }

    private BlockKnowledgeData(CompoundTag tag) {
        CompoundTag blocks = tag.getCompound("blocks");
        for (String block : blocks.getAllKeys()) {
            List<ResourceLocation> tags = blocks.getList(block, Tag.TAG_STRING).stream()
                    .map(entry -> ResourceLocation.tryParse(entry.getAsString()))
                    .filter(Objects::nonNull)
                    .toList();
            tagsByBlock.put(block, tags);
        }
    }

    static BlockKnowledgeData get(ServerLevel level) {
        return getData(level, BlockKnowledgeData::new, BlockKnowledgeData::new, NAME);
    }

    List<ResourceLocation> getOrAssign(String block, Function<String, List<ResourceLocation>> findTags) {
        return tagsByBlock.computeIfAbsent(block, id -> {
            List<ResourceLocation> tags = findTags.apply(id);
            setDirty();
            return tags;
        });
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        CompoundTag blocks = new CompoundTag();
        tagsByBlock.forEach((block, tags) -> {
            ListTag entries = new ListTag();
            tags.forEach(id -> entries.add(StringTag.valueOf(id.toString())));
            blocks.put(block, entries);
        });
        tag.put("blocks", blocks);
        return tag;
    }
}
