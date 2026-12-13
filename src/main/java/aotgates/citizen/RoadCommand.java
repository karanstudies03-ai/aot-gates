package aotgates.citizen;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * /aotroad        shows the block you stand on and whether citizens treat it as road
 * /aotroad add    adds that block to the road list (saved in config/aotgates/roads.txt)
 * /aotroad list   shows the road list
 */
public final class RoadCommand {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext context, Commands.CommandSelection selection) {
        dispatcher.register(Commands.literal("aotroad")
                .executes(c -> info(c.getSource()))
                .then(Commands.literal("add").executes(c -> add(c.getSource())))
                .then(Commands.literal("list").executes(c -> list(c.getSource()))));
    }

    /** The block the player walks on (a path block is a bit lower than a full block, so check the feet block too). */
    private static BlockState groundState(ServerPlayer player) {
        BlockPos feet = player.blockPosition();
        BlockState at = player.level().getBlockState(feet);
        return at.isAir() ? player.level().getBlockState(feet.below()) : at;
    }

    private static int info(CommandSourceStack source) throws CommandSyntaxException {
        BlockState state = groundState(source.getPlayerOrException());
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        boolean road = RoadConfig.isRoad(state);
        source.sendSuccess(() -> Component.literal("You stand on " + id + " - citizens "
                + (road ? "treat it as road." : "do NOT treat it as road. Use /aotroad add to add it.")), false);
        return 1;
    }

    private static int add(CommandSourceStack source) throws CommandSyntaxException {
        Block block = groundState(source.getPlayerOrException()).getBlock();
        String id = BuiltInRegistries.BLOCK.getKey(block).toString();
        boolean added = RoadConfig.add(block);
        source.sendSuccess(() -> Component.literal(added ? "Added " + id + " to the road list." : id + " was already a road block."), false);
        return 1;
    }

    private static int list(CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal("Road blocks: " + String.join(", ", RoadConfig.list())), false);
        return 1;
    }

    private RoadCommand() {}
}
