package danupon.eclipsearmor.client;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import net.minecraft.world.entity.Entity;

/** What the server told this client. Counts down by itself between messages. */
public final class ClientState {
	private static final Int2IntOpenHashMap SHADOWS = new Int2IntOpenHashMap();
	private static int cooldown;
	private static int cooldownTotal;

	private ClientState() {
	}

	static void setCooldown(int remaining, int total) {
		cooldown = remaining;
		cooldownTotal = total;
	}

	static void setShadow(int entityId, int ticks) {
		if (ticks > 0) {
			SHADOWS.put(entityId, ticks);
		} else {
			SHADOWS.remove(entityId);
		}
	}

	static void tick() {
		if (cooldown > 0) {
			cooldown--;
		}
		SHADOWS.int2IntEntrySet().removeIf(entry -> entry.setValue(entry.getIntValue() - 1) <= 1);
	}

	static void clear() {
		SHADOWS.clear();
		cooldown = 0;
		cooldownTotal = 0;
	}

	/** True while the eclipse skill hides this entity's set and held items. */
	public static boolean isInShadow(Entity entity) {
		return !SHADOWS.isEmpty() && SHADOWS.containsKey(entity.getId()) && entity.isInvisible();
	}

	public static int cooldown() {
		return cooldown;
	}

	public static int cooldownTotal() {
		return cooldownTotal;
	}
}
