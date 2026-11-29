package mcjty.rftoolsdim.dimension.descriptor;

import mcjty.rftoolsdim.dimension.features.FeatureType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

public class CompiledFeature {

    private final FeatureType featureType;
    private final List<BlockState> blocks = new ArrayList<>();
    private final List<BlockState> fluids = new ArrayList<>();

    private final boolean explicitBlocks;
    private final boolean explicitFluids;

    public CompiledFeature(FeatureType featureType, boolean explicitBlocks, boolean explicitFluids) {
        this.explicitBlocks = explicitBlocks;
        this.explicitFluids = explicitFluids;
        this.featureType = featureType;
    }

    public boolean hasExplicitBlocks() {
        return explicitBlocks;
    }

    public boolean hasExplicitFluids() {
        return explicitFluids;
    }

    public FeatureType getFeatureType() {
        return featureType;
    }

    public List<BlockState> getBlocks() {
        return blocks;
    }

    public List<BlockState> getFluids() {
        return fluids;
    }
}
