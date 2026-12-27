package danupon.elementalwings;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.function.Function;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

/** /wings off and /wings on, for everybody, for themselves: works whatever happens to the key. */
final class WingsCommand {
	private WingsCommand() {
	}

	static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> dispatcher.register(
				Commands.literal("wings").then(part("off", WingSlot::takeOff)).then(part("on", WingSlot::putOn))));
	}

	private static LiteralArgumentBuilder<CommandSourceStack> part(String name, Function<ServerPlayer, WingSlot.Result> action) {
		return Commands.literal(name).executes(context -> {
			WingSlot.Result result = action.apply(context.getSource().getPlayerOrException());
			if (!result.done()) {
				context.getSource().sendFailure(result.message());
				return 0;
			}
			context.getSource().sendSuccess(result::message, false);
			return 1;
		});
	}
}
