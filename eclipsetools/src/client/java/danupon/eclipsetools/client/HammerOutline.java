package danupon.eclipsetools.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import danupon.eclipsetools.HammerPlane;
import danupon.eclipsetools.ModItems;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Shows which blocks the hammer takes along, next to the vanilla outline of the block aimed at. */
final class HammerOutline {
	private HammerOutline() {
	}

	/** Always returns true: the vanilla outline stays. */
	static boolean render(WorldRenderContext context, WorldRenderContext.BlockOutlineContext outline) {
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		ClientLevel level = context.world();
		if (player == null || context.consumers() == null || context.matrixStack() == null || outline.entity() != player || player.isShiftKeyDown()
				|| !(client.hitResult instanceof BlockHitResult hit) || !hit.getBlockPos().equals(outline.blockPos())
				|| client.gameMode == null || client.gameMode.getPlayerMode() == GameType.ADVENTURE || client.gameMode.getPlayerMode() == GameType.SPECTATOR) {
			return true;
		}
		ItemStack hammer = player.getMainHandItem();
		if (!hammer.is(ModItems.HAMMER)) {
			return true;
		}
		Vec3 camera = context.camera().getPosition();
		VertexConsumer lines = context.consumers().getBuffer(RenderType.lines());
		for (BlockPos pos : HammerPlane.extras(level, outline.blockPos(), outline.blockState(), hit.getDirection(), hammer)) {
			VoxelShape shape = level.getBlockState(pos).getShape(level, pos);
			if (!shape.isEmpty()) {
				LevelRenderer.renderLineBox(context.matrixStack(), lines,
						shape.bounds().move(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z), 0.55F, 0.4F, 1, 0.55F);
			}
		}
		return true;
	}
}
