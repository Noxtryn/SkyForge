package dev.skyforge.forge;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The forge world as one unchangeable catalog (built once, in the background by {@link ForgeDb}): every item with a forge recipe, and
 * everything in their trees down to the raw materials - each with its group, rarity and depth; what each item is used for (the
 * recipes turned round); and the words to find them by (names, IDs, {@code aliases.json}). Pure Java, tested.
 */
public final class ForgeCatalog {
	private final Map<String, ForgeItem> items = new LinkedHashMap<>();
	private final Map<String, List<String>> usedIn = new HashMap<>();
	private final Map<String, String> aliases = new HashMap<>();
	private final List<ForgeItem> forgeItems;

	private ForgeCatalog() {
		// the forge recipes and everything below them
		ArrayDeque<String> open = new ArrayDeque<>();
		for (String id : ForgeData.all()) {
			ForgeData.Recipe r = ForgeData.recipe(id);
			if (r != null && r.forge()) open.add(id);
		}
		Map<String, Boolean> seen = new HashMap<>();
		List<String> ids = new ArrayList<>();
		while (!open.isEmpty()) {
			String id = open.poll();
			if (ForgeData.COINS.equals(id) || seen.put(id, true) != null) continue;
			ids.add(id);
			ForgeData.Recipe r = ForgeData.recipe(id);
			if (r != null && !r.npc()) for (ForgeData.Ing i : r.inputs()) open.add(i.id());
		}
		Map<String, Integer> depth = new HashMap<>();
		ids.sort(Comparator.comparing(ForgeData::name, String.CASE_INSENSITIVE_ORDER));
		for (String id : ids) {
			ForgeData.Recipe r = ForgeData.recipe(id);
			if (r != null && r.npc()) r = null; // bought from an NPC: a material here
			items.put(id, new ForgeItem(id, ForgeData.name(id), ItemLooks.tier(id), Group.of(id), r, depth(id, depth, new HashMap<>())));
			if (r != null) for (ForgeData.Ing i : r.inputs()) {
				if (ForgeData.COINS.equals(i.id())) continue;
				List<String> l = usedIn.computeIfAbsent(i.id(), k -> new ArrayList<>());
				if (!l.contains(id)) l.add(id);
			}
		}
		List<ForgeItem> f = new ArrayList<>();
		for (ForgeItem it : items.values()) if (it.forged()) f.add(it);
		forgeItems = List.copyOf(f);
		loadAliases();
	}

	private static ForgeCatalog built;

	/** Builds the catalog (slow: reads the item data the first time). {@link ForgeDb} calls it in the background. */
	public static synchronized ForgeCatalog build() {
		if (built == null) built = new ForgeCatalog();
		return built;
	}

	/** How deep the tree of an item goes; a recipe that leads back to itself counts as a material there. */
	private static int depth(String id, Map<String, Integer> memo, Map<String, Boolean> path) {
		Integer d = memo.get(id);
		if (d != null) return d;
		ForgeData.Recipe r = ForgeData.recipe(id);
		if (r == null || r.npc() || path.containsKey(id)) return 0;
		path.put(id, true);
		int max = 0;
		for (ForgeData.Ing i : r.inputs()) if (!ForgeData.COINS.equals(i.id())) max = Math.max(max, depth(i.id(), memo, path));
		path.remove(id);
		memo.put(id, max + 1);
		return max + 1;
	}

	private void loadAliases() {
		try (InputStream in = ForgeCatalog.class.getResourceAsStream("/assets/skyforge/data/aliases.json")) {
			JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("aliases");
			for (Map.Entry<String, JsonElement> e : o.entrySet()) aliases.put(ForgeQuery.key(e.getKey()), e.getValue().getAsString());
		} catch (Exception ignored) {
			// no aliases: names and IDs still find everything
		}
	}

	// ------------------------------------------------------------------------------------------------ asking

	public int size() {
		return items.size();
	}

	public ForgeItem item(String id) {
		return id == null ? null : items.get(id);
	}

	/** Every item of the forge world, by name. */
	public List<ForgeItem> all() {
		return Collections.unmodifiableList(new ArrayList<>(items.values()));
	}

	/** Only the items made in the forge, by name. */
	public List<ForgeItem> forgeItems() {
		return forgeItems;
	}

	/** What an item is used for (the items whose recipe takes it), by name. */
	public List<ForgeItem> usedIn(String id) {
		List<String> l = usedIn.getOrDefault(id, List.of());
		List<ForgeItem> out = new ArrayList<>();
		for (String u : l) {
			ForgeItem it = items.get(u);
			if (it != null) out.add(it);
		}
		out.sort(Comparator.comparing(ForgeItem::name, String.CASE_INSENSITIVE_ORDER));
		return out;
	}

	/** The item an alias names ("dr-x655"), or null. */
	public String alias(String word) {
		return word == null ? null : aliases.get(ForgeQuery.key(word));
	}
}
