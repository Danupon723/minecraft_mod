package danupon.eclipsetools;

import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;

/** One tier for all tools, only the mining speed differs. Damage is set per tool, so the tier adds none. */
public record ToolTier(float speed) implements Tier {
	@Override
	public int getUses() {
		return Balance.DURABILITY;
	}

	@Override
	public float getSpeed() {
		return this.speed;
	}

	@Override
	public float getAttackDamageBonus() {
		return 0;
	}

	@Override
	public TagKey<Block> getIncorrectBlocksForDrops() {
		return BlockTags.INCORRECT_FOR_NETHERITE_TOOL;
	}

	@Override
	public int getEnchantmentValue() {
		return Balance.ENCHANTMENT_VALUE;
	}

	@Override
	public Ingredient getRepairIngredient() {
		return Ingredient.of(Items.AMETHYST_SHARD);
	}
}
