package danupon.elementalwings.client;

import danupon.elementalwings.client.TrailSettings.Size;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

public class TrailSettingsScreen extends Screen {
	private static final int WIDTH = 220;
	private final Screen parent;

	public TrailSettingsScreen(Screen parent) {
		super(Component.translatable("options.elementalwings.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int left = (this.width - WIDTH) / 2;
		int y = Math.max(34, this.height / 2 - 82);
		this.addRenderableWidget(CycleButton.onOffBuilder(TrailSettings.trails())
				.create(left, y, WIDTH, 20, Component.translatable("options.elementalwings.trails"), (button, on) -> TrailSettings.setTrails(on)));
		y += 24;
		this.addRenderableWidget(CycleButton.onOffBuilder(TrailSettings.otherTrails())
				.create(left, y, WIDTH, 20, Component.translatable("options.elementalwings.other_trails"), (button, on) -> TrailSettings.setOtherTrails(on)));
		y += 24;
		for (Size size : Size.values()) {
			this.addRenderableWidget(new SizeSlider(left, y, size));
			y += 24;
		}
		y += 8;
		this.addRenderableWidget(Button.builder(Component.translatable("options.elementalwings.reset"), button -> {
			TrailSettings.reset();
			this.rebuildWidgets();
		}).bounds(left, y, WIDTH / 2 - 2, 20).build());
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose())
				.bounds(this.width / 2 + 2, y, WIDTH / 2 - 2, 20).build());
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		super.render(graphics, mouseX, mouseY, delta);
		graphics.drawCenteredString(this.font, this.title, this.width / 2, 14, 0xFFFFFF);
	}

	@Override
	public void onClose() {
		this.minecraft.setScreen(this.parent);
	}

	@Override
	public void removed() {
		TrailSettings.save();
	}

	private static final class SizeSlider extends AbstractSliderButton {
		private final Size size;

		private SizeSlider(int x, int y, Size size) {
			super(x, y, WIDTH, 20, Component.empty(), (size.percent() - size.min) / (double) (size.max - size.min));
			this.size = size;
			this.updateMessage();
		}

		@Override
		protected void updateMessage() {
			this.setMessage(CommonComponents.optionNameValue(Component.translatable("options.elementalwings." + this.size.key),
					this.size.percent() == 0 ? CommonComponents.OPTION_OFF : Component.literal(this.size.percent() + "%")));
		}

		@Override
		protected void applyValue() {
			this.size.set(this.size.min + this.value * (this.size.max - this.size.min));
		}
	}
}
