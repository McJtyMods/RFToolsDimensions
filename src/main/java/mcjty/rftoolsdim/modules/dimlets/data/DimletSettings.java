package mcjty.rftoolsdim.modules.dimlets.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import mcjty.lib.network.NetworkTools;
import mcjty.lib.varia.JSonTools;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

public class DimletSettings {

    private final DimletRarity rarity;
    private final int createCost;
    private final int maintainCost;
    private final int tickCost;
    private final boolean worldgen;
    private final boolean dimlet;
    private final ItemStack essence;

    private DimletSettings(Builder builder) {
        this.rarity = builder.rarity;
        this.createCost = builder.createCost;
        this.maintainCost = builder.maintainCost;
        this.tickCost = builder.tickCost;
        this.worldgen = builder.worldgen;
        this.dimlet = builder.dimlet;
        this.essence = builder.essence;
        if (rarity == null) {
            throw new IllegalStateException("Dimlet without rarity!");
        }
    }

    public DimletSettings(RegistryFriendlyByteBuf buf) {
        rarity = DimletRarity.values()[buf.readInt()];
        createCost = buf.readInt();
        maintainCost = buf.readInt();
        tickCost = buf.readInt();
        worldgen = buf.readBoolean();
        dimlet = buf.readBoolean();
        essence = NetworkTools.readItemStack(buf);
    }

    public void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeInt(rarity.ordinal());
        buf.writeInt(createCost);
        buf.writeInt(maintainCost);
        buf.writeInt(tickCost);
        buf.writeBoolean(worldgen);
        buf.writeBoolean(dimlet);
        NetworkTools.writeItemStack(buf, essence);
    }

    public void buildElement(JsonObject jsonObject) {
        if (rarity != null) {
            jsonObject.add("rarity", new JsonPrimitive(rarity.name().toLowerCase()));
        }
        jsonObject.add("create", new JsonPrimitive(createCost));
        jsonObject.add("maintain", new JsonPrimitive(maintainCost));
        jsonObject.add("ticks", new JsonPrimitive(tickCost));
        jsonObject.add("worldgen", new JsonPrimitive(worldgen));
        jsonObject.add("dimlet", new JsonPrimitive(dimlet));
        if (!essence.isEmpty()) {
            JsonElement json = JSonTools.itemStackToJson(essence);
            jsonObject.add("essence", json);
        }

    }

    public static DimletSettings parse(RegistryAccess access, JsonObject entry) {
        String name = DimletPackages.requireString(entry, "rarity");
        DimletRarity rarity = DimletRarity.byName(name.toLowerCase(Locale.ROOT));
        if (rarity == null) {
            throw new JsonParseException("Unknown rarity '" + name + "'");
        }
        Builder builder = new Builder()
                .rarity(rarity)
                .createCost(readInt(entry, "create", 0))
                .maintainCost(readInt(entry, "maintain", 0))
                .tickCost(readInt(entry, "ticks", 0))
                .worldgen(readBoolean(entry, "worldgen"))
                .dimlet(readBoolean(entry, "dimlet"));
        if (entry.has("essence")) {
            builder.essence(readEssence(access, entry.get("essence").getAsJsonObject()));
        }
        return builder.build();
    }

    private static int readInt(JsonObject entry, String field, int fallback) {
        JsonElement value = entry.get(field);
        if (value == null) {
            return fallback;
        }
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
            try {
                return value.getAsBigDecimal().intValueExact();
            } catch (ArithmeticException e) {
                throw new JsonParseException("Expected a 32-bit integer for '" + field + "'");
            }
        }
        throw new JsonParseException("Expected an integer for '" + field + "'");
    }

    private static boolean readBoolean(JsonObject entry, String field) {
        JsonElement value = entry.get(field);
        if (value == null) {
            return false;
        }
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
            throw new JsonParseException("Expected true or false for '" + field + "'");
        }
        return value.getAsBoolean();
    }

    private static ItemStack readEssence(RegistryAccess access, JsonObject essence) {
        ItemStack stack = ItemStack.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, access), essence)
                .getOrThrow(error -> new JsonParseException("Invalid essence: " + error));
        if (stack.isEmpty() || stack.getCount() > stack.getMaxStackSize()) {
            throw new JsonParseException("Invalid essence stack size or item");
        }
        return stack;
    }

    public ItemStack getEssence() {
        return essence;
    }

    public DimletRarity getRarity() {
        return rarity;
    }

    public int getCreateCost() {
        return createCost;
    }

    public int getMaintainCost() {
        return maintainCost;
    }

    public int getTickCost() {
        return tickCost;
    }

    public boolean isWorldgen() {
        return worldgen;
    }

    public boolean isDimlet() {
        return dimlet;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static DimletSettings.Builder create(DimletRarity rarity, int createCost, int maintainCost, int tickCost) {
        return builder()
                .rarity(rarity)
                .createCost(createCost)
                .maintainCost(maintainCost)
                .tickCost(tickCost)
                .worldgen(true)
                .dimlet(true);
    }

    public static class Builder {
        private DimletRarity rarity;
        private Integer createCost;
        private Integer maintainCost;
        private Integer tickCost;
        private Boolean worldgen;
        private Boolean dimlet;
        private ItemStack essence = ItemStack.EMPTY;

        private Builder() {

        }

        public Builder complete() {
            if (rarity == null) {
                rarity = DimletRarity.COMMON;
            }
            if (createCost == null) {
                createCost = 1;
            }
            if (maintainCost == null) {
                maintainCost = 1;
            }
            if (tickCost == null) {
                tickCost = 1;
            }
            if (worldgen == null) {
                worldgen = false;
            }
            if (dimlet == null) {
                dimlet = false;
            }
            return this;
        }

        public Builder essence(ItemStack stack) {
            this.essence = stack;
            return this;
        }

        public Builder rarity(DimletRarity rarity) {
            this.rarity = rarity;
            return this;
        }

        public Builder createCost(int createCost) {
            this.createCost = createCost;
            return this;
        }

        public Builder maintainCost(int maintainCost) {
            this.maintainCost = maintainCost;
            return this;
        }

        public Builder tickCost(int tickCost) {
            this.tickCost = tickCost;
            return this;
        }

        public Builder worldgen(boolean worldgen) {
            this.worldgen = worldgen;
            return this;
        }

        public Builder dimlet(boolean dimlet) {
            this.dimlet = dimlet;
            return this;
        }

        public DimletSettings build() {
            return new DimletSettings(this);
        }

    }

}
