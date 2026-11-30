package dev.skyforge.assistant;

import java.util.Locale;
import java.util.Set;

/**
 * The language of a sentence: German or English, by the words in it (no Minecraft, tested). A sentence without a clear sign keeps
 * the language of the talk so far. Every answer is written in both ({@link #t}).
 */
public enum Lang {
	EN, DE;

	private static final Set<String> DE_WORDS = Set.of("ich", "was", "wie", "wo", "brauche", "brauch", "habe", "hab", "soll", "jetzt", "noch", "lange",
			"fehlt", "plane", "meinen", "mein", "meine", "der", "die", "das", "und", "ist", "zum", "für", "fuer", "viel", "viele", "wieviel", "wann",
			"fertig", "lösche", "loesche", "füge", "fuege", "hinzu", "ziel", "pausiere", "wechsle", "wechsel", "neuer", "neues", "erledigt",
			"rückgängig", "rueckgaengig", "heute", "tag", "hallo", "nein", "ja", "mach", "aufgaben", "dauert", "wofür", "wozu", "gib", "zeig",
			"zeige", "kann", "kannst", "bitte", "läuft", "laeuft", "sammeln", "ein", "eine", "einen", "mir", "dauer", "rezept", "setze", "auf",
			"von", "mit", "nicht", "abbrechen", "möchte", "moechte", "will", "weit", "schritt", "nächster", "naechster", "entferne", "hilfe");
	private static final Set<String> EN_WORDS = Set.of("i", "what", "how", "where", "need", "have", "should", "now", "still", "long", "missing",
			"plan", "my", "the", "and", "is", "for", "many", "much", "when", "done", "remove", "delete", "add", "goal", "pause", "switch", "new",
			"undo", "today", "day", "hello", "hi", "no", "yes", "do", "tasks", "take", "takes", "used", "show", "can", "you", "please", "running",
			"collect", "a", "an", "me", "recipe", "set", "to", "with", "not", "cancel", "want", "far", "step", "next", "help", "make");

	/** The language of {@code text}, {@code previous} when it is not clear. */
	public static Lang of(String text, Lang previous) {
		int de = 0, en = 0;
		for (String w : text.toLowerCase(Locale.ROOT).split("[^\\p{L}']+")) {
			if (w.isEmpty()) continue;
			if (DE_WORDS.contains(w)) de++;
			if (EN_WORDS.contains(w)) en++;
		}
		if (text.matches("(?s).*[äöüß].*")) de += 2;
		if (de > en) return DE;
		if (en > de) return EN;
		return previous == null ? EN : previous;
	}

	/** The sentence in this language, filled in like {@link String#format}. */
	public String t(String en, String de, Object... args) {
		String s = this == DE ? de : en;
		return args.length == 0 ? s : String.format(Locale.ROOT, s, args);
	}
}
