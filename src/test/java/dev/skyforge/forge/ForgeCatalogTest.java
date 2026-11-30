package dev.skyforge.forge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The forge catalog with the real item data: what is in it, the groups, used-in, depth, the search, rarities. */
class ForgeCatalogTest {
	private static ForgeCatalog c;

	@BeforeAll
	static void build() {
		c = ForgeDb.loadNowForTest();
		assertNotNull(c, "the catalog builds: " + ForgeDb.error());
	}

	@Test
	void holdsTheForgeWorld() {
		assertTrue(c.forgeItems().size() >= 120, "the forge recipes: " + c.forgeItems().size());
		assertTrue(c.size() > c.forgeItems().size(), "and what is in their trees");
		assertNotNull(c.item("MITHRIL_ORE"), "a raw material is in it");
		assertNotNull(c.item("ENCHANTED_MITHRIL"), "a crafting step is in it");
		assertTrue(c.item("MITHRIL_ORE").raw());
		assertTrue(c.item("REFINED_MITHRIL").forged());
		assertEquals(21_600, c.item("REFINED_MITHRIL").seconds());
	}

	@Test
	void groups() {
		Map<String, Group> want = Map.ofEntries(Map.entry("DIVAN_DRILL", Group.DRILL), Map.entry("TITANIUM_DRILL_4", Group.DRILL),
				Map.entry("TITANIUM_DRILL_ENGINE", Group.DRILL_PART), Map.entry("MITHRIL_FUEL_TANK", Group.DRILL_PART),
				Map.entry("GOBLIN_OMELETTE", Group.DRILL_PART), Map.entry("DIVAN_HELMET", Group.ARMOR), Map.entry("DIVAN_BOOTS", Group.ARMOR),
				Map.entry("MITHRIL_BELT", Group.EQUIPMENT), Map.entry("DIVAN_PENDANT", Group.EQUIPMENT), Map.entry("TITANIUM_ARTIFACT", Group.ACCESSORY),
				Map.entry("TITANIUM_RELIC", Group.ACCESSORY), Map.entry("REFINED_MITHRIL", Group.REFINED), Map.entry("REFINED_TITANIUM", Group.REFINED),
				Map.entry("PERFECT_RUBY_GEM", Group.GEMSTONE), Map.entry("MITHRIL_PLATE", Group.PART), Map.entry("GLACITE_AMALGAMATION", Group.PART),
				Map.entry("PORTABLE_CAMPFIRE", Group.TOOL), Map.entry("SKELETON_KEY", Group.TOOL), Map.entry("GOBLIN;4", Group.PET),
				Map.entry("MITHRIL_ORE", Group.MATERIAL), Map.entry("ENCHANTED_MITHRIL", Group.MATERIAL));
		List<String> wrong = new ArrayList<>();
		want.forEach((id, g) -> {
			ForgeItem it = c.item(id);
			if (it == null) wrong.add("missing " + id);
			else if (it.group() != g) wrong.add(id + " is " + it.group() + ", not " + g);
		});
		assertTrue(wrong.isEmpty(), wrong.toString());
	}

	@Test
	void usedInAndDepth() {
		assertTrue(c.usedIn("REFINED_MITHRIL").stream().anyMatch(it -> it.id().equals("MITHRIL_PLATE")));
		assertTrue(c.usedIn("ENCHANTED_MITHRIL").stream().anyMatch(it -> it.id().equals("REFINED_MITHRIL")));
		assertTrue(c.usedIn("REFINED_TITANIUM").stream().anyMatch(it -> it.id().equals("TITANIUM_DRILL_4")));
		assertEquals(0, c.item("MITHRIL_ORE").depth());
		assertEquals(1, c.item("ENCHANTED_MITHRIL").depth());
		assertEquals(2, c.item("REFINED_MITHRIL").depth());
		assertTrue(c.item("DIVAN_DRILL").depth() > c.item("MITHRIL_PLATE").depth());
	}

	@Test
	void search() {
		assertEquals("TITANIUM_DRILL_4", first("dr-x655"));
		assertEquals("TITANIUM_DRILL_4", first("DRX655"));
		assertEquals("DIVAN_DRILL", first("divan drill"));
		assertEquals("DIVAN_DRILL", first("Divan's Drill"));
		assertEquals("MITHRIL_PLATE", first("mithril plate"));
		assertTrue(ForgeQuery.search(c, "refined", 20).stream().anyMatch(it -> it.id().equals("REFINED_MITHRIL")));
		assertTrue(ForgeQuery.search(c, "zzzqqq", 5).isEmpty(), "nonsense finds nothing");
	}

	@Test
	void filtersAndRarity() {
		ForgeQuery q = new ForgeQuery();
		q.kind = ForgeQuery.Kind.FORGE;
		q.groups.add(Group.DRILL);
		List<ForgeItem> drills = q.run(c, java.util.Set.of());
		assertTrue(drills.stream().allMatch(it -> it.forged() && it.group() == Group.DRILL));
		assertTrue(drills.stream().anyMatch(it -> it.id().equals("DIVAN_DRILL")));
		assertEquals("MYTHIC", c.item("DIVAN_DRILL").tier());
		assertEquals("EPIC", c.item("REFINED_MITHRIL").tier());
	}

	private static String first(String word) {
		List<ForgeItem> r = ForgeQuery.search(c, word, 3);
		return r.isEmpty() ? null : r.get(0).id();
	}
}
