package danupon.eclipseblade.client;

import com.mojang.authlib.GameProfile;
import danupon.eclipseblade.ComboStep;
import danupon.eclipseblade.ModRegistry;
import danupon.eclipseblade.Payloads;
import java.util.UUID;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Drives a real client through the combo and saves screenshots. Development only. */
public class ClientTest implements ClientModInitializer {
	private static final Logger LOGGER = LoggerFactory.getLogger("eclipseblade-clienttest");
	private boolean started;
	private int time;
	private RemotePlayer other;
	private static final boolean DEMO = Boolean.getBoolean("eclipseblade.demo");
	private static final int DEMO_CYCLE = 110;
	private static final int DEMO_TICKS = 180 * 20;
	private int demoStart = -1;

	@Override
	public void onInitializeClient() {
		ClientTickEvents.END_CLIENT_TICK.register(this::tick);
	}

	private static void command(Minecraft client, String command) {
		client.getConnection().sendCommand(command);
	}

	private static void shot(Minecraft client, String name) {
		Screenshot.grab(client.gameDirectory, name + ".png", client.getMainRenderTarget(), message -> { });
	}

	private static void click(Minecraft client) {
		try {
			var method = Minecraft.class.getDeclaredMethod("startAttack");
			method.setAccessible(true);
			LOGGER.info("click: target={} charge={}", client.hitResult.getType(), client.player.getAttackStrengthScale(0.5F));
			method.invoke(client);
		} catch (ReflectiveOperationException e) {
			throw new RuntimeException(e);
		}
	}

	private static void logCows(Minecraft client, String when) {
		for (Entity entity : client.level.entitiesForRendering()) {
			if (entity instanceof LivingEntity living && !(entity instanceof net.minecraft.world.entity.player.Player)) {
				LOGGER.info("{}: {} at {} health {}", when, living.getType().toShortString(), living.position(), living.getHealth());
			}
		}
	}

	private static void aim(Minecraft client) {
		client.player.setYRot(0);
		client.player.setXRot(18);
	}

	/** Counts down, loops the combo for three minutes, then hands over. */
	private void demo(Minecraft client, int t) {
		String cow = "{NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[90f,0f],Health:1000f,attributes:[{id:\"minecraft:generic.max_health\",base:1000},{id:\"minecraft:generic.knockback_resistance\",base:1}]}";
		if (t == 20) {
			for (String line : new String[] {"gamerule sendCommandFeedback false", "gamerule doMobSpawning false", "gamerule doDaylightCycle false",
					"gamerule doWeatherCycle false", "time set noon", "tp @s 0.5 -60 0.5 0 18", "give @s eclipseblade:eclipse_blade",
					"summon cow 0.5 -60 3 " + cow, "summon cow 0.5 -60 6 " + cow}) {
				command(client, line);
			}
		}
		if (t == 60) {
			LOGGER.info("demo ready");
		}
		if (t < 60) {
			return;
		}
		if (this.demoStart < 0) {
			aim(client);
			int left = 20 - (t - 60) / 20;
			client.gui.setTimes(0, 30, 0);
			client.gui.setSubtitle(net.minecraft.network.chat.Component.literal("ไม่ต้องกดอะไร จะตีให้ดูเอง ราว 3 นาที"));
			client.gui.setTitle(net.minecraft.network.chat.Component.literal("เริ่มสาธิตใน " + left));
			if (left <= 0) {
				this.demoStart = t;
				LOGGER.info("demo started");
			}
			return;
		}
		int local = t - this.demoStart;
		if (local > DEMO_TICKS) {
			return;
		}
		if (local == DEMO_TICKS) {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			client.gui.getChat().addMessage(net.minecraft.network.chat.Component.literal(
					"จบการสาธิตแล้ว ลองเล่นเองได้เลย: คลิกซ้าย = ตี (เว้นราว 0.8 วิ ต่อครั้ง), F5 = เปลี่ยนมุมมอง"));
			LOGGER.info("demo finished");
			return;
		}
		aim(client);
		int cycle = local / DEMO_CYCLE;
		int phase = local % DEMO_CYCLE;
		if (phase == 0) {
			// Two rounds in first person, one from behind, one from the front.
			client.options.setCameraType(switch (cycle % 4) {
				case 2 -> CameraType.THIRD_PERSON_BACK;
				case 3 -> CameraType.THIRD_PERSON_FRONT;
				default -> CameraType.FIRST_PERSON;
			});
			command(client, "execute as @e[type=cow] run data merge entity @s {Health:1000f}");
		}
		if (phase == 10 || phase == 32 || phase == 54) {
			click(client);
		}
		if (cycle < 4 && phase >= 10 && phase < 80 && phase % 2 == 0) {
			shot(client, "demo_%d_%02d".formatted(cycle, phase));
		}
	}

	private void tick(Minecraft client) {
		if (!this.started) {
			if (client.screen instanceof TitleScreen && client.getOverlay() == null) {
				this.started = true;
				client.createWorldOpenFlows().createFreshLevel("eclipsetest" + System.currentTimeMillis(),
						new LevelSettings("eclipsetest", DEMO ? GameType.CREATIVE : GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
						new WorldOptions(1L, false, false),
						registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
						client.screen);
			}
			return;
		}
		if (client.level == null || client.player == null || client.screen != null && !(client.screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen)) {
			return;
		}
		int t = this.time++;
		if (DEMO) {
			this.demo(client, t);
			return;
		}
		if (t == 20) {
			command(client, "gamerule doMobSpawning false");
			command(client, "time set noon");
			command(client, "gamerule doDaylightCycle false");
			command(client, "gamerule sendCommandFeedback false");
			command(client, "tp @s 0.5 -60 0.5 0 0");
			command(client, "give @s eclipseblade:eclipse_blade");
			client.options.hideGui = true;
		}
		if (t == 60) {
			ItemStack stack = client.player.getMainHandItem();
			stack.getTooltipLines(Item.TooltipContext.of(client.level), client.player, TooltipFlag.NORMAL)
					.forEach(line -> LOGGER.info("tooltip: {}", line.getString()));
			this.other = new RemotePlayer(client.level, new GameProfile(UUID.randomUUID(), "other"));
			this.other.setPos(0.5, -60, 5.0);
			this.other.setYRot(150);
			this.other.setYHeadRot(150);
			this.other.setYBodyRot(150);
			this.other.setItemInHand(InteractionHand.MAIN_HAND, stack.copy());
			client.level.addEntity(this.other);
		}
		// 1. Another player's three steps, seen from the front.
		if (t >= 80 && t < 80 + 60) {
			int local = (t - 80) % 20;
			int step = (t - 80) / 20;
			this.other.setYRot(150);
			if (local == 0) {
				ClientSwings.start(this.other, ModRegistry.ECLIPSE_BLADE, ComboStep.byId(step));
			}
			if (step == 2 && local == 7) {
				SlashParticle.spawnWave(client, new Payloads.PlayWave(ModRegistry.ECLIPSE_BLADE, this.other.position().add(0, 1.15, 0), 150, 6, 90, 2.1F));
			}
			shot(client, "other_%d_%02d".formatted(step, local));
		}
		if (t == 150) {
			client.level.removeEntity(this.other.getId(), Entity.RemovalReason.DISCARDED);
		}
		// 2. Real clicks at air in first person.
		if (t == 152) {
			client.options.hideGui = false;
		}
		if (t >= 160 && t < 220) {
			int local = (t - 160) % 20;
			if (local == 0) {
				click(client);
			}
			shot(client, "first_%d_%02d".formatted((t - 160) / 20, local));
		}
		// 3. Real hits in third person.
		if (t == 230) {
			client.options.hideGui = true;
			command(client, "summon cow 0.5 -60 3 {NoAI:1b,Health:500f,attributes:[{id:\"minecraft:generic.max_health\",base:500},{id:\"minecraft:generic.knockback_resistance\",base:1}]}");
			command(client, "summon cow 0.5 -60 6 {NoAI:1b,Health:500f,attributes:[{id:\"minecraft:generic.max_health\",base:500},{id:\"minecraft:generic.knockback_resistance\",base:1}]}");
			client.player.setXRot(20);
		}
		if (t >= 250 && t < 310) {
			int local = (t - 250) % 20;
			if (local == 0) {
				click(client);
			}
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			shot(client, "hit_%d_%02d".formatted((t - 250) / 20, local));
			if (local == 19) {
				logCows(client, "after hit " + (t - 250) / 20);
			}
		}
		if (t == 311) {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			command(client, "tp @s 4 -60 4 90 25");
		}
		if (t == 319) {
			shot(client, "bleeding_cows");
		}
		if (t == 320) {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			client.options.hideGui = false;
			command(client, "effect give @s eclipseblade:bleeding 5 2 true");
		}
		if (t == 325) {
			client.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(client.player));
		}
		if (t == 335) {
			shot(client, "inventory");
		}
		if (t == 430) {
			logCows(client, "after bleeding");
			LOGGER.info("player health after bleeding 3 for 5 s: {}", client.player.getHealth());
			LOGGER.info("done");
			client.stop();
		}
	}
}
