package danupon.eclipsearmor;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import danupon.eclipsearmor.mixin.LivingEntityAccessor;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** The active skill of each set: validation, cooldown and effects. All of it runs on the server. */
public final class Skills {
	public static final ResourceKey<DamageType> FIRE_NOVA = ResourceKey.create(Registries.DAMAGE_TYPE, EclipseArmor.id("fire_nova"));
	public static final double EARTH_RADIUS = 5;
	public static final double WATER_RANGE = 7;
	public static final double WIND_RADIUS = 7;
	public static final double FIRE_RADIUS = 5;
	public static final float WATER_HEAL = 8.0F;
	public static final float FIRE_DAMAGE = 20.0F;
	public static final int WIND_PULL_TICKS = 20;
	public static final int SHADOW_TICKS = 80;
	public static final float SHADOW_STRIKE_MULTIPLIER = 1.5F;
	/** Cosine of half the wave's angle: 60 degrees to each side. */
	private static final double WATER_CONE = 0.5;
	private static final double FORGET_RADIUS = 48;

	/** When the skill is ready again, in game time. One timer for all sets, saved and kept through death. */
	public record Cooldown(long end, int total) {
		static final Codec<Cooldown> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.LONG.fieldOf("end").forGetter(Cooldown::end),
				Codec.INT.fieldOf("total").forGetter(Cooldown::total)).apply(instance, Cooldown::new));
	}

	/** An effect that plays out over several ticks. Returns false when it is over. */
	@FunctionalInterface
	private interface Running {
		boolean tick(int age);
	}

	private static final class Task {
		private final ServerPlayer player;
		private final ServerLevel level;
		private final Running effect;
		private int age;

		private Task(ServerPlayer player, Running effect) {
			this.player = player;
			this.level = player.serverLevel();
			this.effect = effect;
		}

		private boolean tick() {
			return this.player.isAlive() && !this.player.hasDisconnected() && this.player.level() == this.level
					&& this.effect.tick(this.age++);
		}
	}

	private static final AttachmentType<Cooldown> COOLDOWN = AttachmentRegistry.create(
			EclipseArmor.id("skill_cooldown"), builder -> builder.persistent(Cooldown.CODEC).copyOnDeath());
	private static final AttachmentType<Long> SHADOW_END = AttachmentRegistry.create(EclipseArmor.id("shadow_end"));
	private static final List<Task> TASKS = new ArrayList<>();

	private Skills() {
	}

	static void init() {
		ServerPlayNetworking.registerGlobalReceiver(Payloads.UseSkill.TYPE, (payload, context) -> tryUse(context.player()));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (Task task : List.copyOf(TASKS)) {
				if (!task.tick()) {
					TASKS.remove(task);
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> TASKS.clear());
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sendCooldown(handler.getPlayer()));
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			sendCooldown(newPlayer);
			Payloads.sendToViewers(newPlayer, new Payloads.Shadow(newPlayer.getId(), shadowTicksLeft(newPlayer)));
		});
		EntityTrackingEvents.START_TRACKING.register((entity, viewer) -> {
			if (entity instanceof ServerPlayer player) {
				Payloads.send(viewer, new Payloads.Shadow(player.getId(), shadowTicksLeft(player)));
			}
		});
	}

	public static int cooldownLeft(ServerPlayer player) {
		Cooldown cooldown = player.getAttached(COOLDOWN);
		return cooldown == null ? 0 : (int) Mth.clamp(cooldown.end - player.level().getGameTime(), 0, cooldown.total);
	}

	private static void sendCooldown(ServerPlayer player) {
		Cooldown cooldown = player.getAttached(COOLDOWN);
		Payloads.send(player, new Payloads.Cooldown(cooldownLeft(player), cooldown == null ? 0 : cooldown.total));
	}

	/** Uses the skill of the worn set if everything allows it. */
	public static boolean tryUse(ServerPlayer player) {
		Element set = Element.wornBy(player);
		if (set == null || !player.isAlive() || player.isSpectator()) {
			return false;
		}
		int left = cooldownLeft(player);
		if (left > 0) {
			player.displayClientMessage(Component.translatable("message.eclipsearmor.cooldown", Mth.positiveCeilDiv(left, 20)), true);
			return false;
		}
		int total = set.cooldownTicks(set.isMatchingSwordHeld(player));
		player.setAttached(COOLDOWN, new Cooldown(player.level().getGameTime() + total, total));
		sendCooldown(player);
		ModSounds.play(player, ModSounds.SKILL.get(set), 1.0F);
		switch (set) {
			case EARTH -> earth(player);
			case WATER -> water(player);
			case WIND -> wind(player);
			case FIRE -> fire(player);
			case ECLIPSE -> eclipse(player);
		}
		return true;
	}

	private static void run(ServerPlayer player, Running effect) {
		TASKS.add(new Task(player, effect));
	}

	// ---- earth ----

	private static void earth(ServerPlayer player) {
		Vec3 center = player.position();
		for (LivingEntity target : Targets.enemiesAround(player, center, EARTH_RADIUS)) {
			Vec3 motion = target.getDeltaMovement();
			Targets.setMotion(target, new Vec3(motion.x * 0.3, 0.95, motion.z * 0.3));
			target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1), player);
		}
		run(player, age -> {
			if (age % 2 == 0) {
				int ring = age / 2;
				StonePillar.spawnRing(player.serverLevel(), center, 1.8 + ring * 1.4, 7 + ring * 3);
			}
			return age < 4;
		});
	}

	// ---- water ----

	private static void water(ServerPlayer player) {
		player.heal(WATER_HEAL);
		Vec3 center = player.position();
		Vec3 forward = Vec3.directionFromRotation(0, player.getYRot());
		Set<UUID> pushed = new HashSet<>();
		run(player, age -> {
			double reach = Math.min(WATER_RANGE, 1.4 + age * 0.7);
			ServerLevel level = player.serverLevel();
			double step = 0.35 / reach;
			for (double angle = -Math.PI / 3; angle <= Math.PI / 3; angle += step) {
				Vec3 direction = forward.yRot((float) angle);
				double x = center.x + direction.x * reach;
				double z = center.z + direction.z * reach;
				level.sendParticles(ParticleTypes.SPLASH, x, center.y + 0.7, z, 5, 0.15, 0.45, 0.15, 0.2);
				level.sendParticles(ParticleTypes.FALLING_WATER, x, center.y + 1.4, z, 2, 0.15, 0.3, 0.15, 0);
				level.sendParticles(ParticleTypes.BUBBLE_POP, x, center.y + 1.2, z, 1, 0.1, 0.3, 0.1, 0.03);
				if (level.random.nextInt(4) == 0) {
					level.sendParticles(ParticleTypes.CLOUD, x, center.y + 1.5, z, 1, 0.1, 0.1, 0.1, 0.02);
				}
			}
			for (LivingEntity target : Targets.enemiesAround(player, center, reach)) {
				Vec3 offset = target.position().subtract(center).multiply(1, 0, 1);
				boolean inCone = offset.lengthSqr() < 1 || offset.normalize().dot(forward) >= WATER_CONE;
				if (inCone && pushed.add(target.getUUID())) {
					Vec3 away = offset.lengthSqr() < 0.01 ? forward : offset.normalize();
					Targets.setMotion(target, new Vec3(away.x * 1.5, 0.4, away.z * 1.5));
				}
			}
			return reach < WATER_RANGE;
		});
	}

	// ---- wind ----

	private static void wind(ServerPlayer player) {
		Vec3 center = player.position();
		run(player, age -> {
			ServerLevel level = player.serverLevel();
			for (int i = 0; i < 26; i++) {
				double height = i * 0.2;
				double radius = 0.5 + height * 0.45;
				double angle = age * 0.6 + i * 0.75;
				double x = center.x + Math.cos(angle) * radius;
				double z = center.z + Math.sin(angle) * radius;
				level.sendParticles(ParticleTypes.CLOUD, x, center.y + height, z, 1, 0.05, 0.05, 0.05, 0);
				level.sendParticles(ParticleTypes.SMALL_GUST, center.x - (x - center.x), center.y + height, center.z - (z - center.z), i % 3 == 0 ? 1 : 0, 0, 0, 0, 0);
			}
			boolean launch = age >= WIND_PULL_TICKS;
			for (LivingEntity target : Targets.enemiesAround(player, center, WIND_RADIUS)) {
				if (launch) {
					Targets.setMotion(target, new Vec3(target.getDeltaMovement().x * 0.2, 1.15, target.getDeltaMovement().z * 0.2));
					continue;
				}
				Vec3 inward = center.subtract(target.position()).multiply(1, 0, 1);
				double distance = inward.length();
				Vec3 pull = distance < 1 ? Vec3.ZERO : inward.scale(Math.min(0.5, distance * 0.2) / distance);
				Targets.setMotion(target, new Vec3(pull.x, Math.max(target.getDeltaMovement().y, target.onGround() ? 0.1 : -0.1), pull.z));
			}
			if (launch) {
				level.sendParticles(ParticleTypes.GUST_EMITTER_SMALL, center.x, center.y + 1, center.z, 1, 0, 0, 0, 0);
			}
			return !launch;
		});
	}

	// ---- fire ----

	private static void fire(ServerPlayer player) {
		Vec3 center = player.position();
		Set<UUID> burned = new HashSet<>();
		ring(player.serverLevel(), ParticleTypes.LAVA, center, 0.8, 12, 0.3);
		run(player, age -> {
			double radius = Math.min(FIRE_RADIUS, 1 + age * 0.6);
			ServerLevel level = player.serverLevel();
			int points = (int) (radius * 14);
			ring(level, ParticleTypes.FLAME, center, radius, points, 0.2);
			ring(level, ParticleTypes.FLAME, center, radius, points / 2, 0.9);
			ring(level, ParticleTypes.SMALL_FLAME, center, radius * 0.85, points / 2, 0.4);
			ring(level, ParticleTypes.LARGE_SMOKE, center, radius * 0.8, points / 5, 0.6);
			ring(level, ParticleTypes.LAVA, center, radius, points / 6, 0.2);
			DamageSource source = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(FIRE_NOVA), player);
			for (LivingEntity target : Targets.enemiesAround(player, center, radius)) {
				if (burned.add(target.getUUID())) {
					target.hurt(source, FIRE_DAMAGE);
				}
			}
			return radius < FIRE_RADIUS;
		});
	}

	private static void ring(ServerLevel level, ParticleOptions particle, Vec3 center, double radius, int points, double height) {
		for (int i = 0; i < points; i++) {
			double angle = Math.PI * 2 * i / points + level.random.nextFloat() * 0.1;
			level.sendParticles(particle, center.x + Math.cos(angle) * radius, center.y + height, center.z + Math.sin(angle) * radius,
					1, 0.05, 0.15, 0.05, 0.02);
		}
	}

	// ---- eclipse ----

	private static void eclipse(ServerPlayer player) {
		ServerLevel level = player.serverLevel();
		DustParticleOptions purple = new DustParticleOptions(new Vector3f(0.4F, 0.1F, 0.85F), 2.0F);
		level.sendParticles(purple, player.getX(), player.getY(0.5), player.getZ(), 60, 0.4, 0.6, 0.4, 0);
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY(0.5), player.getZ(), 80, 0.4, 0.7, 0.4, 0.15);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, player.getX(), player.getY(0.3), player.getZ(), 25, 0.4, 0.5, 0.4, 0.03);
		player.setAttached(SHADOW_END, level.getGameTime() + SHADOW_TICKS);
		player.setInvisible(true);
		Payloads.sendToViewers(player, new Payloads.Shadow(player.getId(), SHADOW_TICKS));
		makeMobsForget(player);
	}

	private static int shadowTicksLeft(ServerPlayer player) {
		Long end = player.getAttached(SHADOW_END);
		return end == null ? 0 : (int) Mth.clamp(end - player.level().getGameTime(), 0, SHADOW_TICKS);
	}

	public static boolean isInShadow(ServerPlayer player) {
		return shadowTicksLeft(player) > 0;
	}

	/** Called every tick for every living player, with the set they wear. */
	static void tickPlayer(ServerPlayer player, Element set) {
		if (!player.hasAttached(SHADOW_END)) {
			return;
		}
		if (!isInShadow(player) || set != Element.ECLIPSE || player.isSpectator()) {
			endShadow(player);
		} else if (player.level().getGameTime() % 5 == 0) {
			makeMobsForget(player);
		}
	}

	public static void endShadow(ServerPlayer player) {
		player.removeAttached(SHADOW_END);
		// Back to whatever potions and game mode say.
		((LivingEntityAccessor) player).eclipsearmor$updateInvisibilityStatus();
		Payloads.sendToViewers(player, new Payloads.Shadow(player.getId(), 0));
		player.serverLevel().sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY(0.5), player.getZ(), 40, 0.3, 0.6, 0.3, 0.1);
	}

	/** The player in shadow who deals this damage as a direct melee hit, or null. */
	public static ServerPlayer shadowStriker(DamageSource source) {
		return source.is(DamageTypes.PLAYER_ATTACK) && source.getDirectEntity() instanceof ServerPlayer player
				&& source.getEntity() == player && isInShadow(player) ? player : null;
	}

	private static void makeMobsForget(ServerPlayer player) {
		for (Mob mob : player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(FORGET_RADIUS))) {
			if (mob.getTarget() == player) {
				mob.setTarget(null);
				mob.getNavigation().stop();
			}
			if (mob.getLastHurtByMob() == player) {
				mob.setLastHurtByMob(null);
			}
			if (mob instanceof NeutralMob neutral && player.getUUID().equals(neutral.getPersistentAngerTarget())) {
				neutral.stopBeingAngry();
			}
			if (mob instanceof Warden warden) {
				warden.clearAnger(player);
			}
			if (mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
					&& mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) == player) {
				mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
			}
			if (mob.getBrain().hasMemoryValue(MemoryModuleType.ANGRY_AT)
					&& mob.getBrain().getMemory(MemoryModuleType.ANGRY_AT).filter(player.getUUID()::equals).isPresent()) {
				mob.getBrain().eraseMemory(MemoryModuleType.ANGRY_AT);
			}
		}
	}
}
