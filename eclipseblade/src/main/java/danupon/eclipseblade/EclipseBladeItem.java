package danupon.eclipseblade;

import java.util.HashSet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Every hit adds a bleed stack; the smash releases a crescent wave. */
public class EclipseBladeItem extends ComboSwordItem {
	public EclipseBladeItem(Properties properties) {
		super(Balance.ECLIPSE_BLADE, () -> Items.ECHO_SHARD,
				new Effects(ModRegistry.ECLIPSE_SLASH, ModRegistry.ECLIPSE_SMASH, ModRegistry.ECLIPSE_HIT,
						ModSounds.ECLIPSE_SWING, ModSounds.ECLIPSE_HIT, ModSounds.ECLIPSE_WAVE),
				properties.fireResistant());
	}

	@Override
	protected void onLandedHit(LivingEntity target, LivingEntity attacker) {
		Bleeding.addStack(target, attacker);
	}

	@Override
	protected void onSmashImpact(ServerPlayer owner, ItemStack weapon, float baseDamage) {
		CrescentWave.launch(owner, this, weapon, baseDamage, CrescentWave.Shape.ECLIPSE, ModRegistry.WAVE_DAMAGE,
				owner.getYRot(), new HashSet<>(), target -> Bleeding.addStack(target, owner));
	}
}
