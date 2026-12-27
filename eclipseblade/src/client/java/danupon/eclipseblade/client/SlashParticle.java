package danupon.eclipseblade.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import danupon.eclipseblade.ComboStep;
import danupon.eclipseblade.ComboSwordItem;
import danupon.eclipseblade.CrescentWave;
import danupon.eclipseblade.Payloads;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** A full-bright, double-sided quad fixed in the plane of the swing instead of facing the camera. */
public class SlashParticle extends TextureSheetParticle {
	private static final float SWING_SIZE = 3.3F;
	private static final float RING_ARC_SIZE = 1.9F;
	private static final int RING_LIFETIME = 7;
	private static final int SWING_LIFETIME = 7;
	/** Used instead of 90 degrees for the player's own first-person view. */
	private static final float OWN_VIEW_ROLL = 75.0F;

	/** Filled in when the particle factories are created on resource load. */
	private static final Map<ParticleType<?>, SpriteSet> SPRITES = new HashMap<>();

	private final SpriteSet sprites;
	private final Vector3f right;
	private final Vector3f up;
	private final float halfSize;
	private final boolean wave;

	private SlashParticle(ClientLevel level, Vec3 center, SpriteSet sprites, Vector3f right, Vector3f up, float size, int lifetime, Vec3 velocity) {
		super(level, center.x, center.y, center.z);
		this.sprites = sprites;
		this.right = right;
		this.up = up;
		this.halfSize = size / 2.0F;
		this.lifetime = lifetime;
		this.wave = velocity.lengthSqr() > 0.0;
		this.xd = velocity.x;
		this.yd = velocity.y;
		this.zd = velocity.z;
		this.hasPhysics = false;
		this.updateSprite();
	}

	/** Registers a seven-frame particle type to be drawn as a fixed quad. */
	static void register(SimpleParticleType type) {
		ParticleFactoryRegistry.getInstance().register(type, sprites -> {
			SPRITES.put(type, sprites);
			return (options, level, x, y, z, xd, yd, zd) -> flat(level, x, y, z, sprites);
		});
	}

	/** A vertical slash is exactly edge-on, and so invisible, to the player who makes it in first person. */
	private static boolean isOwnView(Minecraft client, Vec3 origin) {
		return client.player != null && client.options.getCameraType().isFirstPerson() && client.player.position().distanceToSqr(origin) < 4.0;
	}

	private static Vec3 ownViewOffset(float yaw) {
		return new Vec3(right(yaw, 0.0F, false)).scale(0.35);
	}

	private static Vector3f forward(float yaw) {
		return new Vector3f(-Mth.sin(yaw * Mth.DEG_TO_RAD), 0.0F, Mth.cos(yaw * Mth.DEG_TO_RAD));
	}

	/** The player's right, rolled about the forward axis; positive lifts the right side. */
	private static Vector3f right(float yaw, float roll, boolean leftHanded) {
		float side = Mth.cos(roll * Mth.DEG_TO_RAD) * (leftHanded ? -1.0F : 1.0F);
		return new Vector3f(-Mth.cos(yaw * Mth.DEG_TO_RAD) * side, Mth.sin(roll * Mth.DEG_TO_RAD), -Mth.sin(yaw * Mth.DEG_TO_RAD) * side);
	}

	static void spawnSwing(Minecraft client, AbstractClientPlayer player, ComboSwordItem sword, ComboStep step) {
		SpriteSet sprites = SPRITES.get(step == ComboStep.SMASH ? sword.effects().smash() : sword.effects().slash());
		if (sprites == null || client.level == null) {
			return;
		}
		float yaw = player.getYRot();
		boolean ownView = step == ComboStep.SMASH && isOwnView(client, player.position());
		float roll = switch (step) {
			case SLASH -> 30.0F;
			case SWEEP -> 10.0F;
			case SMASH -> ownView ? OWN_VIEW_ROLL : 90.0F;
		};
		Vector3f right = right(yaw, roll, player.getMainArm() == HumanoidArm.LEFT);
		if (step == ComboStep.SWEEP) {
			right.negate();
		}
		Vector3f forward = forward(yaw);
		Vec3 center = player.position().add(forward.x * 0.4, CrescentWave.CHEST_HEIGHT * player.getScale(), forward.z * 0.4);
		if (ownView) {
			center = center.add(ownViewOffset(yaw));
		}
		client.particleEngine.add(new SlashParticle(
				client.level, center, sprites, right, forward, SWING_SIZE * player.getScale(), SWING_LIFETIME, Vec3.ZERO));
	}

	static void spawnWave(Minecraft client, Payloads.PlayWave wave) {
		SpriteSet sprites = wave.sword() instanceof ComboSwordItem sword ? SPRITES.get(sword.effects().slash()) : null;
		if (sprites == null || client.level == null) {
			return;
		}
		Vector3f forward = forward(wave.yaw());
		boolean ownView = wave.roll() > OWN_VIEW_ROLL && isOwnView(client, wave.start());
		Vec3 start = ownView ? wave.start().add(ownViewOffset(wave.yaw())) : wave.start();
		int lifetime = Math.max(1, Mth.ceil(wave.distance() / CrescentWave.SPEED));
		client.particleEngine.add(new SlashParticle(
				client.level, start, sprites, right(wave.yaw(), ownView ? OWN_VIEW_ROLL : wave.roll(), false), forward,
				wave.size(), lifetime, new Vec3(forward).scale(wave.distance() / lifetime)));
	}

	/** Flat crescents running outwards in all directions; their tips stop at the radius. */
	static void spawnRing(Minecraft client, ComboSwordItem sword, Vec3 center, float radius, int arcs) {
		SpriteSet sprites = SPRITES.get(sword.effects().slash());
		if (sprites == null || client.level == null) {
			return;
		}
		double distance = radius - RING_ARC_SIZE / 2.0F;
		for (int i = 0; i < arcs; i++) {
			float yaw = 360.0F * i / arcs;
			client.particleEngine.add(new SlashParticle(client.level, center, sprites, right(yaw, 0.0F, false), forward(yaw),
					RING_ARC_SIZE, RING_LIFETIME, new Vec3(forward(yaw)).scale(distance / RING_LIFETIME)));
		}
	}

	private void updateSprite() {
		// The wave keeps the two full-arc frames; the swing plays all seven.
		int frame = this.wave ? 2 + Math.min(1, this.age * 2 / this.lifetime) : Math.min(6, this.age * 7 / this.lifetime);
		this.setSprite(this.sprites.get(frame, 6));
	}

	@Override
	public void tick() {
		this.xo = this.x;
		this.yo = this.y;
		this.zo = this.z;
		if (this.age++ >= this.lifetime) {
			this.remove();
			return;
		}
		this.updateSprite();
		this.setPos(this.x + this.xd, this.y + this.yd, this.z + this.zd);
	}

	@Override
	public void render(VertexConsumer buffer, Camera camera, float partialTick) {
		if (this.wave) {
			float progress = Mth.clamp((this.age + partialTick) / (this.lifetime + 1.0F), 0.0F, 1.0F);
			this.alpha = 1.0F - progress * progress;
		}
		Vec3 view = camera.getPosition();
		float cx = (float) (Mth.lerp(partialTick, this.xo, this.x) - view.x);
		float cy = (float) (Mth.lerp(partialTick, this.yo, this.y) - view.y);
		float cz = (float) (Mth.lerp(partialTick, this.zo, this.z) - view.z);
		this.vertex(buffer, cx, cy, cz, 1, -1);
		this.vertex(buffer, cx, cy, cz, 1, 1);
		this.vertex(buffer, cx, cy, cz, -1, 1);
		this.vertex(buffer, cx, cy, cz, -1, -1);
		// The other side, with the opposite winding.
		this.vertex(buffer, cx, cy, cz, -1, -1);
		this.vertex(buffer, cx, cy, cz, -1, 1);
		this.vertex(buffer, cx, cy, cz, 1, 1);
		this.vertex(buffer, cx, cy, cz, 1, -1);
	}

	private void vertex(VertexConsumer buffer, float cx, float cy, float cz, int side, int top) {
		float r = side * this.halfSize;
		float u = top * this.halfSize;
		buffer.addVertex(
						cx + this.right.x * r + this.up.x * u,
						cy + this.right.y * r + this.up.y * u,
						cz + this.right.z * r + this.up.z * u)
				.setUv(side > 0 ? this.getU1() : this.getU0(), top > 0 ? this.getV0() : this.getV1())
				.setColor(this.rCol, this.gCol, this.bCol, this.alpha)
				.setLight(LightTexture.FULL_BRIGHT);
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}

	/** Used for the /particle command, where no swing is known: a flat slash facing south. */
	private static SlashParticle flat(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
		return new SlashParticle(level, new Vec3(x, y, z), sprites, right(0.0F, 0.0F, false), forward(0.0F), SWING_SIZE, SWING_LIFETIME, Vec3.ZERO);
	}
}
