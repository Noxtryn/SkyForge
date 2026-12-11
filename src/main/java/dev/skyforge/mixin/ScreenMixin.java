package dev.skyforge.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The forge helper's frames and panel: drawn before the tooltip's own layer, so the tooltip covers them (see {@code gui.UnderTooltip}). */
@Mixin(Screen.class)
public abstract class ScreenMixin {
	@Inject(method = "extractRenderStateWithTooltipAndSubtitles", require = 0,
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;extractDeferredElements(IIF)V")) // #mc<26.4
			//#mc26.4 at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;extractDeferredElements()V"))
	private void skyforge$underTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) { // #mc<26.4
		dev.skyforge.gui.UnderTooltip.fire((Screen) (Object) this, graphics, mouseX, mouseY, partialTick); // #mc<26.4
	//#mc26.4 private void skyforge$underTooltip(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		//#mc26.4 dev.skyforge.gui.UnderTooltip.fire((Screen) (Object) this, graphics, graphics.mouseX(), graphics.mouseY(), graphics.partialTicks());
	}
}
