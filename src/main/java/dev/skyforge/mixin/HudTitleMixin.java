package dev.skyforge.mixin;

import dev.skyforge.record.Recorder;
import dev.skyforge.util.MixinMarker;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Titel und Untertitel haben kein Fabric-Event: nur mitlesen für /skyforge record, nichts verändern. */
@Mixin(Hud.class)
public abstract class HudTitleMixin implements MixinMarker {
	@Inject(method = "setTitle", at = @At("HEAD"))
	private void skyforge$title(Component title, CallbackInfo ci) {
		Recorder.title("title", title);
	}

	@Inject(method = "setSubtitle", at = @At("HEAD"))
	private void skyforge$subtitle(Component subtitle, CallbackInfo ci) {
		Recorder.title("subtitle", subtitle);
	}
}
