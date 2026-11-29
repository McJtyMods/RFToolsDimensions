package mcjty.rftoolsdim.dimension.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import mcjty.rftoolsdim.RFToolsDim;
import mcjty.rftoolsdim.dimension.descriptor.CompiledDescriptor;
import mcjty.rftoolsdim.dimension.descriptor.DescriptorError;
import mcjty.rftoolsdim.dimension.descriptor.DimensionDescriptor;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/**
 * This class stores the actual settings as used by a runtime dimension (chunk generator, biome provider, ...)
 */
public class DimensionSettings {

    public static final Codec<DimensionSettings> SETTINGS_CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.LONG.fieldOf("seed").forGetter(DimensionSettings::getSeed),
                    Codec.STRING.fieldOf("dimlets").forGetter(DimensionSettings::getDimlets),
                    Codec.STRING.fieldOf("randomized").forGetter(DimensionSettings::getRandomized),
                    ResourceLocation.CODEC.optionalFieldOf("dimension").forGetter(settings -> settings.dimension),
                    Codec.BOOL.optionalFieldOf("dimension_worldgen", false).forGetter(DimensionSettings::usesDimensionWorldgen)
            ).apply(instance, DimensionSettings::new));

    private final long seed;
    private final String dimlets;
    private final String randomized;
    private final Optional<ResourceLocation> dimension;
    private final boolean dimensionWorldgen;
    private volatile CompiledDescriptor compiledDescriptor;

    private DimensionSettings(long seed, String dimlets, String randomized, Optional<ResourceLocation> dimension, boolean dimensionWorldgen) {
        this.seed = seed;
        this.dimlets = dimlets;
        this.randomized = randomized;
        this.dimension = dimension;
        this.dimensionWorldgen = dimensionWorldgen;
    }

    public DimensionSettings(long seed, DimensionDescriptor descriptor, DimensionDescriptor randomized, ResourceLocation dimension, CompiledDescriptor compiledDescriptor) {
        this(seed, descriptor.compact(), randomized.compact(), Optional.of(dimension), true);
        this.compiledDescriptor = compiledDescriptor;
    }

    public String getDescription() {
        return dimension.map(ResourceLocation::toString).orElseGet(() -> "with seed " + seed);
    }

    public boolean usesDimensionWorldgen() {
        return dimensionWorldgen;
    }

    public long getSeed() {
        return seed;
    }

    public String getDimlets() {
        return dimlets;
    }

    public String getRandomized() {
        return randomized;
    }

    public CompiledDescriptor getCompiledDescriptor() {
        if (compiledDescriptor == null) {
            DimensionDescriptor descriptor = new DimensionDescriptor();
            descriptor.read(getDimlets());
            DimensionDescriptor randomizedDescriptor = new DimensionDescriptor();
            randomizedDescriptor.read(getRandomized());
            CompiledDescriptor compiled = new CompiledDescriptor(usesDimensionWorldgen());
            try {
                compiled.compile(descriptor, randomizedDescriptor);
            } catch (DescriptorError error) {
                RFToolsDim.setup.getLogger().error("Error compiling dimension descriptor for {}: {}", getDescription(), error.getMessage());
            }
            compiled.complete();
            compiledDescriptor = compiled;
        }
        return compiledDescriptor;
    }
}
