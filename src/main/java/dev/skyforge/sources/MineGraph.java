package dev.skyforge.sources;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.zip.GZIPInputStream;

/**
 * The walking graphs of the mining islands (Dwarven Mines, Crystal Hollows, Deep Caverns) from the SkyHanni-REPO (MIT, licence text
 * next to the data): points in the world, which are connected, and named areas. The way to a material is the shortest way over the
 * graph from the point nearest to you to the nearest point of one of its areas (Dijkstra; a few thousand points, well under a
 * millisecond). No Minecraft, tested.
 */
public final class MineGraph {
	/** A way: the points from near you to the goal, its length in blocks, and the area it ends in. */
	public record Way(List<int[]> points, double length, String area) {
	}

	private final int[][] nodes;
	private final int[][] edges;
	private final Map<String, List<Integer>> areas = new HashMap<>();

	private MineGraph(int[][] nodes, int[][] edges) {
		this.nodes = nodes;
		this.edges = edges;
	}

	private static volatile Map<String, MineGraph> all;

	/** The graph of an island ("dwarven", "hollows", "deep"), or null. */
	public static MineGraph of(String island) {
		if (island == null) return null;
		if (all == null) load();
		return all.get(island);
	}

	private static synchronized void load() {
		if (all != null) return;
		Map<String, MineGraph> m = new HashMap<>();
		try (InputStream raw = MineGraph.class.getResourceAsStream("/assets/skyforge/data/mining_graphs.json.gz")) {
			if (raw != null) {
				JsonObject root = JsonParser.parseReader(new InputStreamReader(new GZIPInputStream(raw), StandardCharsets.UTF_8)).getAsJsonObject();
				for (Map.Entry<String, JsonElement> e : root.entrySet()) {
					JsonObject o = e.getValue().getAsJsonObject();
					JsonArray ns = o.getAsJsonArray("nodes"), es = o.getAsJsonArray("edges");
					int[][] nodes = new int[ns.size()][];
					for (int i = 0; i < nodes.length; i++) {
						JsonArray p = ns.get(i).getAsJsonArray();
						nodes[i] = new int[] {p.get(0).getAsInt(), p.get(1).getAsInt(), p.get(2).getAsInt()};
					}
					int[][] edges = new int[es.size()][];
					for (int i = 0; i < edges.length; i++) {
						JsonArray a = es.get(i).getAsJsonArray();
						edges[i] = new int[a.size()];
						for (int k = 0; k < a.size(); k++) edges[i][k] = a.get(k).getAsInt();
					}
					MineGraph g = new MineGraph(nodes, edges);
					for (JsonElement n : o.getAsJsonArray("named")) {
						JsonArray a = n.getAsJsonArray();
						String type = a.get(2).getAsString();
						if (type.equals("area") || type.equals("small_area")) g.areas.computeIfAbsent(a.get(1).getAsString(), k -> new ArrayList<>()).add(a.get(0).getAsInt());
					}
					m.put(e.getKey(), g);
				}
			}
		} catch (Exception e) {
			org.slf4j.LoggerFactory.getLogger("skyforge").warn("mining graphs could not be read: {}", e.toString());
		}
		all = m;
	}

	public int size() {
		return nodes.length;
	}

	public boolean hasArea(String name) {
		return areas.containsKey(name);
	}

	/** The point nearest to a position. */
	public int nearest(double x, double y, double z) {
		int best = 0;
		double bd = Double.MAX_VALUE;
		for (int i = 0; i < nodes.length; i++) {
			double dx = nodes[i][0] - x, dy = (nodes[i][1] - y) * 1.5, dz = nodes[i][2] - z;
			double d = dx * dx + dy * dy + dz * dz;
			if (d < bd) {
				bd = d;
				best = i;
			}
		}
		return best;
	}

	private double dist(int a, int b) {
		double dx = nodes[a][0] - nodes[b][0], dy = nodes[a][1] - nodes[b][1], dz = nodes[a][2] - nodes[b][2];
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	/** The shortest way from a position to the nearest point of any of the areas, or null (no such area, or not connected). */
	public Way way(double x, double y, double z, List<String> wanted) {
		Map<Integer, String> goals = new HashMap<>();
		for (String a : wanted) for (int i : areas.getOrDefault(a, List.of())) goals.put(i, a);
		if (goals.isEmpty()) return null;
		int start = nearest(x, y, z);
		double[] d = new double[nodes.length];
		int[] from = new int[nodes.length];
		Arrays.fill(d, Double.MAX_VALUE);
		Arrays.fill(from, -1);
		d[start] = 0;
		PriorityQueue<double[]> q = new PriorityQueue<>((a, b) -> Double.compare(a[0], b[0]));
		q.add(new double[] {0, start});
		int goal = -1;
		while (!q.isEmpty()) {
			double[] c = q.poll();
			int u = (int) c[1];
			if (c[0] > d[u]) continue;
			if (goals.containsKey(u)) {
				goal = u;
				break;
			}
			for (int v : edges[u]) {
				if (v < 0 || v >= nodes.length) continue;
				double nd = d[u] + dist(u, v);
				if (nd < d[v]) {
					d[v] = nd;
					from[v] = u;
					q.add(new double[] {nd, v});
				}
			}
		}
		if (goal < 0) return null;
		List<int[]> pts = new ArrayList<>();
		for (int v = goal; v != -1; v = from[v]) pts.add(nodes[v]);
		Collections.reverse(pts);
		return new Way(pts, d[goal], goals.get(goal));
	}
}
