package dev.skyforge.forgeplan;

import java.util.ArrayList;
import java.util.List;

/**
 * Ready goal sets to start with (the home page's "Pick a goal", the planner's "Add" dialog, the assistant): each a name, one line on
 * what it is for, and its goals. The item IDs are checked against the item data by {@code ForgePlannerTest}.
 */
public final class ForgeTemplates {
	private ForgeTemplates() {
	}

	public record Spec(String item, long amount) {
	}

	public record Template(String name, String about, List<Spec> goals) {
		/** The goals, new each time (each with its own ID). */
		public List<ForgeGoal> make() {
			List<ForgeGoal> out = new ArrayList<>();
			for (Spec s : goals) out.add(ForgeGoal.of(s.item(), s.amount()));
			return out;
		}
	}

	private static final List<Template> ALL = List.of(
			new Template("Maxed mining gear", "Divan's Drill, the Divan armour and the Divan Pendant",
					List.of(new Spec("DIVAN_DRILL", 1), new Spec("DIVAN_HELMET", 1), new Spec("DIVAN_CHESTPLATE", 1), new Spec("DIVAN_LEGGINGS", 1),
							new Spec("DIVAN_BOOTS", 1), new Spec("DIVAN_PENDANT", 1))),
			new Template("Divan's Drill", "The best drill, everything it takes", List.of(new Spec("DIVAN_DRILL", 1))),
			new Template("Titanium Drill DR-X655", "The step before Divan's Drill", List.of(new Spec("TITANIUM_DRILL_4", 1))),
			new Template("Gemstone drill line", "Topaz to Jasper drill", List.of(new Spec("GEMSTONE_DRILL_4", 1))),
			new Template("Titanium accessories", "Talisman, Ring, Artifact and Relic", List.of(new Spec("TITANIUM_RELIC", 1))),
			new Template("Refined stock", "Refined materials to have ready", List.of(new Spec("REFINED_MITHRIL", 10), new Spec("REFINED_TITANIUM", 5),
					new Spec("REFINED_DIAMOND", 5))),
			new Template("Mithril Plates", "The part most mining recipes ask for", List.of(new Spec("MITHRIL_PLATE", 5))),
			new Template("Glacite gear", "For the Glacite Tunnels: Tungsten and Umber plates, Glacite Amalgamation",
					List.of(new Spec("TUNGSTEN_PLATE", 3), new Spec("UMBER_PLATE", 3), new Spec("GLACITE_AMALGAMATION", 3))));

	public static List<Template> all() {
		return ALL;
	}

	/** The three to start with (an empty home page). */
	public static List<Template> starters() {
		return ALL.subList(0, 3);
	}
}
