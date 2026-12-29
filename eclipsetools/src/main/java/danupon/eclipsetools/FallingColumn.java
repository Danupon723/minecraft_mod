package danupon.eclipsetools;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Sand, gravel and the like stacked on top of the block that was dug. They start to fall two ticks later. */
final class FallingColumn {
	private FallingColumn() {
	}

	static List<BlockPos> above(Level level, BlockPos origin, BlockState dug, ItemStack shovel) {
		List<BlockPos> column = new ArrayList<>();
		if (dug.getBlock() instanceof FallingBlock && shovel.isCorrectToolForDrops(dug)) {
			for (BlockPos pos = origin.above(); column.size() < Balance.MAX_COLUMN - 1 && level.getBlockState(pos).is(dug.getBlock()); pos = pos.above()) {
				column.add(pos);
			}
		}
		return column;
	}
}
