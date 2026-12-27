package danupon.elementalwings.client;

import danupon.elementalwings.client.mixin.FireworkRocketEntityAccessor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;

/** What the client remembers about one player: how the wings are held right now, and the trail behind them. */
final class Wearer {
	private static final float OPEN_SECONDS = 0.25F;
	private static final float FOLD_SECONDS = 0.45F;
	private static final float DIVE_SECONDS = 0.35F;
	private static final float DIVE_PITCH = 50;
	private static final int AIR_TICKS = 3; // Walking down a step does not open the wings.
	private static final int BOOST_TICKS = 16;

	final float[] angles = new float[4];
	final Trail trail = new Trail();
	/** Blocks per second. */
	float speed;
	int lastSeenTick;
	boolean local;
	private int airTicks;
	private int boostTicks;
	private float open;
	private float fly;
	private float dive;
	private float beat = 1;
	private double foldPhase;
	private double openPhase;
	private double flyPhase;

	Wearer(int seed) {
		// Nobody flaps in step.
		double offset = Math.floorMod(seed, 1000) / 1000.0 * Math.PI * 2;
		this.foldPhase = offset;
		this.openPhase = offset;
		this.flyPhase = offset;
		this.updateAngles();
	}

	void tick(AbstractClientPlayer player) {
		boolean airborne = !player.onGround() && !player.isPassenger() && !player.isInWater() && !player.isInLava() && !player.onClimbable()
				&& !player.isSleeping() && !player.isVisuallySwimming();
		this.airTicks = airborne ? this.airTicks + 1 : 0;
		this.boostTicks = Math.max(0, this.boostTicks - 1);
		if (player.isFallFlying()) {
			for (FireworkRocketEntity rocket : player.level().getEntitiesOfClass(FireworkRocketEntity.class, player.getBoundingBox().inflate(6))) {
				if (((FireworkRocketEntityAccessor) rocket).elementalwings$attachedTo() == player) {
					this.boostTicks = BOOST_TICKS;
				}
			}
		}
		double dx = player.getX() - player.xo;
		double dy = player.getY() - player.yo;
		double dz = player.getZ() - player.zo;
		this.speed = Mth.lerp(0.4F, this.speed, (float) Math.min(200, Math.sqrt(dx * dx + dy * dy + dz * dz) * 20));
	}

	void animate(AbstractClientPlayer player, float seconds) {
		boolean flying = player.isFallFlying();
		boolean opened = flying || this.airTicks >= AIR_TICKS;
		boolean diving = flying && this.boostTicks == 0 && player.getXRot() > DIVE_PITCH;
		boolean rising = this.airTicks > 12 && player.getY() - player.yo > 0.12;
		this.animate(opened, flying, diving, this.boostTicks > 0 || rising, seconds);
	}

	/** Once per frame. Linear in time, so the frame rate does not matter. */
	void animate(boolean opened, boolean flying, boolean diving, boolean fast, float seconds) {
		this.open = approach(this.open, opened, seconds / OPEN_SECONDS, seconds / FOLD_SECONDS);
		this.fly = approach(this.fly, flying, seconds / OPEN_SECONDS, seconds / FOLD_SECONDS);
		this.dive = approach(this.dive, diving, seconds / DIVE_SECONDS, seconds / DIVE_SECONDS);
		this.beat = Mth.lerp(1 - (float) Math.exp(-seconds * 6), this.beat, fast ? 2 : 1);
		this.foldPhase += 1.5 * seconds;
		this.openPhase += 1.7 * seconds * this.beat;
		this.flyPhase += 2.2 * seconds * this.beat * (1 - this.dive);
		this.updateAngles();
	}

	private static float approach(float value, boolean up, float upStep, float downStep) {
		return up ? Math.min(1, value + upStep) : Math.max(0, value - downStep);
	}

	private static float smooth(float x) {
		return x * x * (3 - 2 * x);
	}

	private static float sin(double phase) {
		return (float) Math.sin(phase);
	}

	private void updateAngles() {
		float open = smooth(this.open);
		float fly = smooth(this.fly);
		float dive = smooth(this.dive);
		float o = sin(this.openPhase);
		float f = sin(this.flyPhase);
		this.set(0, open, fly, -20, 9 * o - 2, Mth.lerp(dive, 4 + 5 * f, -14));
		this.set(1, open, fly, -2 + sin(this.foldPhase), 3 * o, Mth.lerp(dive, -34 + 9 * f, -50));
		this.set(2, open, fly, -68, 3 * sin(this.openPhase - 0.6), Mth.lerp(dive, 4 + 8 * sin(this.flyPhase - 0.7), 4));
		this.set(3, open, fly, -58, 5 * sin(this.openPhase - 1.1), Mth.lerp(dive, -14 + 10 * sin(this.flyPhase - 1.3), -14));
	}

	private void set(int joint, float open, float fly, float folded, float opened, float flying) {
		this.angles[joint] = Mth.lerp(fly, Mth.lerp(open, folded, opened), flying);
	}
}
