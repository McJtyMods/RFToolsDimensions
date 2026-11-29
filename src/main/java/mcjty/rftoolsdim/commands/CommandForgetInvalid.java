package mcjty.rftoolsdim.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import mcjty.lib.varia.ComponentFactory;
import mcjty.lib.varia.LevelTools;
import mcjty.rftoolsdim.RFToolsDim;
import mcjty.rftoolsdim.dimension.data.PersistantDimensionManager;
import mcjty.rftoolsdim.dimension.terraintypes.RFToolsChunkGenerator;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.resources.Identifier;

public class CommandForgetInvalid implements Command<CommandSourceStack> {

    private static final CommandForgetInvalid CMD = new CommandForgetInvalid();

    public static ArgumentBuilder<CommandSourceStack, ?> register(CommandDispatcher<CommandSourceStack> dispatcher) {
        return Commands.literal("forgetinvalid")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .executes(CMD);
    }

    @Override
    public int run(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var source = context.getSource();
        var manager = PersistantDimensionManager.get(source.getLevel());
        int count = 0;
        for (Identifier id : manager.getData().keySet()) {
            if (RFToolsDim.MODID.equals(id.getNamespace())) {
                var world = source.getServer().getLevel(LevelTools.getId(id));
                if (world == null || !(world.getChunkSource().getGenerator() instanceof RFToolsChunkGenerator)) {
                    CommandForget.requestRetirement(source, id, true);
                    count++;
                }
            }
        }
        if (count == 0) {
            source.sendSuccess(() -> ComponentFactory.literal("No stale RFTools dimension metadata found."), false);
        }
        return count;
    }
}
