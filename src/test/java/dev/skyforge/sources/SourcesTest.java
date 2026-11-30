package dev.skyforge.sources;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Where the materials are, and the way there over the mining graphs (real data of the SkyHanni-REPO). */
class SourcesTest {
	@Test
	void materials() {
		assertEquals(Sources.DWARVEN, Sources.of("MITHRIL_ORE").get(0).island());
		assertEquals(Sources.HOLLOWS, Sources.of("ENCHANTED_MITHRIL").get(1).island(), "mithril also in the Mithril Deposits");
		assertEquals(List.of("Mithril Deposits"), Sources.of("FINE_JADE_GEM").get(0).areas());
		assertEquals(List.of("Precursor Remnants"), Sources.of("ROUGH_SAPPHIRE_GEM").get(0).areas());
		assertEquals(List.of("Great Ice Wall"), Sources.of("FLAWED_ONYX_GEM").get(0).areas());
		assertEquals(List.of("Great Ice Wall"), Sources.of("ENCHANTED_UMBER").get(0).areas());
		assertEquals(List.of("Diamond Reserve"), Sources.of("ENCHANTED_DIAMOND_BLOCK").get(0).areas());
		assertTrue(Sources.of("JASPER_X").isEmpty());
		assertTrue(Sources.of("ROUGH_JASPER_GEM").get(0).areas().isEmpty(), "the Fairy Grotto has no fixed place");
		assertTrue(Sources.of("ENCHANTED_ENDER_PEARL").isEmpty());
		assertEquals(Sources.DWARVEN, Sources.island("Dwarven Mines"));
		assertNull(Sources.island("Hub"));
	}

	@Test
	void everyAreaIsInItsGraph() {
		for (String id : List.of("MITHRIL_ORE", "TITANIUM_ORE", "GLACITE", "SORROW", "HARD_STONE", "TREASURITE", "SLUDGE_JUICE", "ROUGH_RUBY_GEM",
				"ROUGH_AMBER_GEM", "ROUGH_AMETHYST_GEM", "ROUGH_TOPAZ_GEM", "DIAMOND", "OBSIDIAN", "REDSTONE", "EMERALD", "LAPIS_LAZULI")) {
			for (Sources.Source s : Sources.of(id)) {
				MineGraph g = MineGraph.of(s.island());
				assertNotNull(g, s.island());
				for (String a : s.areas()) assertTrue(g.hasArea(a), id + ": " + a + " is in the " + s.island() + " graph");
			}
		}
	}

	@Test
	void aWayToTheNearestArea() {
		MineGraph g = MineGraph.of(Sources.DWARVEN);
		assertTrue(g.size() > 1000);
		// from the Forge's area (a point of the graph named "The Forge"): the way to a mithril area
		MineGraph.Way w = g.way(0, 148, -69, Sources.of("MITHRIL_ORE").get(0).areas());
		assertNotNull(w);
		assertTrue(w.points().size() >= 2);
		assertTrue(Sources.of("MITHRIL_ORE").get(0).areas().contains(w.area()));
		assertTrue(w.length() > 0 && w.length() < 600, "a few hundred blocks at most: " + w.length());
		assertNull(g.way(0, 148, -69, List.of("No Such Area")));
	}
}
