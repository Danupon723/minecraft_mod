package danupon.elementalwings.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import danupon.elementalwings.Element;
import java.util.Arrays;
import java.util.Random;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Vector3f;

/**
 * The two ribbons and the loose bits behind one player. Wing tip positions are recorded in the world and stay there;
 * each element then bends the recorded line in its own way as it gets older.
 */
final class Trail {
	static final double MAX_DISTANCE = 128;
	private static final float[] HALF_WIDTH = {0.05F, 0.12F, 0.24F};
	private static final float[] LAYER_ALPHA = {1, 0.8F, 0.55F};
	private static final float DISTANCE_FADE = 16;
	private static final int SAMPLES = 90;
	private static final int LIVE = SAMPLES; // The tip as it is this very frame.
	private static final int MAX_STEPS = 4;
	private static final int BITS = 160;
	private static final float BIT_LIFE = 1.8F;
	private static final float BITS_PER_SECOND = 40;
	private static final Random RANDOM = new Random();

	private enum Look {
		EARTH(1.15F, 2.1F, 1.35F, new int[] {0xEAFFCF, 0x6FDC5A, 0x8A5D2A}, 0x84735E, 0x645544, 0x9CF070, 0x48C04A),
		WATER(1, 2.1F, 1, new int[] {0xFFFFFF, 0x38CBDC, 0x1C62B0}, 0xC4FFF2, 0x92F7EA, 0x38CBDC, 0xFFFFFF),
		WIND(0.8F, 2.6F, 0.7F, new int[] {0xFFFFFF, 0xB4F9E0, 0x57CDBD}, 0xFFFFFF, 0xDCFFF2, 0x96F0D5),
		FIRE(1, 2.1F, 1, new int[] {0xFFF6B0, 0xFFB52E, 0xFF5A1A}, 0xFFFBD0, 0xFFD84A, 0xFF8420, 0xF0501E);

		private final float width;
		private final float life;
		private final float bitSize;
		private final int[] layers;
		private final int[] bits;

		Look(float width, float life, float bitSize, int[] layers, int... bits) {
			this.width = width;
			this.life = life;
			this.bitSize = bitSize;
			this.layers = layers;
			this.bits = bits;
		}
	}

	private Look look = Look.EARTH;
	private double now;
	private boolean live;
	private boolean emitted;

	// Recorded samples, a ring with the newest at `newest`. Slot LIVE is separate.
	private final double[][] tip = new double[2][(SAMPLES + 1) * 3];
	private final double[] born = new double[SAMPLES + 1];
	private final double[] flown = new double[SAMPLES + 1];
	private final float[] strength = new float[SAMPLES + 1];
	private final float[] side = new float[(SAMPLES + 1) * 3];
	private final float[] up = new float[(SAMPLES + 1) * 3];
	/** First sample of a new line: not joined to the older ones. */
	private final boolean[] first = new boolean[SAMPLES + 1];
	private int newest = -1;
	private int count;
	private double lastX;
	private double lastY;
	private double lastZ;

	// Loose bits, a ring too.
	private final double[] bitPos = new double[BITS * 3];
	private final double[] bitBorn = new double[BITS];
	private final double[] bitFlown = new double[BITS];
	private final float[] bitFrame = new float[BITS * 6];
	private final float[] bitRandom = new float[BITS * 7];
	private final byte[] bitSide = new byte[BITS];
	private int nextBit;
	private float bitsDue;

	// What is drawn this frame, relative to the camera.
	private static final int MAX_POINTS = (SAMPLES + 1) * MAX_STEPS + 1;
	private final int[] order = new int[SAMPLES + 1];
	private final float[][] point = new float[2][MAX_POINTS * 3];
	private final float[][] across = new float[2][MAX_POINTS * 3];
	private final float[] pointWidth = new float[MAX_POINTS];
	private final float[] pointAlpha = new float[MAX_POINTS];
	private final boolean[] joined = new boolean[MAX_POINTS];
	private int points;
	private static final float[] BEND = new float[3];
	private static final float[] CORNERS = new float[4 * 3];

	Trail() {
		Arrays.fill(this.bitBorn, Double.NEGATIVE_INFINITY);
		this.side[LIVE * 3] = 1;
		this.up[LIVE * 3 + 1] = 1;
	}

	private float life() {
		return this.look.life * TrailSettings.Size.LENGTH.factor();
	}

	/** Called every frame while gliding. Tips are relative to x, y, z; bitAmount goes from 0 to 1. */
	void emit(Element element, double now, float seconds, float speed, float bitAmount, double x, double y, double z, Vector3f[] tips) {
		Look look = Look.valueOf(element.name());
		if (look != this.look) {
			this.look = look;
			this.count = 0;
			this.live = false;
			Arrays.fill(this.bitBorn, Double.NEGATIVE_INFINITY);
		}
		double dx = x - this.lastX;
		double dy = y - this.lastY;
		double dz = z - this.lastZ;
		double moved = Math.sqrt(dx * dx + dy * dy + dz * dz);
		boolean start = !this.live || moved > 8 + 200 * seconds; // Took off, or was teleported.
		if (start) {
			moved = 0;
		}
		if (moved > 1.0E-4) {
			this.steer((float) (dx / moved), (float) (dy / moved), (float) (dz / moved));
		}
		this.lastX = x;
		this.lastY = y;
		this.lastZ = z;
		this.flown[LIVE] = start ? 0 : this.flown[LIVE] + moved;
		this.strength[LIVE] = Mth.clamp((speed - 8) / 8, 0, 1);

		if (!start) {
			this.bitsDue += 2 * BITS_PER_SECOND * seconds * this.strength[LIVE] * bitAmount;
			int bits = Math.min(BITS, (int) this.bitsDue);
			this.bitsDue -= bits;
			for (int i = 0; i < bits; i++) {
				this.addBit(now, seconds, x, y, z, tips);
			}
		}
		for (int s = 0; s < 2; s++) {
			this.tip[s][LIVE * 3] = x + tips[s].x;
			this.tip[s][LIVE * 3 + 1] = y + tips[s].y;
			this.tip[s][LIVE * 3 + 2] = z + tips[s].z;
		}
		this.born[LIVE] = now;
		if (start || this.count == 0 || now - this.born[this.newest] >= this.life() / (SAMPLES - 2)) {
			this.record(start || this.count == 0);
		}
		this.live = true;
		this.emitted = true;
	}

	/** Side and up as seen along the flight direction, for the waves and spirals. */
	private void steer(float x, float y, float z) {
		float flat = Mth.sqrt(x * x + z * z);
		int i = LIVE * 3;
		if (flat > 0.15F) {
			this.side[i] = -z / flat;
			this.side[i + 1] = 0;
			this.side[i + 2] = x / flat;
		}
		float sx = this.side[i];
		float sz = this.side[i + 2];
		// side x direction
		this.up[i] = -sz * y;
		this.up[i + 1] = sz * x - sx * z;
		this.up[i + 2] = sx * y;
	}

	private void record(boolean start) {
		this.newest = (this.newest + 1) % SAMPLES;
		this.count = Math.min(SAMPLES, this.count + 1);
		int to = this.newest;
		for (int s = 0; s < 2; s++) {
			System.arraycopy(this.tip[s], LIVE * 3, this.tip[s], to * 3, 3);
		}
		System.arraycopy(this.side, LIVE * 3, this.side, to * 3, 3);
		System.arraycopy(this.up, LIVE * 3, this.up, to * 3, 3);
		this.born[to] = this.born[LIVE];
		this.flown[to] = this.flown[LIVE];
		this.strength[to] = this.strength[LIVE];
		this.first[to] = start;
	}

	private void addBit(double now, float seconds, double x, double y, double z, Vector3f[] tips) {
		int i = this.nextBit;
		this.nextBit = (i + 1) % BITS;
		int s = i & 1;
		// Anywhere between the last frame and this one, so slow frames do not make clumps.
		float back = RANDOM.nextFloat();
		double[] old = this.tip[s];
		this.bitPos[i * 3] = Mth.lerp(back, x + tips[s].x, old[LIVE * 3]);
		this.bitPos[i * 3 + 1] = Mth.lerp(back, y + tips[s].y, old[LIVE * 3 + 1]);
		this.bitPos[i * 3 + 2] = Mth.lerp(back, z + tips[s].z, old[LIVE * 3 + 2]);
		this.bitBorn[i] = now - back * seconds;
		this.bitFlown[i] = this.flown[LIVE];
		this.bitSide[i] = (byte) s;
		System.arraycopy(this.side, LIVE * 3, this.bitFrame, i * 6, 3);
		System.arraycopy(this.up, LIVE * 3, this.bitFrame, i * 6 + 3, 3);
		for (int k = 0; k < 7; k++) {
			this.bitRandom[i * 7 + k] = RANDOM.nextFloat();
		}
	}

	/** After all emitting of this frame. */
	void advance(double now) {
		this.now = now;
		this.live = this.emitted;
		this.emitted = false;
	}

	/** How far the line has bent away from where the wing tip was. g is the age from 0 to 1. */
	private void bend(int wing, double flown, float g, float sx, float sy, float sz, float ux, float uy, float uz) {
		float sideways = 0;
		float upwards = 0;
		float sink = 0;
		switch (this.look) {
			case EARTH -> sink = -0.8F * g * g;
			case WATER -> {
				upwards = wave(flown, 6) * 0.35F * g;
				sideways = wave(flown + 2.25, 9) * 0.19F * g;
			}
			case WIND -> {
				float radius = 0.3F * Math.min(1, 3 * g);
				float turn = (wing == 0 ? 1 : -1) * wave(flown, 8);
				sideways = wave(flown + 2, 8) * radius;
				upwards = turn * radius;
			}
			case FIRE -> {
				float shake = 0.12F * Math.min(1, 3 * g);
				sink = 1.2F * g * g;
				upwards = wave(flown, 2.5) * shake;
				sideways = wave(flown + wing, 1.85) * shake;
			}
		}
		BEND[0] = sx * sideways + ux * upwards;
		BEND[1] = sy * sideways + uy * upwards + sink;
		BEND[2] = sz * sideways + uz * upwards;
	}

	private static float wave(double distance, double length) {
		return (float) Math.sin(distance / length * Math.PI * 2);
	}

	/** Works out this frame's ribbons. False if there is nothing left to draw. */
	boolean prepare(Vec3 camera) {
		this.points = 0;
		if (this.count == 0) {
			return false;
		}
		float life = this.life();
		int samples = 0;
		if (this.live) {
			this.order[samples++] = LIVE;
		}
		for (int i = 0; i < this.count && samples <= SAMPLES; i++) {
			int sample = Math.floorMod(this.newest - i, SAMPLES);
			if (this.live && i == 0 && this.born[sample] >= this.born[LIVE]) {
				// Recorded this very frame: the same point. Keep its "first" mark.
				this.order[0] = sample;
				continue;
			}
			this.order[samples++] = sample;
			if (this.now - this.born[sample] > life) {
				break;
			}
		}
		boolean bitsLeft = this.bitsNear(camera);
		int head = this.order[0];
		if (this.now - this.born[head] > life) {
			return bitsLeft;
		}
		// The limit goes for each piece: a long trail may still pass close by when its owner is far away.
		boolean near = false;
		double front = this.born[head];
		for (int i = 0; i < samples; i++) {
			int a = this.order[i];
			boolean end = i == samples - 1 || this.first[a];
			if (i > 0 && this.first[this.order[i - 1]]) {
				front = this.born[a]; // An older line from an earlier glide.
			}
			int b = end ? a : this.order[i + 1];
			double distance = distanceSquared(this.tip[0], a, camera);
			near |= distance < MAX_DISTANCE * MAX_DISTANCE;
			int steps = distance < 32 * 32 ? MAX_STEPS : distance < 64 * 64 ? 2 : 1;
			for (int step = 0; step < (end ? 1 : steps); step++) {
				this.addPoint(i, samples, a, b, step / (float) steps, front, life, camera);
			}
		}
		if (!near) {
			this.points = 0;
			return bitsLeft;
		}
		for (int s = 0; s < 2; s++) {
			this.faceCamera(this.point[s], this.across[s]);
		}
		return this.points > 1 || bitsLeft;
	}

	private static double distanceSquared(double[] positions, int i, Vec3 camera) {
		return camera.distanceToSqr(positions[i * 3], positions[i * 3 + 1], positions[i * 3 + 2]);
	}

	private boolean bitsNear(Vec3 camera) {
		for (int i = 0; i < BITS; i++) {
			if (this.now - this.bitBorn[i] < BIT_LIFE && distanceSquared(this.bitPos, i, camera) < MAX_DISTANCE * MAX_DISTANCE) {
				return true;
			}
		}
		return false;
	}

	private void addPoint(int i, int samples, int a, int b, float u, double front, float life, Vec3 camera) {
		int n = this.points;
		double time = Mth.lerp(u, this.born[a], this.born[b]);
		float g = (float) Mth.clamp((this.now - time) / life, 0, 1);
		float sinceFront = (float) Math.max(0, (front - time) / life);
		double distance = Mth.lerp(u, this.flown[a], this.flown[b]);
		float flicker = this.look == Look.FIRE ? 1 + 0.35F * wave(distance, 1.37) : 1;
		this.pointWidth[n] = Math.min(1, 0.25F + 7 * sinceFront) * (1 - 0.55F * g) * flicker;
		this.pointAlpha[n] = (float) Math.pow(1 - g, 1.4) * Math.min(1, 14 * sinceFront) * Mth.lerp(u, this.strength[a], this.strength[b]);
		this.joined[n] = n > 0 && !(u == 0 && this.first[this.order[i - 1]]);
		int a3 = a * 3;
		int b3 = b * 3;
		float sx = Mth.lerp(u, this.side[a3], this.side[b3]);
		float sy = Mth.lerp(u, this.side[a3 + 1], this.side[b3 + 1]);
		float sz = Mth.lerp(u, this.side[a3 + 2], this.side[b3 + 2]);
		float ux = Mth.lerp(u, this.up[a3], this.up[b3]);
		float uy = Mth.lerp(u, this.up[a3 + 1], this.up[b3 + 1]);
		float uz = Mth.lerp(u, this.up[a3 + 2], this.up[b3 + 2]);
		for (int s = 0; s < 2; s++) {
			this.bend(s, distance, g, sx, sy, sz, ux, uy, uz);
			float[] out = this.point[s];
			out[n * 3] = (float) (this.curve(s, 0, i, samples, a, b, u) - camera.x) + BEND[0];
			out[n * 3 + 1] = (float) (this.curve(s, 1, i, samples, a, b, u) - camera.y) + BEND[1];
			out[n * 3 + 2] = (float) (this.curve(s, 2, i, samples, a, b, u) - camera.z) + BEND[2];
		}
		float[] p = this.point[0];
		float away = Mth.sqrt(p[n * 3] * p[n * 3] + p[n * 3 + 1] * p[n * 3 + 1] + p[n * 3 + 2] * p[n * 3 + 2]);
		this.pointAlpha[n] *= Mth.clamp(((float) MAX_DISTANCE - away) / DISTANCE_FADE, 0, 1);
		this.points++;
	}

	/** Smooth line through the samples (cubic Hermite, uneven times allowed). */
	private double curve(int s, int axis, int i, int samples, int a, int b, float u) {
		double[] tip = this.tip[s];
		double pa = tip[a * 3 + axis];
		if (u == 0) {
			return pa;
		}
		double pb = tip[b * 3 + axis];
		int newer = i > 0 && !this.first[this.order[i - 1]] ? this.order[i - 1] : a;
		int older = i + 2 < samples && !this.first[b] ? this.order[i + 2] : b;
		double span = this.born[b] - this.born[a];
		double va = (pb - tip[newer * 3 + axis]) / (this.born[b] - this.born[newer]) * span;
		double vb = (tip[older * 3 + axis] - pa) / (this.born[older] - this.born[a]) * span;
		double u2 = u * u;
		double u3 = u2 * u;
		return (2 * u3 - 3 * u2 + 1) * pa + (u3 - 2 * u2 + u) * va + (3 * u2 - 2 * u3) * pb + (u3 - u2) * vb;
	}

	private void faceCamera(float[] p, float[] out) {
		for (int i = 0; i < this.points; i++) {
			int from = i > 0 && this.joined[i] ? i - 1 : i;
			int to = i + 1 < this.points && this.joined[i + 1] ? i + 1 : i;
			float tx = p[to * 3] - p[from * 3];
			float ty = p[to * 3 + 1] - p[from * 3 + 1];
			float tz = p[to * 3 + 2] - p[from * 3 + 2];
			float cx = -p[i * 3];
			float cy = -p[i * 3 + 1];
			float cz = -p[i * 3 + 2];
			float x = ty * cz - tz * cy;
			float y = tz * cx - tx * cz;
			float z = tx * cy - ty * cx;
			float length = Mth.sqrt(x * x + y * y + z * z);
			if (length < 1.0E-6F) {
				length = Float.POSITIVE_INFINITY; // Seen exactly end on.
			}
			out[i * 3] = x / length;
			out[i * 3 + 1] = y / length;
			out[i * 3 + 2] = z / length;
		}
	}

	/** Core and outer layers as quads, the middle layer as triangles, matching the render types. */
	void drawLayer(int layer, VertexConsumer buffer) {
		float width = HALF_WIDTH[layer] * this.look.width * TrailSettings.Size.WIDTH.factor();
		int color = this.look.layers[layer];
		for (int s = 0; s < 2; s++) {
			for (int i = 1; i < this.points; i++) {
				if (!this.joined[i] || this.pointAlpha[i] <= 0 && this.pointAlpha[i - 1] <= 0) {
					continue;
				}
				this.corner(0, s, i - 1, width);
				this.corner(1, s, i, width);
				this.corner(2, s, i, -width);
				this.corner(3, s, i - 1, -width);
				int before = this.color(i - 1, layer, color);
				int here = this.color(i, layer, color);
				if (layer == 1) {
					triangle(buffer, 0, before, 1, here, 2, here);
					triangle(buffer, 0, before, 2, here, 3, before);
				} else {
					full(buffer, CORNERS[0], CORNERS[1], CORNERS[2], before);
					full(buffer, CORNERS[3], CORNERS[4], CORNERS[5], here);
					full(buffer, CORNERS[6], CORNERS[7], CORNERS[8], here);
					full(buffer, CORNERS[9], CORNERS[10], CORNERS[11], before);
				}
			}
		}
	}

	private int color(int i, int layer, int color) {
		return FastColor.ARGB32.color((int) (this.pointAlpha[i] * LAYER_ALPHA[layer] * 255), color);
	}

	private void corner(int corner, int s, int i, float width) {
		float w = width * this.pointWidth[i];
		for (int axis = 0; axis < 3; axis++) {
			CORNERS[corner * 3 + axis] = this.point[s][i * 3 + axis] + this.across[s][i * 3 + axis] * w;
		}
	}

	/**
	 * The additive render type hides triangles seen from behind. Where a waving ribbon is seen nearly end on it folds over itself
	 * and some of them would be, so each one is turned towards the camera, which is at 0, 0, 0.
	 */
	private static void triangle(VertexConsumer buffer, int a, int colorA, int b, int colorB, int c, int colorC) {
		U.set(CORNERS[a * 3], CORNERS[a * 3 + 1], CORNERS[a * 3 + 2]);
		V.set(CORNERS[b * 3], CORNERS[b * 3 + 1], CORNERS[b * 3 + 2]);
		NORMAL.set(CORNERS[c * 3], CORNERS[c * 3 + 1], CORNERS[c * 3 + 2]);
		boolean behind = V.sub(U).cross(NORMAL.sub(U)).dot(U) > 0;
		plain(buffer, a, colorA);
		plain(buffer, behind ? c : b, behind ? colorC : colorB);
		plain(buffer, behind ? b : c, behind ? colorB : colorC);
	}

	private static void plain(VertexConsumer buffer, int corner, int argb) {
		buffer.addVertex(CORNERS[corner * 3], CORNERS[corner * 3 + 1], CORNERS[corner * 3 + 2]).setColor(argb);
	}

	private static void full(VertexConsumer buffer, float x, float y, float z, int argb) {
		// An upward normal gets full light from the entity shader.
		buffer.addVertex(x, y, z, argb, 0.5F, 0.5F, OverlayTexture.NO_OVERLAY, LightTexture.FULL_BRIGHT, 0, 1, 0);
	}

	private static final int[][] CUBE = {
			{1, 0, 0, 0, 1, 0, 0, 0, 1}, {-1, 0, 0, 0, 0, 1, 0, 1, 0},
			{0, 1, 0, 0, 0, 1, 1, 0, 0}, {0, -1, 0, 1, 0, 0, 0, 0, 1},
			{0, 0, 1, 1, 0, 0, 0, 1, 0}, {0, 0, -1, 0, 1, 0, 1, 0, 0}};
	private static final Matrix3f TURN = new Matrix3f();
	private static final Vector3f NORMAL = new Vector3f();
	private static final Vector3f U = new Vector3f();
	private static final Vector3f V = new Vector3f();

	void drawBits(Vec3 camera, VertexConsumer buffer) {
		float life = this.life();
		for (int i = 0; i < BITS; i++) {
			float age = (float) (this.now - this.bitBorn[i]);
			if (age < 0 || age >= BIT_LIFE || distanceSquared(this.bitPos, i, camera) >= MAX_DISTANCE * MAX_DISTANCE) {
				continue;
			}
			float g = age / BIT_LIFE;
			int f = i * 6;
			int r = i * 7;
			this.bend(this.bitSide[i], this.bitFlown[i], Math.min(1, age / life), this.bitFrame[f], this.bitFrame[f + 1], this.bitFrame[f + 2],
					this.bitFrame[f + 3], this.bitFrame[f + 4], this.bitFrame[f + 5]);
			float spread = 0.04F + 0.36F * g;
			float drop = switch (this.look) {
				case EARTH -> -1.5F * g * g;
				case WATER -> -1.2F * g * g;
				case WIND -> 0.09F * Mth.sin(g * 9 + i);
				case FIRE -> g * g;
			};
			float x = (float) (this.bitPos[i * 3] - camera.x) + BEND[0] + (this.bitRandom[r] * 2 - 1) * spread;
			float y = (float) (this.bitPos[i * 3 + 1] - camera.y) + BEND[1] + (this.bitRandom[r + 1] * 2 - 1) * spread + drop;
			float z = (float) (this.bitPos[i * 3 + 2] - camera.z) + BEND[2] + (this.bitRandom[r + 2] * 2 - 1) * spread;
			float half = (0.04F + 0.06F * this.bitRandom[r + 3]) * (1 - g) * this.look.bitSize / 2;
			int color = 0xFF000000 | this.look.bits[(int) (this.bitRandom[r + 4] * this.look.bits.length)];
			TURN.rotationXYZ(g * 6 * this.bitRandom[r + 5], g * 5, g * 4 * this.bitRandom[r + 6]);
			for (int[] face : CUBE) {
				TURN.transform(NORMAL.set(face[0], face[1], face[2])).mul(half);
				// Nothing writes depth here, so faces turned away must not be drawn at all.
				if (NORMAL.x * (x + NORMAL.x) + NORMAL.y * (y + NORMAL.y) + NORMAL.z * (z + NORMAL.z) >= 0) {
					continue;
				}
				TURN.transform(U.set(face[3], face[4], face[5])).mul(half);
				TURN.transform(V.set(face[6], face[7], face[8])).mul(half);
				full(buffer, x + NORMAL.x - U.x - V.x, y + NORMAL.y - U.y - V.y, z + NORMAL.z - U.z - V.z, color);
				full(buffer, x + NORMAL.x + U.x - V.x, y + NORMAL.y + U.y - V.y, z + NORMAL.z + U.z - V.z, color);
				full(buffer, x + NORMAL.x + U.x + V.x, y + NORMAL.y + U.y + V.y, z + NORMAL.z + U.z + V.z, color);
				full(buffer, x + NORMAL.x - U.x + V.x, y + NORMAL.y - U.y + V.y, z + NORMAL.z - U.z + V.z, color);
			}
		}
	}
}
