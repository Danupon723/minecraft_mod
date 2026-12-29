package danupon.elementalbows.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import danupon.elementalbows.Element;
import danupon.elementalbows.SkillZone;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import org.joml.Matrix4f;

/** Falling arrows, the meteor with its warning circle, and the whirlpool. */
class SkillZoneRenderer extends EntityRenderer<SkillZone> {
	private static final int ARROWS_PER_WAVE = 9;
	private static final float FALL_TICKS = 8.0F;
	private static final float FALL_HEIGHT = 12.0F;
	private static final float STAY_TICKS = 6.0F;
	private static final float METEOR_SCALE = 2.2F;
	private static final int[] STREAM = {0xD6FBFF, 0x92F0F7, 0x4CCBEA, 0x2A9BE0};
	private static final int[] EMBER = {0xFFFBE0, 0xFFD84A, 0xFF9A22, 0xD8481A};

	SkillZoneRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public void render(SkillZone zone, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
		float age = Math.max(0.0F, zone.age(partialTick));
		switch (zone.element()) {
			case EARTH -> meteor(age, zone.height(), poseStack, buffers);
			case WATER -> whirlpool(age, poseStack, buffers);
			default -> rain(age, zone.height(), zone.getId(), poseStack, buffers);
		}
		super.render(zone, yaw, partialTick, poseStack, buffers, light);
	}

	/** A circle of cubes on the ground. Sizes are in blocks. */
	private static void ring(Matrix4f pose, VertexConsumer buffer, float radius, int count, float size, float turn, int color) {
		for (int i = 0; i < count; i++) {
			double angle = turn + i * Math.PI * 2.0 / count;
			Cubes.add(pose, buffer, (float) Math.cos(angle) * radius, 0.03F, (float) Math.sin(angle) * radius, size, color, 0.0F);
		}
	}

	/** How high above the ground an arrow is that lands at a given tick. Negative when it is not to be seen. */
	static float fallHeight(float age, float landing, float height) {
		float before = landing - age;
		if (before > FALL_TICKS || before < -STAY_TICKS) {
			return -1.0F;
		}
		return before <= 0.0F ? 0.0F : height * before / FALL_TICKS;
	}

	private static void rain(float age, float roof, int seed, PoseStack poseStack, MultiBufferSource buffers) {
		float end = SkillZone.duration(Element.ECLIPSE);
		float height = Math.min(FALL_HEIGHT, roof);
		for (int wave = 1; wave <= SkillZone.RAIN_WAVES; wave++) {
			for (int i = 0; i < ARROWS_PER_WAVE; i++) {
				int k = (seed * 31 + wave * ARROWS_PER_WAVE + i) & 63;
				float y = fallHeight(age, wave * SkillZone.RAIN_INTERVAL - (float) Aura.rnd(k + 7) * 3.0F, height);
				if (y < 0.0F) {
					continue;
				}
				double angle = Aura.rnd(k) * Math.PI * 2.0;
				double distance = Math.sqrt((i + Aura.rnd(k + 64)) / ARROWS_PER_WAVE) * SkillZone.radius(Element.ECLIPSE);
				poseStack.pushPose();
				// The head, 17 pixels before the centre, ends a little under the ground.
				poseStack.translate(Math.cos(angle) * distance, y + 17.0F / 16.0F * ArrowRenderers.ARROW_SCALE - 0.2F, Math.sin(angle) * distance);
				poseStack.mulPose(Axis.ZP.rotationDegrees(-90.0F));
				poseStack.scale(ArrowRenderers.ARROW_SCALE, ArrowRenderers.ARROW_SCALE, ArrowRenderers.ARROW_SCALE);
				BowModels.render(BowModels.arrow(Element.ECLIPSE), poseStack, buffers, LightTexture.FULL_BRIGHT);
				poseStack.popPose();
			}
		}
		if (age < end) {
			VertexConsumer buffer = buffers.getBuffer(Cubes.LAYER);
			ring(poseStack.last().pose(), buffer, SkillZone.radius(Element.ECLIPSE), 36, 0.12F, age * 0.04F, 0xAB5EFA);
			ring(poseStack.last().pose(), buffer, SkillZone.radius(Element.ECLIPSE) * 0.92F, 18, 0.09F, -age * 0.05F, 0x94F6FF);
		}
	}

	private static void meteor(float age, float roof, PoseStack poseStack, MultiBufferSource buffers) {
		float t = age / SkillZone.METEOR_DELAY;
		if (t >= 1.0F) {
			return;
		}
		float radius = SkillZone.radius(Element.EARTH);
		// Slow at first, so there is time to look up.
		float y = Math.max(0.0F, roof - 1.0F) * (1.0F - t * t);
		poseStack.pushPose();
		poseStack.translate(0.0F, y + 0.6F, 0.0F);
		poseStack.mulPose(Axis.YP.rotationDegrees(age * 9.0F));
		poseStack.scale(METEOR_SCALE, METEOR_SCALE, METEOR_SCALE);
		BowModels.render(BowModels.METEOR, poseStack, buffers, LightTexture.FULL_BRIGHT);
		poseStack.popPose();

		VertexConsumer buffer = buffers.getBuffer(Cubes.LAYER);
		Matrix4f pose = poseStack.last().pose();
		ring(pose, buffer, radius, 32, 0.15F, 0.0F, (int) (age / 3.0F) % 2 == 0 ? 0xFFD84A : 0xFF5A22);
		// Closes in on the middle until the meteor lands.
		ring(pose, buffer, radius * (1.0F - t), 24, 0.1F, age * 0.1F, 0x9CF070);
		for (int i = 0; i < 18; i++) {
			float q = (float) Aura.rnd(i) * 0.5F + (age * 0.11F + i / 18.0F) % 1.0F * 0.5F;
			float above = y + 1.4F + q * 4.0F;
			if (above < roof) {
				Cubes.add(pose, buffer, ((float) Aura.rnd(i + 20) - 0.5F) * 2.0F * (1.0F - q * 0.5F), above, ((float) Aura.rnd(i + 40) - 0.5F) * 2.0F * (1.0F - q * 0.5F),
						0.35F * (1.0F - q), EMBER[Math.min(3, (int) (q * 4.0F))], 0.0F);
			}
		}
	}

	private static void whirlpool(float age, PoseStack poseStack, MultiBufferSource buffers) {
		float radius = SkillZone.radius(Element.WATER);
		float open = Math.min(1.0F, Math.min(age / 6.0F, (SkillZone.WHIRL_TICKS + 6.0F - age) / 6.0F));
		if (open <= 0.0F) {
			return;
		}
		VertexConsumer buffer = buffers.getBuffer(Cubes.LAYER);
		Matrix4f pose = poseStack.last().pose();
		for (int arm = 0; arm < 5; arm++) {
			for (int i = 0; i < 22; i++) {
				float q = (i + 0.5F) / 22.0F;
				double angle = arm * Math.PI * 2.0 / 5.0 + q * 3.2 - age * 0.28;
				float distance = (0.3F + q * (radius - 0.3F)) * open;
				// A funnel: high at the rim, flat in the middle.
				float y = 0.05F + q * q * 0.7F * open;
				Cubes.add(pose, buffer, (float) Math.cos(angle) * distance, y, (float) Math.sin(angle) * distance, (0.14F + 0.16F * q) * open, STREAM[(i + arm) % 4], 0.0F);
			}
		}
		for (int i = 0; i < 24; i++) {
			// Foam that is sucked in.
			float q = 1.0F - ((float) Aura.rnd(i) + age * 0.03F) % 1.0F;
			double angle = Aura.rnd(i + 30) * Math.PI * 2.0 - age * 0.2 - (1.0F - q) * 4.0;
			float distance = q * radius * open;
			Cubes.add(pose, buffer, (float) Math.cos(angle) * distance, 0.25F + q * 0.8F, (float) Math.sin(angle) * distance, 0.1F, 0xFFFFFF, 0.0F);
		}
	}

	@Override
	public ResourceLocation getTextureLocation(SkillZone zone) {
		return InventoryMenu.BLOCK_ATLAS;
	}
}
