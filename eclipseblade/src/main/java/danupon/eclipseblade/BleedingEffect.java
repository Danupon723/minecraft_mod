package danupon.eclipseblade;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/** Amplifier 0 to 2 is 1 to 3 stacks. The damage rhythm lives in {@link Bleeding}, not in the remaining duration. */
public class BleedingEffect extends MobEffect {
	public BleedingEffect() {
		super(MobEffectCategory.HARMFUL, 0xA3121B);
	}

	@Override
	public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
		return true;
	}

	@Override
	public boolean applyEffectTick(LivingEntity entity, int amplifier) {
		if (!entity.level().isClientSide) {
			Bleeding.tick(entity, amplifier);
		}
		return true;
	}

	/** Only for a fresh effect, never for a refresh. */
	@Override
	public void onEffectAdded(LivingEntity entity, int amplifier) {
		super.onEffectAdded(entity, amplifier);
		if (!entity.level().isClientSide) {
			entity.setAttached(ModRegistry.WOUND, new Bleeding.Wound());
		}
	}
}
