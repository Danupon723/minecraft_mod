package danupon.elementalwings.test;

import com.mojang.authlib.GameProfile;
import danupon.elementalwings.Element;
import danupon.elementalwings.ElementalWings;
import danupon.elementalwings.ToggleWings;
import danupon.elementalwings.WingItem;
import danupon.elementalwings.WingSlot;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.UUID;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class WingTests implements FabricGameTest {
	private static ServerPlayer join(GameTestHelper helper, GameProfile profile) {
		MinecraftServer server = helper.getLevel().getServer();
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
		ServerPlayer player = new ServerPlayer(server, helper.getLevel(), profile, cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		server.getPlayerList().placeNewPlayer(connection, player, cookie);
		return player;
	}

	private static ServerPlayer player(GameTestHelper helper) {
		UUID id = UUID.randomUUID();
		ServerPlayer player = join(helper, new GameProfile(id, "t" + id.toString().substring(0, 8)));
		player.setGameMode(GameType.SURVIVAL);
		player.getInventory().clearContent();
		Vec3 pos = helper.absoluteVec(new Vec3(1.5, 40, 1.5));
		player.teleportTo(helper.getLevel(), pos.x, pos.y, pos.z, 0, 0);
		return player;
	}

	private static void leave(ServerPlayer player) {
		player.server.getPlayerList().remove(player);
	}

	private static ItemStack wings(Element element) {
		return new ItemStack(WingItem.get(element));
	}

	private static ItemStack enchanted(ServerPlayer player, Element element, ResourceKey<Enchantment> key) {
		ItemStack stack = wings(element);
		Holder<Enchantment> enchantment = player.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(key);
		stack.enchant(enchantment, 1);
		return stack;
	}

	private static void rightClick(ServerPlayer player) {
		player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
	}

	private static boolean wears(ServerPlayer player, Element element) {
		return WingSlot.get(player).is(WingItem.get(element));
	}

	/** Every pair the player has, worn or carried. */
	private static int total(ServerPlayer player) {
		int count = WingSlot.get(player).getCount();
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			count += stack.getItem() instanceof WingItem ? stack.getCount() : 0;
		}
		return count;
	}

	private static List<ItemEntity> dropped(ServerPlayer player) {
		return player.serverLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(6), e -> e.getItem().getItem() instanceof WingItem);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void loadsWithoutClientClasses(GameTestHelper helper) {
		helper.assertTrue(FabricLoader.getInstance().getEnvironmentType() == EnvType.SERVER, "expected the server environment");
		boolean found;
		try {
			Class.forName("net.minecraft.client.Minecraft");
			found = true;
		} catch (ClassNotFoundException e) {
			found = false;
		}
		helper.assertFalse(found, "client classes present, so this proves nothing");
		for (Element element : Element.values()) {
			ItemStack stack = wings(element);
			helper.assertTrue(stack.getMaxStackSize() == 1 && !stack.isDamageableItem() && stack.has(DataComponents.FIRE_RESISTANT), element + " properties");
		}
		CreativeModeTab tab = net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB.get(ElementalWings.id("wings"));
		helper.assertTrue(tab != null, "creative tab missing");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void recipesCraft(GameTestHelper helper) {
		record Recipe(Element element, net.minecraft.world.item.Item top, net.minecraft.world.item.Item sides) {
		}
		for (Recipe recipe : List.of(new Recipe(Element.EARTH, Items.EMERALD_BLOCK, Items.EMERALD), new Recipe(Element.WATER, Items.NAUTILUS_SHELL, Items.PRISMARINE_CRYSTALS),
				new Recipe(Element.WIND, Items.BREEZE_ROD, Items.PHANTOM_MEMBRANE), new Recipe(Element.FIRE, Items.BLAZE_ROD, Items.MAGMA_CREAM))) {
			ItemStack top = new ItemStack(recipe.top);
			ItemStack side = new ItemStack(recipe.sides);
			ItemStack gold = new ItemStack(Items.GOLD_INGOT);
			CraftingInput input = CraftingInput.of(3, 3, List.of(ItemStack.EMPTY, top, ItemStack.EMPTY, side, new ItemStack(Items.ELYTRA), side, gold, side, gold));
			ItemStack result = helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
					.map(found -> found.value().assemble(input, helper.getLevel().registryAccess())).orElse(ItemStack.EMPTY);
			helper.assertTrue(result.is(WingItem.get(recipe.element)), recipe.element + " recipe gave " + result);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void wearAndSwapKeepsChestplate(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
		ItemStack named = wings(Element.FIRE);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("Mine"));
		player.setItemInHand(InteractionHand.MAIN_HAND, named);
		rightClick(player);
		helper.assertTrue(wears(player, Element.FIRE) && player.getMainHandItem().isEmpty(), "fire wings should move to the back");
		player.setItemInHand(InteractionHand.MAIN_HAND, wings(Element.WATER));
		rightClick(player);
		helper.assertTrue(wears(player, Element.WATER), "water wings should be worn");
		helper.assertTrue(player.getMainHandItem().is(WingItem.get(Element.FIRE)) && player.getMainHandItem().getHoverName().getString().equals("Mine"), "fire wings should be back in the hand, unchanged");
		helper.assertTrue(player.getItemBySlot(EquipmentSlot.CHEST).is(Items.NETHERITE_CHESTPLATE), "chestplate should stay on");
		helper.assertTrue(total(player) == 2, "two pairs, found " + total(player));
		leave(player);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void creativeNeitherLosesNorDoubles(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.setGameMode(GameType.CREATIVE);
		player.setItemInHand(InteractionHand.MAIN_HAND, wings(Element.EARTH));
		rightClick(player);
		helper.assertTrue(wears(player, Element.EARTH) && total(player) == 1, "creative wear: " + total(player));
		player.setItemInHand(InteractionHand.MAIN_HAND, wings(Element.WIND));
		rightClick(player);
		helper.assertTrue(wears(player, Element.WIND) && total(player) == 2, "creative swap: " + total(player));
		for (int i = 0; i < 36; i++) {
			if (player.getInventory().getItem(i).isEmpty()) {
				player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
			}
		}
		WingSlot.toggle(player);
		helper.assertTrue(!WingSlot.isWearing(player) && total(player) == 1 && dropped(player).size() == 1, "creative with a full inventory: laid down");
		ItemEntity item = dropped(player).get(0);
		item.setNoPickUpDelay();
		item.playerTouch(player);
		helper.assertTrue(item.isAlive() && dropped(player).size() == 1, "creative with a full inventory must not delete the wings");
		player.getInventory().setItem(20, ItemStack.EMPTY);
		item.playerTouch(player);
		helper.assertTrue(!item.isAlive() && total(player) == 2, "picked up once there is room: " + total(player));
		leave(player);
		helper.succeed();
	}

	private static void fill(ServerPlayer player) {
		for (int i = 0; i < 36; i++) {
			player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
		}
	}

	/** What the key and the inventory button send. */
	private static void press(ServerPlayer player) {
		player.connection.handleCustomPayload(new ServerboundCustomPayloadPacket(ToggleWings.INSTANCE));
	}

	private static void command(ServerPlayer player, String command) {
		player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), command);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void packetTakesOffOnceAndPutsOnAgain(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		WingSlot.set(player, wings(Element.WATER));
		helper.runAfterDelay(5, () -> {
			for (int i = 0; i < 50; i++) {
				press(player);
			}
			helper.assertTrue(!WingSlot.isWearing(player) && total(player) == 1, "50 presses in one tick count once, total " + total(player));
		});
		helper.runAfterDelay(10, () -> {
			press(player);
			helper.assertTrue(wears(player, Element.WATER) && total(player) == 1, "back on from the inventory");
			leave(player);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void fullInventoryLaysWingsDown(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ServerPlayer thief = player(helper);
		ItemStack named = wings(Element.FIRE);
		named.set(DataComponents.CUSTOM_NAME, Component.literal("Mine"));
		WingSlot.set(player, named);
		fill(player);
		press(player);
		helper.assertTrue(!WingSlot.isWearing(player) && total(player) == 0 && dropped(player).size() == 1, "off, and one pair on the ground");
		ItemEntity item = dropped(player).get(0);
		helper.assertTrue(item.getAge() == Short.MIN_VALUE && item.isInvulnerable() && item.isCurrentlyGlowing(), "must be hard to lose");
		item.setNoPickUpDelay();
		item.playerTouch(thief);
		item.playerTouch(player);
		helper.assertTrue(item.isAlive() && total(thief) == 0, "nobody else may take them, and they wait while there is no room");
		player.getInventory().setItem(20, ItemStack.EMPTY);
		item.playerTouch(player);
		helper.assertTrue(!item.isAlive() && total(player) == 1 && player.getInventory().getItem(20).getHoverName().getString().equals("Mine"), "the owner gets the same wings back");
		leave(player);
		leave(thief);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void fullInventoryOverTheVoidKeepsWings(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.teleportTo(helper.getLevel().getServer().getLevel(Level.END), 500.5, 80, 500.5, 0, 0);
		WingSlot.set(player, wings(Element.EARTH));
		fill(player);
		WingSlot.Result result = WingSlot.takeOff(player);
		helper.assertTrue(!result.done() && wears(player, Element.EARTH) && dropped(player).isEmpty(), "nothing may fall into the void");
		player.getInventory().setItem(3, ItemStack.EMPTY);
		helper.assertTrue(WingSlot.takeOff(player).done() && total(player) == 1, "a free slot is enough");
		leave(player);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void commandNeedsNoPermission(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		helper.assertFalse(player.hasPermissions(1), "the test player must not be an operator");
		player.getInventory().setItem(7, wings(Element.WIND));
		command(player, "wings off");
		helper.assertTrue(!WingSlot.isWearing(player) && total(player) == 1, "nothing to take off");
		command(player, "wings on");
		helper.assertTrue(wears(player, Element.WIND) && total(player) == 1, "/wings on");
		command(player, "wings on");
		helper.assertTrue(wears(player, Element.WIND) && total(player) == 1, "/wings on twice");
		command(player, "wings off");
		helper.assertTrue(!WingSlot.isWearing(player) && total(player) == 1, "/wings off");
		WingSlot.set(player, player.getInventory().removeItem(WingSlot.find(player.getInventory()), 1));
		fill(player);
		command(player, "wings off");
		helper.assertTrue(!WingSlot.isWearing(player) && dropped(player).size() == 1, "/wings off with a full inventory");
		leave(player);
		helper.succeed();
	}

	/** v1_0_0/player.dat was written by version 1.0.0 for a player wearing water wings. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void wingsFromVersion100StayAndComeOff(GameTestHelper helper) throws IOException {
		CompoundTag saved;
		try (InputStream stream = WingTests.class.getResourceAsStream("/v1_0_0/player.dat")) {
			saved = NbtIo.readCompressed(stream, NbtAccounter.unlimitedHeap());
		}
		ServerPlayer player = player(helper);
		CompoundTag tag = player.saveWithoutId(new CompoundTag());
		tag.put("fabric:attachments", saved.getCompound("fabric:attachments"));
		player.load(tag);
		helper.assertTrue(wears(player, Element.WATER), "worn in 1.0.0, now " + WingSlot.get(player));
		press(player);
		helper.assertTrue(!WingSlot.isWearing(player) && total(player) == 1, "and they come off");
		leave(player);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void curses(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ItemStack bound = enchanted(player, Element.FIRE, Enchantments.BINDING_CURSE);
		helper.assertTrue(player.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.VANISHING_CURSE).canEnchant(bound), "anvil should accept vanishing");
		helper.assertTrue(player.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.BINDING_CURSE).canEnchant(bound), "anvil should accept binding");
		WingSlot.set(player, bound);
		player.setItemInHand(InteractionHand.MAIN_HAND, wings(Element.WIND));
		rightClick(player);
		helper.assertTrue(wears(player, Element.FIRE) && player.getMainHandItem().is(WingItem.get(Element.WIND)), "bound wings must not be swapped");
		WingSlot.toggle(player);
		helper.assertTrue(wears(player, Element.FIRE) && total(player) == 2, "bound wings must not come off");
		leave(player);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void survivesRelogDimensionAndEnd(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		GameProfile profile = player.getGameProfile();
		WingSlot.set(player, enchanted(player, Element.EARTH, Enchantments.VANISHING_CURSE));
		leave(player); // Writes the player file.
		player = join(helper, profile);
		helper.assertTrue(wears(player, Element.EARTH) && WingSlot.get(player).isEnchanted(), "after relog: " + WingSlot.get(player));

		MinecraftServer server = player.server;
		ServerLevel nether = server.getLevel(Level.NETHER);
		helper.assertTrue(nether != null, "no nether on the test server");
		player.teleportTo(nether, 0.5, 100, 0.5, 0, 0);
		helper.assertTrue(player.serverLevel() == nether && wears(player, Element.EARTH), "after a dimension change");
		// What leaving the End does.
		player = server.getPlayerList().respawn(player, true, Entity.RemovalReason.CHANGED_DIMENSION);
		helper.assertTrue(wears(player, Element.EARTH) && total(player) == 1, "after returning from the End");
		leave(player);
		helper.succeed();
	}

	// One batch each: the game rule is global.
	@GameTest(template = EMPTY_STRUCTURE, batch = "death_drop")
	public void deathDropsWings(GameTestHelper helper) {
		helper.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY).set(false, helper.getLevel().getServer());
		ServerPlayer player = player(helper);
		WingSlot.set(player, wings(Element.WIND));
		player.kill();
		helper.assertTrue(!WingSlot.isWearing(player) && dropped(player).size() == 1, "one pair on the ground, found " + dropped(player).size());
		dropped(player).forEach(Entity::discard);
		player = player.server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
		helper.assertTrue(total(player) == 0, "nothing left after respawn, found " + total(player));

		WingSlot.set(player, enchanted(player, Element.WIND, Enchantments.VANISHING_CURSE));
		player.kill();
		helper.assertTrue(!WingSlot.isWearing(player) && dropped(player).isEmpty(), "vanishing wings must be gone");
		leave(player);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "death_keep")
	public void deathWithKeepInventory(GameTestHelper helper) {
		GameRules.BooleanValue rule = helper.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
		rule.set(true, helper.getLevel().getServer());
		ServerPlayer player = player(helper);
		WingSlot.set(player, wings(Element.FIRE));
		player.kill();
		int drops = dropped(player).size();
		player = player.server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
		rule.set(false, helper.getLevel().getServer());
		helper.assertTrue(drops == 0 && wears(player, Element.FIRE) && total(player) == 1, "kept through death");
		leave(player);
		helper.succeed();
	}

	/** doTick is the real player tick, normally run by the connection. */
	private static void tick(ServerPlayer player, int ticks) {
		for (int i = 0; i < ticks; i++) {
			player.setOnGround(false);
			player.doTick();
		}
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void glidingOnlyWithWings(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.setOnGround(false);
		helper.assertFalse(player.tryToStartFallFlying(), "no gliding without wings");
		WingSlot.set(player, wings(Element.WIND));
		player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
		helper.assertTrue(player.tryToStartFallFlying(), "gliding should start");
		tick(player, 45);
		helper.assertTrue(player.isFallFlying(), "gliding should go on");

		player.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 100));
		tick(player, 1);
		helper.assertFalse(player.isFallFlying(), "levitation stops an elytra");
		player.removeAllEffects();
		helper.assertTrue(player.tryToStartFallFlying(), "gliding should start again");
		tick(player, 1);
		WingSlot.toggle(player);
		tick(player, 1);
		helper.assertFalse(player.isFallFlying(), "taking the wings off stops gliding");

		ItemStack elytra = new ItemStack(Items.ELYTRA);
		player.setItemSlot(EquipmentSlot.CHEST, elytra);
		helper.assertTrue(player.tryToStartFallFlying(), "a vanilla elytra still works");
		tick(player, 45);
		helper.assertTrue(player.isFallFlying() && player.getItemBySlot(EquipmentSlot.CHEST).getDamageValue() > 0, "and wears out as usual");
		leave(player);
		helper.succeed();
	}
}
