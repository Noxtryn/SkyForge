package dev.skyforge.tasks;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

/**
 * Your pace per material (no Minecraft, tested): the totals seen now and then, and from them how much you gained in the last hour of
 * play. Only gains count (spending in the forge does not slow it down); a pause longer than ten minutes starts a new stretch, so time
 * away does not count. Kept while the game runs, not saved.
 */
public final class RateMeter {
	private static final long WINDOW = 60 * 60_000L, GAP = 10 * 60_000L, MIN_SPAN = 3 * 60_000L;

	private record Sample(long at, long total) {
	}

	private final Map<String, ArrayDeque<Sample>> samples = new HashMap<>();

	/** The total of an item now. */
	public void observe(String id, long total, long now) {
		ArrayDeque<Sample> q = samples.computeIfAbsent(id, k -> new ArrayDeque<>());
		Sample last = q.peekLast();
		if (last != null && now - last.at() > GAP) q.clear(); // a pause: a new stretch
		if (last != null && last.total() == total && now - last.at() < 60_000) return; // nothing new: keep it small
		q.addLast(new Sample(now, total));
		while (!q.isEmpty() && now - q.peekFirst().at() > WINDOW) q.removeFirst();
	}

	/** Items per hour while you were at it, or -1 when there is not enough to say. */
	public double perHour(String id, long now) {
		ArrayDeque<Sample> q = samples.get(id);
		if (q == null || q.size() < 2) return -1;
		Sample last = q.peekLast();
		if (now - last.at() > GAP) return -1;
		long gained = 0;
		Sample prev = null;
		for (Sample s : q) {
			if (prev != null && s.total() > prev.total()) gained += s.total() - prev.total();
			prev = s;
		}
		long span = last.at() - q.peekFirst().at();
		if (gained <= 0 || span < MIN_SPAN) return -1;
		return gained * 3_600_000.0 / span;
	}

	/** Every item with a pace now. */
	public Map<String, Double> rates(long now) {
		Map<String, Double> m = new HashMap<>();
		for (String id : samples.keySet()) {
			double r = perHour(id, now);
			if (r > 0) m.put(id, r);
		}
		return m;
	}
}
