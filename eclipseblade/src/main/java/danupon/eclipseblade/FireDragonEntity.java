package danupon.eclipseblade;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Flies straight and explodes on the first enemy or block. The explosion never touches blocks. */
public class FireDragonEntity extends Projectile {
	private double travelled;

	public FireDragonEntity(EntityType<? extends FireDragonEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	void shoot(ServerPlayer owner) {
		this.setOwner(owner);
		this.setPos(owner.getX(), owner.getEyeY() - 0.1 - this.getBbHeight() / 2.0, owner.getZ());
		Vec3 look = owner.getLookAngle();
		this.shoot(look.x, look.y, look.z, Balance.FIRE_DRAGON_SPEED, 0.0F);
	}

	private Vec3 center() {
		return this.position().add(0.0, this.getBbHeight() / 2.0, 0.0);
	}

	@Override
	public void tick() {
		super.tick();
		Vec3 motion = this.getDeltaMovement();
		if (this.level() instanceof ServerLevel level) {
			if (!(this.getOwner() instanceof ServerPlayer owner) || owner.level() != level) {
				this.discard();
				return;
			}
			Vec3 from = this.center();
			Vec3 to = from.add(motion);
			BlockHitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
			if (wall.getType() != HitResult.Type.MISS) {
				to = wall.getLocation();
			}
			EntityHitResult struck = ProjectileUtil.getEntityHitResult(level, this, from, to, new AABB(from, to).inflate(1.5), entity -> {
				Entity whole = entity instanceof EnderDragonPart part ? part.parentMob : entity;
				return whole instanceof LivingEntity living && SkillTargets.canHit(owner, living);
			}, 0.4F);
			if (struck != null) {
				this.explode(level, owner, SkillTargets.closestPoint(struck.getEntity().getBoundingBox(), from));
				return;
			}
			if (wall.getType() != HitResult.Type.MISS) {
				// Step back out of the wall, or every line of sight would start inside it.
				this.explode(level, owner, to.subtract(motion.normalize().scale(0.2)));
				return;
			}
			this.travelled += motion.length();
			if (this.travelled >= Balance.FIRE_DRAGON_RANGE) {
				level.sendParticles(ParticleTypes.LARGE_SMOKE, from.x, from.y, from.z, 12, 0.4, 0.4, 0.4, 0.02);
				this.discard();
				return;
			}
		} else {
			for (int i = 0; i < 4; i++) {
				this.level().addParticle(i == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.FLAME, this.getRandomX(0.5), this.getRandomY(), this.getRandomZ(0.5),
						-motion.x * 0.1, 0.02, -motion.z * 0.1);
			}
		}
		this.setPos(this.position().add(motion));
	}

	private void explode(ServerLevel level, ServerPlayer owner, Vec3 at) {
		for (LivingEntity target : SkillTargets.inRadius(owner, level, at, Balance.FIRE_DRAGON_RADIUS, target -> true)) {
			if (SkillTargets.hurt(owner, target, ModRegistry.FIRE_DRAGON_DAMAGE, Balance.FIRE_DRAGON_DAMAGE)) {
				target.igniteForSeconds(Balance.FIRE_DRAGON_BURN_SECONDS);
			}
		}
		// Viewers near the impact may be out of the owner's range, so look them up from here.
		Payloads.PlayBurst burst = new Payloads.PlayBurst(ModRegistry.FIRE_BLADE, Payloads.PlayBurst.FIRE_EXPLOSION, at, Balance.FIRE_DRAGON_RADIUS);
		for (ServerPlayer viewer : level.players()) {
			if (viewer.distanceToSqr(at) < 96 * 96) {
				Payloads.send(viewer, burst);
			}
		}
		ModSounds.play(level, at, ModSounds.FIRE_EXPLODE, 1.5F, 1.0F);
		this.discard();
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		return this.getBoundingBox().inflate(2.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}
}
