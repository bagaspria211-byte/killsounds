package com.killsounds;

import com.killsounds.client.KillSoundsScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class KillSoundsClient implements ClientModInitializer {
	public static final String MOD_ID = "killsounds";
	public static final Logger LOGGER = LoggerFactory.getLogger("KillSounds");

	public static KeyMapping openGuiKey;

	@Override
	public void onInitializeClient() {
		KillSoundsConfig.load();
		SoundEngine.ensureDir();

		KeyMapping.Category category = KeyMapping.Category.register(
				Identifier.fromNamespaceAndPath(MOD_ID, "main"));

		// Default tombol K; bisa diganti di Options > Controls > Key Binds > "Kill Sounds"
		openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.killsounds.open_gui",
				InputConstants.Type.KEYSYM,
				InputConstants.KEY_K,
				category));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (openGuiKey.consumeClick()) {
				if (client.screen == null) {
					client.setScreen(new KillSoundsScreen(null));
				}
			}
		});

		KillTracker.init();

		// Decode sound terpilih di background supaya kill pertama tidak delay.
		String selected = KillSoundsConfig.get().selected;
		if (!selected.isEmpty()) {
			SoundEngine.preload(selected);
		}
	}
}
