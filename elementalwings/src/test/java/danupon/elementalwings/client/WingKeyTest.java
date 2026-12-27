package danupon.elementalwings.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

/** pipo, 1.0.0: "I put the wings on and cannot take them off". Another mod had created its own binding on G after ours. */
class WingKeyTest {
	private static final InputConstants.Key G = InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_G);

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		WingKey.init(ElementalWingsClient.TOGGLE_KEY);
	}

	private static int taps(int times) {
		int counted = 0;
		for (int i = 0; i < times; i++) {
			KeyMapping.set(G, true);
			KeyMapping.click(G);
			counted += WingKey.consume() ? 1 : 0;
			KeyMapping.set(G, false);
		}
		return counted;
	}

	@Test
	void keyWorksAlone() {
		KeyMapping.resetMapping();
		assertEquals(3, taps(3));
	}

	@Test
	void keyWorksWhenAnotherModTakesItLater() {
		assertEquals("key.keyboard.g", ElementalWingsClient.TOGGLE_KEY.saveString());
		KeyMapping.resetMapping();
		new KeyMapping("test.rival", GLFW.GLFW_KEY_G, "key.categories.misc");
		assertEquals(3, taps(3));
	}

	@Test
	void theOtherModKeepsItsKeyToo() {
		KeyMapping.resetMapping();
		KeyMapping rival = new KeyMapping("test.rival2", GLFW.GLFW_KEY_G, "key.categories.misc");
		assertEquals(2, taps(2));
		assertTrue(rival.consumeClick() && rival.consumeClick() && !rival.consumeClick());
	}

	@Test
	void holdingTheKeyCountsOnce() {
		int counted = 0;
		for (int i = 0; i < 40; i++) { // The system repeats a held key about 30 times a second.
			KeyMapping.set(G, true);
			KeyMapping.click(G);
			counted += WingKey.consume() ? 1 : 0;
		}
		KeyMapping.set(G, false);
		assertEquals(1, counted);
	}

	@Test
	void followsANewBindingAndIgnoresOtherKeys() {
		InputConstants.Key apostrophe = InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_APOSTROPHE);
		try {
			ElementalWingsClient.TOGGLE_KEY.setKey(apostrophe);
			KeyMapping.resetMapping();
			assertEquals(0, taps(2));
			KeyMapping.click(apostrophe);
			KeyMapping.set(apostrophe, false);
			assertTrue(WingKey.consume());
			ElementalWingsClient.TOGGLE_KEY.setKey(InputConstants.UNKNOWN);
			KeyMapping.resetMapping();
			KeyMapping.click(InputConstants.UNKNOWN);
			assertFalse(WingKey.consume(), "unbound");
		} finally {
			ElementalWingsClient.TOGGLE_KEY.setKey(G);
			KeyMapping.resetMapping();
		}
	}

	private static void free(int x, int y, List<int[]> taken) {
		for (int[] box : taken) {
			boolean apart = x + WingButton.SIZE < box[0] || box[0] + box[2] < x || y + WingButton.SIZE < box[1] || box[1] + box[3] < y;
			assertTrue(apart, "button covers " + Arrays.toString(box));
		}
	}

	@Test
	void buttonCoversNoSlot() {
		List<int[]> survival = new ArrayList<>();
		survival.add(new int[] {104, 61, 20, 18}); // Recipe book button.
		survival.add(new int[] {77, 8, 16, 54}); // Where extra slots of other mods usually go.
		for (Slot slot : new InventoryMenu(new Inventory(null), false, null).slots) {
			survival.add(new int[] {slot.x, slot.y, 16, 16});
		}
		assertEquals(48, survival.size());
		free(WingButton.SURVIVAL_X, WingButton.SURVIVAL_Y, survival);
		// CreativeModeInventoryScreen.selectTab: armor, off hand, picture, bin, main inventory.
		free(WingButton.CREATIVE_X, WingButton.CREATIVE_Y, List.of(new int[] {54, 6, 16, 43}, new int[] {108, 6, 16, 43}, new int[] {35, 20, 16, 16},
				new int[] {73, 6, 32, 43}, new int[] {173, 112, 16, 16}, new int[] {9, 54, 162, 74}));
	}

	@Test
	void tooltipSaysWhy() {
		Component name = Component.literal("W");
		assertTrue(WingButton.describe(true, name, true, true).toString().contains("message.elementalwings.bound"));
		assertTrue(WingButton.describe(true, name, false, true).toString().contains("button.elementalwings.full"));
		assertFalse(WingButton.describe(false, name, false, true).toString().contains("button.elementalwings.full"));
		assertTrue(WingButton.describe(true, name, false, false).toString().contains("button.elementalwings.off"));
	}
}
