package mcjty.rftoolsdim.modules.dimlets.lootmodifier;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import mcjty.rftoolsdim.modules.dimlets.data.DimletDictionary;
import mcjty.rftoolsdim.modules.dimlets.data.DimletKey;
import mcjty.rftoolsdim.modules.dimlets.data.DimletRarity;
import mcjty.rftoolsdim.modules.dimlets.data.DimletTools;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Holder;
import net.minecraft.world.level.storage.loot.LootContext;
import java.util.Optional;
import net.minecraft.world.level.storage.loot.entries.SingleEntryContainerBase;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import java.util.Locale;
import java.util.function.Consumer;

public class DimletLootEntry extends SingleEntryContainerBase {

    public static final MapCodec<DimletLootEntry> CODEC = RecordCodecBuilder.mapCodec(
            instance -> uniformFields(instance)
                    .and(rarityCodec().fieldOf("rarity").forGetter(DimletLootEntry::getRarity))
                    .apply(instance, DimletLootEntry::new)
    );

    private final DimletRarity rarity;


    private DimletLootEntry(int weightIn, int qualityIn, Optional<Holder<LootItemCondition>> conditionsIn, Optional<Holder<LootItemFunction>> functionsIn, DimletRarity rarity) {
        super(weightIn, qualityIn, conditionsIn, functionsIn);
        this.rarity = rarity;
    }

    @Override
    protected void createItemStack(Consumer<ItemStack> stackConsumer, LootContext context) {
        DimletKey dimlet = DimletDictionary.get().getRandomDimlet(rarity, context.getRandom());
        if (dimlet != null) {
            stackConsumer.accept(DimletTools.getDimletStack(dimlet));
        }
    }

    public DimletRarity getRarity() {
        return rarity;
    }

    public MapCodec<DimletLootEntry> codec() {
        return CODEC;
    }

    public static SingleEntryContainerBase.Builder<?> builder(DimletRarity rarity) {
        return simpleBuilder((weight, quality, conditions, functions) -> new DimletLootEntry(weight, quality, conditions, functions, rarity));
    }

    private static Codec<DimletRarity> rarityCodec() {
        return Codec.STRING.comapFlatMap(name -> {
            DimletRarity rarity = DimletRarity.byName(name);
            return rarity != null ? DataResult.success(rarity) : DataResult.error(() -> "Unknown rarity '" + name + "'");
        }, rarity -> rarity.name().toLowerCase(Locale.ROOT));
    }
}
