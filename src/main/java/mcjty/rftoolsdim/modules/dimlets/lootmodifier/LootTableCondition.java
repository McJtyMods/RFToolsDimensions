package mcjty.rftoolsdim.modules.dimlets.lootmodifier;

import com.google.common.collect.ImmutableSet;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import java.util.Set;

public record LootTableCondition(Set<Identifier> tables) implements LootItemCondition {

    public static final MapCodec<LootTableCondition> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(Identifier.CODEC.listOf().fieldOf("tables").forGetter(condition -> condition.tables().stream().sorted().toList()))
                    .apply(instance, list -> new LootTableCondition(ImmutableSet.copyOf(list)))
    );

    @Override
    public MapCodec<LootTableCondition> codec() {
        return CODEC;
    }

    @Override
    public boolean test(LootContext lootContext) {
        Identifier table = lootContext.getQueriedLootTableId();
        return tables.contains(table);
    }
}
