package dev.skyforge.tasks;

import java.util.Locale;
import java.util.Map;

/**
 * Where a mining material is found, in one or two words (facts about the game, no data file needed): the Dwarven Mines for mithril and
 * titanium, the Crystal Hollows for most gemstones, the Glacite Tunnels for glacite, umber, tungsten and the newer gemstones, the old
 * mines of the Hub for the base ores. Enchanted forms and blocks are found where their base is. Unknown: null (the task then says
 * nothing about the place).
 */
public final class Places {
	private Places() {
	}

	private static final Map<String, String> BASE = Map.ofEntries(
			Map.entry("MITHRIL_ORE", "Dwarven Mines"), Map.entry("MITHRIL", "Dwarven Mines"), Map.entry("TITANIUM_ORE", "Dwarven Mines"),
			Map.entry("TITANIUM", "Dwarven Mines"), Map.entry("STARFALL", "Dwarven Mines"), Map.entry("SORROW", "the Mist"),
			Map.entry("GLACITE", "Glacite Tunnels"), Map.entry("UMBER", "Glacite Tunnels"), Map.entry("TUNGSTEN", "Glacite Tunnels"),
			Map.entry("HARD_STONE", "Crystal Hollows"), Map.entry("SLUDGE_JUICE", "Crystal Hollows"), Map.entry("TREASURITE", "Crystal Hollows"),
			Map.entry("DIAMOND", "Deep Caverns"), Map.entry("EMERALD", "Deep Caverns"), Map.entry("REDSTONE", "Deep Caverns"),
			Map.entry("LAPIS_LAZULI", "Deep Caverns"), Map.entry("INK_SACK:4", "Deep Caverns"), Map.entry("LAPIS", "Deep Caverns"),
			Map.entry("OBSIDIAN", "Deep Caverns"), Map.entry("GOLD", "Gold Mine"), Map.entry("GOLD_INGOT", "Gold Mine"),
			Map.entry("IRON", "Gold Mine"), Map.entry("IRON_INGOT", "Gold Mine"), Map.entry("COAL", "Coal Mine"), Map.entry("COBBLESTONE", "Coal Mine"));

	private static final java.util.Set<String> TUNNEL_GEMS = java.util.Set.of("ONYX", "AQUAMARINE", "CITRINE", "PERIDOT");

	/** Where an item id is found, or null. */
	public static String of(String id) {
		if (id == null) return null;
		String s = id.toUpperCase(Locale.ROOT);
		String direct = BASE.get(s);
		if (direct != null) return direct;
		if (s.endsWith("_GEM")) { // ROUGH_RUBY_GEM, FLAWED_ONYX_GEM
			String[] p = s.split("_");
			if (p.length >= 3) return TUNNEL_GEMS.contains(p[1]) ? "Glacite Tunnels" : "Crystal Hollows";
		}
		String b = s;
		if (b.startsWith("ENCHANTED_")) b = b.substring("ENCHANTED_".length());
		if (b.endsWith("_BLOCK")) b = b.substring(0, b.length() - "_BLOCK".length());
		if (!b.equals(s)) return BASE.get(b);
		return null;
	}

	/** Whether a place ("Glacite Tunnels") lies in the area the tab list names ("Dwarven Mines"); both may be null. */
	public static boolean inArea(String place, String area) {
		if (place == null || area == null) return false;
		String a = area.toLowerCase(Locale.ROOT).strip();
		return switch (place) {
			case "Dwarven Mines", "Glacite Tunnels", "the Mist" -> a.startsWith("dwarven mines") || a.contains("glacite") || a.contains("mineshaft");
			case "Coal Mine" -> a.equals("hub");
			default -> a.startsWith(place.toLowerCase(Locale.ROOT));
		};
	}

	/** Whether an area is one of the mining islands (the HUD shows there by default). */
	public static boolean miningArea(String area) {
		if (area == null) return false;
		String a = area.toLowerCase(Locale.ROOT);
		return a.startsWith("dwarven mines") || a.startsWith("crystal hollows") || a.startsWith("deep caverns") || a.startsWith("gold mine")
				|| a.contains("mineshaft") || a.contains("glacite");
	}
}
