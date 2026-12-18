package dev.changemenu.mixin;

import dev.changemenu.MenuBackground;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
public abstract class ScreenMixin {

	// Replaces the rotating panorama on the title screen with the custom picture / GIF.
	@Inject(method = "renderPanoramaBackground", at = @At("HEAD"), cancellable = true)
	private void changemenu$replacePanorama(DrawContext context, float deltaTicks, CallbackInfo ci) {
		Screen self = (Screen) (Object) this;
		if (self instanceof TitleScreen && MenuBackground.isActive()) {
			MenuBackground.render(context, self.width, self.height);
			ci.cancel();
		}
	}
}
