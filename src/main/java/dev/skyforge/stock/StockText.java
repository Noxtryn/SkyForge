package dev.skyforge.stock;

import dev.skyforge.forge.ForgeData;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The game's texts the stock is read from (no Minecraft, tested): a sack's item lore ("Stored: 1,234/20,160", gemstones one line per
 * quality "Rough: 1,234"), the hover lines of the "[Sacks] +12 items" message ("+12 Mithril (Mining Sack)"), the profile in the tab list
 * ("Profile: Banana"), and which menus are storage (Ender Chest pages, backpacks, the vault, chests - never shops). Names become item
 * ids through the item data ("Mithril" -> MITHRIL_ORE); gemstones by their rule.
 */
public final class StockText {
	private StockText() {
	}

	private static final Pattern STORED = Pattern.compile("Stored: ([\\d.,]+[kKmMbB]?)\\s*/");
	private static final Pattern GEM_NAME = Pattern.compile("^(?:\\S )?(?:(?:Rough|Flawed|Fine|Flawless|Perfect) )?(\\w+) Gemstones?$");
	private static final Pattern GEM_LINE = Pattern.compile("^\\s*(Rough|Flawed|Fine|Flawless|Perfect): ([\\d.,]+[kKmMbB]?)");
	private static final Pattern GEM = Pattern.compile("^(rough|flawed|fine|flawless|perfect) (\\w+) gemstones?$");
	private static final Pattern SACK_LINE = Pattern.compile("^\\s*([+-][\\d,]+) (.+?) \\((.+)\\)\\s*$");
	public static final Pattern SACK_MSG = Pattern.compile("^\\[Sacks] ");
	private static final List<Pattern> PROFILE = List.of(
			Pattern.compile("(?i)^\\s*profile:\\s*([A-Za-z]+)"),
			Pattern.compile("(?i)^\\s*profile\\s*-\\s*([A-Za-z]+)"));

	/** Without colour codes, Hypixel's private-use symbols and doubled spaces. */
	public static String strip(String s) {
		if (s == null) return "";
		StringBuilder b = new StringBuilder(s.length());
		String t = s.replaceAll("§.", "").replace(' ', ' ');
		for (int i = 0; i < t.length(); i++) {
			char c = t.charAt(i);
			if (c >= '' && c <= '') continue;
			b.append(c);
		}
		return b.toString().replaceAll("\\s+", " ").trim();
	}

	/** "1,234", "1.2k", "3M" -> a number; 0 when unreadable. */
	public static long number(String s) {
		String t = s.replace(",", "").toLowerCase(Locale.ROOT).trim();
		double mul = 1;
		if (t.endsWith("k")) mul = 1e3;
		else if (t.endsWith("m")) mul = 1e6;
		else if (t.endsWith("b")) mul = 1e9;
		if (mul > 1) t = t.substring(0, t.length() - 1);
		try {
			return Math.round(Double.parseDouble(t) * mul);
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	/** The item id of a name as SkyBlock shows it in a sack, or null when unknown. */
	public static String idOfName(String name) {
		String n = strip(name);
		if (n.isEmpty()) return null;
		String id = ForgeData.idOf(n);
		if (id != null) return id;
		Matcher g = GEM.matcher(n.toLowerCase(Locale.ROOT));
		if (g.matches()) return (g.group(1) + "_" + g.group(2) + "_gem").toUpperCase(Locale.ROOT);
		return null;
	}

	/**
	 * One sack item: its name and lore lines -> counts by id ("Stored: 1,234/…", or per quality for a gemstone). Empty when the item is
	 * no sack item (a button, glass); unknown names are left out and reported through {@code unknown}.
	 */
	public static Map<String, Long> sackItem(String name, List<String> lore, List<String> unknown) {
		Map<String, Long> out = new LinkedHashMap<>();
		String n = strip(name);
		Matcher gem = GEM_NAME.matcher(n);
		boolean isGem = gem.matches() && n.toLowerCase(Locale.ROOT).contains("gemstone");
		for (String raw : lore) {
			String l = strip(raw);
			if (isGem) {
				Matcher gl = GEM_LINE.matcher(l);
				if (gl.find()) {
					String key = gl.group(1) + " " + gem.group(1) + " Gemstone";
					String id = idOfName(key);
					if (id != null) out.merge(id, number(gl.group(2)), Long::sum);
					else if (unknown != null) unknown.add(key);
				}
				continue;
			}
			Matcher m = STORED.matcher(l);
			if (m.find()) {
				String id = idOfName(n);
				if (id != null) out.merge(id, number(m.group(1)), Long::sum);
				else if (unknown != null) unknown.add(n);
				break;
			}
		}
		return out;
	}

	/** A change from the "[Sacks]" message. */
	public record SackChange(String id, String name, long delta) {
	}

	/** The hover lines of a "[Sacks]" message -> changes; unreadable lines and unknown names go to {@code unclear}. */
	public static List<SackChange> sackLines(List<String> lines, List<String> unclear) {
		List<SackChange> out = new ArrayList<>();
		for (String raw : lines) {
			String l = strip(raw);
			if (l.isEmpty()) continue;
			Matcher m = SACK_LINE.matcher(l);
			if (!m.matches()) {
				if (unclear != null && (l.startsWith("+") || l.startsWith("-"))) unclear.add(l);
				continue;
			}
			long delta = Long.parseLong(m.group(1).replace(",", "").replace("+", ""));
			String id = idOfName(m.group(2));
			if (id == null) {
				if (unclear != null) unclear.add(l);
				continue;
			}
			out.add(new SackChange(id, m.group(2), delta));
		}
		return out;
	}

	/** The SkyBlock profile name from the tab list, or null. */
	public static String profile(List<String> tab) {
		for (String raw : tab) {
			String l = strip(raw);
			for (Pattern p : PROFILE) {
				Matcher m = p.matcher(l);
				if (m.find()) return m.group(1);
			}
		}
		return null;
	}

	private static final Pattern AREA = Pattern.compile("(?i)^\\s*(?:area|dungeon):\\s*(.+?)\\s*$");

	/** The area from the tab list ("Area: Dwarven Mines"), or null. */
	public static String area(List<String> tab) {
		for (String raw : tab) {
			Matcher m = AREA.matcher(strip(raw));
			if (m.find()) return m.group(1);
		}
		return null;
	}

	// ------------------------------------------------------------------ storage menus

	/** A storage menu: the key of its source, what to show, and whether it is a chest (the caller knows the position). */
	public record Storage(String key, String label, boolean needsPos) {
	}

	private static final Pattern ENDER = Pattern.compile("(?i)^ender chest(?:\\s*\\(\\s*(\\d{1,2})\\s*/\\s*(\\d{1,2})\\s*\\))?$");
	private static final Pattern BACKPACK = Pattern.compile("(?i)^(?:[a-z]+\\s+)?backpack\\b.*?(\\d{1,2})\\D*$");
	private static final Pattern VAULT = Pattern.compile("(?i)^personal vault$");
	private static final Pattern CHEST = Pattern.compile("(?i)^(?:large |trapped |large trapped )?chest$|^barrel$");

	/** Which storage a menu title is, or null (shops, the forge and every other menu: a list of titles, not an exclusion). */
	public static Storage storage(String title) {
		String t = strip(title);
		Matcher m = ENDER.matcher(t);
		if (m.matches()) {
			String page = m.group(1) == null ? "1" : m.group(1);
			return new Storage("ender:" + page, "Ender Chest " + page, false);
		}
		m = BACKPACK.matcher(t);
		if (m.matches()) return new Storage("backpack:" + m.group(1), "Backpack " + m.group(1), false);
		if (VAULT.matcher(t).matches()) return new Storage("vault", "Personal Vault", false);
		if (CHEST.matcher(t).matches()) return new Storage("chest", "Chest", true);
		return null;
	}

	public static Storage chest(int x, int y, int z) {
		return new Storage("chest:" + x + "," + y + "," + z, "Chest at " + x + " " + y + " " + z, false);
	}

	/** Whether a menu title is one sack ("Mining Sack", "Large Enchanted Mining Sack") or the list of sacks ("Sack of Sacks", "Sacks"). */
	public static boolean sackMenu(String title) {
		String t = strip(title);
		return t.endsWith("Sack") || t.endsWith("Sacks");
	}

	/** Item ids of stacks: SkyBlock id and count -> counts (empty id = no SkyBlock item, left out). */
	public static Map<String, Long> count(List<Map.Entry<String, Integer>> stacks, Function<String, String> mapId) {
		Map<String, Long> out = new LinkedHashMap<>();
		for (Map.Entry<String, Integer> e : stacks) {
			String id = mapId == null ? e.getKey() : mapId.apply(e.getKey());
			if (id == null || id.isEmpty() || e.getValue() == null || e.getValue() <= 0) continue;
			out.merge(id, (long) e.getValue(), Long::sum);
		}
		return out;
	}
}
