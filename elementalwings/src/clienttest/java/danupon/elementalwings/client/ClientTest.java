package danupon.elementalwings.client;

import danupon.elementalwings.Element;
import danupon.elementalwings.WingSlot;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Drives a real client and saves screenshots. Development only. */
public class ClientTest implements ClientModInitializer {
	private static final Logger LOGGER = LoggerFactory.getLogger("elementalwings-clienttest");
	private final Map<Integer, Runnable> script = new TreeMap<>();
	private final Minecraft client = Minecraft.getInstance();
	private boolean started;
	private int time;

	@Override
	public void onInitializeClient() {
		ClientTickEvents.END_CLIENT_TICK.register(client -> this.tick());
		this.singleScript();
	}

	private void at(int tick, Runnable step) {
		this.script.merge(tick, step, (a, b) -> () -> {
			a.run();
			b.run();
		});
	}

	private void command(String command) {
		this.client.getConnection().sendCommand(command);
	}

	private void shot(String name) {
		Screenshot.grab(this.client.gameDirectory, name + ".png", this.client.getMainRenderTarget(), message -> { });
	}

	private void look(float yaw, float pitch) {
		this.client.player.setYRot(yaw);
		this.client.player.setXRot(pitch);
		if (this.client.player.onGround()) {
			this.client.player.setYBodyRot(yaw);
		}
	}

	private void use() {
		this.client.gameMode.useItem(this.client.player, InteractionHand.MAIN_HAND);
	}

	private void state(String when) {
		var player = this.client.player;
		LOGGER.info("{}: worn={} hand={} gliding={} pos={} speed={} b/s", when, WingSlot.get(player), player.getMainHandItem(), player.isFallFlying(),
				player.position(), String.format("%.1f", player.getDeltaMovement().length() * 20));
	}

	private void setup() {
		this.client.options.pauseOnLostFocus = false;
		this.client.options.hideGui = true;
		for (String line : new String[] {"gamerule doMobSpawning false", "gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "time set 3000",
				"gamerule sendCommandFeedback false", "gamerule fallDamage false"}) {
			this.command(line);
		}
	}

	/** Falls from high up, presses jump for real, then boosts. */
	private void fly(int t, String place) {
		this.at(t, () -> {
			this.command(place);
			this.command("item replace entity @s weapon.mainhand with firework_rocket 64");
			this.client.options.keyJump.setDown(false);
		});
		this.at(t + 8, () -> this.client.options.keyJump.setDown(true));
		this.at(t + 10, () -> this.client.options.keyJump.setDown(false));
		this.at(t + 12, () -> {
			this.state("gliding");
			this.use();
		});
	}

	private void singleScript() {
		boolean armor = FabricLoader.getInstance().isModLoaded("eclipsearmor");
		this.at(10, this::setup);
		int t = 40;
		for (Element element : Element.values()) {
			String id = element.id + (armor ? "_armor" : "");
			this.at(t, () -> {
				this.client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
				this.command("tp @s 0.5 -60 0.5 0 0");
				this.command("clear @s");
				if (armor) {
					String[][] pieces = {{"head", "helmet"}, {"chest", "chestplate"}, {"legs", "leggings"}, {"feet", "boots"}};
					for (String[] piece : pieces) {
						this.command("item replace entity @s armor." + piece[0] + " with eclipsearmor:" + element.id + "_" + piece[1]);
					}
				}
				this.command("item replace entity @s weapon.mainhand with elementalwings:" + element.id + "_wings");
				this.look(0, 8);
			});
			this.at(t + 6, this::use);
			this.at(t + 12, () -> {
				this.state("wearing " + element);
				this.look(0, 8);
			});
			this.at(t + 24, () -> this.shot(id + "_folded_back"));
			this.at(t + 25, () -> this.client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			this.at(t + 28, () -> this.shot(id + "_folded_front"));
			this.at(t + 29, () -> {
				this.client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
				this.command("effect give @s levitation 2 1 true");
			});
			this.at(t + 58, () -> this.shot(id + "_open_back"));
			this.fly(t + 80, "tp @s 0.5 60 0.5 0 5");
			this.at(t + 106, () -> this.look(0, 0));
			this.at(t + 120, () -> {
				this.state("boosted");
				this.shot(id + "_glide_back");
				this.look(38, 24);
			});
			this.at(t + 122, () -> this.shot(id + "_glide_oblique"));
			this.at(t + 123, () -> {
				this.look(0, 2);
				this.use();
			});
			this.at(t + 134, () -> this.client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			this.at(t + 138, () -> this.shot(id + "_glide_front"));
			this.at(t + 139, () -> {
				this.client.options.setCameraType(CameraType.FIRST_PERSON);
				this.look(165, 10);
			});
			this.at(t + 141, () -> {
				this.shot(id + "_glide_first_person_looking_back");
				this.look(0, 65);
				this.client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			});
			this.at(t + 156, () -> this.shot(id + "_dive"));
			this.at(t + 158, () -> this.look(0, 0));
			t += 175;
		}
		if (armor) {
			this.at(t, this::finish);
			return;
		}
		// Sneaking, glint, elytra on the chest, inventory, screens.
		int s = t;
		this.at(s, () -> {
			this.command("tp @s 0.5 -60 0.5 0 0");
			this.command("clear @s");
			this.command("item replace entity @s armor.chest with elytra");
			this.command("item replace entity @s weapon.mainhand with elementalwings:wind_wings[enchantments={vanishing_curse:1}]");
			this.look(0, 8);
		});
		this.at(s + 6, this::use);
		this.at(s + 30, () -> this.shot("extra_glint_over_elytra"));
		this.at(s + 31, () -> this.client.options.keyShift.setDown(true));
		this.at(s + 45, () -> {
			this.shot("extra_sneaking");
			this.client.options.keyShift.setDown(false);
		});
		this.at(s + 50, () -> {
			this.client.options.hideGui = false;
			this.command("give @s elementalwings:fire_wings");
			this.client.setScreen(new InventoryScreen(this.client.player));
		});
		this.at(s + 60, () -> {
			this.shot("extra_inventory");
			this.client.setScreen(null);
			// Same key press the keyboard would send.
			net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard.g"));
		});
		this.at(s + 68, () -> this.state("after pressing G"));
		this.at(s + 69, () -> net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard.g")));
		this.at(s + 76, () -> this.state("after pressing G again"));
		this.at(s + 80, () -> {
			this.client.getLanguageManager().setSelected("th_th");
			this.client.options.languageCode = "th_th";
			this.client.reloadResourcePacks();
		});
		this.at(s + 91, () -> {
			try {
				var dispatcher = net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.getActiveDispatcher();
				dispatcher.execute("wingtrail", (net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource) this.client.getConnection().getSuggestionsProvider());
			} catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
				throw new RuntimeException(e);
			}
		});
		this.at(s + 100, () -> {
			LOGGER.info("screen after /wingtrail: {}", this.client.screen);
			this.shot("extra_settings_thai");
			this.client.screen.onClose();
			var stack = new net.minecraft.world.item.ItemStack(danupon.elementalwings.WingItem.get(Element.FIRE));
			stack.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(this.client.level), this.client.player, net.minecraft.world.item.TooltipFlag.NORMAL)
					.forEach(line -> LOGGER.info("tooltip: {}", line.getString()));
			this.client.options.hideGui = true;
		});
		// Settings at their largest, at night, then trails off in mid-flight.
		this.fly(s + 110, "tp @s 0.5 60 0.5 0 5");
		this.at(s + 111, () -> {
			this.command("time set midnight");
			TrailSettings.Size.LENGTH.set(200);
			TrailSettings.Size.WIDTH.set(200);
		});
		this.at(s + 136, () -> this.look(0, 0));
		this.at(s + 156, () -> {
			this.shot("extra_night_200_percent");
			TrailSettings.setTrails(false);
		});
		this.at(s + 158, () -> {
			this.shot("extra_trails_off");
			this.finish();
		});
	}

	private void finish() {
		LOGGER.info("done");
		this.client.stop();
	}

	private void tick() {
		if (!this.started) {
			if (this.client.screen instanceof TitleScreen && this.client.getOverlay() == null) {
				this.started = true;
				this.client.createWorldOpenFlows().createFreshLevel("wingtest" + System.currentTimeMillis(),
						new LevelSettings("wingtest", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
						new WorldOptions(1L, false, false),
						registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
						this.client.screen);
			}
			return;
		}
		if (this.client.level == null || this.client.player == null || this.client.getOverlay() != null) {
			return;
		}
		if (this.client.screen instanceof net.minecraft.client.gui.screens.PauseScreen) {
			this.client.setScreen(null); // Someone touched the test window.
			return;
		}
		Runnable step = this.script.get(this.time++);
		if (step != null) {
			step.run();
		}
	}
}
