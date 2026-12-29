package danupon.elementalbows.client;

import danupon.elementalbows.ElementalBows;
import java.util.function.Predicate;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.entity.LivingEntity;

/** Asks the separate armor mod, through Fabric's object share, who is hidden by its shadow skill. */
final class ArmorCompat {
	static final String IS_CLOAKED = "eclipsearmor:is_cloaked";
	private static boolean failed;

	private ArmorCompat() {
	}

	/** Looked up every time: the other mod may be missing or register later. */
	@SuppressWarnings("unchecked")
	static boolean isCloaked(LivingEntity entity) {
		if (!(FabricLoader.getInstance().getObjectShare().get(IS_CLOAKED) instanceof Predicate<?> predicate)) {
			return false;
		}
		try {
			return ((Predicate<LivingEntity>) predicate).test(entity);
		} catch (RuntimeException | LinkageError e) {
			if (!failed) {
				failed = true;
				ElementalBows.LOGGER.warn("{} failed, showing the bow effect", IS_CLOAKED, e);
			}
			return false;
		}
	}
}
