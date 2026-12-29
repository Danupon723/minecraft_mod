package danupon.elementalbows;

import danupon.elementalbows.mixin.AbstractArrowInvoker;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * An arrow shot by an elemental bow. Its damage is exactly what the tooltip says: it depends on the draw, not on the
 * current speed, and there is no random critical bonus. A skill arrow does no damage itself, it only marks where the skill starts.
 */
public class ElementalArrow extends AbstractArrow {
	private static final EntityDataAccessor<Byte> ELEMENT = SynchedEntityData.defineId(ElementalArrow.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Boolean> SKILL = SynchedEntityData.defineId(ElementalArrow.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> STRAIGHT = SynchedEntityData.defineId(ElementalArrow.class, EntityDataSerializers.BOOLEAN);

	public static final double STRAIGHT_RANGE = 40.0;
	private static final float VANILLA_BASE_DAMAGE = 2.0F;
	private static final float FULL_SPEED = 3.0F;
	private static final int SKILL_FLIGHT_LIMIT = 200;

	/** Set by the client: draws the trail. */
	public static Consumer<ElementalArrow> clientTick = arrow -> {
	};

	private float pull = 1.0F;
	private boolean full;
	private double travelled;
	private AbstractArrow original;
	private IntSet pierced;

	public ElementalArrow(EntityType<? extends ElementalArrow> type, Level level) {
		super(type, level);
	}

	ElementalArrow(ServerLevel level, LivingEntity shooter, ItemStack ammo, ItemStack bow, Element element, float pull, boolean full, boolean skill) {
		super(ModRegistry.ARROW, shooter, level, ammo.copy(), bow);
		this.original = createOriginal(level, shooter, ammo);
		this.pull = pull;
		this.full = full;
		this.entityData.set(ELEMENT, (byte) element.ordinal());
		this.entityData.set(SKILL, skill);
		this.entityData.set(STRAIGHT, full && element == Element.WIND);
		if (skill) {
			this.clearFire();
		}
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(ELEMENT, (byte) 0);
		builder.define(SKILL, false);
		builder.define(STRAIGHT, false);
	}

	public Element element() {
		return Element.byId(this.entityData.get(ELEMENT));
	}

	public boolean isSkill() {
		return this.entityData.get(SKILL);
	}

	public boolean isStuck() {
		return this.inGround;
	}

	/** The arrow the ammunition would have made, for its potion, glow or modded effect. Never added to the world. */
	private static AbstractArrow createOriginal(Level level, LivingEntity shooter, ItemStack ammo) {
		if (shooter == null || !(ammo.getItem() instanceof ArrowItem item) || item == Items.ARROW) {
			return null;
		}
		return item.createArrow(level, ammo.copy(), shooter, null);
	}

	@Override
	protected double getDefaultGravity() {
		return this.entityData.get(STRAIGHT) ? 0.0 : super.getDefaultGravity();
	}

	@Override
	public void tick() {
		Vec3 before = this.position();
		super.tick();
		if (this.level().isClientSide) {
			clientTick.accept(this);
			return;
		}
		if (this.isRemoved()) {
			return;
		}
		if (this.entityData.get(STRAIGHT)) {
			this.travelled += this.position().distanceTo(before);
			if (this.travelled >= STRAIGHT_RANGE || this.inGround) {
				this.entityData.set(STRAIGHT, false);
			}
		}
		if (this.isSkill() && (this.tickCount > SKILL_FLIGHT_LIMIT || !(this.getOwner() instanceof ServerPlayer))) {
			this.discard();
		}
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		if (!super.canHitEntity(entity) || this.pierced != null && this.pierced.contains(entity.getId())) {
			return false;
		}
		// The skill flies past friends to where it can do something.
		return !this.isSkill() || !(this.getOwner() instanceof Player shooter) || !(Targets.living(entity) instanceof LivingEntity living) || Targets.canHit(shooter, living);
	}

	@Override
	protected void onHitBlock(BlockHitResult hit) {
		if (this.isSkill() && this.level() instanceof ServerLevel level) {
			// Without the vanilla part: a skill presses no button, breaks no pot and lights no candle.
			this.land(level, hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(0.1)));
			return;
		}
		if (this.level() instanceof ServerLevel level) {
			Payloads.burst(level, this.element(), hit.getLocation(), 0.0F);
		}
		super.onHitBlock(hit);
		this.pierced = null;
	}

	private void land(ServerLevel level, Vec3 at) {
		if (this.getOwner() instanceof ServerPlayer shooter && shooter.level() == level && !shooter.isSpectator()) {
			SkillZone.start(level, shooter, this.element(), at);
		}
		this.discard();
	}

	/** Vanilla's order of events, with our damage and without the critical roll. */
	@Override
	protected void onHitEntity(EntityHitResult hit) {
		Entity entity = hit.getEntity();
		if (!(this.level() instanceof ServerLevel level)) {
			if (!this.isSkill()) {
				this.setDeltaMovement(this.getDeltaMovement().scale(0.2));
			}
			return;
		}
		if (this.isSkill()) {
			this.land(level, entity.position().add(0.0, 0.1, 0.0));
			return;
		}
		if (this.getPierceLevel() > 0) {
			if (this.pierced == null) {
				this.pierced = new IntOpenHashSet(5);
			}
			if (this.pierced.size() >= this.getPierceLevel() + 1) {
				this.discard();
				return;
			}
			this.pierced.add(entity.getId());
		}
		Entity owner = this.getOwner();
		DamageSource source = this.damageSources().arrow(this, owner != null ? owner : this);
		if (owner instanceof LivingEntity shooter) {
			shooter.setLastHurtMob(entity);
		}
		boolean enderman = entity.getType() == EntityType.ENDERMAN;
		int fireTicks = entity.getRemainingFireTicks();
		if (this.isOnFire() && !enderman) {
			entity.igniteForSeconds(5.0F);
		}
		LivingEntity living = Targets.living(entity);
		// Asked before the hit, which may kill the target.
		boolean enemy = this.full && living != null && owner instanceof ServerPlayer shooter && !shooter.isSpectator() && Targets.canHit(shooter, living);
		if (entity.hurt(source, this.damage(level, entity, source))) {
			if (enderman) {
				return;
			}
			if (entity instanceof LivingEntity target) {
				if (this.getPierceLevel() <= 0) {
					target.setArrowCount(target.getArrowCount() + 1);
				}
				this.doKnockback(target, source);
				EnchantmentHelper.doPostAttackEffectsWithItemSource(level, target, source, this.getWeaponItem());
				this.applyOriginal(target);
				if (target != owner && target instanceof Player && owner instanceof ServerPlayer shooter && !this.isSilent()) {
					shooter.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.ARROW_HIT_PLAYER, 0.0F));
				}
			}
			if (enemy) {
				this.applyElement((ServerPlayer) owner, living);
			}
			ModSounds.play(level, this.position(), this.element(), ModSounds.Kind.HIT, 1.0F);
			Payloads.burst(level, this.element(), hit.getLocation(), 0.0F);
			if (this.getPierceLevel() <= 0) {
				this.discard();
			}
		} else {
			entity.setRemainingFireTicks(fireTicks);
			this.deflect(ProjectileDeflection.REVERSE, entity, owner, false);
			this.setDeltaMovement(this.getDeltaMovement().scale(0.2));
			if (this.getDeltaMovement().lengthSqr() < 1.0E-7) {
				if (this.pickup == Pickup.ALLOWED) {
					this.spawnAtLocation(this.getPickupItem(), 0.1F);
				}
				this.discard();
			}
		}
	}

	/** Table damage plus what Power adds to a vanilla arrow at full speed, both scaled by the draw. */
	private float damage(ServerLevel level, Entity target, DamageSource source) {
		ItemStack bow = this.getWeaponItem();
		float bonus = bow == null ? 0.0F : EnchantmentHelper.modifyDamage(level, bow, target, source, VANILLA_BASE_DAMAGE) - VANILLA_BASE_DAMAGE;
		return Math.max(0.0F, (this.element().damage + FULL_SPEED * bonus) * this.pull);
	}

	private void applyOriginal(LivingEntity target) {
		if (this.original == null && this.getOwner() instanceof LivingEntity shooter) {
			// After a reload only the item is left.
			this.original = createOriginal(this.level(), shooter, this.getPickupItemStackOrigin());
		}
		if (this.original != null) {
			this.original.setOwner(this.getOwner());
			this.original.setPos(this.position());
			((AbstractArrowInvoker) this.original).elementalbows$doPostHurtEffects(target);
		}
	}

	private void applyElement(ServerPlayer shooter, LivingEntity target) {
		switch (this.element()) {
			case ECLIPSE -> Bleeding.addStack(target, shooter);
			case EARTH -> target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1), shooter);
			case WATER -> {
				target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0), shooter);
				shooter.heal(1.0F);
			}
			case WIND -> {
				// What Punch I does, on top of any Punch on the bow.
				Vec3 push = this.getDeltaMovement().multiply(1.0, 0.0, 1.0).normalize().scale(0.6 * Targets.pushable(target));
				if (push.lengthSqr() > 0.0) {
					target.push(push.x, 0.1, push.z);
					target.hurtMarked = true;
				}
			}
			case FIRE -> target.igniteForSeconds(5.0F);
		}
	}

	@Override
	protected ItemStack getDefaultPickupItem() {
		return new ItemStack(Items.ARROW);
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putByte("Element", (byte) this.element().ordinal());
		tag.putBoolean("Skill", this.isSkill());
		tag.putBoolean("Straight", this.entityData.get(STRAIGHT));
		tag.putBoolean("Full", this.full);
		tag.putFloat("Pull", this.pull);
		tag.putDouble("Travelled", this.travelled);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		this.entityData.set(ELEMENT, (byte) Element.byId(tag.getByte("Element")).ordinal());
		this.entityData.set(SKILL, tag.getBoolean("Skill"));
		this.entityData.set(STRAIGHT, tag.getBoolean("Straight"));
		this.full = tag.getBoolean("Full");
		this.pull = tag.contains("Pull") ? Math.clamp(tag.getFloat("Pull"), 0.0F, 1.0F) : 1.0F;
		this.travelled = tag.getDouble("Travelled");
	}
}
