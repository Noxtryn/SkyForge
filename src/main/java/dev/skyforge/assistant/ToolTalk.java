package dev.skyforge.assistant;

import dev.skyforge.forge.ForgeCatalog;
import dev.skyforge.forge.ForgeData;
import dev.skyforge.forge.ForgeItem;
import dev.skyforge.forge.ForgePlan;
import dev.skyforge.forgeplan.ForgeTemplates;
import java.util.ArrayList;
import java.util.List;

/**
 * SkyForge as a tool of SkyGlass AI (30.11.2026, the owner: "SkyForge Auto Planer machen"): Claude says one short sentence, the
 * rules answer it ({@link LocalAssistant}, no model, no network) and the answer goes back as plain text - with the whole plan of
 * an item worked out by SkyForge itself (every raw material with what the player has, every step, the time with the player's slots),
 * so the model never has to compute a recipe tree. Nothing changes here: a goal to add or remove is only proposed, and only
 * {@link #apply} (the player's click in SkyGlass) makes it; the model can neither apply nor undo. Several proposals of one question
 * become one change. No Minecraft, tested.
 */
public final class ToolTalk {
	/** What goes back: the text for the model, and the change that waits for the player ("" when none). */
	public record Out(String text, String proposed) {
	}

	private static final String UNDERSTANDS = "SkyForge understands sentences like: \"add 2 Titanium Drill DR-X655\", \"remove Divan's Drill\", \"what is missing\", "
			+ "\"what should I forge now\", \"plan my day\", \"status\", \"my slots\", \"tasks\", \"recipe of Refined Titanium\", \"how long does Gemstone Mixture take\", "
			+ "\"what is Mithril Plate used in\", \"how many Refined Mithril do I have\". Name the item as it is written in the game.";

	private final LocalAssistant local = new LocalAssistant();
	/** The answers of this question that proposed a change (they become one change). */
	private final List<Reply> proposing = new ArrayList<>();

	/** A new question: what was proposed for the last one and not applied is dropped. */
	public void begin(World w) {
		proposing.clear();
		if (local.pending() != null) local.run(new Nlu.Parse(Nlu.Intent.CANCEL, null, -1, "", Lang.EN), w);
	}

	public Out ask(String sentence, World w) {
		ForgeCatalog c = w.catalog();
		if (c == null) return new Out("SkyForge has not loaded its item data yet. Answer from the wiki this time.", "");
		String t = sentence == null ? "" : sentence.strip();
		if (t.isEmpty()) return new Out(UNDERSTANDS, pending());
		Lang lang = Lang.EN;
		Reply r;
		Nlu.Parse whole = null;
		ForgeTemplates.Template tp = Playbook.match(t);
		if (tp != null) r = local.playbook(tp, lang);
		else {
			List<Nlu.Parse> parts = ModelAssistant.split(c, t, lang);
			if (parts.size() >= 2) {
				for (Nlu.Parse p : parts) if (playersOnly(p.intent())) return new Out(PLAYERS_ONLY, pending());
				List<Reply> rs = new ArrayList<>();
				for (Nlu.Parse p : parts) rs.add(local.run(p, w));
				r = local.combine(rs, lang);
				whole = parts.getFirst();
			} else {
				whole = Nlu.parse(c, t, lang);
				if (playersOnly(whole.intent())) return new Out(PLAYERS_ONLY, pending());
				if (whole.intent() == Nlu.Intent.UNKNOWN) return new Out("SkyForge did not understand \"" + t + "\". " + UNDERSTANDS, pending());
				r = local.run(whole, w);
			}
		}
		if (r.pending() != null) { // several proposals of one question are one change (one button)
			proposing.add(r);
			if (proposing.size() > 1) local.combine(proposing, lang);
		}
		StringBuilder b = new StringBuilder();
		for (Reply.Block x : r.blocks()) {
			switch (x) {
				case Reply.Text tx -> {
					boolean ofProposal = r.pending() != null && (tx.text().startsWith("• ") || tx.text().equals(lang.t("Shall I do this?", "Soll ich das machen?")));
					if (!ofProposal) b.append(tx.text().strip()).append('\n');
				}
				case Reply.Table tb -> {
					b.append(String.join(" | ", tb.header())).append('\n');
					for (List<String> row : tb.rows()) b.append(String.join(" | ", row)).append('\n');
				}
				case Reply.Progress p -> b.append(p.label()).append('\n');
				case Reply.Items i -> {
				}
				case Reply.Actions a -> {
				}
			}
		}
		// the whole tree of the item that was asked about, worked out here - the model only has to tell it
		if (whole != null && whole.item() != null && planned(whole.intent())) {
			ForgeItem it = whole.item().item();
			if (!it.raw()) b.append('\n').append(plan(it, Math.max(1, whole.number() > 0 && whole.intent() != Nlu.Intent.FORGE_TIME ? Math.min(whole.number(), 10_000) : 1), w));
		}
		String proposed = pending();
		if (!proposed.isEmpty())
			b.append("\nPROPOSED, NOT DONE: ").append(proposed).append(". Only the player can apply it, with the button \"Apply in SkyForge\" under your answer - say so, never say it is done.");
		return new Out(b.toString().strip(), proposed);
	}

	private static final String PLAYERS_ONLY = "Only the player can apply, cancel or undo a change - with the button under your answer. Tell them that.";

	private static boolean playersOnly(Nlu.Intent i) {
		return i == Nlu.Intent.APPLY || i == Nlu.Intent.CANCEL || i == Nlu.Intent.UNDO;
	}

	private static boolean planned(Nlu.Intent i) {
		return i == Nlu.Intent.ADD_GOAL || i == Nlu.Intent.RECIPE || i == Nlu.Intent.ITEM_INFO || i == Nlu.Intent.FORGE_TIME;
	}

	/** The change that waits for the player, in words ("" when none). */
	public String pending() {
		Changeset cs = local.pending();
		return cs == null ? "" : String.join("; ", cs.describe(Lang.EN));
	}

	/** The player's click: the waiting change is made. Returns what was done ("" when nothing waited). */
	public String apply(World w) {
		if (local.pending() == null) return "";
		proposing.clear();
		return first(local.run(new Nlu.Parse(Nlu.Intent.APPLY, null, -1, "", Lang.EN), w));
	}

	/** The player's click on "Undo": the last applied change is taken back. */
	public String undo(World w) {
		return first(local.run(new Nlu.Parse(Nlu.Intent.UNDO, null, -1, "", Lang.EN), w));
	}

	private static String first(Reply r) {
		for (Reply.Block x : r.blocks()) if (x instanceof Reply.Text t && !t.text().isBlank()) return t.text().strip();
		return "";
	}

	/**
	 * Everything {@code n} of an item take, from what the player has now: the raw materials (need, have, missing), the steps from the
	 * bottom up with their forge times, and how long it all takes with the player's slots and Quick Forge.
	 */
	static String plan(ForgeItem it, long n, World w) {
		ForgePlan p = ForgePlan.of(it.id(), n, w.stock(), w.profile().keptWhole, w.profile().slots, w.profile().quickForge);
		StringBuilder b = new StringBuilder();
		b.append("Whole plan for ").append(LocalAssistant.amount(n)).append("x ").append(it.name()).append(", worked out by SkyForge from what the player has now:\n");
		if (p.complete) b.append("Everything for it is there already.\n");
		b.append("Raw materials (need | have, also as refined or enchanted forms | still missing):\n");
		int shown = 0;
		for (ForgePlan.Line line : p.raws) {
			if (shown++ >= 40) {
				b.append("- … and ").append(p.raws.size() - 40).append(" more\n");
				break;
			}
			b.append("- ").append(ForgeData.name(line.id)).append(": ").append(LocalAssistant.amount(line.fullNeed())).append(" | ").append(LocalAssistant.amount(line.covered()))
					.append(" | ").append(LocalAssistant.amount(line.missing())).append('\n');
		}
		if (!p.order.isEmpty()) {
			b.append("Steps, from the bottom up (").append(p.forgeJobs).append(" forge jobs, ").append(p.craftJobs).append(" crafts):\n");
			int k = 0;
			for (ForgePlan.Step s : p.order) {
				if (k++ >= 40) {
					b.append("… and ").append(p.order.size() - 40).append(" more steps\n");
					break;
				}
				b.append(k).append(". ").append(s.forge() ? "forge " : "craft ").append(LocalAssistant.amount(s.crafts())).append("x ").append(ForgeData.name(s.id()));
				if (s.forge() && s.seconds() > 0) b.append(" (").append(LocalAssistant.duration(s.seconds())).append(" each)");
				if (s.possible() > 0) b.append(" - ").append(s.possible() >= s.crafts() ? "can start now" : LocalAssistant.amount(s.possible()) + " can start now");
				b.append('\n');
			}
		}
		if (p.forgeSeconds > 0) {
			b.append("Forge time: ").append(LocalAssistant.duration(p.forgeSeconds)).append(" in total");
			if (p.estimateSeconds >= 0) b.append(", about ").append(LocalAssistant.duration(p.estimateSeconds)).append(" with the player's ").append(p.slots).append(" slots");
			if (p.chainSeconds > 0) b.append(" (the longest chain alone: ").append(LocalAssistant.duration(p.chainSeconds)).append(")");
			if (p.quickForge > 0) b.append(", Quick Forge ").append(p.quickForge).append(" % counted in");
			b.append(".\n");
		}
		return b.toString();
	}
}
