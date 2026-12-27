package danupon.eclipseblade.client;

import danupon.eclipseblade.ComboSwordItem;
import danupon.eclipseblade.Payloads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Particle bursts of the earth slam, the fire ring and the dragon's explosion. */
final class BurstEffects {
	private static final int RING_ARCS = 8;

	private BurstEffects() {
	}

	static void play(Minecraft client, Payloads.PlayBurst burst) {
		ClientLevel level = client.level;
		if (level == null || !(burst.sword() instanceof ComboSwordItem sword)) {
			return;
		}
		Vec3 at = burst.position();
		RandomSource random = level.random;
		switch (burst.kind()) {
			case Payloads.PlayBurst.EARTH_SLAM -> {
				SlashParticle.spawnRing(client, sword, at.add(0.0, 0.25, 0.0), burst.radius(), RING_ARCS);
				BlockState ground = level.getBlockState(BlockPos.containing(at.x, at.y - 0.2, at.z));
				if (!ground.isAir()) {
					ParticleOptions debris = new BlockParticleOption(ParticleTypes.BLOCK, ground);
					for (int i = 0; i < 90; i++) {
						float angle = random.nextFloat() * Mth.TWO_PI;
						double distance = 0.6 + random.nextDouble() * (burst.radius() - 0.6);
						level.addParticle(debris, at.x + Mth.cos(angle) * distance, at.y + 0.1, at.z + Mth.sin(angle) * distance,
								Mth.cos(angle) * 0.15, 0.3 + random.nextDouble() * 0.35, Mth.sin(angle) * 0.15);
					}
				}
				ring(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, at.add(0.0, 0.15, 0.0), 1.0, 14, 0.09, 0.01);
			}
			case Payloads.PlayBurst.FIRE_RING -> {
				SlashParticle.spawnRing(client, sword, at.add(0.0, 0.7, 0.0), burst.radius(), RING_ARCS);
				ring(level, ParticleTypes.FLAME, at.add(0.0, 0.3, 0.0), 0.5, 40, 0.28, 0.02);
				ring(level, ParticleTypes.FLAME, at.add(0.0, 0.8, 0.0), 0.5, 40, 0.24, 0.01);
				ring(level, ParticleTypes.LAVA, at.add(0.0, 0.3, 0.0), 1.5, 8, 0.0, 0.0);
			}
			case Payloads.PlayBurst.FIRE_EXPLOSION -> {
				level.addParticle(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 0.0, 0.0, 0.0);
				for (int i = 0; i < 90; i++) {
					Vec3 out = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().scale(0.1 + random.nextDouble() * 0.22);
					level.addParticle(i % 5 == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.FLAME, at.x, at.y, at.z, out.x, out.y, out.z);
				}
				for (int i = 0; i < 12; i++) {
					level.addParticle(ParticleTypes.LAVA, at.x, at.y, at.z, 0.0, 0.0, 0.0);
				}
			}
			default -> {
			}
		}
	}

	private static void ring(ClientLevel level, ParticleOptions particle, Vec3 center, double radius, int count, double speed, double lift) {
		for (int i = 0; i < count; i++) {
			float angle = Mth.TWO_PI * i / count;
			level.addParticle(particle, center.x + Mth.cos(angle) * radius, center.y, center.z + Mth.sin(angle) * radius,
					Mth.cos(angle) * speed, lift, Mth.sin(angle) * speed);
		}
	}
}
