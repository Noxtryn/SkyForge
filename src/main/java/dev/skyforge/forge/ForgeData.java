package dev.skyforge.forge;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.slf4j.LoggerFactory;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPInputStream;

/**
 * Every SkyBlock item with its name and the recipe the planner works with ({@code assets/skyforge/data/items.json.gz}, built by SkyGlass's
 * {@code tools/neu_items.py} from the NotEnoughUpdates-REPO, MIT): the forge if it has one, else the crafting table, else an NPC shop.
 * About 9,000 items, 3,000 of them with a recipe. Read once, on first use. Items without a recipe are raw materials.
 */
public final class ForgeData {
	private ForgeData() {
	}

	/** Coins, which some recipes ask for (Divan's Drill: 50M); never an item. */
	public static final String COINS = "SKYBLOCK_COIN";

	public record Ing(String id, long amount) {
	}

	/** {@code seconds} is the forge time, -1 for a crafting table recipe, -2 for buying it from an NPC; {@code count} how many one go makes. */
	public record Recipe(String id, long seconds, int count, List<Ing> inputs) {
		public boolean forge() {
			return seconds >= 0;
		}

		/** Bought from an NPC (for coins and maybe items), not made. */
		public boolean npc() {
			return seconds == -2;
		}

		/** "Forge", "Craft" or "Buy" - what you do with it. */
		public String verb() {
			return forge() ? "Forge" : npc() ? "Buy" : "Craft";
		}
	}

	private static Map<String, String> names;
	private static Map<String, String> byName;
	private static List<String> targets;
	private static Set<String> mining;
	/** Set last, after the names and the goals: once it is there, everything is. */
	private static volatile Map<String, Recipe> recipes;

	private static void load() {
		if (recipes == null) read();
	}

	private static synchronized void read() {
		if (recipes != null) return;
		Map<String, String> n = new HashMap<>();
		Map<String, Recipe> r = new HashMap<>();
		try (InputStream raw = ForgeData.class.getResourceAsStream("/assets/skyforge/data/items.json.gz")) {
			if (raw != null) {
				JsonObject root = JsonParser.parseReader(new InputStreamReader(new GZIPInputStream(raw), StandardCharsets.UTF_8)).getAsJsonObject();
				for (Map.Entry<String, JsonElement> e : root.entrySet()) {
					JsonObject o = e.getValue().getAsJsonObject();
					if (o.has("n")) {
						String name = clean(o.get("n").getAsString());
						if (!name.isEmpty()) n.put(e.getKey(), name);
					}
					if (!o.has("r")) continue;
					JsonArray a = o.getAsJsonArray("r");
					List<Ing> ins = new ArrayList<>();
					for (JsonElement i : a.get(2).getAsJsonArray()) {
						JsonArray p = i.getAsJsonArray();
						long amt = Math.round(p.get(1).getAsDouble());
						if (amt > 0) ins.add(new Ing(p.get(0).getAsString(), amt));
					}
					if (!ins.isEmpty()) r.put(e.getKey(), new Recipe(e.getKey(), a.get(0).getAsLong(), Math.max(1, a.get(1).getAsInt()), List.copyOf(ins)));
				}
			}
		} catch (Exception e) {
			LoggerFactory.getLogger("skyforge").warn("Item recipes could not be read: {}", e.toString());
		}
		List<String> t = new ArrayList<>(r.keySet());
		t.sort((a, b) -> nameOf(n, a).compareToIgnoreCase(nameOf(n, b)));
		Map<String, String> back = new HashMap<>();
		for (Map.Entry<String, String> e : n.entrySet()) back.putIfAbsent(e.getValue().toLowerCase(Locale.ROOT), e.getKey());
		// the mining world's materials: everything the forge's recipes are made of, down to the raw materials
		Set<String> m = new HashSet<>();
		ArrayDeque<String> open = new ArrayDeque<>();
		for (Recipe x : r.values()) if (x.forge()) open.add(x.id());
		while (!open.isEmpty()) {
			String id = open.poll();
			if (!m.add(id)) continue;
			Recipe x = r.get(id);
			if (x != null && !x.npc()) for (Ing i : x.inputs()) if (!COINS.equals(i.id())) open.add(i.id());
		}
		byName = back;
		names = n;
		targets = Collections.unmodifiableList(t);
		mining = m;
		recipes = r;
	}

	/** The recipe of an item, or null for a raw material. */
	public static Recipe recipe(String id) {
		load();
		return id == null ? null : recipes.get(id);
	}

	/** Every item with a recipe, by name. */
	public static List<String> targets() {
		load();
		return targets;
	}

	private static List<String> everything;

	/** Every item SkyBlock has (about 9,000), by name - for the item list. */
	public static List<String> all() {
		load();
		if (everything == null) {
			List<String> t = new ArrayList<>(names.keySet());
			t.sort((a, b) -> nameOf(names, a).compareToIgnoreCase(nameOf(names, b)));
			everything = Collections.unmodifiableList(t);
		}
		return everything;
	}

	/** Whether an item belongs to the mining world: made in the forge, or something a forge recipe is made of (for the profit tracker). */
	public static boolean mining(String id) {
		load();
		return id != null && mining.contains(id);
	}

	/** The id of an item by its name as SkyBlock shows it ("Mithril" -> MITHRIL_ORE, "Rough Ruby Gemstone" -> ROUGH_RUBY_GEM), or null. */
	public static String idOf(String name) {
		load();
		if (name == null) return null;
		return byName.get(clean(name.replaceAll("§.", "")).toLowerCase(Locale.ROOT));
	}

	public static boolean known(String id) {
		load();
		return id != null && (recipes.containsKey(id) || names.containsKey(id));
	}

	/** The name of an item ("Refined Titanium"); for ids the data does not name, the id in words. */
	public static String name(String id) {
		load();
		if (COINS.equals(id)) return "Coins";
		return nameOf(names, id);
	}

	/** Without Hypixel's own font symbols (the gemstone signs live in the private use area and show as boxes in the normal font). */
	private static String clean(String s) {
		StringBuilder b = new StringBuilder(s.length());
		s.codePoints().filter(c -> c < 0xE000 || c > 0xF8FF).forEach(b::appendCodePoint);
		return b.toString().strip();
	}

	private static String nameOf(Map<String, String> n, String id) {
		String s = n.get(id);
		if (s != null) return s;
		StringBuilder b = new StringBuilder();
		for (String w : id.toLowerCase(Locale.ROOT).split("[_;:\\-]")) {
			if (w.isEmpty()) continue;
			if (!b.isEmpty()) b.append(' ');
			b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
		}
		return b.toString();
	}
}
