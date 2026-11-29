package mcjty.rftoolsdim.dimension.noisesettings;

import mcjty.rftoolsdim.dimension.data.DimensionSettings;
import net.minecraft.core.Holder;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;

import java.util.Optional;

public class NoiseGeneratorSettingsBuilder {

    private final NoiseGeneratorSettings original;
    private BlockState base;
    private BlockState liquid;
    private Holder<MaterialRule> rule;
    private int seaLevel;
    private Optional<Aquifer.Config> aquifers;

    private NoiseGeneratorSettingsBuilder(NoiseGeneratorSettings original) {
        this.original = original;
        base = original.defaultBlock();
        liquid = original.defaultFluid();
        rule = original.materialRule();
        seaLevel = original.seaLevel();
        aquifers = original.aquifers();
    }

    public static NoiseGeneratorSettingsBuilder create(NoiseGeneratorSettings original) {
        return new NoiseGeneratorSettingsBuilder(original);
    }

    public NoiseGeneratorSettingsBuilder baseBlock(BlockState base) {
        this.base = base;
        return this;
    }

    public NoiseGeneratorSettingsBuilder liquidBlock(BlockState liquid) {
        if (liquid != null) {
            this.liquid = liquid;
        }
        return this;
    }

    public NoiseGeneratorSettingsBuilder ruleSource(Holder<MaterialRule> rule) {
        this.rule = rule;
        return this;
    }

    public NoiseGeneratorSettingsBuilder seaLevel(int seaLevel) {
        this.seaLevel = seaLevel;
        return this;
    }

    public NoiseGeneratorSettingsBuilder aquifersEnabled(boolean enabled) {
        aquifers = enabled ? original.aquifers() : Optional.empty();
        return this;
    }

    public NoiseGeneratorSettings build(DimensionSettings settings) {
        return new NoiseGeneratorSettings(original.noiseSettings(), base, liquid, original.noiseRouter(), rule,
                original.spawnTarget(), seaLevel, original.disableMobGeneration(), aquifers,
                original.useLegacyRandomSource(), original.debugFunctions());
    }
}
