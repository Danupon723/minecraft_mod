package danupon.elementalbows.client;

import danupon.elementalbows.Element;
import danupon.elementalbows.ElementalArrow;
import danupon.elementalbows.Payloads;
import danupon.elementalbows.Phoenix;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Trails behind arrows and bursts where they hit. Follows the vanilla Particles option and has a fixed budget per tick. */
final class Motes {
	private static final int BUDGET = 160;
	private static final double MAX_DISTANCE = 64.0;
	private static final float PIXEL = 1.0F / 16.0F;
	/** The glowing colours of each bow. */
	private static final int[][] GLOW = {
			{0xFFFFFF, 0x94F6FF, 0xAB5EFA, 0xE3C4FF},
			{0xD2FFB8, 0x7DF09A, 0x34C465, 0x9CF070},
			{0xD6FBFF, 0x92F0F7, 0x4CCBEA, 0x92F7EA},
			{0xFFFFFF, 0xE6FFF5, 0xA6FFE0, 0x5FE3C2},
			{0xFFFBE0, 0xFFD84A, 0xFF9A22, 0xD8481A}
	};

	static SpriteSet sprites;
	private static int left = BUDGET;

	private Motes() {
	}

	static void tick() {
		left = BUDGET;
	}

	/** How many of the wanted motes the Particles option allows. */
	static int allowed(int wanted, ParticleStatus status) {
		return switch (status) {
			case ALL -> wanted;
			case DECREASED -> (wanted + 1) / 2;
			case MINIMAL -> 0;
		};
	}

	private static int allowed(int wanted, Vec3 at) {
		Minecraft client = Minecraft.getInstance();
		if (sprites == null || client.gameRenderer.getMainCamera().getPosition().distanceToSqr(at) > MAX_DISTANCE * MAX_DISTANCE) {
			return 0;
		}
		return allowed(wanted, client.options.particles().get());
	}

	private static void add(ClientLevel level, Element element, double x, double y, double z, double vx, double vy, double vz, float pixels, int lifetime, float gravity) {
		if (left <= 0) {
			return;
		}
		left--;
		int[] colors = GLOW[element.ordinal()];
		Minecraft.getInstance().particleEngine.add(new Mote(level, x, y, z, vx, vy, vz, colors[level.random.nextInt(colors.length)], pixels * PIXEL / 2.0F, lifetime, gravity, sprites));
	}

	static void arrow(ElementalArrow arrow) {
		if (!arrow.isStuck()) {
			trail(arrow, arrow.element(), arrow.isSkill() ? 6 : 3, arrow.isSkill() ? 3.0F : 2.0F, 0.02);
		}
	}

	static void gale(Projectile arrow) {
		trail(arrow, Element.WIND, 3, 2.0F, 0.02);
	}

	static void phoenix(Phoenix phoenix) {
		trail(phoenix, Element.FIRE, 8, 3.5F, 0.08);
	}

	private static void trail(Projectile projectile, Element element, int wanted, float pixels, double spread) {
		Minecraft client = Minecraft.getInstance();
		if (!(projectile.level() instanceof ClientLevel level) || !BowSettings.is(BowSettings.Toggle.TRAIL)
				|| projectile.getOwner() != client.player && !BowSettings.is(BowSettings.Toggle.OTHERS)) {
			return;
		}
		Vec3 motion = projectile.getDeltaMovement();
		Vec3 at = projectile.position().add(0.0, projectile.getBbHeight() / 2.0, 0.0);
		int count = motion.lengthSqr() < 0.01 ? 0 : allowed(wanted, at);
		RandomSource random = level.random;
		for (int i = 0; i < count; i++) {
			// Spread over the way of the last tick, so a fast arrow leaves a line and not dots.
			double back = (i + random.nextDouble()) / count;
			add(level, element, at.x - motion.x * back, at.y - motion.y * back, at.z - motion.z * back,
					random.nextGaussian() * spread, random.nextGaussian() * spread, random.nextGaussian() * spread, pixels, 8 + random.nextInt(5), 0.0F);
		}
	}

	static void burst(Minecraft client, Payloads.Burst burst) {
		ClientLevel level = client.level;
		if (level == null) {
			return;
		}
		Element element = Element.byId(burst.element());
		Vec3 at = new Vec3(burst.x(), burst.y(), burst.z());
		float radius = Math.clamp(burst.radius(), 0.0F, 8.0F);
		RandomSource random = level.random;
		boolean big = radius > 0.0F;
		int count = allowed(big ? 60 : 20, at);
		for (int i = 0; i < count; i++) {
			double up = random.nextDouble() * 2.0 - 1.0;
			double angle = random.nextDouble() * Math.PI * 2.0;
			double flat = Math.sqrt(1.0 - up * up);
			// Friction 0.88 carries a mote about eight times its first step.
			double speed = (big ? radius : 1.0) / 8.0 * (0.5 + random.nextDouble() * 0.5);
			add(level, element, at.x, at.y + (big ? 0.2 : 0.0), at.z, Math.cos(angle) * flat * speed, (big ? Math.abs(up) : up) * speed, Math.sin(angle) * flat * speed,
					big ? 3.5F : 2.4F, 12 + random.nextInt(6), big ? 0.3F : 0.0F);
		}
		if (big && element == Element.EARTH) {
			BlockState ground = level.getBlockState(BlockPos.containing(at.x, at.y - 0.3, at.z));
			vanilla(level, ParticleTypes.EXPLOSION, at, 5, radius * 0.5, 0.0);
			if (!ground.isAir()) {
				vanilla(level, new BlockParticleOption(ParticleTypes.BLOCK, ground), at, 50, radius * 0.6, 0.25);
			}
		} else if (big && element == Element.FIRE) {
			vanilla(level, ParticleTypes.FLAME, at, 25, 0.3, 0.12);
			vanilla(level, ParticleTypes.LARGE_SMOKE, at, 8, 0.4, 0.03);
		}
	}

	/** Through the level, which applies the Particles option itself. */
	private static void vanilla(ClientLevel level, ParticleOptions type, Vec3 at, int count, double spread, double speed) {
		RandomSource random = level.random;
		for (int i = 0; i < count; i++) {
			level.addParticle(type, at.x + random.nextGaussian() * spread * 0.5, at.y + 0.2 + random.nextDouble() * 0.4, at.z + random.nextGaussian() * spread * 0.5,
					random.nextGaussian() * speed, random.nextDouble() * speed, random.nextGaussian() * speed);
		}
	}
}
