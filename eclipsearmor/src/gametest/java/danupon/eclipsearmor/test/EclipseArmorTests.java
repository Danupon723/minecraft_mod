package danupon.eclipsearmor.test;

import com.mojang.authlib.GameProfile;
import danupon.eclipsearmor.Element;
import danupon.eclipsearmor.HitEffects;
import danupon.eclipsearmor.ModItems;
import danupon.eclipsearmor.SetBonus;
import danupon.eclipsearmor.Skills;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public class EclipseArmorTests implements FabricGameTest {
	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final int READY = 65; // Players cannot be hurt for 60 ticks after joining.

	// ---- helpers ----

	private static ServerPlayer join(GameTestHelper helper, GameProfile profile) {
		MinecraftServer server = helper.getLevel().getServer();
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
		ServerPlayer player = new ServerPlayer(server, helper.getLevel(), profile, cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		server.getPlayerList().placeNewPlayer(connection, player, cookie);
		player.setGameMode(GameType.SURVIVAL);
		return player;
	}

	private static ServerPlayer player(GameTestHelper helper, Element set) {
		UUID id = UUID.randomUUID();
		ServerPlayer player = join(helper, new GameProfile(id, "t" + id.toString().substring(0, 8)));
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(x, 0, z, Blocks.STONE);
			}
		}
		Vec3 pos = helper.absoluteVec(new Vec3(4, 1, 1.5));
		player.teleportTo(helper.getLevel(), pos.x, pos.y, pos.z, 0, 0);
		if (set != null) {
			wear(player, set);
			SetBonus.tick(player);
			player.setHealth(player.getMaxHealth());
		}
		return player;
	}

	private static void wear(ServerPlayer player, Element set) {
		for (int i = 0; i < SLOTS.length; i++) {
			player.setItemSlot(SLOTS[i], set == null ? ItemStack.EMPTY : new ItemStack(ModItems.get(set, ModItems.TYPES[i])));
		}
	}

	private static Husk husk(GameTestHelper helper, double x, double z) {
		return helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(x, 1, z));
	}

	private static boolean hit(ServerPlayer player, LivingEntity attacker, float amount) {
		player.invulnerableTime = 0;
		return player.hurt(player.damageSources().mobAttack(attacker), amount);
	}

	private static void leave(ServerPlayer... players) {
		for (ServerPlayer player : players) {
			player.server.getPlayerList().remove(player);
		}
	}

	private static void near(GameTestHelper helper, double expected, double actual, String what) {
		helper.assertTrue(Math.abs(expected - actual) < 0.02, what + ": expected " + expected + " but was " + actual);
	}

	private static int pillarsNear(ServerPlayer player) {
		return player.serverLevel().getEntities(EntityType.BLOCK_DISPLAY, e -> e.distanceTo(player) < 8).size();
	}

	private static boolean swordMod() {
		return FabricLoader.getInstance().isModLoaded("eclipseblade");
	}

	// ---- loading, items ----

	@GameTest(template = EMPTY_STRUCTURE, batch = "load")
	public void loadsOnDedicatedServer(GameTestHelper helper) {
		helper.assertTrue(FabricLoader.getInstance().getEnvironmentType() == EnvType.SERVER, "expected the server environment");
		boolean clientClasses;
		try {
			Class.forName("net.minecraft.client.Minecraft", false, EclipseArmorTests.class.getClassLoader());
			clientClasses = true;
		} catch (ClassNotFoundException | RuntimeException | LinkageError e) {
			clientClasses = false;
		}
		helper.assertTrue(!clientClasses, "client classes are on the classpath, the test proves nothing");
		System.out.println("[eclipsearmor test] environment=SERVER, client classes absent, sword mod loaded=" + swordMod());
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "items")
	public void itemsRecipesAndTags(GameTestHelper helper) {
		int[] protection = {3, 8, 6, 3};
		for (Element element : Element.values()) {
			for (int i = 0; i < 4; i++) {
				ArmorItem item = (ArmorItem) ModItems.get(element, ModItems.TYPES[i]);
				ItemStack stack = new ItemStack(item);
				ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
				helper.assertTrue(item.getDefense() == protection[i] && item.getToughness() == 3, id + " protection");
				near(helper, 0.1, item.getMaterial().value().knockbackResistance(), id + " knockback resistance");
				helper.assertTrue(stack.getMaxDamage() == ModItems.TYPES[i].getDurability(40), id + " durability");
				helper.assertTrue(item.getEnchantmentValue() == 18, id + " enchantability");
				helper.assertTrue(stack.has(net.minecraft.core.component.DataComponents.FIRE_RESISTANT), id + " fire resistance");
				helper.assertTrue(item.isValidRepairItem(stack, new ItemStack(element.repairItem.get())), id + " repair item");
				var recipe = helper.getLevel().getRecipeManager().byKey(id);
				helper.assertTrue(recipe.isPresent() && recipe.get().value().getResultItem(helper.getLevel().registryAccess()).is(item), id + " recipe");
				helper.assertTrue(recipe.get().value().getIngredients().stream().anyMatch(in -> in.test(new ItemStack(element.repairItem.get()))), id + " recipe centre material");
				var tag = new net.minecraft.tags.TagKey[] {ItemTags.HEAD_ARMOR, ItemTags.CHEST_ARMOR, ItemTags.LEG_ARMOR, ItemTags.FOOT_ARMOR}[i];
				helper.assertTrue(stack.is((net.minecraft.tags.TagKey<Item>) tag), id + " tag");
			}
		}
		helper.succeed();
	}

	// ---- health ----

	@GameTest(template = EMPTY_STRUCTURE, batch = "health")
	public void healthKeepsRatio(GameTestHelper helper) {
		int[] bonus = {120, 110, 100, 115, 105};
		ServerPlayer player = player(helper, null);
		for (Element element : Element.values()) {
			player.setHealth(10);
			wear(player, element);
			SetBonus.tick(player);
			near(helper, 20 + bonus[element.ordinal()], player.getMaxHealth(), element + " max health");
			near(helper, player.getMaxHealth() / 2, player.getHealth(), element + " health after putting on");
			// Swapping back and forth must not heal.
			for (int i = 0; i < 50; i++) {
				wear(player, i % 2 == 0 ? null : element);
				SetBonus.tick(player);
			}
			wear(player, null);
			SetBonus.tick(player);
			near(helper, 20, player.getMaxHealth(), element + " max health after taking off");
			near(helper, 10, player.getHealth(), element + " health after swapping 50 times");
		}
		// Three pieces, or a mixed set, give nothing.
		wear(player, Element.FIRE);
		player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.get(Element.EARTH, ArmorItem.Type.HELMET)));
		SetBonus.tick(player);
		near(helper, 20, player.getMaxHealth(), "mixed set");
		leave(player);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "relog")
	public void survivesRelog(GameTestHelper helper) {
		ServerPlayer player = player(helper, Element.EARTH);
		GameProfile profile = player.getGameProfile();
		player.setHealth(97);
		helper.assertTrue(Skills.tryUse(player), "skill should start");
		player.getAttribute(Attributes.MAX_HEALTH).addPermanentModifier(new AttributeModifier(
				ResourceLocation.fromNamespaceAndPath("eclipsearmor", "old_version"), 7, AttributeModifier.Operation.ADD_VALUE));
		leave(player);
		ServerPlayer again = join(helper, profile);
		helper.assertTrue(again != player, "a new player object is expected");
		near(helper, 97, again.getHealth(), "health right after relog");
		helper.assertTrue(Skills.cooldownLeft(again) > 380, "cooldown must survive relog, left " + Skills.cooldownLeft(again));
		SetBonus.tick(again);
		near(helper, 140, again.getMaxHealth(), "stale modifier must be cleaned up");
		near(helper, 97.0 / 147 * 140, again.getHealth(), "ratio after clean up");
		leave(again);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "respawn")
	public void deathWithKeepInventoryAndEndReturn(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		GameRules.BooleanValue keep = helper.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
		keep.set(true, server);
		ServerPlayer player = player(helper, Element.WATER);
		helper.assertTrue(Skills.tryUse(player), "skill should start");
		player.kill();
		helper.assertTrue(player.isDeadOrDying(), "player should be dead");
		ServerPlayer respawned = server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
		keep.set(false, server);
		SetBonus.tick(respawned);
		near(helper, 130, respawned.getMaxHealth(), "max health after death");
		near(helper, 130, respawned.getHealth(), "health after death");
		helper.assertTrue(Skills.cooldownLeft(respawned) > 0, "cooldown must survive death");
		respawned.setHealth(77);
		ServerPlayer returned = server.getPlayerList().respawn(respawned, true, Entity.RemovalReason.CHANGED_DIMENSION);
		SetBonus.tick(returned);
		near(helper, 77, returned.getHealth(), "health after coming back from the End");
		leave(returned);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "regen")
	public void naturalRegenerationScales(GameTestHelper helper) {
		ServerPlayer player = player(helper, Element.EARTH);
		player.setHealth(50);
		player.getFoodData().setFoodLevel(20);
		player.getFoodData().setSaturation(0);
		for (int i = 0; i < 80; i++) {
			player.getFoodData().tick(player);
		}
		near(helper, 57, player.getHealth(), "one natural heal with 140 max health");
		wear(player, null);
		SetBonus.tick(player);
		player.setHealth(10);
		for (int i = 0; i < 80; i++) {
			player.getFoodData().tick(player);
		}
		near(helper, 11, player.getHealth(), "one natural heal without a set");
		leave(player);
		helper.succeed();
	}

	// ---- hit effects ----

	@GameTest(template = EMPTY_STRUCTURE, batch = "hit_earth", timeoutTicks = 400)
	public void earthShield(GameTestHelper helper) {
		ServerPlayer player = player(helper, Element.EARTH);
		Husk husk = husk(helper, 4, 4);
		helper.runAfterDelay(READY, () -> {
			int hits = 0;
			while (player.getAbsorptionAmount() == 0 && hits++ < 200) {
				player.setHealth(140);
				hit(player, husk, 1);
			}
			near(helper, SetBonus.SHIELD_POINTS, player.getAbsorptionAmount(), "shield points");
			for (int i = 0; i < 60; i++) {
				player.setHealth(140);
				float before = player.getAbsorptionAmount();
				hit(player, husk, 0.5F);
				helper.assertTrue(player.getAbsorptionAmount() <= before, "shield must not stack or refill");
			}
			player.setAbsorptionAmount(5);
			helper.runAfterDelay(SetBonus.SHIELD_TICKS - 10, () -> near(helper, 5, player.getAbsorptionAmount(), "shield before 8 s"));
			helper.runAfterDelay(SetBonus.SHIELD_TICKS + 3, () -> {
				near(helper, 0, player.getAbsorptionAmount(), "shield after 8 s");
				near(helper, 0, player.getMaxAbsorption(), "max absorption after 8 s");
				leave(player);
				helper.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "hit_water", timeoutTicks = 200)
	public void waterSlowsAndHealsOncePerSecond(GameTestHelper helper) {
		ServerPlayer player = player(helper, Element.WATER);
		Husk[] husks = {husk(helper, 4, 4), husk(helper, 5, 4), husk(helper, 3, 4)};
		helper.runAfterDelay(READY, () -> {
			player.setHealth(50);
			float lost = 0;
			for (Husk husk : husks) {
				float before = player.getHealth();
				hit(player, husk, 4);
				lost = Math.max(lost, before - player.getHealth());
				MobEffectInstance slow = husk.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
				helper.assertTrue(slow != null && slow.getDuration() == 60, "attacker should be slowed for 3 s");
			}
			near(helper, 50 - lost * 3 + 2, player.getHealth(), "three attackers, one heal");
			float after = player.getHealth();
			float perHit = lost;
			helper.runAfterDelay(21, () -> {
				hit(player, husks[0], 4);
				near(helper, after - perHit + 2, player.getHealth(), "heals again after a second");
				leave(player);
				helper.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "hit_wind", timeoutTicks = 200)
	public void windKnocksBackAndDodges(GameTestHelper helper) {
		ServerPlayer player = player(helper, Element.WIND);
		Husk husk = husk(helper, 4, 4);
		husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
		helper.runAfterDelay(READY, () -> {
			husk.setDeltaMovement(Vec3.ZERO);
			hit(player, husk, 1);
			helper.assertTrue(husk.getDeltaMovement().z > 0.3, "attacker should fly away, motion " + husk.getDeltaMovement());
			int dodged = 0;
			for (int i = 0; i < 1000; i++) {
				wear(player, Element.WIND); // 1000 hits would break the armor.
				player.setHealth(120);
				if (!hit(player, husk, 5)) {
					dodged++;
					near(helper, 120, player.getHealth(), "a dodged hit deals nothing");
				}
			}
			helper.assertTrue(dodged > 140 && dodged < 260, "about 20% should be dodged, was " + dodged + " of 1000");
			// Damage without a living attacker is never dodged.
			for (int i = 0; i < 100; i++) {
				player.setHealth(120);
				player.invulnerableTime = 0;
				helper.assertTrue(player.hurt(player.damageSources().cactus(), 1), "cactus must not be dodged");
			}
			leave(player);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "hit_fire", timeoutTicks = 200)
	public void fireBurnsAttacker(GameTestHelper helper) {
		ServerPlayer player = player(helper, Element.FIRE);
		Husk husk = husk(helper, 4, 4);
		helper.runAfterDelay(READY, () -> {
			hit(player, husk, 1);
			helper.assertTrue(husk.getRemainingFireTicks() == 80, "attacker should burn 4 s, ticks " + husk.getRemainingFireTicks());
			// An incomplete set does nothing.
			husk.clearFire();
			player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
			hit(player, husk, 1);
			helper.assertTrue(husk.getRemainingFireTicks() <= 0, "three pieces must not burn the attacker");
			// The player's own thorns-like and self damage do not trigger anything.
			wear(player, Element.FIRE);
			player.invulnerableTime = 0;
			player.hurt(player.damageSources().thorns(husk), 1);
			helper.assertTrue(husk.getRemainingFireTicks() <= 0, "thorns must not trigger hit effects");
			player.invulnerableTime = 0;
			player.hurt(player.damageSources().playerAttack(player), 1);
			helper.assertTrue(player.getRemainingFireTicks() <= 0, "own damage must not trigger hit effects");
			leave(player);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "hit_eclipse", timeoutTicks = 300)
	public void eclipseBleeds(GameTestHelper helper) {
		ServerPlayer player = player(helper, Element.ECLIPSE);
		Husk husk = husk(helper, 4, 4);
		husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
		husk.setHealth(1000);
		helper.runAfterDelay(READY, () -> {
			hit(player, husk, 1);
			var effect = BuiltInRegistries.MOB_EFFECT.getHolder(HitEffects.BLEEDING_ID);
			helper.assertTrue(effect.isPresent() == swordMod(), "bleeding is registered exactly when the sword mod is there");
			if (effect.isEmpty()) {
				helper.assertTrue(husk.getActiveEffects().isEmpty(), "without the sword mod nothing is applied");
				leave(player);
				helper.succeed();
				return;
			}
			Holder<MobEffect> bleeding = effect.get();
			helper.assertTrue(husk.hasEffect(bleeding) && husk.getEffect(bleeding).getAmplifier() == 0, "first hit: one stack");
			hit(player, husk, 1);
			helper.assertTrue(husk.getEffect(bleeding).getAmplifier() == 0, "no second stack within 3 s");
			helper.runAfterDelay(HitEffects.BLEED_INTERVAL + 1, () -> {
				hit(player, husk, 1);
				helper.assertTrue(husk.getEffect(bleeding).getAmplifier() == 1, "second stack after 3 s");
				helper.assertTrue(husk.getHealth() < 1000, "the sword mod's bleed should have hurt the attacker");
				helper.assertTrue(husk.getKillCredit() == player, "bleed damage should be credited to the wearer");
				leave(player);
				helper.succeed();
			});
		});
	}

	// ---- skills ----

	@GameTest(template = EMPTY_STRUCTURE, batch = "skill_earth", timeoutTicks = 200)
	public void earthSkill(GameTestHelper helper) {
		ServerPlayer player = player(helper, Element.EARTH);
		Husk near = husk(helper, 4, 5);
		Husk far = husk(helper, 4, 7.4);
		Wolf pet = helper.spawnWithNoFreeWill(EntityType.WOLF, new Vec3(5, 1, 2));
		pet.tame(player);
		helper.assertTrue(Skills.tryUse(player), "skill should start");
		helper.assertTrue(near.getDeltaMovement().y > 0.8, "near enemy thrown up");
		helper.assertTrue(near.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getDuration() == 80, "slowed for 4 s");
		helper.assertTrue(far.getDeltaMovement().y < 0.1 && !far.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "5.9 blocks away is out of range");
		helper.assertTrue(pet.getDeltaMovement().y < 0.1 && !pet.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "own pet is safe");
		helper.runAfterDelay(8, () -> {
			int pillars = pillarsNear(player);
			helper.assertTrue(pillars >= 5, "pillars should be up, found " + pillars);
		});
		helper.runAfterDelay(60, () -> {
			helper.assertTrue(pillarsNear(player) == 0, "pillars must be gone, found " + pillarsNear(player));
			for (int x = 0; x < 8; x++) {
				for (int z = 0; z < 8; z++) {
					helper.assertBlockPresent(Blocks.STONE, x, 0, z);
					helper.assertBlockPresent(Blocks.AIR, x, 1, z);
				}
			}
			leave(player);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "skill_water", timeoutTicks = 200)
	public void waterSkill(GameTestHelper helper) {
		ServerPlayer player = player(helper, Element.WATER); // Looks towards +z.
		player.setHealth(50);
		Husk front = husk(helper, 4, 6);
		Husk behind = husk(helper, 4, 0.5);
		Vec3 behindAt = behind.position();
		double frontZ = front.getZ();
		helper.assertTrue(Skills.tryUse(player), "skill should start");
		near(helper, 58, player.getHealth(), "heals 8");
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(front.getZ() > frontZ + 1.5, "enemy in front pushed away, moved " + (front.getZ() - frontZ));
			helper.assertTrue(behind.position().distanceTo(behindAt) < 0.3, "enemy behind is untouched");
			leave(player);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "skill_wind", timeoutTicks = 200)
	public void windSkill(GameTestHelper helper) {
		ServerPlayer player = player(helper, Element.WIND);
		Husk husk = husk(helper, 4, 7.5);
		double start = husk.distanceTo(player);
		double floor = husk.getY();
		helper.assertTrue(Skills.tryUse(player), "skill should start");
		helper.runAfterDelay(18, () -> helper.assertTrue(husk.distanceTo(player) < start - 2.5, "pulled in, distance " + husk.distanceTo(player)));
		helper.runAfterDelay(28, () -> {
			helper.assertTrue(husk.getY() > floor + 2, "thrown up, height " + (husk.getY() - floor));
			leave(player);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "skill_fire", timeoutTicks = 200)
	public void fireSkill(GameTestHelper helper) {
		ServerPlayer player = player(helper, Element.FIRE);
		Husk near = husk(helper, 4, 5);
		Husk far = husk(helper, 4, 7.4);
		for (Husk husk : new Husk[] {near, far}) {
			husk.getAttribute(Attributes.ARMOR).setBaseValue(0);
			husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
			husk.setHealth(100);
		}
		float own = player.getHealth();
		helper.assertTrue(Skills.tryUse(player), "skill should start");
		helper.runAfterDelay(20, () -> {
			near(helper, 80, near.getHealth(), "exactly one hit of 20");
			near(helper, 100, far.getHealth(), "5.9 blocks away is out of range");
			near(helper, own, player.getHealth(), "the user is safe");
			for (int x = 0; x < 8; x++) {
				for (int z = 0; z < 8; z++) {
					helper.assertBlockPresent(Blocks.AIR, x, 1, z);
				}
			}
			leave(player);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "skill_eclipse", timeoutTicks = 300)
	public void eclipseSkill(GameTestHelper helper) {
		ServerPlayer player = player(helper, Element.ECLIPSE);
		Husk husk = husk(helper, 4, 4);
		husk.getAttribute(Attributes.ARMOR).setBaseValue(0);
		husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
		husk.setHealth(100);
		helper.runAfterDelay(READY, () -> {
			husk.setTarget(player);
			helper.assertTrue(husk.canAttack(player), "the player is a target before the skill");
			helper.assertTrue(Skills.tryUse(player), "skill should start");
			helper.assertTrue(player.isInvisible() && Skills.isInShadow(player), "invisible");
			helper.assertTrue(husk.getTarget() == null && !husk.canAttack(player), "mobs lose the player");
			player.doTick(); // Vanilla recomputes invisibility here.
			player.addEffect(new MobEffectInstance(MobEffects.LUCK, 5));
			player.doTick();
			helper.assertTrue(player.isInvisible(), "still invisible after potion updates");
			husk.hurt(player.damageSources().playerAttack(player), 10);
			near(helper, 85, husk.getHealth(), "first hit deals +50%");
			helper.assertTrue(!Skills.isInShadow(player) && !player.isInvisible(), "the hit ends the shadow");
			husk.invulnerableTime = 0;
			husk.hurt(player.damageSources().playerAttack(player), 10);
			near(helper, 75, husk.getHealth(), "second hit is normal");
			helper.assertTrue(husk.canAttack(player), "visible to mobs again");
			leave(player);

			ServerPlayer other = player(helper, Element.ECLIPSE);
			helper.assertTrue(Skills.tryUse(other), "skill should start");
			helper.runAfterDelay(70, () -> helper.assertTrue(other.isInvisible(), "invisible until 4 s"));
			helper.runAfterDelay(Skills.SHADOW_TICKS + 3, () -> {
				helper.assertTrue(!other.isInvisible(), "visible after 4 s");
				leave(other);
				helper.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "cooldown", timeoutTicks = 700)
	public void cooldownRules(GameTestHelper helper) {
		int[] seconds = {20, 25, 18, 22, 30};
		for (Element element : Element.values()) {
			helper.assertTrue(element.cooldownTicks(false) == seconds[element.ordinal()] * 20, element + " cooldown");
			helper.assertTrue(element.cooldownTicks(true) == seconds[element.ordinal()] * 15, element + " cooldown with sword");
		}
		ServerPlayer nobody = player(helper, null);
		helper.assertTrue(!Skills.tryUse(nobody), "no set, no skill");
		leave(nobody);

		ServerPlayer player = player(helper, Element.WIND);
		helper.assertTrue(Skills.tryUse(player), "first use");
		helper.assertTrue(!Skills.tryUse(player), "blocked by the cooldown");
		wear(player, Element.EARTH);
		SetBonus.tick(player);
		helper.assertTrue(!Skills.tryUse(player), "swapping sets does not reset it");
		helper.runAfterDelay(355, () -> helper.assertTrue(!Skills.tryUse(player), "still blocked just before 18 s"));
		helper.runAfterDelay(362, () -> {
			helper.assertTrue(Skills.tryUse(player), "ready after 18 s");
			leave(player);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "sword")
	public void matchingSwordShortensCooldown(GameTestHelper helper) {
		int tested = 0;
		for (Element element : Element.values()) {
			String name = element == Element.ECLIPSE ? "eclipse_blade" : element.id + "_blade";
			var sword = BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("eclipseblade", name));
			if (sword.isPresent()) {
				ServerPlayer player = player(helper, element);
				player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(sword.get()));
				helper.assertTrue(Skills.tryUse(player), "skill should start");
				helper.assertTrue(Skills.cooldownLeft(player) == element.cooldownTicks * 3 / 4, name + " should shorten the cooldown, left " + Skills.cooldownLeft(player));
				leave(player);
				tested++;
			}
		}
		ServerPlayer player = player(helper, Element.FIRE);
		player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
		Skills.tryUse(player);
		helper.assertTrue(Skills.cooldownLeft(player) == Element.FIRE.cooldownTicks, "other swords change nothing");
		leave(player);
		System.out.println("[eclipsearmor test] matching swords found and tested: " + tested);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "pvp", timeoutTicks = 200)
	public void playersAndPvpRules(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		ServerPlayer player = player(helper, Element.FIRE);
		ServerPlayer other = player(helper, null);
		Vec3 pos = helper.absoluteVec(new Vec3(4, 1, 4));
		other.teleportTo(pos.x, pos.y, pos.z);
		ServerPlayer creative = player(helper, null);
		creative.teleportTo(pos.x, pos.y, pos.z);
		creative.setGameMode(GameType.CREATIVE);
		helper.runAfterDelay(READY, () -> {
			boolean before = server.isPvpAllowed();
			server.setPvpAllowed(false);
			boolean peaceful = danupon.eclipsearmor.Targets.isEnemy(player, other);
			server.setPvpAllowed(true);
			boolean fighting = danupon.eclipsearmor.Targets.isEnemy(player, other);
			server.setPvpAllowed(before);
			helper.assertTrue(!peaceful, "with PvP off players are no targets");
			helper.assertTrue(fighting, "with PvP on they are");
			helper.assertTrue(!danupon.eclipsearmor.Targets.isEnemy(player, creative), "creative players are no targets");
			helper.assertTrue(!danupon.eclipsearmor.Targets.isEnemy(player, player), "never the user");
			leave(player, other, creative);
			helper.succeed();
		});
	}
}
