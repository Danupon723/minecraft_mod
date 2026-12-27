package danupon.eclipseblade;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/** Server-side combo state. Clients only ever learn the result. */
public final class ComboManager {
	/** Clicks closer together than this neither advance the combo nor restart the animation. */
	private static final int MIN_SWING_GAP = 4;
	private static final float CHARGED = 0.9F;

	private static final Map<UUID, State> STATES = new HashMap<>();

	private static final class State {
		private ComboStep step;
		private int lastSwing;
		private ComboSwordItem sword;
		private int slot;
		/** Tick at which the smash lands and triggers the sword's skill, or -1. */
		private int impactTick = -1;
		private float impactBaseDamage;
	}

	private ComboManager() {
	}

	/** The step last played, or null when there is no running combo. */
	public static ComboStep currentStep(ServerPlayer player) {
		State state = STATES.get(player.getUUID());
		return state == null ? null : state.step;
	}

	static void airSwing(ServerPlayer player) {
		if (player.isAlive() && !player.isSpectator() && !Imprisoned.isHeld(player)) {
			swing(player);
		}
	}

	/**
	 * Advances the combo for a click. Must run before the attack charge is reset.
	 *
	 * @return the damage multiplier for the direct hit
	 */
	public static float swing(ServerPlayer player) {
		if (!(player.getMainHandItem().getItem() instanceof ComboSwordItem sword)) {
			STATES.remove(player.getUUID());
			return 1.0F;
		}
		int now = player.server.getTickCount();
		int slot = player.getInventory().selected;
		State state = STATES.get(player.getUUID());
		if (state != null && (state.slot != slot || state.sword != sword)) {
			state = null;
		}
		if (state != null && now - state.lastSwing < MIN_SWING_GAP) {
			return 1.0F;
		}

		ComboStep step = state != null && now - state.lastSwing <= Balance.COMBO_WINDOW_TICKS ? state.step.next() : ComboStep.SLASH;
		if (step == ComboStep.SMASH && player.getAttackStrengthScale(0.5F) <= CHARGED) {
			step = ComboStep.SLASH;
		}

		if (state == null) {
			state = new State();
			state.sword = sword;
			state.slot = slot;
			STATES.put(player.getUUID(), state);
		}
		state.step = step;
		state.lastSwing = now;
		state.impactTick = -1;
		if (step == ComboStep.SMASH) {
			state.impactTick = now + step.impactTick;
			state.impactBaseDamage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
		}

		Payloads.broadcast(player, new Payloads.PlaySwing(player.getId(), sword, step.ordinal()));
		float pitch = switch (step) {
			case SLASH -> 1.05F;
			case SWEEP -> 1.0F;
			case SMASH -> 0.88F;
		};
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
				sword.effects().swingSound(), SoundSource.PLAYERS, 0.8F, pitch);
		return step.damageMultiplier;
	}

	static void tick(MinecraftServer server) {
		int now = server.getTickCount();
		Iterator<Map.Entry<UUID, State>> iterator = STATES.entrySet().iterator();
		while (iterator.hasNext()) {
			Map.Entry<UUID, State> entry = iterator.next();
			State state = entry.getValue();
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			if (player == null || !player.isAlive() || player.isSpectator() || Imprisoned.isHeld(player) || !player.getMainHandItem().is(state.sword)
					|| player.getInventory().selected != state.slot || now - state.lastSwing > Balance.COMBO_WINDOW_TICKS) {
				iterator.remove();
				continue;
			}
			if (state.impactTick >= 0 && now >= state.impactTick) {
				state.impactTick = -1;
				ItemStack weapon = player.getMainHandItem().copy();
				state.sword.onSmashImpact(player, weapon, state.impactBaseDamage);
				player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
						state.sword.effects().finisherSound(), SoundSource.PLAYERS, 1.0F, 1.0F);
			}
		}
	}

	static void clear(UUID player) {
		STATES.remove(player);
	}

	static void clearAll() {
		STATES.clear();
	}
}
