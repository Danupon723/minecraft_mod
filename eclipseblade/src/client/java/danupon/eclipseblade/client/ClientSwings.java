package danupon.eclipseblade.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import danupon.eclipseblade.ComboStep;
import danupon.eclipseblade.ComboSwordItem;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;

/** The combo steps currently being played, by entity id. */
public final class ClientSwings {
	private static final Int2ObjectMap<Swing> SWINGS = new Int2ObjectOpenHashMap<>();

	private static final class Swing {
		private final ComboSwordItem sword;
		private final ComboStep step;
		private final int startTick;
		private final SwingPose from;
		private boolean slashShown;
		/** The pose the model was last set up with; the item layer renders right after it. */
		private SwingPose lastModelPose;

		private Swing(ComboSwordItem sword, ComboStep step, int startTick, SwingPose from) {
			this.sword = sword;
			this.step = step;
			this.startTick = startTick;
			this.from = from;
		}

		private SwingPose sample(float time) {
			return SwingPose.sample(this.step, time, this.from);
		}
	}

	private ClientSwings() {
	}

	static void start(AbstractClientPlayer player, ComboSwordItem sword, ComboStep step) {
		Swing previous = active(player);
		SwingPose from = previous == null ? null : previous.sample(player.tickCount - previous.startTick);
		SWINGS.put(player.getId(), new Swing(sword, step, player.tickCount, from));
	}

	static void clear() {
		SWINGS.clear();
	}

	static void tick(Minecraft client) {
		if (client.level == null) {
			SWINGS.clear();
			return;
		}
		SWINGS.int2ObjectEntrySet().removeIf(entry -> {
			if (!(client.level.getEntity(entry.getIntKey()) instanceof AbstractClientPlayer player)) {
				return true;
			}
			Swing swing = entry.getValue();
			int time = player.tickCount - swing.startTick;
			if (time < 0 || time >= swing.step.duration || !player.getMainHandItem().is(swing.sword)) {
				return true;
			}
			// The full arc is the third frame, so start two ticks early to show it on impact.
			if (!swing.slashShown && time >= swing.step.impactTick - 2) {
				swing.slashShown = true;
				SlashParticle.spawnSwing(client, player, swing.sword, swing.step);
			}
			return false;
		});
	}

	private static Swing active(Entity entity) {
		return entity instanceof AbstractClientPlayer ? SWINGS.get(entity.getId()) : null;
	}

	public static boolean isActive(Entity entity) {
		return active(entity) != null;
	}

	/** @return the current pose for first person, or null when no step is playing */
	public static SwingPose firstPersonPose(AbstractClientPlayer player, float partialTick) {
		Swing swing = active(player);
		return swing == null ? null : swing.sample(player.tickCount - swing.startTick + partialTick);
	}

	/** Called after vanilla has posed the model, before sleeves and armor copy it. */
	public static void applyToModel(HumanoidModel<?> model, Entity entity, float ageInTicks) {
		Swing swing = active(entity);
		if (swing == null) {
			return;
		}
		float time = ageInTicks - swing.startTick;
		SwingPose pose = swing.sample(time);
		swing.lastModelPose = pose;
		float weight = pose.weight();
		boolean leftHanded = ((AbstractClientPlayer) entity).getMainArm() == HumanoidArm.LEFT;
		float mirror = leftHanded ? -1.0F : 1.0F;
		ModelPart arm = leftHanded ? model.leftArm : model.rightArm;
		ModelPart otherArm = leftHanded ? model.rightArm : model.leftArm;

		// Turning the torso carries the shoulders with it, as in the vanilla attack animation.
		float bodyYaw = pose.bodyYaw() * mirror * Mth.DEG_TO_RAD * weight;
		model.body.yRot += bodyYaw;
		model.rightArm.x = -Mth.cos(bodyYaw) * 5.0F;
		model.rightArm.z = Mth.sin(bodyYaw) * 5.0F;
		model.leftArm.x = Mth.cos(bodyYaw) * 5.0F;
		model.leftArm.z = -Mth.sin(bodyYaw) * 5.0F;
		otherArm.yRot += bodyYaw;

		arm.xRot = Mth.lerp(weight, arm.xRot, pose.armPitch() * Mth.DEG_TO_RAD);
		arm.yRot = Mth.lerp(weight, arm.yRot, pose.armYaw() * mirror * Mth.DEG_TO_RAD) + bodyYaw;
		arm.zRot = Mth.lerp(weight, arm.zRot, 0.0F);

		if (entity.isVisuallySwimming() || ((AbstractClientPlayer) entity).isFallFlying() || entity.isPassenger()) {
			model.hat.copyFrom(model.head);
			return;
		}
		// Lean around the hips: tilt the torso and carry head and arms forward and down with it.
		float lean = pose.lean() * Mth.DEG_TO_RAD * weight;
		float forward = -12.0F * Mth.sin(lean);
		float down = 12.0F * (1.0F - Mth.cos(lean));
		float hop = SwingPose.hop(swing.step, time);
		model.body.xRot += lean;
		for (ModelPart part : new ModelPart[] {model.head, model.body, model.rightArm, model.leftArm}) {
			part.z += forward;
			part.y += down - hop;
		}
		model.rightLeg.y -= hop;
		model.leftLeg.y -= hop;
		model.hat.copyFrom(model.head);
	}

	/** Tips the blade forward until it extends along the arm. */
	public static void applyToHeldItem(Entity entity, PoseStack poseStack) {
		Swing swing = active(entity);
		if (swing != null && swing.lastModelPose != null) {
			poseStack.mulPose(Axis.XP.rotationDegrees(-swing.lastModelPose.itemPitch() * swing.lastModelPose.weight()));
		}
	}
}
