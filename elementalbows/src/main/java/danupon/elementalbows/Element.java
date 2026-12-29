package danupon.elementalbows;

import java.util.Locale;
import net.minecraft.util.Mth;

/** The approved numbers of each bow. Damage is in health points, times are in ticks. */
public enum Element {
	ECLIPSE(30.0F, 24, 320, 0x94F6FF),
	EARTH(34.0F, 30, 300, 0x9CF070),
	WATER(20.0F, 18, 300, 0x92F7EA),
	WIND(14.0F, 12, 160, 0x96F0D5),
	FIRE(24.0F, 20, 280, 0xFFB52E);

	private static final Element[] VALUES = values();

	public final String key = this.name().toLowerCase(Locale.ROOT);
	public final float damage;
	public final int drawTicks;
	public final int cooldownTicks;
	public final int color;

	Element(float damage, int drawTicks, int cooldownTicks, int color) {
		this.damage = damage;
		this.drawTicks = drawTicks;
		this.cooldownTicks = cooldownTicks;
		this.color = color;
	}

	/** Vanilla's bow curve, stretched to this bow's own draw time. */
	public float pull(int useTicks) {
		float p = Mth.clamp((float) useTicks / this.drawTicks, 0.0F, 1.0F);
		return p >= 1.0F ? 1.0F : (p * p + p * 2.0F) / 3.0F;
	}

	/** Out of range numbers, from a broken save or packet, give the first bow. */
	public static Element byId(int id) {
		return id >= 0 && id < VALUES.length ? VALUES[id] : ECLIPSE;
	}
}
