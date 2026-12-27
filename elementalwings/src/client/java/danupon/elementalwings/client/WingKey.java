package danupon.elementalwings.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Presses of the wings key. The game tells only one binding about each key, the last one created, so another mod on the same key
 * would silence ours. This listens to the key itself instead. Holding the key down counts once.
 */
public final class WingKey {
	private static KeyMapping mapping;
	private static boolean held;
	private static int presses;

	private WingKey() {
	}

	static void init(KeyMapping key) {
		mapping = key;
	}

	private static boolean isOurs(InputConstants.Key key) {
		return mapping != null && !mapping.isUnbound() && KeyBindingHelper.getBoundKeyOf(mapping).equals(key);
	}

	/** The game calls this for every press and repeat while no screen is open. */
	public static void onClick(InputConstants.Key key) {
		if (!held && isOurs(key)) {
			held = true;
			presses++;
		}
	}

	public static void onRelease(InputConstants.Key key) {
		if (isOurs(key)) {
			held = false;
		}
	}

	static boolean consume() {
		if (presses == 0) {
			return false;
		}
		presses--;
		return true;
	}

	/** Once per tick: a screen may have swallowed the release, or the key may have been bound anew. */
	static void refresh(Minecraft client) {
		if (!held) {
			return;
		}
		InputConstants.Key key = KeyBindingHelper.getBoundKeyOf(mapping);
		if (key.getType() == InputConstants.Type.KEYSYM && !mapping.isUnbound()) {
			held = InputConstants.isKeyDown(client.getWindow().getWindow(), key.getValue());
		} else if (client.screen != null) {
			held = false;
		}
	}
}
