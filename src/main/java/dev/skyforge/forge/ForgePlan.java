package dev.skyforge.forge;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Works out one forge goal: the recipe tree down to the raw materials, what you already have taken off on the way (a finished
 * part is not broken down any further), the forge time (all of it, the longest chain, and how long it takes with your slots) and
 * the steps in order. Pure arithmetic, no game calls - worked out once whenever the goal or what you have changes.
 */
public final class ForgePlan {
	/** A tree this big is broken data, not a real recipe: stop there. */
	private static final int MAX_NODES = 20_000;
	/** More forge jobs than this are not simulated (the estimate is left out). */
	private static final long MAX_JOBS = 100_000;
	/** The root above several goals (not an item). */
	public static final String ALL = "#GOALS";

	/** One place in the recipe tree. */
	public static final class Node {
		public final String id;
		/** How many are needed here. */
		public final long need;
		public final int depth;
		/** The path from the goal, for remembering what is folded. */
		public final String key;
		public final Node parent;
		public final List<Node> kids = new ArrayList<>();
		/** Taken from what you have (or from what an earlier craft made too many of). */
		public long fromStock;
		/** How often the recipe runs here (0: covered by what you have, or a raw material). */
		public long crafts;
		public boolean raw;
		/** Kept whole on purpose (right click). */
		public boolean stopped;
		/** The recipe leads back to itself: counted as a material. */
		public boolean cycle;
		/** Seconds: the longest forge chain from here down. */
		public long chain;
		/** How many recipe steps lie below this one. */
		public int height;
		// scheduling
		private long kidsLeft;
		private long jobsLeft;
		private long readyAt;
		private long finish;

		/** The recipe used here; null for a raw material (or a part kept whole). */
		private final ForgeData.Recipe recipe;

		Node(String id, long need, int depth, String key, Node parent, ForgeData.Recipe recipe) {
			this.id = id;
			this.need = need;
			this.depth = depth;
			this.key = key;
			this.parent = parent;
			this.recipe = recipe;
		}

		public long missing() {
			return raw ? Math.max(0, need - fromStock) : 0;
		}

		/** The item's recipe (also for a part kept whole, so it can be broken down again). */
		public ForgeData.Recipe recipe() {
			return recipe != null ? recipe : ForgeData.recipe(id);
		}
	}

	/** One item summed over the whole tree. */
	public static final class Line {
		public final String id;
		public long need;
		public long fromStock;
		public long crafts;
		/** What you have of it. */
		public long have;
		/** Seconds of forging that wait on this material (the longest chain above it). */
		public long chainAbove;
		public long chain;
		public int height;
		/** How many it takes with nothing in hand (0 until known): the need before what you have of its compacted forms is taken off. */
		public long baseNeed;

		Line(String id) {
			this.id = id;
		}

		public long missing() {
			return Math.max(0, need - fromStock);
		}

		/** How much is no longer missing, counted up: what you have of it plus what your compacted forms of it stand for. */
		public long covered() {
			long full = baseNeed > 0 ? Math.max(baseNeed, need) : need;
			return Math.max(0, full - missing());
		}

		/** The need with nothing in hand (falls back to {@link #need}). */
		public long fullNeed() {
			return baseNeed > 0 ? Math.max(baseNeed, need) : need;
		}
	}

	/** One step of the plan: run the recipe of {@code id} {@code crafts} times ({@code possible} of them right now). */
	public record Step(String id, long crafts, long possible, long seconds, int count, boolean forge, int height, long chain) {
	}

	/** The goal; {@link #ALL} when there are several. */
	public final String target;
	/** Every goal with its amount. */
	public final List<ForgeData.Ing> goals;
	private final ForgeData.Recipe allRecipe;
	public final long qty;
	public final int slots;
	public final int quickForge;
	public final Node root;
	/** Raw materials: the most missing first, done ones at the end. */
	public final List<Line> raws;
	/** Parts with a recipe (finished parts you may already have), the biggest first. */
	public final List<Line> parts;
	/** Seconds of forging in total (one slot after the other). */
	public final long forgeSeconds;
	/** Seconds of the longest chain: the least it can take, with slots to spare. */
	public final long chainSeconds;
	/** Seconds with {@link #slots} slots, every material there; -1 when too big to simulate. */
	public final long estimateSeconds;
	public final long forgeJobs;
	public final long craftJobs;
	/** Every step, from the bottom up. */
	public final List<Step> order;
	/** Steps whose ingredients you have right now. */
	public final List<Step> ready;
	/** Missing raw materials, the ones the longest forging waits on first. */
	public final List<Line> collectNext;
	/** 0..1: how far along you are, every raw material counting the same (finished parts count as the materials in them). */
	public final float progress;
	/** True when nothing is missing any more. */
	public final boolean complete;

	// building
	private final Map<String, Long> pool = new HashMap<>();
	private final Set<String> stop;
	private final Map<String, Line> rawMap = new LinkedHashMap<>();
	private final Map<String, Line> partMap = new LinkedHashMap<>();
	private int nodes;
	private long forgeSum;
	private long forgeJobCount;
	private long craftJobCount;

	private ForgePlan(List<ForgeData.Ing> goals, Map<String, Long> have, Set<String> stop, int slots, int quickForge, boolean baseline) {
		this.goals = List.copyOf(goals);
		boolean one = goals.size() == 1;
		this.target = one ? goals.get(0).id() : ALL;
		this.qty = one ? Math.max(1, goals.get(0).amount()) : 1;
		this.slots = Math.max(1, slots);
		this.quickForge = Math.max(0, Math.min(100, quickForge));
		this.stop = stop == null ? Set.of() : stop;
		this.allRecipe = new ForgeData.Recipe(ALL, -1, 1, this.goals); // several goals: one root above them, so they share what you have
		if (have != null) for (Map.Entry<String, Long> e : have.entrySet()) if (e.getValue() != null && e.getValue() > 0) pool.put(e.getKey(), e.getValue());
		this.root = build(target, this.qty, 0, new HashSet<>(), target, 0L, null);
		this.forgeSeconds = forgeSum;
		this.forgeJobs = forgeJobCount;
		this.craftJobs = craftJobCount;
		this.chainSeconds = root.crafts > 0 ? root.chain : 0;
		for (Line l : rawMap.values()) l.have = have == null ? 0 : have.getOrDefault(l.id, 0L);
		for (Line l : partMap.values()) l.have = have == null ? 0 : have.getOrDefault(l.id, 0L);

		List<Line> r = new ArrayList<>(rawMap.values());
		r.sort(Comparator.comparing((Line l) -> l.id.equals(ForgeData.COINS))
				.thenComparing(l -> l.missing() == 0)
				.thenComparing(Comparator.comparingLong((Line l) -> l.need).reversed())
				.thenComparing(l -> ForgeData.name(l.id)));
		this.raws = List.copyOf(r);
		List<Line> p = new ArrayList<>(partMap.values());
		Set<String> goalIds = new HashSet<>();
		for (ForgeData.Ing g : this.goals) goalIds.add(g.id());
		p.removeIf(l -> goalIds.contains(l.id));
		p.sort(Comparator.comparingInt((Line l) -> l.height).reversed().thenComparing(l -> ForgeData.name(l.id)));
		this.parts = List.copyOf(p);

		List<Step> steps = new ArrayList<>();
		List<Step> now = new ArrayList<>();
		for (Line l : partMap.values()) {
			if (l.crafts <= 0) continue;
			ForgeData.Recipe rec = ForgeData.recipe(l.id);
			long possible = l.crafts;
			for (ForgeData.Ing in : rec.inputs()) {
				long got = have == null ? 0 : have.getOrDefault(in.id(), 0L);
				possible = Math.min(possible, got / in.amount());
			}
			Step s = new Step(l.id, l.crafts, Math.max(0, possible), rec.forge() ? seconds(rec) : -1, rec.count(), rec.forge(), l.height, l.chain);
			steps.add(s);
			if (s.possible() > 0) now.add(s);
		}
		Comparator<Step> byOrder = Comparator.comparingInt(Step::height)
				.thenComparing(s -> !s.forge())
				.thenComparing(Comparator.comparingLong(Step::chain).reversed())
				.thenComparing(s -> ForgeData.name(s.id()));
		steps.sort(byOrder);
		now.sort(Comparator.comparing((Step s) -> !s.forge()).thenComparing(Comparator.comparingLong(Step::chain).reversed()));
		this.order = List.copyOf(steps);
		this.ready = List.copyOf(now);

		List<Line> next = new ArrayList<>();
		for (Line l : raws) if (l.missing() > 0) next.add(l);
		next.sort(Comparator.comparingLong((Line l) -> l.chainAbove).reversed().thenComparing(Comparator.comparingLong(Line::missing).reversed()));
		this.collectNext = List.copyOf(next);

		boolean done = true;
		for (Line l : raws) if (l.missing() > 0) done = false;
		this.complete = done;
		this.estimateSeconds = baseline ? 0 : schedule();
		// the same goals with nothing in hand: what each raw material would take - "have" is then counted up (3 Fine Ruby = 19,200 Rough)
		ForgePlan base = baseline ? null : have == null || have.isEmpty() ? this : new ForgePlan(goals, Map.of(), stop, slots, quickForge, true);
		if (base != null) for (Line b : base.raws) {
			Line l = rawMap.get(b.id);
			if (l != null) l.baseNeed = b.need;
		}
		this.progress = baseline ? 0f : progress(base);
	}

	/** The plan for {@code qty} of {@code target}. */
	public static ForgePlan of(String target, long qty, Map<String, Long> have, Set<String> stop, int slots, int quickForge) {
		return new ForgePlan(List.of(new ForgeData.Ing(target, Math.max(1, qty))), have, stop, slots, quickForge, false);
	}

	/** One plan for several goals: they share what you have (the first goal takes first) and the forge slots. */
	public static ForgePlan ofGoals(List<ForgeData.Ing> goals, Map<String, Long> have, Set<String> stop, int slots, int quickForge) {
		return new ForgePlan(goals, have, stop, slots, quickForge, false);
	}

	/** Forge seconds of one run of a recipe, Quick Forge taken off. */
	public long seconds(ForgeData.Recipe r) {
		if (r == null || !r.forge()) return 0;
		return Math.round(r.seconds() * (100 - quickForge) / 100.0);
	}

	private Node build(String id, long need, int depth, Set<String> path, String key, long above, Node parent) {
		boolean all = ALL.equals(id);
		ForgeData.Recipe r = all ? allRecipe : ForgeData.recipe(id);
		boolean goal = parent == null || ALL.equals(parent.id); // a goal itself is never "kept whole"
		boolean stopped = r != null && !goal && stop.contains(id);
		boolean cycle = r != null && path.contains(id);
		boolean raw = r == null || stopped || cycle || ForgeData.COINS.equals(id) || ++nodes > MAX_NODES;
		Node n = new Node(id, need, depth, key, parent, raw ? null : r);
		long take = all ? 0 : Math.min(pool.getOrDefault(id, 0L), need);
		if (take > 0) pool.merge(id, -take, Long::sum);
		n.fromStock = take;
		long left = need - take;
		if (raw) {
			n.raw = true;
			n.stopped = stopped;
			n.cycle = cycle;
			Line l = rawMap.computeIfAbsent(id, Line::new);
			l.need += need;
			l.fromStock += take;
			if (left > 0) l.chainAbove = Math.max(l.chainAbove, above);
			return n;
		}
		Line l = all ? null : partMap.computeIfAbsent(id, Line::new);
		if (l != null) {
			l.need += need;
			l.fromStock += take;
		}
		if (left <= 0) return n;
		long crafts = (left + r.count() - 1) / r.count();
		n.crafts = crafts;
		if (l != null) l.crafts += crafts;
		long extra = crafts * r.count() - left;
		if (extra > 0) pool.merge(id, extra, Long::sum); // made one go too many: the next one who needs it takes it from here
		long own = seconds(r);
		if (r.forge()) {
			forgeSum += crafts * own;
			forgeJobCount += crafts;
		} else if (!all) craftJobCount += crafts;
		path.add(id);
		List<ForgeData.Ing> ins = r.inputs();
		for (int i = 0; i < ins.size(); i++) {
			ForgeData.Ing in = ins.get(i);
			n.kids.add(build(in.id(), crafts * in.amount(), depth + 1, path, key + "/" + i + in.id(), above + own, n));
		}
		path.remove(id);
		long kidChain = 0;
		int h = 0;
		for (Node k : n.kids) {
			if (k.crafts <= 0) continue;
			kidChain = Math.max(kidChain, k.chain);
			h = Math.max(h, k.height + 1);
		}
		n.chain = own + kidChain;
		n.height = h;
		if (l != null) {
			l.height = Math.max(l.height, h);
			l.chain = Math.max(l.chain, n.chain);
		}
		return n;
	}

	// ------------------------------------------------------------------------------------------------ the estimate --

	/**
	 * How long everything takes with {@link #slots} forge slots, every material already there: each forge run is a job, a part can start
	 * once all its ingredients are done, a free slot always takes the job with the longest chain still behind it. Crafting is instant.
	 */
	private long schedule() {
		if (root.crafts <= 0) return 0;
		if (forgeJobCount > MAX_JOBS) return -1;
		List<Node> all = new ArrayList<>();
		collect(root, all);
		List<Node> pending = new ArrayList<>();
		for (Node n : all) {
			n.kidsLeft = 0;
			for (Node k : n.kids) if (k.crafts > 0) n.kidsLeft++;
			n.jobsLeft = n.crafts;
			n.readyAt = 0;
			n.finish = 0;
		}
		for (Node n : all) if (n.kidsLeft == 0) ready(n, 0, pending);
		long[] free = new long[slots];
		int guard = 0;
		while (!pending.isEmpty() && guard++ < MAX_JOBS * 3) {
			int s = 0;
			for (int i = 1; i < free.length; i++) if (free[i] < free[s]) s = i;
			long t = free[s];
			Node best = null;
			long soonest = Long.MAX_VALUE;
			for (Node n : pending) {
				soonest = Math.min(soonest, n.readyAt);
				if (n.readyAt <= t && (best == null || n.chain > best.chain)) best = n;
			}
			if (best == null) { // nothing can start yet: this slot waits for the next part to be ready
				free[s] = soonest;
				continue;
			}
			long end = t + seconds(best.recipe());
			free[s] = end;
			best.finish = Math.max(best.finish, end);
			if (--best.jobsLeft <= 0) {
				pending.remove(best);
				done(best, best.finish, pending);
			}
		}
		return root.finish;
	}

	private static void collect(Node n, List<Node> out) {
		if (n.crafts <= 0) return;
		out.add(n);
		for (Node k : n.kids) collect(k, out);
	}

	private void ready(Node n, long t, List<Node> pending) {
		n.readyAt = t;
		if (n.recipe().forge()) pending.add(n);
		else done(n, t, pending); // crafting: right away
	}

	private void done(Node n, long t, List<Node> pending) {
		n.finish = t;
		Node p = n.parent;
		if (p == null || p.crafts <= 0) return;
		p.readyAt = Math.max(p.readyAt, t);
		if (--p.kidsLeft == 0) ready(p, p.readyAt, pending);
	}

	// ------------------------------------------------------------------------------------------------ progress --

	/** Against the same goal with nothing in hand: how much of every raw material is no longer missing. */
	private float progress(ForgePlan base) {
		if (base == this || base.raws.isEmpty()) return complete ? 1f : 0f;
		float sum = 0;
		for (Line b : base.raws) {
			if (b.need <= 0) {
				sum += 1;
				continue;
			}
			Line now = rawMap.get(b.id);
			long missing = now == null ? 0 : now.missing();
			sum += Math.max(0f, Math.min(1f, 1f - missing / (float) b.need));
		}
		return sum / base.raws.size();
	}
}
