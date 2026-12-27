package danupon.elementalwings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import danupon.elementalwings.WingItem;
import danupon.elementalwings.WingSlot;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemStack;

/** Draws the worn wings on the player's body bone. */
final class WingLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	WingLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	@Override
	public void render(PoseStack poseStack, MultiBufferSource buffers, int light, AbstractClientPlayer player,
			float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
		ItemStack stack = WingSlot.get(player);
		if (!(stack.getItem() instanceof WingItem item) || ArmorCompat.isCloaked(player)) {
			return;
		}
		WingModel model = WingModel.get(item.element);
		model.body.copyFrom(this.getParentModel().body);
		model.pose(Wearers.get(player).angles);
		model.body.render(poseStack, ItemRenderer.getArmorFoilBuffer(buffers, model.base, stack.hasFoil()), light, OverlayTexture.NO_OVERLAY);
		model.body.render(poseStack, GlowConsumer.INSTANCE.to(buffers.getBuffer(model.glow)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
	}
}
