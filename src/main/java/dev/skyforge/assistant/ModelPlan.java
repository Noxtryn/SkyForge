package dev.skyforge.assistant;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyforge.forge.ForgeCatalog;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * What the model may answer in step 1, and the check of it (no Minecraft, tested): a fixed JSON - up to three tool calls, or one
 * question back. Tools are the assistant's own abilities ({@link Nlu.Intent}), each with what it needs (an item, a number, a name);
 * items are resolved by the mod ({@link ItemFinder}), never trusted as ids. Anything else - unknown tool, missing item, broken JSON -
 * is invalid and the rules answer instead.
 */
public final class ModelPlan {
	static final int MAX_CALLS = 3;

	static final class Invalid extends Exception {
		Invalid(String m) {
			super(m);
		}
	}

	/** The tools, by the name the model sees, with a line on what each does. */
	static final Map<String, Nlu.Intent> TOOLS = new LinkedHashMap<>();
	static final Map<String, String> ABOUT = new LinkedHashMap<>();
	private static final Set<Nlu.Intent> NEEDS_ITEM = EnumSet.of(Nlu.Intent.RECIPE, Nlu.Intent.ITEM_INFO, Nlu.Intent.USED_IN, Nlu.Intent.FORGE_TIME,
			Nlu.Intent.STOCK, Nlu.Intent.SET_STOCK, Nlu.Intent.ADD_GOAL, Nlu.Intent.REMOVE_GOAL, Nlu.Intent.PAUSE_GOAL, Nlu.Intent.RESUME_GOAL);
	private static final Set<Nlu.Intent> NEEDS_NUMBER = EnumSet.of(Nlu.Intent.SET_STOCK, Nlu.Intent.SET_SLOTS, Nlu.Intent.SET_QUICK_FORGE);
	private static final Set<Nlu.Intent> NEEDS_NAME = EnumSet.of(Nlu.Intent.PROFILE_NEW, Nlu.Intent.PROFILE_SWITCH, Nlu.Intent.TASK_DONE);

	private static void tool(String name, Nlu.Intent i, String about) {
		TOOLS.put(name, i);
		ABOUT.put(name, about);
	}

	static {
		tool("recipe", Nlu.Intent.RECIPE, "what an item is made of (item; number = how many)");
		tool("item_info", Nlu.Intent.ITEM_INFO, "what an item is, how many the player has (item)");
		tool("used_in", Nlu.Intent.USED_IN, "which forge recipes take an item (item)");
		tool("forge_time", Nlu.Intent.FORGE_TIME, "how long an item takes in the forge (item)");
		tool("plan_status", Nlu.Intent.PLAN_STATUS, "how far the goals are and when everything is done");
		tool("forge_now", Nlu.Intent.FORGE_NOW, "what to put into which forge slot now");
		tool("slots_info", Nlu.Intent.SLOTS, "what runs in the forge slots and when each is ready");
		tool("whats_missing", Nlu.Intent.MISSING, "raw materials still to collect for the goals");
		tool("day_plan", Nlu.Intent.DAY, "the next 24 hours: slots ready, what goes in, tasks");
		tool("tasks", Nlu.Intent.TASKS, "what to do now, most useful first");
		tool("stock_info", Nlu.Intent.STOCK, "how many of an item the player has and where (item)");
		tool("set_stock", Nlu.Intent.SET_STOCK, "the player says how many of an item they have (item, number)");
		tool("add_goal", Nlu.Intent.ADD_GOAL, "add an item as a goal (item; number = how many, default 1)");
		tool("delete_goal", Nlu.Intent.REMOVE_GOAL, "remove a goal (item)");
		tool("pause_goal", Nlu.Intent.PAUSE_GOAL, "pause a goal (item)");
		tool("resume_goal", Nlu.Intent.RESUME_GOAL, "resume a paused goal (item)");
		tool("set_slots", Nlu.Intent.SET_SLOTS, "how many forge slots the player has (number 1-7)");
		tool("set_quick_forge", Nlu.Intent.SET_QUICK_FORGE, "the Quick Forge percent (number 0-30)");
		tool("profile_create", Nlu.Intent.PROFILE_NEW, "a new plan profile (name)");
		tool("profile_switch", Nlu.Intent.PROFILE_SWITCH, "switch to a plan profile (name)");
		tool("task_done", Nlu.Intent.TASK_DONE, "tick off one of the player's own tasks (name = its text)");
		tool("add_tasks", Nlu.Intent.ADD_TASKS, "put the next things to do on the player's own task list");
		tool("help", Nlu.Intent.HELP, "what the assistant can do");
	}

	/** The check result: the calls as the rules understand them, or a question back. */
	record Plan(List<Nlu.Parse> calls, String ask) {
	}

	/** The JSON schema of step 1 (structured output). */
	static String schema() {
		JsonObject call = new JsonObject();
		call.addProperty("type", "object");
		JsonObject p = new JsonObject();
		JsonObject tool = new JsonObject();
		tool.addProperty("type", "string");
		JsonArray en = new JsonArray();
		for (String n : TOOLS.keySet()) en.add(n);
		tool.add("enum", en);
		p.add("tool", tool);
		p.add("item", type("string"));
		p.add("number", type("number"));
		p.add("name", type("string"));
		call.add("properties", p);
		JsonArray req = new JsonArray();
		req.add("tool");
		call.add("required", req);
		JsonObject root = new JsonObject();
		root.addProperty("type", "object");
		JsonObject rp = new JsonObject();
		JsonObject calls = new JsonObject();
		calls.addProperty("type", "array");
		calls.add("items", call);
		calls.addProperty("maxItems", MAX_CALLS);
		rp.add("calls", calls);
		rp.add("ask", type("string"));
		root.add("properties", rp);
		JsonArray rreq = new JsonArray();
		rreq.add("calls");
		root.add("required", rreq);
		return root.toString();
	}

	private static JsonObject type(String t) {
		JsonObject o = new JsonObject();
		o.addProperty("type", t);
		return o;
	}

	/** The instructions of step 1: short, the tools, the rules. */
	static String instructions() {
		StringBuilder b = new StringBuilder();
		b.append("You map a Hypixel SkyBlock player's message about the Dwarven Mines forge to tool calls. You never answer or compute anything yourself.\n");
		b.append("Reply with JSON only: {\"calls\":[{\"tool\":...,\"item\":...,\"number\":...,\"name\":...}],\"ask\":\"\"}. At most 3 calls, in the order asked.\n");
		b.append("item: the item name as the player wrote it (English game names, e.g. \"Refined Mithril\", \"Divan's Drill\"). number: only when the player said one.\n");
		b.append("If the message is unclear, give no calls and put one short question in \"ask\", in the player's language (German or English).\n");
		b.append("Tools:\n");
		for (Map.Entry<String, String> e : ABOUT.entrySet()) b.append("- ").append(e.getKey()).append(": ").append(e.getValue()).append('\n');
		return b.toString();
	}

	/** Checks the model's JSON and turns it into calls the rules can run. */
	static Plan parse(String content, ForgeCatalog c, Lang lang) throws Invalid {
		JsonObject o;
		try {
			String s = content.strip();
			int a = s.indexOf('{'), z = s.lastIndexOf('}');
			if (a < 0 || z < a) throw new Invalid("no JSON");
			o = JsonParser.parseString(s.substring(a, z + 1)).getAsJsonObject();
		} catch (RuntimeException e) {
			throw new Invalid("broken JSON");
		}
		String ask = o.has("ask") && o.get("ask").isJsonPrimitive() ? o.get("ask").getAsString().strip() : "";
		List<Nlu.Parse> calls = new ArrayList<>();
		if (o.get("calls") instanceof JsonArray arr) {
			for (JsonElement el : arr) {
				if (calls.size() >= MAX_CALLS) break;
				if (!(el instanceof JsonObject call) || !call.has("tool")) throw new Invalid("a call without a tool");
				String name = call.get("tool").getAsString().strip().toLowerCase(Locale.ROOT);
				Nlu.Intent i = TOOLS.get(name);
				if (i == null) throw new Invalid("unknown tool " + name);
				String item = str(call, "item");
				long number = call.has("number") && call.get("number").isJsonPrimitive() ? Math.round(call.get("number").getAsDouble()) : -1;
				String nm = str(call, "name");
				ItemFinder.Hit hit = item.isEmpty() || c == null ? null : ItemFinder.find(c, item);
				if (NEEDS_ITEM.contains(i) && hit == null) throw new Invalid("no item for " + name + ": " + item);
				if (NEEDS_NUMBER.contains(i) && number < 0) throw new Invalid("no number for " + name);
				if (NEEDS_NAME.contains(i) && nm.isEmpty()) throw new Invalid("no name for " + name);
				calls.add(new Nlu.Parse(i, hit, number, nm, lang));
			}
		}
		if (calls.isEmpty() && ask.isEmpty()) throw new Invalid("nothing asked, nothing called");
		return new Plan(calls, ask);
	}

	private static String str(JsonObject o, String k) {
		return o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsString().strip() : "";
	}
}
