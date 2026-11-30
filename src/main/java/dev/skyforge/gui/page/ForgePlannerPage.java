package dev.skyforge.gui.page;

import dev.skyforge.config.ForgePlanStore;
import dev.skyforge.config.ForgeStockStore;
import dev.skyforge.forge.ForgeCatalog;
import dev.skyforge.forge.ForgeData;
import dev.skyforge.forge.ForgeDb;
import dev.skyforge.forge.ForgeItem;
import dev.skyforge.forge.ForgePlan;
import dev.skyforge.forge.ForgeQuery;
import dev.skyforge.forgeplan.ForgeActions;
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
import dev.skyforge.ui.overlay.InputDialog;
import dev.skyforge.ui.overlay.MenuOverlay;
import dev.skyforge.ui.widget.Button;
import dev.skyforge.ui.widget.Card;
import dev.skyforge.ui.widget.Ctx;
import dev.skyforge.ui.widget.Dropdown;
import dev.skyforge.ui.widget.EmptyState;
import dev.skyforge.ui.widget.IconButton;
import dev.skyforge.ui.widget.ItemIcon;
import dev.skyforge.ui.widget.Label;
import dev.skyforge.ui.widget.Panel;
import dev.skyforge.ui.widget.ProgressBar;
import dev.skyforge.ui.widget.SettingRow;
import dev.skyforge.ui.widget.Stepper;
import dev.skyforge.ui.widget.Tabs;
import dev.skyforge.ui.widget.Widget;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The page "Planner" for the forge (like the shard planner): on the left the plan profile and its goals as cards with progress and
 * "Add goal"; on the right the tabs Overview (summary, next steps with "Done", slots and Quick Forge), Tree (the recipe tree, folding
 * open, parts kept whole), Materials (raw materials and parts, have / need, set by hand) and Steps (every forge and craft run, bottom
 * up). The plan is worked out by {@link ForgePlanCache} only when something changed.
 */
public final class ForgePlannerPage extends Page {
	private static final String[] TABS = {"Overview", "Tree", "Materials", "Steps"};
	private final Nav nav;
	private final Tabs tabs;
	private static int tab;
	private final Button addGoal = new Button("Add goal", Button.Style.FILLED).icon(Icon.PLUS);
	private final IconButton profileMenu = new IconButton(Icon.SLIDERS, "Plan profiles");
	private Dropdown profiles;
	private final List<GoalCard> goalCards = new ArrayList<>();
	private final List<Widget> right = new ArrayList<>();
	private final List<Button> starters = new ArrayList<>();
	private int seenVersion = -1, seenRevision = -1;
	private ForgeDb.State shownState;

	public ForgePlannerPage(Ctx ctx, Nav nav) {
		super(ctx);
		this.nav = nav;
		tabs = new Tabs(TABS, tab, i -> {
			tab = i;
			rebuild();
		});
		addGoal.onClick(this::openAddGoal);
		profileMenu.onClick(this::openProfileMenu);
		rebuild();
	}

	@Override
	public String title() {
		return "Planner";
	}

	@Override
	public String subtitle() {
		return ForgePlanStore.active().name;
	}

	/** A goal into the active profile (also from the item page). */
	public static void addGoalToActive(ForgeGoal g) {
		ForgePlanStore.active().goals.add(g);
		ForgePlanStore.changed();
	}

	// ------------------------------------------------------------------ dialogs and menus

	private void openAddGoal() {
		List<MenuOverlay.Item> items = new ArrayList<>();
		items.add(MenuOverlay.Item.of("Search an item…", Icon.SEARCH, false, this::askItem));
		items.add(MenuOverlay.Item.separator());
		for (ForgeTemplates.Template t : ForgeTemplates.all()) {
			items.add(MenuOverlay.Item.of(t.name(), Icon.TARGET, false, () -> {
				for (ForgeGoal g : t.make()) ForgePlanStore.active().goals.add(g);
				ForgePlanStore.changed();
				ctx.overlays.toast("\"" + t.name() + "\" added", Icon.CHECK, Palette.Status.SUCCESS);
			}));
		}
		ctx.overlays.open(new MenuOverlay(addGoal.bounds(), items, null));
	}

	private void askItem() {
		ctx.overlays.open(new InputDialog("Add a goal", "An item: name, ID or what players call it (dr-x655), then the amount after a space if more than one", "",
				v -> {
					ForgeCatalog c = ForgeDb.get();
					if (c == null || v.isBlank()) return;
					String text = v.strip();
					long amount = 1;
					int sp = text.lastIndexOf(' ');
					if (sp > 0) {
						try {
							amount = Math.max(1, Long.parseLong(text.substring(sp + 1)));
							text = text.substring(0, sp);
						} catch (NumberFormatException ignored) {
						}
					}
					List<ForgeItem> found = ForgeQuery.search(c, text, 1);
					if (found.isEmpty() || found.get(0).raw()) {
						ctx.overlays.toast("No forge item matches \"" + text + "\"", Icon.SEARCH, Palette.Status.WARNING);
						return;
					}
					addGoalToActive(ForgeGoal.of(found.get(0).id(), amount));
					ctx.overlays.toast(found.get(0).name() + " added", Icon.CHECK, Palette.Status.SUCCESS);
				}).maxLength(48));
	}

	private void openProfileMenu() {
		ForgeProfile p = ForgePlanStore.active();
		List<MenuOverlay.Item> items = new ArrayList<>();
		items.add(MenuOverlay.Item.of("New plan…", Icon.PLUS, false, () -> ctx.overlays.open(new InputDialog("New plan", "Its name", "", v -> ForgePlanStore.create(v)))));
		items.add(MenuOverlay.Item.of("Duplicate", Icon.PLUS, false, () -> ForgePlanStore.duplicate(p)));
		items.add(MenuOverlay.Item.of("Rename…", Icon.SLIDERS, false,
				() -> ctx.overlays.open(new InputDialog("Rename plan", "Its new name", p.name, v -> ForgePlanStore.rename(p, v)))));
		if (ForgePlanStore.all().size() > 1) {
			items.add(MenuOverlay.Item.separator());
			items.add(MenuOverlay.Item.action("Delete this plan", Icon.CROSS, () -> ForgePlanStore.delete(p)));
		}
		ctx.overlays.open(new MenuOverlay(profileMenu.bounds(), items, null));
	}

	// ------------------------------------------------------------------ building

	private void rebuild() {
		children.clear();
		goalCards.clear();
		right.clear();
		starters.clear();
		shownState = ForgeDb.state();
		seenRevision = ForgePlanStore.revision();
		seenVersion = ForgePlanCache.version();
		ForgeCatalog c = ForgeDb.get();
		if (c == null) {
			add(new EmptyState(Icon.TARGET, shownState == ForgeDb.State.FAILED ? "Forge data could not be loaded" : "Loading forge data", "One moment…", null));
			requestLayout();
			return;
		}
		List<ForgeProfile> all = ForgePlanStore.all();
		String[] names = new String[all.size()];
		for (int i = 0; i < names.length; i++) names[i] = all.get(i).name;
		profiles = add(new Dropdown(names, Math.max(0, all.indexOf(ForgePlanStore.active())), i -> ForgePlanStore.switchTo(ForgePlanStore.all().get(i))));
		add(profileMenu);
		ForgeProfile p = ForgePlanStore.active();
		ForgePlanResult r = ForgePlanCache.result();
		if (p.goals.isEmpty()) {
			add(new EmptyState(Icon.TARGET, "Pick a goal", "Say what you want to make. SkyForge works out every part, the materials, the forge time and the order.",
					null));
			for (ForgeTemplates.Template t : ForgeTemplates.starters()) {
				Button b = new Button(t.name(), Button.Style.TINTED);
				b.tooltip = t.about();
				b.onClick(() -> {
					for (ForgeGoal g : t.make()) ForgePlanStore.active().goals.add(g);
					ForgePlanStore.changed();
				});
				starters.add(add(b));
			}
			add(addGoal);
			requestLayout();
			return;
		}
		for (ForgeGoal g : p.goals) goalCards.add(add(new GoalCard(g, r, c)));
		add(addGoal);
		add(tabs);
		if (r == null || r.empty()) {
			right.add(add(new EmptyState(Icon.TARGET, "Nothing to plan", r == null ? "Working out your plan." : "Every goal is paused or unknown.", null)));
		} else {
			switch (tab) {
				case 0 -> overview(c, p, r);
				case 1 -> tree(c, p, r);
				case 2 -> materials(c, r);
				default -> steps(c, r);
			}
		}
		requestLayout();
	}

	private Card card(String title) {
		Card c = new Card(title);
		right.add(add(c));
		return c;
	}

	private void overview(ForgeCatalog c, ForgeProfile p, ForgePlanResult r) {
		Card sum = card("Summary");
		String time = r.complete ? "Everything is made." : r.estimateSeconds >= 0
				? "About " + ForgeFmt.duration(r.estimateSeconds) + " of forging with " + p.slots + " slot" + (p.slots == 1 ? "" : "s")
						+ (p.quickForge > 0 ? " and Quick Forge " + p.quickForge + " %" : "") + ", once every material is there."
				: "Too big to time exactly.";
		sum.add(new Label(time, Typo.Role.BODY).wrap());
		ProgressBar bar = sum.add(new ProgressBar(r.totalProgress));
		bar.tooltip = Math.round(r.totalProgress * 100) + " % of the materials";
		sum.add(new Label(Math.round(r.totalProgress * 100) + " % done, counted by the materials (finished parts count as the materials in them). In one slot "
				+ ForgeFmt.duration(r.forgeSeconds) + "; the longest chain alone " + ForgeFmt.duration(r.chainSeconds) + ".", Typo.Role.MUTED).wrap());
		for (String w : r.warnings) sum.add(new Label(w, Typo.Role.MUTED).color(Palette.theme().warning()).wrap());

		Card next = card("Next steps");
		int i = 1;
		for (ForgePlanResult.NextStep s : r.nextSteps) next.add(new StepRow(c, i++, s));
		if (r.nextSteps.isEmpty()) next.add(new Label("Nothing left to do. Well done!", Typo.Role.MUTED));

		Card set = card("Forge");
		dev.skyforge.slots.ForgeSlots fs = dev.skyforge.config.ForgeSlotsStore.get();
		String read = (fs.count() > 0 ? fs.count() + " slot" + (fs.count() == 1 ? "" : "s") + " (" + MaterialsPage.ago(fs.slotsReadAt()) + ")" : "slots not read yet")
				+ " · " + (fs.quickForge() >= 0 ? "Quick Forge " + ForgeFmt.pct(fs.quickForge()) + " (" + MaterialsPage.ago(fs.quickForgeReadAt()) + ")"
						: "Quick Forge not read yet");
		set.add(new SettingRow("Use the game's values", "Read: " + read + ". Open the forge and the Heart of the Mountain once to read them",
				new dev.skyforge.ui.widget.Toggle(p.fromGame, v -> {
					p.fromGame = v;
					ForgePlanCache.forgeChanged();
					ForgePlanStore.changed();
				})));
		set.add(new SettingRow("Forge slots", "How many slots your forge has. Changing it by hand stops using the game's values",
				new Stepper(1, 7, p.slots, v -> {
					p.slots = v;
					p.fromGame = false;
					ForgePlanStore.changed();
				})));
		set.add(new SettingRow("Quick Forge", "Percent off every forge time (the Heart of the Mountain perk)", new Stepper(0, 30, p.quickForge, v -> {
			p.quickForge = v;
			p.fromGame = false;
			ForgePlanStore.changed();
		})));
	}

	private void tree(ForgeCatalog c, ForgeProfile p, ForgePlanResult r) {
		Card t = card("Recipe tree");
		t.add(new Label("Fold open with the arrows. Keep a part whole when you get it elsewhere: it is not broken into its materials then.", Typo.Role.MUTED).wrap());
		t.add(new ForgeTree(c, r.plan, p.keptWhole, id -> nav.open(DashboardPage.ITEM, id), id -> {
			if (!p.keptWhole.remove(id)) p.keptWhole.add(id);
			ForgePlanStore.changed();
		}, this::requestLayout));
	}

	private void materials(ForgeCatalog c, ForgePlanResult r) {
		Card raw = card("Raw materials");
		raw.add(new Label("What the plan needs to be collected. SkyForge reads your sacks, inventory and storage; click a row to set a count by hand.", Typo.Role.MUTED).wrap());
		for (ForgePlan.Line l : r.plan.raws) {
			if (ForgeData.COINS.equals(l.id)) {
				raw.add(new Label(String.format(Locale.ROOT, "Coins: %,d", l.need), Typo.Role.MUTED));
				continue;
			}
			ForgeItem it = c.item(l.id);
			if (it != null) raw.add(materialRow(it, l));
		}
		if (!r.plan.parts.isEmpty()) {
			Card parts = card("Parts on the way");
			parts.add(new Label("Finished parts you have are taken off and not broken down.", Typo.Role.MUTED).wrap());
			for (ForgePlan.Line l : r.plan.parts) {
				ForgeItem it = c.item(l.id);
				if (it != null) parts.add(materialRow(it, l));
			}
		}
	}

	private ItemRow materialRow(ForgeItem it, ForgePlan.Line l) {
		long have = ForgeStockStore.count(it.id());
		String value = l.missing() == 0 ? "✔ " + ForgeFmt.amount(l.need) : ForgeFmt.amount(have) + " / " + ForgeFmt.amount(l.fullNeed());
		ItemRow row = new ItemRow(it, it.name(), l.missing() == 0 ? "done" : ForgeFmt.amount(l.missing()) + " missing", value);
		row.onClick(() -> ctx.overlays.open(new InputDialog("How many " + it.name() + "?", "What you have now", String.valueOf(have), v -> {
			try {
				ForgeStockStore.set(it.id(), Math.max(0, Long.parseLong(v.strip().replace(",", ""))));
			} catch (NumberFormatException ignored) {
			}
		})));
		return row;
	}

	private void steps(ForgeCatalog c, ForgePlanResult r) {
		Card s = card("Every step, bottom up");
		s.add(new Label("Forge and craft in this order. \"Done\" takes what it used from what you have and adds what it made.", Typo.Role.MUTED).wrap());
		for (ForgePlan.Step st : r.plan.order) s.add(new RunRow(c, st));
	}

	// ------------------------------------------------------------------ layout

	@Override
	protected void layout() {
		if (ForgeDb.get() == null) {
			for (Widget w : children) w.bounds(b);
			contentHeight = 0;
			return;
		}
		boolean two = b.w() >= 560;
		int lw = two ? Math.min(240, b.w() / 3) : b.w();
		int rx = two ? b.x() + lw + Ui.GAP : b.x();
		int rw = two ? b.w() - lw - Ui.GAP : b.w();
		int ly = b.y();
		profiles.bounds(new Rect(b.x(), ly, lw - Ui.CONTROL_H - Ui.S4, Ui.CONTROL_H));
		profileMenu.bounds(new Rect(b.x() + lw - Ui.CONTROL_H, ly, Ui.CONTROL_H, Ui.CONTROL_H));
		ly += Ui.CONTROL_H + Ui.S8;
		if (ForgePlanStore.active().goals.isEmpty()) {
			EmptyState es = null;
			for (Widget w : children) if (w instanceof EmptyState e) es = e;
			if (es != null) es.bounds(new Rect(b.x(), ly, b.w(), 200));
			int y = ly + 200;
			for (Widget bt : starters) {
				int w = bt.preferredWidth();
				bt.bounds(new Rect(b.x() + (b.w() - w) / 2, y, w, Ui.CONTROL_H));
				y += Ui.CONTROL_H + Ui.S8;
			}
			int w = addGoal.preferredWidth();
			addGoal.bounds(new Rect(b.x() + (b.w() - w) / 2, y + Ui.S8, w, Ui.CONTROL_H));
			contentHeight = y + Ui.S8 + Ui.CONTROL_H - b.y();
			return;
		}
		for (GoalCard gc : goalCards) {
			gc.bounds(new Rect(b.x(), ly, lw, GoalCard.H));
			ly += GoalCard.H + Ui.S8;
		}
		addGoal.bounds(new Rect(b.x(), ly, lw, Ui.CONTROL_H));
		ly += Ui.CONTROL_H + Ui.GAP;
		int ry = two ? b.y() : ly;
		tabs.bounds(new Rect(rx, ry, rw, Tabs.H));
		ry += Tabs.H + Ui.GAP;
		for (Widget w : right) {
			if (w instanceof Card card) {
				int inner = rw - 2 * Ui.PAD;
				int h = 0;
				for (Widget k : card.children()) h += rowHeight(k, inner) + Ui.S4;
				card.bounds(new Rect(rx, ry, rw, card.heightFor(Math.max(0, h - Ui.S4))));
				Rect body = card.body();
				int cy = body.y();
				for (Widget k : card.children()) {
					int kh = rowHeight(k, inner);
					boolean wide = k instanceof ItemRow || k instanceof StepRow || k instanceof RunRow || k instanceof ForgeTree;
					k.bounds(wide ? new Rect(body.x() - Ui.S4, cy, body.w() + Ui.S8, kh) : new Rect(body.x(), cy, body.w(), kh));
					cy += kh + Ui.S4;
				}
				ry += card.bounds().h() + Ui.GAP;
			} else {
				w.bounds(new Rect(rx, ry, rw, 180));
				ry += 180 + Ui.GAP;
			}
		}
		contentHeight = Math.max(ly, ry) - b.y();
	}

	private static int rowHeight(Widget k, int w) {
		if (k instanceof Label l) return l.heightFor(w);
		if (k instanceof ProgressBar) return ProgressBar.H + 2;
		if (k instanceof SettingRow sr) return sr.height();
		if (k instanceof ItemRow) return ItemRow.H;
		if (k instanceof StepRow || k instanceof RunRow) return 28;
		if (k instanceof ForgeTree t) return t.heightFor();
		return Ui.CONTROL_H;
	}

	@Override
	public void render(Ctx x) {
		boolean fresh = ForgePlanCache.poll();
		if (ForgeDb.state() != shownState || ForgePlanStore.revision() != seenRevision || ForgePlanCache.version() != seenVersion || fresh) rebuild();
		renderChildren(x);
	}

	@Override
	public void shown() {
		rebuild();
	}

	// ------------------------------------------------------------------ cards and rows

	/** A goal as a card: its picture and name, progress, a menu (amount, pause, order, open, delete). */
	private final class GoalCard extends Panel {
		static final int H = 54;
		private final ForgeGoal goal;
		private final ForgeItem item;
		private final IconButton menu = new IconButton(Icon.SLIDERS, "Goal options");
		private final ProgressBar bar;
		private String label = "", pct = "";

		GoalCard(ForgeGoal goal, ForgePlanResult r, ForgeCatalog c) {
			this.goal = goal;
			this.item = c.item(goal.item);
			float p = r == null ? 0 : r.goalProgress.getOrDefault(goal.id, 0f);
			bar = add(new ProgressBar(p));
			boolean done = ForgeStockStore.count(goal.item) >= goal.amount;
			pct = (done ? "Done" : Math.round(p * 100) + " %") + (goal.paused ? " · paused" : "") + (goal.onHud && !goal.paused ? " · on HUD" : "");
			add(menu);
			menu.onClick(this::openMenu);
		}

		@Override
		protected void layout() {
			ForgeCatalog c = ForgeDb.get();
			label = c == null ? "" : Typo.fit(goal.label(c), b.w() - 2 * Ui.S12 - Ui.CONTROL_H - 22, Typo.Role.BODY);
			menu.bounds(new Rect(b.right() - Ui.S8 - Ui.CONTROL_H, b.y() + 6, Ui.CONTROL_H, Ui.CONTROL_H));
			bar.bounds(new Rect(b.x() + Ui.S12, b.bottom() - 14, b.w() - 2 * Ui.S12, ProgressBar.H));
		}

		private void openMenu() {
			ForgeProfile p = ForgePlanStore.active();
			List<MenuOverlay.Item> items = new ArrayList<>();
			items.add(MenuOverlay.Item.of("Change amount… (" + goal.amount + ")", Icon.SLIDERS, false, () -> ctx.overlays.open(new InputDialog("Amount",
					"How many to make", String.valueOf(goal.amount), v -> {
						try {
							goal.amount = Math.max(1, Long.parseLong(v.strip()));
						} catch (NumberFormatException ignored) {
						}
						ForgePlanStore.changed();
					}))));
			items.add(MenuOverlay.Item.of("Open item page", Icon.CHEVRON_RIGHT, false, () -> nav.open(DashboardPage.ITEM, goal.item)));
			items.add(MenuOverlay.Item.of(goal.onHud ? "Hide from HUD" : "Show on HUD", Icon.PIN, goal.onHud, () -> {
				goal.onHud = !goal.onHud;
				ForgePlanStore.changed();
			}));
			items.add(MenuOverlay.Item.of(goal.paused ? "Resume" : "Pause", Icon.CHECK, false, () -> {
				goal.paused = !goal.paused;
				ForgePlanStore.changed();
			}));
			int i = p.goals.indexOf(goal);
			if (i > 0) items.add(MenuOverlay.Item.of("Move up (comes first)", Icon.CHEVRON_LEFT, false, () -> {
				p.goals.remove(goal);
				p.goals.add(i - 1, goal);
				ForgePlanStore.changed();
			}));
			if (i < p.goals.size() - 1) items.add(MenuOverlay.Item.of("Move down", Icon.CHEVRON_DOWN, false, () -> {
				p.goals.remove(goal);
				p.goals.add(i + 1, goal);
				ForgePlanStore.changed();
			}));
			items.add(MenuOverlay.Item.separator());
			items.add(MenuOverlay.Item.action("Delete goal", Icon.CROSS, () -> {
				p.goals.remove(goal);
				ForgePlanStore.changed();
			}));
			ctx.overlays.open(new MenuOverlay(menu.bounds(), items, null));
		}

		@Override
		public void render(Ctx x) {
			x.c.pushAlpha(goal.paused ? 0.55f : 1f);
			x.c.card(b, Palette.surface());
			if (item != null) ItemIcon.draw(x, item, new Rect(b.x() + Ui.S12, b.y() + 9, 16, 16));
			x.c.text(label, b.x() + Ui.S12 + 22, b.y() + 12, Typo.Role.BODY, Palette.text1());
			x.c.text(pct, b.x() + Ui.S12 + 22, b.y() + 26, Typo.Role.MUTED, Palette.text2());
			renderChildren(x);
			x.c.popAlpha();
		}
	}

	/** A next step: number, picture, what to do and why; forge and craft steps get "Done". */
	private final class StepRow extends Panel {
		private final ForgePlanResult.NextStep step;
		private final ForgeItem item;
		private final Button done = new Button("Done", Button.Style.TINTED);
		private final String title, detail;
		private String t1 = "", t2 = "";

		StepRow(ForgeCatalog c, int n, ForgePlanResult.NextStep step) {
			this.step = step;
			this.item = step.item() == null ? null : c.item(step.item());
			String name = item != null ? item.name() : "";
			title = n + ". " + switch (step.kind()) {
				case FORGE_NOW -> "Forge " + (step.amount() > 1 ? step.amount() + " × " : "") + name + " (" + ForgeFmt.duration(step.seconds()) + ")";
				case CRAFT_NOW -> "Craft " + (step.amount() > 1 ? step.amount() + " × " : "") + name;
				case COLLECT -> "Collect " + ForgeFmt.amount(step.amount()) + " " + name;
				case COINS -> String.format(Locale.ROOT, "Coins: %,d missing", step.amount());
				case DONE -> "Everything is made";
			};
			detail = step.why();
			boolean doable = step.kind() == ForgePlanResult.StepKind.FORGE_NOW || step.kind() == ForgePlanResult.StepKind.CRAFT_NOW;
			if (doable) {
				add(done);
				done.tooltip = "Done: take what it used from what you have and add what it made";
				done.onClick(() -> {
					Map<String, Long> have = ForgeStockStore.snapshot();
					if (ForgeActions.crafted(have, step.item(), step.amount())) {
						ForgeStockStore.replace(have);
						ctx.overlays.toast(name + " made", Icon.CHECK, Palette.Status.SUCCESS);
					}
				});
			}
		}

		@Override
		protected void layout() {
			int rightEdge = children.contains(done) ? b.right() - 60 : b.right();
			if (children.contains(done)) done.bounds(new Rect(b.right() - 56, b.y() + 4, 54, Ui.CONTROL_H));
			t1 = Typo.fit(title, rightEdge - b.x() - 30, Typo.Role.BODY);
			t2 = Typo.fit(detail, rightEdge - b.x() - 30, Typo.Role.MUTED);
		}

		@Override
		public void render(Ctx x) {
			if (item != null) ItemIcon.draw(x, item, new Rect(b.x() + 4, b.y() + 6, 16, 16));
			else x.c.icon(Icon.CHECK, b.x() + 7.5f, b.y() + 9.5f, 1, Palette.accentText());
			x.c.text(t1, b.x() + 28, b.y() + 4, Typo.Role.BODY, Palette.text1());
			x.c.text(t2, b.x() + 28, b.y() + 16, Typo.Role.MUTED, Palette.text2());
			renderChildren(x);
		}
	}

	/** One run of the plan's order (bottom up): forge or craft, how many, possible now, and "Done". */
	private final class RunRow extends Panel {
		private final ForgePlan.Step step;
		private final ForgeItem item;
		private final Button done = new Button("Done", Button.Style.TINTED);
		private String t1 = "", t2 = "";

		RunRow(ForgeCatalog c, ForgePlan.Step step) {
			this.step = step;
			this.item = c.item(step.id());
			add(done);
			done.enabled = step.possible() > 0;
			done.tooltip = step.possible() > 0 ? "Done: take what it used and add what it made" : "Not everything it takes is there yet";
			done.onClick(() -> {
				Map<String, Long> have = ForgeStockStore.snapshot();
				if (ForgeActions.crafted(have, step.id(), step.possible())) {
					ForgeStockStore.replace(have);
					ctx.overlays.toast((item != null ? item.name() : step.id()) + " made", Icon.CHECK, Palette.Status.SUCCESS);
				}
			});
		}

		@Override
		protected void layout() {
			done.bounds(new Rect(b.right() - 56, b.y() + 4, 54, Ui.CONTROL_H));
			String name = item != null ? item.name() : step.id();
			t1 = Typo.fit((step.forge() ? "Forge " : "Craft ") + step.crafts() + " × " + name, b.right() - 60 - b.x() - 30, Typo.Role.BODY);
			t2 = Typo.fit((step.forge() ? ForgeFmt.duration(step.seconds()) + " each · " : "") + (step.possible() > 0 ? step.possible() + " possible now" : "not yet possible"),
					b.right() - 60 - b.x() - 30, Typo.Role.MUTED);
		}

		@Override
		public void render(Ctx x) {
			if (item != null) ItemIcon.draw(x, item, new Rect(b.x() + 4, b.y() + 6, 16, 16));
			x.c.text(t1, b.x() + 28, b.y() + 4, Typo.Role.BODY, Palette.text1());
			x.c.text(t2, b.x() + 28, b.y() + 16, Typo.Role.MUTED, step.possible() > 0 ? Palette.theme().success() : Palette.text2());
			renderChildren(x);
		}
	}
}
