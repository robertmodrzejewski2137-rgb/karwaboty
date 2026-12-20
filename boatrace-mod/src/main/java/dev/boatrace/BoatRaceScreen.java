package dev.boatrace;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Menu otwierane klawiszem B: meta, Start wyscigu, Stop. */
public class BoatRaceScreen extends Screen {
	private ButtonWidget finishButton;
	private ButtonWidget startButton;
	private ButtonWidget stopButton;

	public BoatRaceScreen() {
		super(Text.literal("Boat Race"));
	}

	@Override
	protected void init() {
		int w = 160;
		int h = 20;
		int cx = this.width / 2;
		int top = this.height / 2 - 30;

		finishButton = ButtonWidget.builder(Text.literal("Ustaw start/mete tutaj"), b -> {
			RaceManager.setFinishHere(this.client);
			refresh();
		}).dimensions(cx - w / 2, top, w, h).build();

		startButton = ButtonWidget.builder(Text.literal("Start wyscigu"), b -> {
			RaceManager.start(this.client);
			this.close();
		}).dimensions(cx - w / 2, top + 24, w, h).build();

		stopButton = ButtonWidget.builder(Text.literal("Stop"), b -> {
			RaceManager.stop();
			refresh();
		}).dimensions(cx - w / 2, top + 48, w, h).build();

		ButtonWidget closeButton = ButtonWidget.builder(Text.literal("Zamknij"), b -> this.close())
			.dimensions(cx - w / 2, top + 76, w, h).build();

		addDrawableChild(finishButton);
		addDrawableChild(startButton);
		addDrawableChild(stopButton);
		addDrawableChild(closeButton);
		refresh();
	}

	private void refresh() {
		finishButton.active = !RaceManager.racing;
		startButton.active = !RaceManager.racing;
		stopButton.active = RaceManager.racing || BoatRaceClient.autopilot;
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);
		int cx = this.width / 2;
		int y = this.height / 2 - 78;

		context.drawCenteredTextWithShadow(this.textRenderer, this.title, cx, y, 0xFFFFFF);

		String line1 = "Meta: " + (RaceManager.finish == null ? "nie ustawiona" : "ustawiona")
			+ "  |  Autopilot: " + (BoatRaceClient.autopilot ? "ON" : "off");
		context.drawCenteredTextWithShadow(this.textRenderer, Text.literal(line1), cx, y + 14, 0xAAAAAA);

		String line2;
		int color = 0xAAAAAA;
		if (RaceManager.racing) {
			line2 = "Okrazenie " + (RaceManager.myLaps + 1) + "/" + RaceManager.TOTAL_LAPS
				+ "  |  miejsce ~" + RaceManager.livePosition + "/" + (RaceManager.OPPONENTS + 1);
			color = RaceManager.livePosition <= RaceManager.TOP ? 0x55FF55 : 0xFF5555;
		} else if (RaceManager.finalPosition > 0) {
			line2 = "Wynik: miejsce " + RaceManager.finalPosition + "/" + (RaceManager.OPPONENTS + 1);
			color = RaceManager.finalPosition <= RaceManager.TOP ? 0x55FF55 : 0xFF5555;
		} else {
			line2 = "Wyscig: " + RaceManager.TOTAL_LAPS + " okrazenia, cel top " + RaceManager.TOP;
		}
		context.drawCenteredTextWithShadow(this.textRenderer, Text.literal(line2), cx, y + 28, color);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
