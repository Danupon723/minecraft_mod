package danupon.elementalwings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import danupon.elementalwings.WingItem;
import danupon.elementalwings.WingSlot;
import danupon.elementalwings.client.mixin.LivingEntityRendererInvoker;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** All players this client knows about, moved on once per tick and once per frame. */
final class Wearers {
	private static final int FORGET_TICKS = 140; // Longer than the longest trail lasts.
	private static final Map<UUID, Wearer> WEARERS = new HashMap<>();
	private static final PoseStack POSE = new PoseStack();
	private static final Vector3f[] TIPS = {new Vector3f(), new Vector3f()};
	private static ClientLevel level;
	private static int ticks;
	/** Seconds of play, standing still while the game is paused. */
	private static double time;

	private Wearers() {
	}

	static Wearer get(AbstractClientPlayer player) {
		Wearer wearer = WEARERS.get(player.getUUID());
		if (wearer == null) {
			wearer = new Wearer(player.getUUID().hashCode());
			wearer.lastSeenTick = ticks;
			WEARERS.put(player.getUUID(), wearer);
		}
		return wearer;
	}

	/** Nobody while the client has just changed worlds: the trails still belong to the old one. */
	static Iterable<Wearer> all(ClientLevel current) {
		return current == level ? WEARERS.values() : List.of();
	}

	static void clear() {
		WEARERS.clear();
		level = null;
	}

	static void tick(Minecraft client) {
		if (client.level != level) {
			clear();
			level = client.level;
		}
		if (level == null || client.isPaused()) {
			return;
		}
		ticks++;
		for (AbstractClientPlayer player : level.players()) {
			if (WingSlot.isWearing(player)) {
				Wearer wearer = get(player);
				wearer.lastSeenTick = ticks;
				wearer.tick(player);
			}
		}
		for (Iterator<Wearer> iterator = WEARERS.values().iterator(); iterator.hasNext();) {
			if (ticks - iterator.next().lastSeenTick > FORGET_TICKS) {
				iterator.remove();
			}
		}
	}

	/** Before the world is drawn. Works on every player, whether or not the model will be drawn (first person). */
	static void frame(WorldRenderContext context) {
		if (context.world() != level) {
			return; // The next tick starts over.
		}
		float partialTick = context.tickCounter().getGameTimeDeltaPartialTick(true);
		double now = (ticks + partialTick) / 20.0;
		float seconds = (float) Mth.clamp(now - time, 0, 0.25);
		time = now;
		Vec3 camera = context.camera().getPosition();
		for (AbstractClientPlayer player : level.players()) {
			if (!(WingSlot.get(player).getItem() instanceof WingItem item)) {
				continue;
			}
			Wearer wearer = get(player);
			wearer.local = player.isLocalPlayer();
			wearer.animate(player, seconds);
			if (!showsTrail(player, camera)) {
				continue;
			}
			double x = Mth.lerp(partialTick, player.xOld, player.getX());
			double y = Mth.lerp(partialTick, player.yOld, player.getY());
			double z = Mth.lerp(partialTick, player.zOld, player.getZ());
			if (findTips(player, item, wearer, partialTick)) {
				wearer.trail.emit(item.element, now, seconds, wearer.speed, bitAmount(), x, y, z, TIPS);
			}
		}
		for (Wearer wearer : WEARERS.values()) {
			wearer.trail.advance(now);
		}
	}

	/** Our own setting on top of the vanilla Particles option. */
	private static float bitAmount() {
		return TrailSettings.Size.BITS.factor() * switch (Minecraft.getInstance().options.particles().get()) {
			case ALL -> 1;
			case DECREASED -> 0.5F;
			case MINIMAL -> 0.15F;
		};
	}

	private static boolean showsTrail(AbstractClientPlayer player, Vec3 camera) {
		return player.isFallFlying() && TrailSettings.trails() && (TrailSettings.otherTrails() || player.isLocalPlayer())
				&& player.position().distanceToSqr(camera) < Trail.MAX_DISTANCE * Trail.MAX_DISTANCE && !ArmorCompat.isCloaked(player);
	}

	/** Same transforms as PlayerRenderer, relative to the player's position. */
	private static boolean findTips(AbstractClientPlayer player, WingItem item, Wearer wearer, float partialTick) {
		if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) {
			return false;
		}
		POSE.pushPose();
		float scale = player.getScale();
		POSE.scale(scale, scale, scale);
		float bodyYaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
		((LivingEntityRendererInvoker) renderer).elementalwings$setupRotations(player, POSE, player.tickCount + partialTick, bodyYaw, partialTick, scale);
		POSE.scale(-0.9375F, -0.9375F, 0.9375F);
		POSE.translate(0, -1.501F, 0);

		WingModel model = WingModel.get(item.element);
		model.body.resetPose();
		float attack = player.getAttackAnim(partialTick);
		if (attack > 0) {
			// The body turns with a punch, as in HumanoidModel.
			boolean left = (player.swingingArm == InteractionHand.MAIN_HAND) == (player.getMainArm() == HumanoidArm.LEFT);
			model.body.yRot = Mth.sin(Mth.sqrt(attack) * Mth.TWO_PI) * (left ? -0.2F : 0.2F);
		}
		model.pose(wearer.angles);
		model.tip(POSE, 0, TIPS[0]);
		model.tip(POSE, 1, TIPS[1]);
		POSE.popPose();
		return true;
	}
}
