package danupon.eclipseblade;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Knocks back on hit, fans out three wind blades, and dashes. */
public class WindBladeItem extends ElementalSwordItem {
	public WindBladeItem(Properties properties) {
		super("wind", Balance.WIND_BLADE, Balance.GALE_STEP_COOLDOWN, () -> Items.BREEZE_ROD,
				new Effects(ModRegistry.WIND_SLASH, ModRegistry.WIND_SLASH, ModRegistry.WIND_HIT,
						ModSounds.WIND_SWING, ModSounds.WIND_HIT, ModSounds.WIND_BLADES),
				properties);
	}

	@Override
	protected void onLandedHit(LivingEntity target, LivingEntity attacker) {
		float yaw = attacker.getYRot() * Mth.DEG_TO_RAD;
		target.knockback(Balance.WIND_KNOCKBACK, Mth.sin(yaw), -Mth.cos(yaw));
		target.hurtMarked = true;
	}

	@Override
	protected void onSmashImpact(ServerPlayer owner, ItemStack weapon, float baseDamage) {
		Set<UUID> hit = new HashSet<>();
		for (int i = -1; i <= 1; i++) {
			CrescentWave.launch(owner, this, weapon, baseDamage, CrescentWave.Shape.WIND, ModRegistry.WIND_BLADES_DAMAGE,
					owner.getYRot() + i * Balance.WIND_BLADE_SPREAD_DEGREES, hit, target -> { });
		}
	}

	@Override
	protected boolean useSkill(ServerPlayer player) {
		if (!GaleStep.start(player, this)) {
			return false;
		}
		this.playPose(player, ComboStep.SWEEP);
		ModSounds.play(player.level(), player.position(), ModSounds.WIND_SKILL, 1.0F, 1.0F);
		return true;
	}
}
