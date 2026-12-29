package danupon.elementalbows.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;

/** A small square of light that shrinks away. */
final class Mote extends TextureSheetParticle {
	private final float startSize;

	Mote(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, int color, float size, int lifetime, float gravity, SpriteSet sprites) {
		super(level, x, y, z);
		this.setSpriteFromAge(sprites);
		this.xd = vx;
		this.yd = vy;
		this.zd = vz;
		this.rCol = (color >> 16 & 255) / 255.0F;
		this.gCol = (color >> 8 & 255) / 255.0F;
		this.bCol = (color & 255) / 255.0F;
		this.quadSize = this.startSize = size;
		this.lifetime = lifetime;
		this.gravity = gravity;
		this.friction = 0.88F;
		this.hasPhysics = false;
	}

	@Override
	public float getQuadSize(float partialTick) {
		return this.startSize * Math.max(0.0F, 1.0F - (this.age + partialTick) / this.lifetime);
	}

	@Override
	protected int getLightColor(float partialTick) {
		return LightTexture.FULL_BRIGHT;
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
	}
}
