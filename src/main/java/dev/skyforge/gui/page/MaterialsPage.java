package dev.skyforge.gui.page;

import dev.skyforge.config.ForgeStockStore;
import dev.skyforge.forge.ForgeCatalog;
import dev.skyforge.forge.ForgeData;
import dev.skyforge.forge.ForgeDb;
import dev.skyforge.forge.ForgeItem;
import dev.skyforge.forge.ForgePlan;
import dev.skyforge.forgeplan.ForgePlanResult;
import dev.skyforge.gui.DashboardPage;
import dev.skyforge.gui.ForgePlanCache;
import dev.skyforge.gui.Nav;
import dev.skyforge.read.StockReader;
import dev.skyforge.stock.StockBook;
import dev.skyforge.ui.Icon;
import dev.skyforge.ui.Palette;
import dev.skyforge.ui.Rect;
import dev.skyforge.ui.Typo;
import dev.skyforge.ui.Ui;
import dev.skyforge.ui.overlay.DialogOverlay;
import dev.skyforge.ui.overlay.InputDialog;
import dev.skyforge.ui.overlay.MenuOverlay;
import dev.skyforge.ui.widget.Card;
import dev.skyforge.ui.widget.Ctx;
import dev.skyforge.ui.widget.EmptyState;
import dev.skyforge.ui.widget.Label;
import dev.skyforge.ui.widget.ListRow;
import dev.skyforge.ui.widget.Widget;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Materials: everything that counts for your goals - have / need, where it lies (sacks, inventory, Ender Chest, backpacks, chests) and
 * when it was last seen; a click sets a count by hand or goes back to what the game shows. Below, the places SkyForge has read for this
 * SkyBlock profile (each can be forgotten). Without a goal: what SkyForge has seen of the mining world. Built anew only on a change.
 */
public final class MaterialsPage extends Page {
	private final Nav nav;
	private final List<Card> cards = new ArrayList<>();
	private EmptyState empty;
	private int seenStock = -1, seenPlan = -1;
	private ForgeDb.State seenState;
	private long builtAt;

	public MaterialsPage(Ctx ctx, Nav nav) {
		super(ctx);
		this.nav = nav;
		rebuild();
	}

	@Override
	public String subtitle() {
		return "Profile " + ForgeStockStore.profile();
	}

	private void rebuild() {
		children.clear();
		cards.clear();
		empty = null;
		seenStock = ForgeStockStore.revision();
		seenPlan = ForgePlanCache.version();
		seenState = ForgeDb.state();
		builtAt = System.currentTimeMillis();
		ForgeCatalog c = ForgeDb.get();
		if (c == null) {
			empty = add(new EmptyState(Icon.LIST, seenState == ForgeDb.State.FAILED ? "Forge data could not be loaded" : "Loading forge data", "One moment…", null));
			requestLayout();
			return;
		}
		StockBook book = ForgeStockStore.book();
		ForgePlanResult r = ForgePlanCache.result();

		if (r != null && !r.empty() && r.plan != null) {
			Card need = card("For your plan");
			need.add(new Label("Have / need. Click a row to set a count by hand; the next change the game shows replaces it again.", Typo.Role.MUTED).wrap());
			Map<String, ForgePlan.Line> lines = new LinkedHashMap<>();
			for (ForgePlan.Line l : r.plan.raws) if (!ForgeData.COINS.equals(l.id)) lines.putIfAbsent(l.id, l);
			for (ForgePlan.Line l : r.plan.parts) lines.putIfAbsent(l.id, l);
			for (ForgePlan.Line l : lines.values()) {
				ForgeItem it = c.item(l.id);
				if (it == null) continue;
				long have = book.count(l.id);
				String value = (have >= l.fullNeed() ? "✔ " : "") + ForgeFmt.amount(have) + " / " + ForgeFmt.amount(l.fullNeed());
				need.add(row(it, where(book, l.id), value));
			}
		} else {
			Card seen = card("What SkyForge has seen");
			List<Map.Entry<String, Long>> all = new ArrayList<>();
			for (Map.Entry<String, Long> e : book.totals().entrySet()) if (ForgeData.mining(e.getKey()) && c.item(e.getKey()) != null) all.add(e);
			all.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
			if (all.isEmpty()) seen.add(new Label("Nothing of the mining world yet. Pick a goal on the Planner page to see what counts.", Typo.Role.MUTED).wrap());
			int n = 0;
			for (Map.Entry<String, Long> e : all) {
				if (n++ >= 80) break;
				seen.add(row(c.item(e.getKey()), where(book, e.getKey()), ForgeFmt.amount(e.getValue())));
			}
		}

		Card places = card("Where SkyForge looked");
		places.add(new Label(StockReader.inSkyBlock() ? "Open your sacks, Ender Chest pages and backpacks once - SkyForge remembers them and keeps the sacks up to date from the [Sacks] messages."
				: "SkyForge reads only in SkyBlock. Open your sacks, Ender Chest pages and backpacks once there.", Typo.Role.MUTED).wrap());
		for (StockBook.Source s : book.sources()) {
			long items = 0;
			for (long v : s.counts.values()) items += v;
			ListRow lr = new ListRow(icon(s.key), Palette::accent, s.label, String.format(Locale.ROOT, "%,d items · %s", items, ago(s.readAt)));
			lr.onClick(() -> ctx.overlays.open(new DialogOverlay("Forget " + s.label + "?", "SkyForge reads it again the next time you open it.", "Forget", false,
					() -> ForgeStockStore.edit(b -> b.forget(s.key)))));
			lr.tooltip = "Click to forget it";
			places.add(lr);
		}
		requestLayout();
	}

	private static Icon icon(String key) {
		if (key.equals(StockBook.SACKS)) return Icon.BOX;
		if (key.equals(StockBook.INVENTORY)) return Icon.USER;
		return Icon.GRID;
	}

	/** "sacks 1,240 · inventory 5 · 3 min ago", or "set by hand". */
	private static String where(StockBook book, String id) {
		if (book.byHand(id)) return "set by hand · " + ago(book.manual(id).at());
		List<StockBook.Where> w = book.where(id);
		if (w.isEmpty()) return "not seen";
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < Math.min(3, w.size()); i++) {
			if (i > 0) b.append(" · ");
			b.append(w.get(i).label().toLowerCase(Locale.ROOT)).append(' ').append(ForgeFmt.amount(w.get(i).count()));
		}
		if (w.size() > 3) b.append(" · +").append(w.size() - 3);
		return b.append(" · ").append(ago(book.lastSeen(id))).toString();
	}

	static String ago(long at) {
		if (at <= 0) return "never";
		long s = Math.max(0, (System.currentTimeMillis() - at) / 1000);
		if (s < 60) return "just now";
		if (s < 3600) return s / 60 + " min ago";
		if (s < 86400) return s / 3600 + " h ago";
		return s / 86400 + " d ago";
	}

	private ItemRow row(ForgeItem it, String sub, String value) {
		ItemRow row = new ItemRow(it, it.name(), sub, value);
		row.onClick(() -> {
			long have = ForgeStockStore.count(it.id());
			List<MenuOverlay.Item> items = new ArrayList<>();
			items.add(MenuOverlay.Item.of("Set by hand… (" + ForgeFmt.amount(have) + ")", Icon.SLIDERS, false,
					() -> ctx.overlays.open(new InputDialog("How many " + it.name() + "?", "What you have now", String.valueOf(have), v -> {
						try {
							ForgeStockStore.set(it.id(), Math.max(0, Long.parseLong(v.strip().replace(",", ""))));
						} catch (NumberFormatException ignored) {
						}
					}))));
			if (ForgeStockStore.book().byHand(it.id())) {
				items.add(MenuOverlay.Item.of("Use what the game shows (" + ForgeFmt.amount(ForgeStockStore.book().read(it.id())) + ")", Icon.CHECK, false,
						() -> ForgeStockStore.useReading(it.id())));
			}
			if (!dev.skyforge.sources.Sources.of(it.id()).isEmpty()) items.add(MenuOverlay.Item.of("Show the way in the game (G)", Icon.PIN, false, () -> {
				dev.skyforge.gui.guide.GuideRuntime.showTheWay(it.id());
				ctx.overlays.toast("Way to " + it.name() + " is on - close the dashboard", Icon.CHECK, Palette.Status.SUCCESS);
			}));
			items.add(MenuOverlay.Item.of("Open item page", Icon.CHEVRON_RIGHT, false, () -> nav.open(DashboardPage.ITEM, it.id())));
			ctx.overlays.open(new MenuOverlay(row.bounds(), items, null));
		});
		return row;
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
				boolean wide = k instanceof ItemRow || k instanceof ListRow;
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
		if (k instanceof ListRow lr) return lr.preferredHeight();
		return Ui.CONTROL_H;
	}

	@Override
	public void render(Ctx x) {
		ForgePlanCache.poll();
		// the "… ago" texts age: built anew at most once a minute when nothing else changed
		if (ForgeStockStore.revision() != seenStock || ForgePlanCache.version() != seenPlan || ForgeDb.state() != seenState
				|| System.currentTimeMillis() - builtAt > 60_000) rebuild();
		renderChildren(x);
	}

	@Override
	public void shown() {
		rebuild();
	}
}
