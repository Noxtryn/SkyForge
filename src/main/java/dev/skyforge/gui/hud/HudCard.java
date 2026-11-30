package dev.skyforge.gui.hud;

import dev.skyforge.forge.ForgeDb;
import dev.skyforge.forge.ForgeItem;
import dev.skyforge.hud.ForgeHud;
import dev.skyforge.ui.Argb;
import dev.skyforge.ui.Icon;
import dev.skyforge.ui.Palette;
import dev.skyforge.ui.Rect;
import dev.skyforge.ui.Typo;
import dev.skyforge.ui.widget.Ctx;
import dev.skyforge.ui.widget.ItemIcon;
import java.util.ArrayList;
import java.util.List;

/**
 * The HUD card in design units: head ("Forge" and "1 ready" / "next in 2h"), one row per slot (picture, part, time left or "ready", a
 * thin bar), then the next task and the materials of this island. Texts are cut in {@link #layout} only when the view changes; per
 * frame only drawing. One background shape, text and icons on top. Used in the game, in move mode and as the preview on the HUD page.
 */
public final class HudCard {
	static final int PAD = 5, ICON = 9, HEAD = 12, ROW = 14, LINE = 10, BAR = 2;

	private record RowL(ForgeHud.Row row, ForgeItem item, String name, String status, int statusW, int y) {
	}

	private final List<RowL> rows = new ArrayList<>();
	private final List<String> foot = new ArrayList<>();
	private final List<Boolean> footAccent = new ArrayList<>();
	private String right = "";
	private int w, h, rightW;
	private ForgeHud.View view;

	public int width() {
		return w;
	}

	public int height() {
		return h;
	}

	public boolean empty() {
		return view == null || view.empty();
	}

	public void layout(ForgeHud.View v, boolean wide) {
		view = v;
		rows.clear();
		foot.clear();
		footAccent.clear();
		w = wide ? 182 : 150;
		int inner = w - 2 * PAD;
		right = v.headRight();
		rightW = Typo.width(right, Typo.Role.BODY);
		int y = PAD + HEAD;
		var c = ForgeDb.get();
		for (ForgeHud.Row r : v.rows()) {
			String status = r.status();
			int sw = Typo.width(status, Typo.Role.BODY);
			String name = Typo.fit(r.free() ? "Slot " + r.number() : r.item(), inner - ICON - 4 - sw - 6, Typo.Role.BODY);
			ForgeItem it = c == null || r.itemId().isEmpty() ? null : c.item(r.itemId());
			rows.add(new RowL(r, it, name, status, sw, y));
			y += ROW;
		}
		String guide = dev.skyforge.gui.guide.GuideRuntime.hudLine();
		if (!guide.isEmpty()) {
			foot.add(Typo.fit("➜ " + guide, inner, Typo.Role.MUTED));
			footAccent.add(true);
		}
		if (!v.next().isEmpty()) {
			foot.add(Typo.fit(v.next(), inner, Typo.Role.MUTED));
			footAccent.add(true);
		}
		for (String s : v.here()) {
			foot.add(Typo.fit(s + " (here)", inner, Typo.Role.MUTED));
			footAccent.add(false);
		}
		if (!foot.isEmpty()) y += (rows.isEmpty() ? 0 : 3) + foot.size() * LINE;
		h = y + PAD - 2;
	}

	public void render(Ctx x, int left, int top, double opacity) {
		if (view == null) return;
		Rect card = new Rect(left, top, w, h);
		x.c.round(card, 4, Argb.fade(Palette.window() | 0xFF000000, (float) Math.max(0.2, Math.min(1, opacity))));
		x.c.outline(card, 4, x.c.hair(), Palette.line());
		int inner = w - 2 * PAD;
		x.c.icon(Icon.ANVIL, left + PAD, top + PAD - 1, 1, Palette.accentText());
		x.c.text("Forge", left + PAD + 12, top + PAD, Typo.Role.BODY, Palette.text1());
		int ok = Palette.Status.SUCCESS.color();
		if (!right.isEmpty()) x.c.text(right, left + w - PAD - rightW, top + PAD, Typo.Role.BODY, right.endsWith("ready") ? ok : Palette.text2());
		if (!rows.isEmpty() || !foot.isEmpty()) x.c.hline(left + PAD, top + PAD + HEAD - 3, inner, Palette.line());
		for (RowL r : rows) {
			int ry = top + r.y;
			if (r.item != null) ItemIcon.draw(x, r.item, new Rect(left + PAD, ry, ICON, ICON));
			else x.c.round(left + PAD + 2, ry + 3, 5, 5, 2.5f, r.row.free() ? Palette.text3() : Palette.accent());
			int tx = left + PAD + ICON + 4;
			x.c.text(r.name, tx, ry + 1, Typo.Role.BODY, r.row.free() ? Palette.text2() : Palette.text1());
			int col = r.row.ready() ? ok : r.row.free() ? Palette.text3() : Palette.text2();
			x.c.text(r.status, left + w - PAD - r.statusW, ry + 1, Typo.Role.BODY, col);
			float p = r.row.progress();
			if (p >= 0) {
				int bw = w - PAD - tx;
				x.c.round(tx, ry + 10, bw, BAR, 1, Palette.control());
				if (p > 0) x.c.round(tx, ry + 10, Math.max(BAR, bw * p), BAR, 1, r.row.ready() ? ok : Palette.accent());
			}
		}
		int y = top + PAD + HEAD + rows.size() * ROW;
		if (!foot.isEmpty()) {
			if (!rows.isEmpty()) {
				x.c.hline(left + PAD, y, inner, Palette.line());
				y += 3;
			}
			for (int i = 0; i < foot.size(); i++) {
				x.c.text(foot.get(i), left + PAD, y, Typo.Role.MUTED, footAccent.get(i) ? Palette.accentText() : Palette.text2());
				y += LINE;
			}
		}
	}
}
