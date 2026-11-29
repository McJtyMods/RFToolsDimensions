package mcjty.rftoolsdim.dimension.data;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;

public final class RegistryLookups {

    private RegistryLookups() {
    }

    public static <T> MapCodec<HolderLookup.RegistryLookup<T>> retrieve(ResourceKey<? extends Registry<T>> key) {
        return ExtraCodecs.retrieveContext(ops -> {
            if (ops instanceof RegistryOps<?> registryOps
                    && registryOps.getter(key).orElse(null) instanceof HolderLookup.RegistryLookup<T> lookup) {
                return DataResult.success(lookup);
            }
            return DataResult.error(() -> "Missing registry lookup for " + key.identifier());
        });
    }
}
