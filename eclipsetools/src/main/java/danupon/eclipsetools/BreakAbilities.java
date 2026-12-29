package danupon.eclipsetools;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;

/** What happens on the server after a player broke a block with one of the tools. */
public final class BreakAbilities {
	/** After everyone else: a mod that also fells trees has then done so already, and nothing is left to do twice. */
	private static final ResourceLocation LATE = EclipseTools.id("late");

	record Attack(BlockPos pos, Direction face) {
	}

	private static final Map<ServerPlayer, Attack> ATTACKS = new WeakHashMap<>();
	/** True while extra blocks are being broken: those must not start another ability. Server thread only. */
	private static boolean breakingExtras;

	private BreakAbilities() {
	}

	static void init() {
		AttackBlockCallback.EVENT.register((player, level, hand, pos, face) -> {
			if (player instanceof ServerPlayer serverPlayer) {
				ATTACKS.put(serverPlayer, new Attack(pos.immutable(), face));
			}
			return InteractionResult.PASS;
		});
		PlayerBlockBreakEvents.AFTER.addPhaseOrdering(Event.DEFAULT_PHASE, LATE);
		PlayerBlockBreakEvents.AFTER.register(LATE, (level, player, pos, state, blockEntity) -> {
			if (!breakingExtras && player instanceof ServerPlayer serverPlayer) {
				afterBreak(serverPlayer, pos.immutable(), state);
			}
		});
	}

	private static void afterBreak(ServerPlayer player, BlockPos pos, BlockState state) {
		ServerLevel level = player.serverLevel();
		ItemStack tool = player.getMainHandItem();
		if (tool.is(ModItems.PICKAXE)) {
			ModSounds.crystal(player, pos);
			return;
		}
		if (player.isShiftKeyDown()) {
			return;
		}
		if (tool.is(ModItems.HAMMER)) {
			Attack attack = ATTACKS.get(player);
			Direction attacked = attack != null && attack.pos.equals(pos) ? attack.face : null;
			Direction face = HammerPlane.face(player, pos, state, attacked);
			if (breakExtras(player, tool, HammerPlane.extras(level, pos, state, face, tool)) > 0) {
				ModSounds.smash(player, pos);
			}
		} else if (tool.is(ModItems.AXE)) {
			if (breakExtras(player, tool, TreeFinder.logsAbove(level, pos, state)) > 0) {
				ModSounds.play(level, pos, ModSounds.TREE_FELL, 1);
			}
		} else if (tool.is(ModItems.SHOVEL)) {
			if (breakExtras(player, tool, FallingColumn.above(level, pos, state, tool)) > 0) {
				ModSounds.play(level, pos, ModSounds.SCOOP, 0.8F);
			}
		}
	}

	private static int breakExtras(ServerPlayer player, ItemStack tool, List<BlockPos> extras) {
		int broken = 0;
		breakingExtras = true;
		try {
			for (BlockPos pos : extras) {
				// The durability for the block the player broke is only taken after us, so keep one more point for it.
				if (!player.getMainHandItem().is(tool.getItem()) || !hasUsesLeft(player, player.getMainHandItem(), 2)) {
					break;
				}
				BlockState state = player.level().getBlockState(pos);
				// Spawn protection and world border: vanilla checks them before destroyBlock, not inside it.
				if (!state.isAir() && player.level().mayInteract(player, pos) && player.gameMode.destroyBlock(pos)) {
					// Vanilla leaves out the breaking player, whose own game normally shows the effect already.
					if (broken++ < Balance.MAX_BREAK_EFFECTS) {
						player.connection.send(new ClientboundLevelEventPacket(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state), false));
					}
				}
			}
		} finally {
			breakingExtras = false;
		}
		return broken;
	}

	/** True if the tool survives this many more uses. */
	public static boolean hasUsesLeft(ServerPlayer player, ItemStack tool, int uses) {
		return !tool.isEmpty() && (player.hasInfiniteMaterials() || !tool.isDamageableItem() || tool.getMaxDamage() - tool.getDamageValue() > uses);
	}
}
