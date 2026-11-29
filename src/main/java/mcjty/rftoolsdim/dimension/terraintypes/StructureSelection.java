package mcjty.rftoolsdim.dimension.terraintypes;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

public class StructureSelection {

    public static final String DEFAULT = "minecraft:default";
    public static final String NONE = "minecraft:none";

    public static String normalize(String name) {
        boolean tag = name.startsWith("#");
        var id = ResourceLocation.tryParse(tag ? name.substring(1) : name);
        return id == null ? null : (tag ? "#" : "") + id;
    }

    public static boolean isMode(String name) {
        return DEFAULT.equals(name) || NONE.equals(name);
    }

    public static List<Holder<StructureSet>> resolve(List<String> selections, HolderGetter<Structure> structures,
                                                     HolderLookup<StructureSet> sets, Consumer<String> missing) {
        Set<Holder<StructureSet>> enabledSets = new LinkedHashSet<>();
        Set<Holder<Structure>> enabledStructures = new LinkedHashSet<>();
        for (String selection : selections) {
            boolean tagOnly = selection.startsWith("#");
            ResourceLocation id = ResourceLocation.tryParse(tagOnly ? selection.substring(1) : selection);
            var set = sets.get(ResourceKey.create(Registries.STRUCTURE_SET, id));
            var structure = structures.get(ResourceKey.create(Registries.STRUCTURE, id));
            var tag = structures.get(TagKey.create(Registries.STRUCTURE, id));
            if (!tagOnly && set.isPresent()) {
                enabledSets.add(set.get());
            } else if (!tagOnly && structure.isPresent()) {
                enabledStructures.add(structure.get());
            } else if (tag.isPresent() && tag.get().size() > 0) {
                tag.get().forEach(enabledStructures::add);
            } else {
                missing.accept(selection);
            }
        }

        List<Holder<StructureSet>> result = new ArrayList<>(enabledSets);
        for (var set : enabledSets) {
            set.value().structures().forEach(entry -> enabledStructures.remove(entry.structure()));
        }

        Set<Holder<Structure>> withPlacement = new LinkedHashSet<>();
        for (var set : sets.listElements().sorted(Comparator.comparing(holder -> holder.key().location())).toList()) {
            var entries = set.value().structures();
            var selectedEntries = entries.stream().filter(entry -> enabledStructures.contains(entry.structure())).toList();
            if (!selectedEntries.isEmpty()) {
                selectedEntries.forEach(entry -> withPlacement.add(entry.structure()));
                result.add(selectedEntries.size() == entries.size() ? set
                        : Holder.direct(new StructureSet(selectedEntries, set.value().placement())));
            }
        }
        enabledStructures.removeAll(withPlacement);
        for (var structure : enabledStructures) {
            int salt = structure.unwrapKey().orElseThrow().location().hashCode() & Integer.MAX_VALUE;
            var placement = new RandomSpreadStructurePlacement(12, 5, RandomSpreadType.LINEAR, salt);
            result.add(Holder.direct(new StructureSet(structure, placement)));
        }
        return result;
    }
}
