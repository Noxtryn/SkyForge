package dev.skyforge.gui;

import dev.skyforge.SkyForge;
import dev.skyforge.ui.Argb;
import dev.skyforge.ui.Canvas;
import dev.skyforge.ui.Palette;
import dev.skyforge.util.Guard;
import net.minecraft.resources.Identifier;

/**
 * The app icons of the pages (redesign R5, 30.11.2026): drawn in tools/icons/apps.html in SkyGlass's style (squircle, gradient, white
 * symbol), rendered by tools/icons/render-apps.mjs into two sheets of 8 columns - 64 px and 128 px cells; the smallest that is at least
 * as big as the icon on screen is used (linear filtering, so nothing flickers). Masters in 1024 x 1024 under docs/brand/app-icons/.
 * Should drawing fail, the coloured square with the white symbol shows as before.
 */
public final class AppIcons {
	private static final Identifier SMALL = Identifier.fromNamespaceAndPath(SkyForge.MOD_ID, "textures/gui/apps_64.png");
	private static final Identifier LARGE = Identifier.fromNamespaceAndPath(SkyForge.MOD_ID, "textures/gui/apps_128.png");
	private static final String GUARD = "app-icons";

	private AppIcons() {}

	/** The cell in the sheet (order of tools/icons/apps.html). */
	static int index(DashboardPage p) {
		return switch (p) {
			case HOME -> 0;
			case PLANNER -> 1;
			case FORGE -> 2;
			case TASKS -> 3;
			case ITEMS -> 4;
			case MATERIALS -> 5;
			case PROFILE -> 6;
			case HUD -> 7;
			case SETTINGS -> 8;
			default -> -1;
		};
	}

	/** The page's app icon, {@code size} units square. */
	public static void draw(Canvas c, DashboardPage p, int x, int y, int size) {
		int i = index(p);
		if (i >= 0 && !Guard.disabled(GUARD)) {
			try {
				boolean large = size * c.pixelScale() > 64;
				int cell = large ? 128 : 64;
				c.sprite(large ? LARGE : SMALL, 8 * cell, 2 * cell, (i % 8) * cell, (i / 8) * cell, cell, x, y, size);
				return;
			} catch (Throwable t) {
				Guard.fail(GUARD, t);
			}
		}
		c.round(x, y, size, size, size * 0.28f, 0xFF000000 | p.tint);
		c.icon(p.icon, x + (size - dev.skyforge.ui.Ui.ICON) / 2f, y + (size - dev.skyforge.ui.Ui.ICON) / 2f, 1, 0xFFFFFFFF);
	}
}
