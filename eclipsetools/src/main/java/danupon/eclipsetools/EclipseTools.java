package danupon.eclipsetools;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class EclipseTools implements ModInitializer {
	public static final String MOD_ID = "eclipsetools";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		ModSounds.init();
		ModItems.init();
		Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, id("shaped_keep_enchantments"), KeepEnchantmentsRecipe.SERIALIZER);
		OreSightPayload.init();
		BreakAbilities.init();
	}
}
