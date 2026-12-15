package dev.skyforge.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skyforge.forge.ForgeItem;
import dev.skyforge.gui.page.ForgeFmt;
import dev.skyforge.ui.Palette;
import dev.skyforge.ui.Rect;
import dev.skyforge.ui.Typo;
import dev.skyforge.ui.Ui;
import dev.skyforge.ui.overlay.Overlay;
import dev.skyforge.ui.widget.Ctx;
import dev.skyforge.ui.widget.ItemIcon;
import dev.skyforge.ui.widget.Widget;
import net.minecraft.client.input.KeyEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * What the header's search finds: pages first, then items. Nothing typed yet (Ctrl+K): every page. Arrow keys choose, Enter or a
 * click opens.
 */
final class SearchResults extends Overlay {
	private static final int ROW = 22, MAX = 9, W = 300;

	/** A page or an item (the other is null), its texts cut to the width. */
	private record Row(DashboardPage page, ForgeItem hit, String name, String note, String right) {}

	private final Rect anchor;
	private final BiConsumer<DashboardPage, String> open;
	private List<DashboardPage> pages = List.of();
	private List<ForgeItem> hits = List.of();
	private final List<Row> rows = new ArrayList<>();
	private int total, selected, pressed = -1;
	private Rect screen = Rect.ZERO;

	/** {@code open}: the page and its argument (the ID), or null. */
	SearchResults(Rect anchor, BiConsumer<DashboardPage, String> open) {
		this.anchor = anchor;
		this.open = open;
	}

	/** New results (only when something is typed, not per frame). */
	void set(List<DashboardPage> pages, List<ForgeItem> all) {
		this.pages = pages.subList(0, Math.min(MAX, pages.size()));
		total = all.size();
		hits = List.copyOf(all.subList(0, Math.min(MAX - this.pages.size(), all.size())));
		selected = 0;
		layoutRows();
	}

	@Override
	public void place(Rect screen, Rect dash) {
		this.screen = screen;
		layoutRows();
	}

	private void layoutRows() {
		int w = Math.max(anchor.w(), W);
		int x = Math.max(screen.x() + 4, Math.min(anchor.x(), screen.right() - w - 4));
		int n = Math.max(1, pages.size() + hits.size());
		b = new Rect(x, anchor.bottom() + 4, w, 8 + n * ROW + (total > hits.size() ? 16 : 0));
		rows.clear();
		int nameW = w - 16 - 16 - 8 - 44;
		for (DashboardPage p : pages) {
			int tab = DashboardPage.tabs().indexOf(p);
			String right = tab >= 0 ? "Ctrl+" + (tab + 1) : "Page";
			rows.add(new Row(p, null, p.label, Typo.fit(p.purpose, nameW - Typo.width(p.label, Typo.Role.BODY) - 8, Typo.Role.MUTED), right));
		}
		for (ForgeItem s : hits) {
			String name = Typo.fit(s.name(), nameW / 2 + 20, Typo.Role.BODY);
			rows.add(new Row(null, s, name, Typo.fit(ForgeFmt.kind(s), nameW - Typo.width(name, Typo.Role.BODY) - 8, Typo.Role.MUTED), ForgeFmt.tier(s.tier())));
		}
	}

	private void choose(Ctx x, int i) {
		if (i < 0 || i >= rows.size()) return;
		Row r = rows.get(i);
		x.overlays.close(this);
		if (r.page() != null) open.accept(r.page(), null);
		else open.accept(DashboardPage.ITEM, r.hit().id());
	}

	@Override
	public boolean confirmKey(Ctx x) {
		choose(x, selected);
		return true;
	}

	@Override
	public boolean key(Ctx x, KeyEvent e) {
		int d = e.key() == InputConstants.KEY_DOWN ? 1 : e.key() == InputConstants.KEY_UP ? -1 : 0;
		if (d == 0) return false;
		if (!rows.isEmpty()) selected = Math.floorMod(selected + d, rows.size());
		return true;
	}

	@Override
	public boolean interactive() {
		return true;
	}

	@Override
	public Widget hit(double mx, double my) {
		return b.contains(mx, my) ? this : null;
	}

	private int indexAt(double my) {
		int i = (int) Math.floor((my - b.y() - 4) / ROW);
		return i >= 0 && i < rows.size() ? i : -1;
	}

	@Override
	public boolean mouseDown(Ctx x, double mx, double my, int button) {
		pressed = indexAt(my);
		x.capture(this);
		return true;
	}

	@Override
	public void mouseUp(Ctx x, double mx, double my, int button) {
		int i = indexAt(my);
		if (i >= 0 && i == pressed) choose(x, i);
		pressed = -1;
	}

	@Override
	public void render(Ctx x) {
		float t = openT(x);
		x.c.pushAlpha(t);
		x.c.shadow(b.x(), b.y(), b.w(), b.h(), Ui.R_CONTROL + 2, 10, 4, Math.max(Palette.theme().shadow(), 0x30000000));
		x.c.round(b, Ui.R_CONTROL + 2, Palette.raised());
		x.c.outline(b, Ui.R_CONTROL + 2, x.c.hair(), Palette.line());
		if (rows.isEmpty()) {
			x.c.text("Nothing matches", b.x() + Ui.S12, b.y() + 4 + (ROW - 7) / 2, Typo.Role.MUTED, Palette.text2());
		}
		int hover = x.hover == this ? indexAt(x.mouseY) : -1;
		for (int i = 0; i < rows.size(); i++) {
			Rect row = new Rect(b.x() + 4, b.y() + 4 + i * ROW, b.w() - 8, ROW);
			if (i == selected) x.c.round(row, Ui.R_SMALL, Palette.accentSoft()); // Enter opens this one
			else if (i == hover) x.c.round(row, Ui.R_SMALL, Palette.hover());
		}
		// pictures after the surfaces, text last
		for (int i = 0; i < rows.size(); i++) {
			Row r = rows.get(i);
			int py = b.y() + 4 + i * ROW + 3;
			if (r.page() != null) AppIcons.draw(x.c, r.page(), b.x() + 8, py, 16);
			else ItemIcon.draw(x, r.hit(), new Rect(b.x() + 8, py, 16, 16));
		}
		for (int i = 0; i < rows.size(); i++) {
			Row r = rows.get(i);
			int ty = b.y() + 4 + i * ROW + (ROW - 7) / 2;
			int tx = b.x() + 8 + 16 + 8;
			x.c.text(r.name(), tx, ty, Typo.Role.BODY, Palette.text1());
			x.c.text(r.note(), tx + Typo.width(r.name(), Typo.Role.BODY) + 8, ty, Typo.Role.MUTED, Palette.text2());
			x.c.text(r.right(), b.right() - 8 - Typo.width(r.right(), Typo.Role.MUTED), ty, Typo.Role.MUTED,
					r.page() != null ? Palette.text2() : ItemIcon.tierColor(r.hit().tier()));
		}
		if (total > hits.size()) {
			x.c.text((total - hits.size()) + " more – open the Items page", b.x() + Ui.S12, b.bottom() - 13, Typo.Role.MUTED, Palette.text2());
		}
		x.c.popAlpha();
	}
}
