package danupon.eclipseblade;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;

/**
 * A sword with the 3-hit combo. Everything else in the mod (combo tracking, animation, slash quads, packets) works for
 * any subclass; a new sword supplies its numbers, effects and skills here.
 */
public abstract class ComboSwordItem extends SwordItem {
	private static final float PLAYER_BASE_DAMAGE = 1.0F;
	private static final float PLAYER_BASE_SPEED = 4.0F;

	/** Particle types and sounds of one sword. The sprite sets of slash and smash need seven frames, hit needs five. */
	public record Effects(SimpleParticleType slash, SimpleParticleType smash, SimpleParticleType hit,
			SoundEvent swingSound, SoundEvent hitSound, SoundEvent finisherSound) {
	}

	private record SwordTier(Balance.Sword stats, Supplier<? extends ItemLike> repairItem) implements Tier {
		@Override
		public int getUses() {
			return this.stats.durability();
		}

		@Override
		public float getSpeed() {
			return 9.0F;
		}

		@Override
		public float getAttackDamageBonus() {
			return this.stats.attackDamage() - PLAYER_BASE_DAMAGE;
		}

		@Override
		public TagKey<Block> getIncorrectBlocksForDrops() {
			return BlockTags.INCORRECT_FOR_NETHERITE_TOOL;
		}

		@Override
		public int getEnchantmentValue() {
			return this.stats.enchantability();
		}

		@Override
		public Ingredient getRepairIngredient() {
			return Ingredient.of(this.repairItem.get());
		}
	}

	private final Effects effects;

	protected ComboSwordItem(Balance.Sword stats, Supplier<? extends ItemLike> repairItem, Effects effects, Properties properties) {
		this(new SwordTier(stats, repairItem), stats, effects, properties);
	}

	private ComboSwordItem(Tier tier, Balance.Sword stats, Effects effects, Properties properties) {
		super(tier, properties.attributes(createAttributes(tier, 0, stats.attackSpeed() - PLAYER_BASE_SPEED)));
		this.effects = effects;
	}

	/** Every sword explains its hit effect and finisher; the text lives in the lang files. */
	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable(this.getDescriptionId() + ".hit").withStyle(ChatFormatting.GRAY));
		lines.add(Component.translatable(this.getDescriptionId() + ".finisher").withStyle(ChatFormatting.GRAY));
	}

	public Effects effects() {
		return this.effects;
	}

	/** Skill: the blade dealt damage to a target. Server only. */
	protected abstract void onLandedHit(LivingEntity target, LivingEntity attacker);

	/**
	 * Skill: the charged third hit reaches the ground. Server only.
	 *
	 * @param baseDamage the owner's attack damage at the time of the click
	 */
	protected abstract void onSmashImpact(ServerPlayer owner, ItemStack weapon, float baseDamage);

	/** Called by vanilla only after the hit actually dealt damage. */
	@Override
	public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		if (target.level() instanceof ServerLevel) {
			this.onLandedHit(target, attacker);
			this.showHit(target);
			ModSounds.play(target.level(), target.position(), this.effects.hitSound(), 0.9F, 0.95F + target.getRandom().nextFloat() * 0.1F);
		}
		return super.hurtEnemy(stack, target, attacker);
	}

	public void showHit(LivingEntity target) {
		if (target.level() instanceof ServerLevel level) {
			level.sendParticles(this.effects.hit(), target.getX(), target.getY(0.6), target.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
		}
	}
}
