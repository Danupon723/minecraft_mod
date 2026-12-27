package danupon.eclipseblade.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
	@Accessor("lastHurt")
	float eclipseblade$getLastHurt();

	@Accessor("lastHurt")
	void eclipseblade$setLastHurt(float value);
}
