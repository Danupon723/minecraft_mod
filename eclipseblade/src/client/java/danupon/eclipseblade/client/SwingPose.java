package danupon.eclipseblade.client;

import danupon.eclipseblade.ComboStep;
import net.minecraft.util.Mth;

/**
 * One sampled moment of a combo step. All angles are degrees, for a right-handed player.
 *
 * @param weight how much of the pose replaces the normal one, 0 to 1
 */
public record SwingPose(
		float weight,
		float armPitch, float armYaw, float bodyYaw, float lean, float itemPitch,
		float handX, float handY, float handZ, float handPitch, float handYaw, float handRoll
) {
	private record Key(float tick, SwingPose pose) {
	}

	private static final Key[] SLASH = {
			key(3, -158, 55, 38, 0, 20, 0.10F, 0.30F, 0.00F, 25, 0, -30),
			key(5, -85, 0, 0, 0, 60, -0.35F, 0.30F, -0.35F, -35, 0, 30),
			key(7, -38, -58, -34, 0, 60, -0.85F, 0.10F, -0.25F, -30, 0, 85)
	};
	private static final Key[] SWEEP = {
			key(2, -78, -72, -44, 0, 60, -0.90F, 0.25F, -0.25F, -25, 0, 75),
			key(4, -88, 0, 0, 0, 60, -0.45F, 0.28F, -0.45F, -50, 0, 5),
			key(6, -86, 72, 40, 0, 35, 0.10F, 0.30F, -0.25F, -25, 0, -70)
	};
	private static final Key[] SMASH = {
			key(4, -205, 8, 6, 0, 0, -0.30F, 0.45F, 0.15F, 45, 0, 5),
			key(6, -110, 0, 0, 10, 60, -0.40F, 0.40F, -0.40F, -30, 0, 8),
			key(8, -42, -6, -6, 24, 60, -0.40F, 0.18F, -0.50F, -75, 0, 12)
	};

	private static Key key(float tick, float armPitch, float armYaw, float bodyYaw, float lean, float itemPitch,
			float handX, float handY, float handZ, float handPitch, float handYaw, float handRoll) {
		return new Key(tick, new SwingPose(1.0F, armPitch, armYaw, bodyYaw, lean, itemPitch, handX, handY, handZ, handPitch, handYaw, handRoll));
	}

	private static Key[] keys(ComboStep step) {
		return switch (step) {
			case SLASH -> SLASH;
			case SWEEP -> SWEEP;
			case SMASH -> SMASH;
		};
	}

	/** @param from the pose of an interrupted previous step, or null when starting from the normal stance */
	static SwingPose sample(ComboStep step, float time, SwingPose from) {
		Key[] keys = keys(step);
		Key first = keys[0];
		Key last = keys[keys.length - 1];
		if (time < first.tick) {
			SwingPose start = from != null ? from : first.pose.withWeight(0.0F);
			return lerp(smooth(time / first.tick), start, first.pose);
		}
		for (int i = 1; i < keys.length; i++) {
			if (time < keys[i].tick) {
				return lerp(smooth((time - keys[i - 1].tick) / (keys[i].tick - keys[i - 1].tick)), keys[i - 1].pose, keys[i].pose);
			}
		}
		return last.pose.withWeight(1.0F - smooth((time - last.tick) / (step.duration - last.tick)));
	}

	/** Height of the visual hop during the smash, in model pixels. The player itself is not moved. */
	static float hop(ComboStep step, float time) {
		if (step != ComboStep.SMASH || time <= 0.5F || time >= 6.5F) {
			return 0.0F;
		}
		return 6.0F * Mth.sin((time - 0.5F) / 6.0F * Mth.PI);
	}

	private SwingPose withWeight(float value) {
		return new SwingPose(value, this.armPitch, this.armYaw, this.bodyYaw, this.lean, this.itemPitch,
				this.handX, this.handY, this.handZ, this.handPitch, this.handYaw, this.handRoll);
	}

	private static float smooth(float t) {
		t = Mth.clamp(t, 0.0F, 1.0F);
		return t * t * (3.0F - 2.0F * t);
	}

	private static SwingPose lerp(float t, SwingPose a, SwingPose b) {
		return new SwingPose(
				Mth.lerp(t, a.weight, b.weight),
				Mth.lerp(t, a.armPitch, b.armPitch), Mth.lerp(t, a.armYaw, b.armYaw), Mth.lerp(t, a.bodyYaw, b.bodyYaw),
				Mth.lerp(t, a.lean, b.lean), Mth.lerp(t, a.itemPitch, b.itemPitch),
				Mth.lerp(t, a.handX, b.handX), Mth.lerp(t, a.handY, b.handY), Mth.lerp(t, a.handZ, b.handZ),
				Mth.lerp(t, a.handPitch, b.handPitch), Mth.lerp(t, a.handYaw, b.handYaw), Mth.lerp(t, a.handRoll, b.handRoll));
	}
}
