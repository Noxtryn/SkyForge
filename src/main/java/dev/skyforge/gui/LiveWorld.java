package dev.skyforge.gui;

import dev.skyforge.assistant.World;
import dev.skyforge.config.ForgePlanStore;
import dev.skyforge.config.ForgeSlotsStore;
import dev.skyforge.config.ForgeStockStore;
import dev.skyforge.config.TodoStore;
import dev.skyforge.forge.ForgeCatalog;
import dev.skyforge.forge.ForgeDb;
import dev.skyforge.forgeplan.ForgePlanResult;
import dev.skyforge.forgeplan.ForgeProfile;
import dev.skyforge.forgeplan.ForgeScheduler;
import dev.skyforge.slots.ForgeSlots;
import dev.skyforge.stock.StockBook;
import dev.skyforge.tasks.TaskEngine;
import dev.skyforge.tasks.TodoList;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The assistant's world in the game: the stores and caches behind {@link World}. */
public final class LiveWorld implements World {
	public static final LiveWorld INSTANCE = new LiveWorld();

	private LiveWorld() {
	}

	public ForgeCatalog catalog() {
		return ForgeDb.get();
	}

	public ForgeProfile profile() {
		return ForgePlanStore.active();
	}

	public List<String> profileNames() {
		List<String> l = new ArrayList<>();
		for (ForgeProfile p : ForgePlanStore.all()) l.add(p.name);
		return l;
	}

	public boolean switchProfile(String name) {
		for (ForgeProfile p : ForgePlanStore.all()) if (p.name.equals(name)) {
			ForgePlanStore.switchTo(p);
			return true;
		}
		return false;
	}

	public void createProfile(String name) {
		ForgePlanStore.create(name);
	}

	public void changed() {
		ForgePlanStore.changed();
	}

	public Map<String, Long> stock() {
		return ForgeStockStore.snapshot();
	}

	public String where(String id) {
		StockBook b = ForgeStockStore.book();
		if (b.byHand(id)) return "set by hand";
		List<String> parts = new ArrayList<>();
		for (StockBook.Where w : b.where(id)) parts.add(w.label().toLowerCase(Locale.ROOT) + " " + String.format(Locale.ROOT, "%,d", w.count()));
		return String.join(" · ", parts);
	}

	public void setStock(String id, long n) {
		ForgeStockStore.set(id, n);
	}

	public ForgePlanResult plan() {
		return ForgePlanCache.result();
	}

	public ForgeScheduler.Schedule schedule() {
		return ForgeScheduleCache.real();
	}

	public List<TaskEngine.Task> tasks() {
		return TasksCache.tasks();
	}

	public List<TaskEngine.DayItem> day() {
		return TasksCache.day();
	}

	public ForgeSlots slots() {
		return ForgeSlotsStore.get();
	}

	public int slotCount() {
		return ForgeScheduleCache.slotCount();
	}

	public TodoList todos() {
		return TodoStore.get();
	}

	public void todosChanged() {
		TodoStore.changed();
	}

	public long now() {
		return System.currentTimeMillis();
	}
}
