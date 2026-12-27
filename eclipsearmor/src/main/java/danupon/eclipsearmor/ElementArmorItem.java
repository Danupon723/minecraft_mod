package danupon.eclipsearmor;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public class ElementArmorItem extends ArmorItem {
	public final Element element;

	public ElementArmorItem(Element element, Holder<ArmorMaterial> material, Type type, Properties properties) {
		super(material, type, properties);
		this.element = element;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		String id = this.element.id;
		lines.add(Component.translatable("tooltip.eclipsearmor.full_set").withStyle(ChatFormatting.GRAY));
		lines.add(line(Component.translatable("tooltip.eclipsearmor.health", this.element.bonusHealth)));
		lines.add(line(Component.translatable("tooltip.eclipsearmor.hit." + id)));
		lines.add(line(Component.translatable("tooltip.eclipsearmor.skill", Component.keybind("key.eclipsearmor.skill"),
				Component.translatable("skill.eclipsearmor." + id), this.element.cooldownTicks / 20)));
		lines.add(Component.literal("   ").append(Component.translatable("tooltip.eclipsearmor.skill." + id)).withStyle(ChatFormatting.GRAY));
	}

	private Component line(Component text) {
		return Component.literal(" ").append(text).withColor(this.element.color);
	}
}
