package dev.changemenu;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.nio.file.Path;

public class ChangeMenuScreen extends Screen {
	private final Screen parent;
	private Text status = Text.empty();

	public ChangeMenuScreen(Screen parent) {
		super(Text.literal("Change menu"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int x = this.width / 2 - 100;
		int y = this.height / 4 + 10;

		addDrawableChild(ButtonWidget.builder(Text.literal("Main menu picture"), b -> pickPicture())
			.dimensions(x, y, 200, 20).build());

		addDrawableChild(ButtonWidget.builder(Text.literal("Main menu music"), b -> pickMusic())
			.dimensions(x, y + 24, 200, 20).build());

		addDrawableChild(ButtonWidget.builder(Text.literal("Reset picture"), b -> resetPicture())
			.dimensions(x, y + 60, 98, 20).build());

		addDrawableChild(ButtonWidget.builder(Text.literal("Reset music"), b -> resetMusic())
			.dimensions(x + 102, y + 60, 98, 20).build());

		addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close())
			.dimensions(x, this.height - 30, 200, 20).build());
	}

	private void pickPicture() {
		String chosen = FileDialogs.open("Select main menu picture", "Images (png, jpg, gif, bmp)",
			"*.png", "*.jpg", "*.jpeg", "*.gif", "*.bmp");
		if (chosen == null) return;
		try {
			Path p = Path.of(chosen);
			MenuBackground.load(p);          // throws if the file can't be read -> nothing changes
			Files.store(p, "image");
			status = Text.literal("Picture set: " + p.getFileName());
		} catch (Exception e) {
			ChangeMenuMod.LOGGER.error("Failed to load picture", e);
			status = Text.literal("Could not load picture: " + e.getMessage());
		}
	}

	private void pickMusic() {
		String chosen = FileDialogs.open("Select main menu music (OGG or WAV)", "Audio (ogg, wav)",
			"*.ogg", "*.wav", "*.aiff", "*.au");
		if (chosen == null) return;
		try {
			Path p = Path.of(chosen);
			MenuMusic.load(p);
			Files.store(p, "music");
			status = Text.literal("Music set: " + p.getFileName() + " (looping)");
		} catch (Exception e) {
			ChangeMenuMod.LOGGER.error("Failed to load music", e);
			status = Text.literal("Could not load audio: " + e.getMessage() + " (use OGG or WAV)");
		}
	}

	private void resetPicture() {
		try {
			MenuBackground.clear();
			Files.delete("image");
			status = Text.literal("Picture reset to default");
		} catch (Exception e) {
			status = Text.literal("Reset failed: " + e.getMessage());
		}
	}

	private void resetMusic() {
		try {
			MenuMusic.clear();
			Files.delete("music");
			status = Text.literal("Music reset to default");
		} catch (Exception e) {
			status = Text.literal("Reset failed: " + e.getMessage());
		}
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);
		context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 20, 0xFFFFFFFF);
		context.drawCenteredTextWithShadow(this.textRenderer, status, this.width / 2, this.height / 4 + 100, 0xFFFFFF55);
	}

	@Override
	public void close() {
		this.client.setScreen(parent);
	}
}
