package dev.skyforge.gui;

import dev.skyforge.config.ForgePlanStore;
import dev.skyforge.config.ForgeSlotsStore;
import dev.skyforge.config.ForgeStockStore;
import dev.skyforge.forge.ForgeData;
import dev.skyforge.forge.ForgePlan;
import dev.skyforge.forgeplan.ForgePlanResult;
import dev.skyforge.forgeplan.ForgeScheduler;
import dev.skyforge.slots.ForgeSlots;
import java.util.ArrayList;
import java.util.List;

/**
 * The forge schedule of the active plan (Forge page, Home, later tasks and HUD): worked out again only when the plan, the slots or the
 * minute changes - with what you have, and as if every material were there.
 */
public final class ForgeScheduleCache {
	private static ForgeScheduler.Schedule real, ideal;
	private static String key = "";
	private static int version;

	private ForgeScheduleCache() {
	}

	/** With what you have (null while there is no plan). */
	public static ForgeScheduler.Schedule real() {
		poll();
		return real;
	}

	/** As if every raw material were there. */
	public static ForgeScheduler.Schedule ideal() {
		poll();
		return ideal;
	}

	public static int version() {
		poll();
		return version;
	}

	/** The slots as the scheduler sees them: running ones until their end (unknown end: a full run from now), ready ones free now. */
	public static List<ForgeScheduler.SlotNow> slotsNow(ForgeSlots fs, ForgePlan plan, long now) {
		List<ForgeScheduler.SlotNow> l = new ArrayList<>();
		for (ForgeSlots.Slot s : fs.slots()) {
			String id = s.itemId().isEmpty() ? null : s.itemId();
			if (s.empty()) l.add(new ForgeScheduler.SlotNow(s.number(), now, null));
			else if (s.ready(now)) l.add(new ForgeScheduler.SlotNow(s.number(), now, id));
			else {
				long end = s.doneAt() > 0 ? s.doneAt() : now + (id != null && plan != null ? plan.seconds(ForgeData.recipe(id)) * 1000 : 3_600_000L);
				l.add(new ForgeScheduler.SlotNow(s.number(), end, id));
			}
		}
		return l;
	}

	/** How many slots the forge has: as read, else as the plan says. */
	public static int slotCount() {
		int n = ForgeSlotsStore.get().count();
		return n > 0 ? n : ForgePlanStore.active().slots;
	}

	private static void poll() {
		ForgePlanResult r = ForgePlanCache.result();
		long now = System.currentTimeMillis();
		String k = ForgePlanCache.version() + "|" + ForgeSlotsStore.revision() + "|" + now / 60_000;
		if (k.equals(key)) return;
		key = k;
		version++;
		if (r == null || r.empty() || r.plan == null) {
			real = ideal = null;
			return;
		}
		ForgeSlots fs = ForgeSlotsStore.get();
		List<ForgeScheduler.SlotNow> slots = slotsNow(fs, r.plan, now);
		int count = slotCount();
		try {
			var have = ForgeStockStore.snapshot();
			real = ForgeScheduler.run(r.plan, have, slots, count, now, false);
			ideal = ForgeScheduler.run(r.plan, have, slots, count, now, true);
		} catch (RuntimeException e) {
			dev.skyforge.SkyForge.LOG.error("SkyForge: forge schedule failed", e);
			real = ideal = null;
		}
	}
}
