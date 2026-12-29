package danupon.eclipsetools;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Finds the rest of a tree after one of its logs was broken. */
final class TreeFinder {
	private static final List<TagKey<Block>> FAMILIES = List.of(BlockTags.OAK_LOGS, BlockTags.SPRUCE_LOGS, BlockTags.BIRCH_LOGS,
			BlockTags.JUNGLE_LOGS, BlockTags.ACACIA_LOGS, BlockTags.DARK_OAK_LOGS, BlockTags.CHERRY_LOGS, BlockTags.MANGROVE_LOGS,
			BlockTags.CRIMSON_STEMS, BlockTags.WARPED_STEMS);

	private TreeFinder() {
	}

	/** Nearest first, without the broken log itself. Empty if no naturally grown leaves touch the logs. */
	static List<BlockPos> logsAbove(Level level, BlockPos origin, BlockState broken) {
		if (!broken.is(BlockTags.LOGS)) {
			return List.of();
		}
		TagKey<Block> family = FAMILIES.stream().filter(broken::is).findFirst().orElse(null);
		List<BlockPos> logs = new ArrayList<>();
		Set<BlockPos> seen = new HashSet<>(Set.of(origin));
		PriorityQueue<BlockPos> open = new PriorityQueue<>(Comparator.comparingDouble((BlockPos pos) -> pos.distSqr(origin)).thenComparing(Comparator.naturalOrder()));
		boolean leaves = false;
		BlockPos log = origin;
		// Logs beyond the limit are still searched for leaves: the crown of a giant tree is far from its foot.
		for (int scanned = 0; log != null && scanned < Balance.MAX_LOG_SCAN; scanned++, log = open.poll()) {
			if (log != origin && logs.size() < Balance.MAX_LOGS - 1) {
				logs.add(log);
			}
			leaves = leaves || touchesGrownLeaves(level, log);
			if (leaves && logs.size() == Balance.MAX_LOGS - 1) {
				break;
			}
			for (BlockPos near : BlockPos.betweenClosed(log.offset(-1, -1, -1), log.offset(1, 1, 1))) {
				if (near.getY() < origin.getY() || seen.contains(near) || !level.isLoaded(near)) {
					continue;
				}
				BlockPos next = near.immutable();
				seen.add(next);
				BlockState state = level.getBlockState(next);
				if (family != null ? state.is(family) : state.is(broken.getBlock())) {
					open.add(next);
				}
			}
		}
		return leaves ? logs : List.of();
	}

	private static boolean touchesGrownLeaves(Level level, BlockPos log) {
		for (Direction side : Direction.values()) {
			BlockPos pos = log.relative(side);
			if (level.isLoaded(pos)) {
				BlockState state = level.getBlockState(pos);
				if (state.is(BlockTags.LEAVES) && state.hasProperty(BlockStateProperties.PERSISTENT) && !state.getValue(BlockStateProperties.PERSISTENT)) {
					return true;
				}
			}
		}
		return false;
	}
}
