package danupon.elementalbows;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Phoenix Shot: flies straight through every enemy and ends at a block or after its range. */
public class Phoenix extends Projectile {
	public static final double SPEED = 1.5;
	public static final double RANGE = 32.0;
	public static final float DAMAGE = 22.0F;
	private static final float BURN_SECONDS = 4.0F;
	private static final double MARGIN = 1.0;

	public static Consumer<Phoenix> clientTick = phoenix -> {
	};

	private final Set<UUID> hit = new HashSet<>();
	private double travelled;

	public Phoenix(EntityType<? extends Phoenix> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	static void cast(ServerLevel level, ServerPlayer shooter) {
		Phoenix phoenix = new Phoenix(ModRegistry.PHOENIX, level);
		phoenix.setOwner(shooter);
		phoenix.setPos(shooter.getX(), shooter.getEyeY() - 0.1 - phoenix.getBbHeight() / 2.0, shooter.getZ());
		Vec3 look = shooter.getLookAngle();
		phoenix.shoot(look.x, look.y, look.z, (float) SPEED, 0.0F);
		level.addFreshEntity(phoenix);
	}

	private Vec3 center() {
		return this.position().add(0.0, this.getBbHeight() / 2.0, 0.0);
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level() instanceof ServerLevel level) {
			ServerPlayer shooter = this.getOwner() == null ? null : Targets.shooter(level, this.getOwner().getUUID());
			if (shooter == null || !this.fly(level, shooter)) {
				this.discard();
				return;
			}
		} else {
			clientTick.accept(this);
		}
		this.setPos(this.position().add(this.getDeltaMovement()));
	}

	private boolean fly(ServerLevel level, ServerPlayer shooter) {
		Vec3 from = this.center();
		Vec3 motion = this.getDeltaMovement();
		double step = Math.min(motion.length(), RANGE - this.travelled);
		Vec3 to = from.add(motion.normalize().scale(step));
		BlockHitResult wall = Targets.wall(level, this, from, to);
		boolean blocked = wall.getType() != HitResult.Type.MISS;
		if (blocked) {
			to = wall.getLocation().subtract(motion.normalize().scale(0.1));
		}
		for (LivingEntity enemy : Targets.along(shooter, level, from, to, MARGIN)) {
			// The wings are wide, but they do not reach through walls.
			Vec3 near = closestOnWay(from, to, enemy.getBoundingBox().getCenter());
			if (!this.hit.contains(enemy.getUUID()) && Targets.isClear(level, this, near, Targets.closestPoint(enemy.getBoundingBox(), near))) {
				this.hit.add(enemy.getUUID());
				if (Targets.hurt(shooter, this, enemy, ModRegistry.PHOENIX_SHOT, DAMAGE)) {
					enemy.igniteForSeconds(BURN_SECONDS);
				}
				Payloads.burst(level, Element.FIRE, enemy.getBoundingBox().getCenter(), 0.0F);
			}
		}
		this.travelled += step;
		if (blocked || this.travelled >= RANGE - 1.0E-4) {
			ModSounds.play(level, to, Element.FIRE, ModSounds.Kind.IMPACT, 1.2F);
			Payloads.burst(level, Element.FIRE, to, 1.5F);
			return false;
		}
		return true;
	}

	private static Vec3 closestOnWay(Vec3 from, Vec3 to, Vec3 point) {
		Vec3 way = to.subtract(from);
		double length = way.lengthSqr();
		return length < 1.0E-8 ? from : from.add(way.scale(Math.clamp(point.subtract(from).dot(way) / length, 0.0, 1.0)));
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return false;
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		return this.getBoundingBox().inflate(2.5);
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 96.0 * 96.0;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}
}
