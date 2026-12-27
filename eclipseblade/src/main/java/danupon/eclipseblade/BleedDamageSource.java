package danupon.eclipseblade;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Credits the attacker and picks a message that works with and without one. */
public class BleedDamageSource extends DamageSource {
	public BleedDamageSource(Holder<DamageType> type, Entity attacker) {
		super(type, null, attacker);
	}

	@Override
	public Component getLocalizedDeathMessage(LivingEntity victim) {
		Entity attacker = this.getEntity();
		if (attacker == null) {
			return super.getLocalizedDeathMessage(victim);
		}
		String key = "death.attack." + this.getMsgId();
		ItemStack weapon = attacker instanceof LivingEntity living ? living.getMainHandItem() : ItemStack.EMPTY;
		if (weapon.has(DataComponents.CUSTOM_NAME)) {
			return Component.translatable(key + ".item", victim.getDisplayName(), attacker.getDisplayName(), weapon.getDisplayName());
		}
		return Component.translatable(key + ".player", victim.getDisplayName(), attacker.getDisplayName());
	}
}
