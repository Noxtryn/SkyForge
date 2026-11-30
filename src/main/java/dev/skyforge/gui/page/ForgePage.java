package dev.skyforge.gui.page;

import dev.skyforge.config.ForgeSlotsStore;
import dev.skyforge.forge.ForgeCatalog;
import dev.skyforge.forge.ForgeData;
import dev.skyforge.forge.ForgeDb;
import dev.skyforge.forge.ForgeItem;
import dev.skyforge.forgeplan.ForgePlanResult;
import dev.skyforge.forgeplan.ForgeScheduler;
import dev.skyforge.gui.DashboardPage;
import dev.skyforge.gui.ForgePlanCache;
import dev.skyforge.gui.ForgeScheduleCache;
import dev.skyforge.gui.Nav;
import dev.skyforge.slots.ForgeSlots;
import dev.skyforge.ui.Icon;
import dev.skyforge.ui.Palette;
import dev.skyforge.ui.Rect;
import dev.skyforge.ui.Typo;
import dev.skyforge.ui.Ui;
import dev.skyforge.ui.widget.Card;
import dev.skyforge.ui.widget.Ctx;
import dev.skyforge.ui.widget.EmptyState;
import dev.skyforge.ui.widget.Label;
import dev.skyforge.ui.widget.Panel;
import dev.skyforge.ui.widget.ProgressBar;
import dev.skyforge.ui.widget.ItemIcon;
import dev.skyforge.ui.widget.Widget;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Forge: the slots live (what runs, time left, ready), what to start now and in which slot, a timeline of the next days per slot, and
 * when everything is done - with what you have, and once every material is there. Built anew when the plan, the slots or the minute
 * changes; nothing is worked out per frame.
 */
public final class ForgePage extends Page {
	private final Nav nav;
	private final List<Card> cards = new ArrayList<>();
	private EmptyState empty;
	private int seenSchedule = -1, seenSlots = -1;
	private ForgeDb.State seenState;

	public ForgePage(Ctx ctx, Nav nav) {
		super(ctx);
		this.nav = nav;
		rebuild();
	}

	@Override
	public String subtitle() {
		int n = ForgeScheduleCache.slotCount();
		return n + " slot" + (n == 1 ? "" : "s");
	}

	private void rebuild() {
		children.clear();
		cards.clear();
		empty = null;
		seenSchedule = ForgeScheduleCache.version();
		seenSlots = ForgeSlotsStore.revision();
		seenState = ForgeDb.state();
		ForgeCatalog c = ForgeDb.get();
		if (c == null) {
			empty = add(new EmptyState(Icon.ANVIL, seenState == ForgeDb.State.FAILED ? "Forge data could not be loaded" : "Loading forge data", "One moment…", null));
			requestLayout();
			return;
		}
		long now = System.currentTimeMillis();
		ForgeSlots fs = ForgeSlotsStore.get();
		ForgePlanResult r = ForgePlanCache.result();
		int count = ForgeScheduleCache.slotCount();

		// the slots now
		Card slots = card("Slots");
		if (fs.slots().isEmpty()) {
			slots.add(new Label("Not read yet. Open the forge once, or show the Forges widget in your tab list - SkyForge then follows every slot.",
					Typo.Role.MUTED).wrap());
		}
		for (int n = 1; n <= count; n++) {
			ForgeSlots.Slot s = null;
			for (ForgeSlots.Slot x : fs.slots()) if (x.number() == n) s = x;
			slots.add(new SlotRow(c, n, s, now));
		}
		if (!fs.slots().isEmpty()) slots.add(new Label("Read " + MaterialsPage.ago(fs.slotsReadAt()) + ". Times run on by the clock.", Typo.Role.MUTED));

		ForgeScheduler.Schedule real = ForgeScheduleCache.real(), ideal = ForgeScheduleCache.ideal();
		if (r == null || r.empty() || real == null) {
			Card none = card("Plan");
			none.add(new Label("Pick a goal on the Planner page: SkyForge then says what goes into which slot and when everything is done.", Typo.Role.MUTED).wrap());
			requestLayout();
			return;
		}

		// start now
		Card start = card("Start now");
		List<ForgeScheduler.Run> nowRuns = real.startNow();
		for (ForgeScheduler.Run run : nowRuns) {
			ForgeItem it = c.item(run.item());
			if (it == null) continue;
			start.add(new ItemRow(it, "Slot " + run.slot() + ": " + it.name(),
					"ready " + ForgeFmt.when(run.end()) + " · " + why(r, run.item()), ForgeFmt.duration((run.end() - run.start()) / 1000)));
		}
		if (nowRuns.isEmpty()) {
			String why = real.freeNow() == 0 ? "Every slot is busy. The next one is free " + nextFree(fs, now) + "."
					: !real.missing().isEmpty() ? "Nothing can start: " + missingText(c, real.missing(), 2) + " missing."
							: "Nothing more to forge right now.";
			start.add(new Label(why, Typo.Role.MUTED).wrap());
		}
		int readyNow = fs.ready(now);
		if (readyNow > 0) start.add(new Label(readyNow + " slot" + (readyNow == 1 ? " is" : "s are") + " ready - collect first, it frees the slot.", Typo.Role.BODY)
				.color(Palette.theme().success()).wrap());

		// when is it done
		Card when = card("When is everything done");
		if (real.doneAt() > 0) when.add(new Label("With what you have: " + ForgeFmt.when(real.doneAt()) + " (in " + ForgeFmt.duration((real.doneAt() - now) / 1000) + ").",
				Typo.Role.BODY).wrap());
		else if (real.tooBig()) when.add(new Label("Too big to time exactly.", Typo.Role.BODY).wrap());
		else {
			when.add(new Label("With what you have, the forge runs until " + ForgeFmt.when(Math.max(now, real.forgeEnds())) + ", then it waits for "
					+ missingText(c, real.missing(), 3) + ".", Typo.Role.BODY).wrap());
		}
		if (ideal != null && ideal.doneAt() > 0 && real.doneAt() <= 0) {
			when.add(new Label("Once every material is there now: " + ForgeFmt.when(ideal.doneAt()) + " (" + ForgeFmt.duration((ideal.doneAt() - now) / 1000)
					+ " of forging with " + count + " slot" + (count == 1 ? "" : "s") + ").", Typo.Role.MUTED).wrap());
		}
		when.add(new Label("The part whose chain is longest goes in first, and no slot stays empty while something can start.", Typo.Role.MUTED).wrap());

		// the timeline
		Card line = card("The next days");
		List<ForgeScheduler.Run> shown = real.runs().isEmpty() && ideal != null ? ideal.runs() : real.runs();
		line.add(new ForgeTimeline(ForgeScheduleCache.slotsNow(fs, r.plan, now), shown, count, now));
		if (real.runs().isEmpty() && ideal != null && !ideal.runs().isEmpty()) line.add(new Label("Shown as if every material were there.", Typo.Role.MUTED));
		requestLayout();
	}

	private static String why(ForgePlanResult r, String id) {
		for (dev.skyforge.forge.ForgePlan.Step s : r.plan.order) if (s.id().equals(id)) return s.chain() > s.seconds() ? "the longest chain waits on it" : "the plan needs it";
		return "the plan needs it";
	}

	private static String nextFree(ForgeSlots fs, long now) {
		long t = fs.nextDone(now);
		return t > 0 ? ForgeFmt.when(t) : "soon";
	}

	private static String missingText(ForgeCatalog c, Map<String, Long> missing, int max) {
		List<String> parts = new ArrayList<>();
		for (Map.Entry<String, Long> e : missing.entrySet()) {
			if (parts.size() >= max) break;
			parts.add(String.format(Locale.ROOT, "%,d %s", e.getValue(), ForgeData.name(e.getKey())));
		}
		if (missing.size() > max) parts.add((missing.size() - max) + " more");
		return parts.isEmpty() ? "materials" : String.join(", ", parts);
	}

	private Card card(String title) {
		Card c = add(new Card(title));
		cards.add(c);
		return c;
	}

	@Override
	protected void layout() {
		if (empty != null) {
			empty.bounds(b);
			contentHeight = 0;
			return;
		}
		int y = b.y();
		for (Card card : cards) {
			int inner = b.w() - 2 * Ui.PAD;
			int h = 0;
			for (Widget k : card.children()) h += rowHeight(k, inner) + Ui.S4;
			card.bounds(new Rect(b.x(), y, b.w(), card.heightFor(Math.max(0, h - Ui.S4))));
			Rect body = card.body();
			int cy = body.y();
			for (Widget k : card.children()) {
				int kh = rowHeight(k, inner);
				boolean wide = k instanceof ItemRow || k instanceof SlotRow;
				k.bounds(wide ? new Rect(body.x() - Ui.S4, cy, body.w() + Ui.S8, kh) : new Rect(body.x(), cy, body.w(), kh));
				cy += kh + Ui.S4;
			}
			y += card.bounds().h() + Ui.GAP;
		}
		contentHeight = y - b.y();
	}

	private static int rowHeight(Widget k, int w) {
		if (k instanceof Label l) return l.heightFor(w);
		if (k instanceof ItemRow) return ItemRow.H;
		if (k instanceof SlotRow) return SlotRow.H;
		if (k instanceof ForgeTimeline t) return t.heightFor();
		return Ui.CONTROL_H;
	}

	@Override
	public void render(Ctx x) {
		if (ForgeScheduleCache.version() != seenSchedule || ForgeSlotsStore.revision() != seenSlots || ForgeDb.state() != seenState) rebuild();
		renderChildren(x);
	}

	@Override
	public void shown() {
		rebuild();
	}

	/** One slot: its number, the part's picture and name, time left or ready, and how far the run is. */
	private final class SlotRow extends Panel {
		static final int H = 30;
		private final ForgeItem item;
		private final String title, status;
		private final int color;
		private final ProgressBar bar;
		private String t1 = "", t2 = "";

		SlotRow(ForgeCatalog c, int n, ForgeSlots.Slot s, long now) {
			this.item = s == null || s.itemId().isEmpty() ? null : c.item(s.itemId());
			if (s == null) {
				title = n + ".  free";
				status = "not read";
				color = Palette.text2();
				bar = null;
			} else if (s.empty()) {
				title = n + ".  empty";
				status = "free now";
				color = Palette.text2();
				bar = null;
			} else if (s.ready(now)) {
				title = n + ".  " + (s.item().isEmpty() ? "?" : s.item());
				status = "ready - collect it";
				color = Palette.theme().success();
				bar = add(new ProgressBar(1f));
			} else {
				title = n + ".  " + (s.item().isEmpty() ? "?" : s.item());
				long left = s.secondsLeft(now);
				status = left >= 0 ? ForgeFmt.duration(left) + " left · ready " + ForgeFmt.when(s.doneAt()) : "running";
				color = Palette.text2();
				ForgeData.Recipe rec = item == null ? null : ForgeData.recipe(item.id());
				int qf = dev.skyforge.config.ForgePlanStore.active().quickForge;
				long total = rec != null && rec.forge() ? Math.round(rec.seconds() * (100 - qf) / 100.0) : 0;
				bar = total > 0 && left >= 0 ? add(new ProgressBar(Math.max(0f, Math.min(1f, 1f - left / (float) total)))) : null;
			}
			if (item != null) tooltip = "Open the item";
		}

		@Override
		public boolean mouseDown(Ctx x, double mx, double my, int button) {
			if (item == null || button != 0) return false;
			nav.open(DashboardPage.ITEM, item.id());
			return true;
		}

		@Override
		public boolean interactive() {
			return item != null;
		}

		@Override
		protected void layout() {
			t1 = Typo.fit(title, b.w() - 28 - 140, Typo.Role.BODY);
			t2 = Typo.fit(status, b.w() - 28, Typo.Role.MUTED);
			if (bar != null) bar.bounds(new Rect(b.right() - 130, b.y() + 7, 124, ProgressBar.H));
		}

		@Override
		public void render(Ctx x) {
			if (item != null) ItemIcon.draw(x, item, new Rect(b.x() + 4, b.y() + 7, 16, 16));
			else x.c.icon(Icon.ANVIL, b.x() + 7.5f, b.y() + 10.5f, 1, Palette.text3());
			x.c.text(t1, b.x() + 28, b.y() + 5, Typo.Role.BODY, Palette.text1());
			x.c.text(t2, b.x() + 28, b.y() + 17, Typo.Role.MUTED, color);
			renderChildren(x);
		}
	}
}
