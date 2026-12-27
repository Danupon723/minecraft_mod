package danupon.eclipseblade;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Burns on hit, sweeps a ring of fire outwards, and shoots a fire dragon. */
public class FireBladeItem extends ElementalSwordItem {
	private static final float RING_SPEED = 0.5F;

	public FireBladeItem(Properties properties) {
		super("fire", Balance.FIRE_BLADE, Balance.FIRE_DRAGON_COOLDOWN, () -> Items.MAGMA_BLOCK,
				new Effects(ModRegistry.FIRE_SLASH, ModRegistry.FIRE_SLASH, ModRegistry.FIRE_HIT,
						ModSounds.FIRE_SWING, ModSounds.FIRE_HIT, ModSounds.FIRE_RING),
				properties);
	}

	@Override
	protected void onLandedHit(LivingEntity target, LivingEntity attacker) {
		target.igniteForSeconds(Balance.FIRE_BURN_SECONDS);
	}

	@Override
	protected void onSmashImpact(ServerPlayer owner, ItemStack weapon, float baseDamage) {
		Payloads.broadcast(owner, new Payloads.PlayBurst(this, Payloads.PlayBurst.FIRE_RING, owner.position(), Balance.FIRE_RING_RADIUS));
		ActiveSkills.add(new Ring(owner, weapon, baseDamage)::tick);
	}

	@Override
	protected boolean useSkill(ServerPlayer player) {
		FireDragonEntity dragon = new FireDragonEntity(ModRegistry.FIRE_DRAGON, player.level());
		dragon.shoot(player);
		player.level().addFreshEntity(dragon);
		this.playPose(player, ComboStep.SWEEP);
		ModSounds.play(player.level(), player.position(), ModSounds.FIRE_SKILL, 1.0F, 1.0F);
		return true;
	}

	private final class Ring {
		private final ServerPlayer owner;
		private final ItemStack weapon;
		private final float baseDamage;
		private final Vec3 center;
		private final net.minecraft.server.level.ServerLevel level;
		private final Set<UUID> hit = new HashSet<>();
		private float radius;

		private Ring(ServerPlayer owner, ItemStack weapon, float baseDamage) {
			this.owner = owner;
			this.weapon = weapon;
			this.baseDamage = baseDamage;
			this.level = owner.serverLevel();
			this.center = owner.position().add(0.0, 0.8, 0.0);
		}

		private boolean tick() {
			if (this.owner.isRemoved() || this.owner.level() != this.level) {
				return false;
			}
			this.radius = Math.min(this.radius + RING_SPEED, Balance.FIRE_RING_RADIUS);
			for (LivingEntity target : SkillTargets.inRadius(this.owner, this.level, this.center, this.radius, target -> !this.hit.contains(target.getUUID()))) {
				this.hit.add(target.getUUID());
				if (CrescentWave.hurtWithWeapon(this.owner, this.weapon, target, ModRegistry.FIRE_RING_DAMAGE, this.baseDamage)) {
					target.igniteForSeconds(Balance.FIRE_RING_BURN_SECONDS);
					FireBladeItem.this.showHit(target);
				}
			}
			return this.radius < Balance.FIRE_RING_RADIUS;
		}
	}
}
