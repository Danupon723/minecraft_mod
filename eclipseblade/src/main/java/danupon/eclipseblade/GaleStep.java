package danupon.eclipseblade;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The wind sword's dash. The server works out the path once, and damage follows that path; the player's client is told to
 * move along it. Damage therefore does not depend on lag or on what the client claims.
 */
final class GaleStep {
	private static final double STEP = 0.25;
	private static final double[] STEP_UP = {0.0, 0.25, 0.5, 0.6};

	private final ServerPlayer owner;
	private final ServerLevel level;
	private final WindBladeItem sword;
	private final List<Vec3> path;
	private final int ticks;
	private final Set<UUID> hit = new HashSet<>();
	private int tick;

	private GaleStep(ServerPlayer owner, WindBladeItem sword, List<Vec3> path, int ticks) {
		this.owner = owner;
		this.level = owner.serverLevel();
		this.sword = sword;
		this.path = path;
		this.ticks = ticks;
	}

	/** @return false when there is no room to move */
	static boolean start(ServerPlayer player, WindBladeItem sword) {
		if (player.isPassenger()) {
			return false;
		}
		float up = Math.min(-player.getXRot(), Balance.GALE_STEP_MAX_UP_DEGREES);
		if (player.onGround()) {
			up = Math.max(up, 0.0F);
		}
		Vec3 direction = Vec3.directionFromRotation(-up, player.getYRot());
		List<Vec3> path = findPath(player, direction);
		double distance = (path.size() - 1) * STEP;
		if (distance < 0.5) {
			return false;
		}
		int ticks = Math.max(1, Mth.ceil(distance / Balance.GALE_STEP_DISTANCE * Balance.GALE_STEP_TICKS));
		// Vanilla's wind charge rule: only a fall below the starting height can hurt.
		player.currentImpulseImpactPos = player.position();
		player.setIgnoreFallDamageFromCurrentImpulse(true);
		player.resetFallDistance();
		Payloads.send(player, new Payloads.PlayDash(direction.scale(distance / ticks), ticks));
		ActiveSkills.add(new GaleStep(player, sword, path, ticks)::tick);
		return true;
	}

	/** Slides the player's own box forward until a block stops it, climbing slabs and stairs like a walking player. */
	private static List<Vec3> findPath(ServerPlayer player, Vec3 direction) {
		List<Vec3> path = new ArrayList<>();
		Vec3 position = player.position();
		path.add(position);
		int steps = (int) Math.round(Balance.GALE_STEP_DISTANCE / STEP);
		for (int i = 0; i < steps; i++) {
			Vec3 next = null;
			for (double up : STEP_UP) {
				Vec3 candidate = position.add(direction.scale(STEP)).add(0.0, up, 0.0);
				if (player.level().noCollision(player, player.getDimensions(player.getPose()).makeBoundingBox(candidate).deflate(1.0E-4))) {
					next = candidate;
					break;
				}
				if (!player.onGround()) {
					break;
				}
			}
			if (next == null) {
				break;
			}
			position = next;
			path.add(position);
		}
		return path;
	}

	private boolean tick() {
		if (this.owner.isRemoved() || !this.owner.isAlive() || this.owner.level() != this.level) {
			return false;
		}
		int last = this.path.size() - 1;
		Vec3 from = this.path.get(last * this.tick / this.ticks);
		Vec3 to = this.path.get(last * (this.tick + 1) / this.ticks);
		this.owner.resetFallDistance();
		AABB swept = this.owner.getDimensions(this.owner.getPose()).makeBoundingBox(from)
				.minmax(this.owner.getDimensions(this.owner.getPose()).makeBoundingBox(to)).inflate(0.5, 0.2, 0.5);
		Vec3 chest = from.add(0.0, 1.0, 0.0);
		for (LivingEntity target : this.level.getEntitiesOfClass(LivingEntity.class, swept,
				target -> !this.hit.contains(target.getUUID()) && SkillTargets.canHit(this.owner, target))) {
			if (!SkillTargets.isClear(this.owner, chest, SkillTargets.closestPoint(target.getBoundingBox(), to.add(0.0, 1.0, 0.0)))) {
				continue;
			}
			this.hit.add(target.getUUID());
			if (SkillTargets.hurt(this.owner, target, ModRegistry.GALE_STEP_DAMAGE, Balance.GALE_STEP_DAMAGE)) {
				this.sword.showHit(target);
			}
		}
		this.level.sendParticles(ParticleTypes.CLOUD, from.x, from.y + 0.9, from.z, 5, 0.25, 0.45, 0.25, 0.02);
		this.level.sendParticles(ParticleTypes.SMALL_GUST, from.x, from.y + 0.9, from.z, 1, 0.2, 0.3, 0.2, 0.0);
		return ++this.tick < this.ticks;
	}
}
