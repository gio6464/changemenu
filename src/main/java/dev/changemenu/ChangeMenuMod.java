package dev.changemenu;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.List;

public class ChangeMenuMod implements ClientModInitializer {
	public static final String MOD_ID = "changemenu";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitializeClient() {
		// Load previously chosen picture / music
		ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
			try {
				Path img = Files.find("image");
				if (img != null) MenuBackground.load(img);
			} catch (Exception e) {
				LOGGER.error("Could not load saved menu picture", e);
			}
			try {
				Path music = Files.find("music");
				if (music != null) MenuMusic.load(music);
			} catch (Exception e) {
				LOGGER.error("Could not load saved menu music", e);
			}
		});

		ClientTickEvents.END_CLIENT_TICK.register(MenuMusic::tick);

		ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
			if (screen instanceof TitleScreen) addChangeMenuButton(client, screen);
		});
	}

	private static void addChangeMenuButton(MinecraftClient client, Screen screen) {
		List<ClickableWidget> buttons = Screens.getButtons(screen);
		String modsText = Text.translatable("modmenu.title").getString();

		ClickableWidget mods = null;
		for (ClickableWidget widget : buttons) {
			if (!(widget instanceof ButtonWidget)) continue;
			String s = widget.getMessage().getString();
			if (s.equals("Mods") || s.startsWith(modsText) || s.startsWith("Mods")) {
				mods = widget;
				break;
			}
		}

		ButtonWidget changeMenu;
		if (mods != null) {
			// Make room: push everything below the Mods button down one row
			int modsY = mods.getY();
			for (ClickableWidget widget : buttons) {
				if (widget.getY() > modsY) widget.setY(widget.getY() + 24);
			}
			changeMenu = ButtonWidget.builder(Text.literal("Change menu"),
					b -> client.setScreen(new ChangeMenuScreen(screen)))
				.dimensions(mods.getX(), modsY + 24, mods.getWidth(), 20)
				.build();
		} else {
			// Mod Menu not installed -> small button in the top-left corner
			changeMenu = ButtonWidget.builder(Text.literal("Change menu"),
					b -> client.setScreen(new ChangeMenuScreen(screen)))
				.dimensions(6, 6, 90, 20)
				.build();
		}
		buttons.add(changeMenu);
	}
}
