package danupon.eclipsetools.test;

import com.mojang.authlib.GameProfile;
import danupon.eclipsetools.Balance;
import danupon.eclipsetools.ModItems;
import danupon.eclipsetools.OreSightPayload;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.impl.networking.RegistrationPayload;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BeetrootBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class EclipseToolsTests implements FabricGameTest {
	private static final Map<ServerPlayer, EmbeddedChannel> CHANNELS = new WeakHashMap<>();
	private static final BlockState GROWN_LEAVES = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);

	// ---- helpers ----

	private static ServerPlayer player(GameTestHelper helper, Item tool) {
		UUID id = UUID.randomUUID();
		GameProfile profile = new GameProfile(id, "t" + id.toString().substring(0, 8));
		MinecraftServer server = helper.getLevel().getServer();
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
		ServerPlayer player = new ServerPlayer(server, helper.getLevel(), profile, cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		EmbeddedChannel channel = new EmbeddedChannel(connection);
		server.getPlayerList().placeNewPlayer(connection, player, cookie);
		CHANNELS.put(player, channel);
		player.setGameMode(GameType.SURVIVAL);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(tool));
		stand(helper, player, new Vec3(4.5, 1, 1.5), new Vec3(4.5, 2.5, 5));
		return player;
	}

	private static void stand(GameTestHelper helper, ServerPlayer player, Vec3 feet, Vec3 target) {
		Vec3 pos = helper.absoluteVec(feet);
		player.teleportTo(helper.getLevel(), pos.x, pos.y, pos.z, 0, 0);
		player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(target));
	}

	private static void done(GameTestHelper helper, ServerPlayer player) {
		player.server.getPlayerList().remove(player);
		helper.succeed();
	}

	private static void fill(GameTestHelper helper, int x1, int y1, int z1, int x2, int y2, int z2, Block block) {
		for (BlockPos pos : BlockPos.betweenClosed(x1, y1, z1, x2, y2, z2)) {
			helper.setBlock(pos, block);
		}
	}

	private static int count(GameTestHelper helper, int x1, int y1, int z1, int x2, int y2, int z2, Predicate<BlockState> what) {
		int count = 0;
		for (BlockPos pos : BlockPos.betweenClosed(x1, y1, z1, x2, y2, z2)) {
			count += what.test(helper.getBlockState(pos)) ? 1 : 0;
		}
		return count;
	}

	private static boolean dig(GameTestHelper helper, ServerPlayer player, int x, int y, int z) {
		return player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(x, y, z)));
	}

	private static InteractionResult click(GameTestHelper helper, ServerPlayer player, int x, int y, int z) {
		BlockPos pos = helper.absolutePos(new BlockPos(x, y, z));
		return player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false));
	}

	private static int dropped(GameTestHelper helper, Item item) {
		return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(20), e -> e.getItem().is(item))
				.stream().mapToInt(e -> e.getItem().getCount()).sum();
	}

	private static void enchant(ServerPlayer player, ResourceKey<Enchantment> key, int level) {
		player.getMainHandItem().enchant(holder(player, key), level);
	}

	private static Holder<Enchantment> holder(ServerPlayer player, ResourceKey<Enchantment> key) {
		return player.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(key);
	}

	private static void equal(GameTestHelper helper, double expected, double actual, String what) {
		helper.assertTrue(Math.abs(expected - actual) < 0.001, what + ": expected " + expected + " but was " + actual);
	}

	private static void sneak(ServerPlayer player) {
		player.setShiftKeyDown(true);
		// Set by the next player tick in a real game.
		player.setPose(net.minecraft.world.entity.Pose.CROUCHING);
	}

	private static int worn(ServerPlayer player) {
		return player.getMainHandItem().getDamageValue();
	}

	/** Sounds of this mod sent to the player since the last call. */
	private static List<String> heard(ServerPlayer player) {
		List<String> sounds = CHANNELS.get(player).outboundMessages().stream()
				.filter(ClientboundSoundPacket.class::isInstance).map(m -> ((ClientboundSoundPacket) m).getSound().value().getLocation())
				.filter(id -> id.getNamespace().equals("eclipsetools")).map(ResourceLocation::getPath).toList();
		CHANNELS.get(player).outboundMessages().clear();
		return sounds;
	}

	private static long sightPayloads(ServerPlayer player) {
		return CHANNELS.get(player).outboundMessages().stream().filter(m -> m instanceof ClientboundCustomPayloadPacket p
				&& p.payload() instanceof OreSightPayload sight && sight.radius() == 10 && sight.ticks() == 160).count();
	}

	private static boolean fallingTree() {
		return FabricLoader.getInstance().isModLoaded("fallingtree");
	}

	// ---- loading, items, recipes ----

	@GameTest(template = EMPTY_STRUCTURE)
	public void loadsOnDedicatedServer(GameTestHelper helper) {
		helper.assertTrue(FabricLoader.getInstance().getEnvironmentType() == EnvType.SERVER, "expected the server environment");
		System.out.println("[eclipsetools test] mods: " + FabricLoader.getInstance().getAllMods().stream().map(m -> m.getMetadata().getId() + " " + m.getMetadata().getVersion())
				.filter(m -> !m.startsWith("fabric-")).toList());
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void itemNumbersAndTags(GameTestHelper helper) {
		float[] speeds = {20, 20, 20, 20, 9};
		float[] damage = {10, 18, 9, 5, 16};
		float[] attackSpeed = {1.2F, 1, 1, 3, 0.8F};
		Block[] targets = {Blocks.STONE, Blocks.OAK_LOG, Blocks.DIRT, Blocks.HAY_BLOCK, Blocks.STONE};
		List<TagKey<Item>> tags = List.of(ItemTags.PICKAXES, ItemTags.AXES, ItemTags.SHOVELS, ItemTags.HOES, ItemTags.PICKAXES);
		for (int i = 0; i < 5; i++) {
			ItemStack stack = new ItemStack(ModItems.ALL.get(i));
			String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
			equal(helper, speeds[i], stack.getDestroySpeed(targets[i].defaultBlockState()), id + " mining speed");
			equal(helper, 3000, stack.getMaxDamage(), id + " durability");
			equal(helper, 18, stack.getItem().getEnchantmentValue(), id + " enchantment value");
			double[] shown = {1, 4};
			stack.forEachModifier(net.minecraft.world.entity.EquipmentSlot.MAINHAND, (attribute, modifier) -> {
				helper.assertTrue(modifier.operation() == AttributeModifier.Operation.ADD_VALUE, id + " modifier");
				if (attribute.is(Attributes.ATTACK_DAMAGE)) {
					shown[0] += modifier.amount();
				} else if (attribute.is(Attributes.ATTACK_SPEED)) {
					shown[1] += modifier.amount();
				}
			});
			equal(helper, damage[i], shown[0], id + " damage");
			equal(helper, attackSpeed[i], shown[1], id + " attack speed");
			helper.assertTrue(stack.is(tags.get(i)) && stack.is(TagKey.create(Registries.ITEM, ResourceLocation.parse("c:tools"))), id + " tags");
			helper.assertTrue(stack.has(DataComponents.FIRE_RESISTANT) && stack.getRarity() == Rarity.EPIC, id + " fire resistance and rarity");
			helper.assertTrue(stack.getItem().isValidRepairItem(stack, new ItemStack(Items.AMETHYST_SHARD)), id + " repair");
			for (var key : List.of(Enchantments.EFFICIENCY, Enchantments.FORTUNE, Enchantments.SILK_TOUCH, Enchantments.UNBREAKING, Enchantments.MENDING)) {
				var enchantment = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
				helper.assertTrue(enchantment.canEnchant(stack), id + " takes " + key.location());
			}
		}
		TagKey<Item> mining = TagKey.create(Registries.ITEM, ResourceLocation.parse("c:tools/mining_tool"));
		helper.assertTrue(new ItemStack(ModItems.PICKAXE).is(mining) && new ItemStack(ModItems.HAMMER).is(mining), "c:tools/mining_tool");
		helper.assertTrue(new ItemStack(ModItems.AXE).is(TagKey.create(Registries.ITEM, ResourceLocation.parse("c:tools/melee_weapon"))), "c:tools/melee_weapon");
		for (Item item : List.of(ModItems.PICKAXE, ModItems.HAMMER)) {
			helper.assertTrue(new ItemStack(item).isCorrectToolForDrops(Blocks.ANCIENT_DEBRIS.defaultBlockState()), "mines netherite level blocks");
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void recipesCraftAndKeepEnchantments(GameTestHelper helper) {
		ServerPlayer player = player(helper, Items.AIR);
		Item[] netherite = {Items.NETHERITE_PICKAXE, Items.NETHERITE_AXE, Items.NETHERITE_SHOVEL, Items.NETHERITE_HOE, Items.NETHERITE_PICKAXE};
		for (int i = 0; i < 5; i++) {
			ItemStack old = new ItemStack(netherite[i]);
			old.enchant(holder(player, Enchantments.EFFICIENCY), 5);
			old.setDamageValue(100);
			ItemStack e = new ItemStack(i == 4 ? Items.OBSIDIAN : Items.AIR);
			ItemStack side = new ItemStack(i == 4 ? Items.GOLD_BLOCK : Items.AMETHYST_SHARD);
			ItemStack foot = new ItemStack(i == 4 ? Items.AMETHYST_SHARD : Items.GOLD_BLOCK);
			CraftingInput input = CraftingInput.of(3, 3, List.of(e, new ItemStack(Items.ECHO_SHARD), e.copy(), side, old, side.copy(), foot, new ItemStack(Items.BLAZE_ROD), foot.copy()));
			CraftingRecipe recipe = helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).orElseThrow().value();
			ItemStack result = recipe.assemble(input, helper.getLevel().registryAccess());
			helper.assertTrue(result.is(ModItems.ALL.get(i)) && result.getCount() == 1, "recipe " + i + " gives " + result);
			helper.assertTrue(EnchantmentHelper.getItemEnchantmentLevel(holder(player, Enchantments.EFFICIENCY), result) == 5, "recipe keeps enchantments");
			equal(helper, 0, result.getDamageValue(), "new tool is undamaged");
			helper.assertTrue(recipe.getResultItem(helper.getLevel().registryAccess()).getEnchantments().isEmpty(), "the recipe itself stays clean");
			// What the server sends to joining players.
			var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess());
			net.minecraft.world.item.crafting.Recipe.STREAM_CODEC.encode(buffer, recipe);
			var copy = net.minecraft.world.item.crafting.Recipe.STREAM_CODEC.decode(buffer);
			helper.assertTrue(copy instanceof CraftingRecipe crafting && crafting.matches(input, helper.getLevel()), "recipe survives the network");
		}
		done(helper, player);
	}

	// ---- hammer ----

	@GameTest(template = EMPTY_STRUCTURE)
	public void hammerWall(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModItems.HAMMER);
		fill(helper, 2, 1, 4, 6, 5, 5, Blocks.STONE);
		stand(helper, player, new Vec3(4.5, 1, 1.5), new Vec3(4.5, 3.5, 4));
		dig(helper, player, 4, 3, 4);
		equal(helper, 9, count(helper, 3, 2, 4, 5, 4, 4, BlockState::isAir), "3x3 in the wall");
		equal(helper, 50 - 9, count(helper, 2, 1, 4, 6, 5, 5, s -> s.is(Blocks.STONE)), "nothing else");
		equal(helper, 9, worn(player), "one durability per block");
		equal(helper, 9, dropped(helper, Items.COBBLESTONE), "drops");
		helper.assertTrue(heard(player).equals(List.of("hammer_smash")), "smash sound once");
		done(helper, player);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void hammerSideWall(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModItems.HAMMER);
		fill(helper, 5, 1, 1, 6, 5, 5, Blocks.STONE);
		stand(helper, player, new Vec3(2.5, 1, 3.5), new Vec3(5, 3.5, 3.5));
		dig(helper, player, 5, 3, 3);
		equal(helper, 9, count(helper, 5, 2, 2, 5, 4, 4, BlockState::isAir), "3x3 in the side wall");
		equal(helper, 25, count(helper, 6, 1, 1, 6, 5, 5, s -> s.is(Blocks.STONE)), "layer behind");
		done(helper, player);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void hammerFloorAndCeiling(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModItems.HAMMER);
		fill(helper, 1, 0, 1, 7, 1, 7, Blocks.STONE);
		fill(helper, 1, 5, 1, 7, 6, 7, Blocks.STONE);
		stand(helper, player, new Vec3(4.5, 2, 4.5), new Vec3(4.5, 2, 4.6));
		dig(helper, player, 4, 1, 4);
		equal(helper, 9, count(helper, 1, 1, 1, 7, 1, 7, BlockState::isAir), "3x3 in the floor");
		equal(helper, 0, count(helper, 1, 0, 1, 7, 0, 7, BlockState::isAir), "layer below");
		stand(helper, player, new Vec3(4.5, 2, 4.5), new Vec3(4.5, 5, 4.6));
		dig(helper, player, 4, 5, 4);
		equal(helper, 9, count(helper, 1, 5, 1, 7, 5, 7, BlockState::isAir), "3x3 in the ceiling");
		equal(helper, 0, count(helper, 1, 6, 1, 7, 6, 7, BlockState::isAir), "layer above");
		done(helper, player);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void hammerSneakAndWrongCentre(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModItems.HAMMER);
		fill(helper, 2, 1, 4, 6, 5, 4, Blocks.STONE);
		helper.setBlock(4, 3, 4, Blocks.DIRT);
		dig(helper, player, 4, 3, 4);
		equal(helper, 1, count(helper, 2, 1, 4, 6, 5, 4, BlockState::isAir), "dirt centre takes one block");
		sneak(player);
		dig(helper, player, 4, 2, 4);
		equal(helper, 2, count(helper, 2, 1, 4, 6, 5, 4, BlockState::isAir), "sneaking takes one block");
		done(helper, player);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void hammerLeavesHardAndSpecialBlocks(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModItems.HAMMER);
		fill(helper, 3, 2, 4, 5, 4, 4, Blocks.STONE);
		helper.setBlock(3, 2, 4, Blocks.OBSIDIAN);
		helper.setBlock(4, 2, 4, Blocks.CHEST);
		helper.setBlock(5, 2, 4, Blocks.BEDROCK);
		helper.setBlock(3, 3, 4, Blocks.FURNACE);
		helper.setBlock(5, 3, 4, Blocks.OAK_PLANKS);
		helper.setBlock(3, 4, 4, Blocks.DEEPSLATE_DIAMOND_ORE);
		dig(helper, player, 4, 3, 4);
		helper.assertBlockPresent(Blocks.OBSIDIAN, 3, 2, 4);
		helper.assertBlockPresent(Blocks.CHEST, 4, 2, 4);
		helper.assertBlockPresent(Blocks.BEDROCK, 5, 2, 4);
		helper.assertBlockPresent(Blocks.FURNACE, 3, 3, 4);
		helper.assertBlockPresent(Blocks.OAK_PLANKS, 5, 3, 4);
		helper.assertBlockPresent(Blocks.AIR, 3, 4, 4);
		equal(helper, 4, worn(player), "centre, ore and two stones");
		fill(helper, 3, 2, 4, 5, 4, 4, Blocks.OBSIDIAN);
		dig(helper, player, 4, 3, 4);
		equal(helper, 9, count(helper, 3, 2, 4, 5, 4, 4, BlockState::isAir), "obsidian centre takes obsidian");
		done(helper, player);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void hammerStopsBeforeBreaking(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModItems.HAMMER);
		fill(helper, 3, 2, 4, 5, 4, 4, Blocks.STONE);
		player.getMainHandItem().setDamageValue(3000 - 5);
		dig(helper, player, 4, 3, 4);
		equal(helper, 4, count(helper, 3, 2, 4, 5, 4, 4, BlockState::isAir), "four blocks for the four safe points");
		helper.assertTrue(player.getMainHandItem().is(ModItems.HAMMER) && worn(player) == 2999, "hammer is left with one point");
		done(helper, player);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void hammerCreative(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModItems.HAMMER);
		player.setGameMode(GameType.CREATIVE);
		fill(helper, 3, 2, 4, 5, 4, 4, Blocks.STONE);
		dig(helper, player, 4, 3, 4);
		equal(helper, 9, count(helper, 3, 2, 4, 5, 4, 4, BlockState::isAir), "3x3 in creative");
		equal(helper, 0, worn(player), "no durability");
		equal(helper, 0, dropped(helper, Items.COBBLESTONE), "no drops");
		done(helper, player);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void extraBlocksUseEnchantments(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModItems.HAMMER);
		enchant(player, Enchantments.SILK_TOUCH, 1);
		fill(helper, 3, 2, 4, 5, 4, 4, Blocks.STONE);
		dig(helper, player, 4, 3, 4);
		equal(helper, 9, dropped(helper, Items.STONE), "silk touch on all nine");
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HAMMER));
		enchant(player, Enchantments.FORTUNE, 100);
		fill(helper, 3, 2, 4, 5, 4, 4, Blocks.DIAMOND_ORE);
		dig(helper, player, 4, 3, 4);
		// Fortune 100 averages about 50 per ore, without it there would be 9.
		helper.assertTrue(dropped(helper, Items.DIAMOND) > 60, "fortune on the extra blocks, got " + dropped(helper, Items.DIAMOND));
		helper.assertTrue(!helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, player.getBoundingBox().inflate(8)).isEmpty(), "ore XP");
		done(helper, player);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void protectionIsRespected(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModItems.HAMMER);
		BlockPos guarded = helper.absolutePos(new BlockPos(3, 3, 4));
		PlayerBlockBreakEvents.BEFORE.register((level, who, pos, state, entity) -> who != player || !pos.equals(guarded));
		fill(helper, 3, 2, 4, 5, 4, 4, Blocks.STONE);
		dig(helper, player, 4, 3, 4);
		equal(helper, 1, count(helper, 3, 2, 4, 5, 4, 4, s -> s.is(Blocks.STONE)), "only the guarded block is left");
		helper.assertBlockPresent(Blocks.STONE, 3, 3, 4);
		equal(helper, 8, worn(player), "no durability for the guarded block");

		player.setGameMode(GameType.ADVENTURE);
		fill(helper, 3, 2, 4, 5, 4, 4, Blocks.STONE);
		dig(helper, player, 4, 3, 4);
		equal(helper, 9, count(helper, 3, 2, 4, 5, 4, 4, s -> s.is(Blocks.STONE)), "adventure mode breaks nothing");
		done(helper, player);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "border")
	public void worldBorderIsRespected(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModItems.HAMMER);
		fill(helper, 3, 2, 4, 5, 4, 4, Blocks.STONE);
		var border = helper.getLevel().getWorldBorder();
		double x = border.getCenterX();
		double z = border.getCenterZ();
		double size = border.getSize();
		BlockPos centre = helper.absolutePos(new BlockPos(4, 3, 4));
		// The border runs along the west side of the centre block.
		border.setCenter(centre.getX() + 10, centre.getZ());
		border.setSize(20);
		dig(helper, player, 4, 3, 4);
		border.setCenter(x, z);
		border.setSize(size);
		equal(helper, 3, count(helper, 3, 2, 4, 5, 4, 4, s -> s.is(Blocks.STONE)), "the column outside the border");
		done(helper, player);
	}

	// ---- axe ----

	private static void tree(GameTestHelper helper, int height, BlockState leaves) {
		for (int y = 1; y <= height; y++) {
			helper.setBlock(4, y, 4, Blocks.OAK_LOG);
		}
		helper.setBlock(5, height, 4, leaves);
		helper.setBlock(4, height + 1, 4, leaves);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void axeFellsTree(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModItems.AXE);
		tree(helper, 6, GROWN_LEAVES);
		helper.setBlock(5, 5, 5, Blocks.OAK_WOOD);
		helper.setBlock(3, 3, 4, Blocks.BIRCH_LOG);
		dig(helper, player, 4, 2, 4);
		if (fallingTree()) {
			// It runs first and takes the log below too. What matters: every log is paid for and dropped once.
			int felled = 7 - count(helper, 3, 1, 3, 5, 7, 5, s -> s.is(Blocks.OAK_LOG) || s.is(Blocks.OAK_WOOD));
			System.out.println("[eclipsetools test] with FallingTree: logs felled " + felled + " of 7, durability " + worn(player)
					+ ", drops " + (dropped(helper, Items.OAK_LOG) + dropped(helper, Items.OAK_WOOD)));
			equal(helper, 6, felled, "FallingTree fells the trunk and leaves the other kind of log");
			equal(helper, felled - 1, worn(player), "FallingTree asks one point less than the logs, and we add nothing");
			equal(helper, felled, dropped(helper, Items.OAK_LOG) + dropped(helper, Items.OAK_WOOD), "drops once per log");
			helper.assertTrue(heard(player).isEmpty(), "our ability found nothing left to do");
			done(helper, player);
			return;
		}
		helper.assertBlockPresent(Blocks.OAK_LOG, 4, 1, 4);
		helper.assertBlockPresent(Blocks.BIRCH_LOG, 3, 3, 4);
		equal(helper, 0, count(helper, 3, 2, 3, 5, 7, 5, s -> s.is(Blocks.OAK_LOG) || s.is(Blocks.OAK_WOOD)), "everything above, branch included");
		equal(helper, 6, worn(player), "one durability per log");
		equal(helper, 5, dropped(helper, Items.OAK_LOG), "logs dropped");
		helper.assertTrue(heard(player).equals(List.of("tree_fell")), "tree sound once");
		done(helper, player);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void axeSparesHousesAndSneaks(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModItems.AXE);
		tree(helper, 4, Blocks.AIR.defaultBlockState());
		dig(helper, player, 4, 1, 4);
		equal(helper, 3, count(helper, 4, 1, 4, 4, 4, 4, s -> s.is(Blocks.OAK_LOG)), "no leaves");
		// FallingTree counts placed leaves too, so this part is only ours to promise without it.
		if (!fallingTree()) {
			tree(helper, 4, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
			dig(helper, player, 4, 1, 4);
			equal(helper, 3, count(helper, 4, 1, 4, 4, 4, 4, s -> s.is(Blocks.OAK_LOG)), "leaves placed by a player");
		}
		tree(helper, 4, GROWN_LEAVES);
		sneak(player);
		dig(helper, player, 4, 1, 4);
		equal(helper, 3, count(helper, 4, 1, 4, 4, 4, 4, s -> s.is(Blocks.OAK_LOG)), "sneaking");
		helper.assertTrue(heard(player).isEmpty(), "no tree sound for single logs");
		done(helper, player);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void axeStopsAt64(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModItems.AXE);
		fill(helper, 2, 1, 2, 6, 6, 6, Blocks.OAK_LOG);
		// The only leaves are far away from the first 64 logs.
		helper.setBlock(6, 7, 6, GROWN_LEAVES);
		dig(helper, player, 2, 1, 2);
		int left = count(helper, 2, 1, 2, 6, 6, 6, s -> s.is(Blocks.OAK_LOG));
		System.out.println("[eclipsetools test] logs felled of 150: " + (150 - left) + ", FallingTree " + fallingTree());
		if (!fallingTree()) {
			equal(helper, 150 - 64, left, "64 logs at most");
			equal(helper, 64, worn(player), "durability");
			helper.assertBlockPresent(Blocks.OAK_LOG, 6, 6, 6);
			helper.assertBlockPresent(Blocks.AIR, 3, 2, 3);
		}
		// Beyond its own limit FallingTree gives up and ours starts; it may then finish the smaller rest.
		helper.assertTrue(worn(player) <= 150 - left && worn(player) >= 150 - left - 1 && 150 - left >= 64, "durability once per log, got " + worn(player) + " for " + (150 - left));
		done(helper, player);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void axeStillStrips(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModItems.AXE);
		tree(helper, 3, GROWN_LEAVES);
		helper.assertTrue(click(helper, player, 4, 2, 4).consumesAction(), "strip");
		helper.assertBlockPresent(Blocks.STRIPPED_OAK_LOG, 4, 2, 4);
		helper.assertBlockPresent(Blocks.OAK_LOG, 4, 3, 4);
		done(helper, player);
	}

	// ---- shovel ----

	@GameTest(template = EMPTY_STRUCTURE)
	public void shovelTakesColumn(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModItems.SHOVEL);
		helper.setBlock(4, 1, 4, Blocks.STONE);
		fill(helper, 4, 2, 4, 4, 4, 4, Blocks.SAND);
		helper.setBlock(4, 5, 4, Blocks.GRAVEL);
		dig(helper, player, 4, 2, 4);
		equal(helper, 3, count(helper, 4, 2, 4, 4, 4, 4, BlockState::isAir), "sand column");
		helper.assertBlockPresent(Blocks.GRAVEL, 4, 5, 4);
		equal(helper, 3, worn(player), "durability");
		equal(helper, 3, dropped(helper, Items.SAND), "sand drops");
		helper.assertTrue(heard(player).equals(List.of("scoop")), "scoop sound");

		fill(helper, 6, 1, 4, 6, 20, 4, Blocks.RED_CONCRETE_POWDER);
		dig(helper, player, 6, 1, 4);
		equal(helper, 4, count(helper, 6, 1, 4, 6, 20, 4, s -> s.is(Blocks.RED_CONCRETE_POWDER)), "16 at most");
		fill(helper, 6, 1, 4, 6, 20, 4, Blocks.AIR);

		fill(helper, 2, 1, 4, 2, 4, 4, Blocks.SAND);
		sneak(player);
		heard(player);
		dig(helper, player, 2, 1, 4);
		equal(helper, 3, count(helper, 2, 1, 4, 2, 4, 4, s -> s.is(Blocks.SAND)), "sneaking takes one");
		helper.assertTrue(heard(player).isEmpty(), "no scoop sound for one block");
		done(helper, player);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void shovelPath(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModItems.SHOVEL);
		fill(helper, 2, 1, 2, 6, 1, 6, Blocks.GRASS_BLOCK);
		helper.setBlock(3, 1, 3, Blocks.STONE);
		helper.setBlock(5, 2, 5, Blocks.STONE);
		click(helper, player, 4, 1, 4);
		equal(helper, 7, count(helper, 2, 1, 2, 6, 1, 6, s -> s.is(Blocks.DIRT_PATH)), "3x3 without stone and covered grass");
		equal(helper, 7, worn(player), "durability");
		sneak(player);
		click(helper, player, 2, 1, 6);
		equal(helper, 8, count(helper, 2, 1, 2, 6, 1, 6, s -> s.is(Blocks.DIRT_PATH)), "sneaking makes one");
		done(helper, player);
	}

	// ---- hoe ----

	@GameTest(template = EMPTY_STRUCTURE)
	public void hoeTills(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModItems.HOE);
		fill(helper, 2, 1, 2, 6, 1, 6, Blocks.DIRT);
		helper.setBlock(3, 2, 3, Blocks.STONE);
		helper.setBlock(5, 1, 5, Blocks.COARSE_DIRT);
		click(helper, player, 4, 1, 4);
		equal(helper, 7, count(helper, 2, 1, 2, 6, 1, 6, s -> s.is(Blocks.FARMLAND)), "tilled");
		helper.assertBlockPresent(Blocks.DIRT, 5, 1, 5);
		equal(helper, 8, worn(player), "durability, coarse dirt included");
		helper.assertTrue(heard(player).equals(List.of("till")), "till sound");
		player.setGameMode(GameType.ADVENTURE);
		click(helper, player, 2, 1, 6);
		helper.assertBlockPresent(Blocks.DIRT, 2, 1, 6);
		done(helper, player);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void hoeHarvestsAndReplants(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModItems.HOE);
		fill(helper, 2, 1, 2, 6, 1, 6, Blocks.FARMLAND);
		BlockState grown = ((CropBlock) Blocks.CARROTS).getStateForAge(7);
		for (BlockPos pos : BlockPos.betweenClosed(2, 2, 2, 6, 2, 6)) {
			helper.setBlock(pos, grown);
		}
		helper.setBlock(3, 2, 3, ((CropBlock) Blocks.CARROTS).getStateForAge(4));
		helper.setBlock(5, 2, 5, ((BeetrootBlock) Blocks.BEETROOTS).getStateForAge(3));
		helper.assertTrue(click(helper, player, 4, 2, 4).consumesAction(), "harvest");
		equal(helper, 7, count(helper, 3, 2, 3, 5, 2, 5, s -> s.is(Blocks.CARROTS) && s.getValue(CropBlock.AGE) == 0), "replanted carrots");
		helper.assertTrue(helper.getBlockState(new BlockPos(3, 2, 3)).getValue(CropBlock.AGE) == 4, "young crop stays");
		helper.assertTrue(helper.getBlockState(new BlockPos(5, 2, 5)).getValue(BeetrootBlock.AGE) == 0, "beetroot replanted");
		equal(helper, 16, count(helper, 2, 2, 2, 6, 2, 6, s -> s.is(Blocks.CARROTS) && s.getValue(CropBlock.AGE) == 7), "outside 3x3");
		// A grown carrot drops 2 to 5, one goes back into the ground.
		int carrots = dropped(helper, Items.CARROT);
		helper.assertTrue(carrots >= 7 && carrots <= 28, "carrots minus one seed each, got " + carrots);
		equal(helper, 1, dropped(helper, Items.BEETROOT), "beetroot");
		equal(helper, 8, worn(player), "durability");
		helper.assertTrue(heard(player).equals(List.of("harvest")), "harvest sound");
		helper.assertTrue(!click(helper, player, 4, 2, 4).consumesAction(), "young crops are left alone");
		done(helper, player);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void hoeSeedCountExactly(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModItems.HOE);
		helper.setBlock(4, 1, 4, Blocks.SOUL_SAND);
		BlockState wart = Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, 3);
		int rounds = 40;
		for (int i = 0; i < rounds; i++) {
			helper.setBlock(4, 2, 4, wart);
			click(helper, player, 4, 2, 4);
			helper.assertTrue(helper.getBlockState(new BlockPos(4, 2, 4)).getValue(NetherWartBlock.AGE) == 0, "wart replanted");
		}
		// 2 to 4 per plant minus the seed: 1 to 3, about 2 on average.
		int warts = dropped(helper, Items.NETHER_WART);
		helper.assertTrue(warts >= rounds * 1.5 && warts <= rounds * 2.5, "warts " + warts);
		done(helper, player);
	}

	// ---- pickaxe ----

	private static void acceptSight(ServerPlayer player) {
		// What a client with the mod says after joining.
		player.connection.handleCustomPayload(new ServerboundCustomPayloadPacket(new RegistrationPayload(RegistrationPayload.REGISTER, List.of(OreSightPayload.TYPE.id()))));
		CHANNELS.get(player).outboundMessages().clear();
	}

	private static InteractionResult use(ServerPlayer player) {
		return player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void oreSight(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModItems.PICKAXE);
		ServerPlayer other = player(helper, ModItems.PICKAXE);
		acceptSight(player);
		acceptSight(other);
		player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH));
		helper.assertTrue(use(player) == InteractionResult.PASS && !player.getCooldowns().isOnCooldown(ModItems.PICKAXE), "torch in the off hand is placed instead");
		player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
		helper.assertTrue(use(player).consumesAction(), "skill used");
		equal(helper, 1, sightPayloads(player), "payload to the player");
		equal(helper, 0, sightPayloads(other), "nothing for others");
		helper.assertTrue(player.getCooldowns().isOnCooldown(ModItems.PICKAXE), "cooldown");
		helper.assertTrue(heard(player).contains("ore_sight"), "sound");
		helper.assertTrue(!use(player).consumesAction() && sightPayloads(player) == 0, "blocked by the cooldown");
		// Cooldowns count player ticks; fake players tick through their connection only here.
		for (int i = 0; i < Balance.ORE_SIGHT_COOLDOWN - 2; i++) {
			player.getCooldowns().tick();
		}
		helper.assertTrue(player.getCooldowns().isOnCooldown(ModItems.PICKAXE), "still on cooldown shortly before 30 s");
		for (int i = 0; i < 3; i++) {
			player.getCooldowns().tick();
		}
		helper.assertTrue(use(player).consumesAction(), "ready again after 30 s");
		other.server.getPlayerList().remove(other);
		done(helper, player);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void pickaxeOpensChestAndMinesOne(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModItems.PICKAXE);
		helper.setBlock(4, 1, 4, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
		helper.assertTrue(click(helper, player, 4, 1, 4).consumesAction(), "chest opens");
		helper.assertTrue(player.containerMenu != player.inventoryMenu && !player.getCooldowns().isOnCooldown(ModItems.PICKAXE), "chest and no skill");
		player.closeContainer();
		heard(player);
		fill(helper, 3, 2, 5, 5, 4, 5, Blocks.STONE);
		dig(helper, player, 4, 3, 5);
		dig(helper, player, 4, 4, 5);
		equal(helper, 2, count(helper, 3, 2, 5, 5, 4, 5, BlockState::isAir), "one block at a time");
		helper.assertTrue(heard(player).equals(List.of("crystal_hit")), "crystal sound at most every 4 ticks");
		done(helper, player);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void soundsRegistered(GameTestHelper helper) {
		for (String id : List.of("ore_sight", "tree_fell", "scoop", "till", "harvest", "hammer_smash", "crystal_hit")) {
			SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(ResourceLocation.fromNamespaceAndPath("eclipsetools", id));
			helper.assertTrue(sound != null, "sound " + id);
		}
		helper.succeed();
	}
}
