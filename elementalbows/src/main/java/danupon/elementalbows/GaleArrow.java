package danupon.elementalbows;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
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

/** One of the five homing arrows of Split Gale. */
public class GaleArrow extends Projectile {
	public static final int COUNT = 5;
	public static final double RANGE = 24.0;
	public static final float DAMAGE = 14.0F;
	private static final double SPEED = 1.6;
	private static final float FAN_STEP = 14.0F;
	/** Sixty degrees to each side of the view. */
	private static final double IN_FRONT = 0.5;
	/** A curved way may be longer than the range. Without a target an arrow ends at the range. */
	private static final double MAX_FLIGHT = 36.0;
	private static final double MARGIN = 0.3;

	/** What the five arrows of one shot know together: a target is hunted by one arrow and hit once. */
	private static final class Cast {
		private final Vec3 origin;
		private final Vec3 look;
		private final Set<UUID> taken = new HashSet<>();
		private final Set<UUID> hit = new HashSet<>();

		private Cast(Vec3 origin, Vec3 look) {
			this.origin = origin;
			this.look = look;
		}
	}

	public static Consumer<Projectile> clientTick = arrow -> {
	};

	private Cast cast;
	private LivingEntity target;
	private double travelled;

	public GaleArrow(EntityType<? extends GaleArrow> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	static void cast(ServerLevel level, ServerPlayer shooter) {
		Vec3 origin = shooter.getEyePosition().subtract(0.0, 0.1, 0.0);
		Cast cast = new Cast(origin, shooter.getLookAngle());
		List<GaleArrow> arrows = new ArrayList<>(COUNT);
		for (int i = 0; i < COUNT; i++) {
			GaleArrow arrow = new GaleArrow(ModRegistry.GALE_ARROW, level);
			arrow.cast = cast;
			arrow.setOwner(shooter);
			arrow.setPos(origin.subtract(0.0, arrow.getBbHeight() / 2.0, 0.0));
			Vec3 way = shooter.calculateViewVector(shooter.getXRot(), shooter.getYRot() + (i - COUNT / 2) * FAN_STEP);
			arrow.shoot(way.x, way.y, way.z, (float) SPEED, 0.0F);
			arrows.add(arrow);
		}
		// The arrow that already points closest to a target takes it, so the paths do not cross.
		for (LivingEntity enemy : candidates(level, shooter, cast, origin, shooter)) {
			Vec3 way = enemy.getBoundingBox().getCenter().subtract(origin).normalize();
			arrows.stream().filter(arrow -> arrow.target == null)
					.max(Comparator.comparingDouble(arrow -> arrow.getDeltaMovement().dot(way)))
					.ifPresent(arrow -> arrow.hunt(enemy));
		}
		arrows.forEach(level::addFreshEntity);
	}

	/** Enemies in front of the shooter that no arrow of this shot hunts or has hit, nearest first. */
	private static List<LivingEntity> candidates(ServerLevel level, ServerPlayer shooter, Cast cast, Vec3 from, Entity context) {
		List<LivingEntity> found = level.getEntitiesOfClass(LivingEntity.class, new AABB(cast.origin, cast.origin).inflate(RANGE), enemy -> {
			Vec3 center = enemy.getBoundingBox().getCenter();
			Vec3 way = center.subtract(cast.origin);
			return !cast.taken.contains(enemy.getUUID()) && !cast.hit.contains(enemy.getUUID())
					&& Targets.closestPoint(enemy.getBoundingBox(), cast.origin).distanceToSqr(cast.origin) <= RANGE * RANGE
					&& (way.lengthSqr() < 1.0 || way.normalize().dot(cast.look) >= IN_FRONT)
					&& Targets.canHit(shooter, enemy)
					&& (Targets.isClear(level, context, from, center) || Targets.isClear(level, context, from, enemy.getEyePosition()));
		});
		found.sort(Comparator.comparingDouble(enemy -> enemy.distanceToSqr(cast.origin)));
		return found;
	}

	private void hunt(LivingEntity enemy) {
		this.target = enemy;
		this.cast.taken.add(enemy.getUUID());
	}

	private Vec3 center() {
		return this.position().add(0.0, this.getBbHeight() / 2.0, 0.0);
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level() instanceof ServerLevel level) {
			ServerPlayer shooter = this.cast == null || this.getOwner() == null ? null : Targets.shooter(level, this.getOwner().getUUID());
			if (shooter == null || this.travelled >= (this.target == null ? RANGE : MAX_FLIGHT) || !this.fly(level, shooter)) {
				this.discard();
				return;
			}
		} else {
			clientTick.accept(this);
		}
		this.setPos(this.position().add(this.getDeltaMovement()));
		this.updateRotation();
	}

	/** Returns false when the arrow has ended. */
	private boolean fly(ServerLevel level, ServerPlayer shooter) {
		if (this.target != null && (!this.target.isAlive() || this.target.level() != level || this.cast.hit.contains(this.target.getUUID()) || !Targets.canHit(shooter, this.target))) {
			this.target = null;
		}
		Vec3 from = this.center();
		if (this.target == null) {
			candidates(level, shooter, this.cast, from, this).stream().findFirst().ifPresent(this::hunt);
		}
		if (this.target != null) {
			// Turns harder the longer it flies, so it can never circle a target forever.
			Vec3 wanted = this.target.getBoundingBox().getCenter().subtract(from);
			this.setDeltaMovement(turn(this.getDeltaMovement(), wanted, Math.toRadians(12.0 + 6.0 * this.tickCount)).scale(SPEED));
			this.hasImpulse = true;
		}
		Vec3 to = from.add(this.getDeltaMovement());
		BlockHitResult wall = Targets.wall(level, this, from, to);
		boolean blocked = wall.getType() != HitResult.Type.MISS;
		if (blocked) {
			to = wall.getLocation();
		}
		List<LivingEntity> crossed = Targets.along(shooter, level, from, to, MARGIN);
		crossed.removeIf(enemy -> this.cast.hit.contains(enemy.getUUID()));
		if (!crossed.isEmpty()) {
			LivingEntity enemy = crossed.stream().min(Comparator.comparingDouble(e -> e.getBoundingBox().getCenter().distanceToSqr(from))).get();
			this.cast.hit.add(enemy.getUUID());
			Targets.hurt(shooter, this, enemy, ModRegistry.SPLIT_GALE, DAMAGE);
			Vec3 at = Targets.closestPoint(enemy.getBoundingBox(), from);
			ModSounds.play(level, at, Element.WIND, ModSounds.Kind.IMPACT, 0.8F);
			Payloads.burst(level, Element.WIND, at, 0.0F);
			return false;
		}
		if (blocked) {
			Payloads.burst(level, Element.WIND, to, 0.0F);
			return false;
		}
		this.travelled += to.distanceTo(from);
		return true;
	}

	/** The direction after turning from one vector towards another by at most the given angle. Length 1. */
	static Vec3 turn(Vec3 from, Vec3 to, double limit) {
		Vec3 a = from.normalize();
		Vec3 b = to.normalize();
		if (b.lengthSqr() < 0.5) {
			return a;
		}
		if (a.lengthSqr() < 0.5) {
			return b;
		}
		double angle = Math.acos(Math.clamp(a.dot(b), -1.0, 1.0));
		if (angle <= limit) {
			return b;
		}
		Vec3 side = b.subtract(a.scale(a.dot(b)));
		if (side.lengthSqr() < 1.0E-8) {
			// Exactly behind: any side will do.
			side = Math.abs(a.y) < 0.9 ? new Vec3(-a.z, 0.0, a.x) : new Vec3(1.0, 0.0, 0.0).subtract(a.scale(a.x));
		}
		return a.scale(Math.cos(limit)).add(side.normalize().scale(Math.sin(limit)));
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return false;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 96.0 * 96.0;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}
}
