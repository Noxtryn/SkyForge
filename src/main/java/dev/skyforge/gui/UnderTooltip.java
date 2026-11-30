package dev.skyforge.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/**
 * Drawing beside and on a menu that has to stay under the item tooltip (from SkyGlass, MIT, same author): Minecraft draws the tooltip
 * at the very end, and Fabric's {@code ScreenEvents.afterExtract} runs after it - whatever was drawn there covered the tooltip. These
 * run just before it ({@code mixin.ScreenMixin}). Dropped with the screen; register in {@code AFTER_INIT}.
 */
public final class UnderTooltip {
	private UnderTooltip() {
	}

	@FunctionalInterface
	public interface Draw {
		void draw(Screen screen, GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick);
	}

	private static final Map<Screen, List<Draw>> BY_SCREEN = new WeakHashMap<>();
	/** The mixin ran at least once; until then (or if it never applies) Fabric's later event draws. */
	private static boolean hooked;

	public static void init() {
		ScreenEvents.BEFORE_INIT.register((mc, screen, w, h) -> BY_SCREEN.remove(screen));
	}

	public static void register(Screen screen, Draw draw) {
		List<Draw> list = BY_SCREEN.get(screen);
		if (list == null) {
			list = new ArrayList<>();
			BY_SCREEN.put(screen, list);
			ScreenEvents.afterExtract(screen).register((s, g, mx, my, pt) -> {
				if (!hooked) run(s, g, mx, my, pt);
			});
			ScreenEvents.remove(screen).register(BY_SCREEN::remove);
		}
		list.add(draw);
	}

	/** From {@code ScreenMixin}, right before the tooltip. */
	public static void fire(Screen screen, GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		hooked = true;
		run(screen, g, mouseX, mouseY, partialTick);
	}

	private static void run(Screen screen, GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		List<Draw> list = BY_SCREEN.get(screen);
		if (list == null) return;
		for (int i = 0; i < list.size(); i++) list.get(i).draw(screen, g, mouseX, mouseY, partialTick);
	}
}
