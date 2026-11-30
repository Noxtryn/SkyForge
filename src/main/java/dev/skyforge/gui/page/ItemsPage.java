package dev.skyforge.gui.page;

import dev.skyforge.config.Favorites;
import dev.skyforge.forge.ForgeCatalog;
import dev.skyforge.forge.ForgeDb;
import dev.skyforge.forge.ForgeItem;
import dev.skyforge.forge.ForgeQuery;
import dev.skyforge.forge.Group;
import dev.skyforge.gui.Nav;
import dev.skyforge.ui.Icon;
import dev.skyforge.ui.Palette;
import dev.skyforge.ui.Rect;
import dev.skyforge.ui.Typo;
import dev.skyforge.ui.Ui;
import dev.skyforge.ui.widget.Button;
import dev.skyforge.ui.widget.Chip;
import dev.skyforge.ui.widget.Ctx;
import dev.skyforge.ui.widget.Dropdown;
import dev.skyforge.ui.widget.EmptyState;
import dev.skyforge.ui.widget.IconButton;
import dev.skyforge.ui.widget.Label;
import dev.skyforge.ui.widget.TextField;
import java.util.ArrayList;
import java.util.List;

/**
 * The page "Items": the forge world in the mod (like "Shards" in SkyAttribute) - cards or a list with search, filters (group, forge or
 * crafting or material, favourites) and order. Search, filters and order only run on a change ({@link ForgeQuery}), never per frame.
 */
public final class ItemsPage extends Page {
	private final Nav nav;
	private final ForgeQuery query = new ForgeQuery();
	private final TextField search = TextField.search("Name, ID or what players call it (dr-x655)");
	private final Dropdown sort;
	private final IconButton gridBtn = new IconButton(Icon.GRID, "Cards");
	private final IconButton listBtn = new IconButton(Icon.LIST, "Dense list");
	private final Button filtersBtn = new Button("Filters", Button.Style.PLAIN);
	private final Button clearBtn = new Button("Clear all", Button.Style.PLAIN);
	private final Label counter = new Label("", Typo.Role.MUTED);
	private final ItemGrid grid;
	private boolean listView;
	private boolean filtersOpen = true;
	private final List<Chip> groupChips = new ArrayList<>(), kindChips = new ArrayList<>();
	private Chip favChip;
	private List<ForgeItem> results = List.of();
	private int favRevision = -1;
	private EmptyState stateView;
	private ForgeDb.State shownState;
	private final Button clearAll = new Button("Clear search and filters", Button.Style.TINTED);
	private final EmptyState noMatch = new EmptyState(Icon.SEARCH, "No item matches", "Try fewer words or remove a filter.", clearAll);

	public ItemsPage(Ctx ctx, Nav nav) {
		super(ctx);
		this.nav = nav;
		grid = new ItemGrid(it -> nav.open(dev.skyforge.gui.DashboardPage.ITEM, it.id()));
		query.kind = ForgeQuery.Kind.FORGE; // the forge recipes first; "All" shows their materials too
		String[] sorts = new String[ForgeQuery.Sort.values().length];
		for (int i = 0; i < sorts.length; i++) sorts[i] = "Sort: " + ForgeQuery.Sort.values()[i].label;
		sort = new Dropdown(sorts, 0, i -> {
			query.sort = ForgeQuery.Sort.values()[i];
			refresh();
		});
		search.onChange(s -> {
			query.text = s;
			refresh();
		});
		gridBtn.onClick(() -> setList(false));
		listBtn.onClick(() -> setList(true));
		gridBtn.active = true;
		filtersBtn.onClick(() -> {
			filtersOpen = !filtersOpen;
			rebuild();
		});
		Runnable reset = () -> {
			query.groups.clear();
			query.kind = ForgeQuery.Kind.ANY;
			query.favoritesOnly = false;
			for (Chip c : groupChips) c.selected = false;
			for (Chip c : kindChips) c.selected = false;
			if (favChip != null) favChip.selected = false;
			refresh();
		};
		clearBtn.onClick(reset);
		clearAll.onClick(() -> {
			search.value("");
			query.text = "";
			reset.run();
		});
		buildChips();
		rebuild();
	}

	@Override
	public String subtitle() {
		ForgeCatalog c = ForgeDb.get();
		return c == null ? null : c.forgeItems().size() + " forge recipes · " + c.size() + " items in their trees";
	}

	private void setList(boolean l) {
		listView = l;
		gridBtn.active = !l;
		listBtn.active = l;
		grid.set(results, listView);
		requestLayout();
	}

	private void buildChips() {
		for (Group g : Group.values()) {
			Chip c = new Chip(g.label);
			c.onClick(() -> {
				if (!query.groups.remove(g)) query.groups.add(g);
				c.selected = query.groups.contains(g);
				refresh();
			});
			groupChips.add(c);
		}
		String[] kinds = {"Forge", "Crafting", "Materials"};
		ForgeQuery.Kind[] values = {ForgeQuery.Kind.FORGE, ForgeQuery.Kind.CRAFT, ForgeQuery.Kind.RAW};
		for (int i = 0; i < kinds.length; i++) {
			ForgeQuery.Kind k = values[i];
			Chip c = new Chip(kinds[i]);
			c.selected = query.kind == k;
			c.onClick(() -> {
				query.kind = query.kind == k ? ForgeQuery.Kind.ANY : k;
				for (int j = 0; j < kindChips.size(); j++) kindChips.get(j).selected = query.kind == values[j];
				refresh();
			});
			kindChips.add(c);
		}
		favChip = new Chip("Favourites").dot(() -> Palette.Rarity.LEGENDARY.color());
		favChip.onClick(() -> {
			query.favoritesOnly = !query.favoritesOnly;
			favChip.selected = query.favoritesOnly;
			refresh();
		});
	}

	private void rebuild() {
		children.clear();
		ForgeCatalog c = ForgeDb.get();
		shownState = ForgeDb.state();
		if (c == null) {
			boolean failed = shownState == ForgeDb.State.FAILED;
			stateView = add(new EmptyState(failed ? Icon.ERROR : Icon.BOX, failed ? "Forge data could not be loaded" : "Loading forge data",
					failed ? "Error: " + ForgeDb.error() + ". The rest of SkyForge keeps working." : "This takes a moment the first time.", null));
			requestLayout();
			return;
		}
		add(search);
		add(sort);
		add(gridBtn);
		add(listBtn);
		add(filtersBtn);
		if (filtersOpen) {
			for (Chip ch : kindChips) add(ch);
			add(favChip);
			for (Chip ch : groupChips) add(ch);
		}
		if (query.hasFilters()) add(clearBtn);
		add(counter);
		add(grid);
		add(noMatch);
		runQuery(c);
		requestLayout();
	}

	private void refresh() {
		ForgeCatalog c = ForgeDb.get();
		if (c == null) return;
		boolean hadClear = children.contains(clearBtn);
		runQuery(c);
		if (hadClear != query.hasFilters()) rebuild();
		else requestLayout();
	}

	private void runQuery(ForgeCatalog c) {
		results = query.run(c, Favorites.all());
		favRevision = Favorites.revision();
		grid.set(results, listView);
		counter.text(results.size() + " of " + c.size());
		noMatch.visible = results.isEmpty();
	}

	// ------------------------------------------------------------------ layout

	@Override
	protected void layout() {
		int x = b.x(), w = b.w(), y = b.y();
		if (ForgeDb.get() == null) {
			if (stateView != null) stateView.bounds(b);
			contentHeight = 0;
			return;
		}
		int bw = Ui.CONTROL_H, fw = Math.max(70, filtersBtn.preferredWidth()), sw = 120;
		int searchW = Math.max(100, w - sw - 2 * bw - fw - 4 * Ui.S8);
		search.bounds(new Rect(x, y, searchW, Ui.CONTROL_H));
		int cx = x + searchW + Ui.S8;
		sort.bounds(new Rect(cx, y, sw, Ui.CONTROL_H));
		cx += sw + Ui.S8;
		gridBtn.bounds(new Rect(cx, y, bw, bw));
		listBtn.bounds(new Rect(cx + bw + 2, y, bw, bw));
		cx += 2 * bw + 2 + Ui.S8;
		filtersBtn.bounds(new Rect(cx, y, Math.min(fw, x + w - cx), Ui.CONTROL_H));
		y += Ui.CONTROL_H + Ui.S8;
		if (filtersOpen) {
			List<Chip> first = new ArrayList<>(kindChips);
			first.add(favChip);
			y = flow(first, x + 60, y, w - 60);
			y = flow(groupChips, x + 60, y, w - 60) + Ui.S4;
		}
		int cw = Typo.width("0000 of 0000", Typo.Role.MUTED) + 4;
		if (query.hasFilters()) clearBtn.bounds(new Rect(x, y, clearBtn.preferredWidth(), Ui.CONTROL_H));
		counter.bounds(new Rect(x + w - cw, y + 4, cw, 9));
		y += Ui.CONTROL_H + Ui.S4;
		int gh = grid.heightFor(w);
		grid.bounds(new Rect(x, y, w, gh));
		if (results.isEmpty()) {
			noMatch.bounds(new Rect(x, y, w, 180));
			gh = 180;
		}
		contentHeight = y + gh - b.y();
	}

	private int flow(List<Chip> chips, int x0, int y, int w) {
		int x = x0, rowH = Chip.H + Ui.S4;
		for (Chip c : chips) {
			int cw = c.preferredWidth();
			if (x > x0 && x + cw > x0 + w) {
				x = x0;
				y += rowH;
			}
			c.bounds(new Rect(x, y, cw, Chip.H));
			x += cw + Ui.S4;
		}
		return y + rowH;
	}

	@Override
	public void render(Ctx x) {
		if (ForgeDb.state() != shownState) rebuild();
		if (query.favoritesOnly && favRevision != Favorites.revision()) refresh();
		if (filtersOpen && ForgeDb.get() != null && !kindChips.isEmpty()) {
			Rect k = kindChips.get(0).bounds(), g = groupChips.get(0).bounds();
			x.c.text("Show", b.x(), k.y() + (Chip.H - 7) / 2, Typo.Role.MUTED, Palette.text2());
			x.c.text("Group", b.x(), g.y() + (Chip.H - 7) / 2, Typo.Role.MUTED, Palette.text2());
		}
		renderChildren(x);
	}

	@Override
	public void shown() {
		if (ForgeDb.state() != shownState) rebuild();
	}

	@Override
	public boolean selfTest(String step) {
		if (step.startsWith("search:")) {
			search.value(step.substring(7));
			query.text = step.substring(7);
			refresh();
			return true;
		}
		return false;
	}
}
