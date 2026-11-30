package dev.skyforge.gui.guide;

import dev.skyforge.config.Settings;
import dev.skyforge.forge.ForgeData;
import dev.skyforge.gui.TasksCache;
import dev.skyforge.read.StockReader;
import dev.skyforge.sources.MineGraph;
import dev.skyforge.sources.Sources;
import dev.skyforge.tasks.TaskEngine;
import dev.skyforge.util.Guard;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * The way to a raw material (key G): which material (the one you picked, else the first "collect" task), where it is mined
 * ({@link Sources}), and on the right island the shortest way over the mining graph to its nearest area, drawn as a line by
 * {@link GuideRender}. On another island it says where to go. It only shows the way - it never moves, turns or clicks. Worked out
 * once a second at most, and only when you moved or the target changed.
 */
public final class GuideRuntime {
	public static final String GUARD = "guide";
	static final double ARRIVED = 12;
	private static boolean on;
	private static String pinned;
	private static String material;
	private static List<Vec3> path = List.of();
	private static Vec3 goal;
	private static String goalName = "";
	private static String line = "";
	private static int revision;
	private static long lastAt;
	private static Vec3 lastFrom;
	private static String lastKey = "";

	private GuideRuntime() {
	}

	public static boolean on() {
		return on;
	}

	/** The key: on and off. */
	public static void toggle() {
		on = !on;
		lastKey = "";
		if (!on) clear();
		revision++;
	}

	/** "Show the way" to one material (from the Materials page): on, with that target. */
	public static void showTheWay(String id) {
		pinned = id;
		on = true;
		lastKey = "";
		revision++;
	}

	public static String pinned() {
		return pinned;
	}

	public static List<Vec3> path() {
		return path;
	}

	static Vec3 goal() {
		return goal;
	}

	static String goalName() {
		return goalName;
	}

	/** One line for the HUD ("Mithril · Rampart's Quarry · 120 m", "Mithril: go to the Dwarven Mines"), "" when off. */
	public static String hudLine() {
		return on ? line : "";
	}

	/** Counts every change of the line or the way (the HUD lays out again then). */
	public static int revision() {
		return revision;
	}

	private static void clear() {
		path = List.of();
		goal = null;
		goalName = "";
		line = "";
	}

	public static void tick(Minecraft mc) {
		if (!on || mc.player == null) return;
		Guard.run(GUARD, () -> update(mc));
	}

	/** The material to lead to: the picked one while the plan still needs it, else the first "collect" task. */
	private static String target() {
		String first = null;
		for (TaskEngine.Task t : TasksCache.tasks()) {
			if (t.kind() != TaskEngine.Kind.GATHER) continue;
			if (t.item().equals(pinned)) return pinned;
			if (first == null) first = t.item();
		}
		if (pinned != null && first == null) return pinned; // picked by hand without a plan
		return first;
	}

	private static void update(Minecraft mc) {
		long now = System.currentTimeMillis();
		Vec3 me = mc.player.position();
		String id = target();
		String area = StockReader.area();
		String key = id + "|" + area;
		boolean moved = lastFrom == null || lastFrom.distanceToSqr(me) > 9;
		if (key.equals(lastKey) && (!moved || now - lastAt < 1000)) {
			if (goal != null) refreshLine(me);
			return;
		}
		lastKey = key;
		lastAt = now;
		lastFrom = me;
		material = id;
		String old = line;
		compute(me, id, area);
		if (!line.equals(old)) revision++;
	}

	private static void compute(Vec3 me, String id, String area) {
		path = List.of();
		goal = null;
		goalName = "";
		if (id == null) {
			line = "Nothing to collect for your plan";
			return;
		}
		String name = ForgeData.name(id);
		List<Sources.Source> src = Sources.of(id);
		if (src.isEmpty()) {
			line = name + ": no known place";
			return;
		}
		String island = Sources.island(area);
		Sources.Source here = null;
		for (Sources.Source s : src) if (s.island().equals(island)) here = s;
		if (here == null) {
			Sources.Source s = src.get(0);
			line = name + ": go to the " + s.islandName() + (s.island().equals(Sources.DWARVEN) ? " (/warp mines)" : s.island().equals(Sources.DEEP) ? " (/warp deep)"
					: s.island().equals(Sources.HOLLOWS) ? " (from the Dwarven Mines)" : s.note().isEmpty() ? "" : " - " + s.note());
			return;
		}
		if (here.areas().isEmpty()) {
			line = name + ": " + (here.note().isEmpty() ? "anywhere here" : here.note());
			return;
		}
		MineGraph g = MineGraph.of(here.island());
		MineGraph.Way w = g == null ? null : g.way(me.x, me.y, me.z, here.areas());
		if (w == null) {
			line = name + ": " + String.join(", ", here.areas());
			return;
		}
		List<Vec3> pts = new ArrayList<>();
		pts.add(me);
		for (int[] p : w.points()) pts.add(new Vec3(p[0] + 0.5, p[1], p[2] + 0.5));
		goal = pts.get(pts.size() - 1);
		goalName = name + " · " + w.area() + (here.note().isEmpty() ? "" : " (" + here.note() + ")");
		path = me.distanceTo(goal) < ARRIVED ? List.of() : Curve.spline(pts);
		refreshLine(me);
	}

	private static void refreshLine(Vec3 me) {
		if (goal == null) return;
		double d = me.distanceTo(goal);
		String n = d < ARRIVED ? goalName + " · mine here" : goalName + " · " + Math.round(d) + " m";
		if (!n.equals(line)) {
			line = n;
			revision++;
		}
		if (d < ARRIVED && !path.isEmpty()) path = List.of();
	}

	/** The material shown now (for the HUD and the pages). */
	public static String material() {
		return material;
	}

	static boolean lineOn() {
		return Settings.get().guideLine;
	}
}
