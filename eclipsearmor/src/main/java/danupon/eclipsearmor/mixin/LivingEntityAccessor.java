package danupon.eclipsearmor.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
	@Accessor("lastHurt")
	float eclipsearmor$getLastHurt();

	@Accessor("lastHurt")
	void eclipsearmor$setLastHurt(float amount);

	@Invoker("updateInvisibilityStatus")
	void eclipsearmor$updateInvisibilityStatus();
}
