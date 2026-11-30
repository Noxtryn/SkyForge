package dev.skyforge.forgeplan;

import dev.skyforge.forge.ForgePlan;
import java.util.List;
import java.util.Map;

/**
 * What the forge planner worked out for a profile (like {@code PlanResult}): the plan of all active goals together, how far each goal
 * is, the times, the next steps in the order they matter, and warnings. Unchangeable.
 */
public final class ForgePlanResult {
	public enum StepKind {
		/** Put it into the forge now: everything it takes is there. */
		FORGE_NOW,
		/** Craft it now (at a crafting table): everything is there. */
		CRAFT_NOW,
		/** Collect a raw material that is missing. */
		COLLECT,
		/** Coins are missing (an Ironman makes them by selling to NPCs). */
		COINS,
		/** Every goal is complete. */
		DONE
	}

	/** One next step: what to do, with which item, how many (runs or items), how long it takes in the forge (-1: no forge). */
	public record NextStep(StepKind kind, String item, long amount, long seconds, String why) {
	}

	/** The plan of all active goals together (null without goals). */
	public final ForgePlan plan;
	public final Map<String, Float> goalProgress;
	public final float totalProgress;
	public final boolean complete;
	/** Seconds with the profile's slots, every material there; -1 when too big to work out. */
	public final long estimateSeconds;
	public final long chainSeconds;
	public final long forgeSeconds;
	public final List<NextStep> nextSteps;
	public final List<String> warnings;
	public final long millis;

	ForgePlanResult(ForgePlan plan, Map<String, Float> goalProgress, float totalProgress, boolean complete, List<NextStep> nextSteps, List<String> warnings,
			long millis) {
		this.plan = plan;
		this.goalProgress = Map.copyOf(goalProgress);
		this.totalProgress = totalProgress;
		this.complete = complete;
		this.estimateSeconds = plan == null ? 0 : plan.estimateSeconds;
		this.chainSeconds = plan == null ? 0 : plan.chainSeconds;
		this.forgeSeconds = plan == null ? 0 : plan.forgeSeconds;
		this.nextSteps = List.copyOf(nextSteps);
		this.warnings = List.copyOf(warnings);
		this.millis = millis;
	}

	public boolean empty() {
		return plan == null;
	}
}
