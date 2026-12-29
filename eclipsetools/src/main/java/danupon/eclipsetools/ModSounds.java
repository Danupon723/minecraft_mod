package danupon.eclipsetools;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

public final class ModSounds {
	public static final SoundEvent ORE_SIGHT = register("ore_sight");
	public static final SoundEvent TREE_FELL = register("tree_fell");
	public static final SoundEvent SCOOP = register("scoop");
	public static final SoundEvent TILL = register("till");
	public static final SoundEvent HARVEST = register("harvest");
	public static final SoundEvent HAMMER_SMASH = register("hammer_smash");
	public static final SoundEvent CRYSTAL_HIT = register("crystal_hit");

	/** Mining sounds can come every tick, these keep them apart. */
	private static final Map<ServerPlayer, Long> LAST_SMASH = new WeakHashMap<>();
	private static final Map<ServerPlayer, Long> LAST_CRYSTAL = new WeakHashMap<>();

	private ModSounds() {
	}

	private static SoundEvent register(String name) {
		return Registry.register(BuiltInRegistries.SOUND_EVENT, EclipseTools.id(name), SoundEvent.createVariableRangeEvent(EclipseTools.id(name)));
	}

	/** Heard by everyone near the block, the player included. */
	public static void play(Level level, BlockPos pos, SoundEvent sound, float volume) {
		level.playSound(null, pos, sound, SoundSource.PLAYERS, volume, 0.95F + level.getRandom().nextFloat() * 0.1F);
	}

	static void smash(ServerPlayer player, BlockPos pos) {
		if (ready(LAST_SMASH, player, Balance.HAMMER_SOUND_GAP)) {
			play(player.level(), pos, HAMMER_SMASH, 0.8F);
		}
	}

	static void crystal(ServerPlayer player, BlockPos pos) {
		if (ready(LAST_CRYSTAL, player, Balance.CRYSTAL_SOUND_GAP)) {
			play(player.level(), pos, CRYSTAL_HIT, 0.35F);
		}
	}

	private static boolean ready(Map<ServerPlayer, Long> last, ServerPlayer player, int gap) {
		long now = player.server.getTickCount();
		Long before = last.get(player);
		if (before != null && now - before < gap) {
			return false;
		}
		last.put(player, now);
		return true;
	}

	static void init() {
	}
}
