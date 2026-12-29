package danupon.elementalbows;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/** Stands in for the optional armor mod when it is not loaded: only its item ids matter. */
public class FakeArmorMod implements ModInitializer {
	@Override
	public void onInitialize() {
		if (FabricLoader.getInstance().isModLoaded("eclipsearmor")) {
			return;
		}
		for (Element element : Element.values()) {
			for (String piece : new String[] {"helmet", "chestplate", "leggings", "boots"}) {
				Registry.register(BuiltInRegistries.ITEM, ResourceLocation.fromNamespaceAndPath("eclipsearmor", element.key + "_" + piece), new Item(new Item.Properties()));
			}
		}
	}
}
