package danupon.elementalbows.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import danupon.elementalbows.Element;
import danupon.elementalbows.ElementalBowItem;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

/** The glow around a bow in someone's hand. Drawn right after the bow, in the bow's own space, so it stays glued to it. */
public final class HeldEffect {
	private static final double MAX_DISTANCE = 48.0;
	private static final double SMALLEST = 0.08;
	/** First person: nothing nearer to the view axis than this, as the tangent of the angle. Half the screen's height is 0.7. */
	private static final float CLEAR_VIEW = 0.2F;
	private static final long FORGET_NANOS = 10_000_000_000L;

	/** The effect's own clock per hand. It only ever runs forward, faster while drawing, so nothing jumps. */
	static final class Clock {
		private double time;
		private long last;

		double advance(long now, double charge, boolean paused) {
			double seconds = this.last == 0L ? 0.0 : Math.clamp((now - this.last) / 1.0E9, 0.0, 0.05);
			this.last = now;
			if (!paused) {
				this.time += seconds * (1.0 + 1.4 * charge);
			}
			return this.time;
		}
	}

	private static final Int2ObjectMap<Clock> CLOCKS = new Int2ObjectOpenHashMap<>();
	private static final Drawer DRAWER = new Drawer();

	private HeldEffect() {
	}

	static void clear() {
		CLOCKS.clear();
	}

	static void forgetOld() {
		if (!CLOCKS.isEmpty()) {
			long now = System.nanoTime();
			CLOCKS.values().removeIf(clock -> now - clock.last > FORGET_NANOS);
		}
	}

	/** Model stage 0 to 3, by the same limits as the overrides in the item models. */
	static int stage(Element element, int useTicks) {
		float pull = (float) useTicks / element.drawTicks;
		return pull >= 0.9F ? 3 : pull >= 0.65F ? 2 : 1;
	}

	public static void render(LivingEntity entity, ItemStack stack, ItemDisplayContext context, boolean left, PoseStack poseStack, MultiBufferSource buffers) {
		Element element = ElementalBowItem.elementOf(stack);
		boolean firstPerson = context.firstPerson();
		if (element == null || BowSettings.heldEffect() <= 0 || !firstPerson
				&& context != ItemDisplayContext.THIRD_PERSON_LEFT_HAND && context != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		boolean own = entity == client.player;
		if (firstPerson && !BowSettings.is(BowSettings.Toggle.FIRST_PERSON) || !own && !BowSettings.is(BowSettings.Toggle.OTHERS)
				|| client.gameRenderer.getMainCamera().getPosition().distanceToSqr(entity.position()) > MAX_DISTANCE * MAX_DISTANCE
				|| ArmorCompat.isCloaked(entity)) {
			return;
		}

		int useTicks = drawingWith(entity, stack, left) ? entity.getTicksUsingItem() : -1;
		int stage = useTicks < 0 ? 0 : stage(element, useTicks);
		double charge = Aura.CHARGE[stage];
		double time = CLOCKS.computeIfAbsent(entity.getId() * 2 + (left ? 1 : 0), id -> new Clock()).advance(System.nanoTime(), charge, client.isPaused());

		// The very model that was just drawn, so a resource pack with its own hand position moves the effect too.
		BakedModel model = client.getItemRenderer().getModel(stack, entity.level(), entity, entity.getId() + context.ordinal());
		poseStack.pushPose();
		model.getTransforms().getTransform(context).apply(left, poseStack);
		poseStack.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
		DRAWER.begin(poseStack.last().pose(), buffers.getBuffer(Cubes.LAYER), firstPerson ? RenderSystem.getModelViewMatrix() : null, element == Element.EARTH);
		Aura.emit(element, time, charge, DRAWER);
		if (stage == Aura.FULL_STAGE) {
			boolean armed = own && useTicks >= element.drawTicks && entity.isShiftKeyDown() && ClientCooldowns.isReady(element);
			Aura.gather(element, time, armed ? 2.0 : 1.0, DRAWER);
		}
		DRAWER.end();
		poseStack.popPose();
	}

	/** Compared by hand and item: some mods pass a copy of the stack. */
	private static boolean drawingWith(LivingEntity entity, ItemStack stack, boolean left) {
		if (!entity.isUsingItem() || !entity.getUseItem().is(stack.getItem())) {
			return false;
		}
		HumanoidArm arm = entity.getUsedItemHand() == InteractionHand.MAIN_HAND ? entity.getMainArm() : entity.getMainArm().getOpposite();
		return left == (arm == HumanoidArm.LEFT);
	}

	/** Receives the motes of one bow. Reused, so a frame makes no garbage. */
	static final class Drawer implements Aura.Sink {
		private final Matrix4f toView = new Matrix4f();
		private Matrix4f pose;
		private VertexConsumer buffer;
		private boolean firstPerson;
		private boolean turning;
		private int index;

		void begin(Matrix4f pose, VertexConsumer buffer, Matrix4f view, boolean turning) {
			this.pose = pose;
			this.buffer = buffer;
			this.firstPerson = view != null;
			this.turning = turning;
			this.index = 0;
			if (view != null) {
				view.mul(pose, this.toView);
			}
		}

		void end() {
			this.pose = null;
			this.buffer = null;
		}

		@Override
		public void add(double x, double y, double z, double size, int color) {
			int i = this.index++;
			if (size <= SMALLEST || this.firstPerson && (i % 2 != 0 || this.blocksView((float) x, (float) y, (float) z)) || !chosen(i, BowSettings.heldEffect())) {
				return;
			}
			Cubes.add(this.pose, this.buffer, (float) x, (float) y, (float) z, (float) size, color, this.turning ? i : 0.0F);
		}

		/** A lower setting leaves out motes, spread evenly and always the same ones, so nothing flickers. */
		static boolean chosen(int i, int percent) {
			// 37 has no factor in common with 100, so every value from 0 to 99 comes up once in 100 motes. Halved for first person.
			return (i / 2 * 37 + i % 2 * 50) % 100 < percent;
		}

		private boolean blocksView(float x, float y, float z) {
			Matrix4f m = this.toView;
			float vx = m.m00() * x + m.m10() * y + m.m20() * z + m.m30();
			float vy = m.m01() * x + m.m11() * y + m.m21() * z + m.m31();
			float depth = -(m.m02() * x + m.m12() * y + m.m22() * z + m.m32());
			return depth < 0.1F || vx * vx + vy * vy < CLEAR_VIEW * CLEAR_VIEW * depth * depth;
		}
	}
}
