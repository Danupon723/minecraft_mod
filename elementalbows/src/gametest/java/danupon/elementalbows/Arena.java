package danupon.elementalbows;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A stone strip in the sky, far from every other test, with a shooter at (0, 0, 0) who looks along +z. */
final class Arena {
	static final float HEALTH = 1000.0F;
	private static final List<Arena> OPEN = new ArrayList<>();
	private static int next;

	final GameTestHelper helper;
	final ServerLevel level;
	final BlockPos base;
	final ServerPlayer player;
	private final List<ServerPlayer> players = new ArrayList<>();

	Arena(GameTestHelper helper) {
		this.helper = helper;
		this.level = helper.getLevel();
		this.base = new BlockPos(4008 + 160 * next++, 100, 4008);
		chunks(true);
		OPEN.add(this);
		// The test world is kept between runs, with the walls that another test built here.
		this.entities(Entity.class).forEach(Entity::discard);
		for (BlockPos pos : BlockPos.betweenClosed(this.base.offset(-9, 0, -9), this.base.offset(9, 32, 50))) {
			this.level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
		}
		for (BlockPos pos : BlockPos.betweenClosed(this.base.offset(-9, -1, -9), this.base.offset(9, -1, 50))) {
			this.level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
		}
		this.player = this.join(new GameProfile(UUID.randomUUID(), "bow" + next), 0.5, 0.5);
	}

	private void chunks(boolean forced) {
		for (int x = -1; x <= 1; x++) {
			for (int z = -1; z <= 4; z++) {
				this.level.setChunkForced((this.base.getX() >> 4) + x, (this.base.getZ() >> 4) + z, forced);
				if (forced) {
					this.level.getChunk((this.base.getX() >> 4) + x, (this.base.getZ() >> 4) + z);
				}
			}
		}
	}

	/** Starts once entities in every arena are ticking, which takes longer on a busy machine. */
	static GameTestSequence settled(GameTestHelper helper) {
		return helper.startSequence().thenWaitUntil(() -> {
			for (Arena arena : OPEN) {
				if (arena.helper != helper) {
					continue;
				}
				for (int z = -16; z <= 64; z += 16) {
					if (!arena.level.isPositionEntityTicking(arena.base.offset(0, 0, z))) {
						// The test server runs its ticks as fast as it can, but chunks load in real time.
						LockSupport.parkNanos(20_000_000L);
						helper.fail("waiting for chunks");
					}
				}
			}
		}).thenIdle(10);
	}

	Vec3 at(double x, double y, double z) {
		return Vec3.atLowerCornerOf(this.base).add(x, y, z);
	}

	ServerPlayer join(GameProfile profile, double x, double z) {
		MinecraftServer server = this.level.getServer();
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
		ServerPlayer joined = new ServerPlayer(server, this.level, profile, cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		server.getPlayerList().placeNewPlayer(connection, joined, cookie);
		joined.setGameMode(GameType.SURVIVAL);
		Vec3 pos = this.at(x, 0, z);
		joined.teleportTo(this.level, pos.x, pos.y, pos.z, 0.0F, 0.0F);
		joined.setDeltaMovement(Vec3.ZERO);
		joined.setKnownMovement(Vec3.ZERO);
		this.players.add(joined);
		return joined;
	}

	void leave(ServerPlayer leaving) {
		if (this.players.remove(leaving)) {
			leaving.server.getPlayerList().remove(leaving);
		}
	}

	void done() {
		OPEN.remove(this);
		List.copyOf(this.players).forEach(this::leave);
		this.entities(Entity.class).forEach(Entity::discard);
		chunks(false);
	}

	/** Has 1000 health, stands still by itself, but can be pushed. */
	<T extends LivingEntity> T dummy(EntityType<T> type, double x, double z) {
		T dummy = type.create(this.level);
		if (dummy instanceof Mob mob) {
			mob.setPersistenceRequired();
			mob.removeFreeWill();
		}
		dummy.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH);
		dummy.setHealth(HEALTH);
		dummy.setSilent(true);
		Vec3 pos = this.at(x, 0, z);
		dummy.moveTo(pos.x, pos.y, pos.z, 180.0F, 0.0F);
		this.level.addFreshEntity(dummy);
		return dummy;
	}

	LivingEntity cow(double x, double z) {
		return this.dummy(EntityType.COW, x, z);
	}

	<T extends Entity> List<T> entities(Class<T> type) {
		return this.level.getEntitiesOfClass(type, new AABB(this.base).inflate(70.0));
	}

	ItemStack hold(Element element) {
		ItemStack bow = new ItemStack(ModRegistry.bow(element));
		this.player.setItemInHand(InteractionHand.MAIN_HAND, bow);
		if (!this.player.getInventory().contains(new ItemStack(Items.ARROW))) {
			this.player.getInventory().setItem(9, new ItemStack(Items.ARROW, 64));
		}
		return bow;
	}

	ItemStack hold(Element element, ResourceKey<Enchantment> enchantment, int lvl) {
		ItemStack bow = this.hold(element);
		bow.enchant(this.level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(enchantment), lvl);
		return bow;
	}

	/** The real way: start using, let the ticks pass on the use counter, let go. */
	void release(int ticks, boolean sneak) {
		this.player.setShiftKeyDown(sneak);
		ItemStack bow = this.player.getMainHandItem();
		bow.use(this.level, this.player, InteractionHand.MAIN_HAND);
		if (this.player.isUsingItem()) {
			bow.releaseUsing(this.level, this.player, bow.getUseDuration(this.player) - ticks);
			this.player.stopUsingItem();
		}
		this.player.setShiftKeyDown(false);
	}

	void shoot(Element element) {
		this.hold(element);
		this.release(element.drawTicks, false);
	}

	void skill(Element element) {
		this.hold(element);
		this.release(element.drawTicks, true);
	}

	/** Looks at a point given in arena coordinates. */
	void aim(double x, double y, double z) {
		Vec3 way = this.at(x, y, z).subtract(this.player.getEyePosition());
		this.player.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
		this.player.setXRot((float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
		this.player.yHeadRot = this.player.getYRot();
	}

	/** Every block of the arena, to prove that a skill changed none. */
	List<BlockState> blocks() {
		List<BlockState> states = new ArrayList<>();
		for (BlockPos pos : BlockPos.betweenClosed(this.base.offset(-9, -1, -9), this.base.offset(9, 8, 50))) {
			states.add(this.level.getBlockState(pos));
		}
		return states;
	}

	void near(double expected, double actual, String what) {
		this.helper.assertTrue(Math.abs(expected - actual) < 0.01, what + ": expected " + expected + " but was " + actual);
	}

	void lost(double expected, LivingEntity target, String what) {
		this.near(expected, HEALTH - target.getHealth(), what + " damage");
	}
}
