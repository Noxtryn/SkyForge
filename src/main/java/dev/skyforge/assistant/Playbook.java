package dev.skyforge.assistant;

import dev.skyforge.forgeplan.ForgeTemplates;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Typical flows, answered without the model (no Minecraft, tested): "maxed mining gear", "Divan's Drill as fast as possible", "Glacite
 * gear", "a refined stock" - the matching template's goals as one change (Apply), and after it the plan says what to forge first.
 * Only when the sentence asks for a plan ("plan", "as fast as possible", "set me up", "ich will", "so schnell wie möglich" …), so a
 * question about Divan's Drill stays a question.
 */
public final class Playbook {
	private Playbook() {
	}

	private static final Map<String, String> WORDS = Map.ofEntries(Map.entry("maxed mining gear", "Maxed mining gear"),
			Map.entry("max mining gear", "Maxed mining gear"), Map.entry("maxed mining", "Maxed mining gear"), Map.entry("full divan", "Maxed mining gear"),
			Map.entry("divan set", "Maxed mining gear"), Map.entry("divan's drill", "Divan's Drill"), Map.entry("divans drill", "Divan's Drill"),
			Map.entry("divan drill", "Divan's Drill"), Map.entry("dr-x655", "Titanium Drill DR-X655"), Map.entry("glacite gear", "Glacite gear"),
			Map.entry("refined stock", "Refined stock"), Map.entry("titanium accessories", "Titanium accessories"),
			Map.entry("gemstone drill", "Gemstone drill line"), Map.entry("jasper drill", "Gemstone drill line"));

	private static final List<String> PLAN_WORDS = List.of("as fast as possible", "asap", "fastest", "set me up", "plan for", "plan me", "get me",
			"i want to get", "i want", "help me get", "go for", "so schnell wie möglich", "schnellstmöglich", "am schnellsten", "plane mir", "plan mir",
			"ich will", "ich möchte", "hilf mir", "richte mir", "mach mir einen plan");

	/** The template a sentence asks to plan, or null. */
	public static ForgeTemplates.Template match(String text) {
		String t = " " + text.toLowerCase(Locale.ROOT).replace('’', '\'') + " ";
		boolean plan = false;
		for (String w : PLAN_WORDS) if (t.contains(w)) plan = true;
		if (!plan) return null;
		String best = null;
		int len = 0;
		for (Map.Entry<String, String> e : WORDS.entrySet()) {
			if (t.contains(e.getKey()) && e.getKey().length() > len) {
				best = e.getValue();
				len = e.getKey().length();
			}
		}
		if (best == null) return null;
		for (ForgeTemplates.Template tp : ForgeTemplates.all()) if (tp.name().equals(best)) return tp;
		return null;
	}

	/** The template's goals as one change set. */
	public static Changeset changes(ForgeTemplates.Template tp) {
		List<Changeset.Change> l = new ArrayList<>();
		for (ForgeTemplates.Spec s : tp.goals()) l.add(new Changeset.AddGoal(s.item(), s.amount()));
		return new Changeset(l);
	}
}
