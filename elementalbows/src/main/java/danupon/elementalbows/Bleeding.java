package danupon.elementalbows;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** One bleed stack per hit of the eclipse bow. With the sword mod installed it is the sword's own bleed, so both share the cap. */
public final class Bleeding {
	private static final ResourceLocation SWORD_BLEEDING = ResourceLocation.fromNamespaceAndPath("eclipseblade", "bleeding");
	private static final int DURATION = 100;
	private static final int MAX_AMPLIFIER = 2;
	private static final int INTERVAL = 20;

	/** The once-a-second clock runs on when a stack is added, so fast hits cannot delay it. Saved with the entity. */
	private record Wound(int clock, Optional<UUID> attacker) {
		static final Codec<Wound> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.INT.fieldOf("clock").forGetter(Wound::clock), UUIDUtil.CODEC.optionalFieldOf("attacker").forGetter(Wound::attacker)
		).apply(instance, Wound::new));
	}

	private static final AttachmentType<Wound> WOUND = AttachmentRegistry.create(ElementalBows.id("wound"), builder -> builder.persistent(Wound.CODEC));
	private static Method swordAddStack;

	private Bleeding() {
	}

	static void init() {
		try {
			// The sword mod's own method also remembers whom to credit for a kill.
			for (Method method : Class.forName("danupon.eclipseblade.Bleeding").getMethods()) {
				if (method.getName().equals("addStack") && method.getParameterCount() == 2
						&& method.getParameterTypes()[0] == LivingEntity.class && method.getParameterTypes()[1] == LivingEntity.class) {
					swordAddStack = method;
				}
			}
		} catch (ClassNotFoundException | LinkageError ignored) {
			// The sword mod is optional.
		}
	}

	static void addStack(LivingEntity target, LivingEntity attacker) {
		if (!target.isAlive()) {
			return;
		}
		Optional<Holder.Reference<MobEffect>> sword = BuiltInRegistries.MOB_EFFECT.getHolder(SWORD_BLEEDING);
		if (sword.isPresent()) {
			if (swordAddStack != null) {
				try {
					swordAddStack.invoke(null, target, attacker);
					return;
				} catch (ReflectiveOperationException e) {
					ElementalBows.LOGGER.warn("Could not use the sword mod's bleed credit, applying the plain effect instead", e);
					swordAddStack = null;
				}
			}
			stack(target, attacker, sword.get());
			return;
		}
		boolean fresh = !target.hasEffect(ModRegistry.BLEEDING);
		if (stack(target, attacker, ModRegistry.BLEEDING)) {
			Wound wound = target.getAttached(WOUND);
			target.setAttached(WOUND, new Wound(fresh || wound == null ? 0 : wound.clock, Optional.of(attacker.getUUID())));
		}
	}

	private static boolean stack(LivingEntity target, LivingEntity attacker, Holder<MobEffect> effect) {
		MobEffectInstance current = target.getEffect(effect);
		int amplifier = current == null ? 0 : Math.min(current.getAmplifier() + 1, MAX_AMPLIFIER);
		return target.addEffect(new MobEffectInstance(effect, DURATION, amplifier, false, false, true), attacker);
	}

	static void tick(LivingEntity entity, int amplifier) {
		if (!(entity.level() instanceof ServerLevel level) || !entity.isAlive() || entity.isSpectator()) {
			return;
		}
		Wound wound = entity.getAttached(WOUND);
		Optional<UUID> attacker = wound == null ? Optional.empty() : wound.attacker;
		int clock = (wound == null ? 0 : wound.clock) + 1;
		entity.setAttached(WOUND, new Wound(clock % INTERVAL, attacker));
		if (clock >= INTERVAL) {
			DamageSource source = new DamageSource(
					level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(ModRegistry.BLEEDING_DAMAGE),
					null, attacker.map(id -> find(level, id)).orElse(null));
			Targets.hurtOutsideCooldown(entity, source, Math.min(amplifier, MAX_AMPLIFIER) + 1);
		}
	}

	private static Entity find(ServerLevel level, UUID id) {
		Entity player = level.getServer().getPlayerList().getPlayer(id);
		return player != null ? player : level.getEntity(id);
	}
}
