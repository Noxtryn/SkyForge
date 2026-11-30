package dev.skyforge.forgeplan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyforge.forge.ForgeCatalog;
import dev.skyforge.forge.ForgeDb;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The forge planner with real goals: templates, progress, next steps, kept parts, slots, the done steps, the profile's JSON. */
class ForgePlannerTest {
	private static ForgeCatalog c;

	@BeforeAll
	static void load() {
		c = ForgeDb.loadNowForTest();
		assertNotNull(c);
	}

	private static ForgeProfile profile(ForgeGoal... goals) {
		ForgeProfile p = new ForgeProfile("Test");
		p.goals.addAll(List.of(goals));
		return p;
	}

	@Test
	void everyTemplateNamesRealForgeItems() {
		for (ForgeTemplates.Template t : ForgeTemplates.all()) {
			for (ForgeTemplates.Spec s : t.goals()) {
				assertNotNull(c.item(s.item()), t.name() + ": unknown item " + s.item());
				assertFalse(c.item(s.item()).raw(), t.name() + ": " + s.item() + " has no recipe");
			}
			ForgePlanResult r = ForgePlanner.compute(c, profile(t.make().toArray(new ForgeGoal[0])), Map.of());
			assertFalse(r.empty(), t.name());
			assertTrue(r.warnings.stream().noneMatch(w -> w.contains("left out")), t.name() + ": " + r.warnings);
		}
	}

	@Test
	void fromNothingTheFirstStepsAreCollecting() {
		ForgePlanResult r = ForgePlanner.compute(c, profile(ForgeGoal.of("REFINED_MITHRIL", 2)), Map.of());
		assertEquals(0f, r.totalProgress, 0.0001f);
		assertFalse(r.complete);
		assertTrue(r.nextSteps.stream().allMatch(s -> s.kind() == ForgePlanResult.StepKind.COLLECT), r.nextSteps.toString());
		assertEquals("MITHRIL_ORE", r.nextSteps.get(0).item());
		assertEquals(2L * 160 * 160, r.nextSteps.get(0).amount());
	}

	@Test
	void withTheMaterialsItGoesIntoTheForge() {
		ForgePlanResult r = ForgePlanner.compute(c, profile(ForgeGoal.of("REFINED_MITHRIL", 2)), Map.of("ENCHANTED_MITHRIL", 320L));
		ForgePlanResult.NextStep first = r.nextSteps.get(0);
		assertEquals(ForgePlanResult.StepKind.FORGE_NOW, first.kind());
		assertEquals("REFINED_MITHRIL", first.item());
		assertEquals(2, first.amount());
		assertEquals(21_600, first.seconds());
		assertEquals(21_600, r.estimateSeconds, "two slots by default: both at once");
	}

	@Test
	void craftingComesBeforeCollecting() {
		ForgePlanResult r = ForgePlanner.compute(c, profile(ForgeGoal.of("REFINED_MITHRIL", 1)), Map.of("MITHRIL_ORE", 160L * 160));
		assertEquals(ForgePlanResult.StepKind.CRAFT_NOW, r.nextSteps.get(0).kind(), r.nextSteps.toString());
		assertEquals("ENCHANTED_MITHRIL", r.nextSteps.get(0).item());
	}

	@Test
	void doneAndCoins() {
		ForgePlanResult done = ForgePlanner.compute(c, profile(ForgeGoal.of("REFINED_MITHRIL", 1)), Map.of("REFINED_MITHRIL", 1L));
		assertTrue(done.complete);
		assertEquals(ForgePlanResult.StepKind.DONE, done.nextSteps.get(0).kind());
		assertEquals(1f, done.totalProgress, 0.0001f);
		ForgePlanResult drill = ForgePlanner.compute(c, profile(ForgeGoal.of("DIVAN_DRILL", 1)), Map.of());
		assertTrue(drill.nextSteps.stream().anyMatch(s -> s.kind() == ForgePlanResult.StepKind.COINS && s.amount() >= 50_000_000L));
	}

	@Test
	void pausedAndUnknownGoals() {
		ForgeGoal paused = ForgeGoal.of("DIVAN_DRILL", 1);
		paused.paused = true;
		ForgePlanResult r = ForgePlanner.compute(c, profile(paused, ForgeGoal.of("NOT_AN_ITEM", 1)), Map.of());
		assertTrue(r.empty(), "only a paused goal and an unknown one: no plan");
		assertTrue(r.warnings.stream().anyMatch(w -> w.contains("NOT_AN_ITEM")));
	}

	@Test
	void keptWholeAndSlots() {
		ForgeProfile p = profile(ForgeGoal.of("MITHRIL_PLATE", 1));
		ForgePlanResult broken = ForgePlanner.compute(c, p, Map.of());
		p.keptWhole.add("REFINED_TITANIUM");
		ForgePlanResult kept = ForgePlanner.compute(c, p, Map.of());
		assertTrue(kept.forgeSeconds < broken.forgeSeconds, "Refined Titanium kept whole: its forging is not counted");
		assertTrue(kept.plan.raws.stream().anyMatch(l -> l.id.equals("REFINED_TITANIUM")), "it is a material then");
		p.keptWhole.clear();
		p.slots = 1;
		long one = ForgePlanner.compute(c, p, Map.of()).estimateSeconds;
		p.slots = 4;
		long four = ForgePlanner.compute(c, p, Map.of()).estimateSeconds;
		assertTrue(four < one, "more slots, sooner done: " + four + " < " + one);
	}

	@Test
	void actions() {
		Map<String, Long> have = new HashMap<>(Map.of("ENCHANTED_MITHRIL", 200L));
		assertTrue(ForgeActions.forgeStarted(have, "REFINED_MITHRIL", 1));
		assertEquals(40L, have.get("ENCHANTED_MITHRIL"));
		assertFalse(ForgeActions.forgeStarted(have, "REFINED_MITHRIL", 1), "not enough left");
		ForgeActions.collected(have, "REFINED_MITHRIL", 1);
		assertEquals(1L, have.get("REFINED_MITHRIL"));
		have.put("MITHRIL_ORE", 320L);
		assertTrue(ForgeActions.crafted(have, "ENCHANTED_MITHRIL", 2));
		assertEquals(42L, have.get("ENCHANTED_MITHRIL"));
		assertFalse(have.containsKey("MITHRIL_ORE"));
	}

	@Test
	void profileJsonRoundTrip() {
		ForgeProfile p = profile(ForgeGoal.of("DIVAN_DRILL", 1), ForgeGoal.of("REFINED_MITHRIL", 10));
		p.goals.get(1).paused = true;
		p.keptWhole.add("MITHRIL_PLATE");
		p.slots = 5;
		p.quickForge = 20;
		p.fromGame = false;
		ForgeProfile q = ForgeProfile.fromJson(p.toJson());
		assertEquals(p.toJson(), q.toJson());
		ForgeProfile broken = ForgeProfile.fromJson("{\"name\":\"Old\",\"goals\":[{\"amount\":3},{\"item\":\"DIVAN_DRILL\"}],\"switches\":{\"slots\":99}}");
		assertEquals(1, broken.goals.size(), "a goal without an item is left out");
		assertEquals(7, broken.slots, "slots are kept within 1..7");
		assertEquals(ForgeProfile.DEFAULT_SLOTS, new ForgeProfile("x").slots);
	}

	@Test
	void describeSaysTheNextStep() {
		ForgeProfile p = profile(ForgeGoal.of("REFINED_MITHRIL", 1));
		String d = ForgePlanner.describe(c, p, ForgePlanner.compute(c, p, Map.of("ENCHANTED_MITHRIL", 160L)));
		assertTrue(d.contains("forge Refined Mithril"), d);
	}
}
