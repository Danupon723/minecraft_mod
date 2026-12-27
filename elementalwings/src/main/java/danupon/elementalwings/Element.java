package danupon.elementalwings;

import java.util.Locale;

public enum Element {
	EARTH, WATER, WIND, FIRE;

	public final String id = this.name().toLowerCase(Locale.ROOT);
}
