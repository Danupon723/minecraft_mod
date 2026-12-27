package danupon.eclipseblade;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;

/** A sword of one element, with a right-click skill on a cooldown. */
public abstract class ElementalSwordItem extends ComboSwordItem {
	private final int cooldownTicks;
	/** The four pieces of the matching set in the optional armor mod. */
	private final ResourceLocation[] armorSet;

	protected ElementalSwordItem(String element, Balance.Sword stats, int cooldownTicks, Supplier<? extends ItemLike> repairItem, Effects effects, Properties properties) {
		super(stats, repairItem, effects, properties.fireResistant());
		this.cooldownTicks = cooldownTicks;
		this.armorSet = new ResourceLocation[] {
				armor(element, "helmet"), armor(element, "chestplate"), armor(element, "leggings"), armor(element, "boots")};
	}

	private static ResourceLocation armor(String element, String piece) {
		return ResourceLocation.fromNamespaceAndPath("eclipsearmor", element + "_" + piece);
	}

	/** Server only. @return false when nothing happened, so no cooldown is used */
	protected abstract boolean useSkill(ServerPlayer player);

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) {
			return InteractionResultHolder.pass(stack);
		}
		if (player instanceof ServerPlayer serverPlayer) {
			if (!this.useSkill(serverPlayer)) {
				return InteractionResultHolder.fail(stack);
			}
			player.getCooldowns().addCooldown(this, this.skillCooldown(player));
		}
		return InteractionResultHolder.consume(stack);
	}

	public int skillCooldown(Player player) {
		return this.wearsFullSet(player) ? Math.round(this.cooldownTicks * Balance.ARMOR_SET_COOLDOWN_MULTIPLIER) : this.cooldownTicks;
	}

	private boolean wearsFullSet(Player player) {
		EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
		for (int i = 0; i < slots.length; i++) {
			if (!BuiltInRegistries.ITEM.getKey(player.getItemBySlot(slots[i]).getItem()).equals(this.armorSet[i])) {
				return false;
			}
		}
		return true;
	}

	/** Plays a combo pose for the skill without touching the combo itself. */
	protected void playPose(ServerPlayer player, ComboStep step) {
		Payloads.broadcast(player, new Payloads.PlaySwing(player.getId(), this, step.ordinal()));
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		super.appendHoverText(stack, context, lines, flag);
		lines.add(Component.translatable(this.getDescriptionId() + ".skill", this.cooldownTicks / 20).withStyle(ChatFormatting.GOLD));
	}
}
