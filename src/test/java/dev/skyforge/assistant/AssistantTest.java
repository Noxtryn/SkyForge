package dev.skyforge.assistant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyforge.forge.ForgeCatalog;
import dev.skyforge.forge.ForgeDb;
import dev.skyforge.forgeplan.ForgeGoal;
import dev.skyforge.slots.ForgeText;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The assistant without a model: what 100+ sentences in German and English are understood as, and the answers and changes. */
class AssistantTest {
	private static ForgeCatalog c;

	@BeforeAll
	static void load() {
		c = ForgeDb.loadNowForTest();
		assertNotNull(c);
	}

	private record Case(String text, Nlu.Intent intent, String item) {
	}

	private static Case k(String text, Nlu.Intent i, String item) {
		return new Case(text, i, item);
	}

	private static Case k(String text, Nlu.Intent i) {
		return new Case(text, i, null);
	}

	private static final List<Case> CASES = List.of(
			// recipes
			k("what do I need for divan's drill", Nlu.Intent.RECIPE, "DIVAN_DRILL"),
			k("was brauche ich für Divan's Drill", Nlu.Intent.RECIPE, "DIVAN_DRILL"),
			k("was brauche ich fuer den divan drill", Nlu.Intent.RECIPE, "DIVAN_DRILL"),
			k("recipe refined mithril", Nlu.Intent.RECIPE, "REFINED_MITHRIL"),
			k("Rezept Refined Titanium", Nlu.Intent.RECIPE, "REFINED_TITANIUM"),
			k("how do I make a mithril plate", Nlu.Intent.RECIPE, "MITHRIL_PLATE"),
			k("wie mache ich eine Mithril Plate", Nlu.Intent.RECIPE, "MITHRIL_PLATE"),
			k("ingredients for dr-x655", Nlu.Intent.RECIPE, "TITANIUM_DRILL_4"),
			k("what does the gemstone chamber need", Nlu.Intent.ITEM_INFO, "GEMSTONE_CHAMBER"),
			k("wie bekomme ich eine Golden Plate", Nlu.Intent.RECIPE, "GOLDEN_PLATE"),
			k("zutaten refined diamond", Nlu.Intent.RECIPE, "REFINED_DIAMOND"),
			k("how to make refined ti", Nlu.Intent.RECIPE, "REFINED_TITANIUM"),
			// item info
			k("refined mithril", Nlu.Intent.ITEM_INFO, "REFINED_MITHRIL"),
			k("Mithril Plate", Nlu.Intent.ITEM_INFO, "MITHRIL_PLATE"),
			k("tell me about the titanium drill", Nlu.Intent.ITEM_INFO, "TITANIUM_DRILL_4"),
			k("dr-x655", Nlu.Intent.ITEM_INFO, "TITANIUM_DRILL_4"),
			k("divan drill?", Nlu.Intent.ITEM_INFO, "DIVAN_DRILL"),
			k("was ist ein Golden Plate", Nlu.Intent.ITEM_INFO, "GOLDEN_PLATE"),
			// used in
			k("what uses refined mithril", Nlu.Intent.USED_IN, "REFINED_MITHRIL"),
			k("wofür brauche ich Refined Diamond", Nlu.Intent.USED_IN, "REFINED_DIAMOND"),
			k("what is mithril plate used for", Nlu.Intent.USED_IN, "MITHRIL_PLATE"),
			k("wozu ist Enchanted Mithril", Nlu.Intent.USED_IN, "ENCHANTED_MITHRIL"),
			k("where is refined titanium used in", Nlu.Intent.USED_IN, "REFINED_TITANIUM"),
			// forge time
			k("how long does refined mithril take", Nlu.Intent.FORGE_TIME, "REFINED_MITHRIL"),
			k("wie lange dauert Refined Titanium", Nlu.Intent.FORGE_TIME, "REFINED_TITANIUM"),
			k("forge time of mithril plate", Nlu.Intent.FORGE_TIME, "MITHRIL_PLATE"),
			k("wie lange braucht ein Golden Plate", Nlu.Intent.FORGE_TIME, "GOLDEN_PLATE"),
			k("how long is the divan drill", Nlu.Intent.FORGE_TIME, "DIVAN_DRILL"),
			// plan status
			k("how long still", Nlu.Intent.PLAN_STATUS),
			k("wie lange noch", Nlu.Intent.PLAN_STATUS),
			k("when is it done", Nlu.Intent.PLAN_STATUS),
			k("wann bin ich fertig", Nlu.Intent.PLAN_STATUS),
			k("how far am I", Nlu.Intent.PLAN_STATUS),
			k("wie weit bin ich", Nlu.Intent.PLAN_STATUS),
			k("status", Nlu.Intent.PLAN_STATUS),
			k("progress?", Nlu.Intent.PLAN_STATUS),
			k("eta", Nlu.Intent.PLAN_STATUS),
			k("fortschritt", Nlu.Intent.PLAN_STATUS),
			// forge now
			k("what should I forge now", Nlu.Intent.FORGE_NOW),
			k("was soll ich jetzt forgen", Nlu.Intent.FORGE_NOW),
			k("what to forge", Nlu.Intent.FORGE_NOW),
			k("was kommt in die forge", Nlu.Intent.FORGE_NOW),
			k("which slot", Nlu.Intent.FORGE_NOW),
			k("was soll in die Forge", Nlu.Intent.FORGE_NOW),
			k("what goes in the forge now?", Nlu.Intent.FORGE_NOW),
			k("was forgen", Nlu.Intent.FORGE_NOW),
			// slots
			k("what is running", Nlu.Intent.SLOTS),
			k("was läuft gerade", Nlu.Intent.SLOTS),
			k("was laeuft", Nlu.Intent.SLOTS),
			k("my forge slots", Nlu.Intent.SLOTS),
			k("zeig meine forge", Nlu.Intent.SLOTS),
			k("what's in my forge", Nlu.Intent.SLOTS),
			// missing
			k("what's missing", Nlu.Intent.MISSING),
			k("was fehlt", Nlu.Intent.MISSING),
			k("was fehlt noch", Nlu.Intent.MISSING),
			k("what do I still need", Nlu.Intent.MISSING),
			k("was brauche ich noch", Nlu.Intent.MISSING),
			k("what do I need", Nlu.Intent.MISSING),
			k("was muss ich sammeln", Nlu.Intent.MISSING),
			k("what's left to collect", Nlu.Intent.MISSING),
			// day
			k("plan my day", Nlu.Intent.DAY),
			k("plane meinen Tag", Nlu.Intent.DAY),
			k("what about today", Nlu.Intent.DAY),
			k("was mache ich heute", Nlu.Intent.DAY),
			k("tagesplan", Nlu.Intent.DAY),
			k("my day please", Nlu.Intent.DAY),
			// tasks
			k("what should I do", Nlu.Intent.TASKS),
			k("was soll ich tun", Nlu.Intent.TASKS),
			k("next step", Nlu.Intent.TASKS),
			k("nächster schritt", Nlu.Intent.TASKS),
			k("naechster schritt", Nlu.Intent.TASKS),
			k("aufgaben", Nlu.Intent.TASKS),
			k("what now", Nlu.Intent.TASKS),
			k("was jetzt", Nlu.Intent.TASKS),
			// stock
			k("how many mithril do I have", Nlu.Intent.STOCK, "MITHRIL_ORE"),
			k("wie viel Mithril habe ich", Nlu.Intent.STOCK, "MITHRIL_ORE"),
			k("wieviel titanium hab ich", Nlu.Intent.STOCK, "TITANIUM_ORE"),
			k("how much enchanted mithril", Nlu.Intent.STOCK, "ENCHANTED_MITHRIL"),
			k("do I have refined diamond", Nlu.Intent.STOCK, "REFINED_DIAMOND"),
			// set stock
			k("I have 3000 mithril", Nlu.Intent.SET_STOCK, "MITHRIL_ORE"),
			k("ich habe 3000 Mithril", Nlu.Intent.SET_STOCK, "MITHRIL_ORE"),
			k("ich hab 3.000 mithril", Nlu.Intent.SET_STOCK, "MITHRIL_ORE"),
			k("I have 3k mithril", Nlu.Intent.SET_STOCK, "MITHRIL_ORE"),
			k("i got 160 enchanted mithril", Nlu.Intent.SET_STOCK, "ENCHANTED_MITHRIL"),
			k("ich habe jetzt 12 Refined Titanium", Nlu.Intent.SET_STOCK, "REFINED_TITANIUM"),
			// add goal
			k("add divan's drill", Nlu.Intent.ADD_GOAL, "DIVAN_DRILL"),
			k("füge Divan's Drill hinzu", Nlu.Intent.ADD_GOAL, "DIVAN_DRILL"),
			k("fuege mithril plate hinzu", Nlu.Intent.ADD_GOAL, "MITHRIL_PLATE"),
			k("I want 5 mithril plates", Nlu.Intent.ADD_GOAL, "MITHRIL_PLATE"),
			k("ich will 2 refined titanium", Nlu.Intent.ADD_GOAL, "REFINED_TITANIUM"),
			k("ich möchte einen Titanium Drill DR-X655", Nlu.Intent.ADD_GOAL, "TITANIUM_DRILL_4"),
			k("refined diamond als ziel", Nlu.Intent.ADD_GOAL, "REFINED_DIAMOND"),
			k("make golden plate my goal", Nlu.Intent.ADD_GOAL, "GOLDEN_PLATE"),
			k("plane eine Gemstone Chamber", Nlu.Intent.ADD_GOAL, "GEMSTONE_CHAMBER"),
			// remove / pause / resume
			k("remove divan's drill", Nlu.Intent.REMOVE_GOAL, "DIVAN_DRILL"),
			k("lösche mithril plate", Nlu.Intent.REMOVE_GOAL, "MITHRIL_PLATE"),
			k("loesche Refined Titanium", Nlu.Intent.REMOVE_GOAL, "REFINED_TITANIUM"),
			k("pause mithril plate", Nlu.Intent.PAUSE_GOAL, "MITHRIL_PLATE"),
			k("pausiere Divan's Drill", Nlu.Intent.PAUSE_GOAL, "DIVAN_DRILL"),
			k("resume mithril plate", Nlu.Intent.RESUME_GOAL, "MITHRIL_PLATE"),
			k("weiter mit Divan's Drill", Nlu.Intent.RESUME_GOAL, "DIVAN_DRILL"),
			// forge settings
			k("I have 4 slots", Nlu.Intent.SET_SLOTS),
			k("ich habe 5 forge slots", Nlu.Intent.SET_SLOTS),
			k("my forge has 3 slots", Nlu.Intent.SET_SLOTS),
			k("quick forge 20%", Nlu.Intent.SET_QUICK_FORGE),
			k("setze quick forge auf 15", Nlu.Intent.SET_QUICK_FORGE),
			// profiles
			k("new plan Divan", Nlu.Intent.PROFILE_NEW),
			k("neuer Plan Gemstones", Nlu.Intent.PROFILE_NEW),
			k("switch to Forge goals", Nlu.Intent.PROFILE_SWITCH),
			k("wechsle zu Forge goals", Nlu.Intent.PROFILE_SWITCH),
			// own tasks
			k("done with daily commissions", Nlu.Intent.TASK_DONE),
			k("erledigt: Daily commissions", Nlu.Intent.TASK_DONE),
			// own tasks from the suggestions (phase 16)
			k("add these as tasks", Nlu.Intent.ADD_TASKS), k("als Aufgaben anlegen", Nlu.Intent.ADD_TASKS), k("leg das als Aufgaben an", Nlu.Intent.ADD_TASKS),
			k("put them on my tasks", Nlu.Intent.ADD_TASKS),
			// apply / cancel / undo / help
			k("yes", Nlu.Intent.APPLY), k("ja", Nlu.Intent.APPLY), k("ok", Nlu.Intent.APPLY), k("mach das", Nlu.Intent.APPLY), k("apply", Nlu.Intent.APPLY),
			k("no", Nlu.Intent.CANCEL), k("nein", Nlu.Intent.CANCEL), k("abbrechen", Nlu.Intent.CANCEL), k("cancel", Nlu.Intent.CANCEL),
			k("undo", Nlu.Intent.UNDO), k("rückgängig", Nlu.Intent.UNDO), k("rueckgaengig", Nlu.Intent.UNDO), k("mach das rückgängig", Nlu.Intent.UNDO),
			k("hi", Nlu.Intent.HELP), k("hallo", Nlu.Intent.HELP), k("help", Nlu.Intent.HELP), k("was kannst du", Nlu.Intent.HELP),
			k("what can you do?", Nlu.Intent.HELP),
			// nothing to understand
			k("blablabla", Nlu.Intent.UNKNOWN), k("asdf qwer", Nlu.Intent.UNKNOWN));

	@Test
	void understandsAHundredSentences() {
		assertTrue(CASES.size() >= 100, "cases: " + CASES.size());
		List<String> wrong = new ArrayList<>();
		for (Case k : CASES) {
			Nlu.Parse p = Nlu.parse(c, k.text(), Lang.EN);
			String got = p.intent() + (p.itemId() == null ? "" : " " + p.itemId());
			String want = k.intent() + (k.item() == null ? "" : " " + k.item());
			if (k.item() == null ? p.intent() != k.intent() : !got.equals(want)) wrong.add("\"" + k.text() + "\": " + got + ", wanted " + want);
		}
		assertTrue(wrong.isEmpty(), wrong.size() + " wrong:\n" + String.join("\n", wrong));
	}

	@Test
	void languageAndNumbers() {
		assertEquals(Lang.DE, Lang.of("was soll ich jetzt forgen", Lang.EN));
		assertEquals(Lang.EN, Lang.of("what should I forge now", Lang.DE));
		assertEquals(Lang.DE, Lang.of("Mithril Plate", Lang.DE), "unclear: keeps the language");
		assertEquals(3000, ItemFinder.number("I have 3000 mithril"));
		assertEquals(3000, ItemFinder.number("ich hab 3.000 mithril"));
		assertEquals(3000, ItemFinder.number("3,000"));
		assertEquals(3000, ItemFinder.number("3k mithril"));
		assertEquals(1_500_000, ItemFinder.number("1.5m coins"));
		assertEquals(-1, ItemFinder.number("dr-x655"), "an item name is no number");
	}

	@Test
	void changesNeedApplyAndCanBeUndone() {
		MemoryWorld w = new MemoryWorld(c);
		LocalAssistant a = new LocalAssistant(ZoneOffset.UTC);
		Reply r = a.respond("add 2 refined mithril", w);
		assertEquals(Nlu.Intent.ADD_GOAL, r.intent());
		assertNotNull(r.pending());
		assertTrue(w.profile().goals.isEmpty(), "nothing before Apply");
		assertTrue(r.text().contains("2 × Refined Mithril"), r.text());
		r = a.respond("yes", w);
		assertEquals(1, w.profile().goals.size());
		assertEquals(2, w.profile().goals.get(0).amount);
		assertTrue(r.text().startsWith("Done: Add goal: 2 × Refined Mithril."), r.text());
		a.respond("undo", w);
		assertTrue(w.profile().goals.isEmpty(), "undone");
		assertTrue(a.respond("undo", w).text().contains("nothing to undo"));
	}

	@Test
	void cancelDropsTheChange() {
		MemoryWorld w = new MemoryWorld(c);
		LocalAssistant a = new LocalAssistant(ZoneOffset.UTC);
		a.respond("ich habe 3000 Mithril", w);
		Reply r = a.respond("nein", w);
		assertEquals("Okay, nichts geändert.", r.text());
		assertTrue(w.stock().isEmpty());
		assertNull(a.pending());
	}

	@Test
	void stockSlotsAndRemoveWithUndo() {
		MemoryWorld w = new MemoryWorld(c);
		LocalAssistant a = new LocalAssistant(ZoneOffset.UTC);
		a.respond("I have 3k mithril", w);
		a.respond("ok", w);
		assertEquals(3000L, w.stock().get("MITHRIL_ORE"));
		a.respond("I have 4 slots", w);
		a.respond("apply", w);
		assertEquals(4, w.profile().slots);
		assertFalse(w.profile().fromGame, "set by hand");
		w.profile().goals.add(ForgeGoal.of("MITHRIL_PLATE", 1));
		w.profile().goals.add(ForgeGoal.of("REFINED_DIAMOND", 1));
		a.respond("remove mithril plate", w);
		a.respond("ja", w);
		assertEquals(List.of("REFINED_DIAMOND"), w.profile().goals.stream().map(g -> g.item).toList());
		a.respond("rückgängig", w);
		assertEquals(List.of("MITHRIL_PLATE", "REFINED_DIAMOND"), w.profile().goals.stream().map(g -> g.item).toList(), "back in its place");
	}

	@Test
	void answersFromThePlanAndTheForge() {
		MemoryWorld w = new MemoryWorld(c);
		LocalAssistant a = new LocalAssistant(ZoneOffset.UTC);
		assertTrue(a.respond("what should I forge now", w).text().contains("no goal yet"));
		w.profile().goals.add(ForgeGoal.of("REFINED_MITHRIL", 2));
		w.stock().put("ENCHANTED_MITHRIL", 320L);
		Reply now = a.respond("what should I forge now", w);
		assertTrue(now.text().contains("Slot 1: start Refined Mithril (6h)."), now.text());
		assertTrue(now.text().contains("Slot 2: start Refined Mithril (6h)."), now.text());
		Reply st = a.respond("wie lange noch", w);
		assertTrue(st.text().contains("Mit deinem Bestand ist alles fertig: um 19:46."), st.text());
		Reply day = a.respond("plan my day", w);
		assertTrue(day.text().contains("Slot 1: Refined Mithril ready"), day.text());
		w.stock().clear();
		Reply miss = a.respond("was fehlt", w);
		assertTrue(miss.text().contains("Mithril | 51,200"), miss.text());
		Reply time = a.respond("how long does refined mithril take", w);
		assertTrue(time.text().startsWith("Refined Mithril takes 6h in the forge."), time.text());
		Reply rec = a.respond("recipe refined mithril", w);
		assertTrue(rec.text().contains("Enchanted Mithril | 160 | 0"), rec.text());
		assertTrue(rec.text().contains("25,600 Mithril"), rec.text());
	}

	@Test
	void slotsAndOwnTasks() {
		MemoryWorld w = new MemoryWorld(c);
		LocalAssistant a = new LocalAssistant(ZoneOffset.UTC);
		assertTrue(a.respond("what is running", w).text().contains("not seen your forge"));
		w.slots.read(List.of(new ForgeText.SlotLine(1, ForgeText.State.RUNNING, "Refined Mithril", 3 * 3600), new ForgeText.SlotLine(2, ForgeText.State.EMPTY, "", -1)),
				n -> "REFINED_MITHRIL", w.now);
		Reply s = a.respond("what is running", w);
		assertTrue(s.text().contains("1 | Refined Mithril | 3h"), s.text());
		assertTrue(s.text().contains("2 | - | free"), s.text());
		w.todos.add("Daily commissions");
		a.respond("done with daily commissions", w);
		a.respond("yes", w);
		assertTrue(w.todos.all().get(0).done);
	}

	@Test
	void suggestionsBecomeOwnTasksWithApply() {
		MemoryWorld w = new MemoryWorld(c);
		LocalAssistant a = new LocalAssistant(ZoneOffset.UTC);
		w.profile().goals.add(ForgeGoal.of("REFINED_MITHRIL", 2));
		w.stock().put("MITHRIL_ORE", 25_600L);
		Reply tasks = a.respond("what should I do", w);
		assertTrue(tasks.text().contains("[Add as my tasks]"), tasks.text());
		Reply r = a.respond("add these as tasks", w);
		assertNotNull(r.pending());
		assertTrue(w.todos.all().isEmpty(), "nothing before Apply");
		a.respond("yes", w);
		assertEquals("Slot 1 is free - start Refined Mithril", w.todos.all().get(0).text, "the most useful first");
		assertTrue(w.todos.all().stream().anyMatch(t -> t.text.equals("Craft 160 × Enchanted Mithril")));
		assertTrue(w.todos.all().size() >= 2);
		assertTrue(a.respond("add these as tasks", w).text().contains("Nothing new"), "the same tasks are not added twice");
		a.respond("undo", w);
		assertTrue(w.todos.all().isEmpty(), "undone together");
	}
}
