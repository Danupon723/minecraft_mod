package danupon.eclipseblade;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Slows on hit, slams the ground, and raises a line of stone spears. */
public class EarthBladeItem extends ElementalSwordItem {
	public EarthBladeItem(Properties properties) {
		super("earth", Balance.EARTH_BLADE, Balance.EARTH_SPIKES_COOLDOWN, () -> Items.EMERALD,
				new Effects(ModRegistry.EARTH_SLASH, ModRegistry.EARTH_SLASH, ModRegistry.EARTH_HIT,
						ModSounds.EARTH_SWING, ModSounds.EARTH_HIT, ModSounds.EARTH_SMASH),
				properties);
	}

	@Override
	protected void onLandedHit(LivingEntity target, LivingEntity attacker) {
		target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, Balance.EARTH_SLOW_TICKS, 1), attacker);
	}

	@Override
	protected void onSmashImpact(ServerPlayer owner, ItemStack weapon, float baseDamage) {
		Vec3 center = owner.position().add(0.0, 0.6, 0.0);
		Payloads.broadcast(owner, new Payloads.PlayBurst(this, Payloads.PlayBurst.EARTH_SLAM, owner.position(), Balance.EARTH_SLAM_RADIUS));
		for (LivingEntity target : SkillTargets.inRadius(owner, owner.serverLevel(), center, Balance.EARTH_SLAM_RADIUS, target -> true)) {
			if (CrescentWave.hurtWithWeapon(owner, weapon, target, ModRegistry.EARTH_SLAM_DAMAGE, baseDamage)) {
				Vec3 away = target.position().subtract(owner.position()).multiply(1.0, 0.0, 1.0).normalize();
				SkillTargets.push(target, away.x * 0.45, 0.5, away.z * 0.45);
				this.showHit(target);
			}
		}
	}

	@Override
	protected boolean useSkill(ServerPlayer player) {
		Spears spears = new Spears(player);
		if (!spears.findGround()) {
			player.displayClientMessage(Component.translatable("message.eclipseblade.no_ground"), true);
			return false;
		}
		this.playPose(player, ComboStep.SMASH);
		ModSounds.play(player.level(), player.position(), ModSounds.EARTH_SKILL, 1.0F, 1.0F);
		ActiveSkills.add(spears::tick);
		return true;
	}

	/** One spear per tick and block, following the ground up or down one block at a time. */
	private final class Spears {
		private final ServerPlayer owner;
		private final ServerLevel level;
		private final Vec3 start;
		private final Vec3 direction;
		private final Set<UUID> hit = new HashSet<>();
		private int index = 1;
		private double floor;

		private Spears(ServerPlayer owner) {
			this.owner = owner;
			this.level = owner.serverLevel();
			this.start = owner.position();
			this.direction = Vec3.directionFromRotation(0.0F, owner.getYRot());
			this.floor = owner.getY();
		}

		private Vec3 spot() {
			return this.start.add(this.direction.scale(this.index));
		}

		/** Moves the floor to the ground at the next spot. @return false at a wall or a deep drop */
		private boolean findGround() {
			Vec3 spot = this.spot();
			BlockPos base = BlockPos.containing(spot.x, this.floor + 0.01, spot.z);
			for (int dy = 1; dy >= -2; dy--) {
				BlockPos pos = base.above(dy);
				VoxelShape shape = this.level.getBlockState(pos).getCollisionShape(this.level, pos);
				if (shape.isEmpty()) {
					continue;
				}
				double top = pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
				BlockPos above = BlockPos.containing(spot.x, top + 0.01, spot.z);
				boolean open = above.equals(pos) || this.level.getBlockState(above).getCollisionShape(this.level, above).isEmpty();
				if (open && Math.abs(top - this.floor) <= 1.01) {
					this.floor = top;
					return true;
				}
				return false;
			}
			return false;
		}

		private boolean tick() {
			if (this.owner.isRemoved() || this.owner.level() != this.level || this.index > Balance.EARTH_SPIKES_LENGTH || !this.findGround()) {
				return false;
			}
			Vec3 spot = this.spot();
			StoneSpikeEntity spike = new StoneSpikeEntity(ModRegistry.STONE_SPIKE, this.level);
			spike.moveTo(spot.x, this.floor, spot.z, Mth.wrapDegrees(this.level.random.nextFloat() * 360.0F), 0.0F);
			this.level.addFreshEntity(spike);
			AABB area = new AABB(spot.x - 0.75, this.floor - 0.2, spot.z - 0.75, spot.x + 0.75, this.floor + 2.0, spot.z + 0.75);
			Vec3 origin = new Vec3(spot.x, this.floor + 0.5, spot.z);
			for (LivingEntity target : this.level.getEntitiesOfClass(LivingEntity.class, area,
					target -> !this.hit.contains(target.getUUID()) && SkillTargets.canHit(this.owner, target))) {
				if (!SkillTargets.isClear(this.owner, origin, SkillTargets.closestPoint(target.getBoundingBox(), origin))) {
					continue;
				}
				this.hit.add(target.getUUID());
				if (SkillTargets.hurt(this.owner, target, ModRegistry.STONE_SPEARS_DAMAGE, Balance.EARTH_SPIKES_DAMAGE)) {
					SkillTargets.push(target, 0.0, 0.4, 0.0);
					EarthBladeItem.this.showHit(target);
				}
			}
			this.index++;
			return true;
		}
	}
}
