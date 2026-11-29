package mcjty.rftoolsdim.dimension.power;

import mcjty.lib.varia.ComponentFactory;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nonnull;

public class DamageSourcePowerLow extends DamageSource {

    public DamageSourcePowerLow(DamageSources damageSources) {
        super(damageSources.genericKill().typeHolder());
    }

    @Override
    @Nonnull
    public Component getLocalizedDeathMessage(LivingEntity entity) {
        String s = "death.dimension.powerfailure";
        return ComponentFactory.translatable(s, entity.getName());
    }
}
