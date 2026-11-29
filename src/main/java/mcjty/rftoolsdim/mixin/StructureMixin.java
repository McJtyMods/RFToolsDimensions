package mcjty.rftoolsdim.mixin;

import mcjty.rftoolsdim.dimension.terraintypes.RFToolsChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Structure.class)
public abstract class StructureMixin {

    @ModifyVariable(method = "findValidGenerationPoint", at = @At("HEAD"), argsOnly = true)
    private Structure.GenerationContext rftoolsdim$allowDimletStructureBiome(Structure.GenerationContext context) {
        return RFToolsChunkGenerator.allowDimletStructureBiome((Structure) (Object) this, context);
    }
}
