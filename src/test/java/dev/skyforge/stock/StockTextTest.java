package dev.skyforge.stock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The game's texts. The sack and message lines follow the formats SkyGlass reads on Hypixel ("Stored: 1,234/20,160", gemstones one line
 * per quality, "+12 Mithril (Mining Sack)"); the colour codes and Hypixel's private-use symbols are left in on purpose.
 */
class StockTextTest {
	@Test
	void sackItemStoredLine() {
		List<String> unknown = new ArrayList<>();
		Map<String, Long> m = StockText.sackItem("§aMithril", List.of("§7Stored: §e12,345§7/20,160", "", "§eClick for more!"), unknown);
		assertEquals(Map.of("MITHRIL_ORE", 12345L), m);
		assertTrue(unknown.isEmpty());
		assertEquals(Map.of("TITANIUM_ORE", 1200L), StockText.sackItem("Titanium", List.of("Stored: 1.2k/20k"), null));
		assertTrue(StockText.sackItem("Go Back", List.of("To Sack of Sacks"), null).isEmpty(), "a button is no sack item");
	}

	@Test
	void sackItemGemstoneQualities() {
		Map<String, Long> m = StockText.sackItem(" Ruby Gemstones", List.of("§7Rough: §a1,024", "§7Flawed: §a12", "§7Fine: §a3"), null);
		assertEquals(1024L, m.get("ROUGH_RUBY_GEM"));
		assertEquals(3L, m.get("FINE_RUBY_GEM"));
		assertEquals(3, m.size());
	}

	@Test
	void unknownNamesAreReported() {
		List<String> unknown = new ArrayList<>();
		assertTrue(StockText.sackItem("Not An Item Xyz", List.of("Stored: 5/100"), unknown).isEmpty());
		assertEquals(List.of("Not An Item Xyz"), unknown);
	}

	@Test
	void sackMessageLines() {
		List<String> unclear = new ArrayList<>();
		List<StockText.SackChange> c = StockText.sackLines(List.of("Added items:", "  +1,240 Mithril (Mining Sack)", " -3 Rough Ruby Gemstone (Gemstone Sack)",
				"  +2 Something New (Odd Sack)", "This message can be disabled in the settings."), unclear);
		assertEquals(2, c.size());
		assertEquals(new StockText.SackChange("MITHRIL_ORE", "Mithril", 1240), c.get(0));
		assertEquals(-3, c.get(1).delta());
		assertEquals("ROUGH_RUBY_GEM", c.get(1).id());
		assertEquals(1, unclear.size());
	}

	@Test
	void profileFromTheTabList() {
		assertEquals("Banana", StockText.profile(List.of("§b§lArea: §7Dwarven Mines", "§e§lProfile: §aBanana ♲")));
		assertNull(StockText.profile(List.of("Area: Hub")));
	}

	@Test
	void storageMenusOnly() {
		assertEquals("ender:2", StockText.storage("Ender Chest (2/9)").key());
		assertEquals("ender:1", StockText.storage("Ender Chest").key());
		assertEquals("backpack:4", StockText.storage("Large Backpack (Slot #4)").key());
		assertEquals("vault", StockText.storage("Personal Vault").key());
		assertTrue(StockText.storage("Large Chest").needsPos());
		assertNull(StockText.storage("Forge Process (Slot #1)"), "the forge is no backpack");
		assertNull(StockText.storage("Mithril Shop"));
		assertTrue(StockText.sackMenu("Large Enchanted Mining Sack"));
		assertTrue(StockText.sackMenu("Sack of Sacks"));
	}
}
