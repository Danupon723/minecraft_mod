package danupon.eclipseblade.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

/** A red drop that falls and disappears on the ground. */
public class BloodDropParticle extends TextureSheetParticle {
	BloodDropParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
		super(level, x, y, z);
		this.setSize(0.02F, 0.02F);
		this.gravity = 0.5F;
		this.lifetime = 30 + this.random.nextInt(10);
		this.quadSize = 0.09F + this.random.nextFloat() * 0.05F;
		this.setColor(0.62F + this.random.nextFloat() * 0.18F, 0.02F, 0.04F);
		this.pickSprite(sprites);
	}

	@Override
	public void tick() {
		super.tick();
		if (this.onGround) {
			this.remove();
		}
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
	}
}
