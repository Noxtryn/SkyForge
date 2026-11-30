package dev.skyforge.tasks;

import dev.skyforge.forge.ForgeData;
import dev.skyforge.forge.ForgePlan;
import dev.skyforge.forgeplan.ForgePlanResult;
import dev.skyforge.forgeplan.ForgeScheduler;
import dev.skyforge.slots.ForgeSlots;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Makes the tasks by itself (no Minecraft, tested): from the plan, what you have, the forge slots, the schedule, the clock and your pace.
 * Sorted by how much they bring the finish forward: collect a ready slot (it frees the slot) → start what goes in now → craft what a
 * forge run waits on → collect the raw materials the longest forging waits on (with where and how long at your pace) → coins → what
 * becomes ready later. A day plan lists what happens in the next 24 hours.
 */
public final class TaskEngine {
	private TaskEngine() {
	}

	public enum Kind {
		COLLECT_SLOT, START, CRAFT, GATHER, COINS, WAIT, DONE
	}

	/** A task: a key that stays the same while it is the same task, what to do, why/where, the item, a time (ms; 0 none), its rank. */
	public record Task(String key, Kind kind, String title, String detail, String item, long when, int rank) {
	}

	/** One thing of the day plan: when, what kind, and in words. */
	public record DayItem(long at, Kind kind, String text, String item) {
	}

	/** Everything the rules look at. {@code name}: id -> name; {@code rates}: items per hour of the materials. */
	public record Input(ForgePlanResult plan, ForgeScheduler.Schedule real, List<ForgeSlots.Slot> slots, Map<String, Double> rates, long now,
			Function<String, String> name) {
	}

	static final int MAX_GATHER = 6;

	public static List<Task> build(Input in) {
		List<Task> out = new ArrayList<>();
		long now = in.now();
		Function<String, String> name = in.name() == null ? ForgeData::name : in.name();
		// 1. ready slots: collect first, it frees the slot
		for (ForgeSlots.Slot s : in.slots()) {
			if (!s.ready(now) || s.empty()) continue;
			String what = s.item().isEmpty() ? "your item" : s.item();
			out.add(new Task("collect:" + s.number(), Kind.COLLECT_SLOT, "Collect " + what + " from slot " + s.number(), "It frees the slot for the next part.",
					s.itemId(), s.doneAt() > 0 ? s.doneAt() : now, 100));
		}
		ForgePlanResult r = in.plan();
		if (r == null || r.empty() || r.plan == null) {
			out.sort(ORDER);
			return out;
		}
		ForgePlan p = r.plan;
		if (r.complete) {
			out.add(new Task("done", Kind.DONE, "Every goal is done", "Pick the next goal on the Planner page.", null, 0, 1));
			out.sort(ORDER);
			return out;
		}
		// 2. start now (from the schedule: the longest chain first)
		Set<String> startNow = new HashSet<>();
		if (in.real() != null) {
			for (ForgeScheduler.Run run : in.real().startNow()) {
				startNow.add(run.item());
				out.add(new Task("start:" + run.slot() + ":" + run.item(), Kind.START, "Slot " + run.slot() + " is free - start " + name.apply(run.item()),
						"Everything it takes is there; ready in " + duration((run.end() - run.start()) / 1000) + ".", run.item(), run.end(),
						90 + (int) Math.min(9, chain(p, run.item()) / 21_600)));
			}
		}
		// 3. crafts you can do now - first the ones a forge run waits on
		for (ForgePlan.Step s : p.ready) {
			if (s.forge() || s.possible() <= 0) continue;
			String parent = forgeParent(p, s.id());
			long n = Math.min(s.possible(), s.crafts());
			String title = "Craft " + (n > 1 ? amount(n) + " × " : "") + name.apply(s.id());
			String detail = parent != null ? "Then " + name.apply(parent) + " can go into the forge." : "Craft it from what you have.";
			out.add(new Task("craft:" + s.id(), Kind.CRAFT, title, detail, s.id(), 0, parent != null ? 85 : 75));
		}
		// 4. raw materials: what the longest forging waits on first
		int g = 0;
		for (ForgePlan.Line l : p.collectNext) {
			if (ForgeData.COINS.equals(l.id) || l.missing() <= 0) continue;
			if (g >= MAX_GATHER) break;
			String place = Places.of(l.id);
			Double rate = in.rates() == null ? null : in.rates().get(l.id);
			StringBuilder d = new StringBuilder();
			if (place != null) d.append(place);
			if (rate != null && rate > 0) {
				if (!d.isEmpty()) d.append(" · ");
				d.append("~").append(duration(Math.round(l.missing() / rate * 3600))).append(" at your pace");
			}
			if (d.isEmpty()) d.append(l.chainAbove > 0 ? "Forging waits on it." : "The plan needs it.");
			out.add(new Task("gather:" + l.id, Kind.GATHER, "Collect " + amount(l.missing()) + " " + name.apply(l.id), d.toString(), l.id, 0, 70 - g));
			g++;
		}
		// 5. coins (Ironman: no Bazaar, the recipes ask for them)
		for (ForgePlan.Line l : p.raws) {
			if (ForgeData.COINS.equals(l.id) && l.missing() > 0) {
				out.add(new Task("coins", Kind.COINS, String.format(Locale.ROOT, "Coins: %,d missing", l.missing()),
						"The recipes ask for coins: sell to NPCs or take them from the bank.", ForgeData.COINS, 0, 50));
			}
		}
		// 6. what becomes ready later
		for (ForgeSlots.Slot s : in.slots()) {
			if (!s.running(now)) continue;
			String what = s.item().isEmpty() ? "Slot " + s.number() : s.item();
			out.add(new Task("wait:" + s.number(), Kind.WAIT, what + " is ready in " + (s.doneAt() > 0 ? duration((s.doneAt() - now) / 1000) : "a while"),
					"Slot " + s.number() + ".", s.itemId(), s.doneAt(), 30));
		}
		out.sort(ORDER);
		return out;
	}

	private static final Comparator<Task> ORDER = Comparator.comparingInt(Task::rank).reversed()
			.thenComparingLong(t -> t.when() <= 0 ? Long.MAX_VALUE : t.when()).thenComparing(Task::key);

	/** The forge step that takes this item, the one with the longest chain, or null. */
	static String forgeParent(ForgePlan p, String id) {
		String best = null;
		long chain = -1;
		for (ForgePlan.Step s : p.order) {
			if (!s.forge()) continue;
			ForgeData.Recipe rec = ForgeData.recipe(s.id());
			if (rec == null) continue;
			for (ForgeData.Ing in : rec.inputs()) {
				if (in.id().equals(id) && s.chain() > chain) {
					best = s.id();
					chain = s.chain();
				}
			}
		}
		return best;
	}

	private static long chain(ForgePlan p, String id) {
		for (ForgePlan.Step s : p.order) if (s.id().equals(id)) return s.chain();
		return 0;
	}

	/** The next 24 hours: slots that become ready, runs that start, when everything is done. */
	public static List<DayItem> day(Input in, long horizonMs) {
		List<DayItem> out = new ArrayList<>();
		long now = in.now(), end = now + horizonMs;
		Function<String, String> name = in.name() == null ? ForgeData::name : in.name();
		for (ForgeSlots.Slot s : in.slots()) {
			if (s.running(now) && s.doneAt() > now && s.doneAt() <= end) {
				out.add(new DayItem(s.doneAt(), Kind.COLLECT_SLOT, "Slot " + s.number() + ": " + (s.item().isEmpty() ? "ready" : s.item() + " ready"), s.itemId()));
			}
		}
		if (in.real() != null) {
			for (ForgeScheduler.Run run : in.real().runs()) {
				if (run.start() > now && run.start() <= end) {
					out.add(new DayItem(run.start(), Kind.START, "Slot " + run.slot() + ": start " + name.apply(run.item()), run.item()));
				}
				if (run.end() <= end) out.add(new DayItem(run.end(), Kind.COLLECT_SLOT, "Slot " + run.slot() + ": " + name.apply(run.item()) + " ready", run.item()));
			}
			if (in.real().doneAt() > 0 && in.real().doneAt() <= end) out.add(new DayItem(in.real().doneAt(), Kind.DONE, "Everything is made", null));
		}
		out.sort(Comparator.comparingLong(DayItem::at).thenComparing(d -> d.kind().ordinal()));
		return out.size() > 40 ? List.copyOf(out.subList(0, 40)) : out;
	}

	static String duration(long seconds) {
		if (seconds <= 0) return "0m";
		long d = seconds / 86_400, h = seconds / 3600 % 24, m = seconds / 60 % 60;
		if (d > 0) return d + "d" + (h > 0 ? " " + h + "h" : "");
		if (h > 0) return h + "h" + (m > 0 ? " " + m + "m" : "");
		return Math.max(1, m) + "m";
	}

	static String amount(long n) {
		return String.format(Locale.ROOT, "%,d", n);
	}
}
