package mcjty.rftoolsdim.modules.various.blocks;

import mcjty.rftoolsdim.dimension.data.DimensionData;
import mcjty.rftoolsdim.dimension.data.PersistantDimensionManager;
import mcjty.rftoolsdim.dimension.terraintypes.RFToolsChunkGenerator;
import mcjty.lib.tooltips.ITooltipSettings;
import mcjty.lib.gui.ManualEntry;
import mcjty.rftoolsbase.tools.ManualHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class ActivityProbeBlock extends Block implements ITooltipSettings {

    public ActivityProbeBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        updateCount(level, -1);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        if (level instanceof ServerLevel serverLevel && !oldState.is(this)) {
            updateCount(serverLevel, 1);
        }
    }

    private static void updateCount(ServerLevel level, int change) {
        if (level.getChunkSource().getGenerator() instanceof RFToolsChunkGenerator) {
            var manager = PersistantDimensionManager.get(level);
            DimensionData data = manager.getData(level.dimension().identifier());
            if (data != null) {
                data.setActivityProbes(Math.max(0, data.getActivityProbes() + change));
                manager.save();
            }
        }
    }

    @Override
    public ManualEntry getManualEntry() {
        return ManualHelper.create("rftoolsdim:dimensions/activity_probe");
    }

}
