package dev.skyforge.gui;

import dev.skyforge.config.ForgeSlotsStore;
import dev.skyforge.config.ForgeStockStore;
import dev.skyforge.forge.ForgeData;
import dev.skyforge.forge.ForgePlan;
import dev.skyforge.forgeplan.ForgePlanResult;
import dev.skyforge.tasks.RateMeter;
import dev.skyforge.tasks.TaskEngine;
import java.util.List;

/**
 * The tasks and the day plan of the active plan (Tasks page, Home, the assistant column, later the HUD): made again only when the plan,
 * the schedule, the slots or the minute changes. Also keeps your pace per material ({@link #observe}, every 20 seconds in SkyBlock).
 */
public final class TasksCache {
	private static final RateMeter RATES = new RateMeter();
	private static List<TaskEngine.Task> tasks = List.of();
	private static List<TaskEngine.DayItem> day = List.of();
	private static String key = "";
	private static int version;

	private TasksCache() {
	}

	public static List<TaskEngine.Task> tasks() {
		poll();
		return tasks;
	}

	public static List<TaskEngine.DayItem> day() {
		poll();
		return day;
	}

	public static int version() {
		poll();
		return version;
	}

	/** Your pace: the totals of the materials the plan still needs (from the stock reader, every 20 seconds). */
	public static void observe() {
		ForgePlanResult r = ForgePlanCache.result();
		if (r == null || r.plan == null) return;
		long now = System.currentTimeMillis();
		for (ForgePlan.Line l : r.plan.collectNext) {
			if (ForgeData.COINS.equals(l.id)) continue;
			RATES.observe(l.id, ForgeStockStore.count(l.id), now);
		}
	}

	private static void poll() {
		long now = System.currentTimeMillis();
		String k = ForgePlanCache.version() + "|" + ForgeScheduleCache.version() + "|" + ForgeSlotsStore.revision() + "|" + now / 60_000;
		if (k.equals(key)) return;
		key = k;
		version++;
		try {
			TaskEngine.Input in = new TaskEngine.Input(ForgePlanCache.result(), ForgeScheduleCache.real(), ForgeSlotsStore.get().slots(), RATES.rates(now), now, null);
			tasks = TaskEngine.build(in);
			day = TaskEngine.day(in, 24 * 3_600_000L);
		} catch (RuntimeException e) {
			dev.skyforge.SkyForge.LOG.error("SkyForge: tasks failed", e);
			tasks = List.of();
			day = List.of();
		}
	}
}
