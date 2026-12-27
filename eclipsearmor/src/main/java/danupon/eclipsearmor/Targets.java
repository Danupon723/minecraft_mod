package danupon.eclipsearmor;

import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Who the armor may affect. */
public final class Targets {
	private Targets() {
	}

	/** True for living entities this player may attack: never themself, their pets, mounts, allies, or players protected by PvP rules. */
	public static boolean isEnemy(Player player, LivingEntity target) {
		if (target == player || !target.isAlive() || target.isSpectator() || !target.isAttackable() || target.isInvulnerable()
				|| target instanceof ArmorStand || target.isPassengerOfSameVehicle(player)) {
			return false;
		}
		if (target instanceof Player other) {
			return !other.getAbilities().invulnerable && player.canHarmPlayer(other);
		}
		if (target instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID())) {
			return false;
		}
		return !player.isAlliedTo(target);
	}

	public static List<LivingEntity> enemiesAround(Player player, Vec3 center, double radius) {
		return player.level().getEntitiesOfClass(LivingEntity.class, AABB.ofSize(center, radius * 2, radius * 2, radius * 2),
				entity -> entity.distanceToSqr(center) <= radius * radius && isEnemy(player, entity));
	}

	/** Sets velocity and makes sure a player's own client hears about it. */
	public static void setMotion(LivingEntity target, Vec3 motion) {
		target.setDeltaMovement(motion);
		target.hasImpulse = true;
		target.hurtMarked = true;
	}
}
