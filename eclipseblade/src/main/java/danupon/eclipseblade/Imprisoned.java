package danupon.eclipseblade;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.phys.Vec3;

/**
 * The water prison as a status effect, so the held player's own client knows about it. LivingEntityMixin stops AI and
 * input, PlayerMixin stops attacks; this class pins the position.
 */
public class Imprisoned extends MobEffect {
	private static final double MAX_DRIFT = 0.3;
	/** Players move on their own client, so allow for lag before pulling them back. */
	private static final double MAX_PLAYER_DRIFT = 1.0;

	public Imprisoned() {
		super(MobEffectCategory.HARMFUL, 0x3FA9F5);
		ResourceLocation id = EclipseBlade.id("water_prison");
		AttributeModifier.Operation total = AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
		this.addAttributeModifier(Attributes.MOVEMENT_SPEED, id, -1.0, total);
		this.addAttributeModifier(Attributes.FLYING_SPEED, id, -1.0, total);
		this.addAttributeModifier(Attributes.JUMP_STRENGTH, id, -1.0, total);
		this.addAttributeModifier(Attributes.GRAVITY, id, -1.0, total);
		this.addAttributeModifier(Attributes.KNOCKBACK_RESISTANCE, id, 1.0, AttributeModifier.Operation.ADD_VALUE);
	}

	static void init() {
		// Touch attacks such as a slime's do not come from the AI.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((target, source, amount) ->
				!(source.getDirectEntity() instanceof LivingEntity attacker && attacker == source.getEntity() && isHeld(attacker)));
		UseItemCallback.EVENT.register((player, level, hand) ->
				isHeld(player) ? InteractionResultHolder.fail(player.getItemInHand(hand)) : InteractionResultHolder.pass(player.getItemInHand(hand)));
	}

	public static boolean isHeld(LivingEntity entity) {
		return entity.hasEffect(ModRegistry.IMPRISONED);
	}

	static void hold(LivingEntity target, ServerPlayer owner) {
		target.stopRiding();
		target.stopUsingItem();
		if (target instanceof Creeper creeper) {
			creeper.setSwellDir(-1);
		}
		if (!target.addEffect(new MobEffectInstance(ModRegistry.IMPRISONED, Balance.WATER_PRISON_TICKS, 0, false, false, true), owner)) {
			return;
		}
		target.setAttached(ModRegistry.HELD_AT, target.position());
		target.setDeltaMovement(Vec3.ZERO);
		target.hurtMarked = true;
		WaterPrisonEntity bubble = new WaterPrisonEntity(ModRegistry.WATER_PRISON, target.level());
		bubble.follow(target);
		target.level().addFreshEntity(bubble);
	}

	@Override
	public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
		return true;
	}

	@Override
	public boolean applyEffectTick(LivingEntity entity, int amplifier) {
		if (entity.level().isClientSide) {
			return true;
		}
		Vec3 anchor = entity.getAttachedOrCreate(ModRegistry.HELD_AT, entity::position);
		entity.resetFallDistance();
		double drift = anchor.distanceTo(entity.position());
		if (entity instanceof ServerPlayer player) {
			if (drift > MAX_PLAYER_DRIFT) {
				player.connection.teleport(anchor.x, anchor.y, anchor.z, player.getYRot(), player.getXRot());
			}
		} else {
			entity.setDeltaMovement(Vec3.ZERO);
			if (drift > MAX_DRIFT) {
				entity.teleportTo(anchor.x, anchor.y, anchor.z);
			}
		}
		return true;
	}
}
