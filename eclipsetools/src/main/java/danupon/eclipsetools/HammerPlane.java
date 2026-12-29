package danupon.eclipsetools;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** The 3x3 the hammer breaks. The client uses the same rules for its outline. */
public final class HammerPlane {
	private HammerPlane() {
	}

	/** The side the player looks at. The block may be gone already, so this asks its shape and not the world. */
	static Direction face(Player player, BlockPos pos, BlockState state, Direction attacked) {
		Vec3 eye = player.getEyePosition();
		Vec3 view = player.getViewVector(1);
		BlockHitResult hit = state.getShape(player.level(), pos, CollisionContext.of(player))
				.clip(eye, eye.add(view.scale(player.blockInteractionRange() + 2)), pos);
		if (hit != null) {
			return hit.getDirection();
		}
		return attacked != null ? attacked : Direction.getNearest(view.x, view.y, view.z).getOpposite();
	}

	/** The blocks around the centre that break along with it. */
	public static List<BlockPos> extras(BlockGetter level, BlockPos centre, BlockState centreState, Direction face, ItemStack hammer) {
		List<BlockPos> extras = new ArrayList<>(8);
		if (!hammer.isCorrectToolForDrops(centreState)) {
			return extras;
		}
		float limit = Math.max(Balance.HAMMER_HARDNESS, centreState.getDestroySpeed(level, centre));
		Direction.Axis axis = face.getAxis();
		for (int a = -1; a <= 1; a++) {
			for (int b = -1; b <= 1; b++) {
				if (a == 0 && b == 0) {
					continue;
				}
				BlockPos pos = switch (axis) {
					case X -> centre.offset(0, a, b);
					case Y -> centre.offset(a, 0, b);
					case Z -> centre.offset(a, b, 0);
				};
				BlockState state = level.getBlockState(pos);
				float hardness = state.getDestroySpeed(level, pos);
				if (hammer.isCorrectToolForDrops(state) && hardness >= 0 && hardness <= limit && !state.hasBlockEntity()) {
					extras.add(pos);
				}
			}
		}
		return extras;
	}
}
