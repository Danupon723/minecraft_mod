package danupon.elementalwings.client;

import danupon.elementalwings.ElementalWings;
import danupon.elementalwings.WingSlot;
import java.util.function.Predicate;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.entity.LivingEntity;

/** Talks to the separate Eclipse Armor mod through Fabric's object share, so neither jar needs the other. */
final class ArmorCompat {
	private static final String IS_WEARING = "elementalwings:is_wearing";
	private static final String IS_CLOAKED = "eclipsearmor:is_cloaked";
	private static boolean failed;

	private ArmorCompat() {
	}

	static void init() {
		Predicate<LivingEntity> wearing = WingSlot::isWearing;
		FabricLoader.getInstance().getObjectShare().put(IS_WEARING, wearing);
	}

	/** Looked up every time: the other mod may be missing or register later. */
	@SuppressWarnings("unchecked")
	static boolean isCloaked(LivingEntity entity) {
		if (!(FabricLoader.getInstance().getObjectShare().get(IS_CLOAKED) instanceof Predicate<?> predicate)) {
			return false;
		}
		try {
			return ((Predicate<LivingEntity>) predicate).test(entity);
		} catch (Exception e) {
			if (!failed) {
				failed = true;
				ElementalWings.LOGGER.warn("{} failed, showing the wings", IS_CLOAKED, e);
			}
			return false;
		}
	}
}
