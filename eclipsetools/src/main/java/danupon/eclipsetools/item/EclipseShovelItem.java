package danupon.eclipsetools.item;

import danupon.eclipsetools.Balance;
import danupon.eclipsetools.BreakAbilities;
import danupon.eclipsetools.ModItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

public class EclipseShovelItem extends ShovelItem {
	public EclipseShovelItem(Tier tier, Properties properties) {
		super(tier, properties);
	}

	/** The clicked block is plain vanilla (sound included), the eight around it follow on the server. */
	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		BlockPos centre = context.getClickedPos();
		boolean path = FLATTENABLES.containsKey(level.getBlockState(centre).getBlock());
		InteractionResult result = super.useOn(context);
		if (path && result.consumesAction() && context.getPlayer() instanceof ServerPlayer player && !player.isShiftKeyDown()) {
			ItemStack stack = context.getItemInHand();
			for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-1, 0, -1), centre.offset(1, 0, 1))) {
				if (!BreakAbilities.hasUsesLeft(player, stack, 1)) {
					break;
				}
				BlockState flat = FLATTENABLES.get(level.getBlockState(pos).getBlock());
				if (flat != null && !pos.equals(centre) && level.getBlockState(pos.above()).isAir()
						&& level.mayInteract(player, pos) && player.mayUseItemAt(pos.above(), Direction.UP, stack)) {
					level.setBlock(pos, flat, Block.UPDATE_ALL_IMMEDIATE);
					level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, flat));
					stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(context.getHand()));
				}
			}
		}
		return result;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		ModItems.addTooltip(lines, stack, 3, Balance.MAX_COLUMN);
	}
}
