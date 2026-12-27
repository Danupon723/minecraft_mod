package danupon.eclipseblade;

import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A wave released by a third hit. Simulated on the server; clients only draw it. */
public final class CrescentWave {
	public static final float SPEED = 0.75F;
	public static final double CHEST_HEIGHT = 1.15;

	/**
	 * @param roll 90 is a vertical crescent, 0 a flat one
	 * @param size width of the drawn crescent
	 */
	record Shape(float distance, double halfWidth, double halfHeight, float roll, float size) {
		static final Shape ECLIPSE = new Shape(Balance.WAVE_DISTANCE, 0.5, 1.0, 90.0F, 2.1F);
		static final Shape WATER = new Shape(Balance.WATER_WAVE_DISTANCE, 1.2, 0.9, 12.0F, 3.0F);
		static final Shape WIND = new Shape(Balance.WIND_BLADE_DISTANCE, 0.5, 0.9, 0.0F, 1.7F);
	}

	private final ServerLevel level;
	private final ServerPlayer owner;
	private final ComboSwordItem sword;
	private final ItemStack weapon;
	private final float baseDamage;
	private final Shape shape;
	private final ResourceKey<DamageType> damageType;
	private final Vec3 direction;
	private final Set<UUID> hit;
	private final Consumer<LivingEntity> onHit;
	private Vec3 position;
	private double remaining;

	private CrescentWave(ServerPlayer owner, ComboSwordItem sword, ItemStack weapon, float baseDamage, Shape shape,
			ResourceKey<DamageType> damageType, Vec3 start, Vec3 direction, double distance, Set<UUID> hit, Consumer<LivingEntity> onHit) {
		this.level = owner.serverLevel();
		this.owner = owner;
		this.sword = sword;
		this.weapon = weapon;
		this.baseDamage = baseDamage;
		this.shape = shape;
		this.damageType = damageType;
		this.position = start;
		this.direction = direction;
		this.remaining = distance;
		this.hit = hit;
		this.onHit = onHit;
	}

	/**
	 * @param hit   targets already struck; share one set between waves that may hit a target only once together
	 * @param onHit extra effect on a target that took damage
	 */
	static void launch(ServerPlayer owner, ComboSwordItem sword, ItemStack weapon, float baseDamage, Shape shape,
			ResourceKey<DamageType> damageType, float yaw, Set<UUID> hit, Consumer<LivingEntity> onHit) {
		Vec3 direction = new Vec3(-Mth.sin(yaw * Mth.DEG_TO_RAD), 0.0, Mth.cos(yaw * Mth.DEG_TO_RAD));
		Vec3 start = owner.position().add(0.0, CHEST_HEIGHT, 0.0);
		HitResult wall = owner.level().clip(new ClipContext(
				start, start.add(direction.scale(shape.distance())), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
		double distance = wall.getType() == HitResult.Type.MISS ? shape.distance() : wall.getLocation().distanceTo(start);
		ActiveSkills.add(new CrescentWave(owner, sword, weapon, baseDamage, shape, damageType, start, direction, distance, hit, onHit)::tick);
		Payloads.broadcast(owner, new Payloads.PlayWave(sword, start, yaw, (float) distance, shape.roll(), shape.size()));
	}

	private boolean tick() {
		if (this.owner.isRemoved() || this.owner.level() != this.level) {
			return false;
		}
		double step = Math.min(SPEED, this.remaining);
		Vec3 next = this.position.add(this.direction.scale(step));
		AABB area = new AABB(this.position, next).inflate(this.shape.halfWidth(), this.shape.halfHeight(), this.shape.halfWidth());
		for (LivingEntity target : this.level.getEntitiesOfClass(LivingEntity.class, area,
				target -> !this.hit.contains(target.getUUID()) && SkillTargets.canHit(this.owner, target))) {
			// The hit box is wider than the path. Look from the owner's side of the step: its end can touch a wall.
			if (SkillTargets.isClear(this.owner, this.position, SkillTargets.closestPoint(target.getBoundingBox(), next))) {
				this.hit.add(target.getUUID());
				this.damage(target);
			}
		}
		this.position = next;
		this.remaining -= step;
		return this.remaining > 1.0E-4;
	}

	private void damage(LivingEntity target) {
		if (hurtWithWeapon(this.owner, this.weapon, target, this.damageType, this.baseDamage)) {
			this.onHit.accept(target);
			this.sword.showHit(target);
		}
	}

	/** Area damage of a finisher: half of the sword's damage, enchantments included. */
	static boolean hurtWithWeapon(ServerPlayer owner, ItemStack weapon, LivingEntity target, ResourceKey<DamageType> type, float baseDamage) {
		DamageSource source = SkillTargets.source(owner, type);
		float damage = EnchantmentHelper.modifyDamage(owner.serverLevel(), weapon, target, source, baseDamage) * Balance.AREA_DAMAGE_MULTIPLIER;
		// The smash itself may have hit this target a few ticks ago; the area part must still land.
		return Bleeding.hurtOutsideCooldown(target, source, damage);
	}
}
