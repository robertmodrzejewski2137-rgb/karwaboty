package dev.boatrace;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class BoatRaceClient implements ClientModInitializer {
	public static boolean autopilot = false;

	private static KeyBinding toggleKey;
	private static KeyBinding menuKey;

	@Override
	public void onInitializeClient() {
		toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
			"key.boatrace.toggle",
			InputUtil.Type.KEYSYM,
			GLFW.GLFW_KEY_V,
			"category.boatrace"
		));

		menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
			"key.boatrace.menu",
			InputUtil.Type.KEYSYM,
			GLFW.GLFW_KEY_B,
			"category.boatrace"
		));

		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			if (client.player == null) return;

			// Podmieniamy input gracza na nasz (bez mixinow -> bezpieczne dla Sodium).
			if (!(client.player.input instanceof AutoBoatInput)) {
				client.player.input = new AutoBoatInput(client.player.input);
			}

			RaceManager.tick(client);

			while (menuKey.wasPressed()) {
				if (client.currentScreen == null) {
					client.setScreen(new BoatRaceScreen());
				}
			}

			while (toggleKey.wasPressed()) {
				autopilot = !autopilot;
				client.inGameHud.setOverlayMessage(
					Text.literal("Autopilot lodki: " + (autopilot ? "WLACZONY" : "wylaczony")),
					false
				);
			}
		});
	}
}
