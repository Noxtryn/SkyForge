package dev.skyforge.forgeplan;

import dev.skyforge.forge.ForgeCatalog;
import dev.skyforge.forge.ForgeItem;
import java.util.UUID;

/**
 * A goal of the forge plan: so many of an item (Divan's Drill × 1, Refined Mithril × 10). Changeable (the plan edits its goals). The
 * order of the goals in their profile is their priority: the first takes from what you have first.
 */
public final class ForgeGoal {
	public final String id;
	public final String item;
	public long amount = 1;
	public boolean paused;
	/** Shown on the HUD (new goals: on); the HUD counts only these. */
	public boolean onHud = true;

	public ForgeGoal(String id, String item, long amount) {
		this.id = id == null ? UUID.randomUUID().toString().substring(0, 8) : id;
		this.item = item;
		this.amount = Math.max(1, amount);
	}

	public static ForgeGoal of(String item, long amount) {
		return new ForgeGoal(null, item, amount);
	}

	/** "Divan's Drill", "10 × Refined Mithril". */
	public String label(ForgeCatalog c) {
		ForgeItem it = c == null ? null : c.item(item);
		String name = it != null ? it.name() : item;
		return amount > 1 ? amount + " × " + name : name;
	}

	public ForgeGoal copy() {
		ForgeGoal g = new ForgeGoal(null, item, amount);
		g.paused = paused;
		g.onHud = onHud;
		return g;
	}
}
