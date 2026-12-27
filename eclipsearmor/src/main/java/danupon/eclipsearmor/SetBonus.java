package danupon.eclipsearmor;

import com.mojang.serialization.Codec;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/** Extra health of a full set, and the temporary rock shield. */
public final class SetBonus {
	public static final ResourceLocation HEALTH_ID = EclipseArmor.id("set_health");
	public static final ResourceLocation SHIELD_ID = EclipseArmor.id("rock_shield");
	public static final float SHIELD_POINTS = 8.0F;
	public static final int SHIELD_TICKS = 160;

	/** Game time at which the rock shield ends. Saved, because the absorption points are saved too. */
	private static final AttachmentType<Long> SHIELD_END = AttachmentRegistry.create(
			EclipseArmor.id("shield_end"), builder -> builder.persistent(Codec.LONG));
	/** The set seen last tick. Missing right after login, which is how login stays silent. */
	private static final AttachmentType<Optional<Element>> LAST_SET = AttachmentRegistry.create(EclipseArmor.id("last_set"));

	private SetBonus() {
	}

	static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
				tick(player);
			}
		});
		ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {
			// Coming back from the End makes a new player object without modifiers, which would cut health down to 20.
			if (alive) {
				AttributeModifier modifier = oldPlayer.getAttribute(Attributes.MAX_HEALTH).getModifier(HEALTH_ID);
				if (modifier != null) {
					newPlayer.getAttribute(Attributes.MAX_HEALTH).addOrReplacePermanentModifier(modifier);
					newPlayer.setHealth(oldPlayer.getHealth());
				}
			}
		});
	}

	/** Runs once per server tick for every player. */
	public static void tick(ServerPlayer player) {
		if (player.isDeadOrDying()) {
			return;
		}
		Element set = Element.wornBy(player);
		updateHealth(player, set);
		tickShield(player);

		Optional<Element> now = Optional.ofNullable(set);
		Optional<Element> before = player.setAttached(LAST_SET, now);
		if (set != null && before != null && !before.equals(now)) {
			ModSounds.play(player, ModSounds.SET_EQUIP, 0.7F);
		}
		Skills.tickPlayer(player, set);
	}

	private static void updateHealth(ServerPlayer player, Element set) {
		AttributeInstance attribute = player.getAttribute(Attributes.MAX_HEALTH);
		AttributeModifier current = attribute.getModifier(HEALTH_ID);
		boolean stale = false;
		for (AttributeModifier modifier : attribute.getModifiers()) {
			stale |= modifier.id().getNamespace().equals(EclipseArmor.MOD_ID) && !modifier.id().equals(HEALTH_ID);
		}
		boolean upToDate = set == null ? current == null : current != null && current.amount() == set.bonusHealth;
		if (upToDate && !stale) {
			return;
		}
		// Keep the ratio, so changing sets can neither heal nor hurt.
		float ratio = player.getHealth() / player.getMaxHealth();
		for (AttributeModifier modifier : List.copyOf(attribute.getModifiers())) {
			if (modifier.id().getNamespace().equals(EclipseArmor.MOD_ID)) {
				attribute.removeModifier(modifier.id());
			}
		}
		if (set != null) {
			attribute.addPermanentModifier(new AttributeModifier(HEALTH_ID, set.bonusHealth, AttributeModifier.Operation.ADD_VALUE));
		}
		player.setHealth(ratio * player.getMaxHealth());
	}

	/** Returns false when a shield is already up: shields never stack. */
	static boolean startShield(ServerPlayer player) {
		AttributeInstance attribute = player.getAttribute(Attributes.MAX_ABSORPTION);
		if (attribute.hasModifier(SHIELD_ID)) {
			return false;
		}
		attribute.addPermanentModifier(new AttributeModifier(SHIELD_ID, SHIELD_POINTS, AttributeModifier.Operation.ADD_VALUE));
		player.setAbsorptionAmount(player.getAbsorptionAmount() + SHIELD_POINTS);
		player.setAttached(SHIELD_END, player.level().getGameTime() + SHIELD_TICKS);
		return true;
	}

	private static void tickShield(ServerPlayer player) {
		Holder<Attribute> holder = Attributes.MAX_ABSORPTION;
		AttributeInstance attribute = player.getAttribute(holder);
		if (!attribute.hasModifier(SHIELD_ID)) {
			return;
		}
		long left = player.getAttachedOrElse(SHIELD_END, 0L) - player.level().getGameTime();
		if (left <= 0 || left > SHIELD_TICKS) {
			attribute.removeModifier(SHIELD_ID);
			player.removeAttached(SHIELD_END);
			// Clamps to what other sources, such as a golden apple, still allow.
			player.setAbsorptionAmount(player.getAbsorptionAmount());
		}
	}

	/** Hunger regeneration heals the same share of the bar as it does on 20 health. */
	public static float scaleNaturalRegeneration(Player player, float amount) {
		return Element.wornBy(player) == null ? amount : amount * player.getMaxHealth() / 20.0F;
	}
}
