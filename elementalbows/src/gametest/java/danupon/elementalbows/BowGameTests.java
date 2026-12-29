package danupon.elementalbows;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;

public class BowGameTests implements FabricGameTest {
	private static Holder<MobEffect> bleeding() {
		return BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.fromNamespaceAndPath(
				FabricLoader.getInstance().isModLoaded("eclipseblade") ? "eclipseblade" : "elementalbows", "bleeding")).orElseThrow();
	}

	private static int amplifier(LivingEntity target, Holder<MobEffect> effect) {
		MobEffectInstance instance = target.getEffect(effect);
		return instance == null ? -1 : instance.getAmplifier();
	}

	private static void finish(Arena arena) {
		arena.done();
		arena.helper.succeed();
	}

	// ---- loading and data ----

	@GameTest(template = EMPTY_STRUCTURE)
	public void loadsOnDedicatedServer(GameTestHelper helper) {
		helper.assertTrue(FabricLoader.getInstance().getEnvironmentType() == EnvType.SERVER, "expected the server environment");
		boolean clientClasses;
		try {
			Class.forName("net.minecraft.client.Minecraft", false, BowGameTests.class.getClassLoader());
			clientClasses = true;
		} catch (ClassNotFoundException | RuntimeException | LinkageError e) {
			clientClasses = false;
		}
		helper.assertTrue(!clientClasses, "client classes are on the classpath, the test proves nothing");
		List<String> with = new ArrayList<>();
		for (String id : new String[] {"eclipseblade", "eclipsearmor", "elementalwings"}) {
			FabricLoader.getInstance().getModContainer(id).ifPresent(mod -> with.add(id + " " + mod.getMetadata().getVersion()));
		}
		System.out.println("[elementalbows test] dedicated server, no client classes, loaded with " + with);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void itemsTagsAndEnchantments(GameTestHelper helper) {
		var enchantments = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
		for (ElementalBowItem bow : ModRegistry.bows()) {
			ItemStack stack = new ItemStack(bow);
			helper.assertTrue(stack.is(ItemTags.BOW_ENCHANTABLE) && stack.is(ItemTags.DURABILITY_ENCHANTABLE), bow + " enchantable tags");
			helper.assertTrue(stack.is(TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "tools/bow"))), bow + " c:tools/bow");
			helper.assertTrue(stack.getMaxDamage() == 1200 && bow.getEnchantmentValue() == 16 && stack.isEnchantable(), bow + " durability and enchantability");
			helper.assertTrue(bow.isValidRepairItem(stack, new ItemStack(Items.NETHERITE_INGOT)) && !bow.isValidRepairItem(stack, new ItemStack(Items.STICK)), bow + " repair");
			helper.assertTrue(stack.has(net.minecraft.core.component.DataComponents.FIRE_RESISTANT), bow + " fire resistant");
			for (ResourceKey<Enchantment> key : List.of(Enchantments.POWER, Enchantments.PUNCH, Enchantments.FLAME, Enchantments.INFINITY, Enchantments.UNBREAKING, Enchantments.MENDING, Enchantments.VANISHING_CURSE)) {
				helper.assertTrue(enchantments.getOrThrow(key).canEnchant(stack), key.location() + " on " + bow);
			}
			helper.assertTrue(!enchantments.getOrThrow(Enchantments.SHARPNESS).canEnchant(stack), "no sharpness on " + bow);
		}
		helper.assertTrue(ModRegistry.ARROW.is(EntityTypeTags.ARROWS), "arrow entity tag");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void recipesCraftTheBows(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		for (Element element : Element.values()) {
			CraftingRecipe recipe = (CraftingRecipe) level.getRecipeManager().byKey(ElementalBows.id(element.key + "_bow")).orElseThrow().value();
			List<ItemStack> grid = new ArrayList<>();
			for (var ingredient : recipe.getIngredients()) {
				grid.add(ingredient.isEmpty() ? ItemStack.EMPTY : ingredient.getItems()[0].copy());
			}
			helper.assertTrue(grid.get(4).is(Items.BOW), "a bow in the middle");
			CraftingInput input = CraftingInput.of(3, 3, grid);
			helper.assertTrue(recipe.matches(input, level), element + " recipe matches");
			helper.assertTrue(recipe.assemble(input, level.registryAccess()).is(ModRegistry.bow(element)), element + " recipe result");
		}
		helper.succeed();
	}

	// ---- ordinary shots ----

	/** One shot per element at a cow at the given distance; checks the exact loss once the arrow is gone. */
	private static void damageTest(GameTestHelper helper, double distance, double aimHeight, float scale, int useTicks10, float expectedShare) {
		List<Arena> arenas = new ArrayList<>();
		List<LivingEntity> cows = new ArrayList<>();
		for (Element element : Element.values()) {
			Arena arena = new Arena(helper);
			LivingEntity cow = arena.cow(0.5, distance);
			cow.getAttribute(Attributes.SCALE).setBaseValue(scale);
			cow.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
			cow.refreshDimensions();
			arenas.add(arena);
			cows.add(cow);
		}
		Arena.settled(helper).thenExecute(() -> {
			for (Element element : Element.values()) {
				Arena arena = arenas.get(element.ordinal());
				arena.aim(0.5, element == Element.WIND ? Math.min(2.0, aimHeight) : aimHeight, distance);
				arena.hold(element);
				arena.release(element.drawTicks * useTicks10 / 10, false);
				helper.assertTrue(arena.entities(ElementalArrow.class).size() == 1, element + " arrow flies");
				helper.assertTrue(arena.player.getInventory().countItem(Items.ARROW) == 63, element + " uses one arrow");
				helper.assertTrue(arena.player.getMainHandItem().getDamageValue() == 1, element + " uses one durability");
			}
		}).thenIdle(16).thenExecute(() -> {
			for (Element element : Element.values()) {
				Arena arena = arenas.get(element.ordinal());
				LivingEntity cow = cows.get(element.ordinal());
				boolean full = useTicks10 >= 10;
				// Fire and bleeding only start to hurt after a second, but the flight takes part of it.
				float table = element.damage * expectedShare;
				arena.lost(table, cow, element + " at " + distance + " blocks");
				helper.assertTrue((amplifier(cow, bleeding()) == 0) == (full && element == Element.ECLIPSE), element + " bleeding");
				int slowness = !full ? -1 : element == Element.EARTH ? 1 : element == Element.WATER ? 0 : -1;
				helper.assertTrue(amplifier(cow, MobEffects.MOVEMENT_SLOWDOWN) == slowness, element + " slowness " + amplifier(cow, MobEffects.MOVEMENT_SLOWDOWN));
				helper.assertTrue(cow.getRemainingFireTicks() > 0 == (full && element == Element.FIRE), element + " fire " + cow.getRemainingFireTicks());
			}
			arenas.forEach(Arena::done);
		}).thenSucceed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void fullDrawDamageClose(GameTestHelper helper) {
		damageTest(helper, 5.0, 1.0, 1.0F, 10, 1.0F);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void fullDrawDamageFar(GameTestHelper helper) {
		damageTest(helper, 32.0, 5.0, 4.0F, 10, 1.0F);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void halfDrawHurtsLessWithoutEffect(GameTestHelper helper) {
		damageTest(helper, 5.0, 1.0, 1.0F, 5, (0.25F + 1.0F) / 3.0F);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void tooShortDrawShootsNothing(GameTestHelper helper) {
		Arena arena = new Arena(helper);
		Arena.settled(helper).thenExecute(() -> tooShort(helper, arena)).thenSucceed();
	}

	private static void tooShort(GameTestHelper helper, Arena arena) {
		for (Element element : Element.values()) {
			arena.hold(element);
			arena.release(1, true);
		}
		helper.assertTrue(arena.entities(ElementalArrow.class).isEmpty(), "no arrow");
		helper.assertTrue(arena.player.getInventory().countItem(Items.ARROW) == 64, "no arrow used");
		arena.player.getInventory().clearContent();
		arena.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModRegistry.bow(Element.FIRE)));
		arena.release(40, false);
		helper.assertTrue(arena.entities(ElementalArrow.class).isEmpty(), "no ammunition, no shot");
		arena.player.setGameMode(GameType.CREATIVE);
		arena.release(40, false);
		helper.assertTrue(arena.entities(ElementalArrow.class).size() == 1, "creative shoots without arrows");
		arena.done();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 800)
	public void bleedingStacksToThree(GameTestHelper helper) {
		Arena arena = new Arena(helper);
		LivingEntity cow = arena.cow(0.5, 5.0);
		cow.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
		cow.getAttribute(Attributes.ARMOR).setBaseValue(20.0);
		float[] health = new float[1];
		var sequence = Arena.settled(helper).thenExecute(() -> arena.aim(0.5, 1.0, 5.0));
		for (int i = 0; i < 4; i++) {
			int amplifier = Math.min(i, 2);
			sequence.thenExecute(() -> arena.shoot(Element.ECLIPSE)).thenIdle(12)
					.thenExecute(() -> helper.assertTrue(amplifier(cow, bleeding()) == amplifier, "stacks after a hit: " + (amplifier(cow, bleeding()) + 1)));
		}
		sequence.thenExecute(() -> health[0] = cow.getHealth()).thenIdle(20)
				// Three a second, and 20 points of armor change nothing.
				.thenExecute(() -> arena.near(3.0, health[0] - cow.getHealth(), "bleeding in one second"))
				.thenIdle(100).thenExecute(() -> {
					helper.assertTrue(amplifier(cow, bleeding()) == -1, "bleeding ends");
					finish(arena);
				});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700)
	public void oneBleedStackIsFiveDamage(GameTestHelper helper) {
		Arena arena = new Arena(helper);
		LivingEntity cow = arena.cow(0.5, 5.0);
		Arena.settled(helper).thenExecute(() -> {
			arena.aim(0.5, 1.0, 5.0);
			arena.shoot(Element.ECLIPSE);
		}).thenIdle(130).thenExecute(() -> {
			arena.lost(35.0, cow, "30 and 5 seconds of bleeding");
			finish(arena);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void waterHealsAndWindPushes(GameTestHelper helper) {
		Arena water = new Arena(helper);
		Arena wind = new Arena(helper);
		Arena plain = new Arena(helper);
		water.cow(0.5, 5.0);
		LivingEntity pushed = wind.cow(0.5, 5.0);
		LivingEntity vanilla = plain.cow(0.5, 5.0);
		Arena.settled(helper).thenExecute(() -> {
			for (Arena arena : List.of(water, wind, plain)) {
				arena.aim(0.5, 1.0, 5.0);
			}
			water.player.setHealth(10.0F);
			water.player.getFoodData().setFoodLevel(10);
			water.shoot(Element.WATER);
			wind.shoot(Element.WIND);
			plain.shoot(Element.EARTH);
		}).thenIdle(20).thenExecute(() -> {
			water.near(11.0, water.player.getHealth(), "healed by one");
			double far = pushed.getZ() - wind.at(0, 0, 5.0).z;
			double near = vanilla.getZ() - plain.at(0, 0, 5.0).z;
			System.out.println("[elementalbows test] knocked back: wind " + far + ", others " + near);
			helper.assertTrue(far > near + 0.8, "wind pushes further: " + far + " and " + near);
			water.done();
			wind.done();
			finish(plain);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void enchantmentsWork(GameTestHelper helper) {
		Arena power = new Arena(helper);
		Arena half = new Arena(helper);
		Arena flame = new Arena(helper);
		Arena infinity = new Arena(helper);
		List<LivingEntity> cows = new ArrayList<>();
		for (Arena arena : List.of(power, half, flame, infinity)) {
			LivingEntity cow = arena.cow(0.5, 5.0);
			cows.add(cow);
		}
		Arena.settled(helper).thenExecute(() -> {
			for (Arena arena : List.of(power, half, flame, infinity)) {
				arena.aim(0.5, 1.0, 5.0);
			}
			power.hold(Element.EARTH, Enchantments.POWER, 5);
			power.release(30, false);
			half.hold(Element.EARTH, Enchantments.POWER, 5);
			half.release(15, false);
			flame.hold(Element.EARTH, Enchantments.FLAME, 1);
			flame.release(30, false);
			infinity.hold(Element.EARTH, Enchantments.INFINITY, 1);
			infinity.release(30, false);
		}).thenIdle(12).thenExecute(() -> {
			// 1.21.1 gives Power V 2.5 more base damage, times the full speed of 3.
			power.lost(34.0 + 7.5, cows.get(0), "Power V");
			half.lost((34.0 + 7.5) * 1.25 / 3.0, cows.get(1), "Power V at half draw");
			helper.assertTrue(cows.get(2).getRemainingFireTicks() > 60, "Flame burns");
			infinity.lost(34.0, cows.get(3), "Infinity");
			helper.assertTrue(infinity.player.getInventory().countItem(Items.ARROW) == 64, "Infinity keeps the arrow");
			power.done();
			half.done();
			flame.done();
			finish(infinity);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void tippedAndSpectralArrowsKeepTheirEffect(GameTestHelper helper) {
		Arena tipped = new Arena(helper);
		Arena spectral = new Arena(helper);
		LivingEntity poisoned = tipped.cow(0.5, 5.0);
		LivingEntity glowing = spectral.cow(0.5, 5.0);
		Arena.settled(helper).thenExecute(() -> {
			tipped.aim(0.5, 1.0, 5.0);
			spectral.aim(0.5, 1.0, 5.0);
			tipped.player.getInventory().setItem(8, PotionContents.createItemStack(Items.TIPPED_ARROW, Potions.STRONG_POISON));
			spectral.player.getInventory().setItem(8, new ItemStack(Items.SPECTRAL_ARROW));
			tipped.shoot(Element.EARTH);
			spectral.shoot(Element.EARTH);
		}).thenIdle(4).thenExecute(() -> {
			tipped.lost(34.0, poisoned, "tipped arrow");
			helper.assertTrue(amplifier(poisoned, MobEffects.POISON) == 1 && amplifier(poisoned, MobEffects.MOVEMENT_SLOWDOWN) == 1, "poison and slowness");
			helper.assertTrue(glowing.hasEffect(MobEffects.GLOWING), "glowing");
			helper.assertTrue(!tipped.player.getInventory().contains(new ItemStack(Items.TIPPED_ARROW)), "the tipped arrow was used");
			tipped.done();
			finish(spectral);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void windArrowFliesStraightForFortyBlocks(GameTestHelper helper) {
		Arena arena = new Arena(helper);
		ElementalArrow[] arrow = new ElementalArrow[1];
		double[] slope = new double[1];
		Arena.settled(helper).thenExecute(() -> {
			arena.shoot(Element.WIND);
			arrow[0] = arena.entities(ElementalArrow.class).getFirst();
			slope[0] = arrow[0].getDeltaMovement().y / arrow[0].getDeltaMovement().horizontalDistance();
		}).thenIdle(12).thenExecute(() -> {
			double far = arrow[0].getZ() - arena.player.getZ();
			helper.assertTrue(far > 25 && far < 40, "measured under way: " + far);
			arena.near(slope[0], arrow[0].getDeltaMovement().y / arrow[0].getDeltaMovement().horizontalDistance(), "still the same direction");
		}).thenIdle(8).thenExecute(() -> {
			helper.assertTrue(arrow[0].getZ() - arena.player.getZ() > 42, "past forty blocks");
			helper.assertTrue(arrow[0].getDeltaMovement().y / arrow[0].getDeltaMovement().horizontalDistance() < slope[0] - 0.03, "falls after forty blocks");
			finish(arena);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void arrowSticksCanBePickedUpAndSaved(GameTestHelper helper) {
		Arena arena = new Arena(helper);
		Arena.settled(helper).thenExecute(() -> {
			arena.aim(0.5, 0.0, 6.0);
			arena.shoot(Element.FIRE);
		}).thenIdle(20).thenExecute(() -> {
			ElementalArrow arrow = arena.entities(ElementalArrow.class).getFirst();
			helper.assertTrue(arrow.isStuck(), "sticks in the ground");
			helper.assertTrue(arena.blocks().stream().noneMatch(state -> state.is(Blocks.FIRE)), "lights no fire");
			CompoundTag saved = new CompoundTag();
			helper.assertTrue(arrow.save(saved), "is saved with the world");
			ElementalArrow loaded = (ElementalArrow) EntityType.create(saved, arena.level).orElseThrow();
			helper.assertTrue(loaded.element() == Element.FIRE && !loaded.isSkill() && loaded.pickup == AbstractArrow.Pickup.ALLOWED, "comes back the same");
			arrow.playerTouch(arena.player);
			helper.assertTrue(arrow.isRemoved() && arena.player.getInventory().countItem(Items.ARROW) == 64, "picked up as an ordinary arrow");
			finish(arena);
		});
	}

	// ---- when the skill is used ----

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void skillOnlySneakingAtFullDrawAndReady(GameTestHelper helper) {
		Arena arena = new Arena(helper);
		Arena.settled(helper).thenExecute(() -> {
			for (Element element : Element.values()) {
				arena.hold(element);
				arena.release(element.drawTicks, false);
				arena.release(element.drawTicks - 1, true);
				helper.assertTrue(Cooldowns.remaining(arena.player, element) == 0, element + " no skill without sneaking or full draw");
				helper.assertTrue(arena.entities(ElementalArrow.class).stream().noneMatch(ElementalArrow::isSkill), element + " ordinary arrows");
				arena.player.setGameMode(GameType.SPECTATOR);
				arena.release(element.drawTicks, true);
				arena.player.setGameMode(GameType.SURVIVAL);
				helper.assertTrue(Cooldowns.remaining(arena.player, element) == 0, element + " not for spectators");
				int arrows = arena.player.getInventory().countItem(Items.ARROW);
				int normal = arena.entities(ElementalArrow.class).size();
				arena.release(element.drawTicks, true);
				helper.assertTrue(Cooldowns.remaining(arena.player, element) == element.cooldownTicks, element + " cooldown " + Cooldowns.remaining(arena.player, element));
				helper.assertTrue(arena.player.getInventory().countItem(Items.ARROW) == arrows - 1, element + " skill uses one arrow");
				boolean flying = element == Element.WIND || element == Element.FIRE;
				helper.assertTrue(arena.entities(ElementalArrow.class).size() == normal + (flying ? 0 : 1), element + " skill arrow");
				// Not ready any more: an ordinary arrow, and drawing is not blocked.
				arena.release(element.drawTicks, true);
				helper.assertTrue(arena.entities(ElementalArrow.class).stream().filter(arrow -> !arrow.isSkill()).count() == normal + 1, element + " ordinary arrow during the cooldown");
				helper.assertTrue(!arena.player.getCooldowns().isOnCooldown(ModRegistry.bow(element)), element + " no vanilla cooldown");
				arena.entities(ElementalArrow.class).forEach(ElementalArrow::discard);
			}
			helper.assertTrue(arena.entities(GaleArrow.class).size() == 5 && arena.entities(Phoenix.class).size() == 1, "gale arrows and phoenix");
		}).thenIdle(20).thenExecute(() -> {
			helper.assertTrue(Cooldowns.remaining(arena.player, Element.WIND) == 140, "counts down: " + Cooldowns.remaining(arena.player, Element.WIND));
			finish(arena);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void cooldownSurvivesRelogAndDeath(GameTestHelper helper) {
		Arena arena = new Arena(helper);
		GameProfile profile = arena.player.getGameProfile();
		ServerPlayer[] back = new ServerPlayer[1];
		Arena.settled(helper).thenExecute(() -> {
			arena.skill(Element.EARTH);
			arena.leave(arena.player);
		}).thenIdle(10).thenExecute(() -> {
			back[0] = arena.join(profile, 0.5, 0.5);
			helper.assertTrue(Cooldowns.remaining(back[0], Element.EARTH) == 290, "after a relog: " + Cooldowns.remaining(back[0], Element.EARTH));
			helper.assertTrue(Cooldowns.remaining(back[0], Element.FIRE) == 0, "others are ready");
			ServerPlayer reborn = back[0].server.getPlayerList().respawn(back[0], false, net.minecraft.world.entity.Entity.RemovalReason.KILLED);
			helper.assertTrue(Cooldowns.remaining(reborn, Element.EARTH) == 290, "after a death: " + Cooldowns.remaining(reborn, Element.EARTH));
			reborn.server.getPlayerList().remove(reborn);
			finish(arena);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void matchingArmorSetShortensTheCooldown(GameTestHelper helper) {
		Arena arena = new Arena(helper);
		EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
		String[] pieces = {"_helmet", "_chestplate", "_leggings", "_boots"};
		for (Element element : Element.values()) {
			for (int i = 0; i < 4; i++) {
				helper.assertTrue(Cooldowns.total(arena.player, element) == element.cooldownTicks, element + " incomplete set");
				arena.player.setItemSlot(slots[i], new ItemStack(BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("eclipsearmor", element.key + pieces[i])).orElseThrow()));
			}
			arena.skill(element);
			helper.assertTrue(Cooldowns.remaining(arena.player, element) == element.cooldownTicks * 3 / 4, element + " with the set: " + Cooldowns.remaining(arena.player, element));
			Element other = Element.byId((element.ordinal() + 1) % 5);
			helper.assertTrue(Cooldowns.total(arena.player, other) == other.cooldownTicks, "only the matching bow");
		}
		finish(arena);
	}

	// ---- the five skills ----

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700)
	public void eclipseRainFallsInFourWaves(GameTestHelper helper) {
		Arena arena = new Arena(helper);
		LivingEntity middle = arena.cow(0.5, 10.5);
		LivingEntity edge = arena.cow(-2.5, 10.5);
		LivingEntity outside = arena.cow(0.5, 17.0);
		List<LivingEntity> cows = List.of(middle, edge, outside);
		cows.forEach(cow -> cow.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0));
		List<BlockState> before = arena.blocks();
		List<Float> steps = new ArrayList<>();
		float[] last = {Arena.HEALTH};
		Arena.settled(helper).thenExecute(() -> {
			arena.aim(0.5, 1.0, 10.5);
			arena.skill(Element.ECLIPSE);
		}).thenExecuteFor(70, () -> {
			if (middle.getHealth() != last[0]) {
				steps.add(last[0] - middle.getHealth());
				last[0] = middle.getHealth();
			}
		}).thenExecute(() -> {
			helper.assertTrue(steps.equals(List.of(7.0F, 7.0F, 7.0F, 7.0F)), "four waves of seven: " + steps);
			arena.lost(28.0, edge, "at the edge");
			arena.lost(0.0, outside, "outside");
			helper.assertTrue(before.equals(arena.blocks()), "blocks unchanged");
			helper.assertTrue(arena.entities(SkillZone.class).isEmpty() && arena.entities(ElementalArrow.class).isEmpty(), "nothing is left");
			finish(arena);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700)
	public void meteorFallsAfterASecond(GameTestHelper helper) {
		Arena open = new Arena(helper);
		Arena roofed = new Arena(helper);
		for (BlockPos pos : BlockPos.betweenClosed(roofed.base.offset(-6, 4, 3), roofed.base.offset(6, 4, 16))) {
			roofed.level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
		}
		LivingEntity cow = open.cow(0.5, 10.5);
		LivingEntity outside = open.cow(0.5, 16.0);
		LivingEntity heavy = open.cow(2.5, 10.5);
		heavy.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
		LivingEntity under = roofed.cow(0.5, 10.5);
		List<BlockState> before = open.blocks();
		List<BlockState> roof = roofed.blocks();
		double[] highest = new double[2];
		int[] landed = {-1};
		int[] tick = new int[1];
		int[] hurtAt = {-1};
		Arena.settled(helper).thenExecute(() -> {
			for (Arena arena : List.of(open, roofed)) {
				arena.aim(0.5, 1.0, 10.5);
				arena.skill(Element.EARTH);
			}
		}).thenExecuteFor(60, () -> {
			tick[0]++;
			if (landed[0] < 0 && !open.entities(SkillZone.class).isEmpty()) {
				landed[0] = tick[0];
				helper.assertTrue(open.entities(SkillZone.class).getFirst().height() > 19.0F, "falls from twenty blocks");
				helper.assertTrue(roofed.entities(SkillZone.class).getFirst().height() < 4.5F, "lower under a roof");
			}
			if (hurtAt[0] < 0 && cow.getHealth() < Arena.HEALTH) {
				hurtAt[0] = tick[0];
			}
			highest[0] = Math.max(highest[0], cow.getY() - open.base.getY());
			highest[1] = Math.max(highest[1], heavy.getY() - open.base.getY());
		}).thenExecute(() -> {
			int delay = hurtAt[0] - landed[0];
			helper.assertTrue(delay >= 18 && delay <= 21, "about a second: " + delay);
			helper.assertTrue(highest[0] > 1.5 && highest[1] < 0.1, "launched, except with full knockback resistance: " + highest[0] + " " + highest[1]);
			// The dummy may take fall damage, which is not the meteor's.
			helper.assertTrue(Math.abs(Arena.HEALTH - heavy.getHealth() - 28.0F) < 0.01F, "28 damage: " + (Arena.HEALTH - heavy.getHealth()));
			helper.assertTrue(Arena.HEALTH - cow.getHealth() >= 28.0F && Arena.HEALTH - cow.getHealth() < 32.0F, "once: " + (Arena.HEALTH - cow.getHealth()));
			helper.assertTrue(under.getHealth() <= Arena.HEALTH - 28.0F, "works under a roof");
			open.lost(0.0, outside, "outside");
			helper.assertTrue(before.equals(open.blocks()) && roof.equals(roofed.blocks()), "blocks unchanged");
			roofed.done();
			finish(open);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700)
	public void whirlpoolPullsAndHurts(GameTestHelper helper) {
		Arena arena = new Arena(helper);
		LivingEntity left = arena.cow(-2.7, 10.5);
		LivingEntity back = arena.cow(0.5, 13.3);
		LivingEntity outside = arena.cow(0.5, 17.0);
		LivingEntity boss = arena.dummy(EntityType.WARDEN, 3.0, 9.0);
		Vec3 bossAt = boss.position();
		List<BlockState> before = arena.blocks();
		Arena.settled(helper).thenExecute(() -> {
			// Exactly in the middle of the four; that a shot arrow opens the pool is part of the next tests.
			SkillZone.start(arena.level, arena.player, Element.WATER, arena.at(0.5, 0.1, 10.5));
		}).thenIdle(85).thenExecute(() -> {
			arena.lost(15.0, left, "three blows of five");
			arena.lost(15.0, back, "three blows of five");
			arena.lost(15.0, boss, "a boss is hurt");
			arena.lost(0.0, outside, "outside");
			Vec3 center = arena.at(0.5, 0.0, 10.5);
			helper.assertTrue(left.position().distanceTo(center) < 1.5 && back.position().distanceTo(center) < 1.5,
					"pulled in: " + left.position().distanceTo(center) + " " + back.position().distanceTo(center));
			helper.assertTrue(boss.position().distanceTo(bossAt) < 0.3, "a boss is not pulled: " + boss.position().distanceTo(bossAt));
			helper.assertTrue(before.equals(arena.blocks()), "blocks unchanged");
			finish(arena);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void bossesAreImmuneToThePull(GameTestHelper helper) {
		for (EntityType<?> type : List.of(EntityType.ENDER_DRAGON, EntityType.WITHER, EntityType.WARDEN, EntityType.ELDER_GUARDIAN)) {
			helper.assertTrue(type.is(ModRegistry.WHIRLPOOL_IMMUNE), type + " tag");
		}
		helper.assertTrue(!EntityType.ZOMBIE.is(ModRegistry.WHIRLPOOL_IMMUNE), "but not a zombie");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void dragonIsHurtByArrowsAndSkills(GameTestHelper helper) {
		Arena arena = new Arena(helper);
		var dragon = EntityType.ENDER_DRAGON.create(arena.level);
		Vec3 pos = arena.at(0.5, 1.0, 20.0);
		dragon.moveTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
		arena.level.addFreshEntity(dragon);
		float[] health = new float[1];
		Arena.settled(helper).thenExecute(() -> {
			health[0] = dragon.getHealth();
			helper.assertTrue(Targets.hurt(arena.player, dragon, dragon, ModRegistry.WHIRLPOOL, 5.0F) && dragon.getHealth() < health[0], "a skill hurts the dragon");
			health[0] = dragon.getHealth();
			// While it sits, vanilla lets arrows bounce off.
			dragon.getPhaseManager().setPhase(net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase.HOLDING_PATTERN);
			// Hit directly on a wing: a living dragon does not hold still.
			arena.shoot(Element.ECLIPSE);
			arena.entities(ElementalArrow.class).getFirst().onHitEntity(new net.minecraft.world.phys.EntityHitResult(dragon.getSubEntities()[6]));
			// A quarter plus one anywhere but on the head, as for every arrow.
			arena.near(30.0 / 4.0 + 1.0, health[0] - dragon.getHealth(), "arrow on the dragon");
			finish(arena);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void splitGaleSeeksFiveEnemies(GameTestHelper helper) {
		Arena many = new Arena(helper);
		Arena one = new Arena(helper);
		Arena blocked = new Arena(helper);
		List<LivingEntity> cows = new ArrayList<>();
		for (int i = 0; i < 6; i++) {
			cows.add(many.cow(-7.0 + i * 3.0, 14.0 + i % 2 * 3.0));
		}
		LivingEntity behind = many.cow(0.5, -6.0);
		LivingEntity single = one.cow(5.0, 12.0);
		LivingEntity far = one.cow(0.5, 30.0);
		LivingEntity hidden = blocked.cow(0.5, 12.0);
		for (BlockPos pos : BlockPos.betweenClosed(blocked.base.offset(-9, 0, 9), blocked.base.offset(9, 7, 9))) {
			blocked.level.setBlockAndUpdate(pos, Blocks.GLASS.defaultBlockState());
		}
		List<BlockState> before = blocked.blocks();
		Arena.settled(helper).thenExecute(() -> {
			for (Arena arena : List.of(many, one, blocked)) {
				arena.skill(Element.WIND);
			}
		}).thenIdle(40).thenExecute(() -> {
			int hit = 0;
			for (LivingEntity cow : cows) {
				float lost = Arena.HEALTH - cow.getHealth();
				helper.assertTrue(lost == 0.0F || lost == 14.0F, "once for 14: " + lost);
				hit += lost > 0.0F ? 1 : 0;
			}
			helper.assertTrue(hit == 5, "five different enemies: " + hit);
			many.lost(0.0, behind, "behind the shooter");
			one.lost(14.0, single, "a single enemy is hit once");
			one.lost(0.0, far, "too far away");
			blocked.lost(0.0, hidden, "behind glass");
			helper.assertTrue(before.equals(blocked.blocks()), "blocks unchanged");
			for (Arena arena : List.of(many, one, blocked)) {
				helper.assertTrue(arena.entities(GaleArrow.class).isEmpty(), "all arrows have ended");
			}
			many.done();
			one.done();
			finish(blocked);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void phoenixPiercesAndStopsAtBlocks(GameTestHelper helper) {
		Arena open = new Arena(helper);
		Arena walled = new Arena(helper);
		List<LivingEntity> line = new ArrayList<>();
		for (double z : new double[] {4.0, 5.0, 12.0, 24.0, 31.0}) {
			line.add(open.cow(0.5, z));
		}
		LivingEntity beyond = open.cow(0.5, 37.0);
		LivingEntity before = walled.cow(0.5, 6.0);
		LivingEntity after = walled.cow(0.5, 11.5);
		for (BlockPos pos : BlockPos.betweenClosed(walled.base.offset(-3, 0, 9), walled.base.offset(3, 4, 9))) {
			walled.level.setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
		}
		List<BlockState> blocks = walled.blocks();
		Arena.settled(helper).thenExecute(() -> {
			open.skill(Element.FIRE);
			walled.skill(Element.FIRE);
		}).thenIdle(5).thenExecute(() -> {
						helper.assertTrue(line.get(0).getRemainingFireTicks() > 60 && line.get(0).getRemainingFireTicks() <= 80, "burns four seconds: " + line.get(0).getRemainingFireTicks());
		}).thenIdle(20).thenExecute(() -> {
			for (LivingEntity cow : line) {
				float lost = Arena.HEALTH - cow.getHealth();
				helper.assertTrue(lost >= 22.0F && lost <= 24.0F, "22 once and a little fire: " + lost);
			}
			open.lost(0.0, beyond, "beyond its range");
			helper.assertTrue(before.getHealth() < Arena.HEALTH - 21.0F, "in front of the wall");
			walled.lost(0.0, after, "behind the wall");
			helper.assertTrue(blocks.equals(walled.blocks()), "blocks unchanged");
			helper.assertTrue(open.entities(Phoenix.class).isEmpty() && walled.entities(Phoenix.class).isEmpty(), "the phoenix has ended");
			walled.done();
			finish(open);
		});
	}

	// ---- friends, rules, endings ----

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 800, batch = "friends")
	public void friendsAndPetsAreSafe(GameTestHelper helper) {
		List<Arena> arenas = new ArrayList<>();
		List<LivingEntity> friends = new ArrayList<>();
		List<LivingEntity> enemies = new ArrayList<>();
		var scoreboard = helper.getLevel().getScoreboard();
		PlayerTeam team = scoreboard.addPlayerTeam("bowteam");
		for (Element element : Element.values()) {
			Arena arena = new Arena(helper);
			Wolf wolf = arena.dummy(EntityType.WOLF, 0.0, 9.0);
			wolf.tame(arena.player);
			wolf.setOrderedToSit(true);
			wolf.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Arena.HEALTH);
			wolf.setHealth(Arena.HEALTH);
			LivingEntity mate = arena.cow(1.5, 9.0);
			scoreboard.addPlayerToTeam(arena.player.getScoreboardName(), team);
			scoreboard.addPlayerToTeam(mate.getScoreboardName(), team);
			friends.add(wolf);
			friends.add(mate);
			enemies.add(arena.cow(0.5, 11.0));
			arenas.add(arena);
		}
		Arena.settled(helper).thenExecute(() -> {
			for (Element element : Element.values()) {
				Arena arena = arenas.get(element.ordinal());
				arena.aim(0.5, 0.7, 11.0);
				arena.skill(element);
			}
		}).thenIdle(90).thenExecute(() -> {
			for (Element element : Element.values()) {
				Arena arena = arenas.get(element.ordinal());
				helper.assertTrue(friends.get(element.ordinal() * 2).getHealth() == Arena.HEALTH, element + " spares the pet");
				helper.assertTrue(friends.get(element.ordinal() * 2 + 1).getHealth() == Arena.HEALTH, element + " spares the teammate");
				helper.assertTrue(friends.get(element.ordinal() * 2).position().distanceTo(arena.at(0.0, 0.0, 9.0)) < 1.0, element + " does not move the pet: " + friends.get(element.ordinal() * 2).position().subtract(arena.at(0.0, 0.0, 9.0)));
				helper.assertTrue(enemies.get(element.ordinal()).getHealth() < Arena.HEALTH, element + " still hits the enemy");
				helper.assertTrue(arena.player.getHealth() == arena.player.getMaxHealth(), element + " never hurts the shooter");
			}
			// An ordinary arrow hurts a pet as in vanilla, but brings no element.
			Arena arena = arenas.get(Element.EARTH.ordinal());
			arena.entities(LivingEntity.class).stream().filter(e -> !(e instanceof Wolf) && e != arena.player).forEach(LivingEntity::discard);
			arena.aim(0.0, 0.5, 9.0);
			arena.shoot(Element.EARTH);
		}).thenIdle(10).thenExecute(() -> {
			LivingEntity wolf = friends.get(Element.EARTH.ordinal() * 2);
			helper.assertTrue(wolf.getHealth() < Arena.HEALTH && !wolf.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "no hit effect on the own pet");
			scoreboard.removePlayerTeam(team);
			arenas.forEach(Arena::done);
		}).thenSucceed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900, batch = "pvp")
	public void pvpRulesAreRespected(GameTestHelper helper) {
		Arena arena = new Arena(helper);
		ServerPlayer other = arena.join(new GameProfile(UUID.randomUUID(), "bowtarget"), 0.5, 8.5);
		var server = arena.level.getServer();
		var sequence = Arena.settled(helper).thenIdle(70).thenExecute(() -> {
			other.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Arena.HEALTH);
			other.setHealth(Arena.HEALTH);
			server.setPvpAllowed(false);
			arena.aim(0.5, 0.0, 8.5);
			for (Element element : Element.values()) {
				arena.shoot(element);
				arena.skill(element);
			}
		}).thenIdle(90).thenExecute(() -> {
			arena.lost(0.0, other, "PvP off");
			helper.assertTrue(other.getActiveEffects().isEmpty() && !other.isOnFire(), "PvP off: no effect");
			server.setPvpAllowed(true);
			arena.entities(ElementalArrow.class).forEach(ElementalArrow::discard);
			SkillZone.start(arena.level, arena.player, Element.WATER, arena.at(0.5, 0.1, 8.5));
		});
		sequence.thenIdle(70).thenExecute(() -> {
			arena.lost(15.0, other, "PvP on");
			other.setHealth(1.0F);
			Targets.hurt(arena.player, arena.player, other, ModRegistry.METEOR, 28.0F);
			helper.assertTrue(other.isDeadOrDying() && other.getKillCredit() == arena.player, "the shooter gets the credit");
			String message = new net.minecraft.world.damagesource.DamageSource(arena.level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
					.getHolderOrThrow(ModRegistry.METEOR), arena.player, arena.player).getLocalizedDeathMessage(other).toString();
			helper.assertTrue(message.contains("death.attack.elementalbows.meteor"), message);
			finish(arena);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
	public void skillsEndWhenTheShooterLeaves(GameTestHelper helper) {
		List<Arena> arenas = new ArrayList<>();
		List<LivingEntity> cows = new ArrayList<>();
		for (int i = 0; i < 10; i++) {
			Arena arena = new Arena(helper);
			arenas.add(arena);
			cows.add(arena.cow(0.5, 20.0));
		}
		Arena.settled(helper).thenExecute(() -> {
			for (int i = 0; i < 10; i++) {
				Arena arena = arenas.get(i);
				Element element = Element.byId(i % 5);
				if (element == Element.WIND || element == Element.FIRE) {
					arena.skill(element);
				} else {
					SkillZone.start(arena.level, arena.player, element, arena.at(0.5, 0.1, 20.0));
				}
			}
		}).thenIdle(5).thenExecute(() -> {
			for (int i = 0; i < 10; i++) {
				Arena arena = arenas.get(i);
				if (i < 5) {
					arena.leave(arena.player);
				} else {
					ServerLevel nether = arena.level.getServer().getLevel(Level.NETHER);
					arena.player.teleportTo(nether, 0.0, 100.0, 0.0, 0.0F, 0.0F);
					helper.assertTrue(arena.player.level() == nether, "went to the nether");
				}
			}
		}).thenIdle(3).thenExecute(() -> {
			for (int i = 0; i < 10; i++) {
				Arena arena = arenas.get(i);
				helper.assertTrue(arena.entities(SkillZone.class).isEmpty() && arena.entities(GaleArrow.class).isEmpty() && arena.entities(Phoenix.class).isEmpty(), i + " ended");
			}
		}).thenIdle(60).thenExecute(() -> {
			cows.forEach(cow -> helper.assertTrue(cow.getHealth() == Arena.HEALTH, "nobody is hurt afterwards"));
			arenas.forEach(Arena::done);
		}).thenSucceed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 800)
	public void skillArrowThatHitsNothingEnds(GameTestHelper helper) {
		Arena arena = new Arena(helper);
		Arena.settled(helper).thenExecute(() -> {
			arena.player.setXRot(-90.0F);
			arena.skill(Element.EARTH);
			ElementalArrow arrow = arena.entities(ElementalArrow.class).getFirst();
			// Held in the air: the time limit has to end it.
			arrow.setNoGravity(true);
			arrow.setDeltaMovement(0.0, 0.01, 0.0);
			arrow.setPos(arena.at(0.5, 30.0, 0.5));
			arena.skill(Element.WATER);
		}).thenIdle(230).thenExecute(() -> {
			helper.assertTrue(arena.entities(ElementalArrow.class).isEmpty() && arena.entities(SkillZone.class).isEmpty(), "gone");
			finish(arena);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700)
	public void skillsNeitherBreakNorLight(GameTestHelper helper) {
		List<Arena> arenas = new ArrayList<>();
		List<List<BlockState>> before = new ArrayList<>();
		BlockState[] props = {Blocks.TNT.defaultBlockState(), Blocks.DECORATED_POT.defaultBlockState(), Blocks.CANDLE.defaultBlockState(),
				Blocks.CAMPFIRE.defaultBlockState().setValue(net.minecraft.world.level.block.CampfireBlock.LIT, false), Blocks.OAK_LEAVES.defaultBlockState()};
		for (Element element : Element.values()) {
			for (BlockState prop : props) {
				Arena arena = new Arena(helper);
				for (int x = -2; x <= 3; x++) {
					for (int y = 0; y < 3; y++) {
						arena.level.setBlock(arena.base.offset(x, y, 6), y > 0 && prop.getBlock() instanceof CandleBlock ? Blocks.STONE.defaultBlockState() : prop, 2);
					}
				}
				arenas.add(arena);
			}
		}
		Arena.settled(helper).thenExecute(() -> {
			for (int i = 0; i < arenas.size(); i++) {
				Arena arena = arenas.get(i);
				before.add(arena.blocks().stream().map(state -> state.is(Blocks.OAK_LEAVES) ? Blocks.OAK_LEAVES.defaultBlockState() : state).toList());
				Element element = Element.byId(i / props.length);
				arena.aim(0.5, 0.2, 6.5);
				arena.hold(element, Enchantments.FLAME, 1);
				arena.release(element.drawTicks, true);
				helper.assertTrue(arena.entities(ElementalArrow.class).stream().noneMatch(ElementalArrow::isOnFire), "a skill arrow does not burn");
			}
		}).thenIdle(90).thenExecute(() -> {
			for (int i = 0; i < arenas.size(); i++) {
				List<BlockState> after = arenas.get(i).blocks().stream().map(state -> state.is(Blocks.OAK_LEAVES) ? Blocks.OAK_LEAVES.defaultBlockState() : state).toList();
				helper.assertTrue(before.get(i).equals(after), Element.byId(i / props.length) + " changed " + props[i % props.length]);
				helper.assertTrue(arenas.get(i).entities(net.minecraft.world.entity.item.PrimedTnt.class).isEmpty(), "no lit TNT");
			}
			arenas.forEach(Arena::done);
		}).thenSucceed();
	}
}
