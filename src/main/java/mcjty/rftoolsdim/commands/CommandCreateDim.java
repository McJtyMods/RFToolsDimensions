package mcjty.rftoolsdim.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import mcjty.lib.varia.ComponentFactory;
import mcjty.rftoolsdim.dimension.data.DimensionCreator;
import mcjty.rftoolsdim.dimension.tools.DynamicDimensionManager;
import net.minecraft.SharedConstants;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

public class CommandCreateDim implements Command<CommandSourceStack> {

    private static final CommandCreateDim CMD = new CommandCreateDim();

    public static ArgumentBuilder<CommandSourceStack, ?> register(CommandDispatcher<CommandSourceStack> dispatcher) {
        return Commands.literal("create")
                .requires(Commands.hasPermission(Commands.LEVEL_MODERATORS))
                .then(Commands.argument("name", StringArgumentType.word())
                        .then(Commands.argument("descriptor", StringArgumentType.string())
                                .then(Commands.argument("seed", LongArgumentType.longArg())
                                        .executes(CMD))));
    }

    @Override
    public int run(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        SharedConstants.IS_RUNNING_IN_IDE = true;
        String name = context.getArgument("name", String.class);
        String descriptor = context.getArgument("descriptor", String.class);
        long seed = context.getArgument("seed", Long.class);
        var source = context.getSource();
        var owner = source.getPlayerOrException().getUUID();
        var level = source.getLevel();
        DynamicDimensionManager.runAfterLevelTicks(source.getServer(), () -> {
            String error = DimensionCreator.get().createDimension(level, name, seed, descriptor, owner);
            if (error != null) {
                source.sendFailure(ComponentFactory.literal(error));
            }
        });
        return 1;
    }
}
