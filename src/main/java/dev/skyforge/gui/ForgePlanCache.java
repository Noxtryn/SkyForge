package dev.skyforge.gui;

import dev.skyforge.SkyForge;
import dev.skyforge.config.ForgePlanStore;
import dev.skyforge.config.ForgeStockStore;
import dev.skyforge.forge.ForgeCatalog;
import dev.skyforge.forge.ForgeDb;
import dev.skyforge.forgeplan.ForgePlanResult;
import dev.skyforge.forgeplan.ForgePlanner;

/**
 * The result of the active forge plan, for every page (Planner, Home, later HUD and assistant) - like {@code PlanCache}. Worked out
 * again only when the goals, the switches or what you have change (counters compared, cheap); the forge planner takes milliseconds,
 * so it runs right there, never in every frame.
 */
public final class ForgePlanCache {
	private static ForgePlanResult result;
	private static String key = "";
	private static int version;

	private ForgePlanCache() {
	}

	/** The current result, or null while the forge data loads (or without goals: an empty result). */
	public static ForgePlanResult result() {
		poll();
		return result;
	}

	/** Counts every new result (pages build anew when it changes). */
	public static int version() {
		return version;
	}

	private static int seenForge = -1;

	/**
	 * Slots and Quick Forge from the game (forge menu, tab list, Heart of the Mountain) into the active plan, while the plan says "from
	 * the game" (a change by hand on the planner page turns that off).
	 */
	private static void useGameForge() {
		int r = dev.skyforge.config.ForgeSlotsStore.revision();
		if (r == seenForge) return;
		seenForge = r;
		dev.skyforge.forgeplan.ForgeProfile p = ForgePlanStore.active();
		if (!p.fromGame) return;
		dev.skyforge.slots.ForgeSlots fs = dev.skyforge.config.ForgeSlotsStore.get();
		boolean changed = false;
		if (fs.count() > 0 && p.slots != dev.skyforge.forgeplan.ForgeProfile.clampSlots(fs.count())) {
			p.slots = dev.skyforge.forgeplan.ForgeProfile.clampSlots(fs.count());
			changed = true;
		}
		if (fs.quickForge() >= 0) {
			int q = (int) Math.max(0, Math.min(30, Math.round(fs.quickForge())));
			if (q != p.quickForge) {
				p.quickForge = q;
				changed = true;
			}
		}
		if (changed) ForgePlanStore.changed();
	}

	/** Make the next {@link #poll} take the game's forge values again (after "use the game's values" was switched on). */
	public static void forgeChanged() {
		seenForge = -1;
	}

	/** Works the plan out again if something changed; true when there is a new result. */
	public static boolean poll() {
		ForgeCatalog c = ForgeDb.get();
		if (c == null) return false;
		useGameForge();
		String k = ForgePlanStore.revision() + "|" + ForgePlanStore.active().name + "|" + ForgeStockStore.revision();
		if (k.equals(key)) return false;
		key = k;
		try {
			result = ForgePlanner.compute(c, ForgePlanStore.active(), ForgeStockStore.snapshot());
		} catch (Exception e) {
			SkyForge.LOG.error("SkyForge: forge plan failed", e);
			result = null;
		}
		version++;
		return true;
	}
}
