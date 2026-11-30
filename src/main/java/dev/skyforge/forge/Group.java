package dev.skyforge.forge;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * What kind of thing a forge item is (the filter chips of the items page, the sections of the planner). Which item belongs where is
 * data ({@code assets/skyforge/data/groups.json}: rules on the item ID, the first that fits wins), not code spread around.
 */
public enum Group {
	DRILL("Drills"), DRILL_PART("Drill parts"), ARMOR("Armor"), EQUIPMENT("Equipment"), ACCESSORY("Accessories"), REFINED("Refined"),
	GEMSTONE("Gemstones"), PART("Parts"), TOOL("Tools"), PET("Pets"), MATERIAL("Materials");

	public final String label;

	Group(String label) {
		this.label = label;
	}

	private record Rule(Group group, List<String> ids, List<String> starts, List<String> ends, List<String> contains, List<String> excludeContains) {
		boolean fits(String id) {
			for (String x : excludeContains) if (id.contains(x)) return false;
			boolean any = ids.isEmpty() && starts.isEmpty() && ends.isEmpty() && contains.isEmpty(); // a rule without conditions: everything
			if (any || ids.contains(id)) return true;
			for (String s : starts) if (id.startsWith(s)) return true;
			for (String s : ends) if (id.endsWith(s)) return true;
			for (String s : contains) if (id.contains(s)) return true;
			return false;
		}
	}

	private static List<Rule> rules;

	/** The group of an item ID. */
	public static Group of(String id) {
		if (rules == null) rules = load();
		for (Rule r : rules) if (r.fits(id)) return r.group();
		return MATERIAL;
	}

	private static List<Rule> load() {
		List<Rule> out = new ArrayList<>();
		try (InputStream in = Group.class.getResourceAsStream("/assets/skyforge/data/groups.json")) {
			JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			for (JsonElement e : root.getAsJsonArray("rules")) {
				JsonObject o = e.getAsJsonObject();
				out.add(new Rule(Group.valueOf(o.get("group").getAsString()), list(o, "ids"), list(o, "starts"), list(o, "ends"), list(o, "contains"),
						list(o, "excludeContains")));
			}
		} catch (Exception e) {
			// no rules: everything is a material (the planner works all the same)
		}
		return out;
	}

	private static List<String> list(JsonObject o, String key) {
		List<String> l = new ArrayList<>();
		if (o.has(key)) for (JsonElement e : (JsonArray) o.get(key)) l.add(e.getAsString());
		return l;
	}
}
