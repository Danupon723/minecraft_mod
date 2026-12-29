package danupon.elementalbows;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;

public class ElementalBowItem extends BowItem {
	/** The client puts its cooldown countdown here. Stays 0 on a dedicated server. */
	public interface CooldownView {
		int remaining(Element element);
	}

	public static CooldownView cooldownView = element -> 0;

	public final Element element;

	public ElementalBowItem(Element element, Properties properties) {
		super(properties);
		this.element = element;
	}

	public static Element elementOf(ItemStack stack) {
		return stack.getItem() instanceof ElementalBowItem bow ? bow.element : null;
	}

	/**
	 * Same rules as the vanilla bow. Neither this nor {@link #releaseUsing} calls super on purpose: mods that hook the
	 * vanilla methods to add a pulling sound would start one here that nothing stops.
	 */
	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack bow = player.getItemInHand(hand);
		if (!player.hasInfiniteMaterials() && player.getProjectile(bow).isEmpty()) {
			return InteractionResultHolder.fail(bow);
		}
		player.startUsingItem(hand);
		return InteractionResultHolder.consume(bow);
	}

	@Override
	public void releaseUsing(ItemStack bow, Level level, LivingEntity user, int remainingTicks) {
		if (!(user instanceof Player player) || player.isSpectator()) {
			return;
		}
		ItemStack ammo = player.getProjectile(bow);
		int useTicks = this.getUseDuration(bow, user) - remainingTicks;
		float pull = this.element.pull(useTicks);
		if (ammo.isEmpty() || pull < 0.1F) {
			return;
		}
		if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer shooter) {
			List<ItemStack> arrows = draw(bow, ammo, player);
			if (!arrows.isEmpty()) {
				boolean full = useTicks >= this.element.drawTicks;
				boolean skill = full && player.isShiftKeyDown() && Cooldowns.tryStart(shooter, this.element);
				this.shootArrows(serverLevel, shooter, bow, arrows, pull, full, skill);
				ModSounds.play(level, player.position(), this.element, skill ? ModSounds.Kind.SKILL : ModSounds.Kind.SHOOT, skill ? 1.0F : 0.5F + pull * 0.5F);
			}
		}
		player.awardStat(Stats.ITEM_USED.get(this));
	}

	/** Vanilla's loop, so data packs that add projectiles or spread to a bow work. Only the first arrow carries the skill. */
	private void shootArrows(ServerLevel level, ServerPlayer shooter, ItemStack bow, List<ItemStack> arrows, float pull, boolean full, boolean skill) {
		float spread = EnchantmentHelper.processProjectileSpread(level, bow, shooter, 0.0F);
		float step = arrows.size() == 1 ? 0.0F : 2.0F * spread / (arrows.size() - 1);
		float offset = (arrows.size() - 1) % 2 * step / 2.0F;
		float side = 1.0F;
		InteractionHand hand = shooter.getUsedItemHand();
		for (int i = 0; i < arrows.size() && !bow.isEmpty(); i++) {
			ItemStack ammo = arrows.get(i);
			if (ammo.isEmpty()) {
				continue;
			}
			float angle = offset + side * ((i + 1) / 2) * step;
			side = -side;
			boolean special = skill && i == 0;
			if (special && this.element == Element.WIND) {
				GaleArrow.cast(level, shooter);
			} else if (special && this.element == Element.FIRE) {
				Phoenix.cast(level, shooter);
			} else {
				ElementalArrow arrow = new ElementalArrow(level, shooter, ammo, bow, this.element, pull, full, special);
				arrow.shootFromRotation(shooter, shooter.getXRot(), shooter.getYRot() + angle, 0.0F, pull * 3.0F, 1.0F);
				level.addFreshEntity(arrow);
			}
			bow.hurtAndBreak(this.getDurabilityUse(ammo), shooter, LivingEntity.getSlotForHand(hand));
		}
	}

	@Override
	public int getEnchantmentValue() {
		return 16;
	}

	@Override
	public boolean isValidRepairItem(ItemStack bow, ItemStack repair) {
		return repair.is(Items.NETHERITE_INGOT) || super.isValidRepairItem(bow, repair);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		String key = this.getDescriptionId();
		lines.add(Component.translatable("tooltip.elementalbows.damage", number(this.element.damage)).withStyle(ChatFormatting.GRAY));
		lines.add(Component.translatable("tooltip.elementalbows.draw", number(this.element.drawTicks / 20.0F)).withStyle(ChatFormatting.GRAY));
		lines.add(Component.translatable("tooltip.elementalbows.hit", Component.translatable(key + ".hit")).withStyle(ChatFormatting.GRAY));
		lines.add(Component.translatable("tooltip.elementalbows.skill", Component.translatable(key + ".skill")).withColor(this.element.color));
		lines.add(Component.translatable(key + ".skill.about").withStyle(ChatFormatting.GRAY));
		lines.add(Component.translatable("tooltip.elementalbows.use").withStyle(ChatFormatting.DARK_AQUA));
		lines.add(Component.translatable("tooltip.elementalbows.cooldown", number(this.element.cooldownTicks / 20.0F)).withStyle(ChatFormatting.GRAY));
		int remaining = cooldownView.remaining(this.element);
		if (remaining > 0) {
			lines.add(Component.translatable("tooltip.elementalbows.remaining", (remaining + 19) / 20).withStyle(ChatFormatting.RED));
		}
	}

	/** 30, 1.2 or 0.9, never 30.0. */
	static String number(float value) {
		return value == (int) value ? Integer.toString((int) value) : Float.toString(Math.round(value * 100.0F) / 100.0F);
	}
}
