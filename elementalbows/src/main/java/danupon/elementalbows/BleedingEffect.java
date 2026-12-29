package danupon.elementalbows;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/** Only used without the sword mod. Amplifier 0 to 2 is 1 to 3 stacks. */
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
}
