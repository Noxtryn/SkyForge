package dev.skyforge.gui.page;

import dev.skyforge.config.Favorites;
import dev.skyforge.forge.ForgeItem;
import dev.skyforge.ui.Argb;
import dev.skyforge.ui.Icon;
import dev.skyforge.ui.Palette;
import dev.skyforge.ui.Rect;
import dev.skyforge.ui.Typo;
import dev.skyforge.ui.Ui;
import dev.skyforge.ui.widget.Ctx;
import dev.skyforge.ui.widget.ItemIcon;
import dev.skyforge.ui.widget.Widget;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Cards or a dense list of forge items (like ShardGrid): only what is visible is drawn, texts are cut only in the layout. Order: all
 * surfaces, then all pictures, then all texts (few GUI elements).
 */
final class ItemGrid extends Widget {
	static final int CARD_MIN_W = 150, CARD_H = 52, ROW_H = 24;
	private List<ForgeItem> items = List.of();
	private boolean list;
	private final Consumer<ForgeItem> onOpen;
	private int cols = 1, cellW, cellH;
	private final List<String[]> texts = new ArrayList<>(); // per item: name, kind, group
	private int pressed = -1;

	ItemGrid(Consumer<ForgeItem> onOpen) {
		this.onOpen = onOpen;
	}

	void set(List<ForgeItem> items, boolean list) {
		this.items = items;
		this.list = list;
		layout();
	}

	int heightFor(int w) {
		if (list) return items.size() * ROW_H;
		int c = Math.max(1, (w + Ui.GAP) / (CARD_MIN_W + Ui.GAP));
		int rows = (items.size() + c - 1) / c;
		return rows == 0 ? 0 : rows * CARD_H + (rows - 1) * Ui.GAP;
	}

	@Override
	protected void layout() {
		if (list) {
			cols = 1;
			cellW = b.w();
			cellH = ROW_H;
		} else {
			cols = Math.max(1, (b.w() + Ui.GAP) / (CARD_MIN_W + Ui.GAP));
			cellW = (b.w() - (cols - 1) * Ui.GAP) / cols;
			cellH = CARD_H;
		}
		texts.clear();
		int nameW = list ? Math.max(40, (cellW - 30 - 130) * 2 / 3) : cellW - 44 - Ui.S8;
		int subW = list ? Math.max(40, cellW - 30 - 130 - nameW - Ui.S8) : cellW - 44 - Ui.S8;
		for (ForgeItem it : items) {
			texts.add(new String[] {Typo.fit(it.name(), nameW, list ? Typo.Role.BODY : Typo.Role.HEADING), Typo.fit(ForgeFmt.kind(it), subW, Typo.Role.MUTED),
					it.group().label});
		}
	}

	private Rect cell(int i) {
		int r = i / cols, c = i % cols;
		int gap = list ? 0 : Ui.GAP;
		return new Rect(b.x() + c * (cellW + gap), b.y() + r * (cellH + gap), cellW, cellH);
	}

	private int indexAt(double mx, double my) {
		int gap = list ? 0 : Ui.GAP;
		int r = (int) Math.floor((my - b.y()) / (cellH + gap));
		int c = (int) Math.floor((mx - b.x()) / (cellW + gap));
		if (r < 0 || c < 0 || c >= cols) return -1;
		int i = r * cols + c;
		if (i >= items.size() || !cell(i).contains(mx, my)) return -1;
		return i;
	}

	@Override
	public boolean interactive() {
		return true;
	}

	@Override
	public Widget hit(double mx, double my) {
		Widget w = super.hit(mx, my);
		if (w == null) return null;
		tooltip = null;
		return indexAt(mx, my) >= 0 ? this : null;
	}

	@Override
	public boolean mouseDown(Ctx x, double mx, double my, int button) {
		if (button != 0) return false;
		pressed = indexAt(mx, my);
		if (pressed < 0) return false;
		x.capture(this);
		return true;
	}

	@Override
	public void mouseUp(Ctx x, double mx, double my, int button) {
		int i = indexAt(mx, my);
		if (i >= 0 && i == pressed) onOpen.accept(items.get(i));
		pressed = -1;
	}

	@Override
	public void render(Ctx x) {
		if (items.isEmpty()) return;
		Rect view = x.view != null ? x.view : b;
		int gap = list ? 0 : Ui.GAP;
		int firstRow = Math.max(0, (view.y() - b.y()) / (cellH + gap));
		int lastRow = Math.max(0, (view.bottom() - b.y()) / (cellH + gap));
		int first = firstRow * cols, last = Math.min(items.size() - 1, (lastRow + 1) * cols - 1);
		if (first > last) return;
		int hover = x.hover == this ? indexAt(x.mx(), x.my()) : -1;
		// 1) surfaces
		for (int i = first; i <= last; i++) {
			Rect r = cell(i);
			ForgeItem it = items.get(i);
			int tc = ItemIcon.tierColor(it.tier());
			if (list) {
				if (i == hover) x.c.round(r, Ui.R_CONTROL, Argb.fade(Palette.hover(), 1.5f));
				else if (i % 2 == 1) x.c.rect(r, Argb.fade(Palette.hover(), 0.5f));
			} else {
				x.c.card(r, i == hover ? Argb.mix(Palette.surface(), Palette.text1(), 0.06f) : Palette.surface());
				x.c.round(r.x(), r.y() + 10, 3, r.h() - 20, 1.5f, tc);
			}
			if (Favorites.contains(it.id())) {
				x.c.icon(Icon.STAR, r.right() - 12, list ? r.y() + (r.h() - 9) / 2f : r.y() + 8, 1, Palette.Rarity.LEGENDARY.color());
			}
		}
		// 2) pictures
		for (int i = first; i <= last; i++) {
			Rect r = cell(i);
			if (list) ItemIcon.draw(x, items.get(i), new Rect(r.x() + 4, r.y() + 4, 16, 16));
			else ItemIcon.draw(x, items.get(i), new Rect(r.x() + 12, r.y() + (r.h() - 24) / 2, 24, 24));
		}
		// 3) texts
		for (int i = first; i <= last; i++) {
			Rect r = cell(i);
			String[] t = texts.get(i);
			if (list) {
				int ty = r.y() + (r.h() - 7) / 2;
				x.c.text(t[0], r.x() + 26, ty, Typo.Role.BODY, Palette.text1());
				x.c.text(t[1], r.x() + 26 + Typo.width(t[0], Typo.Role.BODY) + Ui.S8, ty, Typo.Role.MUTED, Palette.text2());
				x.c.text(t[2], r.right() - 22 - Typo.width(t[2], Typo.Role.MUTED), ty, Typo.Role.MUTED, Palette.text3());
			} else {
				x.c.text(t[0], r.x() + 44, r.y() + 13, Typo.Role.HEADING, Palette.text1());
				x.c.text(t[1], r.x() + 44, r.y() + 30, Typo.Role.MUTED, Palette.text2());
			}
		}
	}
}
