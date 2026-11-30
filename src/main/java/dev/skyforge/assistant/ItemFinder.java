package dev.skyforge.assistant;

import dev.skyforge.forge.ForgeCatalog;
import dev.skyforge.forge.ForgeItem;
import dev.skyforge.forge.ForgeQuery;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the item a sentence is about (no Minecraft, tested): every run of up to six words is tried against names, ids and the
 * players' words ("dr-x655", "divan drill", "mith"); a whole name or a known word beats a part of a name, a longer run beats a shorter
 * one. Small words ("the", "for", "ich", "für") never make an item on their own. Also reads numbers: "3000", "3,000", "3.000", "3k",
 * "1.5m".
 */
public final class ItemFinder {
	private ItemFinder() {
	}

	/** What was found: the item, and where its words stand in the sentence (so the rest can be read). */
	public record Hit(ForgeItem item, int from, int to, int score) {
	}

	private static final Set<String> SMALL = Set.copyOf(java.util.List.of("the", "for", "a", "an", "of", "to", "my", "me", "i", "do", "is", "it", "in", "on", "and", "how",
			"what", "need", "have", "many", "much", "make", "add", "goal", "plan", "how", "long", "does", "take", "used", "uses", "set", "remove", "delete",
			"pause", "want", "need", "now", "still", "ich", "für", "fuer", "ein", "eine", "einen", "was", "wie", "viel", "viele", "habe", "hab", "brauche",
			"mir", "der", "die", "das", "zum", "ziel", "als", "von", "mit", "und", "noch", "lange", "dauert", "will", "möchte", "rezept", "recipe", "x",
			"forge", "slot", "slots", "far", "am", "zeig", "zeige", "meine", "today", "heute", "day", "tag", "status", "done", "fertig", "running",
			"läuft", "missing", "fehlt", "time", "zeit", "ready", "free", "frei", "next", "nächster", "schritt", "step", "tasks", "aufgaben"));

	public static Hit find(ForgeCatalog c, String text) {
		if (c == null || text == null) return null;
		String[] w = words(text);
		Hit best = null;
		for (int len = Math.min(6, w.length); len >= 1; len--) {
			for (int i = 0; i + len <= w.length; i++) {
				if (len == 1 && SMALL.contains(w[i])) continue;
				if (w[i].matches("[\\d.,]+[km]?")) continue; // a number is no item
				StringBuilder sb = new StringBuilder();
				for (int k = i; k < i + len; k++) sb.append(k > i ? " " : "").append(w[k]);
				String phrase = sb.toString();
				String key = ForgeQuery.key(phrase);
				if (key.length() < 2) continue;
				ForgeItem top = null;
				int topScore = 0;
				// "mithril plates": the plural as well as the word as written
				String[] keys = key.endsWith("s") && key.length() > 4 ? new String[] {key, key.substring(0, key.length() - 1)} : new String[] {key};
				for (String k : keys) {
					String alias = c.alias(k);
					if (alias != null && c.item(alias) != null && 1000 > topScore) {
						top = c.item(alias);
						topScore = 1000;
					}
					for (ForgeItem it : c.all()) {
						int s = ForgeQuery.score(c, it, k);
						if (s == 500 && k.length() < 5) continue; // a short part of a long name says too little
						if (s == 300 && len > 1) continue;
						if (s > topScore || s == topScore && top != null && it.name().length() < top.name().length()) {
							top = it;
							topScore = s;
						}
					}
				}
				if (top == null || topScore == 0) continue;
				if (len == 1 && topScore < 900 && key.length() < 4) continue; // "am", "ti" only as a known word or a whole name
				int score = topScore * 10 + key.length();
				if (best == null || score > best.score()) best = new Hit(top, i, i + len, score);
			}
			if (best != null && best.score() >= 9000) return best; // a whole name or a known word: done
		}
		return best;
	}

	/** The words of a sentence, lower case, with "'" kept ("divan's"). */
	public static String[] words(String text) {
		String t = text.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}'.,\\-]+", " ").strip();
		if (t.isEmpty()) return new String[0];
		String[] raw = t.split(" +");
		for (int i = 0; i < raw.length; i++) raw[i] = raw[i].replaceAll("^[.,\\-']+|[.,\\-']+$", "");
		return raw;
	}

	private static final Pattern NUMBER = Pattern.compile("(?<![\\p{L}\\d])(\\d{1,3}(?:[.,]\\d{3})+|\\d+(?:[.,]\\d+)?)\\s*([km])?(?![\\p{L}\\d])",
			Pattern.CASE_INSENSITIVE);

	/** The first number of a sentence, or -1: "3000", "3,000", "3.000", "3k", "1.5m". */
	public static long number(String text) {
		if (text == null) return -1;
		Matcher m = NUMBER.matcher(text.toLowerCase(Locale.ROOT));
		while (m.find()) {
			String n = m.group(1);
			String unit = m.group(2);
			double v;
			if (n.matches("\\d{1,3}(?:[.,]\\d{3})+")) v = Double.parseDouble(n.replace(",", "").replace(".", ""));
			else v = Double.parseDouble(n.replace(',', '.'));
			if ("k".equals(unit)) v *= 1_000;
			else if ("m".equals(unit)) v *= 1_000_000;
			return Math.round(v);
		}
		return -1;
	}
}
