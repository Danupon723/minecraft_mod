package danupon.eclipsearmor.client;

import danupon.eclipsearmor.client.SoundSettings.Kind;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;

public class SoundSettingsScreen extends Screen {
	private static final int SLIDER_WIDTH = 200;
	private static final int TEST_WIDTH = 60;
	private final Screen parent;

	public SoundSettingsScreen(Screen parent) {
		super(Component.translatable("options.eclipsearmor.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int left = (this.width - SLIDER_WIDTH - 4 - TEST_WIDTH) / 2;
		int y = Math.max(36, this.height / 2 - 70);
		for (Kind kind : Kind.values()) {
			this.addRenderableWidget(new VolumeSlider(left, y, kind));
			this.addRenderableWidget(Button.builder(Component.translatable("options.eclipsearmor.test"), button -> this.playSample(kind))
					.bounds(left + SLIDER_WIDTH + 4, y, TEST_WIDTH, 20).build());
			y += kind == Kind.MASTER ? 30 : 24;
		}
		y += 10;
		this.addRenderableWidget(Button.builder(Component.translatable("options.eclipsearmor.reset"), button -> {
			SoundSettings.reset();
			SoundSettings.applyToPlaying();
			this.rebuildWidgets();
		}).bounds(this.width / 2 - 132, y, 130, 20).build());
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose()).bounds(this.width / 2 + 2, y, 130, 20).build());
	}

	/** Goes through the same volume code as the real sound. */
	private void playSample(Kind kind) {
		this.minecraft.getSoundManager().play(new SimpleSoundInstance(kind.sample, SoundSource.PLAYERS, kind == Kind.HIT || kind == Kind.EQUIP ? 0.7F : 1.0F, 1.0F,
				SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true));
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		super.render(graphics, mouseX, mouseY, delta);
		graphics.drawCenteredString(this.font, this.title, this.width / 2, 16, 0xFFFFFF);
	}

	@Override
	public void onClose() {
		this.minecraft.setScreen(this.parent);
	}

	@Override
	public void removed() {
		SoundSettings.save();
	}

	private static final class VolumeSlider extends AbstractSliderButton {
		private final Kind kind;

		private VolumeSlider(int x, int y, Kind kind) {
			super(x, y, SLIDER_WIDTH, 20, Component.empty(), SoundSettings.get(kind));
			this.kind = kind;
			this.updateMessage();
		}

		@Override
		protected void updateMessage() {
			int percent = (int) Math.round(this.value * 100);
			Component name = Component.translatable("options.eclipsearmor." + this.kind.key);
			this.setMessage(CommonComponents.optionNameValue(name,
					percent == 0 ? Component.translatable("options.eclipsearmor.off") : Component.literal(percent + "%")));
		}

		@Override
		protected void applyValue() {
			// Whole percents, so what is shown is what is heard: "OFF" is exactly 0.
			SoundSettings.set(this.kind, Math.round(this.value * 100) / 100.0F);
			SoundSettings.applyToPlaying();
		}
	}
}
