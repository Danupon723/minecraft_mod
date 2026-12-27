package danupon.eclipseblade;

import java.util.HashSet;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** Slows and heals on hit, sends a wide wave, and locks a target in a bubble. */
public class WaterBladeItem extends ElementalSwordItem {
	public WaterBladeItem(Properties properties) {
		super("water", Balance.WATER_BLADE, Balance.WATER_PRISON_COOLDOWN, () -> Items.PRISMARINE_SHARD,
				new Effects(ModRegistry.WATER_SLASH, ModRegistry.WATER_SLASH, ModRegistry.WATER_HIT,
						ModSounds.WATER_SWING, ModSounds.WATER_HIT, ModSounds.WATER_WAVE),
				properties);
	}

	private static void slow(LivingEntity target, LivingEntity attacker) {
		target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, Balance.WATER_SLOW_TICKS, 0), attacker);
	}

	@Override
	protected void onLandedHit(LivingEntity target, LivingEntity attacker) {
		slow(target, attacker);
		if (!(target instanceof ArmorStand)) {
			attacker.heal(Balance.WATER_HEAL);
		}
	}

	@Override
	protected void onSmashImpact(ServerPlayer owner, ItemStack weapon, float baseDamage) {
		CrescentWave.launch(owner, this, weapon, baseDamage, CrescentWave.Shape.WATER, ModRegistry.WATER_WAVE_DAMAGE,
				owner.getYRot(), new HashSet<>(), target -> slow(target, owner));
	}

	@Override
	protected boolean useSkill(ServerPlayer player) {
		LivingEntity target = findTarget(player);
		if (target == null) {
			player.displayClientMessage(Component.translatable("message.eclipseblade.no_target"), true);
			return false;
		}
		if (target.getType().is(ModRegistry.WATER_PRISON_IMMUNE)) {
			// The ender dragon refuses every effect through addEffect, so force it.
			target.forceAddEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, Balance.WATER_PRISON_TICKS, 2), player);
		} else {
			Imprisoned.hold(target, player);
		}
		this.showHit(target);
		this.playPose(player, ComboStep.SLASH);
		ModSounds.play(player.level(), target.position(), ModSounds.WATER_SKILL, 1.0F, 1.0F);
		return true;
	}

	private static LivingEntity living(Entity entity) {
		return entity instanceof EnderDragonPart part ? part.parentMob : entity instanceof LivingEntity living ? living : null;
	}

	private static LivingEntity findTarget(ServerPlayer player) {
		Vec3 eye = player.getEyePosition();
		Vec3 end = eye.add(player.getLookAngle().scale(Balance.WATER_PRISON_RANGE));
		end = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation();
		EntityHitResult result = ProjectileUtil.getEntityHitResult(player.level(), player, eye, end, new AABB(eye, end).inflate(1.0), entity -> {
			LivingEntity target = living(entity);
			return target != null && !(target instanceof ArmorStand) && SkillTargets.canHit(player, target)
					&& !target.isInvulnerable() && !(target instanceof Player other && other.getAbilities().invulnerable);
		}, 0.3F);
		return result == null ? null : living(result.getEntity());
	}
}
