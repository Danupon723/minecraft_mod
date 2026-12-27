package danupon.eclipseblade;

/** Every balance number of the mod, in one place. Damage is in HP (2 HP is one heart), times in ticks unless named otherwise. */
public final class Balance {
	/** Total values as shown in the tooltip, not bonuses. */
	public record Sword(int attackDamage, float attackSpeed, int durability, int enchantability) {
	}

	public static final Sword ECLIPSE_BLADE = new Sword(32, 1.3F, 2500, 18);
	public static final Sword EARTH_BLADE = new Sword(30, 1.2F, 2300, 16);
	public static final Sword FIRE_BLADE = new Sword(26, 1.6F, 2300, 16);
	public static final Sword WATER_BLADE = new Sword(22, 1.8F, 2300, 16);
	public static final Sword WIND_BLADE = new Sword(20, 2.0F, 2300, 16);

	public static final float BLEED_DAMAGE_PER_STACK = 1.0F;
	public static final int BLEED_MAX_STACKS = 3;
	public static final int BLEED_DURATION_TICKS = 100;
	public static final int BLEED_INTERVAL_TICKS = 20;

	/** A click later than this after the last one starts the combo again. */
	public static final int COMBO_WINDOW_TICKS = 30;
	public static final float SMASH_DAMAGE_MULTIPLIER = 1.3F;
	/** Waves, rings and slams of the third hit, relative to the sword's damage. */
	public static final float AREA_DAMAGE_MULTIPLIER = 0.5F;
	public static final float WAVE_DISTANCE = 6.0F;

	public static final int EARTH_SLOW_TICKS = 40;
	public static final float EARTH_SLAM_RADIUS = 3.5F;
	public static final float EARTH_SPIKES_DAMAGE = 20.0F;
	public static final int EARTH_SPIKES_LENGTH = 8;
	public static final int EARTH_SPIKES_COOLDOWN = 12 * 20;

	public static final float FIRE_BURN_SECONDS = 5.0F;
	public static final float FIRE_RING_RADIUS = 3.5F;
	public static final float FIRE_RING_BURN_SECONDS = 3.0F;
	public static final float FIRE_DRAGON_DAMAGE = 24.0F;
	public static final float FIRE_DRAGON_SPEED = 1.0F;
	public static final float FIRE_DRAGON_RANGE = 32.0F;
	public static final float FIRE_DRAGON_RADIUS = 3.0F;
	public static final float FIRE_DRAGON_BURN_SECONDS = 4.0F;
	public static final int FIRE_DRAGON_COOLDOWN = 14 * 20;

	public static final int WATER_SLOW_TICKS = 40;
	public static final float WATER_HEAL = 1.0F;
	public static final float WATER_WAVE_DISTANCE = 6.0F;
	public static final double WATER_PRISON_RANGE = 12.0;
	public static final int WATER_PRISON_TICKS = 60;
	public static final int WATER_PRISON_COOLDOWN = 15 * 20;

	public static final float WIND_KNOCKBACK = 0.6F;
	public static final float WIND_BLADE_DISTANCE = 7.0F;
	public static final float WIND_BLADE_SPREAD_DEGREES = 22.0F;
	public static final float GALE_STEP_DAMAGE = 14.0F;
	public static final double GALE_STEP_DISTANCE = 8.0;
	public static final int GALE_STEP_TICKS = 6;
	public static final float GALE_STEP_MAX_UP_DEGREES = 25.0F;
	public static final int GALE_STEP_COOLDOWN = 6 * 20;

	/** With the full matching armor set of the armor mod. */
	public static final float ARMOR_SET_COOLDOWN_MULTIPLIER = 0.75F;

	private Balance() {
	}
}
