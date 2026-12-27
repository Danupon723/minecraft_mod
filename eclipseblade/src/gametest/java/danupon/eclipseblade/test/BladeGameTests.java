package danupon.eclipseblade.test;

import danupon.eclipseblade.BleedDamageSource;
import danupon.eclipseblade.Bleeding;
import danupon.eclipseblade.ComboManager;
import danupon.eclipseblade.ComboStep;
import danupon.eclipseblade.ModRegistry;
import java.lang.reflect.Field;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public class BladeGameTests implements FabricGameTest {
	private static void near(GameTestHelper helper, String what, double expected, double actual) {
		helper.assertTrue(Math.abs(expected - actual) < 0.02, what + ": expected " + expected + " but was " + actual);
	}

	private static <T extends Mob> T dummy(GameTestHelper helper, EntityType<T> type, double x, double z, double health) {
		T mob = helper.spawn(type, BlockPos.ZERO);
		mob.setNoAi(true);
		mob.setNoGravity(true);
		mob.setPersistenceRequired();
		mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.max(health, 1));
		mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
		mob.setHealth((float) health);
		mob.moveTo(helper.absoluteVec(new Vec3(x, 2, z)));
		return mob;
	}

	@SuppressWarnings("removal")
	private static ServerPlayer swordsman(GameTestHelper helper, double x, double z) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setNoGravity(true);
		Vec3 position = helper.absoluteVec(new Vec3(x, 2, z));
		player.moveTo(position.x, position.y, position.z, 0.0F, 0.0F);
		player.setOnGround(true);
		player.getInventory().selected = 0;
		player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModRegistry.ECLIPSE_BLADE));
		// Mock players are not ticked, so apply the held item's attributes by hand.
		new ItemStack(ModRegistry.ECLIPSE_BLADE).forEachModifier(EquipmentSlot.MAINHAND,
				(attribute, modifier) -> player.getAttribute(attribute).addOrUpdateTransientModifier(modifier));
		return player;
	}

	private static void charge(ServerPlayer player, int ticks) {
		try {
			Field field = LivingEntity.class.getDeclaredField("attackStrengthTicker");
			field.setAccessible(true);
			field.setInt(player, ticks);
		} catch (ReflectiveOperationException e) {
			throw new RuntimeException(e);
		}
	}

	private static void hit(ServerPlayer player, LivingEntity target) {
		charge(player, 100);
		player.attack(target);
	}

	private static void done(GameTestHelper helper, ServerPlayer... players) {
		for (ServerPlayer player : players) {
			player.server.getPlayerList().remove(player);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void itemRecipeAndRegistries(GameTestHelper helper) {
		ServerPlayer player = swordsman(helper, 1, 1);
		ItemStack stack = player.getMainHandItem();
		near(helper, "total damage", 32, player.getAttributeValue(Attributes.ATTACK_DAMAGE));
		near(helper, "attack speed", 1.3, player.getAttributeValue(Attributes.ATTACK_SPEED));
		near(helper, "durability", 2500, stack.getMaxDamage());
		near(helper, "enchantability", 18, stack.getItem().getEnchantmentValue());
		helper.assertTrue(stack.has(net.minecraft.core.component.DataComponents.FIRE_RESISTANT), "fire resistant");
		helper.assertTrue(stack.getItem().isValidRepairItem(stack, new ItemStack(Items.ECHO_SHARD)), "echo shard repairs");
		helper.assertTrue(stack.is(ItemTags.SWORDS), "sword tag");
		var enchantments = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
		for (var key : java.util.List.of(Enchantments.SHARPNESS, Enchantments.LOOTING, Enchantments.SWEEPING_EDGE, Enchantments.FIRE_ASPECT, Enchantments.UNBREAKING)) {
			helper.assertTrue(enchantments.getOrThrow(key).canEnchant(stack), "enchantable with " + key.location());
		}
		var recipe = helper.getLevel().getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.parse("eclipseblade:eclipse_blade"));
		helper.assertTrue(recipe.isPresent(), "recipe loaded");
		var input = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, java.util.stream.Stream.of(
				Items.AIR, Items.ECHO_SHARD, Items.AIR, Items.AMETHYST_SHARD, Items.NETHERITE_SWORD, Items.AMETHYST_SHARD,
				Items.GOLD_BLOCK, Items.BLAZE_ROD, Items.GOLD_BLOCK).map(ItemStack::new).toList());
		var crafted = helper.getLevel().getRecipeManager()
				.getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, helper.getLevel()).orElseThrow()
				.value().assemble(input, helper.getLevel().registryAccess());
		helper.assertTrue(crafted.is(ModRegistry.ECLIPSE_BLADE), "recipe crafts the blade");
		done(helper, player);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void oneHitBleedsFiveThroughArmor(GameTestHelper helper) {
		Mob armored = dummy(helper, EntityType.ZOMBIE, 3, 3, 500);
		armored.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
		armored.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
		armored.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
		Mob attacker = dummy(helper, EntityType.PIG, 5, 5, 10);
		helper.runAfterDelay(5, () -> Bleeding.addStack(armored, attacker));
		helper.runAfterDelay(30, () -> near(helper, "after 1 second", 499, armored.getHealth()));
		helper.runAfterDelay(120, () -> {
			near(helper, "after the full 5 seconds", 495, armored.getHealth());
			helper.assertFalse(armored.hasEffect(ModRegistry.BLEEDING), "bleed ended");
			near(helper, "no knockback", 0, armored.getDeltaMovement().horizontalDistance());
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void fastRefreshKeepsRhythmAndCapsAtThree(GameTestHelper helper) {
		Mob target = dummy(helper, EntityType.COW, 3, 3, 500);
		Mob attacker = dummy(helper, EntityType.PIG, 5, 5, 10);
		for (int t = 0; t <= 98; t += 7) {
			helper.runAfterDelay(5 + t, () -> Bleeding.addStack(target, attacker));
		}
		helper.runAfterDelay(60, () -> near(helper, "stacks", 2, target.getEffect(ModRegistry.BLEEDING).getAmplifier()));
		// Five damage ticks of three stacks, although the timer was restarted 14 times.
		helper.runAfterDelay(110, () -> {
			near(helper, "damage in 5 seconds", 485, target.getHealth());
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void bleedKillsWithCredit(GameTestHelper helper) {
		ServerPlayer player = swordsman(helper, 1, 1);
		Mob target = dummy(helper, EntityType.PIG, 3, 3, 2);
		Bleeding.addStack(target, player);
		helper.runAfterDelay(50, () -> {
			helper.assertTrue(target.isDeadOrDying(), "bled to death");
			near(helper, "kill stat", 1, player.getStats().getValue(Stats.ENTITY_KILLED.get(EntityType.PIG)));
			var type = helper.getLevel().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(ModRegistry.BLEEDING_DAMAGE);
			String credited = ((TranslatableContents) new BleedDamageSource(type, player).getLocalizedDeathMessage(target).getContents()).getKey();
			helper.assertTrue(credited.equals("death.attack.eclipseblade.bleeding.player"), credited);
			done(helper, player);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void bleedTickNeverEatsSwordHit(GameTestHelper helper) {
		ServerPlayer player = swordsman(helper, 1, 1);
		Mob target = dummy(helper, EntityType.COW, 1, 3, 500);
		Bleeding.addStack(target, player);
		boolean[] hit = {false};
		int[] after = {0};
		helper.onEachTick(() -> {
			if (!hit[0] && target.getHealth() == 499) {
				hit[0] = true;
				near(helper, "bleed leaves no invulnerability", 0, target.invulnerableTime);
				hit(player, target);
				near(helper, "sword hit right after a bleed tick", 499 - 32, target.getHealth());
			} else if (hit[0] && ++after[0] == 22) {
				near(helper, "next bleed tick has two stacks", 499 - 32 - 2, target.getHealth());
				done(helper, player);
			}
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void comboDamageAndWave(GameTestHelper helper) {
		ServerPlayer player = swordsman(helper, 3, 0.5);
		Mob near = dummy(helper, EntityType.COW, 3, 2.5, 1000);
		Mob far = dummy(helper, EntityType.COW, 3, 5.5, 1000);
		Mob beside = dummy(helper, EntityType.COW, 6.5, 2.5, 1000);
		Mob behind = dummy(helper, EntityType.COW, 3, -2.5, 1000);
		float[] before = new float[1];
		ComboStep[] expected = ComboStep.values();
		double[] damage = {32, 32, 41.6};
		for (int i = 0; i < 3; i++) {
			int step = i;
			helper.runAfterDelay(5 + 21 * i, () -> {
				before[0] = near.getHealth();
				near.invulnerableTime = 0;
				hit(player, near);
				helper.assertTrue(ComboManager.currentStep(player) == expected[step], "step " + step + " was " + ComboManager.currentStep(player));
				near(helper, "damage of step " + step, damage[step], before[0] - near.getHealth());
			});
		}
		helper.runAfterDelay(47 + 16, () -> {
			near(helper, "wave damage at range (16, plus at most one bleed tick)", 1000 - 16, Math.max(far.getHealth(), 1000 - 16));
			helper.assertTrue(far.getHealth() <= 984 && far.getHealth() >= 983, "far target health " + far.getHealth());
			helper.assertTrue(far.hasEffect(ModRegistry.BLEEDING), "wave adds bleed");
			helper.assertTrue(near.getHealth() <= 1000 - 32 - 32 - 41.6 - 16, "wave also hits the smashed target: " + near.getHealth());
			near(helper, "beside", 1000, beside.getHealth());
			near(helper, "behind", 1000, behind.getHealth());
			near(helper, "owner", player.getMaxHealth(), player.getHealth());
			done(helper, player);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void waveStopsAtWall(GameTestHelper helper) {
		for (int x = 0; x < 8; x++) {
			for (int y = 1; y < 6; y++) {
				helper.setBlock(new BlockPos(x, y, 3), Blocks.STONE);
			}
		}
		ServerPlayer player = swordsman(helper, 3, 0.5);
		Mob front = dummy(helper, EntityType.COW, 3, 2, 1000);
		Mob hidden = dummy(helper, EntityType.COW, 3, 4.7, 1000);
		for (int i = 0; i < 3; i++) {
			helper.runAfterDelay(5 + 21 * i, () -> hit(player, front));
		}
		helper.runAfterDelay(70, () -> {
			helper.assertTrue(front.getHealth() < 1000 - 105.6 - 15, "front was hit by the wave");
			near(helper, "behind the wall", 1000, hidden.getHealth());
			done(helper, player);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void spamAndSlotSwitchNeverSmash(GameTestHelper helper) {
		ServerPlayer player = swordsman(helper, 3, 0.5);
		Mob target = dummy(helper, EntityType.COW, 3, 2.5, 1000);
		for (int i = 0; i < 12; i++) {
			helper.runAfterDelay(5 + 5 * i, () -> {
				charge(player, 5);
				player.attack(target);
				helper.assertTrue(ComboManager.currentStep(player) != ComboStep.SMASH, "spam reached the smash");
			});
		}
		helper.runAfterDelay(100, () -> hit(player, target));
		helper.runAfterDelay(116, () -> {
			hit(player, target);
			helper.assertTrue(ComboManager.currentStep(player) == ComboStep.SWEEP, "second step");
			player.getInventory().selected = 1;
		});
		helper.runAfterDelay(119, () -> player.getInventory().selected = 0);
		helper.runAfterDelay(132, () -> {
			hit(player, target);
			helper.assertTrue(ComboManager.currentStep(player) == ComboStep.SLASH, "switching items restarts the combo");
			done(helper, player);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = "pvp")
	public void pvpOffProtectsPlayers(GameTestHelper helper) {
		ServerPlayer player = swordsman(helper, 3, 0.5);
		ServerPlayer victim = swordsman(helper, 3, 2.5);
		victim.getAbilities().invulnerable = false;
		try {
			Field field = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			field.setAccessible(true);
			field.setInt(victim, 0);
		} catch (ReflectiveOperationException e) {
			throw new RuntimeException(e);
		}
		player.server.setPvpAllowed(false);
		for (int i = 0; i < 3; i++) {
			helper.runAfterDelay(5 + 21 * i, () -> hit(player, victim));
		}
		helper.runAfterDelay(66, () -> {
			near(helper, "PvP off", 20, victim.getHealth());
			helper.assertFalse(victim.hasEffect(ModRegistry.BLEEDING), "no bleed with PvP off");
			player.server.setPvpAllowed(true);
			victim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
			victim.setHealth(100);
			hit(player, victim);
			near(helper, "PvP on", 68, victim.getHealth());
			MobEffectInstance bleed = victim.getEffect(ModRegistry.BLEEDING);
			helper.assertTrue(bleed != null && bleed.getAmplifier() == 0, "bleeds with PvP on");
			done(helper, player, victim);
		});
	}
}
