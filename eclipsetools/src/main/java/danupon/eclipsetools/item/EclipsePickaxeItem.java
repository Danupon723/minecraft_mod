package danupon.eclipsetools.item;

import danupon.eclipsetools.Balance;
import danupon.eclipsetools.ModItems;
import danupon.eclipsetools.ModSounds;
import danupon.eclipsetools.OreSightPayload;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public class EclipsePickaxeItem extends PickaxeItem {
	public EclipsePickaxeItem(Tier tier, Properties properties) {
		super(tier, properties);
	}

	/** Ore sight. Chests and doors come first by themselves: this is only asked when the block did nothing. */
	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (hand != InteractionHand.MAIN_HAND || player.getOffhandItem().getItem() instanceof BlockItem || player.getCooldowns().isOnCooldown(this)) {
			return InteractionResultHolder.pass(stack);
		}
		if (player instanceof ServerPlayer serverPlayer) {
			player.getCooldowns().addCooldown(this, Balance.ORE_SIGHT_COOLDOWN);
			player.awardStat(Stats.ITEM_USED.get(this));
			OreSightPayload.send(serverPlayer);
			ModSounds.play(level, player.blockPosition(), ModSounds.ORE_SIGHT, 0.8F);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		ModItems.addTooltip(lines, stack, 4, Balance.ORE_SIGHT_RADIUS, Balance.ORE_SIGHT_TICKS / 20, Balance.ORE_SIGHT_COOLDOWN / 20);
	}
}
