package mcjty.rftoolsdim.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import mcjty.lib.varia.ComponentFactory;
import mcjty.rftoolsdim.RFToolsDim;
import mcjty.rftoolsdim.dimension.tools.DynamicDimensionManager;
import mcjty.rftoolsdim.dimension.tools.DynamicDimensionManager.RetirementResult;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.resources.Identifier;

public class CommandForget implements Command<CommandSourceStack> {

    private static final CommandForget CMD = new CommandForget();

    public static ArgumentBuilder<CommandSourceStack, ?> register(CommandDispatcher<CommandSourceStack> dispatcher) {
        return Commands.literal("forget")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.argument("name", StringArgumentType.string())
                        .executes(CMD));
    }

    @Override
    public int run(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var source = context.getSource();
        String name = context.getArgument("name", String.class);
        var id = Identifier.tryParse(name.contains(":") ? name : RFToolsDim.MODID + ":" + name);
        if (id == null || id.getPath().isEmpty()) {
            source.sendFailure(ComponentFactory.literal("Invalid dimension name: " + name));
            return 0;
        }
        requestRetirement(source, id, false);
        return 1;
    }

    static void requestRetirement(CommandSourceStack source, Identifier id, boolean staleOnly) {
        DynamicDimensionManager.requestRetirement(source.getServer(), id, staleOnly, result -> report(source, result));
    }

    private static void report(CommandSourceStack source, RetirementResult result) {
        if (result.success()) {
            source.sendSuccess(() -> ComponentFactory.literal(result.message()), true);
        } else {
            source.sendFailure(ComponentFactory.literal(result.message()));
        }
    }
}
