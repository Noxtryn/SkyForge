package dev.skyforge.tasks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyforge.forge.ForgeCatalog;
import dev.skyforge.forge.ForgeDb;
import dev.skyforge.forgeplan.ForgeGoal;
import dev.skyforge.forgeplan.ForgePlanResult;
import dev.skyforge.forgeplan.ForgePlanner;
import dev.skyforge.forgeplan.ForgeProfile;
import dev.skyforge.forgeplan.ForgeScheduler;
import dev.skyforge.slots.ForgeSlots;
import dev.skyforge.slots.ForgeText;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The tasks made by themselves, with real recipes (Refined Mithril: 6 h from 160 Enchanted Mithril = 160 x 160 Mithril). */
class TasksTest {
	private static final long NOW = 1_000_000_000L, H = 3_600_000L;
	private static ForgeCatalog c;

	@BeforeAll
	static void load() {
		c = ForgeDb.loadNowForTest();
		assertNotNull(c);
	}

	private static List<TaskEngine.Task> tasks(String goal, long n, Map<String, Long> have, int slots, List<ForgeSlots.Slot> now, Map<String, Double> rates) {
		ForgeProfile p = new ForgeProfile("t");
		p.slots = slots;
		p.goals.add(ForgeGoal.of(goal, n));
		ForgePlanResult r = ForgePlanner.compute(c, p, have);
		List<ForgeScheduler.SlotNow> sn = new ArrayList<>();
		for (ForgeSlots.Slot s : now) sn.add(new ForgeScheduler.SlotNow(s.number(), s.ready(NOW) ? NOW : s.doneAt(), s.itemId().isEmpty() ? null : s.itemId()));
		ForgeScheduler.Schedule real = r.plan == null ? null : ForgeScheduler.run(r.plan, have, sn, slots, NOW, false);
		return TaskEngine.build(new TaskEngine.Input(r, real, now, rates, NOW, null));
	}

	private static ForgeSlots.Slot slot(int n, ForgeText.State st, String item, String id, long doneAt) {
		return new ForgeSlots.Slot(n, st, item, id, doneAt, NOW);
	}

	@Test
	void aReadySlotComesFirst() {
		List<TaskEngine.Task> t = tasks("REFINED_MITHRIL", 2, Map.of(), 2, List.of(slot(1, ForgeText.State.READY, "Refined Mithril", "REFINED_MITHRIL", NOW - H)), Map.of());
		assertEquals(TaskEngine.Kind.COLLECT_SLOT, t.get(0).kind());
		assertEquals("Collect Refined Mithril from slot 1", t.get(0).title());
	}

	@Test
	void startWhatCanGoInNow() {
		List<TaskEngine.Task> t = tasks("REFINED_MITHRIL", 1, Map.of("ENCHANTED_MITHRIL", 160L), 2, List.of(), Map.of());
		assertEquals(TaskEngine.Kind.START, t.get(0).kind());
		assertEquals("Slot 1 is free - start Refined Mithril", t.get(0).title());
		assertTrue(t.get(0).detail().contains("6h"));
	}

	@Test
	void craftWhatTheForgeWaitsOnBeforeGathering() {
		List<TaskEngine.Task> t = tasks("REFINED_MITHRIL", 2, Map.of("MITHRIL_ORE", 25_600L), 2, List.of(), Map.of());
		TaskEngine.Task craft = t.stream().filter(x -> x.kind() == TaskEngine.Kind.CRAFT).findFirst().orElseThrow();
		assertEquals("Craft 160 × Enchanted Mithril", craft.title());
		assertEquals("Then Refined Mithril can go into the forge.", craft.detail());
		TaskEngine.Task gather = t.stream().filter(x -> x.kind() == TaskEngine.Kind.GATHER).findFirst().orElseThrow();
		assertTrue(t.indexOf(craft) < t.indexOf(gather));
		assertEquals("Collect 25,600 Mithril", gather.title());
	}

	@Test
	void gatherSaysWhereAndHowLong() {
		List<TaskEngine.Task> none = tasks("REFINED_MITHRIL", 1, Map.of(), 2, List.of(), Map.of());
		assertEquals(TaskEngine.Kind.GATHER, none.get(0).kind());
		assertEquals("Dwarven Mines", none.get(0).detail());
		List<TaskEngine.Task> paced = tasks("REFINED_MITHRIL", 1, Map.of(), 2, List.of(), Map.of("MITHRIL_ORE", 12_800.0));
		assertEquals("Dwarven Mines · ~2h at your pace", paced.get(0).detail());
	}

	@Test
	void coinsForIronman() {
		List<TaskEngine.Task> t = tasks("FORGE_TRAVEL_SCROLL", 1, Map.of(), 2, List.of(), Map.of());
		TaskEngine.Task coins = t.stream().filter(x -> x.kind() == TaskEngine.Kind.COINS).findFirst().orElseThrow();
		assertEquals("Coins: 25,000 missing", coins.title());
		assertTrue(coins.detail().contains("NPC"));
	}

	@Test
	void aGoalInHandIsDone() {
		List<TaskEngine.Task> t = tasks("REFINED_MITHRIL", 1, Map.of("REFINED_MITHRIL", 1L), 2, List.of(), Map.of());
		assertEquals(1, t.size());
		assertEquals(TaskEngine.Kind.DONE, t.get(0).kind());
	}

	@Test
	void aRunningSlotIsAWait() {
		List<ForgeSlots.Slot> slots = List.of(slot(1, ForgeText.State.RUNNING, "Refined Mithril", "REFINED_MITHRIL", NOW + 2 * H));
		List<TaskEngine.Task> t = tasks("REFINED_MITHRIL", 2, Map.of(), 1, slots, Map.of());
		TaskEngine.Task w = t.stream().filter(x -> x.kind() == TaskEngine.Kind.WAIT).findFirst().orElseThrow();
		assertEquals("Refined Mithril is ready in 2h", w.title());
		assertEquals(TaskEngine.Kind.GATHER, t.get(0).kind(), "what can be done now comes before waiting");
	}

	@Test
	void dayPlanInOrder() {
		ForgeProfile p = new ForgeProfile("t");
		p.slots = 1;
		p.goals.add(ForgeGoal.of("REFINED_MITHRIL", 2));
		Map<String, Long> have = Map.of("ENCHANTED_MITHRIL", 320L);
		ForgePlanResult r = ForgePlanner.compute(c, p, have);
		ForgeScheduler.Schedule real = ForgeScheduler.run(r.plan, have, List.of(), 1, NOW, false);
		List<TaskEngine.DayItem> day = TaskEngine.day(new TaskEngine.Input(r, real, List.of(), Map.of(), NOW, null), 24 * H);
		assertEquals(List.of("Slot 1: Refined Mithril ready", "Slot 1: start Refined Mithril", "Slot 1: Refined Mithril ready", "Everything is made"),
				day.stream().map(TaskEngine.DayItem::text).toList());
		assertEquals(NOW + 12 * H, day.get(3).at());
	}

	@Test
	void places() {
		assertEquals("Dwarven Mines", Places.of("ENCHANTED_MITHRIL"));
		assertEquals("Crystal Hollows", Places.of("FINE_RUBY_GEM"));
		assertEquals("Glacite Tunnels", Places.of("ROUGH_ONYX_GEM"));
		assertEquals("Deep Caverns", Places.of("ENCHANTED_DIAMOND_BLOCK"));
		assertNull(Places.of("ENCHANTED_ENDER_PEARL"));
	}

	@Test
	void paceCountsGainsAndForgetsPauses() {
		RateMeter m = new RateMeter();
		m.observe("MITHRIL_ORE", 1000, NOW);
		m.observe("MITHRIL_ORE", 1500, NOW + 5 * 60_000);
		m.observe("MITHRIL_ORE", 900, NOW + 6 * 60_000); // spent in the forge: no slower
		m.observe("MITHRIL_ORE", 1400, NOW + 10 * 60_000);
		assertEquals(6000, m.perHour("MITHRIL_ORE", NOW + 10 * 60_000), 1);
		assertEquals(-1, m.perHour("MITHRIL_ORE", NOW + 40 * 60_000), "a long pause: no pace");
		m.observe("MITHRIL_ORE", 2000, NOW + 40 * 60_000);
		assertEquals(-1, m.perHour("MITHRIL_ORE", NOW + 40 * 60_000), "a new stretch needs a few minutes");
	}

	@Test
	void ownTasks() {
		TodoList l = new TodoList();
		TodoList.Todo a = l.add("Claim the reward of the King");
		TodoList.Todo b = l.add(" Buy drill fuel ");
		TodoList.Todo d = l.add("Daily commissions");
		d.daily = true;
		b.priority = 2;
		assertEquals("Buy drill fuel", b.text);
		assertEquals(List.of(b, a, d), l.sorted());
		a.done = true;
		d.done = true;
		assertEquals(b, l.sorted().get(0));
		assertTrue(l.sorted().get(1).done, "done ones go to the end");
		assertFalse(l.resetDaily(LocalDate.of(2026, 11, 30)), "the first day sets the date only");
		assertTrue(l.resetDaily(LocalDate.of(2026, 12, 1)));
		assertFalse(d.done, "daily: open again");
		assertTrue(a.done, "not daily: stays done");
		l.move(d, -1);
		TodoList k = TodoList.fromJson(l.toJson());
		assertEquals(l.all().stream().map(x -> x.text).toList(), k.all().stream().map(x -> x.text).toList());
		assertEquals(2, k.all().get(2).priority, "the order after moving: a, d, b");
		assertEquals(2, k.open());
	}
}
