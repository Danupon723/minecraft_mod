package danupon.eclipseblade;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** The bubble around a held target. Only a visual; {@link Imprisoned} does the holding. */
public class WaterPrisonEntity extends Entity {
	private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(WaterPrisonEntity.class, EntityDataSerializers.INT);

	public WaterPrisonEntity(EntityType<? extends WaterPrisonEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	void follow(LivingEntity target) {
		this.entityData.set(TARGET, target.getId());
		this.setPos(target.position());
	}

	public LivingEntity target() {
		return this.level().getEntity(this.entityData.get(TARGET)) instanceof LivingEntity living ? living : null;
	}

	@Override
	public void tick() {
		super.tick();
		LivingEntity target = this.target();
		if (target != null) {
			this.setPos(target.position());
		}
		if (!this.level().isClientSide && (target == null || !target.isAlive() || !Imprisoned.isHeld(target))) {
			this.discard();
		}
	}

	/** The client follows the target itself, so both move in step. */
	@Override
	public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
		if (this.target() == null) {
			super.lerpTo(x, y, z, yaw, pitch, steps);
		}
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		LivingEntity target = this.target();
		return (target == null ? this.getBoundingBox() : target.getBoundingBox()).inflate(1.5);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(TARGET, 0);
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}
}
