package danupon.eclipseblade.test;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/** Stands in for the optional armor mod: only its item ids matter. */
public class FakeArmorMod implements ModInitializer {
	@Override
	public void onInitialize() {
		for (String piece : new String[] {"helmet", "chestplate", "leggings", "boots"}) {
			ResourceLocation id = ResourceLocation.fromNamespaceAndPath("eclipsearmor", "earth_" + piece);
			if (!BuiltInRegistries.ITEM.containsKey(id)) {
				Registry.register(BuiltInRegistries.ITEM, id, new Item(new Item.Properties()));
			}
		}
	}
}
