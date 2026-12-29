package danupon.elementalbows.client;

import danupon.elementalbows.Element;

/**
 * The approved motion of the held effect. A direct port of AURA in the design's viewer.js, so the formulas are kept as
 * they are there. Positions and sizes are in model pixels from the picture centre, t is in seconds, c is the draw from 0 to 1.
 */
final class Aura {
	interface Sink {
		void add(double x, double y, double z, double size, int color);
	}

	private static final double TAU = Math.PI * 2.0;
	/** The draw as the effect sees it, by model stage: idle and the three pulling models. */
	static final double[] CHARGE = {0.0, 0.35, 0.7, 1.0};
	static final int FULL_STAGE = 3;
	static final int GATHERING = 10;
	private static final int ARROW_LENGTH = 33;
	/** Where the arrow's end sits on the string of the fully drawn model. */
	private static final int[] NOCK = {-19, -17, -20, -18, -19};

	private static final int[] EARTH_STONES = {0x8F7F64, 0xB0A180, 0x746650, 0x6FA53A};
	private static final int[] EARTH_MOTES = {0xD2FFB8, 0x7DF09A, 0x34C465};
	private static final int[] WATER_STREAM = {0xD6FBFF, 0x92F0F7, 0x4CCBEA, 0x2A9BE0};
	private static final int[] WIND_GUST = {0xFFFFFF, 0xE6FFF5, 0xA6FFE0, 0x5FE3C2};
	/** The brightest colour of each bow, for the motes at the arrow tip. */
	private static final int[] TIP = {0x94F6FF, 0x9CF070, 0x92F7EA, 0x96F0D5, 0xFFB52E};

	private static final double[] RANDOM = new double[160];

	static {
		for (int i = 0; i < RANDOM.length; i++) {
			RANDOM[i] = fraction(Math.sin(i * 127.1 + 11.7) * 43758.5);
		}
	}

	private Aura() {
	}

	static double rnd(int i) {
		return RANDOM[i];
	}

	private static double fraction(double x) {
		return x - Math.floor(x);
	}

	private static double fade(double q) {
		return Math.sin(Math.PI * Math.min(1.0, Math.max(0.0, q)));
	}

	static int tip(Element element) {
		return NOCK[element.ordinal()] + ARROW_LENGTH;
	}

	static void emit(Element element, double t, double c, Sink out) {
		switch (element) {
			case ECLIPSE -> eclipse(t, c, out);
			case EARTH -> earth(t, c, out);
			case WATER -> water(t, c, out);
			case WIND -> wind(t, c, out);
			case FIRE -> fire(t, out);
		}
	}

	/** Motes that gather at the arrow tip of a fully drawn bow. */
	static void gather(Element element, double t, double scale, Sink out) {
		for (int i = 0; i < GATHERING; i++) {
			double q = fraction(t * 1.6 + i / 10.0);
			double a = i * 2.4 + t * 3.0;
			double r = 9.0 * (1.0 - q);
			out.add(tip(element), Math.cos(a) * r, Math.sin(a) * r, 1.5 * fade(q) * scale, TIP[element.ordinal()]);
		}
	}

	/** Two tilted moon orbits with fading tails, violet stars drifting in to the gem. */
	private static void eclipse(double t, double c, Sink out) {
		for (int k = 0; k < 2; k++) {
			int way = k == 1 ? -1 : 1;
			for (int i = 0; i < 16; i++) {
				double a = t * 1.5 * way + k * 2.4 - way * i * 0.11;
				double r = 17.0 - c * 4.0;
				out.add(1.0 + Math.cos(a) * r * 0.8, Math.sin(a) * r * 0.72 * -way, Math.sin(a) * r * 0.75, 2.1 * (1.0 - i / 17.0),
						i < 3 ? 0xFFFFFF : k == 1 ? 0xAB5EFA : 0x94F6FF);
			}
		}
		for (int i = 0; i < 18; i++) {
			double q = fraction(t * 0.28 + rnd(i));
			double a = rnd(i + 30) * TAU;
			double r = 20.0 * (1.0 - q);
			out.add(3.0 + Math.cos(a) * r, Math.sin(a) * r, (rnd(i + 60) - 0.5) * 16.0 * (1.0 - q), 1.2 * fade(q), i % 3 != 0 ? 0xE3C4FF : 0xFFD661);
		}
	}

	/** Stones circle the bow, green motes float up. */
	private static void earth(double t, double c, Sink out) {
		for (int i = 0; i < 7; i++) {
			double a = t * 0.7 + i * TAU / 7.0;
			double r = 15.0 - c * 5.0;
			out.add(3.0 + Math.cos(a) * r * 0.8, Math.sin(t * 1.3 + i * 2) * 3.0 + (i % 3 - 1) * 9, Math.sin(a) * r, 1.8 + rnd(i) * 1.6, EARTH_STONES[i % 4]);
		}
		for (int i = 0; i < 26; i++) {
			double q = fraction(t * 0.22 + rnd(i));
			out.add(-4.0 + rnd(i + 9) * 16.0 + Math.sin(t * 2.0 + i) * 1.2, -22.0 + q * 46.0, (rnd(i + 50) - 0.5) * 14.0, 1.3 * fade(q), EARTH_MOTES[i % 3]);
		}
	}

	/** A stream winds around the limbs, drops fall from the tips. */
	private static void water(double t, double c, Sink out) {
		for (int i = 0; i < 44; i++) {
			double q = fraction(i / 44.0 + t * 0.13);
			double y = -21.0 + q * 42.0;
			double a = q * TAU * 2.5;
			double r = 9.5 + Math.sin(q * Math.PI) * 3.0 - c * 2.0;
			out.add(5.0 - y / 21.0 * (y / 21.0) * 9.0 + Math.cos(a) * r, y, Math.sin(a) * r, 1.7 * Math.min(1.0, fade(q) * 2.0), WATER_STREAM[i % 4]);
		}
		for (int i = 0; i < 12; i++) {
			double q = fraction(t * 0.7 + rnd(i));
			boolean odd = i % 2 == 1;
			out.add((odd ? -5.0 : 9.0) + rnd(i + 5) * 5.0, (odd ? 19.0 : -13.0) - q * q * 16.0, (rnd(i + 20) - 0.5) * 5.0, 1.3 * (1.0 - q), 0xD6FBFF);
		}
	}

	/** Three quick gusts curl round the bow and stream forward. */
	private static void wind(double t, double c, Sink out) {
		for (int k = 0; k < 3; k++) {
			for (int i = 0; i < 20; i++) {
				double q = fraction(t * 0.45 + k / 3.0) * 1.35 - i * 0.013;
				if (q < 0.0 || q > 1.0) {
					continue;
				}
				double a = q * TAU * 1.5 + k * 2.1;
				double r = 13.0 + 6.0 * Math.sin(q * Math.PI) - c * 4.0;
				out.add(-20.0 + q * 46.0, Math.sin(a) * r * 1.15, Math.cos(a) * r, 2.0 * (1.0 - i / 21.0) * Math.min(1.0, fade(q) * 2.5), WIND_GUST[Math.min(3, i / 5)]);
			}
		}
		for (int i = 0; i < 6; i++) {
			double q = fraction(t * 0.2 + rnd(i));
			for (int j = 0; j < 3; j++) {
				out.add(-6.0 + rnd(i + 3) * 18.0 + Math.sin(t * 1.6 + i) * 4.0 + j, 22.0 - q * 44.0 + j * 0.5, (rnd(i + 8) - 0.5) * 18.0, 1.1 * fade(q),
						j != 0 ? 0xEEFAF5 : 0xF2D684);
			}
		}
	}

	/** Embers climb from the burning edge and cool from yellow to dark smoke. */
	private static void fire(double t, Sink out) {
		for (int i = 0; i < 56; i++) {
			double q = fraction(t * (0.4 + rnd(i + 4) * 0.35) + rnd(i));
			double y = -18.0 + rnd(i + 40) * 36.0;
			out.add(6.0 - y / 20.0 * (y / 20.0) * 10.0 + rnd(i + 70) * 8.0 - q * 9.0 + Math.sin(t * 4.0 + i) * q * 3.0, y + q * 20.0,
					(rnd(i + 90) - 0.5) * (8.0 + q * 14.0), 1.9 * (1.0 - q) + 0.35,
					q < 0.2 ? 0xFFFBE0 : q < 0.42 ? 0xFFD84A : q < 0.66 ? 0xFF9A22 : q < 0.85 ? 0xD8481A : 0x4A2A28);
		}
	}
}
