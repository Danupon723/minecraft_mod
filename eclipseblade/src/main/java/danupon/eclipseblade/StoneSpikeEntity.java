package danupon.eclipseblade;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** A stone spear that shoots up and sinks back. Only a visual; {@link EarthBladeItem} deals the damage. */
public class StoneSpikeEntity extends Entity {
	public static final int LIFETIME = 24;
	private static final float RISE = 3.0F;
	private static final float SINK = 7.0F;

	public StoneSpikeEntity(EntityType<? extends StoneSpikeEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	/** 0 is fully underground, 1 fully out. */
	public float height(float partialTick) {
		float time = this.tickCount + partialTick;
		return Math.clamp(Math.min(time / RISE, (LIFETIME - time) / SINK), 0.0F, 1.0F);
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level().isClientSide) {
			BlockState ground = this.level().getBlockState(this.blockPosition().below());
			if (this.tickCount == 1 && !ground.isAir()) {
				for (int i = 0; i < 12; i++) {
					this.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), this.getRandomX(0.6), this.getY() + 0.1, this.getRandomZ(0.6),
							this.random.nextGaussian() * 0.1, 0.25 + this.random.nextDouble() * 0.2, this.random.nextGaussian() * 0.1);
				}
			}
		} else if (this.tickCount >= LIFETIME) {
			this.discard();
		}
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}
}
