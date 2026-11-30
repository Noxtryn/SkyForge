package dev.skyforge.forgeplan;

import dev.skyforge.forge.ForgeCatalog;
import dev.skyforge.forge.ForgeData;
import dev.skyforge.forge.ForgeItem;
import dev.skyforge.forge.ForgePlan;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The forge planner (like {@code Planner} in SkyAttribute): one {@link ForgePlan} over all active goals of a profile - they share what
 * you have, the first goal takes first - with its parts kept whole, its slots and Quick Forge; how far each goal is on its own; and the
 * next steps in the order they matter: into the forge now (the longest chain first, since it decides when you are done), craft now,
 * then the missing raw materials (the ones the longest forging waits on first), then coins. Done is a goal when its item is in hand;
 * progress counts the materials (what you have of them, finished parts as the materials in them) and stays below 100 % until then.
 * No Minecraft; tested.
 */
public final class ForgePlanner {
	private ForgePlanner() {
	}

	/** How many next steps of each kind are listed at most. */
	static final int MAX_FORGE = 7, MAX_CRAFT = 5, MAX_COLLECT = 6;

	public static ForgePlanResult compute(ForgeCatalog c, ForgeProfile p, Map<String, Long> have) {
		long t0 = System.nanoTime();
		List<String> warnings = new ArrayList<>();
		List<ForgeData.Ing> goals = new ArrayList<>();
		List<ForgeGoal> used = new ArrayList<>();
		for (ForgeGoal g : p.activeGoals()) {
			ForgeItem it = c.item(g.item);
			if (it == null || it.raw()) {
				warnings.add((it == null ? "Unknown item " + g.item : it.name() + " has no recipe") + ": the goal is left out.");
				continue;
			}
			goals.add(new ForgeData.Ing(g.item, g.amount));
			used.add(g);
		}
		if (goals.isEmpty()) return new ForgePlanResult(null, Map.of(), 0f, false, List.of(), warnings, (System.nanoTime() - t0) / 1_000_000);
		Map<String, Long> stock = have == null ? Map.of() : have;
		ForgePlan all = ForgePlan.ofGoals(goals, stock, p.keptWhole, p.slots, p.quickForge);
		Map<String, Float> progress = new LinkedHashMap<>();
		for (ForgeGoal g : used) progress.put(g.id, ForgePlan.of(g.item, g.amount, stock, p.keptWhole, p.slots, p.quickForge).progress);

		// done means: every goal's item is in hand - the core's "complete" only says that nothing is missing to make them any more
		boolean done = true;
		for (ForgeGoal g : used) if (stock.getOrDefault(g.item, 0L) < g.amount) done = false;
		for (ForgeGoal g : used) if (stock.getOrDefault(g.item, 0L) < g.amount) progress.put(g.id, Math.min(0.99f, progress.get(g.id)));
		float total = done ? 1f : Math.min(0.99f, all.progress);
		List<ForgePlanResult.NextStep> steps = new ArrayList<>();
		if (done) steps.add(new ForgePlanResult.NextStep(ForgePlanResult.StepKind.DONE, null, 0, -1, "Every goal is complete."));
		else {
			List<ForgePlan.Step> forge = new ArrayList<>(), craft = new ArrayList<>();
			for (ForgePlan.Step s : all.ready) (s.forge() ? forge : craft).add(s);
			forge.sort(Comparator.comparingLong(ForgePlan.Step::chain).reversed().thenComparing(s -> ForgeData.name(s.id())));
			craft.sort(Comparator.comparingInt(ForgePlan.Step::height).reversed().thenComparing(s -> ForgeData.name(s.id())));
			for (int i = 0; i < Math.min(MAX_FORGE, forge.size()); i++) {
				ForgePlan.Step s = forge.get(i);
				steps.add(new ForgePlanResult.NextStep(ForgePlanResult.StepKind.FORGE_NOW, s.id(), s.possible(), all.seconds(ForgeData.recipe(s.id())),
						"Everything it takes is there; " + (s.chain() > 0 ? "the plan waits on it." : "it is needed.")));
			}
			for (int i = 0; i < Math.min(MAX_CRAFT, craft.size()); i++) {
				ForgePlan.Step s = craft.get(i);
				steps.add(new ForgePlanResult.NextStep(ForgePlanResult.StepKind.CRAFT_NOW, s.id(), s.possible(), -1, "Craft it from what you have."));
			}
			int n = 0;
			for (ForgePlan.Line l : all.collectNext) {
				if (ForgeData.COINS.equals(l.id)) continue;
				if (n++ >= MAX_COLLECT) break;
				steps.add(new ForgePlanResult.NextStep(ForgePlanResult.StepKind.COLLECT, l.id, l.missing(), -1,
						l.chainAbove > 0 ? "Forging waits on it." : "The plan needs it."));
			}
			for (ForgePlan.Line l : all.raws) {
				if (ForgeData.COINS.equals(l.id) && l.missing() > 0) {
					steps.add(new ForgePlanResult.NextStep(ForgePlanResult.StepKind.COINS, ForgeData.COINS, l.missing(), -1, "Recipes ask for coins."));
					warnings.add(String.format(Locale.ROOT, "%,d coins are part of the recipes.", l.need));
				}
			}
		}
		return new ForgePlanResult(all, progress, total, done, steps, warnings, (System.nanoTime() - t0) / 1_000_000);
	}

	/** A few sentences on the plan (the assistant, the copy button). */
	public static String describe(ForgeCatalog c, ForgeProfile p, ForgePlanResult r) {
		if (r.empty()) return "No goal yet.";
		StringBuilder b = new StringBuilder();
		b.append(String.format(Locale.ROOT, "%d goal%s, %d%% done", r.goalProgress.size(), r.goalProgress.size() == 1 ? "" : "s", Math.round(r.totalProgress * 100)));
		if (!r.complete) {
			b.append(r.estimateSeconds >= 0 ? ", about " + hours(r.estimateSeconds) + " of forging with " + p.slots + " slot" + (p.slots == 1 ? "" : "s")
					: ", too big to time");
			b.append(".");
			for (ForgePlanResult.NextStep s : r.nextSteps) {
				if (s.kind() == ForgePlanResult.StepKind.COINS) continue;
				ForgeItem it = c.item(s.item());
				b.append(" Next: ").append(switch (s.kind()) {
					case FORGE_NOW -> "forge " + (it == null ? s.item() : it.name());
					case CRAFT_NOW -> "craft " + (it == null ? s.item() : it.name());
					case COLLECT -> String.format(Locale.ROOT, "collect %,d %s", s.amount(), it == null ? s.item() : it.name());
					default -> "done";
				}).append(".");
				break;
			}
		} else b.append(".");
		return b.toString();
	}

	static String hours(long seconds) {
		long h = seconds / 3600;
		return h >= 48 ? h / 24 + " days" : h >= 1 ? h + " hours" : Math.max(1, seconds / 60) + " minutes";
	}
}
