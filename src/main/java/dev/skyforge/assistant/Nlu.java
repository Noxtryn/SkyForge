package dev.skyforge.assistant;

import dev.skyforge.forge.ForgeCatalog;
import java.util.List;
import java.util.Locale;

/**
 * What a sentence asks for (no Minecraft, tested): the intent by the words in it (German and English, each with the ways players say
 * it), the item it is about and a number. The order of the checks matters: changes ("I have 3000 mithril", "add divan's drill") before
 * questions, questions about one item before questions about the plan.
 */
public final class Nlu {
	private Nlu() {
	}

	public enum Intent {
		UNDO, APPLY, CANCEL, HELP, SET_SLOTS, SET_QUICK_FORGE, SET_STOCK, STOCK, ADD_GOAL, REMOVE_GOAL, PAUSE_GOAL, RESUME_GOAL, PROFILE_NEW,
		PROFILE_SWITCH, TASK_DONE, ADD_TASKS, DAY, FORGE_NOW, SLOTS, MISSING, FORGE_TIME, PLAN_STATUS, TASKS, USED_IN, RECIPE, ITEM_INFO, UNKNOWN
	}

	/** What was understood: the intent, the item (or null), a number (-1 none), the rest of the words (a name), the language. */
	public record Parse(Intent intent, ItemFinder.Hit item, long number, String rest, Lang lang) {
		public String itemId() {
			return item == null ? null : item.item().id();
		}
	}

	private static boolean any(String t, List<String> words) {
		for (String w : words) if (has(t, w)) return true;
		return false;
	}

	/** A word or phrase as whole words in the text. */
	private static boolean has(String t, String phrase) {
		int i = t.indexOf(phrase);
		while (i >= 0) {
			boolean start = i == 0 || !Character.isLetterOrDigit(t.charAt(i - 1));
			int e = i + phrase.length();
			boolean end = e >= t.length() || !Character.isLetterOrDigit(t.charAt(e));
			if (start && end) return true;
			i = t.indexOf(phrase, i + 1);
		}
		return false;
	}

	private static boolean only(String t, List<String> words) {
		String s = t.replaceAll("[^\\p{L} ]", "").strip();
		return words.contains(s);
	}

	public static Parse parse(ForgeCatalog c, String text, Lang previous) {
		String t = " " + text.toLowerCase(Locale.ROOT).replace('’', '\'').strip() + " ";
		// German typed without umlauts ("fuer", "rueckgaengig", "loesche") reads like with them; English words keep their "ue" ("resume")
		t = t.replace("fuer", "für").replace("rueck", "rück").replace("gaengig", "gängig").replace("naech", "näch").replace("loesch", "lösch")
				.replace("fuege", "füge").replace("moecht", "möcht").replace("laeuft", "läuft").replace("wofuer", "wofür");
		Lang lang = Lang.of(text, previous);
		long n = ItemFinder.number(text);
		ItemFinder.Hit hit = ItemFinder.find(c, text);
		Intent i = intent(t.strip(), hit != null, n >= 0);
		String rest = rest(text, i);
		return new Parse(i, hit, n, rest, lang);
	}

	private static Intent intent(String t, boolean item, boolean number) {
		if (any(t, List.of("undo", "rückgängig", "rückgaengig", "zurücknehmen", "mach das rückgängig"))) return Intent.UNDO;
		if (only(t, List.of("yes", "y", "apply", "do it", "ok", "okay", "sure", "ja", "mach", "mach das", "mach es", "übernehmen", "passt", "jo", "jep", "yep")))
			return Intent.APPLY;
		if (only(t, List.of("no", "n", "cancel", "nope", "nein", "abbrechen", "lass", "lass es", "nicht"))) return Intent.CANCEL;
		if (only(t, List.of("help", "hilfe", "hi", "hello", "hallo", "hey", "moin", "servus")) || any(t, List.of("what can you do", "was kannst du")))
			return Intent.HELP;
		boolean slotWord = any(t, List.of("slot", "slots", "forge slots"));
		if (slotWord && number && any(t, List.of("i have", "ich habe", "ich hab", "set", "setze", "has", "hat", "habe"))) return Intent.SET_SLOTS;
		if (has(t, "quick forge") && number) return Intent.SET_QUICK_FORGE;
		boolean have = any(t, List.of("i have", "i got", "i've got", "ich habe", "ich hab", "hab jetzt", "habe jetzt", "i now have"));
		if (have && number && item) return Intent.SET_STOCK;
		if (item && any(t, List.of("how many", "how much", "do i have", "wie viel", "wie viele", "wieviel", "wieviele", "hab ich", "habe ich")))
			return Intent.STOCK;
		if (item && any(t, List.of("remove", "delete", "lösche", "lösch", "entferne", "streich", "nicht mehr"))) return Intent.REMOVE_GOAL;
		if (item && any(t, List.of("resume", "unpause", "fortsetzen", "weiter mit", "wieder aktiv"))) return Intent.RESUME_GOAL;
		if (item && any(t, List.of("pause", "pausiere", "pausieren"))) return Intent.PAUSE_GOAL;
		if (any(t, List.of("new plan", "new profile", "neuer plan", "neues profil", "neuen plan"))) return Intent.PROFILE_NEW;
		if (any(t, List.of("switch to", "switch plan", "use the plan", "use plan", "wechsle zu", "wechsel zu", "wechsle auf", "nimm den plan", "plan wechseln")))
			return Intent.PROFILE_SWITCH;
		if (item && any(t, List.of("add", "i want", "i'd like", "i would like", "as a goal", "as goal", "my goal", "plan for", "make me", "füge",
				"hinzu", "ich will", "ich möchte", "ich mochte", "als ziel", "zum ziel", "zu meinen zielen", "setze ziel", "mein ziel", "plane")))
			return Intent.ADD_GOAL;
		if (any(t, List.of("add these as tasks", "add them as tasks", "add as my tasks", "make tasks", "add to my tasks", "put them on my tasks", "save as tasks",
				"als aufgaben", "als meine aufgaben", "leg das als aufgaben an", "lege aufgaben an", "zu meinen aufgaben", "aufgaben anlegen", "in meine aufgaben")))
			return Intent.ADD_TASKS;
		if (any(t, List.of("done with", "finished", "erledigt", "fertig mit", "abhaken", "hake ab", "tick off"))) return Intent.TASK_DONE;
		if (any(t, List.of("plan my day", "my day", "today", "day plan", "plane meinen tag", "meinen tag", "mein tag", "heute", "tagesplan", "für heute")))
			return Intent.DAY;
		if (any(t, List.of("what should i forge", "what to forge", "what do i forge", "forge now", "what goes in", "which slot", "start in the forge",
				"was soll ich forgen", "was soll ich jetzt forgen", "was forgen", "was in die forge", "was kommt in die forge", "welcher slot",
				"was soll in die forge", "was starte ich")))
			return Intent.FORGE_NOW;
		if (!item && any(t, List.of("slots", "forge status", "what is running", "what's running", "whats running", "what's in my forge", "in my forge",
				"was läuft", "meine forge", "in der forge", "forge stand")))
			return Intent.SLOTS;
		if (!item && any(t, List.of("missing", "what do i still need", "what's left", "whats left", "what is left", "still need", "to collect",
				"fehlt", "was brauche ich noch", "noch sammeln", "was muss ich sammeln", "was fehlt noch", "noch brauche")))
			return Intent.MISSING;
		if (item && any(t, List.of("how long does", "how long is", "how long takes", "forge time", "wie lange dauert", "wie lang dauert", "dauer von",
				"wie lange braucht", "forge zeit", "forgezeit")))
			return Intent.FORGE_TIME;
		if (!item && any(t, List.of("how long", "when", "how far", "progress", "status", "eta", "wie lange", "wann", "wie weit", "fortschritt", "stand")))
			return Intent.PLAN_STATUS;
		if (any(t, List.of("what should i do", "what now", "what next", "next step", "tasks", "to do", "todo", "was soll ich tun", "was soll ich machen",
				"was jetzt", "was als nächstes", "nächster schritt", "aufgaben", "was tun")))
			return Intent.TASKS;
		if (item && any(t, List.of("used in", "used for", "what uses", "what is it for", "what's it for", "wofür", "wozu", "verwendet", "benutzt man",
				"braucht man")))
			return Intent.USED_IN;
		if (item && any(t, List.of("need for", "needed for", "recipe", "how to make", "how do i make", "how do i get", "how to get", "craft", "make a",
				"ingredients", "brauche ich für", "brauch ich für", "rezept", "wie mache ich", "wie baue ich", "wie bekomme ich", "was braucht",
				"zutaten", "herstellen")))
			return Intent.RECIPE;
		if (item) return Intent.ITEM_INFO;
		if (!item && any(t, List.of("what do i need", "was brauche ich"))) return Intent.MISSING;
		return Intent.UNKNOWN;
	}

	/** The name in "new plan Gemstone", "switch to Divan" (after the intent's words), or "". */
	private static String rest(String text, Intent i) {
		if (i != Intent.PROFILE_NEW && i != Intent.PROFILE_SWITCH && i != Intent.TASK_DONE) return "";
		String t = text.strip();
		String[] cut = {"new plan", "new profile", "neuer plan", "neues profil", "neuen plan", "switch to plan", "switch to", "use the plan", "use plan",
				"wechsle zu plan", "wechsle zum plan", "wechsle zu", "wechsel zu", "wechsle auf", "nimm den plan", "done with", "fertig mit", "erledigt:",
				"erledigt", "abhaken", "hake ab", "tick off", "finished"};
		String low = t.toLowerCase(Locale.ROOT);
		for (String c : cut) {
			int k = low.indexOf(c);
			if (k >= 0) {
				String r = (t.substring(0, k) + " " + t.substring(k + c.length())).strip();
				r = r.replaceAll("(?i)^(the|a|den|die|das|plan|called|namens|ist|is)\\s+", "").replaceAll("[\"'.!?]", "").strip();
				r = r.replaceAll("(?i)\\b(ist|is|habe ich|ich|i am|i'm)\\b", "").strip();
				return r;
			}
		}
		return "";
	}
}
