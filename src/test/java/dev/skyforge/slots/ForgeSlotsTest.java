package dev.skyforge.slots;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The forge of a profile: end as a clock time, ready keeps its time, the slot count, JSON. */
class ForgeSlotsTest {
	private static final long T = 1_000_000_000L;

	@Test
	void runningBecomesReadyByTheClock() {
		ForgeSlots f = new ForgeSlots();
		f.read(List.of(new ForgeText.SlotLine(1, ForgeText.State.RUNNING, "Refined Mithril", 3600), new ForgeText.SlotLine(2, ForgeText.State.EMPTY, "", -1),
				new ForgeText.SlotLine(3, ForgeText.State.LOCKED, "", -1)), n -> n.equals("Refined Mithril") ? "REFINED_MITHRIL" : null, T);
		assertEquals(2, f.count(), "locked slots do not count");
		assertEquals(1, f.free());
		ForgeSlots.Slot s = f.slots().get(0);
		assertEquals("REFINED_MITHRIL", s.itemId());
		assertEquals(3600, s.secondsLeft(T));
		assertTrue(s.running(T + 1000));
		assertTrue(s.ready(T + 3_600_000), "done by the clock, without a new reading");
		assertEquals(T + 3_600_000, f.nextDone(T));
	}

	@Test
	void readyKeepsTheKnownEndAndMinuteClocksDoNotJitter() {
		ForgeSlots f = new ForgeSlots();
		f.read(List.of(new ForgeText.SlotLine(1, ForgeText.State.RUNNING, "Mithril Plate", 125)), n -> null, T);
		long end = f.slots().get(0).doneAt();
		f.read(List.of(new ForgeText.SlotLine(1, ForgeText.State.RUNNING, "Mithril Plate", 120)), n -> null, T + 30_000); // "2m" read later
		assertEquals(end, f.slots().get(0).doneAt(), "a coarser reading within a minute keeps the finer end");
		f.read(List.of(new ForgeText.SlotLine(1, ForgeText.State.READY, "Mithril Plate", 0)), n -> null, T + 200_000);
		assertEquals(end, f.slots().get(0).doneAt());
		assertEquals(1, f.ready(T + 200_000));
	}

	@Test
	void quickForgeAndJson() {
		ForgeSlots f = new ForgeSlots();
		f.read(List.of(new ForgeText.SlotLine(1, ForgeText.State.RUNNING, "Refined Diamond", 600)), n -> "REFINED_DIAMOND", T);
		f.quickForge(15.5, T);
		ForgeSlots g = ForgeSlots.fromJson(f.toJson());
		assertEquals(15.5, g.quickForge());
		assertEquals(f.slots(), g.slots());
		assertEquals(1, g.count());
	}
}
