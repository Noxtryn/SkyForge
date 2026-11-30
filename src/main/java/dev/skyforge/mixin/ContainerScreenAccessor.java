package dev.skyforge.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Where a menu lies on the screen (for the forge helper's panel and the frames on its slots). Only read - SkyForge has no way to click
 * a slot (the click invoker copied from SkyAttribute was taken out on purpose in 0.13.0).
 */
@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccessor {
	@Accessor("leftPos")
	int skyforge$leftPos();

	@Accessor("topPos")
	int skyforge$topPos();

	@Accessor("imageWidth")
	int skyforge$imageWidth();

	@Accessor("imageHeight")
	int skyforge$imageHeight();
}
