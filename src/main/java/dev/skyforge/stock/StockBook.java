package dev.skyforge.stock;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What one SkyBlock profile has, by where it was seen (no Minecraft, tested): every source - the sacks, the inventory, an Ender Chest
 * page, a backpack, the vault, a chest on the island - keeps its own counts and when it was last read; the total of an item is the sum
 * over all sources. A storage read replaces that source (so "now empty" counts too); sack messages change single items.
 * <p>
 * By hand: a count you set wins until a reading shows that item <b>changed</b> after you set it - an unchanged inventory read every
 * second does not undo it, a new sack message or a different count does. So the newest real information always counts.
 */
public final class StockBook {
	/** A source: its counts, when it was last read, and when each item's count last changed there. */
	public static final class Source {
		public final String key;
		public String label;
		public long readAt;
		public final Map<String, Long> counts = new HashMap<>();
		final Map<String, Long> changedAt = new HashMap<>();

		Source(String key, String label) {
			this.key = key;
			this.label = label;
		}
	}

	/** A count set by hand and when. */
	public record Manual(long count, long at) {
	}

	/** Where an item is: a source's label, how many, when that source was read. */
	public record Where(String key, String label, long count, long readAt) {
	}

	public static final String SACKS = "sacks", INVENTORY = "inventory";

	private final Map<String, Source> sources = new LinkedHashMap<>();
	private final Map<String, Manual> manual = new HashMap<>();
	private int revision;

	public int revision() {
		return revision;
	}

	public List<Source> sources() {
		List<Source> l = new ArrayList<>(sources.values());
		l.sort(Comparator.comparingInt((Source s) -> order(s.key)).thenComparing(s -> s.label));
		return l;
	}

	private static int order(String key) {
		if (key.equals(SACKS)) return 0;
		if (key.equals(INVENTORY)) return 1;
		if (key.startsWith("ender:")) return 2;
		if (key.startsWith("backpack:")) return 3;
		if (key.equals("vault")) return 4;
		return 5;
	}

	private Source source(String key, String label) {
		Source s = sources.computeIfAbsent(key, k -> new Source(k, label));
		if (label != null) s.label = label;
		return s;
	}

	/** A whole source read: what it holds now (items it no longer holds go). True when anything changed. */
	public boolean replace(String key, String label, Map<String, Long> counts, long now) {
		Source s = source(key, label);
		boolean changed = false;
		for (String id : new ArrayList<>(s.counts.keySet())) {
			if (!counts.containsKey(id) || counts.get(id) <= 0) {
				s.counts.remove(id);
				s.changedAt.put(id, now);
				changed = true;
			}
		}
		for (Map.Entry<String, Long> e : counts.entrySet()) {
			if (e.getValue() == null || e.getValue() <= 0) continue;
			Long old = s.counts.put(e.getKey(), e.getValue());
			if (old == null || !old.equals(e.getValue())) {
				s.changedAt.put(e.getKey(), now);
				changed = true;
			}
		}
		s.readAt = now;
		if (changed) revision++;
		return changed;
	}

	/** Some items of a source read (one sack of all sacks): only these change. */
	public boolean putSome(String key, String label, Map<String, Long> counts, long now) {
		Source s = source(key, label);
		boolean changed = false;
		for (Map.Entry<String, Long> e : counts.entrySet()) {
			long v = Math.max(0, e.getValue() == null ? 0 : e.getValue());
			Long old = v > 0 ? s.counts.put(e.getKey(), v) : s.counts.remove(e.getKey());
			if (old == null ? v > 0 : old != v) {
				s.changedAt.put(e.getKey(), now);
				changed = true;
			}
		}
		s.readAt = now;
		if (changed) revision++;
		return changed;
	}

	/** A "[Sacks] +12 Mithril" line: one item of the sacks changes by {@code delta}. */
	public void sackDelta(String id, long delta, long now) {
		if (delta == 0) return;
		Source s = source(SACKS, "Sacks");
		long v = Math.max(0, s.counts.getOrDefault(id, 0L) + delta);
		if (v > 0) s.counts.put(id, v);
		else s.counts.remove(id);
		s.changedAt.put(id, now);
		s.readAt = now;
		revision++;
	}

	/** A count by hand. */
	public void setManual(String id, long count, long now) {
		manual.put(id, new Manual(Math.max(0, count), now));
		revision++;
	}

	/** Back to what the game shows. */
	public void clearManual(String id) {
		if (manual.remove(id) != null) revision++;
	}

	/** Forget a source (a chest that is gone, a backpack sold). */
	public void forget(String key) {
		if (sources.remove(key) != null) revision++;
	}

	/** The by-hand count that still counts for this item, or null. */
	public Manual manual(String id) {
		Manual m = manual.get(id);
		if (m == null) return null;
		for (Source s : sources.values()) {
			Long c = s.changedAt.get(id);
			if (c != null && c > m.at()) return null;
		}
		return m;
	}

	public boolean byHand(String id) {
		return manual(id) != null;
	}

	/** What the game shows of an item (sum over the sources). */
	public long read(String id) {
		long n = 0;
		for (Source s : sources.values()) n += s.counts.getOrDefault(id, 0L);
		return n;
	}

	/** What counts: by hand while that is newer, else what the game shows. */
	public long count(String id) {
		Manual m = manual(id);
		return m != null ? m.count() : read(id);
	}

	/** Everything, by id (by hand where it counts). */
	public Map<String, Long> totals() {
		Map<String, Long> m = new HashMap<>();
		for (Source s : sources.values()) s.counts.forEach((k, v) -> m.merge(k, v, Long::sum));
		for (String id : manual.keySet()) {
			Manual x = manual(id);
			if (x == null) continue;
			if (x.count() > 0) m.put(id, x.count());
			else m.remove(id);
		}
		return m;
	}

	/** Where an item lies, the most first. */
	public List<Where> where(String id) {
		List<Where> l = new ArrayList<>();
		for (Source s : sources.values()) {
			Long c = s.counts.get(id);
			if (c != null && c > 0) l.add(new Where(s.key, s.label, c, s.readAt));
		}
		l.sort(Comparator.comparingLong(Where::count).reversed());
		return l;
	}

	/** When an item was last seen (the newest read of a source that holds it, or its last change); 0 = never. */
	public long lastSeen(String id) {
		long t = 0;
		for (Source s : sources.values()) {
			if (s.counts.containsKey(id)) t = Math.max(t, s.readAt);
			Long c = s.changedAt.get(id);
			if (c != null) t = Math.max(t, c);
		}
		return t;
	}

	// ------------------------------------------------------------------ JSON

	public JsonObject toJson() {
		JsonObject o = new JsonObject();
		o.addProperty("version", 1);
		JsonObject src = new JsonObject();
		for (Source s : sources.values()) {
			JsonObject j = new JsonObject();
			j.addProperty("label", s.label);
			j.addProperty("readAt", s.readAt);
			JsonObject c = new JsonObject();
			s.counts.forEach(c::addProperty);
			j.add("counts", c);
			JsonObject ch = new JsonObject();
			s.changedAt.forEach(ch::addProperty);
			j.add("changedAt", ch);
			src.add(s.key, j);
		}
		o.add("sources", src);
		JsonObject man = new JsonObject();
		manual.forEach((k, m) -> {
			JsonObject j = new JsonObject();
			j.addProperty("count", m.count());
			j.addProperty("at", m.at());
			man.add(k, j);
		});
		o.add("manual", man);
		return o;
	}

	/** Tolerant: what cannot be read is left out. */
	public static StockBook fromJson(JsonObject o) {
		StockBook b = new StockBook();
		if (o == null) return b;
		try {
			if (o.get("sources") instanceof JsonObject src) {
				for (Map.Entry<String, JsonElement> e : src.entrySet()) {
					if (!(e.getValue() instanceof JsonObject j)) continue;
					Source s = b.source(e.getKey(), j.has("label") ? j.get("label").getAsString() : e.getKey());
					s.readAt = j.has("readAt") ? j.get("readAt").getAsLong() : 0;
					if (j.get("counts") instanceof JsonObject c) for (Map.Entry<String, JsonElement> x : c.entrySet()) {
						long v = x.getValue().getAsLong();
						if (v > 0) s.counts.put(x.getKey(), v);
					}
					if (j.get("changedAt") instanceof JsonObject c) for (Map.Entry<String, JsonElement> x : c.entrySet()) s.changedAt.put(x.getKey(), x.getValue().getAsLong());
				}
			}
			if (o.get("manual") instanceof JsonObject man) {
				for (Map.Entry<String, JsonElement> e : man.entrySet()) {
					if (e.getValue() instanceof JsonObject j && j.has("count")) b.manual.put(e.getKey(), new Manual(j.get("count").getAsLong(), j.has("at") ? j.get("at").getAsLong() : 0));
				}
			}
		} catch (RuntimeException ignored) {
		}
		return b;
	}
}
