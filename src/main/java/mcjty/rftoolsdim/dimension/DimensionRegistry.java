package mcjty.rftoolsdim.dimension;

import mcjty.rftoolsdim.RFToolsDim;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.loot.LootTable;

public class DimensionRegistry {

    public static final Identifier RFTOOLS_EFFECTS_ID = Identifier.fromNamespaceAndPath(RFToolsDim.MODID, "effects");

    public static final Identifier FIXED_DAY_ID = Identifier.fromNamespaceAndPath(RFToolsDim.MODID, "fixed_day");
    public static final Identifier FIXED_NIGHT_ID = Identifier.fromNamespaceAndPath(RFToolsDim.MODID, "fixed_night");
    public static final Identifier NORMAL_TIME_ID = Identifier.fromNamespaceAndPath(RFToolsDim.MODID, "normal_time");
    public static final Identifier CAVERN_ID = Identifier.fromNamespaceAndPath(RFToolsDim.MODID, "cavern");

    public static final Identifier CAVERN_DAY_ID = Identifier.fromNamespaceAndPath(RFToolsDim.MODID, "cavern_day");
    public static final Identifier CAVERN_NIGHT_ID = Identifier.fromNamespaceAndPath(RFToolsDim.MODID, "cavern_night");

    public static final Identifier HUT_LOOT_ID = Identifier.fromNamespaceAndPath(RFToolsDim.MODID, "hut_loot");
    public static final ResourceKey<LootTable> HUT_LOOT = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(RFToolsDim.MODID, "chests/hut_loot"));
}
