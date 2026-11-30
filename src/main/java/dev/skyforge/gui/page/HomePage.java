package dev.skyforge.gui.page;

import dev.skyforge.config.ForgePlanStore;
import dev.skyforge.forge.ForgeCatalog;
import dev.skyforge.forge.ForgeDb;
import dev.skyforge.forge.ForgeItem;
import dev.skyforge.forgeplan.ForgeGoal;
import dev.skyforge.forgeplan.ForgePlanResult;
import dev.skyforge.forgeplan.ForgeProfile;
import dev.skyforge.forgeplan.ForgeTemplates;
import dev.skyforge.gui.DashboardPage;
import dev.skyforge.gui.ForgePlanCache;
import dev.skyforge.gui.Nav;
import dev.skyforge.ui.Icon;
import dev.skyforge.ui.Palette;
import dev.skyforge.ui.Rect;
import dev.skyforge.ui.Typo;
import dev.skyforge.ui.Ui;
import dev.skyforge.ui.widget.Button;
import dev.skyforge.ui.widget.Card;
import dev.skyforge.ui.widget.Ctx;
import dev.skyforge.ui.widget.EmptyState;
import dev.skyforge.ui.widget.Label;
import dev.skyforge.ui.widget.ProgressBar;
import dev.skyforge.ui.widget.Widget;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Home: the active plan at a glance (how far, how long), the next three steps, the forge slots, and what was read from the game.
 * Without a goal: "Pick a goal" with three templates. Built anew only when the plan changes.
 */
public final class HomePage extends Page {
	private final Nav nav;
	private final List<Card> cards = new ArrayList<>();
	private final List<Button> starters = new ArrayList<>();
	private EmptyState empty;
	private int seenVersion = -1, seenRevision = -1, seenForge = -1;
	private long builtAt;
	private int seenSchedule = -1, seenTasks = -1;
	private ForgeDb.State seenState;

	public HomePage(Ctx ctx, Nav nav) {
		super(ctx);
		this.nav = nav;
		rebuild();
	}

	@Override
	public String subtitle() {
		return ForgePlanStore.active().name;
	}

	private void rebuild() {
		children.clear();
		cards.clear();
		starters.clear();
		empty = null;
		seenVersion = ForgePlanCache.version();
		seenRevision = ForgePlanStore.revision();
		seenForge = dev.skyforge.config.ForgeSlotsStore.revision();
		builtAt = System.currentTimeMillis();
		seenSchedule = dev.skyforge.gui.ForgeScheduleCache.version();
		seenTasks = dev.skyforge.gui.TasksCache.version();
		seenState = ForgeDb.state();
		ForgeCatalog c = ForgeDb.get();
		if (c == null) {
			empty = add(new EmptyState(Icon.ANVIL, seenState == ForgeDb.State.FAILED ? "Forge data could not be loaded" : "Loading forge data",
					"One moment…", null));
			requestLayout();
			return;
		}
		ForgeProfile p = ForgePlanStore.active();
		ForgePlanResult r = ForgePlanCache.result();
		if (p.goals.isEmpty() || r == null || r.empty()) {
			empty = add(new EmptyState(Icon.TARGET, "Pick a goal",
					"Say what you want to make. SkyForge works out every part, the materials, the forge time and the order - no Bazaar needed.", null));
			for (ForgeTemplates.Template t : ForgeTemplates.starters()) {
				Button b = new Button(t.name(), Button.Style.TINTED);
				b.tooltip = t.about();
				b.onClick(() -> {
					for (ForgeGoal g : t.make()) ForgePlanStore.active().goals.add(g);
					ForgePlanStore.changed();
					nav.open(DashboardPage.PLANNER, null);
				});
				starters.add(add(b));
			}
			Button other = new Button("Something else…", Button.Style.PLAIN).icon(Icon.SEARCH);
			other.onClick(() -> nav.open(DashboardPage.PLANNER, null));
			starters.add(add(other));
			requestLayout();
			return;
		}

		// the plan
		Card plan = card(p.name);
		List<String> names = new ArrayList<>();
		for (ForgeGoal g : p.activeGoals()) names.add(g.label(c));
		plan.add(new Label(String.join(", ", names), Typo.Role.BODY).wrap());
		ProgressBar bar = plan.add(new ProgressBar(r.totalProgress));
		bar.tooltip = Math.round(r.totalProgress * 100) + " % of the materials";
		String time = r.complete ? "Everything is made." : r.estimateSeconds >= 0
				? Math.round(r.totalProgress * 100) + " % · about " + ForgeFmt.duration(r.estimateSeconds) + " of forging left once the materials are there"
				: Math.round(r.totalProgress * 100) + " % · too big to time exactly";
		plan.add(new Label(time, Typo.Role.MUTED).wrap());
		Button open = new Button("Open the plan", Button.Style.TINTED).icon(Icon.TARGET);
		open.onClick(() -> nav.open(DashboardPage.PLANNER, null));
		plan.add(open);

		// the next steps
		Card next = card("Next");
		int n = 0;
		for (dev.skyforge.tasks.TaskEngine.Task t : dev.skyforge.gui.TasksCache.tasks()) {
			if (t.kind() == dev.skyforge.tasks.TaskEngine.Kind.WAIT) continue;
			if (n++ >= 3) break;
			next.add(new Label(n + ".  " + t.title(), Typo.Role.BODY).wrap());
			next.add(new Label("     " + t.detail(), Typo.Role.MUTED).wrap());
		}
		if (n == 0) next.add(new Label("Nothing to do right now - the forge is working.", Typo.Role.MUTED).wrap());
		Button tb = new Button("Tasks", Button.Style.PLAIN).icon(Icon.CLOCK);
		tb.onClick(() -> nav.open(DashboardPage.TASKS, null));
		next.add(tb);

		// the forge
		Card forge = card("Forge");
		forge.add(new Label(p.slots + " slot" + (p.slots == 1 ? "" : "s") + (p.quickForge > 0 ? " · Quick Forge " + p.quickForge + " %" : "")
				+ (p.fromGame ? " · read from the game" : " · set by hand"), Typo.Role.BODY).wrap());
		dev.skyforge.slots.ForgeSlots fs = dev.skyforge.config.ForgeSlotsStore.get();
		long now = System.currentTimeMillis();
		if (fs.slots().isEmpty()) {
			forge.add(new Label("Open the forge once (or show the Forges widget in your tab list) - SkyForge then knows what runs and when it is done.",
					Typo.Role.MUTED).wrap());
		} else {
			for (dev.skyforge.slots.ForgeSlots.Slot sl : fs.slots()) {
				String what = sl.empty() ? "empty" : sl.item().isEmpty() ? "?" : sl.item();
				String when = sl.ready(now) ? "ready" : sl.secondsLeft(now) > 0 ? ForgeFmt.duration(sl.secondsLeft(now)) : sl.empty() ? "" : "running";
				Label l = new Label(sl.number() + ".  " + what + (when.isEmpty() ? "" : "  ·  " + when), Typo.Role.BODY).wrap();
				if (sl.ready(now)) l.color(Palette.theme().success());
				else if (sl.empty()) l.color(Palette.text2());
				forge.add(l);
			}
			forge.add(new Label("Read " + MaterialsPage.ago(fs.slotsReadAt()), Typo.Role.MUTED));
		}
		dev.skyforge.forgeplan.ForgeScheduler.Schedule sch = dev.skyforge.gui.ForgeScheduleCache.real();
		if (sch != null) {
			List<dev.skyforge.forgeplan.ForgeScheduler.Run> go = sch.startNow();
			if (!go.isEmpty()) {
				List<String> names2 = new ArrayList<>();
				for (dev.skyforge.forgeplan.ForgeScheduler.Run run : go) names2.add("slot " + run.slot() + ": " + dev.skyforge.forge.ForgeData.name(run.item()));
				forge.add(new Label("Start now - " + String.join(", ", names2), Typo.Role.BODY).color(Palette.accentText()).wrap());
			}
			if (sch.doneAt() > 0) forge.add(new Label("Everything done " + ForgeFmt.when(sch.doneAt()), Typo.Role.MUTED));
		}
		Button fb = new Button("Forge", Button.Style.PLAIN).icon(Icon.ANVIL);
		fb.onClick(() -> nav.open(DashboardPage.FORGE, null));
		forge.add(fb);

		// what was read
		Card read = card("From the game");
		List<dev.skyforge.stock.StockBook.Source> src = dev.skyforge.config.ForgeStockStore.book().sources();
		if (src.isEmpty()) {
			read.add(new Label("Nothing read yet. Open your sacks, Ender Chest and backpacks once in SkyBlock - SkyForge remembers them.",
					Typo.Role.MUTED).wrap());
		} else {
			List<String> parts = new ArrayList<>();
			for (dev.skyforge.stock.StockBook.Source s : src) {
				if (parts.size() >= 4) break;
				parts.add(s.label + " " + MaterialsPage.ago(s.readAt));
			}
			read.add(new Label(String.join(" · ", parts) + (src.size() > 4 ? " · +" + (src.size() - 4) + " more" : ""), Typo.Role.BODY).wrap());
			Button mat = new Button("Materials", Button.Style.PLAIN).icon(Icon.LIST);
			mat.onClick(() -> nav.open(DashboardPage.MATERIALS, null));
			read.add(mat);
		}
		requestLayout();
	}

	private Card card(String title) {
		Card c = add(new Card(title));
		cards.add(c);
		return c;
	}

	@Override
	protected void layout() {
		if (empty != null) {
			if (starters.isEmpty()) {
				empty.bounds(b);
				contentHeight = 0;
				return;
			}
			empty.bounds(new Rect(b.x(), b.y(), b.w(), 200));
			int y = b.y() + 200;
			for (Widget bt : starters) {
				int w = bt.preferredWidth();
				bt.bounds(new Rect(b.x() + (b.w() - w) / 2, y, w, Ui.CONTROL_H));
				y += Ui.CONTROL_H + Ui.S8;
			}
			contentHeight = y - b.y();
			return;
		}
		boolean two = b.w() >= 520;
		int colW = two ? (b.w() - Ui.GAP) / 2 : b.w();
		int[] colY = {b.y(), b.y()};
		for (int i = 0; i < cards.size(); i++) {
			Card card = cards.get(i);
			int col = two ? i % 2 : 0;
			int x = b.x() + col * (colW + Ui.GAP);
			int inner = colW - 2 * Ui.PAD;
			int h = 0;
			for (Widget k : card.children()) h += rowHeight(k, inner) + Ui.S4;
			card.bounds(new Rect(x, colY[col], colW, card.heightFor(Math.max(0, h - Ui.S4))));
			Rect body = card.body();
			int cy = body.y();
			for (Widget k : card.children()) {
				int kh = rowHeight(k, inner);
				int kw = k instanceof Button bt ? Math.min(body.w(), bt.preferredWidth()) : body.w();
				k.bounds(new Rect(body.x(), cy, kw, kh));
				cy += kh + Ui.S4;
			}
			colY[col] += card.bounds().h() + Ui.GAP;
		}
		contentHeight = Math.max(colY[0], colY[1]) - b.y();
	}

	private static int rowHeight(Widget k, int w) {
		if (k instanceof Label l) return l.heightFor(w);
		if (k instanceof ProgressBar) return ProgressBar.H + 2;
		return Ui.CONTROL_H;
	}

	@Override
	public void render(Ctx x) {
		boolean fresh = ForgePlanCache.poll();
		if (fresh || ForgePlanCache.version() != seenVersion || ForgePlanStore.revision() != seenRevision || ForgeDb.state() != seenState
				|| dev.skyforge.config.ForgeSlotsStore.revision() != seenForge || dev.skyforge.gui.ForgeScheduleCache.version() != seenSchedule || dev.skyforge.gui.TasksCache.version() != seenTasks || System.currentTimeMillis() - builtAt > 30_000) rebuild();
		renderChildren(x);
	}

	@Override
	public void shown() {
		rebuild();
	}
}
