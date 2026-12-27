package danupon.eclipseblade;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import danupon.eclipseblade.mixin.LivingEntityAccessor;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public final class Bleeding {
	private static final int DROP_INTERVAL = 4;

	/** Per-entity bleed clock and the attacker to credit. Saved with the entity. */
	public static final class Wound {
		static final Codec<Wound> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.INT.fieldOf("clock").forGetter(wound -> wound.clock),
				UUIDUtil.CODEC.optionalFieldOf("attacker").forGetter(wound -> Optional.ofNullable(wound.attacker))
		).apply(instance, (clock, attacker) -> {
			Wound wound = new Wound();
			wound.clock = clock;
			wound.attacker = attacker.orElse(null);
			return wound;
		}));

		private int clock;
		private UUID attacker;
	}

	private Bleeding() {
	}

	/** Adds one stack and restarts the timer. The once-per-second clock keeps running, so fast hits cannot delay it. */
	public static void addStack(LivingEntity target, LivingEntity attacker) {
		if (!target.isAlive()) {
			return;
		}
		MobEffectInstance current = target.getEffect(ModRegistry.BLEEDING);
		int amplifier = current == null ? 0 : Math.min(current.getAmplifier() + 1, Balance.BLEED_MAX_STACKS - 1);
		// Vanilla swirl particles are hidden; blood drops are sent from tick() instead.
		if (target.addEffect(new MobEffectInstance(ModRegistry.BLEEDING, Balance.BLEED_DURATION_TICKS, amplifier, false, false, true), attacker)) {
			target.getAttachedOrCreate(ModRegistry.WOUND).attacker = attacker.getUUID();
		}
	}

	static void tick(LivingEntity entity, int amplifier) {
		if (!(entity.level() instanceof ServerLevel level) || !entity.isAlive() || entity.isSpectator()) {
			return;
		}
		int stacks = Math.min(amplifier + 1, Balance.BLEED_MAX_STACKS);
		Wound wound = entity.getAttachedOrCreate(ModRegistry.WOUND);
		wound.clock++;
		if (wound.clock % DROP_INTERVAL == 0) {
			level.sendParticles(ModRegistry.BLOOD_DROP, entity.getX(), entity.getY(0.55), entity.getZ(), stacks,
					entity.getBbWidth() * 0.25, entity.getBbHeight() * 0.18, entity.getBbWidth() * 0.25, 0.0);
		}
		if (wound.clock >= Balance.BLEED_INTERVAL_TICKS) {
			wound.clock = 0;
			BleedDamageSource source = new BleedDamageSource(
					level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(ModRegistry.BLEEDING_DAMAGE),
					findAttacker(level, wound.attacker));
			ModSounds.play(level, entity.position(), ModSounds.BLEED, 0.35F, 0.95F + level.random.nextFloat() * 0.1F);
			hurtOutsideCooldown(entity, source, stacks * Balance.BLEED_DAMAGE_PER_STACK);
		}
	}

	private static Entity findAttacker(ServerLevel level, UUID id) {
		if (id == null) {
			return null;
		}
		Entity player = level.getServer().getPlayerList().getPlayer(id);
		return player != null ? player : level.getEntity(id);
	}

	/** Deals damage that neither respects nor changes the target's hurt invulnerability, so it never eats a sword hit. */
	public static boolean hurtOutsideCooldown(LivingEntity target, DamageSource source, float amount) {
		LivingEntityAccessor accessor = (LivingEntityAccessor) target;
		int invulnerableTime = target.invulnerableTime;
		float lastHurt = accessor.eclipseblade$getLastHurt();
		target.invulnerableTime = 0;
		boolean hurt = target.hurt(source, amount);
		target.invulnerableTime = invulnerableTime;
		accessor.eclipseblade$setLastHurt(lastHurt);
		return hurt;
	}
}
