package dev.skyforge.hud;

import dev.skyforge.slots.ForgeSlots;
import dev.skyforge.tasks.Places;
import dev.skyforge.tasks.TaskEngine;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToLongFunction;

/**
 * What the HUD card shows (no Minecraft, tested): the forge's slots (part, time left or "ready", how far), the next task, and the raw
 * materials the plan still needs that are found on the island you are on. Worked out when something changes, not per frame.
 */
public final class ForgeHud {
	private ForgeHud() {
	}

	/** A slot row: number, what (empty: "free"), status text, 0..1 how far (-1 none), ready, free. */
	public record Row(int number, String item, String itemId, String status, float progress, boolean ready, boolean free) {
	}

	/** The card: head right ("2 ready" / "next in 2h"), rows, the next task, the materials here. */
	public record View(String headRight, List<Row> rows, String next, List<String> here) {
		public static final View EMPTY = new View("", List.of(), "", List.of());

		public boolean empty() {
			return rows.isEmpty() && next.isEmpty() && here.isEmpty();
		}
	}

	/**
	 * @param slots the slots as read; {@code count} how many the forge has (rows for the rest say "free")
	 * @param seconds forge seconds of one run of an item id (for the bar; 0 unknown)
	 * @param showNext the next task line; {@code showHere} the materials of this island
	 */
	public static View build(List<ForgeSlots.Slot> slots, int count, long now, List<TaskEngine.Task> tasks, String area, ToLongFunction<String> seconds,
			boolean showNext, boolean showHere) {
		List<Row> rows = new ArrayList<>();
		int ready = 0;
		long next = 0;
		if (!slots.isEmpty()) {
			for (int n = 1; n <= Math.max(count, slots.size()); n++) {
				ForgeSlots.Slot s = null;
				for (ForgeSlots.Slot x : slots) if (x.number() == n) s = x;
				if (s == null || s.empty()) {
					rows.add(new Row(n, "", "", "free", -1, false, true));
					continue;
				}
				String item = s.item().isEmpty() ? "?" : s.item();
				if (s.ready(now)) {
					ready++;
					rows.add(new Row(n, item, s.itemId(), "ready", 1, true, false));
					continue;
				}
				long left = s.secondsLeft(now);
				long total = s.itemId().isEmpty() || seconds == null ? 0 : seconds.applyAsLong(s.itemId());
				float p = total > 0 && left >= 0 ? Math.max(0, Math.min(1, 1 - left / (float) total)) : -1;
				rows.add(new Row(n, item, s.itemId(), left >= 0 ? duration(left) : "running", p, false, false));
				if (s.doneAt() > now && (next == 0 || s.doneAt() < next)) next = s.doneAt();
			}
		}
		String right = ready > 0 ? ready + " ready" : next > 0 ? "next in " + duration((next - now) / 1000) : "";
		String nextLine = "";
		List<String> here = new ArrayList<>();
		if (tasks != null) {
			for (TaskEngine.Task t : tasks) {
				if (!showNext || !nextLine.isEmpty()) break;
				if (t.kind() == TaskEngine.Kind.WAIT || t.kind() == TaskEngine.Kind.DONE) continue;
				if (t.kind() == TaskEngine.Kind.COLLECT_SLOT && !rows.isEmpty()) continue; // the row says "ready" already
				nextLine = t.title();
			}
			if (showHere && area != null) {
				for (TaskEngine.Task t : tasks) {
					if (t.kind() != TaskEngine.Kind.GATHER || here.size() >= 2) continue;
					if (Places.inArea(Places.of(t.item()), area) && !t.title().equals(nextLine)) here.add(t.title());
				}
			}
		}
		return new View(right, List.copyOf(rows), nextLine, List.copyOf(here));
	}

	/** An example for the preview and the move mode, when the game has nothing to show yet. */
	public static View sample() {
		return new View("1 ready", List.of(new Row(1, "Refined Mithril", "REFINED_MITHRIL", "ready", 1, true, false),
				new Row(2, "Mithril Plate", "MITHRIL_PLATE", "11h 20m", 0.37f, false, false), new Row(3, "", "", "free", -1, false, true)),
				"Slot 3 is free - start Refined Titanium", List.of("Collect 12,400 Mithril"));
	}

	static String duration(long seconds) {
		if (seconds <= 0) return "0m";
		long d = seconds / 86_400, h = seconds / 3600 % 24, m = seconds / 60 % 60;
		if (d > 0) return d + "d" + (h > 0 ? " " + h + "h" : "");
		if (h > 0) return h + "h" + (m > 0 ? " " + m + "m" : "");
		return Math.max(1, m) + "m";
	}
}
