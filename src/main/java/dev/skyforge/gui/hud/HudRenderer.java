package dev.skyforge.gui.hud;

import dev.skyforge.SkyForge;
import dev.skyforge.config.Settings;
import dev.skyforge.hud.ForgeHud;
import dev.skyforge.hud.HudPlacement;
import dev.skyforge.read.StockReader;
import dev.skyforge.tasks.Places;
import dev.skyforge.ui.Canvas;
import dev.skyforge.ui.widget.Ctx;
import dev.skyforge.util.Guard;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;

/**
 * Draws the forge HUD card in the game (its own id, {@code skyforge:forge_hud}, so it never meets SkyAttribute's card). Shown only in
 * SkyBlock - on the mining islands by default, or everywhere - with something to show, not with the interface hidden (F1) or the
 * debug screen (F3); with the chat open yes, with other menus by setting. Its own whole-pixel size, placed as an anchor plus a share of
 * the screen. An error turns off only the HUD (Guard).
 */
public final class HudRenderer {
	private static final Ctx CTX = new Ctx();
	private static final HudCard CARD = new HudCard();
	private static int laidView = -1, laidSettings = -1;
	private static volatile long lastNanos;

	private HudRenderer() {
	}

	public static void register() {
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(SkyForge.MOD_ID, "forge_hud"), (g, delta) -> Guard.run(HudState.GUARD, () -> render(g)));
	}

	/** Screen pixels per design unit of the HUD (whole pixels: text stays sharp). */
	public static int unit(Minecraft mc) {
		int gui = Math.max(1, (int) Math.round(mc.getWindow().getGuiScale()));
		return switch (Settings.get().hudSize) {
			case Settings.SIZE_SMALL -> Math.max(1, gui - 2);
			case Settings.SIZE_LARGE -> gui;
			default -> Math.max(1, gui - 1);
		};
	}

	public static HudPlacement.Placement placement() {
		Settings s = Settings.get();
		return new HudPlacement.Placement(s.hudAnchorX, s.hudAnchorY, s.hudFx, s.hudFy);
	}

	/** Whether the card is on screen now (also for the "auto" title: no title while the card shows the slot). */
	public static boolean visible(Minecraft mc) {
		Settings s = Settings.get();
		if (!s.hudEnabled || mc.player == null || mc.level == null || mc.gui.hud.isHidden() || mc.debugEntries.isOverlayVisible()) return false;
		Screen sc = mc.gui.screen();
		if (sc instanceof HudEditScreen) return false; // draws the card itself
		if (sc != null && !(sc instanceof ChatScreen) && !s.hudInMenus) return false;
		if (!StockReader.inSkyBlock()) return false;
		boolean guide = !dev.skyforge.gui.guide.GuideRuntime.hudLine().isEmpty();
		if (!guide && !"skyblock".equals(s.hudWhere) && !Places.miningArea(StockReader.area())) return false;
		return guide || !HudState.view().empty();
	}

	/** The last drawing time in nanoseconds (0 = nothing drawn). */
	public static long lastNanos() {
		return lastNanos;
	}

	static void layout(HudCard card, ForgeHud.View v) {
		card.layout(v, Settings.get().hudDetailed);
	}

	private static void render(GuiGraphicsExtractor g) {
		dev.skyforge.ui.SkyGlassLook.poll();
		long t0 = System.nanoTime();
		Minecraft mc = Minecraft.getInstance();
		if (!visible(mc)) {
			lastNanos = 0;
			return;
		}
		ForgeHud.View v = HudState.view();
		if (HudState.revision() != laidView || Settings.revision() != laidSettings) {
			layout(CARD, v);
			laidView = HudState.revision();
			laidSettings = Settings.revision();
		}
		int s = unit(mc);
		int gui = Math.max(1, (int) Math.round(mc.getWindow().getGuiScale()));
		int sw = mc.getWindow().getWidth() / s, sh = mc.getWindow().getHeight() / s;
		g.pose().pushMatrix();
		Canvas c = new Canvas(g, s);
		try {
			g.pose().scale(s / (float) gui, s / (float) gui);
			CTX.c = c;
			CTX.motion.frame();
			int[] p = HudPlacement.position(placement(), sw, sh, CARD.width(), CARD.height());
			CARD.render(CTX, p[0], p[1], Settings.get().hudOpacity);
			c.flush();
		} catch (RuntimeException e) {
			c.unwind();
			throw e;
		} finally {
			g.pose().popMatrix();
		}
		lastNanos = System.nanoTime() - t0;
	}
}
