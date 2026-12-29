package danupon.elementalbows;

import danupon.elementalbows.mixin.LivingEntityAccessor;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Who a skill or hit effect may touch, and how it hurts them. */
public final class Targets {
	private Targets() {
	}

	/** Spares the shooter, allies, the shooter's pets and mount, spectators and players protected by the PvP rules. */
	public static boolean canHit(Player shooter, LivingEntity target) {
		return target != shooter
				&& target.isAlive()
				&& !target.isSpectator()
				&& !(target instanceof ArmorStand)
				&& !(target instanceof OwnableEntity pet && shooter.getUUID().equals(pet.getOwnerUUID()))
				&& !shooter.isPassengerOfSameVehicle(target)
				&& !shooter.isAlliedTo(target)
				&& !target.isAlliedTo(shooter)
				&& !(target instanceof Player player && !shooter.canHarmPlayer(player));
	}

	/** The dragon is hit through its parts. */
	static LivingEntity living(Entity entity) {
		return entity instanceof LivingEntity living ? living : entity instanceof EnderDragonPart part ? part.parentMob : null;
	}

	/** The shooter while a skill may still act for them: online, in this world and not spectating. */
	static ServerPlayer shooter(ServerLevel level, UUID id) {
		ServerPlayer player = id == null ? null : level.getServer().getPlayerList().getPlayer(id);
		return player != null && player.level() == level && !player.isSpectator() ? player : null;
	}

	static Vec3 closestPoint(AABB box, Vec3 point) {
		return new Vec3(Mth.clamp(point.x, box.minX, box.maxX), Mth.clamp(point.y, box.minY, box.maxY), Mth.clamp(point.z, box.minZ, box.maxZ));
	}

	static BlockHitResult wall(ServerLevel level, Entity context, Vec3 from, Vec3 to) {
		return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, context));
	}

	static boolean isClear(ServerLevel level, Entity context, Vec3 from, Vec3 to) {
		return wall(level, context, from, to).getType() == HitResult.Type.MISS;
	}

	/** Seen from the centre or from head height above it, so a slab or a step does not shield anyone, but a wall does. */
	private static boolean reaches(ServerLevel level, Entity context, Vec3 center, LivingEntity target) {
		AABB box = target.getBoundingBox();
		Vec3 raised = level.clip(new ClipContext(center, center.add(0.0, 1.2, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, context))
				.getLocation().subtract(0.0, 0.05, 0.0);
		return isClear(level, context, center, closestPoint(box, center))
				|| isClear(level, context, raised, closestPoint(box, raised))
				|| isClear(level, context, raised, box.getCenter());
	}

	static List<LivingEntity> inRadius(ServerPlayer shooter, ServerLevel level, Entity context, Vec3 center, double radius) {
		return level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius),
				target -> closestPoint(target.getBoundingBox(), center).distanceToSqr(center) <= radius * radius
						&& canHit(shooter, target) && reaches(level, context, center, target));
	}

	/** Living things whose body, grown by a margin, is crossed between the two points. Also when the way starts inside it. */
	static List<LivingEntity> along(ServerPlayer shooter, ServerLevel level, Vec3 from, Vec3 to, double margin) {
		return level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(margin), target -> {
			AABB box = target.getBoundingBox().inflate(margin);
			return (box.contains(from) || box.clip(from, to).isPresent()) && canHit(shooter, target);
		});
	}

	/** Skill damage counts even right after another hit, and does not make the next hit weaker. */
	static boolean hurt(ServerPlayer shooter, Entity direct, LivingEntity target, ResourceKey<DamageType> type, float amount) {
		return hurtOutsideCooldown(target, new DamageSource(
				target.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type), direct, shooter), amount);
	}

	static boolean hurtOutsideCooldown(LivingEntity target, DamageSource source, float amount) {
		LivingEntityAccessor accessor = (LivingEntityAccessor) target;
		int invulnerableTime = target.invulnerableTime;
		float lastHurt = accessor.elementalbows$getLastHurt();
		target.invulnerableTime = 0;
		boolean hurt = target.hurt(source, amount);
		target.invulnerableTime = invulnerableTime;
		accessor.elementalbows$setLastHurt(lastHurt);
		return hurt;
	}

	/** 1 for a target that can be pushed freely, 0 for one that cannot be moved. */
	static double pushable(LivingEntity target) {
		return Math.max(0.0, 1.0 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
	}

	/** Also tells a player's own client, which moves itself. */
	static void setMotion(LivingEntity target, Vec3 motion) {
		target.setDeltaMovement(motion);
		target.hasImpulse = true;
		target.hurtMarked = true;
	}
}
