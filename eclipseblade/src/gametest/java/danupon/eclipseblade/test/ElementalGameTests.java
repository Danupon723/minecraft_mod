package danupon.eclipseblade.test;

import danupon.eclipseblade.Balance;
import danupon.eclipseblade.ComboSwordItem;
import danupon.eclipseblade.ElementalSwordItem;
import danupon.eclipseblade.FireDragonEntity;
import danupon.eclipseblade.Imprisoned;
import danupon.eclipseblade.ModRegistry;
import java.lang.reflect.Field;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public class ElementalGameTests implements FabricGameTest {
	private static void near(GameTestHelper helper, String what, double expected, double actual) {
		helper.assertTrue(Math.abs(expected - actual) < 0.05, what + ": expected " + expected + " but was " + actual);
	}

	private static <T extends Mob> T dummy(GameTestHelper helper, EntityType<T> type, double x, double y, double z) {
		T mob = helper.spawn(type, BlockPos.ZERO);
		mob.setNoAi(true);
		mob.setNoGravity(true);
		mob.setPersistenceRequired();
		mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
		mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
		mob.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
		mob.setHealth(1000);
		mob.moveTo(helper.absoluteVec(new Vec3(x, y, z)));
		return mob;
	}

	private static Mob cow(GameTestHelper helper, double x, double z) {
		return dummy(helper, EntityType.COW, x, 2, z);
	}

	@SuppressWarnings("removal")
	private static ServerPlayer player(GameTestHelper helper, Item sword, double x, double z) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setNoGravity(true);
		Vec3 position = helper.absoluteVec(new Vec3(x, 2, z));
		player.moveTo(position.x, position.y, position.z, 0.0F, 0.0F);
		player.setOnGround(true);
		player.getInventory().selected = 0;
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(sword));
		new ItemStack(sword).forEachModifier(EquipmentSlot.MAINHAND,
				(attribute, modifier) -> player.getAttribute(attribute).addOrUpdateTransientModifier(modifier));
		return player;
	}

	private static void hit(ServerPlayer player, LivingEntity target) {
		try {
			Field field = LivingEntity.class.getDeclaredField("attackStrengthTicker");
			field.setAccessible(true);
			field.setInt(player, 100);
		} catch (ReflectiveOperationException e) {
			throw new RuntimeException(e);
		}
		target.invulnerableTime = 0;
		player.attack(target);
	}

	/** Three charged hits at ticks 5, 26 and 47; the finisher lands at 54. */
	private static void combo(GameTestHelper helper, ServerPlayer player, LivingEntity target) {
		for (int i = 0; i < 3; i++) {
			helper.runAfterDelay(5 + 21 * i, () -> hit(player, target));
		}
	}

	private static InteractionResult cast(ServerPlayer player) {
		return player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
	}

	private static boolean onCooldown(ServerPlayer player) {
		return player.getCooldowns().isOnCooldown(player.getMainHandItem().getItem());
	}

	private static void floor(GameTestHelper helper) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
	}

	private static void wall(GameTestHelper helper, int z) {
		for (int x = 0; x < 8; x++) {
			for (int y = 1; y < 7; y++) {
				helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
			}
		}
	}

	private static void survivor(ServerPlayer victim) {
		victim.getAbilities().invulnerable = false;
		victim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
		victim.setHealth(100);
		try {
			Field field = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			field.setAccessible(true);
			field.setInt(victim, 0);
		} catch (ReflectiveOperationException e) {
			throw new RuntimeException(e);
		}
	}

	private static void done(GameTestHelper helper, ServerPlayer... players) {
		for (ServerPlayer player : players) {
			player.server.getPlayerList().remove(player);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void itemsAndRecipes(GameTestHelper helper) {
		record Expected(ComboSwordItem sword, double damage, double speed, Item c, Item s, Item g, Item b) {
		}
		for (Expected e : List.of(
				new Expected(ModRegistry.EARTH_BLADE, 30, 1.2, Items.EMERALD_BLOCK, Items.MOSSY_COBBLESTONE, Items.COPPER_BLOCK, Items.BLAZE_ROD),
				new Expected(ModRegistry.FIRE_BLADE, 26, 1.6, Items.MAGMA_BLOCK, Items.FIRE_CHARGE, Items.GOLD_BLOCK, Items.BLAZE_ROD),
				new Expected(ModRegistry.WATER_BLADE, 22, 1.8, Items.HEART_OF_THE_SEA, Items.PRISMARINE_SHARD, Items.LAPIS_BLOCK, Items.BLAZE_ROD),
				new Expected(ModRegistry.WIND_BLADE, 20, 2.0, Items.WIND_CHARGE, Items.FEATHER, Items.QUARTZ_BLOCK, Items.BREEZE_ROD))) {
			ServerPlayer player = player(helper, e.sword(), 1, 1);
			ItemStack stack = player.getMainHandItem();
			String name = stack.getItem().toString();
			near(helper, name + " damage", e.damage(), player.getAttributeValue(Attributes.ATTACK_DAMAGE));
			near(helper, name + " speed", e.speed(), player.getAttributeValue(Attributes.ATTACK_SPEED));
			near(helper, name + " durability", 2300, stack.getMaxDamage());
			near(helper, name + " enchantability", 16, stack.getItem().getEnchantmentValue());
			helper.assertTrue(stack.has(DataComponents.FIRE_RESISTANT) && stack.is(ItemTags.SWORDS), name + " fire resistant and tagged");
			var input = CraftingInput.of(3, 3, java.util.stream.Stream.of(Items.AIR, e.c(), Items.AIR, e.s(), Items.NETHERITE_SWORD, e.s(), e.g(), e.b(), e.g())
					.map(ItemStack::new).toList());
			var recipe = helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel());
			helper.assertTrue(recipe.isPresent() && recipe.get().value().assemble(input, helper.getLevel().registryAccess()).is(e.sword()), name + " recipe");
			player.server.getPlayerList().remove(player);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void onHitEffects(GameTestHelper helper) {
		ServerPlayer earth = player(helper, ModRegistry.EARTH_BLADE, 1, 1);
		Mob a = cow(helper, 1, 3);
		hit(earth, a);
		near(helper, "earth damage", 970, a.getHealth());
		var slow = a.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
		helper.assertTrue(slow != null && slow.getAmplifier() == 1 && slow.getDuration() == 40, "Slowness II for 2 s: " + slow);

		ServerPlayer water = player(helper, ModRegistry.WATER_BLADE, 6, 1);
		water.setHealth(10);
		Mob b = cow(helper, 6, 3);
		hit(water, b);
		near(helper, "water damage", 978, b.getHealth());
		slow = b.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
		helper.assertTrue(slow != null && slow.getAmplifier() == 0 && slow.getDuration() == 40, "Slowness I for 2 s: " + slow);
		near(helper, "water heals 1", 11, water.getHealth());

		ServerPlayer fire = player(helper, ModRegistry.FIRE_BLADE, 1, 5);
		Mob c = cow(helper, 1, 7);
		hit(fire, c);
		near(helper, "fire damage", 974, c.getHealth());
		near(helper, "burns 5 s", 100, c.getRemainingFireTicks());

		// Same hit with and without the wind sword's extra knockback.
		double[] speed = new double[2];
		Item[] swords = {ModRegistry.EARTH_BLADE, ModRegistry.WIND_BLADE};
		for (int i = 0; i < 2; i++) {
			ServerPlayer player = player(helper, swords[i], 4 + 2 * i, 5);
			Mob target = cow(helper, 4 + 2 * i, 7);
			target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.0);
			hit(player, target);
			speed[i] = target.getDeltaMovement().z;
			player.server.getPlayerList().remove(player);
		}
		helper.assertTrue(speed[1] > speed[0] + 0.2, "wind knocks back further: " + speed[0] + " vs " + speed[1]);
		for (Mob mob : List.of(a, b, c)) {
			helper.assertFalse(mob.hasEffect(ModRegistry.BLEEDING), "elemental swords do not bleed");
		}
		done(helper, earth, water, fire);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void earthSlam(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModRegistry.EARTH_BLADE, 4, 5.5);
		Mob near = cow(helper, 4, 7.2);
		Mob behind = cow(helper, 4, 3);
		behind.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.0);
		Mob far = cow(helper, 4, 0.8);
		combo(helper, player, near);
		helper.runAfterDelay(57, () -> {
			near(helper, "direct target: 30 + 30 + 39 + 15", 1000 - 114, near.getHealth());
			near(helper, "behind", 985, behind.getHealth());
			helper.assertTrue(behind.getDeltaMovement().y > 0.3 && behind.getDeltaMovement().z < -0.2, "knocked up and away: " + behind.getDeltaMovement());
			near(helper, "out of range", 1000, far.getHealth());
			done(helper, player);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void fireRing(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModRegistry.FIRE_BLADE, 4, 4);
		Mob near = dummy(helper, EntityType.STRIDER, 4, 2, 6);
		Mob behind = dummy(helper, EntityType.STRIDER, 4, 2, 1);
		Mob burning = cow(helper, 1.5, 4);
		combo(helper, player, near);
		helper.runAfterDelay(65, () -> {
			near(helper, "direct target: 26 + 26 + 33.8 + 13", 1000 - 98.8, near.getHealth());
			near(helper, "behind, once", 987, behind.getHealth());
			helper.assertTrue(burning.getRemainingFireTicks() > 0 && burning.getRemainingFireTicks() <= 60, "burns up to 3 s: " + burning.getRemainingFireTicks());
			done(helper, player);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void waterWave(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModRegistry.WATER_BLADE, 4, 0.5);
		Mob near = cow(helper, 4, 2.5);
		Mob far = cow(helper, 4, 6);
		combo(helper, player, near);
		helper.runAfterDelay(66, () -> {
			near(helper, "direct target: 22 + 22 + 28.6 + 11", 1000 - 83.6, near.getHealth());
			near(helper, "far", 989, far.getHealth());
			helper.assertTrue(far.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "wave slows");
			helper.assertFalse(far.hasEffect(ModRegistry.BLEEDING), "wave does not bleed");
			done(helper, player);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void windBladesHitOnce(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModRegistry.WIND_BLADE, 4, 0.5);
		Mob near = cow(helper, 4, 2);
		Mob side = cow(helper, 6, 5.5);
		combo(helper, player, near);
		helper.runAfterDelay(68, () -> {
			// All three blades start on top of this target.
			near(helper, "direct target: 20 + 20 + 26 + 10", 1000 - 76, near.getHealth());
			near(helper, "the side blade reaches a target beside the line", 990, side.getHealth());
			done(helper, player);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void stoneSpears(GameTestHelper helper) {
		floor(helper);
		// One block up from z = 5 on.
		for (int x = 0; x < 8; x++) {
			for (int z = 5; z < 8; z++) {
				helper.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
			}
		}
		ServerPlayer player = player(helper, ModRegistry.EARTH_BLADE, 4.5, 0.5);
		Mob first = cow(helper, 4.5, 3);
		first.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.0);
		Mob second = dummy(helper, EntityType.COW, 4.5, 3, 6.5);
		Mob beside = cow(helper, 1, 3);
		Wolf pet = dummy(helper, EntityType.WOLF, 4.5, 2, 2);
		pet.tame(player);
		pet.setHealth(20);
		helper.runAfterDelay(5, () -> {
			helper.assertTrue(cast(player).consumesAction() && onCooldown(player), "cast");
			helper.assertTrue(cast(player) == InteractionResult.PASS, "no second cast during the cooldown");
		});
		helper.runAfterDelay(9, () -> helper.assertTrue(first.getDeltaMovement().y > 0.2, "small knock-up " + first.getDeltaMovement()));
		helper.runAfterDelay(20, () -> {
			near(helper, "first, once", 980, first.getHealth());
			near(helper, "on the step", 980, second.getHealth());
			near(helper, "beside", 1000, beside.getHealth());
			near(helper, "own pet", 20, pet.getHealth());
			near(helper, "owner", player.getMaxHealth(), player.getHealth());
			for (int z = 1; z < 5; z++) {
				helper.assertBlockPresent(Blocks.AIR, new BlockPos(4, 2, z));
			}
		});
		helper.runAfterDelay(60, () -> {
			helper.assertEntityNotPresent(ModRegistry.STONE_SPIKE);
			done(helper, player);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void fireDragon(GameTestHelper helper) {
		floor(helper);
		wall(helper, 7);
		ServerPlayer player = player(helper, ModRegistry.FIRE_BLADE, 4.5, 0.5);
		Mob target = cow(helper, 4.5, 5);
		Mob beside = cow(helper, 2, 5);
		Mob outside = cow(helper, 4.5, 0.2);
		outside.moveTo(helper.absoluteVec(new Vec3(7.5, 2, 1)));
		helper.runAfterDelay(5, () -> helper.assertTrue(cast(player).consumesAction() && onCooldown(player), "cast"));
		// Vanilla burns for 1 as soon as an entity is ignited, on top of the 24.
		helper.runAfterDelay(14, () -> {
			near(helper, "target", 975, target.getHealth());
			near(helper, "beside", 975, beside.getHealth());
			near(helper, "outside the radius", 1000, outside.getHealth());
			near(helper, "owner", player.getMaxHealth(), player.getHealth());
			helper.assertTrue(target.getRemainingFireTicks() > 60 && target.getRemainingFireTicks() <= 80, "burns 4 s: " + target.getRemainingFireTicks());
			helper.assertEntityNotPresent(ModRegistry.FIRE_DRAGON);
			for (int x = 0; x < 8; x++) {
				for (int z = 0; z < 8; z++) {
					helper.assertBlockPresent(Blocks.STONE, new BlockPos(x, 1, z));
					if (z < 7) {
						helper.assertBlockPresent(Blocks.AIR, new BlockPos(x, 2, z));
					}
				}
			}
			done(helper, player);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void fireDragonRange(GameTestHelper helper) {
		// Test areas have an invisible ceiling.
		for (int x = 3; x <= 5; x++) {
			for (int y = 7; y <= 10; y++) {
				for (int z = 3; z <= 5; z++) {
					helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
				}
			}
		}
		ServerPlayer player = player(helper, ModRegistry.FIRE_BLADE, 4.5, 4.5);
		player.setXRot(-90);
		cast(player);
		FireDragonEntity[] dragon = new FireDragonEntity[1];
		for (Entity entity : helper.getLevel().getAllEntities()) {
			if (entity instanceof FireDragonEntity found && found.getOwner() == player) {
				dragon[0] = found;
			}
		}
		double start = dragon[0].getY();
		helper.runAfterDelay(28, () -> helper.assertTrue(dragon[0].isAlive() && dragon[0].getY() > start + 25, "still flying at " + (dragon[0].getY() - start)));
		helper.runAfterDelay(36, () -> {
			helper.assertTrue(dragon[0].isRemoved() && dragon[0].getY() <= start + 32.1, "gone after 32 blocks, was at " + (dragon[0].getY() - start));
			done(helper, player);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void waterPrisonHolds(GameTestHelper helper) {
		floor(helper);
		ServerPlayer player = player(helper, ModRegistry.WATER_BLADE, 4.5, 0.5);
		Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(4, 2, 4));
		zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
		zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
		zombie.getAttribute(Attributes.ARMOR).setBaseValue(0);
		zombie.setHealth(1000);
		Mob victim = dummy(helper, EntityType.VILLAGER, 4.5, 2, 5.6);
		Vec3[] held = new Vec3[1];
		float[] victimHealth = new float[1];
		helper.runAfterDelay(5, () -> {
			player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, zombie.getEyePosition());
			helper.assertTrue(cast(player).consumesAction() && onCooldown(player), "cast");
			helper.assertTrue(Imprisoned.isHeld(zombie), "held");
			helper.assertEntityPresent(ModRegistry.WATER_PRISON);
			zombie.setTarget(victim);
			held[0] = zombie.position();
			victimHealth[0] = victim.getHealth();
		});
		helper.runAfterDelay(30, () -> {
			float before = zombie.getHealth();
			hit(player, zombie);
			// The helmet takes a little off.
			helper.assertTrue(before - zombie.getHealth() > 18, "takes normal damage: " + (before - zombie.getHealth()));
		});
		helper.runAfterDelay(62, () -> {
			helper.assertTrue(zombie.position().distanceTo(held[0]) < 0.35, "did not move: " + zombie.position().distanceTo(held[0]));
			near(helper, "did not attack", victimHealth[0], victim.getHealth());
			helper.assertTrue(Imprisoned.isHeld(zombie), "still held shortly before 3 s");
		});
		helper.runAfterDelay(68, () -> {
			helper.assertFalse(Imprisoned.isHeld(zombie), "released after 3 s");
			helper.assertEntityNotPresent(ModRegistry.WATER_PRISON);
			zombie.setTarget(victim);
		});
		helper.runAfterDelay(130, () -> {
			helper.assertTrue(victim.getHealth() < victimHealth[0], "attacks again after release");
			done(helper, player);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void waterPrisonNoTargetAndBosses(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModRegistry.WATER_BLADE, 4, 0.5);
		player.setXRot(-60);
		helper.assertFalse(cast(player).consumesAction(), "nothing to hold");
		helper.assertFalse(onCooldown(player), "no cooldown without a target");
		player.setXRot(0);
		for (EntityType<? extends Mob> type : List.of(EntityType.WITHER, EntityType.WARDEN, EntityType.ELDER_GUARDIAN, EntityType.ENDER_DRAGON)) {
			Mob boss = helper.spawn(type, BlockPos.ZERO);
			boss.setNoAi(true);
			boss.setNoGravity(true);
			boss.moveTo(helper.absoluteVec(new Vec3(4, 2, 6)));
			if (type != EntityType.ENDER_DRAGON) {
				player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, boss.getBoundingBox().getCenter());
				player.getCooldowns().removeCooldown(ModRegistry.WATER_BLADE);
				helper.assertTrue(cast(player).consumesAction() && onCooldown(player), "cast at " + type);
				var slow = boss.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
				helper.assertTrue(slow != null && slow.getAmplifier() == 2 && slow.getDuration() == 60, "Slowness III on " + type + ": " + slow);
				helper.assertFalse(Imprisoned.isHeld(boss), type + " is not held");
			} else {
				helper.assertTrue(type.is(ModRegistry.WATER_PRISON_IMMUNE), "dragon is exempt");
			}
			boss.discard();
		}
		done(helper, player);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void galeStep(GameTestHelper helper) {
		floor(helper);
		wall(helper, 5);
		ServerPlayer player = player(helper, ModRegistry.WIND_BLADE, 4.5, 0.5);
		Mob first = cow(helper, 4.5, 2.2);
		Mob second = cow(helper, 4.5, 4.3);
		Mob beside = cow(helper, 1.5, 3);
		Mob hidden = cow(helper, 4.5, 6.6);
		player.fallDistance = 30;
		helper.assertTrue(cast(player).consumesAction() && onCooldown(player), "cast");
		near(helper, "fall reset", 0, player.fallDistance);
		helper.assertTrue(player.isIgnoringFallDamageFromCurrentImpulse(), "the dash itself causes no fall damage");
		helper.runAfterDelay(12, () -> {
			near(helper, "first, once", 986, first.getHealth());
			near(helper, "second, once", 986, second.getHealth());
			near(helper, "beside", 1000, beside.getHealth());
			near(helper, "behind the wall", 1000, hidden.getHealth());
			near(helper, "owner", player.getMaxHealth(), player.getHealth());
			done(helper, player);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void galeStepAgainstWallCostsNothing(GameTestHelper helper) {
		wall(helper, 2);
		ServerPlayer player = player(helper, ModRegistry.WIND_BLADE, 4.5, 1.6);
		helper.assertFalse(cast(player).consumesAction() || onCooldown(player), "no room, no cooldown");
		done(helper, player);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void matchingArmorShortensCooldown(GameTestHelper helper) {
		ServerPlayer player = player(helper, ModRegistry.EARTH_BLADE, 4, 4);
		ElementalSwordItem earth = ModRegistry.EARTH_BLADE;
		EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
		String[] pieces = {"helmet", "chestplate", "leggings", "boots"};
		for (int i = 0; i < 4; i++) {
			near(helper, "with " + i + " pieces", 240, earth.skillCooldown(player));
			player.setItemSlot(slots[i], new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("eclipsearmor:earth_" + pieces[i]))));
		}
		near(helper, "full set", 180, earth.skillCooldown(player));
		near(helper, "other element", Balance.FIRE_DRAGON_COOLDOWN, ModRegistry.FIRE_BLADE.skillCooldown(player));
		done(helper, player);
	}

	/** In a batch of its own, because PvP is a server-wide switch. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = "pvp_skills")
	public void skillsRespectPvp(GameTestHelper helper) {
		floor(helper);
		wall(helper, 7);
		ServerPlayer player = player(helper, ModRegistry.EARTH_BLADE, 4.5, 0.5);
		ServerPlayer victim = player(helper, Items.STICK, 4.5, 3.5);
		survivor(victim);
		player.server.setPvpAllowed(false);
		Item[] swords = {ModRegistry.EARTH_BLADE, ModRegistry.FIRE_BLADE, ModRegistry.WATER_BLADE, ModRegistry.WIND_BLADE};
		double[] damage = {20, 24, 0, 14};
		for (int round = 0; round < 2; round++) {
			boolean pvp = round == 1;
			for (int i = 0; i < 4; i++) {
				int skill = i;
				int at = 5 + (round * 4 + i) * 20;
				helper.runAfterDelay(at, () -> {
					player.server.setPvpAllowed(pvp);
					victim.setHealth(100);
					victim.clearFire();
					player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(swords[skill]));
					player.getCooldowns().removeCooldown(swords[skill]);
					cast(player);
				});
				helper.runAfterDelay(at + 14, () -> {
					near(helper, swords[skill] + " with PvP " + pvp, pvp ? 100 - damage[skill] : 100, victim.getHealth());
					if (skill == 2) {
						helper.assertTrue(Imprisoned.isHeld(victim) == pvp, "prison with PvP " + pvp);
						near(helper, "cooldown", pvp ? 1 : 0, onCooldown(player) ? 1 : 0);
						victim.removeEffect(ModRegistry.IMPRISONED);
					}
				});
			}
		}
		helper.runAfterDelay(170, () -> {
			player.server.setPvpAllowed(true);
			done(helper, player, victim);
		});
	}
}
