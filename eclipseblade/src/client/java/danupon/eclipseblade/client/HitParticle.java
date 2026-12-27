package danupon.eclipseblade.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;

/** A short full-bright flash on the struck entity. */
public class HitParticle extends TextureSheetParticle {
	private final SpriteSet sprites;

	HitParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
		super(level, x, y, z);
		this.sprites = sprites;
		this.lifetime = 5;
		this.quadSize = 0.7F;
		this.hasPhysics = false;
		this.setSprite(sprites.get(0, 4));
	}

	@Override
	public void tick() {
		this.xo = this.x;
		this.yo = this.y;
		this.zo = this.z;
		if (++this.age >= this.lifetime) {
			this.remove();
		} else {
			this.setSprite(this.sprites.get(this.age, 4));
		}
	}

	@Override
	protected int getLightColor(float partialTick) {
		return LightTexture.FULL_BRIGHT;
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}
}
