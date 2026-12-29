package danupon.elementalbows.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
	@Accessor("lastHurt")
	float elementalbows$getLastHurt();

	@Accessor("lastHurt")
	void elementalbows$setLastHurt(float value);
}
