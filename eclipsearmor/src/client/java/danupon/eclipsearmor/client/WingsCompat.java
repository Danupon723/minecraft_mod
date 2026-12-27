package danupon.eclipsearmor.client;

import danupon.eclipsearmor.EclipseArmor;
import java.util.function.Predicate;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.entity.LivingEntity;

/** Talks to the separate Elemental Wings mod through Fabric's object share, so neither jar needs the other. */
final class WingsCompat {
	private static final String IS_WEARING = "elementalwings:is_wearing";
	private static final String IS_CLOAKED = "eclipsearmor:is_cloaked";
	private static boolean failed;

	private WingsCompat() {
	}

	static void init() {
		Predicate<LivingEntity> cloaked = ClientState::isInShadow;
		FabricLoader.getInstance().getObjectShare().put(IS_CLOAKED, cloaked);
	}

	/** Looked up every time: the other mod may be missing or register later. */
	@SuppressWarnings("unchecked")
	static boolean isWearingWings(LivingEntity entity) {
		if (!(FabricLoader.getInstance().getObjectShare().get(IS_WEARING) instanceof Predicate<?> predicate)) {
			return false;
		}
		try {
			return ((Predicate<LivingEntity>) predicate).test(entity);
		} catch (Exception e) {
			if (!failed) {
				failed = true;
				EclipseArmor.LOGGER.warn("{} failed, showing the armor's own wings", IS_WEARING, e);
			}
			return false;
		}
	}
}
