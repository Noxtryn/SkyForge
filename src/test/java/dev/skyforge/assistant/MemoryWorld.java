package dev.skyforge.assistant;

import dev.skyforge.forge.ForgeCatalog;
import dev.skyforge.forgeplan.ForgePlanResult;
import dev.skyforge.forgeplan.ForgePlanner;
import dev.skyforge.forgeplan.ForgeProfile;
import dev.skyforge.forgeplan.ForgeScheduler;
import dev.skyforge.slots.ForgeSlots;
import dev.skyforge.tasks.TaskEngine;
import dev.skyforge.tasks.TodoList;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A world in memory for the assistant's tests: profiles, stock, forge, own tasks; plan, schedule and tasks worked out like in the game. */
final class MemoryWorld implements World {
	final ForgeCatalog c;
	final List<ForgeProfile> profiles = new ArrayList<>();
	ForgeProfile active;
	final Map<String, Long> stock = new HashMap<>();
	ForgeSlots slots = new ForgeSlots();
	final TodoList todos = new TodoList();
	long now = 1_000_000_000L;
	int changes;

	MemoryWorld(ForgeCatalog c) {
		this.c = c;
		active = new ForgeProfile("Forge goals");
		profiles.add(active);
	}

	public ForgeCatalog catalog() {
		return c;
	}

	public ForgeProfile profile() {
		return active;
	}

	public List<String> profileNames() {
		List<String> l = new ArrayList<>();
		for (ForgeProfile p : profiles) l.add(p.name);
		return l;
	}

	public boolean switchProfile(String name) {
		for (ForgeProfile p : profiles) if (p.name.equals(name)) {
			active = p;
			return true;
		}
		return false;
	}

	public void createProfile(String name) {
		active = new ForgeProfile(name);
		profiles.add(active);
	}

	public void changed() {
		changes++;
	}

	public Map<String, Long> stock() {
		return stock;
	}

	public String where(String id) {
		return stock.containsKey(id) ? "sacks " + stock.get(id) : "";
	}

	public void setStock(String id, long n) {
		if (n > 0) stock.put(id, n);
		else stock.remove(id);
	}

	public ForgePlanResult plan() {
		return ForgePlanner.compute(c, active, stock);
	}

	public ForgeScheduler.Schedule schedule() {
		ForgePlanResult r = plan();
		if (r.plan == null) return null;
		List<ForgeScheduler.SlotNow> sn = new ArrayList<>();
		for (ForgeSlots.Slot s : slots.slots()) sn.add(new ForgeScheduler.SlotNow(s.number(), s.ready(now) ? now : s.doneAt(), s.itemId().isEmpty() ? null : s.itemId()));
		return ForgeScheduler.run(r.plan, stock, sn, slotCount(), now, false);
	}

	public List<TaskEngine.Task> tasks() {
		return TaskEngine.build(new TaskEngine.Input(plan(), schedule(), slots.slots(), Map.of(), now, null));
	}

	public List<TaskEngine.DayItem> day() {
		return TaskEngine.day(new TaskEngine.Input(plan(), schedule(), slots.slots(), Map.of(), now, null), 24 * 3_600_000L);
	}

	public ForgeSlots slots() {
		return slots;
	}

	public int slotCount() {
		return slots.count() > 0 ? slots.count() : active.slots;
	}

	public TodoList todos() {
		return todos;
	}

	public void todosChanged() {
		changes++;
	}

	public long now() {
		return now;
	}
}
