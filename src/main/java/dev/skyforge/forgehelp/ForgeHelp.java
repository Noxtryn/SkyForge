package dev.skyforge.forgehelp;

import dev.skyforge.slots.ForgeText;
import dev.skyforge.stock.StockText;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What the forge helper marks in a menu (no Minecraft, tested). It only shows - it never clicks.
 * <ul>
 * <li>The forge ("The Forge"): a ready slot gets a green frame ("collect"), a free slot the schedule wants filled now gets the accent
 * frame and the part's name; the panel lists both.</li>
 * <li>Choosing what to forge (the menus the forge opens to pick a recipe): the part the schedule wants started now gets the accent
 * frame; other parts of the plan that could start get a soft frame.</li>
 * </ul>
 */
public final class ForgeHelp {
	private ForgeHelp() {
	}

	public enum Kind {
		READY, START, PICK, CAN
	}

	/** An item of the menu: its index in the menu, name and lore as shown. */
	public record Item(int index, String name, List<String> lore) {
	}

	/** What to start now: slot, item id, name, forge seconds. */
	public record Suggest(int slot, String itemId, String name, long seconds) {
	}

	/** A frame on a menu item, with a short word. */
	public record Mark(int index, Kind kind, String label) {
	}

	/** The marks and the panel's lines (the first line is the most important). */
	public record View(List<Mark> marks, List<String> lines, boolean known) {
		public static final View NONE = new View(List.of(), List.of(), false);
	}

	/** The menus the forge opens to pick a recipe (not the forge itself, not shops). */
	public static boolean pickMenu(String title) {
		String t = StockText.strip(title).toLowerCase(Locale.ROOT);
		if (ForgeText.forgeMenu(t)) return false;
		return t.contains("forge") || t.contains("process") || t.startsWith("refine") || t.contains("casting") || t.contains("drill parts");
	}

	/** The forge menu: frames for ready slots and for free slots to fill now. */
	public static View forge(List<Item> items, List<Suggest> startNow, String nextTask) {
		List<Mark> marks = new ArrayList<>();
		List<String> lines = new ArrayList<>();
		int n = 0;
		boolean any = false;
		for (Item it : items) {
			ForgeText.SlotLine l = ForgeText.menuItem(n + 1, it.name(), it.lore());
			if (l == null) continue;
			n++;
			any = true;
			if (l.state() == ForgeText.State.READY) {
				marks.add(new Mark(it.index(), Kind.READY, "collect"));
				lines.add("Slot " + n + ": collect " + StockText.strip(it.name()));
			} else if (l.state() == ForgeText.State.EMPTY) {
				for (Suggest s : startNow) {
					if (s.slot() != n) continue;
					marks.add(new Mark(it.index(), Kind.START, s.name()));
					lines.add("Slot " + n + ": start " + s.name() + (s.seconds() > 0 ? " (" + duration(s.seconds()) + ")" : ""));
				}
			}
		}
		if (lines.isEmpty() && nextTask != null && !nextTask.isEmpty()) lines.add(nextTask);
		return new View(marks, lines, any);
	}

	/** A menu to pick a recipe: the part to start now (accent) and others of the plan that could start (soft). */
	public static View pick(List<Item> items, List<Suggest> startNow, List<String> canStart) {
		List<Mark> marks = new ArrayList<>();
		List<String> lines = new ArrayList<>();
		for (Item it : items) {
			String name = StockText.strip(it.name());
			if (name.isEmpty()) continue;
			boolean done = false;
			for (Suggest s : startNow) {
				if (!s.name().equalsIgnoreCase(name)) continue;
				marks.add(new Mark(it.index(), Kind.PICK, "start now"));
				lines.add("Forge " + s.name() + " now" + (s.seconds() > 0 ? " (" + duration(s.seconds()) + ")" : ""));
				done = true;
				break;
			}
			if (!done && canStart.stream().anyMatch(c -> c.equalsIgnoreCase(name))) marks.add(new Mark(it.index(), Kind.CAN, "can start"));
		}
		if (lines.isEmpty() && !startNow.isEmpty()) lines.add("Next: " + startNow.get(0).name() + " (in another tab of this menu)");
		return new View(marks, lines, true);
	}

	static String duration(long seconds) {
		long d = seconds / 86_400, h = seconds / 3600 % 24, m = seconds / 60 % 60;
		if (d > 0) return d + "d" + (h > 0 ? " " + h + "h" : "");
		if (h > 0) return h + "h" + (m > 0 ? " " + m + "m" : "");
		return Math.max(1, m) + "m";
	}
}
