package dev.skyforge.forgeplan;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * A plan profile of the forge (like {@code PlanProfile} in SkyAttribute): its goals in order, the parts kept whole (not broken down
 * into their materials - "I buy / make that elsewhere"), and the switches of the arithmetic: forge slots and Quick Forge. What you
 * have does NOT belong to it (it stays with the SkyBlock profile). JSON with a version; no Minecraft.
 */
public final class ForgeProfile {
	public static final int VERSION = 1;
	/** Slots without the Heart of the Mountain read: two (the forge's first two are open from the start). */
	public static final int DEFAULT_SLOTS = 2;

	public String name;
	public final List<ForgeGoal> goals = new ArrayList<>();
	public final Set<String> keptWhole = new TreeSet<>();
	/** Forge slots, 1..7. */
	public int slots = DEFAULT_SLOTS;
	/** Quick Forge in percent off, 0..30 (the perk's range; a mayor can add more - up to 100 is accepted). */
	public int quickForge;
	/** Slots and Quick Forge come from the game (Heart of the Mountain) until you change them by hand. */
	public boolean fromGame = true;

	public ForgeProfile(String name) {
		this.name = name;
	}

	public List<ForgeGoal> activeGoals() {
		return goals.stream().filter(g -> !g.paused).toList();
	}

	public ForgeGoal goal(String id) {
		for (ForgeGoal g : goals) if (g.id.equals(id)) return g;
		return null;
	}

	public ForgeProfile copy(String newName) {
		ForgeProfile p = fromJson(toJson());
		p.name = newName;
		List<ForgeGoal> g = new ArrayList<>();
		for (ForgeGoal x : p.goals) g.add(x.copy()); // new IDs: the copy is on its own
		p.goals.clear();
		p.goals.addAll(g);
		return p;
	}

	// ------------------------------------------------------------------ JSON

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	public String toJson() {
		JsonObject o = new JsonObject();
		o.addProperty("version", VERSION);
		o.addProperty("name", name);
		JsonArray arr = new JsonArray();
		for (ForgeGoal g : goals) {
			JsonObject j = new JsonObject();
			j.addProperty("id", g.id);
			j.addProperty("item", g.item);
			j.addProperty("amount", g.amount);
			j.addProperty("paused", g.paused);
			j.addProperty("onHud", g.onHud);
			arr.add(j);
		}
		o.add("goals", arr);
		JsonArray kept = new JsonArray();
		keptWhole.forEach(kept::add);
		o.add("keptWhole", kept);
		JsonObject sw = new JsonObject();
		sw.addProperty("slots", slots);
		sw.addProperty("quickForge", quickForge);
		sw.addProperty("fromGame", fromGame);
		o.add("switches", sw);
		return GSON.toJson(o);
	}

	/** Reads a profile, tolerant: missing fields get their defaults, a goal without an item is left out. */
	public static ForgeProfile fromJson(String json) {
		JsonObject o = JsonParser.parseString(json).getAsJsonObject();
		ForgeProfile p = new ForgeProfile(o.has("name") ? o.get("name").getAsString() : "Plan");
		if (o.get("goals") instanceof JsonArray arr) {
			for (JsonElement e : arr) {
				if (!(e instanceof JsonObject j) || !j.has("item")) continue;
				ForgeGoal g = new ForgeGoal(j.has("id") ? j.get("id").getAsString() : null, j.get("item").getAsString(),
						j.has("amount") ? j.get("amount").getAsLong() : 1);
				if (j.has("paused")) g.paused = j.get("paused").getAsBoolean();
				if (j.has("onHud")) g.onHud = j.get("onHud").getAsBoolean();
				p.goals.add(g);
			}
		}
		if (o.get("keptWhole") instanceof JsonArray k) for (JsonElement e : k) p.keptWhole.add(e.getAsString());
		if (o.get("switches") instanceof JsonObject sw) {
			if (sw.has("slots")) p.slots = clampSlots(sw.get("slots").getAsInt());
			if (sw.has("quickForge")) p.quickForge = Math.max(0, Math.min(100, sw.get("quickForge").getAsInt()));
			if (sw.has("fromGame")) p.fromGame = sw.get("fromGame").getAsBoolean();
		}
		return p;
	}

	public static int clampSlots(int s) {
		return Math.max(1, Math.min(7, s));
	}
}
