package danupon.eclipsearmor;

import danupon.eclipsearmor.mixin.LivingEntityAccessor;
import java.lang.reflect.Method;
import java.util.Optional;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import org.joml.Vector3f;

/** What a full set does when its wearer is hit by a living attacker. */
public final class HitEffects {
	public static final TagKey<DamageType> NO_HIT_EFFECTS = TagKey.create(Registries.DAMAGE_TYPE, EclipseArmor.id("no_hit_effects"));
	public static final ResourceLocation BLEEDING_ID = ResourceLocation.fromNamespaceAndPath("eclipseblade", "bleeding");
	public static final float SHIELD_CHANCE = 0.25F;
	public static final float DODGE_CHANCE = 0.2F;
	public static final float WATER_HEAL = 2.0F;
	public static final int WATER_HEAL_INTERVAL = 20;
	public static final int BLEED_INTERVAL = 60;
	private static final int BLEED_TICKS = 100;
	private static final int BLEED_MAX_AMPLIFIER = 2;
	private static final int SOUND_INTERVAL = 10;

	/** Game times of the last heal, bleed and sound. Per wearer, not saved. */
	private static final class Timers {
		private long heal = Long.MIN_VALUE / 2;
		private long bleed = Long.MIN_VALUE / 2;
		private long sound = Long.MIN_VALUE / 2;
	}

	private static final AttachmentType<Timers> TIMERS = AttachmentRegistry.createDefaulted(EclipseArmor.id("hit_timers"), Timers::new);

	private static boolean running;
	private static Method addStack;

	private HitEffects() {
	}

	static void init() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(entity instanceof ServerPlayer player) || !tryDodge(player, source, amount));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (!blocked && entity instanceof ServerPlayer player) {
				afterHit(player, source);
			}
		});
		try {
			// The sword mod credits bleeding kills through its own method. Without it the plain effect is used.
			for (Method method : Class.forName("danupon.eclipseblade.Bleeding").getMethods()) {
				if (method.getName().equals("addStack") && method.getParameterCount() == 2
						&& method.getParameterTypes()[0] == LivingEntity.class && method.getParameterTypes()[1] == LivingEntity.class) {
					addStack = method;
				}
			}
		} catch (ClassNotFoundException | LinkageError ignored) {
			// The sword mod is optional.
		}
	}

	private static LivingEntity attackerOf(ServerPlayer player, DamageSource source) {
		return !running && source.getEntity() instanceof LivingEntity attacker && attacker != player && !source.is(NO_HIT_EFFECTS)
				? attacker : null;
	}

	private static boolean tryDodge(ServerPlayer player, DamageSource source, float amount) {
		LivingEntity attacker = attackerOf(player, source);
		if (attacker == null || amount <= 0 || Element.wornBy(player) != Element.WIND || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
				|| player.isDamageSourceBlocked(source)) {
			return false;
		}
		LivingEntityAccessor accessor = (LivingEntityAccessor) player;
		if (player.invulnerableTime > 10 && amount <= accessor.eclipsearmor$getLastHurt()) {
			return false; // Vanilla ignores this hit anyway.
		}
		if (player.getRandom().nextFloat() >= DODGE_CHANCE) {
			return false;
		}
		// The usual grace period, or a slime touching the player would simply roll again next tick.
		player.invulnerableTime = 20;
		accessor.eclipsearmor$setLastHurt(amount);
		gust(player, attacker);
		player.serverLevel().sendParticles(ParticleTypes.GUST, player.getX(), player.getY(0.5), player.getZ(), 1, 0, 0, 0, 0);
		playHitSound(player, ModSounds.WIND_DODGE);
		return true;
	}

	private static void afterHit(ServerPlayer player, DamageSource source) {
		LivingEntity attacker = attackerOf(player, source);
		Element set = attacker == null ? null : Element.wornBy(player);
		if (set == null) {
			return;
		}
		running = true;
		try {
			boolean enemy = Targets.isEnemy(player, attacker);
			Timers timers = player.getAttachedOrCreate(TIMERS);
			long now = player.level().getGameTime();
			switch (set) {
				case EARTH -> {
					burst(player, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), 30, 0.15);
					if (player.getRandom().nextFloat() < SHIELD_CHANCE && SetBonus.startShield(player)) {
						burst(player, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.EMERALD_BLOCK.defaultBlockState()), 40, 0.2);
						ModSounds.play(player, ModSounds.EARTH_SHIELD, 0.7F);
					}
				}
				case WATER -> {
					burst(player, ParticleTypes.SPLASH, 40, 0.3);
					burst(player, ParticleTypes.BUBBLE_POP, 12, 0.08);
					if (enemy) {
						attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0), player);
					}
					if (now - timers.heal >= WATER_HEAL_INTERVAL) {
						timers.heal = now;
						player.heal(WATER_HEAL);
					}
				}
				case WIND -> gust(player, enemy ? attacker : null);
				case FIRE -> {
					burst(player, ParticleTypes.FLAME, 30, 0.12);
					burst(player, ParticleTypes.LAVA, 5, 0);
					if (enemy) {
						attacker.igniteForSeconds(4);
					}
				}
				case ECLIPSE -> {
					burst(player, new DustParticleOptions(new Vector3f(0.45F, 0.15F, 0.9F), 1.5F), 25, 0);
					burst(player, ParticleTypes.REVERSE_PORTAL, 30, 0.1);
					if (enemy && now - timers.bleed >= BLEED_INTERVAL && bleed(player, attacker)) {
						timers.bleed = now;
					}
				}
			}
			playHitSound(player, ModSounds.HIT.get(set));
		} finally {
			running = false;
		}
	}

	private static void playHitSound(ServerPlayer player, net.minecraft.sounds.SoundEvent sound) {
		Timers timers = player.getAttachedOrCreate(TIMERS);
		long now = player.level().getGameTime();
		if (now - timers.sound >= SOUND_INTERVAL) {
			timers.sound = now;
			ModSounds.play(player, sound, 0.7F);
		}
	}

	private static void gust(ServerPlayer player, LivingEntity attacker) {
		burst(player, ParticleTypes.SMALL_GUST, 6, 0);
		burst(player, ParticleTypes.CLOUD, 14, 0.12);
		if (attacker != null && Targets.isEnemy(player, attacker)) {
			attacker.knockback(1.2, player.getX() - attacker.getX(), player.getZ() - attacker.getZ());
			attacker.hurtMarked = true;
		}
	}

	private static void burst(ServerPlayer player, ParticleOptions particle, int count, double speed) {
		ServerLevel level = player.serverLevel();
		level.sendParticles(particle, player.getX(), player.getY(0.55), player.getZ(), count, 0.4, 0.5, 0.4, speed);
	}

	/** One bleed stack from the sword mod. Quietly does nothing without it. */
	private static boolean bleed(ServerPlayer player, LivingEntity attacker) {
		Optional<Holder.Reference<MobEffect>> effect = BuiltInRegistries.MOB_EFFECT.getHolder(BLEEDING_ID);
		if (effect.isEmpty()) {
			return false;
		}
		if (addStack != null) {
			try {
				addStack.invoke(null, attacker, player);
				return true;
			} catch (ReflectiveOperationException e) {
				EclipseArmor.LOGGER.warn("Could not use the sword mod's bleed credit, applying the plain effect instead", e);
				addStack = null;
			}
		}
		MobEffectInstance current = attacker.getEffect(effect.get());
		int amplifier = current == null ? 0 : Math.min(current.getAmplifier() + 1, BLEED_MAX_AMPLIFIER);
		return attacker.addEffect(new MobEffectInstance(effect.get(), BLEED_TICKS, amplifier, false, false, true), player);
	}
}
