package dev.skyforge.tasks;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Your own tasks (no Minecraft, tested): text, done, daily (unchecked again on a new day), priority (0 normal, 1 high, 2 top) and their
 * order. The list is sorted by priority, then by the order you gave; done ones go to the end.
 */
public final class TodoList {
	public static final class Todo {
		public final String id;
		public String text;
		public boolean done, daily;
		public int priority;

		public Todo(String id, String text) {
			this.id = id;
			this.text = text;
		}
	}

	private final List<Todo> items = new ArrayList<>();
	private String lastReset = "";
	private int next = 1;

	/** In the order to show: open ones by priority and your order, then done ones. */
	public List<Todo> sorted() {
		List<Todo> l = new ArrayList<>(items);
		l.sort(Comparator.comparing((Todo t) -> t.done).thenComparing(Comparator.comparingInt((Todo t) -> t.priority).reversed())
				.thenComparingInt(items::indexOf));
		return l;
	}

	public List<Todo> all() {
		return List.copyOf(items);
	}

	public Todo add(String text) {
		Todo t = new Todo("t" + next++, text.strip());
		items.add(t);
		return t;
	}

	public void remove(Todo t) {
		items.remove(t);
	}

	/** Moves a task up ({@code -1}) or down ({@code +1}) in your order. */
	public void move(Todo t, int dir) {
		int i = items.indexOf(t), j = i + dir;
		if (i < 0 || j < 0 || j >= items.size()) return;
		items.remove(i);
		items.add(j, t);
	}

	/** A new day: daily tasks are open again. True when something changed. */
	public boolean resetDaily(LocalDate today) {
		String d = today.toString();
		if (d.equals(lastReset)) return false;
		boolean first = lastReset.isEmpty();
		lastReset = d;
		if (first) return false; // the first day only sets the date
		boolean changed = true;
		for (Todo t : items) {
			if (t.daily && t.done) {
				t.done = false;
				changed = true;
			}
		}
		return changed;
	}

	public int open() {
		int n = 0;
		for (Todo t : items) if (!t.done) n++;
		return n;
	}

	public JsonObject toJson() {
		JsonObject o = new JsonObject();
		o.addProperty("version", 1);
		o.addProperty("lastReset", lastReset);
		o.addProperty("next", next);
		JsonArray a = new JsonArray();
		for (Todo t : items) {
			JsonObject j = new JsonObject();
			j.addProperty("id", t.id);
			j.addProperty("text", t.text);
			j.addProperty("done", t.done);
			j.addProperty("daily", t.daily);
			j.addProperty("priority", t.priority);
			a.add(j);
		}
		o.add("items", a);
		return o;
	}

	public static TodoList fromJson(JsonObject o) {
		TodoList l = new TodoList();
		if (o == null) return l;
		try {
			l.lastReset = o.has("lastReset") ? o.get("lastReset").getAsString() : "";
			l.next = o.has("next") ? o.get("next").getAsInt() : 1;
			if (o.get("items") instanceof JsonArray a) {
				for (JsonElement e : a) {
					if (!(e instanceof JsonObject j) || !j.has("text")) continue;
					Todo t = new Todo(j.has("id") ? j.get("id").getAsString() : "t" + l.next++, j.get("text").getAsString());
					t.done = j.has("done") && j.get("done").getAsBoolean();
					t.daily = j.has("daily") && j.get("daily").getAsBoolean();
					t.priority = j.has("priority") ? Math.max(0, Math.min(2, j.get("priority").getAsInt())) : 0;
					l.items.add(t);
				}
			}
		} catch (RuntimeException ignored) {
		}
		return l;
	}
}
