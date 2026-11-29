package mcjty.rftoolsdim.dimension.additional;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public class DimensionMobs {

    public static final String NONE = "none";

    public static EntityType<?> findSpawnableMob(String name) {
        ResourceLocation id = ResourceLocation.tryParse(name);
        if (id == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
            return null;
        }
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(id);
        return type.canSummon() && type.getCategory() != MobCategory.MISC ? type : null;
    }
}
