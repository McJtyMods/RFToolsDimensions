package mcjty.rftoolsdim.modules.knowledge.items;

import java.util.ArrayList;
import java.util.function.Consumer;
import net.minecraft.world.item.component.TooltipDisplay;
import mcjty.lib.builder.TooltipBuilder;
import mcjty.lib.tooltips.ITooltipSettings;
import mcjty.lib.varia.LevelTools;
import mcjty.lib.varia.Tools;
import mcjty.rftoolsdim.modules.dimlets.data.DimletKey;
import mcjty.rftoolsdim.modules.dimlets.data.DimletRarity;
import mcjty.rftoolsdim.modules.knowledge.KnowledgeModule;
import mcjty.rftoolsdim.modules.knowledge.data.KnowledgeKey;
import mcjty.rftoolsdim.modules.knowledge.data.KnowledgeManager;
import mcjty.rftoolsdim.modules.knowledge.data.LostKnowledgeData;
import mcjty.lib.gui.ManualEntry;
import mcjty.rftoolsbase.tools.ManualHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import mcjty.lib.varia.Lazy;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

import static mcjty.lib.builder.TooltipBuilder.*;

public class LostKnowledgeItem extends Item implements ITooltipSettings {

    private final Lazy<TooltipBuilder> tooltipBuilder = Lazy.of(() -> new TooltipBuilder()
            .info(key("message.rftoolsdim.shiftmessage"))
            .infoShift(header(), gold(),
                    parameter("pattern", this::getPatternString),
                    parameter("reason", s -> getReasonString(s) != null, LostKnowledgeItem::getReasonString)));

    private final DimletRarity rarity;

    @Nullable
    public static String getReasonString(ItemStack stack) {
        LostKnowledgeData data = stack.get(KnowledgeModule.ITEM_LOST_KNOWLEDGE_DATA.get());
        if (data != null) {
            return data.reason();
        }
        return null;
    }

    private String getPatternString(ItemStack stack) {
        LostKnowledgeData data = stack.get(KnowledgeModule.ITEM_LOST_KNOWLEDGE_DATA.get());
        if (data != null) {
            String pattern = data.pattern();
            KnowledgeKey kkey = KnowledgeKey.create(pattern);
            return kkey.rarity().name().toLowerCase() + " " + kkey.type().name().toLowerCase();
        }
        return "<Unknown>";
    }

    public LostKnowledgeItem(Item.Properties properties, DimletRarity rarity) {
        super(properties);
        this.rarity = rarity;
    }

    public DimletRarity getRarity() {
        return rarity;
    }

    @Nullable
    public static KnowledgeKey getKnowledgeKey(ItemStack stack) {
        LostKnowledgeData data = stack.get(KnowledgeModule.ITEM_LOST_KNOWLEDGE_DATA.get());
        if (data != null) {
            String pattern = data.pattern();
            return KnowledgeKey.create(pattern);
        }
        return null;
    }

    @Override
    public void appendHoverText(@Nonnull ItemStack itemStack, TooltipContext context, TooltipDisplay display, @Nonnull Consumer<Component> tooltipConsumer, @Nonnull TooltipFlag flags) {
        super.appendHoverText(itemStack, context, display, tooltipConsumer, flags);
        List<Component> list = new ArrayList<>();
        tooltipBuilder.get().makeTooltip(Tools.getId(this), itemStack, list, flags);
        list.forEach(tooltipConsumer);
    }

    public static ItemStack createUnresearchedLostKnowledge(DimletRarity rarity) {
        return switch (rarity) {
            case COMMON -> new ItemStack(KnowledgeModule.COMMON_LOST_KNOWLEDGE.get());
            case UNCOMMON -> new ItemStack(KnowledgeModule.UNCOMMON_LOST_KNOWLEDGE.get());
            case RARE -> new ItemStack(KnowledgeModule.RARE_LOST_KNOWLEDGE.get());
            case LEGENDARY -> new ItemStack(KnowledgeModule.LEGENDARY_LOST_KNOWLEDGE.get());
        };
    }

    public static ItemStack createLostKnowledge(Level world, DimletKey key) {
        ServerLevel overworld = LevelTools.getOverworld(world);
        KnowledgeManager knowledge = KnowledgeManager.get();
        KnowledgeKey kkey = knowledge.getKnowledgeKey(overworld, key);
        if (kkey == null) {
            return ItemStack.EMPTY;
        }
        return createLostKnowledgeStack(kkey, knowledge.getKnowledgeSetReason(overworld, key));
    }

    public static ItemStack createRandomLostKnowledge(Level world, DimletRarity rarity, RandomSource random) {
        List<KnowledgeKey> patterns = KnowledgeManager.get().getKnownPatterns(world, rarity);
        if (patterns.isEmpty()) {
            return ItemStack.EMPTY;
        }
        KnowledgeKey kkey = patterns.get(random.nextInt(patterns.size()));
        return createLostKnowledgeStack(kkey, KnowledgeManager.get().getReason(world, kkey));
    }

    private static ItemStack createLostKnowledgeStack(KnowledgeKey kkey, @Nullable String reason) {
        LostKnowledgeItem item = getKnowledgeItem(kkey.rarity());
        ItemStack result = new ItemStack(item);
        result.set(KnowledgeModule.ITEM_LOST_KNOWLEDGE_DATA.get(), new LostKnowledgeData(kkey.serialize(), reason));
        return result;
    }

    private static LostKnowledgeItem getKnowledgeItem(DimletRarity rarity) {
        KnowledgeModule.COMMON_LOST_KNOWLEDGE.get();
        return switch (rarity) {
            case COMMON -> KnowledgeModule.COMMON_LOST_KNOWLEDGE.get();
            case UNCOMMON -> KnowledgeModule.UNCOMMON_LOST_KNOWLEDGE.get();
            case RARE -> KnowledgeModule.RARE_LOST_KNOWLEDGE.get();
            case LEGENDARY -> KnowledgeModule.LEGENDARY_LOST_KNOWLEDGE.get();
        };
    }

    @Override
    public ManualEntry getManualEntry() {
        return ManualHelper.create("rftoolsdim:dimlets/lost_knowledge");
    }

}
