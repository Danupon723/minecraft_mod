package danupon.eclipseblade.client;

import danupon.eclipseblade.client.SwordSounds.Group;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/** One volume slider per kind of sword sound, each with a test button. */
public class SwordSoundScreen extends Screen {
	private static final int SLIDER_WIDTH = 230;
	private static final int TEST_WIDTH = 60;
	private static final int GAP = 5;
	private static final int ROW_HEIGHT = 25;

	private final Screen parent;

	public SwordSoundScreen(Screen parent) {
		super(Component.translatable("options.eclipseblade.sounds.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int left = (this.width - SLIDER_WIDTH - GAP - TEST_WIDTH) / 2;
		int y = Math.max(32, (this.height - 32 - Group.values().length * ROW_HEIGHT) / 2);
		for (Group group : Group.values()) {
			this.addRenderableWidget(new VolumeSlider(left, y, group));
			this.addRenderableWidget(Button.builder(Component.translatable("options.eclipseblade.sounds.test"), button -> this.test(group))
					.bounds(left + SLIDER_WIDTH + GAP, y, TEST_WIDTH, 20).build());
			y += ROW_HEIGHT;
		}
		int half = (SLIDER_WIDTH + TEST_WIDTH) / 2;
		this.addRenderableWidget(Button.builder(Component.translatable("options.eclipseblade.sounds.reset"), button -> {
			SwordSounds.reset();
			this.rebuildWidgets();
		}).bounds(left, this.height - 27, half, 20).build());
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose())
				.bounds(left + half + GAP, this.height - 27, half, 20).build());
	}

	/** Goes through the player category, so the test is as loud as the sound will be in play. */
	private void test(Group group) {
		this.minecraft.getSoundManager().play(new SimpleSoundInstance(group.sample.getLocation(), SoundSource.PLAYERS, 1.0F, 1.0F,
				SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0.0, 0.0, 0.0, true));
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);
		graphics.drawCenteredString(this.font, this.title, this.width / 2, 13, 0xFFFFFF);
	}

	@Override
	public void removed() {
		SwordSounds.save();
	}

	@Override
	public void onClose() {
		this.minecraft.setScreen(this.parent);
	}

	private static class VolumeSlider extends AbstractSliderButton {
		private final Group group;

		private VolumeSlider(int x, int y, Group group) {
			super(x, y, SLIDER_WIDTH, 20, CommonComponents.EMPTY, SwordSounds.get(group) / 100.0);
			this.group = group;
			this.updateMessage();
		}

		@Override
		protected void updateMessage() {
			int percent = SwordSounds.get(this.group);
			this.setMessage(percent == 0
					? Component.translatable("options.eclipseblade.sounds.off", this.group.label())
					: Component.translatable("options.eclipseblade.sounds.value", this.group.label(), percent));
		}

		@Override
		protected void applyValue() {
			SwordSounds.set(this.group, Mth.floor(this.value * 100.0 + 0.5));
		}
	}
}
