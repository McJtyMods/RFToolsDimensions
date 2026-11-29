package mcjty.rftoolsdim.modules.dimensionbuilder.client;

import com.mojang.serialization.MapCodec;
import mcjty.rftoolsdim.RFToolsDim;
import mcjty.rftoolsdim.dimension.data.ClientDimensionData;
import mcjty.rftoolsdim.modules.dimensionbuilder.DimensionBuilderConfig;
import mcjty.rftoolsdim.modules.dimensionbuilder.data.PhasedFieldGeneratorData;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperties;

public record DimensionItemProperties(boolean monitor) implements RangeSelectItemModelProperty {

    private static final MapCodec<DimensionItemProperties> MONITOR = MapCodec.unit(new DimensionItemProperties(true));
    private static final MapCodec<DimensionItemProperties> GENERATOR = MapCodec.unit(new DimensionItemProperties(false));

    public static void register() {
        RangeSelectItemModelProperties.ID_MAPPER.put(Identifier.fromNamespaceAndPath(RFToolsDim.MODID, "dimension_monitor"), MONITOR);
        RangeSelectItemModelProperties.ID_MAPPER.put(Identifier.fromNamespaceAndPath(RFToolsDim.MODID, "phased_field_generator"), GENERATOR);
    }

    @Override
    public float get(ItemStack stack, ClientLevel level, ItemOwner owner, int seed) {
        if (monitor) {
            var world = level == null && owner != null ? owner.level() : level;
            if (world == null) {
                return 0;
            }
            var data = ClientDimensionData.get().getClientData(world.dimension().identifier());
            return chargeLevel(data.power(), data.max());
        }
        return chargeLevel(PhasedFieldGeneratorData.getEnergy(stack), DimensionBuilderConfig.PHASEDFIELD_MAXENERGY.get());
    }

    private static int chargeLevel(long power, long max) {
        return max <= 0 ? 8 : 8 - Math.clamp((int) (9 * power / max), 0, 8);
    }

    @Override
    public MapCodec<DimensionItemProperties> type() {
        return monitor ? MONITOR : GENERATOR;
    }
}
