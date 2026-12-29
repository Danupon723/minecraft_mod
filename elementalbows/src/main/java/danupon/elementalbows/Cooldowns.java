package danupon.elementalbows;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;

/** When each bow's skill is ready again. Kept on the player and saved, so neither relogging nor dying resets it. */
public final class Cooldowns {
	/** Game time of the overworld, which is saved with the world and shared by all dimensions. */
	public record Entry(long end, int total) {
		static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.LONG.fieldOf("end").forGetter(Entry::end), Codec.INT.fieldOf("total").forGetter(Entry::total)
		).apply(instance, Entry::new));
	}

	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final String[] PIECES = {"_helmet", "_chestplate", "_leggings", "_boots"};

	private static final AttachmentType<Map<String, Entry>> READY_AT = AttachmentRegistry.create(ElementalBows.id("cooldowns"),
			builder -> builder.persistent(Codec.unboundedMap(Codec.STRING, Entry.CODEC)).copyOnDeath());

	private Cooldowns() {
	}

	static void init() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sync(handler.player));
	}

	private static long now(ServerPlayer player) {
		return player.server.overworld().getGameTime();
	}

	/** 0 when ready. Never more than a full cooldown, even if the world's clock was turned back. */
	public static int remaining(ServerPlayer player, Element element) {
		Map<String, Entry> entries = player.getAttached(READY_AT);
		Entry entry = entries == null ? null : entries.get(element.key);
		return entry == null ? 0 : (int) Mth.clamp(entry.end - now(player), 0L, Math.min(entry.total, element.cooldownTicks));
	}

	/** Starts the cooldown and returns true if the skill was ready. */
	static boolean tryStart(ServerPlayer player, Element element) {
		if (player.isSpectator() || remaining(player, element) > 0) {
			return false;
		}
		int total = total(player, element);
		Map<String, Entry> old = player.getAttached(READY_AT);
		Map<String, Entry> entries = old == null ? new HashMap<>() : new HashMap<>(old);
		entries.put(element.key, new Entry(now(player) + total, total));
		player.setAttached(READY_AT, entries);
		Payloads.send(player, new Payloads.Cooldown(element.ordinal(), total, total));
		return true;
	}

	/** A quarter shorter with the whole matching set of the armor mod, which is only known by its item ids. */
	public static int total(ServerPlayer player, Element element) {
		for (int i = 0; i < SLOTS.length; i++) {
			ResourceLocation worn = BuiltInRegistries.ITEM.getKey(player.getItemBySlot(SLOTS[i]).getItem());
			if (!worn.getNamespace().equals("eclipsearmor") || !worn.getPath().equals(element.key + PIECES[i])) {
				return element.cooldownTicks;
			}
		}
		return element.cooldownTicks * 3 / 4;
	}

	private static void sync(ServerPlayer player) {
		Map<String, Entry> entries = player.getAttached(READY_AT);
		for (Element element : Element.values()) {
			int remaining = remaining(player, element);
			int total = entries != null && remaining > 0 ? entries.get(element.key).total : element.cooldownTicks;
			Payloads.send(player, new Payloads.Cooldown(element.ordinal(), remaining, Math.max(total, remaining)));
		}
	}
}
