package danupon.eclipseblade;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Who a finisher or skill may hit, and how it deals damage. */
final class SkillTargets {
	private SkillTargets() {
	}

	/** Spares the owner, allies, pets, the owner's vehicle, spectators and players protected by the PvP rules. */
	static boolean canHit(ServerPlayer owner, LivingEntity target) {
		return target != owner
				&& target.isAlive()
				&& !target.isSpectator()
				&& !owner.isPassengerOfSameVehicle(target)
				&& !owner.isAlliedTo(target)
				&& !target.isAlliedTo(owner)
				&& !(target instanceof Player player && !owner.canHarmPlayer(player))
				&& !(target instanceof ArmorStand stand && stand.isMarker());
	}

	static Vec3 closestPoint(AABB box, Vec3 point) {
		return new Vec3(Mth.clamp(point.x, box.minX, box.maxX), Mth.clamp(point.y, box.minY, box.maxY), Mth.clamp(point.z, box.minZ, box.maxZ));
	}

	/** No block stands between the two points. */
	static boolean isClear(Entity context, Vec3 from, Vec3 to) {
		return context.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, context)).getType() == HitResult.Type.MISS;
	}

	/** Targets whose body is within the radius and not behind a wall. */
	static List<LivingEntity> inRadius(ServerPlayer owner, ServerLevel level, Vec3 center, double radius, Predicate<LivingEntity> filter) {
		return level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius), target -> {
			Vec3 closest = closestPoint(target.getBoundingBox(), center);
			return closest.distanceToSqr(center) <= radius * radius && filter.test(target) && canHit(owner, target) && isClear(owner, center, closest);
		});
	}

	static DamageSource source(ServerPlayer owner, ResourceKey<DamageType> type) {
		return new DamageSource(owner.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type), owner);
	}

	/** Lands even right after a sword hit, and does not eat the next one. */
	static boolean hurt(ServerPlayer owner, LivingEntity target, ResourceKey<DamageType> type, float amount) {
		return Bleeding.hurtOutsideCooldown(target, source(owner, type), amount);
	}

	/** Adds to the target's movement, reduced by its knockback resistance. */
	static void push(LivingEntity target, double x, double y, double z) {
		double scale = 1.0 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
		if (scale > 0.0) {
			Vec3 motion = target.getDeltaMovement();
			target.setDeltaMovement(motion.x + x * scale, Math.max(motion.y, 0.0) * 0.5 + y * scale, motion.z + z * scale);
			target.hurtMarked = true;
		}
	}
}
