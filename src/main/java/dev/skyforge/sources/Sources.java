package dev.skyforge.sources;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Where a raw material of the forge is mined (no Minecraft, tested): the island (the graph's key: "dwarven", "hollows", "deep") and the
 * areas on it, as the mining graph names them. Facts about the game; the gemstones of the Crystal Hollows by the zone they grow in
 * (Jade: Mithril Deposits, Amethyst: Jungle, Amber: Goblin Holdout, Sapphire: Precursor Remnants, Topaz: Magma Fields; Ruby anywhere;
 * Jasper only in the Fairy Grotto, which has no fixed place). Glacite, umber, tungsten and the newer gemstones are in the Glacite
 * Tunnels: the way leads to the Great Ice Wall, the entrance.
 */
public final class Sources {
	private Sources() {
	}

	/** One place: island key, its name, the areas (empty: anywhere on the island), and a word on how to get there. */
	public record Source(String island, String islandName, List<String> areas, String note) {
	}

	public static final String DWARVEN = "dwarven", HOLLOWS = "hollows", DEEP = "deep";

	private static final List<String> MITHRIL_AREAS = List.of("Rampart's Quarry", "Upper Mines", "Cliffside Veins", "Royal Mines", "Lava Springs", "Far Reserve");
	private static final List<String> HOLLOWS_ALL = List.of("Jungle", "Goblin Holdout", "Precursor Remnants", "Mithril Deposits", "Magma Fields");

	private static Source dwarven(List<String> areas, String note) {
		return new Source(DWARVEN, "Dwarven Mines", areas, note);
	}

	private static Source hollows(List<String> areas, String note) {
		return new Source(HOLLOWS, "Crystal Hollows", areas, note);
	}

	private static Source deep(String area) {
		return new Source(DEEP, "Deep Caverns", List.of(area), "");
	}

	private static final Map<String, List<Source>> BASE = Map.ofEntries(
			Map.entry("MITHRIL", List.of(dwarven(MITHRIL_AREAS, ""), hollows(List.of("Mithril Deposits"), ""))),
			Map.entry("TITANIUM", List.of(dwarven(MITHRIL_AREAS, "Titanium appears among mithril"))),
			Map.entry("GLACITE", List.of(dwarven(List.of("Great Ice Wall"), "Into the Glacite Tunnels"))),
			Map.entry("UMBER", List.of(dwarven(List.of("Great Ice Wall"), "Into the Glacite Tunnels"))),
			Map.entry("TUNGSTEN", List.of(dwarven(List.of("Great Ice Wall"), "Into the Glacite Tunnels"))),
			Map.entry("SORROW", List.of(dwarven(List.of("The Mist"), ""))),
			Map.entry("STARFALL", List.of(dwarven(MITHRIL_AREAS, "From Star Cult events and mining"))),
			Map.entry("HARD_STONE", List.of(hollows(HOLLOWS_ALL, ""))),
			Map.entry("SLUDGE_JUICE", List.of(hollows(List.of("Jungle"), "From Sludges in the Jungle"))),
			Map.entry("TREASURITE", List.of(hollows(List.of("Precursor Remnants"), "From Automatons and chests"))),
			Map.entry("DIAMOND", List.of(deep("Diamond Reserve"))), Map.entry("OBSIDIAN", List.of(deep("Obsidian Sanctuary"))),
			Map.entry("LAPIS", List.of(deep("Lapis Quarry"))), Map.entry("LAPIS_LAZULI", List.of(deep("Lapis Quarry"))),
			Map.entry("INK_SACK:4", List.of(deep("Lapis Quarry"))), Map.entry("REDSTONE", List.of(deep("Pigmen's Den"))),
			Map.entry("EMERALD", List.of(deep("Slimehill"))), Map.entry("SULPHUR", List.of(deep("Gunpowder Mines"))),
			Map.entry("GOLD", List.of(new Source("", "Gold Mine", List.of(), "In the Hub"))), Map.entry("GOLD_INGOT", List.of(new Source("", "Gold Mine", List.of(), "In the Hub"))),
			Map.entry("IRON", List.of(new Source("", "Gold Mine", List.of(), "In the Hub"))), Map.entry("IRON_INGOT", List.of(new Source("", "Gold Mine", List.of(), "In the Hub"))),
			Map.entry("COAL", List.of(new Source("", "Coal Mine", List.of(), "In the Hub"))));

	private static final Map<String, String> HOLLOW_GEMS = Map.of("JADE", "Mithril Deposits", "AMETHYST", "Jungle", "AMBER", "Goblin Holdout",
			"SAPPHIRE", "Precursor Remnants", "TOPAZ", "Magma Fields");
	private static final java.util.Set<String> TUNNEL_GEMS = java.util.Set.of("ONYX", "AQUAMARINE", "CITRINE", "PERIDOT");

	/** Where an item is mined, the first the best; empty when not known. */
	public static List<Source> of(String id) {
		if (id == null) return List.of();
		String s = id.toUpperCase(Locale.ROOT);
		if (s.endsWith("_GEM")) {
			String[] p = s.split("_");
			if (p.length >= 3) {
				String gem = p[1];
				if (TUNNEL_GEMS.contains(gem)) return List.of(dwarven(List.of("Great Ice Wall"), "Into the Glacite Tunnels"));
				if (gem.equals("RUBY")) return List.of(hollows(HOLLOWS_ALL, "Ruby grows everywhere"));
				if (gem.equals("JASPER")) return List.of(hollows(List.of(), "Only in the Fairy Grotto (no fixed place)"));
				String area = HOLLOW_GEMS.get(gem);
				if (area != null) return List.of(hollows(List.of(area), ""));
			}
			return List.of();
		}
		List<Source> direct = BASE.get(s.endsWith("_ORE") ? s.substring(0, s.length() - 4) : s);
		if (direct != null) return direct;
		String b = s;
		if (b.startsWith("ENCHANTED_")) b = b.substring("ENCHANTED_".length());
		if (b.endsWith("_BLOCK")) b = b.substring(0, b.length() - "_BLOCK".length());
		if (b.endsWith("_ORE")) b = b.substring(0, b.length() - 4);
		List<Source> base = BASE.get(b);
		return base == null ? List.of() : base;
	}

	/** The graph key of the island an area name of the tab list is on ("Dwarven Mines" -> dwarven), or null. */
	public static String island(String area) {
		if (area == null) return null;
		String a = area.toLowerCase(Locale.ROOT);
		if (a.startsWith("dwarven mines")) return DWARVEN;
		if (a.startsWith("crystal hollows")) return HOLLOWS;
		if (a.startsWith("deep caverns")) return DEEP;
		return null;
	}
}
