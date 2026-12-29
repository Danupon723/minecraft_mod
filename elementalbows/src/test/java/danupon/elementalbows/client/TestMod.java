package danupon.elementalbows.client;

import danupon.elementalbows.ElementalBows;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;

/** Starts the common half of the mod once for all tests. */
final class TestMod {
	private static boolean started;

	private TestMod() {
	}

	static synchronized void start() {
		if (!started) {
			started = true;
			SharedConstants.tryDetectVersion();
			Bootstrap.bootStrap();
			new ElementalBows().onInitialize();
		}
	}
}
