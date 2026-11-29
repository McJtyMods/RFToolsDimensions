package mcjty.rftoolsdim.dimension.terraintypes;

import mcjty.rftoolsdim.dimension.noisesettings.TerrainPresets;
import mcjty.rftoolsdim.modules.knowledge.data.KnowledgeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Fallable;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;

import java.util.HashMap;
import java.util.Map;

public enum TerrainType {
    FLAT("flat", KnowledgeSet.SET1, TerrainPresets.RFTOOLSDIM_FLAT, false),
    WAVES("waves", KnowledgeSet.SET1, TerrainPresets.RFTOOLSDIM_OVERWORLD, false),
    VOID("void", KnowledgeSet.SET2, TerrainPresets.RFTOOLSDIM_OVERWORLD, true),
    NORMAL("normal", KnowledgeSet.SET3, TerrainPresets.RFTOOLSDIM_OVERWORLD, false),
    ISLANDS("islands", KnowledgeSet.SET4, TerrainPresets.RFTOOLSDIM_ISLANDS, true),
    CAVERN("cavern", KnowledgeSet.SET5, TerrainPresets.RFTOOLSDIM_CAVERN, false),
    CHAOTIC("chaotic", KnowledgeSet.SET4, TerrainPresets.RFTOOLSDIM_CHAOTIC, true),
    GRID("grid", KnowledgeSet.SET2, TerrainPresets.RFTOOLSDIM_OVERWORLD, true),
    PLATFORMS("platforms", KnowledgeSet.SET2, TerrainPresets.RFTOOLSDIM_OVERWORLD, true),
    SPIKES("spikes", KnowledgeSet.SET4, TerrainPresets.RFTOOLSDIM_OVERWORLD, false),
    MAZE("maze", KnowledgeSet.SET1, TerrainPresets.RFTOOLSDIM_OVERWORLD, false),
    RAVINE("ravine", KnowledgeSet.SET3, TerrainPresets.RFTOOLSDIM_OVERWORLD, false)
    ;

    private final String name;
    private final KnowledgeSet set;
    private final ResourceKey<NoiseGeneratorSettings> noiseSettings;
    private final boolean voidLike;         // World without bedrock layer

    private static final Map<String, TerrainType> TERRAIN_BY_NAME = new HashMap<>();

    static {
        for (TerrainType type : values()) {
            TERRAIN_BY_NAME.put(type.getName(), type);
        }
    }

    TerrainType(String name, KnowledgeSet set, ResourceKey<NoiseGeneratorSettings> noiseSettings, boolean voidLike) {
        this.name = name;
        this.set = set;
        this.noiseSettings = noiseSettings;
        this.voidLike = voidLike;
    }

    public String getName() {
        return name;
    }

    public boolean supportsOceans() {
        return this == NORMAL || this == CAVERN;
    }

    public boolean isVoidLike() {
        return voidLike;
    }

    public KnowledgeSet getSet() {
        return set;
    }

    public ResourceKey<NoiseGeneratorSettings> getNoiseSettings() {
        return noiseSettings;
    }

    public static boolean isSuitableBaseBlock(BlockState state) {
        var block = state.getBlock();
        return !state.hasBlockEntity()
                && !state.isRandomlyTicking()
                && state.getFluidState().isEmpty()
                && !block.hasDynamicShape()
                && !(block instanceof Fallable)
                && !(block instanceof TntBlock)
                && state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)
                && hidesInteriorFaces(state);
    }

    private static boolean hidesInteriorFaces(BlockState state) {
        if (state.isSolidRender()) {
            return true;
        }
        // Stable transparent blocks such as glass can also hide faces between identical blocks.
        for (Direction direction : Direction.values()) {
            if (!state.skipRendering(state, direction)) {
                return false;
            }
        }
        return true;
    }

    public static TerrainType byName(String name) {
        return TERRAIN_BY_NAME.get(name.toLowerCase());
    }
}
