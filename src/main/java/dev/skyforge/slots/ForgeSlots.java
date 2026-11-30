package dev.skyforge.slots;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The forge of one SkyBlock profile (no Minecraft, tested): every slot with what is in it and when it is <b>done as a clock time</b>
 * (so it survives restarts), how many slots there are, and the Quick Forge percent - each with when it was read. Filled from the tab
 * list, the forge menu and the Heart of the Mountain menu.
 */
public final class ForgeSlots {
	/** A slot: number, state, item name and id (may be empty), done at (ms; 0 unknown), read at. */
	public record Slot(int number, ForgeText.State state, String item, String itemId, long doneAt, long readAt) {
		public boolean ready(long now) {
			return state == ForgeText.State.READY || (state == ForgeText.State.RUNNING && doneAt > 0 && doneAt <= now);
		}

		public boolean running(long now) {
			return state == ForgeText.State.RUNNING && !ready(now);
		}

		public boolean empty() {
			return state == ForgeText.State.EMPTY;
		}

		/** Seconds left, or -1 when unknown, 0 when done. */
		public long secondsLeft(long now) {
			if (ready(now)) return 0;
			return doneAt > 0 ? Math.max(0, (doneAt - now + 999) / 1000) : -1;
		}
	}

	private final List<Slot> slots = new ArrayList<>();
	/** Usable slots (not locked) as last read; 0 = unknown. */
	private int count;
	private long countAt;
	/** Quick Forge percent; -1 = unknown. */
	private double quickForge = -1;
	private long quickForgeAt;
	private long slotsAt;
	private int revision;

	public int revision() {
		return revision;
	}

	public List<Slot> slots() {
		return List.copyOf(slots);
	}

	public int count() {
		return count;
	}

	public double quickForge() {
		return quickForge;
	}

	public long slotsReadAt() {
		return slotsAt;
	}

	public long quickForgeReadAt() {
		return quickForgeAt;
	}

	/**
	 * A reading of all slots ({@code idOf} turns a name into an item id or null). A slot that was READY or running with the same item
	 * keeps its known end when the new reading has no time. Locked slots are not kept; they set the usable count.
	 */
	public boolean read(List<ForgeText.SlotLine> lines, java.util.function.Function<String, String> idOf, long now) {
		if (lines.isEmpty()) return false;
		List<Slot> out = new ArrayList<>();
		int usable = 0;
		for (ForgeText.SlotLine l : lines) {
			if (l.state() == ForgeText.State.LOCKED) continue;
			usable++;
			String id = l.item().isEmpty() ? "" : nz(idOf.apply(l.item()));
			long doneAt = switch (l.state()) {
				case RUNNING -> l.secondsLeft() >= 0 ? now + l.secondsLeft() * 1000 : previousEnd(l.number(), l.item(), 0);
				case READY -> previousEnd(l.number(), l.item(), now);
				default -> 0;
			};
			// a time read off a clock that only shows minutes: keep the older, finer end when it is within a minute
			Slot old = find(l.number());
			if (l.state() == ForgeText.State.RUNNING && old != null && old.state() == ForgeText.State.RUNNING && old.item().equals(l.item())
					&& old.doneAt() > 0 && Math.abs(old.doneAt() - doneAt) < 60_000) doneAt = old.doneAt();
			out.add(new Slot(l.number(), l.state(), l.item(), id, doneAt, now));
		}
		out.sort(Comparator.comparingInt(Slot::number));
		boolean changed = !same(out);
		slots.clear();
		slots.addAll(out);
		slotsAt = now;
		if (usable > 0 && usable != count) {
			count = usable;
			changed = true;
		}
		countAt = now;
		if (changed) revision++;
		return changed;
	}

	private boolean same(List<Slot> out) {
		if (out.size() != slots.size()) return false;
		for (int i = 0; i < out.size(); i++) {
			Slot a = out.get(i), b = slots.get(i);
			if (a.number() != b.number() || a.state() != b.state() || !a.item().equals(b.item()) || Math.abs(a.doneAt() - b.doneAt()) > 60_000) return false;
		}
		return true;
	}

	private Slot find(int number) {
		for (Slot s : slots) if (s.number() == number) return s;
		return null;
	}

	private long previousEnd(int number, String item, long fallback) {
		Slot s = find(number);
		return s != null && s.item().equals(item) && s.doneAt() > 0 ? s.doneAt() : fallback;
	}

	/** The Quick Forge percent read from the Heart of the Mountain. */
	public void quickForge(double percent, long now) {
		if (percent < 0) return;
		if (percent != quickForge) revision++;
		quickForge = percent;
		quickForgeAt = now;
	}

	private static String nz(String s) {
		return s == null ? "" : s;
	}

	/** Slots that are done now. */
	public int ready(long now) {
		int n = 0;
		for (Slot s : slots) if (s.ready(now)) n++;
		return n;
	}

	/** Free slots: empty ones, plus usable slots the reading did not show. */
	public int free() {
		int n = 0;
		for (Slot s : slots) if (s.empty()) n++;
		return n + Math.max(0, count - slots.size());
	}

	/** When the next running slot is done (ms), or 0. */
	public long nextDone(long now) {
		long t = 0;
		for (Slot s : slots) if (s.running(now) && s.doneAt() > 0 && (t == 0 || s.doneAt() < t)) t = s.doneAt();
		return t;
	}

	// ------------------------------------------------------------------ JSON

	public JsonObject toJson() {
		JsonObject o = new JsonObject();
		o.addProperty("version", 1);
		o.addProperty("count", count);
		o.addProperty("countAt", countAt);
		o.addProperty("quickForge", quickForge);
		o.addProperty("quickForgeAt", quickForgeAt);
		o.addProperty("slotsAt", slotsAt);
		JsonArray a = new JsonArray();
		for (Slot s : slots) {
			JsonObject j = new JsonObject();
			j.addProperty("n", s.number());
			j.addProperty("state", s.state().name());
			j.addProperty("item", s.item());
			j.addProperty("id", s.itemId());
			j.addProperty("doneAt", s.doneAt());
			j.addProperty("readAt", s.readAt());
			a.add(j);
		}
		o.add("slots", a);
		return o;
	}

	public static ForgeSlots fromJson(JsonObject o) {
		ForgeSlots f = new ForgeSlots();
		if (o == null) return f;
		try {
			f.count = o.has("count") ? o.get("count").getAsInt() : 0;
			f.countAt = o.has("countAt") ? o.get("countAt").getAsLong() : 0;
			f.quickForge = o.has("quickForge") ? o.get("quickForge").getAsDouble() : -1;
			f.quickForgeAt = o.has("quickForgeAt") ? o.get("quickForgeAt").getAsLong() : 0;
			f.slotsAt = o.has("slotsAt") ? o.get("slotsAt").getAsLong() : 0;
			if (o.get("slots") instanceof JsonArray a) {
				for (JsonElement e : a) {
					if (!(e instanceof JsonObject j)) continue;
					ForgeText.State st;
					try {
						st = ForgeText.State.valueOf(j.get("state").getAsString());
					} catch (RuntimeException x) {
						st = ForgeText.State.UNKNOWN;
					}
					f.slots.add(new Slot(j.get("n").getAsInt(), st, j.has("item") ? j.get("item").getAsString() : "", j.has("id") ? j.get("id").getAsString() : "",
							j.has("doneAt") ? j.get("doneAt").getAsLong() : 0, j.has("readAt") ? j.get("readAt").getAsLong() : 0));
				}
			}
		} catch (RuntimeException ignored) {
		}
		return f;
	}
}
