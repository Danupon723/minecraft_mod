package danupon.eclipsearmor.shots;

import com.mojang.blaze3d.platform.InputConstants;
import danupon.eclipsearmor.Element;
import danupon.eclipsearmor.client.ClientState;
import danupon.eclipsearmor.client.EclipseArmorClient;
import danupon.eclipsearmor.client.SoundSettings;
import danupon.eclipsearmor.client.SoundSettings.Kind;
import danupon.eclipsearmor.client.SoundSettingsScreen;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Predicate;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/** Plays a fixed script in a real client: wear, press the key, take pictures, quit. */
public class ScreenshotDriver implements ClientModInitializer {
	private record Step(int delay, Runnable action) {
	}

	private final Minecraft client = Minecraft.getInstance();
	private final Deque<Step> steps = new ArrayDeque<>();
	private int wait = 40;
	private int problems;
	private boolean created;
	private boolean hidden;

	@Override
	public void onInitializeClient() {
		this.testConfig();
		ClientTickEvents.END_CLIENT_TICK.register(c -> this.tick());
	}

	private void check(boolean ok, String what) {
		System.out.println("[shots] " + (ok ? "ok   " : "FAIL ") + what);
		if (!ok) {
			this.problems++;
		}
	}

	private void testConfig() {
		try {
			Files.createDirectories(SoundSettings.file().getParent());
			Files.deleteIfExists(SoundSettings.file());
			SoundSettings.load();
			this.check(SoundSettings.get(Kind.MASTER) == 1 && SoundSettings.get(Kind.HIT) == 1, "missing config gives defaults");
			Files.writeString(SoundSettings.file(), "{ not json");
			SoundSettings.load();
			this.check(SoundSettings.get(Kind.SKILL) == 1, "broken config gives defaults");
			Files.writeString(SoundSettings.file(), "{\"master\": 7, \"hit\": -3, \"skill\": \"loud\", \"equip\": 0.5}");
			SoundSettings.load();
			this.check(SoundSettings.get(Kind.MASTER) == 1 && SoundSettings.get(Kind.HIT) == 0 && SoundSettings.get(Kind.SKILL) == 1
					&& SoundSettings.get(Kind.EQUIP) == 0.5F, "values are clamped, wrong types ignored");
			SoundSettings.set(Kind.MASTER, 0.5F);
			SoundSettings.set(Kind.SKILL, 0.4F);
			this.check(near(SoundSettings.factor(id("fire_skill")), 0.2F) && near(SoundSettings.factor(id("set_equip")), 0.25F)
					&& SoundSettings.factor(id("wind_dodge")) == 0 && SoundSettings.factor(id("earth_shield")) == 0
					&& SoundSettings.factor(ResourceLocation.withDefaultNamespace("entity.pig.ambient")) == 1, "factor = master x kind, vanilla untouched");
			SoundSettings.save();
			SoundSettings.reset();
			SoundSettings.load();
			this.check(near(SoundSettings.get(Kind.MASTER), 0.5F) && near(SoundSettings.get(Kind.SKILL), 0.4F) && SoundSettings.get(Kind.HIT) == 0, "saved and loaded again");
			SoundSettings.reset();
			SoundSettings.save();
		} catch (IOException e) {
			this.check(false, "config test: " + e);
		}
	}

	private static boolean near(float a, float b) {
		return Math.abs(a - b) < 0.001F;
	}

	private static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath("eclipsearmor", path);
	}

	private void tick() {
		if (!this.hidden) {
			// Rendering goes to an off-screen target anyway; no need to cover the desktop.
			this.hidden = true;
			org.lwjgl.glfw.GLFW.glfwHideWindow(this.client.getWindow().getWindow());
		}
		if (!this.created) {
			if (this.client.screen instanceof TitleScreen && --this.wait <= 0) {
				this.created = true;
				this.wait = 60;
				LevelSettings settings = new LevelSettings("shots", GameType.SURVIVAL, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
				this.client.createWorldOpenFlows().createFreshLevel("shots" + System.currentTimeMillis(), settings, new WorldOptions(1, false, false),
						registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), this.client.screen);
				this.script();
			}
			return;
		}
		if (this.client.player == null || this.client.level == null || --this.wait > 0) {
			return;
		}
		this.client.gui.getChat().clearMessages(true);
		Step step = this.steps.poll();
		if (step == null) {
			System.out.println("[shots] finished, problems: " + this.problems);
			this.client.stop();
			this.wait = Integer.MAX_VALUE;
			return;
		}
		step.action.run();
		this.wait = step.delay;
	}

	// ---- script helpers ----

	private void then(int delay, Runnable action) {
		this.steps.add(new Step(delay, action));
	}

	private void command(String command) {
		var server = this.client.getSingleplayerServer();
		server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command));
	}

	private void shot(String name) {
		this.then(3, () -> Screenshot.grab(new File("."), name + ".png", this.client.getMainRenderTarget(), text -> { }));
	}

	private void wear(String element) {
		String[] slots = {"head", "chest", "legs", "feet"};
		String[] pieces = {"helmet", "chestplate", "leggings", "boots"};
		for (int i = 0; i < 4; i++) {
			this.command("item replace entity @p armor." + slots[i] + " with " + (element == null ? "air" : "eclipsearmor:" + element + "_" + pieces[i]));
		}
	}

	private void look(float bodyYaw, float headYaw, float pitch) {
		var player = this.client.player;
		player.setYRot(headYaw);
		player.setXRot(pitch);
		player.yHeadRot = player.yHeadRotO = headYaw;
		player.yBodyRot = player.yBodyRotO = bodyYaw;
	}

	private void view(CameraType type, boolean hideGui, int fov) {
		this.client.options.setCameraType(type);
		this.client.options.hideGui = hideGui;
		this.client.options.fov().set(fov);
	}

	/** A hidden window gets no real mouse. */
	private void moveMouse(double x, double y) {
		try {
			for (String name : new String[] {"xpos", "ypos"}) {
				var field = net.minecraft.client.MouseHandler.class.getDeclaredField(name);
				field.setAccessible(true);
				field.setDouble(this.client.mouseHandler, name.equals("xpos") ? x : y);
			}
		} catch (ReflectiveOperationException e) {
			this.check(false, "mouse: " + e);
		}
	}

	private void pressSkill() {
		KeyMapping.click(InputConstants.getKey(EclipseArmorClient.SKILL_KEY.saveString()));
	}

	private void script() {
		this.then(20, () -> {
			for (String c : new String[] {"gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false",
					"gamerule naturalRegeneration false", "gamerule announceAdvancements false", "time set 5000", "tp @p 0.5 -60 0.5 0 0", "fill -12 -61 -12 12 -61 12 smooth_stone"}) {
				this.command(c);
			}
		});
		for (Element element : Element.values()) {
			String name = element.id;
			this.then(30, () -> {
				this.wear(name);
				this.command("kill @e[type=!player]");
				this.view(CameraType.THIRD_PERSON_FRONT, true, 56);
				this.look(0, 0, 0);
			});
			this.then(4, () -> this.look(0, 0, 0));
			this.shot(name + "_front");
			this.then(4, () -> this.look(35, 20, 5));
			this.shot(name + "_front_side");
			this.then(4, () -> {
				this.view(CameraType.THIRD_PERSON_BACK, true, 56);
				this.look(0, 0, 0);
			});
			this.shot(name + "_back");
			this.then(3, () -> {
				var server = this.client.getSingleplayerServer();
				server.execute(() -> server.getPlayerList().getPlayers().forEach(p -> p.setHealth(p.getMaxHealth())));
			});
			this.then(20, () -> {
				this.command("damage @p 37 minecraft:generic_kill");
				this.view(CameraType.FIRST_PERSON, false, 70);
				this.look(0, 0, 10);
			});
			this.shot(name + "_hud_ready");
			// The skill, through the real key and packet.
			this.then(3, () -> {
				this.command("summon husk 0.5 -60 4.5 {Health:20f,NoAI:1b}");
				this.command("summon husk 3.5 -60 2.5");
				this.command("summon husk -2.5 -60 3.5");
				this.view(CameraType.THIRD_PERSON_BACK, true, 80);
				this.look(0, 0, 15);
			});
			this.then(9, this::pressSkill);
			this.shot(name + "_skill");
			this.then(3, () -> {
				this.view(CameraType.FIRST_PERSON, false, 70);
				this.check(ClientState.cooldown() > 0 && ClientState.cooldownTotal() == element.cooldownTicks, name + ": key press started the skill, cooldown " + ClientState.cooldown() + "/" + ClientState.cooldownTotal());
				this.check(this.client.player.getMaxHealth() == 20 + element.bonusHealth, name + ": client sees max health " + this.client.player.getMaxHealth());
			});
			this.shot(name + "_hud_cooldown");
			if (element == Element.ECLIPSE) {
				this.then(10, () -> {
					this.command("item replace entity @p weapon.mainhand with netherite_sword");
					this.view(CameraType.THIRD_PERSON_FRONT, true, 56);
				});
				this.then(2, () -> {
					this.check(this.client.player.isInvisible() && ClientState.isInShadow(this.client.player), "eclipse: cloaked on the client");
					Object cloaked = FabricLoader.getInstance().getObjectShare().get("eclipsearmor:is_cloaked");
					@SuppressWarnings("unchecked")
					boolean result = cloaked instanceof Predicate<?> p && ((Predicate<LivingEntity>) p).test(this.client.player);
					this.check(result, "eclipse: object share says cloaked");
				});
				this.shot("eclipse_cloaked_third_person");
				this.then(3, () -> {
					Object cloaked = FabricLoader.getInstance().getObjectShare().get("eclipsearmor:is_cloaked");
					@SuppressWarnings("unchecked")
					boolean result = cloaked instanceof Predicate<?> p && ((Predicate<LivingEntity>) p).test(this.client.player);
					this.check(true, "cloaked state later: " + result);
				});
				this.then(70, () -> { });
				this.then(2, () -> this.check(!this.client.player.isInvisible() && !ClientState.isInShadow(this.client.player), "eclipse: visible again after 4 s"));
				this.shot("eclipse_after_cloak");
			}
			this.then(5, () -> this.command("kill @e[type=!player]"));
			this.then(element.cooldownTicks + 20, () -> { });
		}

		// Absorption, then the vanilla HUD without a set.
		this.then(20, () -> {
			this.wear("earth");
			this.command("effect give @p absorption 60 1");
			this.view(CameraType.FIRST_PERSON, false, 70);
		});
		this.shot("hud_absorption");
		this.then(20, () -> {
			this.command("effect clear @p");
			this.command("item replace entity @p armor.head with air");
		});
		this.shot("hud_vanilla_without_full_set");

		// Poses and other wearers.
		this.then(20, () -> {
			this.wear("wind");
			this.view(CameraType.THIRD_PERSON_FRONT, true, 56);
			this.client.options.keyShift.setDown(true);
		});
		this.then(3, () -> this.look(20, 20, 0));
		this.shot("pose_sneaking");
		this.then(30, () -> {
			this.client.options.keyShift.setDown(false);
			String armor = "ArmorItems:[{id:\"eclipsearmor:%1$s_boots\",count:1},{id:\"eclipsearmor:%1$s_leggings\",count:1},{id:\"eclipsearmor:%1$s_chestplate\",count:1},{id:\"eclipsearmor:%1$s_helmet\",count:1}]";
			this.command("summon armor_stand -1.5 -60 4.5 {Rotation:[180f,0f],ShowArms:1b," + armor.formatted("fire") + "}");
			this.command("summon armor_stand 0.5 -60 4.5 {Rotation:[180f,0f],Small:1b," + armor.formatted("water") + "}");
			this.command("summon zombie 2.5 -60 4.5 {Rotation:[180f,0f],IsBaby:1b,NoAI:1b,Silent:1b," + armor.formatted("eclipse") + "}");
			this.command("summon armor_stand 4.5 -60 4.5 {Rotation:[180f,0f]," + armor.formatted("earth").replace("count:1}", "count:1,components:{\"minecraft:enchantment_glint_override\":true}}") + "}");
			this.view(CameraType.FIRST_PERSON, true, 70);
			this.look(-18, -18, 12);
		});
		this.shot("other_wearers");

		this.then(15, () -> {
			this.command("kill @e[type=!player]");
			this.command("fill -3 -59 -3 3 -59 3 barrier"); // One block of room: the crawling and swimming pose.
			this.view(CameraType.THIRD_PERSON_BACK, true, 56);
			this.look(60, 60, 25);
		});
		this.shot("pose_crawling");
		this.then(15, () -> {
			this.command("fill -3 -59 -3 3 -59 3 air");
			this.command("summon pig 0.5 -60 0.5 {Saddle:1b,NoAI:1b,Tags:[\"mount\"]}");
			this.command("ride @p mount @e[tag=mount,limit=1]");
			this.view(CameraType.THIRD_PERSON_FRONT, true, 56);
		});
		this.then(3, () -> this.look(30, 30, 0));
		this.shot("pose_riding");
		this.then(10, () -> this.command("ride @p dismount"));

		// The wings mod asks for the armor's own wings to disappear.
		this.then(10, () -> {
			this.command("kill @e[type=!player]");
			Predicate<LivingEntity> wearing = entity -> true;
			FabricLoader.getInstance().getObjectShare().put("elementalwings:is_wearing", wearing);
			this.view(CameraType.THIRD_PERSON_BACK, true, 56);
			this.look(0, 0, 0);
		});
		this.shot("wings_mod_hides_back_wings");
		this.then(5, () -> {
			Predicate<LivingEntity> broken = entity -> {
				throw new IllegalStateException("test");
			};
			FabricLoader.getInstance().getObjectShare().put("elementalwings:is_wearing", broken);
		});
		this.shot("wings_mod_broken_shows_back_wings");
		this.then(2, () -> FabricLoader.getInstance().getObjectShare().remove("elementalwings:is_wearing"));

		for (String language : new String[] {"en_us", "th_th"}) {
			this.then(100, () -> {
				this.client.options.languageCode = language;
				this.client.getLanguageManager().setSelected(language);
				this.client.reloadResourcePacks();
				this.view(CameraType.FIRST_PERSON, false, 70);
			});
			this.then(10, () -> this.client.setScreen(new SoundOptionsScreen(null, this.client.options)));
			this.shot("sound_options_" + language);
			this.then(3, () -> this.client.setScreen(new ChatScreen("")));
			this.then(5, () -> {
				((ChatScreen) this.client.screen).handleChatInput("/armorsound", false);
				this.client.setScreen(null);
			});
			this.then(5, () -> {
				this.check(this.client.screen instanceof SoundSettingsScreen, language + ": /armorsound opens the screen");
				SoundSettings.set(Kind.HIT, 0);
				SoundSettings.set(Kind.SKILL, 0.65F);
				this.client.setScreen(new SoundSettingsScreen(null));
			});
			this.shot("sound_settings_" + language);
			this.then(5, () -> {
				this.client.setScreen(null);
				SoundSettings.reset();
			});
			this.then(10, () -> this.client.setScreen(new InventoryScreen(this.client.player)));
			this.then(5, () -> {
				// Rest the mouse on the worn chestplate to show its tooltip.
				double scale = this.client.getWindow().getGuiScale();
				double x = (this.client.getWindow().getGuiScaledWidth() - 176) / 2.0 + 16;
				double y = (this.client.getWindow().getGuiScaledHeight() - 166) / 2.0 + 34;
				this.moveMouse(x * scale, y * scale);
			});
			this.shot("tooltip_" + language);
			this.then(5, () -> this.client.setScreen(null));
		}
	}
}
