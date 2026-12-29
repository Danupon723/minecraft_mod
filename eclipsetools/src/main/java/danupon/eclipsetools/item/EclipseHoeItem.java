package danupon.eclipsetools.item;

import com.mojang.datafixers.util.Pair;
import danupon.eclipsetools.BreakAbilities;
import danupon.eclipsetools.ModItems;
import danupon.eclipsetools.ModSounds;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class EclipseHoeItem extends HoeItem {
	public EclipseHoeItem(Tier tier, Properties properties) {
		super(tier, properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		BlockPos centre = context.getClickedPos();
		if (replanted(level.getBlockState(centre)) != null) {
			if (context.getPlayer() instanceof ServerPlayer player && !harvest(player, centre, context.getItemInHand(), context.getHand())) {
				return InteractionResult.FAIL;
			}
			return InteractionResult.sidedSuccess(level.isClientSide);
		}
		InteractionResult result = super.useOn(context);
		if (result.consumesAction() && context.getPlayer() instanceof ServerPlayer player) {
			tillAround(player, centre, context.getItemInHand(), context.getHand());
			ModSounds.play(level, centre, ModSounds.TILL, 0.8F);
		}
		return result;
	}

	private static void tillAround(ServerPlayer player, BlockPos centre, ItemStack stack, InteractionHand hand) {
		Level level = player.level();
		for (BlockPos near : BlockPos.betweenClosed(centre.offset(-1, 0, -1), centre.offset(1, 0, 1))) {
			if (!BreakAbilities.hasUsesLeft(player, stack, 1)) {
				break;
			}
			BlockPos pos = near.immutable();
			Pair<Predicate<UseOnContext>, Consumer<UseOnContext>> tilling = TILLABLES.get(level.getBlockState(pos).getBlock());
			if (tilling == null || pos.equals(centre) || !level.mayInteract(player, pos) || !player.mayUseItemAt(pos.above(), Direction.UP, stack)) {
				continue;
			}
			UseOnContext context = new UseOnContext(level, player, hand, stack, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
			if (tilling.getFirst().test(context)) {
				tilling.getSecond().accept(context);
				stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
			}
		}
	}

	/** The same crop freshly planted, or null if this is not a fully grown crop. */
	private static BlockState replanted(BlockState state) {
		if (state.getBlock() instanceof CropBlock crop) {
			return crop.isMaxAge(state) ? crop.getStateForAge(0) : null;
		}
		return state.getBlock() instanceof NetherWartBlock && state.getValue(NetherWartBlock.AGE) == NetherWartBlock.MAX_AGE
				? state.setValue(NetherWartBlock.AGE, 0) : null;
	}

	private static boolean harvest(ServerPlayer player, BlockPos centre, ItemStack stack, InteractionHand hand) {
		ServerLevel level = player.serverLevel();
		boolean any = false;
		for (BlockPos near : BlockPos.betweenClosed(centre.offset(-1, 0, -1), centre.offset(1, 0, 1))) {
			if (!BreakAbilities.hasUsesLeft(player, stack, 1)) {
				break;
			}
			BlockPos pos = near.immutable();
			BlockState grown = level.getBlockState(pos);
			BlockState young = replanted(grown);
			if (young == null || !level.mayInteract(player, pos) || player.blockActionRestricted(level, pos, player.gameMode.getGameModeForPlayer())) {
				continue;
			}
			// Harvesting is breaking, so mods that protect land get asked as for a broken block.
			if (!PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level, player, pos, grown, null)) {
				PlayerBlockBreakEvents.CANCELED.invoker().onBlockBreakCanceled(level, player, pos, grown, null);
				continue;
			}
			List<ItemStack> drops = player.hasInfiniteMaterials() ? List.of() : Block.getDrops(grown, level, pos, null, player, stack);
			ItemStack seed = grown.getBlock().getCloneItemStack(level, pos, grown);
			drops.stream().filter(drop -> drop.is(seed.getItem())).findFirst().ifPresent(drop -> drop.shrink(1));
			level.setBlock(pos, young, Block.UPDATE_ALL);
			level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(grown));
			level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, young));
			drops.forEach(drop -> Block.popResource(level, pos, drop));
			stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
			any = true;
		}
		if (any) {
			ModSounds.play(level, centre, ModSounds.HARVEST, 0.8F);
		}
		return any;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		ModItems.addTooltip(lines, stack, 2);
	}
}
