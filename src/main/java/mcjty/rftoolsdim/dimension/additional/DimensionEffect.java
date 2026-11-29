package mcjty.rftoolsdim.dimension.additional;

import mcjty.rftoolsdim.RFToolsDim;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.Map;

public record DimensionEffect(ResourceLocation id, int amplifier) {

    public static final String NONE = "none";
    public static final String STRONG_MOBS = "strong_mobs";
    public static final String BRUTAL_MOBS = "brutal_mobs";
    private static final ResourceLocation STRONG_MOBS_ID = ResourceLocation.fromNamespaceAndPath(RFToolsDim.MODID, "strong_mobs");

    public static boolean isValid(String name) {
        return NONE.equals(name) || STRONG_MOBS.equals(name) || BRUTAL_MOBS.equals(name) || parse(name) != null;
    }

    public static DimensionEffect parse(String name) {
        int separator = name.indexOf('@');
        ResourceLocation id = ResourceLocation.tryParse(separator < 0 ? name : name.substring(0, separator));
        if (id == null || !BuiltInRegistries.MOB_EFFECT.containsKey(id)) {
            return null;
        }
        if (separator < 0) {
            return new DimensionEffect(id, 0);
        }
        try {
            int level = Integer.parseInt(name.substring(separator + 1));
            return level >= 1 && level <= 4 ? new DimensionEffect(id, level - 1) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static void applyPlayerEffects(ServerPlayer player, Map<ResourceLocation, Integer> effects, boolean pulse) {
        for (var entry : effects.entrySet()) {
            var effect = BuiltInRegistries.MOB_EFFECT.getHolder(ResourceKey.create(Registries.MOB_EFFECT, entry.getKey())).orElse(null);
            if (effect == null) {
                continue;
            }
            int amplifier = entry.getValue();
            if (effect.value().isInstantenous()) {
                if (pulse) {
                    player.addEffect(new MobEffectInstance(effect, 1, amplifier, true, true));
                }
            } else {
                MobEffectInstance active = player.getEffect(effect);
                if (active == null || active.getAmplifier() < amplifier
                        || active.getAmplifier() == amplifier && !active.isInfiniteDuration() && active.getDuration() < 15) {
                    player.addEffect(new MobEffectInstance(effect, 80, amplifier, true, true));
                }
            }
        }
    }

    public static void strengthenMob(Mob mob, int multiplier) {
        if (multiplier <= 1) {
            return;
        }
        var health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health != null && health.getModifier(STRONG_MOBS_ID) == null) {
            health.addPermanentModifier(new AttributeModifier(STRONG_MOBS_ID, multiplier - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            mob.setHealth(mob.getMaxHealth());
        }
    }
}
