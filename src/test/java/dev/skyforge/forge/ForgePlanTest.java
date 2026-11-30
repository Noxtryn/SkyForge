package dev.skyforge.forge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The forge planner with real recipes of the item data (NEU-REPO): times, raw materials, slots, Quick Forge, what you have. */
class ForgePlanTest {
	private static ForgePlan.Line raw(ForgePlan p, String id) {
		for (ForgePlan.Line l : p.raws) if (l.id.equals(id)) return l;
		return null;
	}

	@Test
	void refinedMithrilFromScratch() {
		ForgePlan p = ForgePlan.of("REFINED_MITHRIL", 1, Map.of(), Set.of(), 1, 0);
		ForgePlan.Line ore = raw(p, "MITHRIL_ORE");
		assertNotNull(ore, "Mithril is the raw material");
		assertEquals(160L * 160L, ore.need, "160 Enchanted Mithril of 160 Mithril each");
		assertEquals(21_600, p.forgeSeconds, "six hours in the forge");
		assertEquals(21_600, p.chainSeconds);
		assertFalse(p.complete);
	}

	@Test
	void slotsAndQuickForge() {
		assertEquals(21_600, ForgePlan.of("REFINED_MITHRIL", 2, Map.of(), Set.of(), 2, 0).estimateSeconds, "two slots: both at once");
		assertEquals(43_200, ForgePlan.of("REFINED_MITHRIL", 2, Map.of(), Set.of(), 1, 0).estimateSeconds, "one slot: one after the other");
		assertEquals(17_280, ForgePlan.of("REFINED_MITHRIL", 1, Map.of(), Set.of(), 1, 20).forgeSeconds, "Quick Forge 20 % off");
	}

	@Test
	void whatYouHaveIsTakenOff() {
		ForgePlan p = ForgePlan.of("REFINED_MITHRIL", 1, Map.of("ENCHANTED_MITHRIL", 160L), Set.of(), 1, 0);
		ForgePlan.Line ore = raw(p, "MITHRIL_ORE");
		assertTrue(ore == null || ore.missing() == 0, "nothing left to mine");
		assertTrue(p.ready.stream().anyMatch(s -> s.id().equals("REFINED_MITHRIL") && s.possible() == 1), "it can go into the forge now");
	}

	@Test
	void mithrilPlateWaitsOnItsLongestPart() {
		ForgePlan p = ForgePlan.of("MITHRIL_PLATE", 1, Map.of(), Set.of(), 1, 0);
		assertTrue(p.chainSeconds >= 64_800 + 43_200, "the plate (18 h) after Refined Titanium (12 h): " + p.chainSeconds);
		assertTrue(p.forgeSeconds >= p.chainSeconds);
	}

	@Test
	void divansDrillWholeTree() {
		ForgePlan p = ForgePlan.of("DIVAN_DRILL", 1, Map.of(), Set.of(), 2, 0);
		ForgePlan.Line coins = raw(p, ForgeData.COINS);
		assertNotNull(coins, "the drill asks for coins");
		assertTrue(coins.need >= 50_000_000L);
		assertTrue(p.parts.stream().anyMatch(l -> l.id.equals("MITHRIL_PLATE")), "Mithril Plates are a part on the way");
		assertFalse(p.order.isEmpty());
	}

	@Test
	void severalGoalsShareWhatYouHave() {
		ForgePlan p = ForgePlan.ofGoals(List.of(new ForgeData.Ing("REFINED_MITHRIL", 1), new ForgeData.Ing("REFINED_TITANIUM", 1)), Map.of(), Set.of(), 2, 0);
		assertNotNull(raw(p, "MITHRIL_ORE"));
		assertNotNull(raw(p, "TITANIUM_ORE"));
		assertEquals(43_200, p.estimateSeconds, "two slots: the longer one decides");
	}
}
