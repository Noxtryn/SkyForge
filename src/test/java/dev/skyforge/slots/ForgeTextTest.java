package dev.skyforge.slots;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The forge texts. The "Forges:" title is in the SkyHanni-REPO (MIT) list of tab widgets; the slot lines, the menu lore and the Quick
 * Forge lore below are ASSUMED (not seen on Hypixel yet) - the reader writes the real ones to the learn folder the first time.
 */
class ForgeTextTest {
	@Test
	void durations() {
		assertEquals(3 * 3600 + 4 * 60, ForgeText.seconds("3h 4m"));
		assertEquals(2 * 86400 + 4 * 3600, ForgeText.seconds("2d 4h"));
		assertEquals(45, ForgeText.seconds("45s"));
		assertEquals(3600 + 2 * 60 + 5, ForgeText.seconds("1:02:05"));
		assertEquals(-1, ForgeText.seconds("Ready"));
	}

	@Test
	void tabWidgetLines() {
		List<String> tab = List.of("§b§lArea: §7Dwarven Mines", "§e§lForges:", " 1) §aRefined Mithril: §73h 4m", " 2) §aRefined Titanium: §aReady",
				" 3) §7EMPTY", " 4) §cLOCKED", "", "§e§lPowders:", " Mithril: 1,234");
		List<String> lines = ForgeText.widget(tab, "Forges");
		assertEquals(4, lines.size(), "stops at the empty line");
		List<ForgeText.SlotLine> s = ForgeText.tab(lines);
		assertEquals(new ForgeText.SlotLine(1, ForgeText.State.RUNNING, "Refined Mithril", 3 * 3600 + 240), s.get(0));
		assertEquals(ForgeText.State.READY, s.get(1).state());
		assertEquals(ForgeText.State.EMPTY, s.get(2).state());
		assertEquals(ForgeText.State.LOCKED, s.get(3).state());
		assertTrue(ForgeText.widget(List.of("Area: Hub"), "Forges").isEmpty());
	}

	@Test
	void menuItems() {
		assertEquals(ForgeText.State.RUNNING, ForgeText.menuItem(1, "Refined Diamond", List.of("Time Remaining: 7h 59m")).state());
		assertEquals(7 * 3600 + 59 * 60, ForgeText.menuItem(1, "Refined Diamond", List.of("§7Time Remaining: §a7h 59m")).secondsLeft());
		assertEquals(ForgeText.State.READY, ForgeText.menuItem(2, "Mithril Plate", List.of("§eClick to claim!")).state());
		assertEquals(ForgeText.State.EMPTY, ForgeText.menuItem(3, "Slot #3", List.of("§7Empty", "Click to select an item to forge!")).state());
		assertEquals(ForgeText.State.LOCKED, ForgeText.menuItem(5, "Locked Slot", List.of("Requires Heart of the Mountain Tier 5")).state());
		assertNull(ForgeText.menuItem(1, " ", List.of()), "glass is no slot");
		assertTrue(ForgeText.forgeMenu("The Forge"));
		assertTrue(!ForgeText.forgeMenu("Forge Process (Slot #1)"));
		assertTrue(ForgeText.hotmMenu("Heart of the Mountain"));
	}

	@Test
	void quickForge() {
		assertEquals(15.5, ForgeText.quickForge("§aQuick Forge", List.of("§7Level 12§8/20", "", "§7Decreases the time it takes to forge by §a15.5%§7.")));
		assertEquals(0, ForgeText.quickForge("Quick Forge", List.of("Requires Heart of the Mountain Tier 4", "Decreases the time it takes to forge by 10.5%.")));
		assertEquals(-1, ForgeText.quickForge("Mining Speed", List.of("Grants +20 Mining Speed")));
		assertEquals(12, ForgeText.perkLevel(List.of("Level 12/20")));
	}
}
