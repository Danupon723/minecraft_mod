package danupon.eclipseblade.client.mixin;

import danupon.eclipseblade.client.ClientSwings;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
	@Shadow
	@Final
	public ModelPart head;
	@Shadow
	@Final
	public ModelPart body;

	@Unique
	private boolean eclipseblade$posed;

	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
	private void eclipseblade$beforePose(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float headYaw, float headPitch, CallbackInfo ci) {
		if (this.eclipseblade$posed) {
			// Vanilla resets everything we change except these two.
			this.head.z = 0.0F;
			this.body.z = 0.0F;
			this.eclipseblade$posed = false;
		}
		if (ClientSwings.isActive(entity)) {
			// Replace the vanilla swing instead of adding to it.
			((HumanoidModel<?>) (Object) this).attackTime = 0.0F;
		}
	}

	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void eclipseblade$afterPose(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float headYaw, float headPitch, CallbackInfo ci) {
		if (ClientSwings.isActive(entity)) {
			ClientSwings.applyToModel((HumanoidModel<?>) (Object) this, entity, ageInTicks);
			this.eclipseblade$posed = true;
		}
	}
}
