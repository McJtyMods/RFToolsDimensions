package mcjty.rftoolsdim.modules.knowledge.data;

import mcjty.lib.worlddata.AbstractWorldData;
import mcjty.rftoolsdim.tools.LegacyDimensionStorage;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/** Keeps the block recipe groups when the set of loaded mods or block tags changes. */
final class BlockKnowledgeData extends AbstractWorldData<BlockKnowledgeData> {

    private static final String NAME = "rftoolsdim:block_knowledge";

    private final Map<String, List<Identifier>> tagsByBlock = new HashMap<>();

    private BlockKnowledgeData() {
    }

    private BlockKnowledgeData(CompoundTag tag) {
        CompoundTag blocks = tag.getCompoundOrEmpty("blocks");
        for (String block : blocks.keySet()) {
            List<Identifier> tags = blocks.getListOrEmpty(block).stream()
                    .map(entry -> Identifier.tryParse(entry.asString().orElse("")))
                    .filter(Objects::nonNull)
                    .toList();
            tagsByBlock.put(block, tags);
        }
    }

    static BlockKnowledgeData get(ServerLevel level) {
        return getData(level, BlockKnowledgeData::new,
                () -> LegacyDimensionStorage.<BlockKnowledgeData>load(level, "rftoolsdim_block_knowledge.dat", BlockKnowledgeData::new, BlockKnowledgeData::new), NAME);
    }

    List<Identifier> getOrAssign(String block, Function<String, List<Identifier>> findTags) {
        return tagsByBlock.computeIfAbsent(block, id -> {
            List<Identifier> tags = findTags.apply(id);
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
