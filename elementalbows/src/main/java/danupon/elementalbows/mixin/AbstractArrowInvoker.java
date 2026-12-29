package danupon.elementalbows.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Lets our arrow apply what a tipped, spectral or modded arrow does after a hit. */
@Mixin(AbstractArrow.class)
public interface AbstractArrowInvoker {
	@Invoker("doPostHurtEffects")
	void elementalbows$doPostHurtEffects(LivingEntity target);
}
