package mcjty.rftoolsdim.dimension.noisesettings;

import net.minecraft.data.worldgen.SurfaceRuleData;
import net.minecraft.core.HolderGetter;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.SurfaceRules;

public class SurfaceRuleDataBuilder {
    boolean what = false;
    boolean bedrockRoof = false;
    boolean bedrockFloor = false;

    public SurfaceRuleDataBuilder what(boolean what) {
        this.what = what;
        return this;
    }

    public SurfaceRuleDataBuilder bedrockRoof(boolean bedrockRoof) {
        this.bedrockRoof = bedrockRoof;
        return this;
    }

    public SurfaceRuleDataBuilder bedrockFloor(boolean bedrockFloor) {
        this.bedrockFloor = bedrockFloor;
        return this;
    }

    public static SurfaceRuleDataBuilder create() {
        return new SurfaceRuleDataBuilder();
    }

    public SurfaceRules.RuleSource build(HolderGetter<Biome> biomes) {
        return SurfaceRuleData.overworldLike(biomes, what, bedrockRoof, bedrockFloor);
    }
}
