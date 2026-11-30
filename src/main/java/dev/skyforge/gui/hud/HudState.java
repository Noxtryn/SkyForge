package dev.skyforge.gui.hud;

import dev.skyforge.config.ForgePlanStore;
import dev.skyforge.config.ForgeSlotsStore;
import dev.skyforge.config.Settings;
import dev.skyforge.forge.ForgeData;
import dev.skyforge.gui.ForgeScheduleCache;
import dev.skyforge.gui.TasksCache;
import dev.skyforge.hud.ForgeHud;
import dev.skyforge.read.StockReader;

/**
 * The HUD card's content, worked out again only when the slots, the tasks, the island, the settings or the minute change (a few times a
 * minute at most, never per frame).
 */
public final class HudState {
	static final String GUARD = "hud";
	private static ForgeHud.View view = ForgeHud.View.EMPTY;
	private static String key = "";
	private static int revision;

	private HudState() {
	}

	public static ForgeHud.View view() {
		long now = System.currentTimeMillis();
		String area = StockReader.area();
		String k = ForgeSlotsStore.revision() + "|" + TasksCache.version() + "|" + area + "|" + Settings.revision() + "|" + now / 30_000 + "|" + dev.skyforge.gui.guide.GuideRuntime.revision();
		if (!k.equals(key)) {
			key = k;
			Settings s = Settings.get();
			int qf = ForgePlanStore.active().quickForge;
			view = ForgeHud.build(ForgeSlotsStore.get().slots(), ForgeScheduleCache.slotCount(), now, TasksCache.tasks(), area, id -> {
				ForgeData.Recipe r = ForgeData.recipe(id);
				return r != null && r.forge() ? Math.round(r.seconds() * (100 - qf) / 100.0) : 0;
			}, s.hudShowNext, s.hudShowPlace);
			revision++;
		}
		return view;
	}

	/** Counts every new view (the card lays out again then). */
	public static int revision() {
		view();
		return revision;
	}
}
