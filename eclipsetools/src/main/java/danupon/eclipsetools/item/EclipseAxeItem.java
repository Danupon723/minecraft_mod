package danupon.eclipsetools.item;

import danupon.eclipsetools.Balance;
import danupon.eclipsetools.ModItems;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;

public class EclipseAxeItem extends AxeItem {
	public EclipseAxeItem(Tier tier, Properties properties) {
		super(tier, properties);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		ModItems.addTooltip(lines, stack, 3, Balance.MAX_LOGS);
	}
}
