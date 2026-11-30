package dev.skyforge.forgeplan;

import dev.skyforge.forge.ForgeData;
import dev.skyforge.forge.ForgePlan;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Plays the forge forward in time (no Minecraft, tested): which part goes into which slot when, so that the goals are done as early as
 * possible - the part whose chain is longest first, no slot left empty while something can start, crafting done at once when its
 * ingredients are there. Starts from the slots as they are (running ones free up at their end and hand over what they make; ready ones
 * hand it over now) and from what you have.
 * <p>
 * Two ways: with what you have ({@code assumeMaterials} false - it stops where a raw material is missing and says which), or as if
 * every raw material were there (when is it done once you have collected everything).
 */
public final class ForgeScheduler {
	private ForgeScheduler() {
	}

	/** How many forge runs are played at most (a bigger plan is "too big to time"). */
	static final int MAX_RUNS = 6000;

	/** A slot as it is now: free at (ms; now for an empty one), and what it hands over then (null: nothing). */
	public record SlotNow(int number, long freeAt, String item) {
	}

	/** One forge run: in which slot, what, from when to when (ms). {@code now}: it can start right now. */
	public record Run(int slot, String item, long start, long end, boolean now) {
	}

	/** The result: every run in time, when all is done (ms; -1 when materials are missing or too big), what is missing. */
	public record Schedule(List<Run> runs, long doneAt, Map<String, Long> missing, boolean tooBig, int freeNow, long forgeEnds) {
		/** The runs that can start right now. */
		public List<Run> startNow() {
			List<Run> l = new ArrayList<>();
			for (Run r : runs) if (r.now()) l.add(r);
			return l;
		}
	}

	private static final class Job {
		final ForgePlan.Step step;
		final ForgeData.Recipe recipe;
		long left;

		Job(ForgePlan.Step step, ForgeData.Recipe recipe, long left) {
			this.step = step;
			this.recipe = recipe;
			this.left = left;
		}
	}

	private record Busy(int slot, long at, String item, int count) {
	}

	/**
	 * @param plan the plan of all goals (its steps, Quick Forge in its times)
	 * @param have what you have now (not what is in the forge)
	 * @param slots the slots as they are; fewer than {@code slotCount}: the rest are free now
	 */
	public static Schedule run(ForgePlan plan, Map<String, Long> have, List<SlotNow> slots, int slotCount, long now, boolean assumeMaterials) {
		Map<String, Long> inv = new HashMap<>();
		if (have != null) have.forEach((k, v) -> {
			if (v != null && v > 0) inv.put(k, v);
		});
		Map<String, Job> jobs = new LinkedHashMap<>();
		for (ForgePlan.Step s : plan.order) {
			ForgeData.Recipe r = ForgeData.recipe(s.id());
			if (r != null && s.crafts() > 0) jobs.put(s.id(), new Job(s, r, s.crafts()));
		}
		// the slots: busy ones hand over their item when they end; what runs counts against the runs still to do
		PriorityQueue<Busy> busy = new PriorityQueue<>(Comparator.comparingLong(Busy::at).thenComparingInt(Busy::slot));
		long planEnds = now; // a part of the plan already in the forge: the goals cannot be done before it is
		List<Integer> free = new ArrayList<>();
		int count = Math.max(1, Math.max(slotCount, slots.size()));
		boolean[] known = new boolean[count + 1];
		for (SlotNow s : slots) {
			if (s.number() < 1 || s.number() > count) continue;
			known[s.number()] = true;
			if (s.item() != null && !s.item().isEmpty()) {
				Job j = jobs.get(s.item());
				int made = j != null ? j.recipe.count() : Math.max(1, recipeCount(s.item()));
				if (j != null && j.left > 0) {
					j.left--;
					for (ForgeData.Ing in : j.recipe.inputs()) unneed(jobs, in.id(), in.amount(), 0);
				}
				if (s.freeAt() > now) {
					busy.add(new Busy(s.number(), s.freeAt(), s.item(), made));
					if (j != null) planEnds = Math.max(planEnds, s.freeAt());
				}
				else {
					inv.merge(s.item(), (long) made, Long::sum);
					free.add(s.number());
				}
			} else if (s.freeAt() > now) busy.add(new Busy(s.number(), s.freeAt(), null, 0));
			else free.add(s.number());
		}
		for (int n = 1; n <= count; n++) if (!known[n]) free.add(n);
		free.sort(Integer::compare);
		int freeNow = free.size();

		List<Run> runs = new ArrayList<>();
		long t = now, forgeEnds = planEnds;
		boolean tooBig = false;
		while (true) {
			// what ended by now hands over
			while (!busy.isEmpty() && busy.peek().at() <= t) {
				Busy b = busy.poll();
				if (b.item() != null) inv.merge(b.item(), (long) b.count(), Long::sum);
				free.add(b.slot());
			}
			free.sort(Integer::compare);
			craftAll(jobs, inv, assumeMaterials);
			// fill the free slots: the longest chain first
			while (!free.isEmpty()) {
				Job best = null;
				for (Job j : jobs.values()) {
					if (j.left <= 0 || !j.recipe.forge() || !canRun(j, inv, jobs, assumeMaterials)) continue;
					if (best == null || j.step.chain() > best.step.chain() || j.step.chain() == best.step.chain() && j.step.seconds() > best.step.seconds()) best = j;
				}
				if (best == null) break;
				take(best, inv, jobs, assumeMaterials);
				best.left--;
				int slot = free.remove(0);
				long end = t + Math.max(1, best.step.seconds()) * 1000;
				runs.add(new Run(slot, best.step.id(), t, end, t == now));
				busy.add(new Busy(slot, end, best.step.id(), best.recipe.count()));
				forgeEnds = Math.max(forgeEnds, end);
				if (runs.size() >= MAX_RUNS) {
					tooBig = true;
					break;
				}
			}
			if (tooBig || busy.isEmpty()) break;
			t = busy.peek().at();
		}
		craftAll(jobs, inv, assumeMaterials);
		boolean done = !tooBig;
		for (Job j : jobs.values()) if (j.left > 0) done = false;
		Map<String, Long> missing = new LinkedHashMap<>();
		if (!done && !tooBig) missing(jobs, inv, missing);
		long doneAt = done ? forgeEnds : -1;
		return new Schedule(List.copyOf(runs), doneAt, missing, tooBig, freeNow, forgeEnds);
	}

	/** {@code items} of a part are no longer needed (they are in the forge already): so are the runs that would make them, down the tree. */
	private static void unneed(Map<String, Job> jobs, String id, long items, int depth) {
		Job j = jobs.get(id);
		if (j == null || items <= 0 || depth > 32) return;
		long runs = Math.min(j.left, (items + j.recipe.count() - 1) / j.recipe.count());
		if (runs <= 0) return;
		j.left -= runs;
		for (ForgeData.Ing in : j.recipe.inputs()) if (!ForgeData.COINS.equals(in.id())) unneed(jobs, in.id(), in.amount() * runs, depth + 1);
	}

	private static int recipeCount(String id) {
		ForgeData.Recipe r = ForgeData.recipe(id);
		return r == null ? 1 : r.count();
	}

	/** An id the scheduler makes itself (a step of the plan); everything else is a material. */
	private static boolean made(String id, Map<String, Job> jobs) {
		return jobs.containsKey(id);
	}

	private static boolean canRun(Job j, Map<String, Long> inv, Map<String, Job> jobs, boolean assume) {
		for (ForgeData.Ing in : j.recipe.inputs()) {
			if (ForgeData.COINS.equals(in.id())) continue;
			if (assume && !made(in.id(), jobs)) continue;
			if (inv.getOrDefault(in.id(), 0L) < need(j.recipe, in.id())) return false;
		}
		return true;
	}

	/** An ingredient in several places of the recipe counts with their sum. */
	private static long need(ForgeData.Recipe r, String id) {
		long n = 0;
		for (ForgeData.Ing x : r.inputs()) if (x.id().equals(id)) n += x.amount();
		return n;
	}

	private static void take(Job j, Map<String, Long> inv, Map<String, Job> jobs, boolean assume) {
		java.util.Set<String> done = new java.util.HashSet<>();
		for (ForgeData.Ing in : j.recipe.inputs()) {
			if (ForgeData.COINS.equals(in.id()) || !done.add(in.id())) continue;
			if (assume && !made(in.id(), jobs)) continue;
			long left = inv.getOrDefault(in.id(), 0L) - need(j.recipe, in.id());
			if (left > 0) inv.put(in.id(), left);
			else inv.remove(in.id());
		}
	}

	/** Every craft (no forge) as often as its ingredients allow and the plan wants, bottom up. */
	private static void craftAll(Map<String, Job> jobs, Map<String, Long> inv, boolean assume) {
		boolean any = true;
		while (any) {
			any = false;
			for (Job j : jobs.values()) {
				if (j.recipe.forge()) continue;
				while (j.left > 0 && canRun(j, inv, jobs, assume)) {
					take(j, inv, jobs, assume);
					j.left--;
					inv.merge(j.step.id(), (long) j.recipe.count(), Long::sum);
					any = true;
				}
			}
		}
	}

	/** What the runs still to do lack: per run, what is not there, summed (raw materials and parts no step makes). */
	private static void missing(Map<String, Job> jobs, Map<String, Long> inv, Map<String, Long> out) {
		Map<String, Long> need = new HashMap<>();
		for (Job j : jobs.values()) {
			if (j.left <= 0) continue;
			for (ForgeData.Ing in : j.recipe.inputs()) {
				if (ForgeData.COINS.equals(in.id()) || made(in.id(), jobs)) continue;
				need.merge(in.id(), in.amount() * j.left, Long::sum);
			}
		}
		need.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).forEach(e -> {
			long m = e.getValue() - inv.getOrDefault(e.getKey(), 0L);
			if (m > 0) out.put(e.getKey(), m);
		});
	}
}
