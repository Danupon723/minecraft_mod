package danupon.eclipseblade;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Server-side effects that run for several ticks: waves, rings, spikes, dashes. */
final class ActiveSkills {
	/** Each entry is called once per tick and returns false when it is finished. */
	private static final List<BooleanSupplier> ACTIVE = new ArrayList<>();

	private ActiveSkills() {
	}

	static void add(BooleanSupplier skill) {
		ACTIVE.add(skill);
	}

	static void tickAll() {
		// Copied because a hit may run other mods' code that launches something here.
		for (BooleanSupplier skill : List.copyOf(ACTIVE)) {
			if (!skill.getAsBoolean()) {
				ACTIVE.remove(skill);
			}
		}
	}

	static void clearAll() {
		ACTIVE.clear();
	}
}
