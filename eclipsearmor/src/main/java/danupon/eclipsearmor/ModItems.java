package danupon.eclipsearmor;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

public final class ModItems {
	public static final ArmorItem.Type[] TYPES = {
			ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS};
	private static final int DURABILITY_MULTIPLIER = 40;
	private static final Map<Element, Map<ArmorItem.Type, Item>> ITEMS = new EnumMap<>(Element.class);

	private ModItems() {
	}

	public static Item get(Element element, ArmorItem.Type type) {
		return ITEMS.get(element).get(type);
	}

	static void init() {
		for (Element element : Element.values()) {
			Holder<ArmorMaterial> material = Registry.registerForHolder(BuiltInRegistries.ARMOR_MATERIAL, EclipseArmor.id(element.id),
					new ArmorMaterial(
							Map.of(ArmorItem.Type.BOOTS, 3, ArmorItem.Type.LEGGINGS, 6, ArmorItem.Type.CHESTPLATE, 8,
									ArmorItem.Type.HELMET, 3, ArmorItem.Type.BODY, 11),
							18, SoundEvents.ARMOR_EQUIP_NETHERITE, () -> Ingredient.of(element.repairItem.get()),
							// No vanilla layers: the client draws these with its own renderer.
							List.of(), 3.0F, 0.1F));
			Map<ArmorItem.Type, Item> set = new EnumMap<>(ArmorItem.Type.class);
			for (ArmorItem.Type type : TYPES) {
				set.put(type, Registry.register(BuiltInRegistries.ITEM, EclipseArmor.id(element.id + "_" + type.getName()),
						new ElementArmorItem(element, material, type,
								new Item.Properties().durability(type.getDurability(DURABILITY_MULTIPLIER)).fireResistant())));
			}
			ITEMS.put(element, set);
		}
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, EclipseArmor.id("armor"), FabricItemGroup.builder()
				.title(Component.translatable("itemGroup.eclipsearmor"))
				.icon(() -> new ItemStack(get(Element.ECLIPSE, ArmorItem.Type.HELMET)))
				.displayItems((parameters, output) -> {
					for (Element element : Element.values()) {
						for (ArmorItem.Type type : TYPES) {
							output.accept(get(element, type));
						}
					}
				}).build());
	}
}
