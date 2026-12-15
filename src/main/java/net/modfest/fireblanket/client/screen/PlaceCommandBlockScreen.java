package net.modfest.fireblanket.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.network.chat.Component;

public class PlaceCommandBlockScreen extends Screen {
	public PlaceCommandBlockScreen() {
		super(Component.empty());
	}

	@Override
	protected void init() {
		super.init();
		this.addRenderableWidget(
			Button.builder(Component.literal("Continue..."), (bw) -> minecraft.gui.setScreen(null))
				.bounds((this.width / 2) + 50, (this.height / 2) + 58, 100, 20)
				.build()
		);
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {

	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		this.extractTransparentBackground(graphics);

		int w = this.width / 2;
		int h = this.height / 2;

		graphics.fill(w - 175, h - 80, w + 175, h + 80, 0xFFC6C6C6);
		graphics.fillGradient(w - 173, h - 78, w + 173, h + 56, 0xFF0000AA, 0xFF000066);
		graphics.text(minecraft.font, "We trust you have received the usual lecture from the local", w - 170, h - 75, 0xFFFFFFFF, false);
		graphics.text(minecraft.font, "Performance Witch. It usually boils down to these three things:", w - 170, h - 75 + 12, 0xFFFFFFFF, false);
		graphics.text(minecraft.font, "    #1) Ensure your command is performant.", w - 170, h - 75 + (12 * 3), 0xFFFFFFFF, false);
		graphics.text(minecraft.font, "    #2) Think before you type.", w - 170, h - 75 + (12 * 4), 0xFFFFFFFF, false);
		graphics.text(minecraft.font, "    #3) With great power comes great responsibility.", w - 170, h - 75 + (12 * 5), 0xFFFFFFFF, false);

		graphics.text(minecraft.font, "This message shows only once.", w - 170, h + 63, 0xFF404040, false);

		super.extractRenderState(graphics);
	}
}
