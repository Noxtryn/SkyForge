package dev.skyforge.forgeplan;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyforge.forge.ForgeData;
import dev.skyforge.forge.ForgePlan;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The scheduler with real recipes (Refined Mithril 6 h from 160 Enchanted Mithril, Mithril Plate 18 h). */
class ForgeSchedulerTest {
	private static final long NOW = 1_000_000_000L, H = 3_600_000L;

	private static ForgePlan plan(String id, long n, Map<String, Long> have, int slots) {
		return ForgePlan.ofGoals(List.of(new ForgeData.Ing(id, n)), have, Set.of(), slots, 0);
	}

	@Test
	void twoSlotsRunSideBySide() {
		Map<String, Long> have = Map.of("ENCHANTED_MITHRIL", 320L);
		ForgeScheduler.Schedule s = ForgeScheduler.run(plan("REFINED_MITHRIL", 2, have, 2), have, List.of(), 2, NOW, false);
		assertEquals(2, s.startNow().size(), "both slots start now");
		assertEquals(NOW + 6 * H, s.doneAt());
		assertTrue(s.missing().isEmpty());
	}

	@Test
	void oneSlotRunsOneAfterTheOther() {
		Map<String, Long> have = Map.of("ENCHANTED_MITHRIL", 320L);
		ForgeScheduler.Schedule s = ForgeScheduler.run(plan("REFINED_MITHRIL", 2, have, 1), have, List.of(), 1, NOW, false);
		assertEquals(1, s.startNow().size());
		assertEquals(NOW + 12 * H, s.doneAt());
		assertEquals(NOW + 6 * H, s.runs().get(1).start());
	}

	@Test
	void craftsFirstAndSaysWhatIsMissing() {
		Map<String, Long> have = Map.of("MITHRIL_ORE", 25_600L); // enough for one Refined Mithril (160 x 160)
		ForgeScheduler.Schedule s = ForgeScheduler.run(plan("REFINED_MITHRIL", 2, have, 2), have, List.of(), 2, NOW, false);
		assertEquals(1, s.startNow().size(), "the crafting is done at once, one run can start");
		assertEquals(-1, s.doneAt(), "the second run waits for mithril");
		assertEquals(25_600L, s.missing().get("MITHRIL_ORE"));
		ForgeScheduler.Schedule all = ForgeScheduler.run(plan("REFINED_MITHRIL", 2, have, 2), have, List.of(), 2, NOW, true);
		assertEquals(NOW + 6 * H, all.doneAt(), "once every material is there");
	}

	@Test
	void slotsNeverIdleAndTheGoalComesLast() {
		Map<String, Long> have = Map.of();
		ForgeScheduler.Schedule s = ForgeScheduler.run(plan("MITHRIL_PLATE", 1, have, 2), have, List.of(), 2, NOW, true);
		assertEquals(2, s.startNow().size(), "both slots start right away");
		ForgeScheduler.Run last = s.runs().get(s.runs().size() - 1);
		assertEquals("MITHRIL_PLATE", last.item());
		assertEquals(last.end(), s.doneAt());
		assertEquals(18 * H, last.end() - last.start());
		for (ForgeScheduler.Run r : s.runs()) if (!r.item().equals("MITHRIL_PLATE")) assertTrue(r.end() <= last.start(), r.item() + " before the plate");
	}

	@Test
	void aRunningSlotHandsOverAtItsEnd() {
		Map<String, Long> have = Map.of();
		List<ForgeScheduler.SlotNow> slots = List.of(new ForgeScheduler.SlotNow(1, NOW + H, "REFINED_MITHRIL"));
		ForgeScheduler.Schedule s = ForgeScheduler.run(plan("REFINED_MITHRIL", 1, have, 2), have, slots, 2, NOW, false);
		assertTrue(s.runs().isEmpty(), "nothing more to start");
		assertEquals(NOW + H, s.doneAt());
		assertEquals(1, s.freeNow());
	}
}
