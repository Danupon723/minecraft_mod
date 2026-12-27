package danupon.eclipsearmor;

import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** The five sets and every number that differs between them. */
public enum Element {
	EARTH(120, 20, 0x4FD25A, "earth_blade", () -> Items.EMERALD),
	WATER(110, 25, 0x35B8F0, "water_blade", () -> Items.PRISMARINE_CRYSTALS),
	WIND(100, 18, 0x5FE3CF, "wind_blade", () -> Items.PHANTOM_MEMBRANE),
	FIRE(115, 22, 0xFF7A1E, "fire_blade", () -> Items.MAGMA_CREAM),
	ECLIPSE(105, 30, 0x8C52FF, "eclipse_blade", () -> Items.AMETHYST_SHARD);

	private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	public final String id = this.name().toLowerCase(Locale.ROOT);
	public final int bonusHealth;
	public final int cooldownTicks;
	public final int color;
	public final Supplier<Item> repairItem;
	private final ResourceLocation swordId;

	Element(int bonusHealth, int cooldownSeconds, int color, String sword, Supplier<Item> repairItem) {
		this.bonusHealth = bonusHealth;
		this.cooldownTicks = cooldownSeconds * 20;
		this.color = color;
		this.swordId = ResourceLocation.fromNamespaceAndPath("eclipseblade", sword);
		this.repairItem = repairItem;
	}

	/** The element whose four pieces are all worn, or null. */
	public static Element wornBy(LivingEntity entity) {
		Element found = null;
		for (EquipmentSlot slot : ARMOR) {
			if (!(entity.getItemBySlot(slot).getItem() instanceof ElementArmorItem item) || found != null && item.element != found) {
				return null;
			}
			found = item.element;
		}
		return found;
	}

	/** By id, so the sword mod stays optional. */
	public boolean isMatchingSwordHeld(LivingEntity entity) {
		return this.swordId.equals(BuiltInRegistries.ITEM.getKey(entity.getMainHandItem().getItem()))
				|| this.swordId.equals(BuiltInRegistries.ITEM.getKey(entity.getOffhandItem().getItem()));
	}

	public int cooldownTicks(boolean matchingSword) {
		return matchingSword ? this.cooldownTicks * 3 / 4 : this.cooldownTicks;
	}
}
