package danupon.eclipseblade.client;

import danupon.eclipseblade.Payloads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/** Moves the local player along the dash the server announced. */
final class ClientDash {
	private static Vec3 velocity = Vec3.ZERO;
	private static int remaining;
	private static boolean moving;

	private ClientDash() {
	}

	static void start(Payloads.PlayDash dash) {
		velocity = dash.velocity();
		remaining = dash.ticks();
		moving = false;
	}

	static void clear() {
		remaining = 0;
	}

	/** Runs before the player moves, so the speed set here is the distance covered in this tick. */
	static void tick(Minecraft client) {
		LocalPlayer player = client.player;
		if (remaining < 0 || player == null || client.isPaused()) {
			return;
		}
		if (remaining == 0 || moving && player.horizontalCollision) {
			if (moving) {
				player.setDeltaMovement(velocity.scale(0.12));
				moving = false;
			}
			remaining = -1;
			return;
		}
		moving = true;
		remaining--;
		player.setDeltaMovement(velocity);
	}
}
