package dev.skyforge.slots;

import dev.skyforge.stock.StockText;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The game's forge texts (no Minecraft, tested). Read tolerantly, because the exact formats were not seen on Hypixel yet - the first
 * time each is seen it goes into the learn folder, and the patterns get sharpened then:
 * <ul>
 * <li>the tab list's "Forges:" widget, one line per slot: "1) Refined Mithril: 3h 4m", "2) Refined Titanium: Ready", "3) EMPTY",
 * "4) LOCKED";</li>
 * <li>a slot in the forge menu: its name and lore ("Time Remaining: 1h 2m", "Click to claim", "Locked", an empty slot);</li>
 * <li>the Quick Forge perk in the Heart of the Mountain menu: "Level 12/20" and "… forge by 15.5%".</li>
 * </ul>
 * A duration is "2d 4h", "1h 2m 3s", "45m", "3:04:05" or "12s".
 */
public final class ForgeText {
	private ForgeText() {
	}

	public enum State {
		EMPTY, RUNNING, READY, LOCKED, UNKNOWN
	}

	/** One slot as read: its number (1-based), state, the item's name (empty when none), seconds left (-1 unknown). */
	public record SlotLine(int number, State state, String item, long secondsLeft) {
	}

	private static final Pattern NUMBERED = Pattern.compile("^\\s*#?(\\d{1,2})[).:]?\\s+(.*)$");
	private static final Pattern UNIT = Pattern.compile("(\\d+)\\s*(d|h|m|s)\\b", Pattern.CASE_INSENSITIVE);
	private static final Pattern CLOCK = Pattern.compile("\\b(\\d{1,3}):(\\d{2})(?::(\\d{2}))?\\b");
	private static final Pattern TIME_LINE = Pattern.compile("(?i)(?:time remaining|remaining|ends? in|ready in|time left)\\s*:?\\s*(.+)$");
	private static final Pattern LEVEL = Pattern.compile("(?i)\\blevel\\s*(\\d{1,2})\\s*(?:/\\s*(\\d{1,2}))?");
	private static final Pattern PERCENT = Pattern.compile("(\\d{1,2}(?:\\.\\d+)?)\\s*%");

	/** Seconds of a duration text, or -1 when there is none. */
	public static long seconds(String text) {
		if (text == null) return -1;
		String t = StockText.strip(text);
		Matcher c = CLOCK.matcher(t);
		if (c.find()) {
			long a = Long.parseLong(c.group(1)), b = Long.parseLong(c.group(2));
			return c.group(3) != null ? a * 3600 + b * 60 + Long.parseLong(c.group(3)) : a * 60 + b;
		}
		Matcher m = UNIT.matcher(t);
		long s = 0;
		boolean any = false;
		while (m.find()) {
			any = true;
			long v = Long.parseLong(m.group(1));
			s += switch (m.group(2).toLowerCase(Locale.ROOT)) {
				case "d" -> v * 86400;
				case "h" -> v * 3600;
				case "m" -> v * 60;
				default -> v;
			};
		}
		return any ? s : -1;
	}

	private static boolean has(String up, String... words) {
		for (String w : words) if (up.contains(w)) return true;
		return false;
	}

	/** The lines of the "Forges:" tab widget (without its header) -> slots; lines that say nothing readable are left out. */
	public static List<SlotLine> tab(List<String> lines) {
		List<SlotLine> out = new ArrayList<>();
		for (String raw : lines) {
			String l = StockText.strip(raw);
			if (l.isEmpty() || l.toLowerCase(Locale.ROOT).startsWith("forges")) continue;
			Matcher n = NUMBERED.matcher(l);
			int number = n.matches() ? Integer.parseInt(n.group(1)) : out.size() + 1;
			String t = n.matches() ? n.group(2).strip() : l;
			String up = t.toUpperCase(Locale.ROOT);
			if (has(up, "LOCKED")) {
				out.add(new SlotLine(number, State.LOCKED, "", -1));
				continue;
			}
			if (has(up, "EMPTY", "NOTHING", "IDLE")) {
				out.add(new SlotLine(number, State.EMPTY, "", -1));
				continue;
			}
			int c = t.lastIndexOf(':');
			String name = (c > 0 ? t.substring(0, c) : t).strip();
			String val = c > 0 ? t.substring(c + 1).strip() : "";
			if (has(up, "READY", "DONE", "COMPLETE", "CLAIM")) out.add(new SlotLine(number, State.READY, name, 0));
			else {
				long s = seconds(val);
				out.add(new SlotLine(number, s >= 0 ? State.RUNNING : State.UNKNOWN, name, s));
			}
		}
		return out;
	}

	/**
	 * The lines of one tab widget ("Forges:") from the whole tab list in its order: the lines after its title that are indented or
	 * numbered ("1) …"), up to an empty line or the next title. Empty when the widget is not shown.
	 */
	public static List<String> widget(List<String> tab, String title) {
		List<String> out = new ArrayList<>();
		String want = title.toLowerCase(Locale.ROOT);
		boolean in = false;
		for (String raw : tab) {
			String l = StockText.strip(raw);
			if (!in) {
				if (l.toLowerCase(Locale.ROOT).startsWith(want + ":")) in = true;
				continue;
			}
			if (l.isEmpty()) break;
			boolean indented = !raw.isEmpty() && (Character.isWhitespace(raw.charAt(0)) || Character.isSpaceChar(raw.charAt(0)));
			if (!indented && !NUMBERED.matcher(l).matches()) break;
			out.add(l);
		}
		return out;
	}

	/** Whether a menu is the forge ("The Forge", "Forge"); "Forge Process (Slot #1)" is one slot's own menu, not the list. */
	public static boolean forgeMenu(String title) {
		String t = StockText.strip(title).toLowerCase(Locale.ROOT);
		return t.equals("the forge") || t.equals("forge");
	}

	public static boolean hotmMenu(String title) {
		return StockText.strip(title).toLowerCase(Locale.ROOT).startsWith("heart of the mountain");
	}

	/**
	 * One item of the forge menu -> a slot, or null when it is no slot (glass, a button). {@code number} is given by the caller (the
	 * n-th slot-like item). A slot is an item whose lore speaks of forging, a time, claiming, or that is called "Empty"/"Locked" slot.
	 */
	public static SlotLine menuItem(int number, String name, List<String> lore) {
		String n = StockText.strip(name);
		String nu = n.toUpperCase(Locale.ROOT);
		StringBuilder all = new StringBuilder();
		long left = -1;
		for (String raw : lore) {
			String l = StockText.strip(raw);
			all.append(l.toUpperCase(Locale.ROOT)).append('\n');
			Matcher m = TIME_LINE.matcher(l);
			if (left < 0 && m.find()) left = seconds(m.group(1));
		}
		String up = all.toString();
		if (has(nu, "LOCKED") || (nu.contains("SLOT") && has(up, "LOCKED", "REQUIRES HEART", "UNLOCK"))) return new SlotLine(number, State.LOCKED, "", -1);
		if (nu.contains("SLOT") && has(nu + up, "EMPTY", "NOTHING", "CLICK TO SELECT", "START FORGING", "SELECT AN ITEM")) return new SlotLine(number, State.EMPTY, "", -1);
		if (has(up, "CLICK TO CLAIM", "READY TO CLAIM", "COMPLETED", "CLAIM IT")) return new SlotLine(number, State.READY, n, 0);
		if (left >= 0) return new SlotLine(number, State.RUNNING, n, left);
		return null;
	}

	/** The Quick Forge perk's percent from its name and lore, or -1 (not this item, or no percent in it). */
	public static double quickForge(String name, List<String> lore) {
		if (!StockText.strip(name).toLowerCase(Locale.ROOT).contains("quick forge")) return -1;
		for (String raw : lore) {
			String l = StockText.strip(raw).toLowerCase(Locale.ROOT);
			if (l.startsWith("requires") || l.contains("click to unlock")) return 0; // not unlocked yet: no time off
		}
		for (String raw : lore) {
			String l = StockText.strip(raw);
			if (!l.toLowerCase(Locale.ROOT).contains("forge")) continue;
			Matcher p = PERCENT.matcher(l);
			if (p.find()) return Double.parseDouble(p.group(1));
		}
		return -1;
	}

	/** The perk's level ("Level 12/20"), or -1. */
	public static int perkLevel(List<String> lore) {
		for (String raw : lore) {
			Matcher m = LEVEL.matcher(StockText.strip(raw));
			if (m.find()) return Integer.parseInt(m.group(1));
		}
		return -1;
	}
}
