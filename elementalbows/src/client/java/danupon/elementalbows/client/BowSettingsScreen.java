package danupon.elementalbows.client;

import danupon.elementalbows.client.BowSettings.Toggle;
import danupon.elementalbows.client.BowSettings.Volume;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;

/** Volumes with a test button each, and the switches for what is seen. Fits the smallest window, 320 by 240. */
public class BowSettingsScreen extends Screen {
	private static final int MAX_WIDTH = 310;
	private static final int TEST_WIDTH = 60;
	private static final int GAP = 4;
	private static final int ROW = 24;
	/** Five volumes, the effect, the switches and the buttons. */
	static final int ROWS = 8;
	static final int TOP = 28;

	private final Screen parent;

	public BowSettingsScreen(Screen parent) {
		super(Component.translatable("options.elementalbows.title"));
		this.parent = parent;
	}

	static int firstRow(int height) {
		return Math.max(TOP, (height - ROWS * ROW) / 2);
	}

	@Override
	protected void init() {
		int width = Math.min(MAX_WIDTH, this.width - 10);
		int left = (this.width - width) / 2;
		int y = firstRow(this.height);
		for (Volume volume : Volume.values()) {
			this.addRenderableWidget(new PercentSlider(left, y, width - TEST_WIDTH - GAP, volume.key, () -> BowSettings.get(volume), percent -> {
				BowSettings.set(volume, percent);
				followSliders();
			}));
			this.addRenderableWidget(Button.builder(Component.translatable("options.elementalbows.test"), button -> this.test(volume))
					.bounds(left + width - TEST_WIDTH, y, TEST_WIDTH, 20).build());
			y += ROW;
		}
		this.addRenderableWidget(new PercentSlider(left, y, width, "held_effect", BowSettings::heldEffect, BowSettings::setHeldEffect));
		y += ROW;
		int third = (width - 2 * GAP) / 3;
		int x = left;
		for (Toggle toggle : Toggle.values()) {
			String key = "options.elementalbows." + toggle.key;
			CycleButton<Boolean> button = CycleButton.onOffBuilder(BowSettings.is(toggle))
					.create(x, y, third, 20, Component.translatable(key), (widget, on) -> BowSettings.set(toggle, on));
			button.setTooltip(Tooltip.create(Component.translatable(key + ".tooltip")));
			this.addRenderableWidget(button);
			x += third + GAP;
		}
		y += ROW;
		int half = (width - GAP) / 2;
		this.addRenderableWidget(Button.builder(Component.translatable("options.elementalbows.reset"), button -> {
			BowSettings.reset();
			followSliders();
			this.rebuildWidgets();
		}).bounds(left, y, half, 20).build());
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose()).bounds(left + width - half, y, half, 20).build());
	}

	/** Goes through the player category, so the test is as loud as the sound will be in play. */
	private void test(Volume volume) {
		this.minecraft.getSoundManager().play(new SimpleSoundInstance(volume.sample, SoundSource.PLAYERS, 1.0F, 1.0F,
				SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0.0, 0.0, 0.0, true));
	}

	/** Sounds that are already playing follow a moved slider too. */
	private static void followSliders() {
		Minecraft client = Minecraft.getInstance();
		client.getSoundManager().updateSourceVolume(SoundSource.PLAYERS, client.options.getSoundSourceVolume(SoundSource.PLAYERS));
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);
		graphics.drawCenteredString(this.font, this.title, this.width / 2, firstRow(this.height) - 17, 0xFFFFFF);
	}

	@Override
	public void removed() {
		BowSettings.save();
	}

	@Override
	public void onClose() {
		this.minecraft.setScreen(this.parent);
	}

	private static final class PercentSlider extends AbstractSliderButton {
		private final String key;
		private final IntSupplier getter;
		private final IntConsumer setter;

		private PercentSlider(int x, int y, int width, String key, IntSupplier getter, IntConsumer setter) {
			super(x, y, width, 20, CommonComponents.EMPTY, getter.getAsInt() / 100.0);
			this.key = key;
			this.getter = getter;
			this.setter = setter;
			this.updateMessage();
		}

		@Override
		protected void updateMessage() {
			int percent = this.getter.getAsInt();
			this.setMessage(CommonComponents.optionNameValue(Component.translatable("options.elementalbows." + this.key),
					percent == 0 ? Component.translatable("options.elementalbows.off") : Component.literal(percent + "%")));
		}

		@Override
		protected void applyValue() {
			// Whole percents, so what is shown is what is heard.
			this.setter.accept((int) Math.round(this.value * 100.0));
		}
	}
}
