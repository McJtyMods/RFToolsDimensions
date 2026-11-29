package mcjty.rftoolsdim.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import mcjty.rftoolsdim.modules.dimlets.data.DimletPackages;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import java.io.IOException;

public class CommandCreateConfig implements Command<CommandSourceStack> {

    private static final CommandCreateConfig CMD = new CommandCreateConfig();

    public static ArgumentBuilder<CommandSourceStack, ?> register(CommandDispatcher<CommandSourceStack> dispatcher) {
        return Commands.literal("config")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.argument("filename", StringArgumentType.word())
                        .then(Commands.argument("modid", StringArgumentType.string())
                                .executes(CMD)));
    }


    @Override
    public int run(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        String filename = context.getArgument("filename", String.class);
        String modid = context.getArgument("modid", String.class);
        try {
            int count = DimletPackages.writePackage(context.getSource().registryAccess(), filename, modid);
            context.getSource().sendSuccess(() -> Component.literal(
                    "Wrote " + count + " entries to config/rftoolsdim/" + filename
                            + ". Add the filename to dimlets.dimletPackages and restart the server to load it."), false);
            return SINGLE_SUCCESS;
        } catch (IOException | IllegalArgumentException e) {
            context.getSource().sendFailure(Component.literal("Could not write dimlet package " + filename + ": " + e.getMessage()));
            return 0;
        }
    }
}
