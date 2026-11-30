package dev.skyforge.forgehelp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The forge helper's marks (the menu lore is ASSUMED like in ForgeTextTest until the learn files are there). */
class ForgeHelpTest {
	private static final List<ForgeHelp.Item> FORGE = List.of(
			new ForgeHelp.Item(0, " ", List.of()),
			new ForgeHelp.Item(11, "Refined Mithril", List.of("§eClick to claim!")),
			new ForgeHelp.Item(12, "Slot #2", List.of("Empty", "Click to select an item to forge!")),
			new ForgeHelp.Item(13, "Mithril Plate", List.of("Time Remaining: 3h 2m")),
			new ForgeHelp.Item(14, "Slot #4", List.of("Empty", "Click to select an item to forge!")),
			new ForgeHelp.Item(15, "Locked Slot", List.of("Requires Heart of the Mountain Tier 5")));

	@Test
	void forgeMenuFramesReadyAndWhatToStart() {
		ForgeHelp.View v = ForgeHelp.forge(FORGE, List.of(new ForgeHelp.Suggest(2, "REFINED_TITANIUM", "Refined Titanium", 12 * 3600)), "Collect 12,400 Mithril");
		assertTrue(v.known());
		assertEquals(List.of(new ForgeHelp.Mark(11, ForgeHelp.Kind.READY, "collect"), new ForgeHelp.Mark(12, ForgeHelp.Kind.START, "Refined Titanium")), v.marks());
		assertEquals(List.of("Slot 1: collect Refined Mithril", "Slot 2: start Refined Titanium (12h)"), v.lines());
	}

	@Test
	void nothingToDoShowsTheNextTask() {
		List<ForgeHelp.Item> busy = List.of(new ForgeHelp.Item(11, "Mithril Plate", List.of("Time Remaining: 3h")));
		ForgeHelp.View v = ForgeHelp.forge(busy, List.of(), "Collect 12,400 Mithril");
		assertTrue(v.marks().isEmpty());
		assertEquals(List.of("Collect 12,400 Mithril"), v.lines());
		assertFalse(ForgeHelp.forge(List.of(new ForgeHelp.Item(0, "Close", List.of())), List.of(), "").known(), "not the forge as we know it");
	}

	@Test
	void pickMenuFramesThePart() {
		List<ForgeHelp.Item> items = List.of(new ForgeHelp.Item(10, "§aRefined Diamond", List.of("Forge time: 8h")),
				new ForgeHelp.Item(11, "Refined Titanium", List.of()), new ForgeHelp.Item(12, "Refined Mithril", List.of()));
		ForgeHelp.View v = ForgeHelp.pick(items, List.of(new ForgeHelp.Suggest(2, "REFINED_TITANIUM", "Refined Titanium", 12 * 3600)), List.of("Refined Mithril"));
		assertEquals(List.of(new ForgeHelp.Mark(11, ForgeHelp.Kind.PICK, "start now"), new ForgeHelp.Mark(12, ForgeHelp.Kind.CAN, "can start")), v.marks());
		assertEquals("Forge Refined Titanium now (12h)", v.lines().get(0));
		assertTrue(ForgeHelp.pickMenu("Refine Ore"));
		assertTrue(ForgeHelp.pickMenu("Forge Process (Slot #2)"));
		assertFalse(ForgeHelp.pickMenu("The Forge"));
		assertFalse(ForgeHelp.pickMenu("Mithril Shop"));
	}
}
