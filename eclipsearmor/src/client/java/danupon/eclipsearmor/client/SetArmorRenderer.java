package danupon.eclipsearmor.client;

import com.mojang.blaze3d.vertex.PoseStack;
import danupon.eclipsearmor.EclipseArmor;
import danupon.eclipsearmor.Element;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Draws the pieces of one set on the wearer's own pose. */
final class SetArmorRenderer implements ArmorRenderer {
	private static final int MAX_BACK_WINGS = 16;
	private final HumanoidModel<LivingEntity> model;
	private final Map<EquipmentSlot, List<ModelPart>> pieces;
	private final List<ModelPart> backWings;
	private final RenderType base;
	private final RenderType glow;

	SetArmorRenderer(Element element) {
		ModelPart root = ArmorGeometry.load(element);
		this.model = new HumanoidModel<>(root, RenderType::armorCutoutNoCull);
		this.pieces = Map.of(
				EquipmentSlot.HEAD, List.of(root.getChild("head").getChild("helmet")),
				EquipmentSlot.CHEST, List.of(root.getChild("body").getChild("chest_body"),
						root.getChild("right_arm").getChild("chest_right_arm"), root.getChild("left_arm").getChild("chest_left_arm")),
				EquipmentSlot.LEGS, List.of(root.getChild("body").getChild("leggings_waist"),
						root.getChild("right_leg").getChild("leggings_right_leg"), root.getChild("left_leg").getChild("leggings_left_leg")),
				EquipmentSlot.FEET, List.of(root.getChild("right_leg").getChild("boots_right_leg"), root.getChild("left_leg").getChild("boots_left_leg")));
		ModelPart chest = root.getChild("body").getChild("chest_body");
		this.backWings = IntStream.range(0, MAX_BACK_WINGS).boxed()
				.flatMap(i -> Stream.of("wing_right_" + i, "wing_left_" + i)).filter(chest::hasChild).map(chest::getChild).toList();
		this.base = RenderType.armorCutoutNoCull(texture(element.id + "_armor"));
		this.glow = GlowLayer.create(texture(element.id + "_armor_glow"));
	}

	private static ResourceLocation texture(String name) {
		return EclipseArmor.id("textures/entity/armor/" + name + ".png");
	}

	@Override
	public void render(PoseStack poseStack, MultiBufferSource buffers, ItemStack stack, LivingEntity entity, EquipmentSlot slot, int light, HumanoidModel<LivingEntity> wearer) {
		if (ClientState.isInShadow(entity)) {
			return;
		}
		// Bone poses, baby scaling and riding all come from the wearer.
		wearer.copyPropertiesTo(this.model);
		this.model.setAllVisible(true);
		this.pieces.forEach((pieceSlot, parts) -> parts.forEach(part -> part.visible = pieceSlot == slot));
		// Set on every draw, because all wearers share this model.
		boolean showBackWings = slot != EquipmentSlot.CHEST || !WingsCompat.isWearingWings(entity);
		this.backWings.forEach(part -> part.visible = showBackWings);
		this.model.renderToBuffer(poseStack, ItemRenderer.getArmorFoilBuffer(buffers, this.base, stack.hasFoil()), light, OverlayTexture.NO_OVERLAY);
		this.model.renderToBuffer(poseStack, buffers.getBuffer(this.glow), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
	}
}
