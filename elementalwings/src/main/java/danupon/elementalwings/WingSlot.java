package danupon.elementalwings;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

/** The back slot: one stack per player, changed only by the server. */
public final class WingSlot {
	private static final int TOGGLE_COOLDOWN = 4;

	/** Never change the attached stack in place: that would not be saved or sent reliably. */
	private static final AttachmentType<ItemStack> WORN = AttachmentRegistry.create(ElementalWings.id("worn"), builder -> builder
			.persistent(ItemStack.CODEC)
			// Without keepInventory the slot is emptied when the items drop, so there is nothing left to copy.
			.copyOnDeath()
			.syncWith(ItemStack.STREAM_CODEC, AttachmentSyncPredicate.all()));
	private static final AttachmentType<Integer> LAST_TOGGLE = AttachmentRegistry.create(ElementalWings.id("last_toggle"));

	private WingSlot() {
	}

	static void init() {
		// Registers the attachments.
	}

	/** Read only. */
	public static ItemStack get(Entity entity) {
		ItemStack stack = entity instanceof Player ? entity.getAttached(WORN) : null;
		return stack == null ? ItemStack.EMPTY : stack;
	}

	public static boolean isWearing(Entity entity) {
		return get(entity).getItem() instanceof WingItem;
	}

	public static void set(Player player, ItemStack stack) {
		if (stack.isEmpty()) {
			if (player.hasAttached(WORN)) {
				player.removeAttached(WORN);
			}
		} else {
			player.setAttached(WORN, stack.copy());
		}
	}

	/** Returns what belongs in the hand afterwards. */
	static InteractionResultHolder<ItemStack> wearFromHand(ServerPlayer player, ItemStack held) {
		ItemStack worn = get(player);
		if (isStuck(player, worn)) {
			player.displayClientMessage(text("bound", "These wings are bound to you"), true);
			return InteractionResultHolder.fail(held);
		}
		player.awardStat(Stats.ITEM_USED.get(held.getItem()));
		ItemStack back = worn.copy();
		set(player, held.copyWithCount(1));
		held.shrink(1); // Also in creative, so wings are never doubled.
		equipEffects(player);
		player.displayClientMessage(wornMessage(), true);
		return InteractionResultHolder.consume(back);
	}

	/** What happened, and what to tell the player. */
	public record Result(boolean done, Component message) {
	}

	/** The key and the button: takes the worn wings off, or puts the first wings of the inventory on. */
	public static void toggle(ServerPlayer player) {
		if (!canChange(player)) {
			return;
		}
		int now = player.server.getTickCount();
		Integer last = player.getAttached(LAST_TOGGLE);
		if (last != null && now - last < TOGGLE_COOLDOWN) {
			return;
		}
		player.setAttached(LAST_TOGGLE, now);
		player.displayClientMessage((get(player).isEmpty() ? putOn(player) : takeOff(player)).message, true);
	}

	private static boolean canChange(ServerPlayer player) {
		return player.isAlive() && !player.isSpectator();
	}

	/** Never refused for want of room: then the wings are laid at the player's feet. */
	public static Result takeOff(ServerPlayer player) {
		ItemStack worn = get(player);
		if (!canChange(player)) {
			return new Result(false, text("not_now", "You cannot do that now"));
		}
		if (worn.isEmpty()) {
			return new Result(false, text("already_off", "You are not wearing wings"));
		}
		if (isStuck(player, worn)) {
			return new Result(false, text("bound", "These wings are bound to you"));
		}
		Inventory inventory = player.getInventory();
		// Not Inventory.add: in creative that deletes what does not fit.
		int slot = inventory.getFreeSlot();
		if (slot < 0 && !hasGroundBelow(player)) {
			return new Result(false, text("void", "Your inventory is full and the wings would fall into the void. Free a slot first"));
		}
		ItemStack wings = worn.copy();
		set(player, ItemStack.EMPTY);
		equipEffects(player);
		if (slot >= 0) {
			inventory.setItem(slot, wings);
			return new Result(true, text("off", "Wings taken off"));
		}
		layDown(player, wings);
		return new Result(true, text("dropped", "Your inventory is full: the wings are at your feet, only you can pick them up"));
	}

	/** Puts the first wings of the inventory on. */
	public static Result putOn(ServerPlayer player) {
		if (!canChange(player)) {
			return new Result(false, text("not_now", "You cannot do that now"));
		}
		if (!get(player).isEmpty()) {
			return new Result(false, text("already_on", "You are already wearing wings"));
		}
		int slot = find(player.getInventory());
		if (slot < 0) {
			return new Result(false, text("none", "No wings in your inventory"));
		}
		set(player, player.getInventory().removeItem(slot, 1));
		equipEffects(player);
		return new Result(true, wornMessage());
	}

	/** The first slot with wings in it, or -1. */
	public static int find(Inventory inventory) {
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			if (inventory.getItem(slot).getItem() instanceof WingItem) {
				return slot;
			}
		}
		return -1;
	}

	/** Tells how to get them off again, with the key as this player has it bound. */
	private static Component wornMessage() {
		return text("worn", "Take the wings off: press [%s], or the wings button in your inventory", Component.keybind("key.elementalwings.toggle"));
	}

	/** English is sent along for clients with an older version of this mod. */
	private static Component text(String key, String english, Object... values) {
		return Component.translatableWithFallback("message.elementalwings." + key, english, values);
	}

	private static boolean hasGroundBelow(ServerPlayer player) {
		BlockPos.MutableBlockPos pos = player.blockPosition().mutable();
		pos.setY(Math.min(pos.getY(), player.level().getMaxBuildHeight() - 1));
		for (; pos.getY() >= player.level().getMinBuildHeight(); pos.move(0, -1, 0)) {
			BlockState state = player.level().getBlockState(pos);
			if (!state.getCollisionShape(player.level(), pos).isEmpty()) {
				return true;
			}
		}
		return false;
	}

	/** As hard to lose as a dropped item can be: easy to see, never despawns, and nobody else can take it. */
	private static void layDown(ServerPlayer player, ItemStack wings) {
		ItemEntity item = new ItemEntity(player.level(), player.getX(), player.getY() + 0.1, player.getZ(), wings, 0, 0, 0);
		item.setTarget(player.getUUID());
		item.setDefaultPickUpDelay();
		item.setUnlimitedLifetime();
		item.setInvulnerable(true);
		item.setGlowingTag(true);
		player.level().addFreshEntity(item);
	}

	/** Called where vanilla drops armor. */
	public static void dropOnDeath(Player player) {
		ItemStack worn = get(player).copy();
		if (worn.isEmpty()) {
			return;
		}
		set(player, ItemStack.EMPTY);
		if (!EnchantmentHelper.has(worn, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
			player.drop(worn, true, false);
		}
	}

	/** Curse of binding, as on any armor. */
	public static boolean isStuck(Player player, ItemStack worn) {
		return !player.isCreative() && EnchantmentHelper.has(worn, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
	}

	private static void equipEffects(ServerPlayer player) {
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_EQUIP_ELYTRA.value(), player.getSoundSource(), 1, 1);
		player.gameEvent(GameEvent.EQUIP);
	}
}
