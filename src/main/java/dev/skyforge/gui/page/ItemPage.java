package dev.skyforge.gui.page;

import dev.skyforge.config.Favorites;
import dev.skyforge.forge.ForgeCatalog;
import dev.skyforge.forge.ForgeData;
import dev.skyforge.forge.ForgeDb;
import dev.skyforge.forge.ForgeItem;
import dev.skyforge.forge.ForgePlan;
import dev.skyforge.forge.ForgeQuery;
import dev.skyforge.gui.DashboardPage;
import dev.skyforge.gui.Nav;
import dev.skyforge.ui.Icon;
import dev.skyforge.ui.Palette;
import dev.skyforge.ui.Rect;
import dev.skyforge.ui.Typo;
import dev.skyforge.ui.Ui;
import dev.skyforge.ui.widget.Badge;
import dev.skyforge.ui.widget.Card;
import dev.skyforge.ui.widget.Ctx;
import dev.skyforge.ui.widget.EmptyState;
import dev.skyforge.ui.widget.IconButton;
import dev.skyforge.ui.widget.ItemIcon;
import dev.skyforge.ui.widget.Label;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Everything about one forge item (like the shard page): its picture and badges, the recipe (every ingredient clickable), the whole
 * tree summed up (raw materials, forge time all together and the longest chain), and what it is used for. Worked out once per item.
 */
public final class ItemPage extends Page {
	private static final int MAX_W = 700;
	private final Nav nav;
	private String requested;
	private ForgeItem item;
	private ForgeDb.State shownState;
	private EmptyState stateView;

	private final IconButton star = new IconButton(Icon.STAR_OUTLINE, "Favourite");
	private final dev.skyforge.ui.widget.Button plan = new dev.skyforge.ui.widget.Button("Add to plan", dev.skyforge.ui.widget.Button.Style.TINTED).icon(Icon.PLUS);
	private final List<Badge> headBadges = new ArrayList<>();
	private Rect head = Rect.ZERO;
	private Card recipeCard, treeCard, usedCard;
	private Label recipeInfo, treeInfo, usedInfo;
	private final List<ItemRow> recipeRows = new ArrayList<>(), treeRows = new ArrayList<>(), usedRows = new ArrayList<>();

	public ItemPage(Ctx ctx, Nav nav) {
		super(ctx);
		this.nav = nav;
		star.onClick(() -> {
			if (item == null) return;
			Favorites.toggle(item.id());
			updateStar();
		});
	}

	@Override
	public void open(String arg) {
		requested = arg;
		rebuild();
	}

	@Override
	public String title() {
		return item != null ? item.name() : "Item";
	}

	@Override
	public String subtitle() {
		return item != null ? item.id() + " · " + item.group().label : null;
	}

	private void updateStar() {
		boolean fav = item != null && Favorites.contains(item.id());
		star.icon = fav ? Icon.STAR : Icon.STAR_OUTLINE;
		star.active = fav;
		star.tooltip = fav ? "Remove from favourites" : "Add to favourites";
	}

	private ForgeItem resolve(ForgeCatalog c, String arg) {
		if (arg == null) return null;
		ForgeItem it = c.item(arg);
		if (it != null) return it;
		List<ForgeItem> found = ForgeQuery.search(c, arg, 1);
		return found.isEmpty() ? null : found.get(0);
	}

	private void rebuild() {
		children.clear();
		recipeRows.clear();
		treeRows.clear();
		usedRows.clear();
		headBadges.clear();
		shownState = ForgeDb.state();
		ForgeCatalog c = ForgeDb.get();
		if (c == null) {
			boolean failed = shownState == ForgeDb.State.FAILED;
			stateView = add(new EmptyState(failed ? Icon.ERROR : Icon.BOX, failed ? "Forge data could not be loaded" : "Loading forge data",
					failed ? "Error: " + ForgeDb.error() : "One moment…", null));
			item = null;
			requestLayout();
			return;
		}
		item = resolve(c, requested);
		if (item == null) {
			stateView = add(new EmptyState(Icon.SEARCH, "Item not found", "No forge item matches \"" + requested + "\".", null));
			requestLayout();
			return;
		}
		ForgeItem it = item;
		updateStar();
		add(star);
		if (!it.raw()) {
			add(plan);
			plan.onClick(() -> {
				ForgePlannerPage.addGoalToActive(dev.skyforge.forgeplan.ForgeGoal.of(it.id(), 1));
				ctx.overlays.toast(it.name() + " is a goal now", Icon.CHECK, Palette.Status.SUCCESS);
			});
		}
		int tc = ItemIcon.tierColor(it.tier());
		if (!it.tier().isEmpty()) headBadges.add(new Badge(ForgeFmt.tier(it.tier()), () -> tc));
		headBadges.add(Badge.status(it.group().label, Palette.Status.NEUTRAL));
		headBadges.add(Badge.status(ForgeFmt.kind(it), it.forged() ? Palette.Status.INFO : Palette.Status.NEUTRAL));

		// the recipe
		if (!it.raw()) {
			ForgeData.Recipe r = it.recipe();
			recipeCard = add(new Card(r.forge() ? "Forge recipe" : "Crafting recipe"));
			String made = (r.count() > 1 ? "Makes " + r.count() + ". " : "") + (r.forge() ? "Takes " + ForgeFmt.duration(r.seconds()) + " in one forge slot." : "At a crafting table.");
			for (ForgeData.Ing in : r.inputs()) {
				if (ForgeData.COINS.equals(in.id())) {
					made += "  Coins: " + ForgeFmt.amount(in.amount()) + ".";
					continue;
				}
				ForgeItem ing = c.item(in.id());
				if (ing == null) continue;
				ItemRow row = recipeCard.add(new ItemRow(ing, ing.name(), ForgeFmt.kind(ing), "× " + ForgeFmt.amount(in.amount())));
				row.onClick(() -> nav.open(DashboardPage.ITEM, ing.id()));
				recipeRows.add(row);
			}
			recipeInfo = recipeCard.add(new Label(made, Typo.Role.MUTED).wrap());
			// the whole tree, nothing in hand
			ForgePlan p = ForgePlan.of(it.id(), 1, Map.of(), Set.of(), 1, 0);
			treeCard = add(new Card("The whole tree"));
			String info = "From nothing to one " + it.name() + ": " + p.parts.size() + " parts on the way, forge time " + ForgeFmt.duration(p.forgeSeconds)
					+ " in one slot, at least " + ForgeFmt.duration(p.chainSeconds) + " with slots to spare.";
			int n = 0;
			for (ForgePlan.Line l : p.raws) {
				if (ForgeData.COINS.equals(l.id)) {
					info += "  Coins: " + ForgeFmt.amount(l.need) + ".";
					continue;
				}
				if (n >= 12) continue; // the twelve biggest; the planner shows them all
				ForgeItem m = c.item(l.id);
				if (m == null) continue;
				n++;
				ItemRow row = treeCard.add(new ItemRow(m, m.name(), "raw material", ForgeFmt.amount(l.need)));
				row.onClick(() -> nav.open(DashboardPage.ITEM, m.id()));
				treeRows.add(row);
			}
			treeInfo = treeCard.add(new Label(info, Typo.Role.MUTED).wrap());
		}
		// used in
		List<ForgeItem> uses = c.usedIn(it.id());
		usedCard = add(new Card("Used in"));
		usedInfo = usedCard.add(new Label(uses.isEmpty() ? "No forge recipe takes " + it.name() + "." : "Recipes that take " + it.name() + ".", Typo.Role.MUTED).wrap());
		for (ForgeItem u : uses) {
			ItemRow row = usedCard.add(new ItemRow(u, u.name(), ForgeFmt.kind(u), null));
			row.onClick(() -> nav.open(DashboardPage.ITEM, u.id()));
			usedRows.add(row);
		}
		requestLayout();
	}

	@Override
	protected void layout() {
		if (item == null) {
			if (stateView != null) stateView.bounds(b);
			contentHeight = 0;
			return;
		}
		int w = Math.min(b.w(), MAX_W);
		int x = b.x(), y = b.y();
		head = new Rect(x, y, w, 56);
		star.bounds(new Rect(head.right() - Ui.CONTROL_H, y + 4, Ui.CONTROL_H, Ui.CONTROL_H));
		int pw = plan.preferredWidth();
		plan.bounds(new Rect(head.right() - Ui.CONTROL_H - Ui.S8 - pw, y + 4, pw, Ui.CONTROL_H));
		int bx = x + 64, by = y + 32;
		for (Badge bd : headBadges) {
			int bw = bd.preferredWidth();
			bd.bounds(new Rect(bx, by, bw, Badge.H));
			bx += bw + Ui.S4;
		}
		y += head.h() + Ui.GAP;
		if (recipeCard != null && !item.raw()) {
			y = card(recipeCard, recipeInfo, recipeRows, x, y, w);
			y = card(treeCard, treeInfo, treeRows, x, y, w);
		}
		y = card(usedCard, usedInfo, usedRows, x, y, w);
		contentHeight = y - b.y();
	}

	private int card(Card card, Label info, List<ItemRow> rows, int x, int y, int w) {
		int inner = w - 2 * Ui.PAD;
		int ih = info.heightFor(inner);
		int body = ih + Ui.S8 + rows.size() * ItemRow.H;
		card.bounds(new Rect(x, y, w, card.heightFor(body)));
		Rect cb = card.body();
		info.bounds(new Rect(cb.x(), cb.y(), cb.w(), ih));
		int ry = cb.y() + ih + Ui.S8;
		for (ItemRow r : rows) {
			r.bounds(new Rect(cb.x() - Ui.S4, ry, cb.w() + Ui.S8, ItemRow.H));
			ry += ItemRow.H;
		}
		return y + card.bounds().h() + Ui.GAP;
	}

	@Override
	public void render(Ctx x) {
		if (ForgeDb.state() != shownState) rebuild();
		if (item != null) {
			ItemIcon.draw(x, item, new Rect(head.x(), head.y() + 4, 48, 48));
			x.c.text(Typo.fit(item.name(), head.w() - 64 - Ui.CONTROL_H - Ui.S8, Typo.Role.TITLE), head.x() + 64, head.y() + 10, Typo.Role.TITLE, Palette.text1());
			for (Badge bd : headBadges) bd.render(x);
		}
		renderChildren(x);
	}
}
