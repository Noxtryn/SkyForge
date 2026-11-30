package dev.skyforge.assistant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyforge.forge.ForgeCatalog;
import dev.skyforge.forge.ForgeDb;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** SkyForge as a tool of SkyGlass AI: one sentence in, the worked-out plan out; changes are only proposed - the player applies them. */
class ToolTalkTest {
	private static ForgeCatalog c;

	@BeforeAll
	static void load() {
		c = ForgeDb.loadNowForTest();
		assertNotNull(c);
	}

	@Test
	void aGoalIsProposedWithItsWholePlan() {
		MemoryWorld w = new MemoryWorld(c);
		w.stock.put("REFINED_MITHRIL", 3L);
		ToolTalk talk = new ToolTalk();
		talk.begin(w);
		ToolTalk.Out out = talk.ask("add 1 Divan's Drill", w);
		assertTrue(out.text().contains("Whole plan for 1x Divan's Drill"), out.text());
		assertTrue(out.text().contains("Raw materials (need | have, also as refined or enchanted forms | still missing):"), out.text());
		assertTrue(out.text().contains("Steps, from the bottom up"), out.text());
		assertTrue(out.text().contains("forge ") && out.text().contains("Forge time: "), out.text());
		assertTrue(out.text().contains("PROPOSED, NOT DONE: ") && out.text().contains("Apply in SkyForge"), out.text());
		assertFalse(out.text().contains("Shall I do this?"), "the question to the player is not for the model");
		assertFalse(out.proposed().isEmpty());
		assertEquals(out.proposed(), talk.pending());
		assertTrue(w.profile().goals.isEmpty(), "nothing changed yet");

		String done = talk.apply(w);
		assertTrue(done.startsWith("Done: "), done);
		assertEquals(1, w.profile().goals.size());
		assertEquals("DIVAN_DRILL", w.profile().goals.get(0).item);
		assertEquals("", talk.pending());
		assertEquals("", talk.apply(w), "nothing waits any more");

		assertTrue(talk.undo(w).startsWith("Undone: "));
		assertTrue(w.profile().goals.isEmpty());
	}

	@Test
	void severalProposalsOfOneQuestionAreOneChange() {
		MemoryWorld w = new MemoryWorld(c);
		ToolTalk talk = new ToolTalk();
		talk.begin(w);
		talk.ask("add 2 Mithril Plate", w);
		ToolTalk.Out second = talk.ask("add 1 Refined Titanium", w);
		assertTrue(second.proposed().contains("Mithril Plate") && second.proposed().contains("Refined Titanium"), second.proposed());
		talk.apply(w);
		assertEquals(2, w.profile().goals.size());
		// a new question drops what was not applied
		talk.ask("add 1 Golden Plate", w);
		assertFalse(talk.pending().isEmpty());
		talk.begin(w);
		assertEquals("", talk.pending());
		assertEquals("", talk.apply(w));
		assertEquals(2, w.profile().goals.size());
	}

	@Test
	void theModelCannotApply() {
		MemoryWorld w = new MemoryWorld(c);
		ToolTalk talk = new ToolTalk();
		talk.begin(w);
		talk.ask("add 1 Mithril Plate", w);
		for (String s : new String[]{"apply", "yes", "ok", "do it", "undo", "cancel"}) {
			ToolTalk.Out out = talk.ask(s, w);
			assertTrue(out.text().contains("Only the player"), s + ": " + out.text());
		}
		assertTrue(w.profile().goals.isEmpty());
		assertFalse(talk.pending().isEmpty(), "still waiting for the player");
	}

	@Test
	void questionsAreAnswered() {
		MemoryWorld w = new MemoryWorld(c);
		ToolTalk talk = new ToolTalk();
		talk.begin(w);
		ToolTalk.Out recipe = talk.ask("recipe of Refined Titanium", w);
		assertTrue(recipe.text().contains("Refined Titanium") && recipe.text().contains("Ingredient | Need | Have"), recipe.text());
		assertTrue(recipe.text().contains("Whole plan for 1x Refined Titanium"), recipe.text());
		assertEquals("", recipe.proposed());
		ToolTalk.Out missing = talk.ask("what is missing", w);
		assertTrue(missing.text().contains("no goal yet"), missing.text());
		ToolTalk.Out odd = talk.ask("sing me a song", w);
		assertTrue(odd.text().contains("did not understand") && odd.text().contains("what is missing"), odd.text());
		assertTrue(talk.ask("", w).text().contains("SkyForge understands"));
		ToolTalk.Out raw = talk.ask("recipe of Mithril", w);
		assertFalse(raw.text().contains("Whole plan"), "a raw material has no plan: " + raw.text());
	}
}
