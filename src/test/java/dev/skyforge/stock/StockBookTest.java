package dev.skyforge.stock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

/** The stock of one profile: sources add up, a storage read replaces its source, by hand wins until the game shows a change. */
class StockBookTest {
	@Test
	void sourcesAddUpAndAReadReplaces() {
		StockBook b = new StockBook();
		b.replace("inventory", "Inventory", Map.of("MITHRIL_ORE", 64L), 1000);
		b.replace("ender:1", "Ender Chest 1", Map.of("MITHRIL_ORE", 128L, "TITANIUM_ORE", 3L), 1000);
		assertEquals(192, b.count("MITHRIL_ORE"));
		b.replace("ender:1", "Ender Chest 1", Map.of("TITANIUM_ORE", 3L), 2000); // the mithril was taken out
		assertEquals(64, b.count("MITHRIL_ORE"));
		assertEquals(3, b.count("TITANIUM_ORE"));
		assertEquals(2, b.where("TITANIUM_ORE").size() + b.where("MITHRIL_ORE").size());
	}

	@Test
	void sacksKeepOtherItemsAndFollowMessages() {
		StockBook b = new StockBook();
		b.putSome("sacks", "Sacks", Map.of("MITHRIL_ORE", 1000L), 1000);
		b.putSome("sacks", "Sacks", Map.of("TITANIUM_ORE", 5L), 2000); // another sack: mithril stays
		assertEquals(1000, b.count("MITHRIL_ORE"));
		b.sackDelta("MITHRIL_ORE", 240, 3000);
		b.sackDelta("TITANIUM_ORE", -10, 3000);
		assertEquals(1240, b.count("MITHRIL_ORE"));
		assertEquals(0, b.count("TITANIUM_ORE"), "never below zero");
	}

	@Test
	void byHandWinsUntilTheGameShowsAChange() {
		StockBook b = new StockBook();
		b.replace("inventory", "Inventory", Map.of("GLACITE", 10L), 1000);
		b.setManual("GLACITE", 500, 2000);
		assertEquals(500, b.count("GLACITE"));
		assertTrue(b.byHand("GLACITE"));
		b.replace("inventory", "Inventory", Map.of("GLACITE", 10L), 3000); // read again, unchanged
		assertEquals(500, b.count("GLACITE"), "an unchanged read does not undo it");
		b.replace("inventory", "Inventory", Map.of("GLACITE", 12L), 4000); // the game shows a change
		assertEquals(12, b.count("GLACITE"));
		assertFalse(b.byHand("GLACITE"));
	}

	@Test
	void totalsAndJsonRoundTrip() {
		StockBook b = new StockBook();
		b.putSome("sacks", "Sacks", Map.of("UMBER", 300L), 1000);
		b.replace("backpack:3", "Backpack 3", Map.of("UMBER", 20L, "TUNGSTEN", 7L), 1000);
		b.setManual("TUNGSTEN", 0, 2000);
		Map<String, Long> t = b.totals();
		assertEquals(320, t.get("UMBER"));
		assertFalse(t.containsKey("TUNGSTEN"), "set to zero by hand");
		StockBook c = StockBook.fromJson(b.toJson());
		assertEquals(b.totals(), c.totals());
		assertEquals(2, c.sources().size());
		assertEquals("Sacks", c.sources().get(0).label, "sacks first");
		c.forget("backpack:3");
		assertEquals(300, c.count("UMBER"));
	}
}
