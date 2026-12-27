package danupon.eclipseblade;

/** Timings (in ticks) shared by the server logic and the client animation. */
public enum ComboStep {
	SLASH(10, 5, 1.0F),
	SWEEP(9, 4, 1.0F),
	SMASH(13, 7, Balance.SMASH_DAMAGE_MULTIPLIER);

	private static final ComboStep[] VALUES = values();

	public final int duration;
	public final int impactTick;
	public final float damageMultiplier;

	ComboStep(int duration, int impactTick, float damageMultiplier) {
		this.duration = duration;
		this.impactTick = impactTick;
		this.damageMultiplier = damageMultiplier;
	}

	public ComboStep next() {
		return VALUES[(this.ordinal() + 1) % VALUES.length];
	}

	public static ComboStep byId(int id) {
		return VALUES[Math.floorMod(id, VALUES.length)];
	}
}
