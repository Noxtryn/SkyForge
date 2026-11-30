package dev.skyforge.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyforge.slots.ForgeSlots;
import dev.skyforge.slots.ForgeText;
import dev.skyforge.tasks.TaskEngine;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The HUD card's content, and where it sits. */
class ForgeHudTest {
	private static final long NOW = 1_000_000_000L, H = 3_600_000L;

	private static ForgeSlots.Slot slot(int n, ForgeText.State st, String item, String id, long doneAt) {
		return new ForgeSlots.Slot(n, st, item, id, doneAt, NOW);
	}

	private static final List<TaskEngine.Task> TASKS = List.of(
			new TaskEngine.Task("start:3:REFINED_TITANIUM", TaskEngine.Kind.START, "Slot 3 is free - start Refined Titanium", "", "REFINED_TITANIUM", 0, 90),
			new TaskEngine.Task("gather:MITHRIL_ORE", TaskEngine.Kind.GATHER, "Collect 12,400 Mithril", "Dwarven Mines", "MITHRIL_ORE", 0, 70),
			new TaskEngine.Task("gather:ROUGH_RUBY_GEM", TaskEngine.Kind.GATHER, "Collect 800 Rough Ruby Gemstone", "Crystal Hollows", "ROUGH_RUBY_GEM", 0, 69));

	@Test
	void slotsNextAndWhatIsHere() {
		List<ForgeSlots.Slot> slots = List.of(slot(1, ForgeText.State.READY, "Refined Mithril", "REFINED_MITHRIL", NOW - H),
				slot(2, ForgeText.State.RUNNING, "Refined Mithril", "REFINED_MITHRIL", NOW + 3 * H));
		ForgeHud.View v = ForgeHud.build(slots, 3, NOW, TASKS, "Dwarven Mines", id -> 6 * 3600, true, true);
		assertEquals("1 ready", v.headRight());
		assertEquals(3, v.rows().size(), "the third slot is free");
		assertEquals("ready", v.rows().get(0).status());
		assertEquals("3h", v.rows().get(1).status());
		assertEquals(0.5f, v.rows().get(1).progress(), 0.001);
		assertTrue(v.rows().get(2).free());
		assertEquals("Slot 3 is free - start Refined Titanium", v.next());
		assertEquals(List.of("Collect 12,400 Mithril"), v.here(), "only what is found on this island");
	}

	@Test
	void anotherIslandAnotherMaterial() {
		ForgeHud.View v = ForgeHud.build(List.of(), 2, NOW, TASKS, "Crystal Hollows", id -> 0, false, true);
		assertTrue(v.rows().isEmpty(), "slots not read yet: no rows");
		assertEquals("", v.next());
		assertEquals(List.of("Collect 800 Rough Ruby Gemstone"), v.here());
		assertTrue(ForgeHud.build(List.of(), 2, NOW, List.of(), "Hub", id -> 0, true, true).empty());
	}

	@Test
	void nextReadyInTheHead() {
		ForgeHud.View v = ForgeHud.build(List.of(slot(1, ForgeText.State.RUNNING, "Mithril Plate", "MITHRIL_PLATE", NOW + 90 * 60_000L)), 1, NOW, List.of(), null,
				id -> 0, true, true);
		assertEquals("next in 1h 30m", v.headRight());
		assertEquals(-1, v.rows().get(0).progress(), 0.001, "unknown forge time: no bar");
	}

	@Test
	void placementStaysOnScreen() {
		HudPlacement.Placement p = HudPlacement.fromPixels(900, 10, 1000, 600, 150, 80);
		int[] xy = HudPlacement.position(p, 1000, 600, 150, 80);
		assertEquals(850, xy[0], "pushed back onto the screen");
		assertEquals(10, xy[1]);
		assertEquals(HudPlacement.END, p.ax());
	}
}
