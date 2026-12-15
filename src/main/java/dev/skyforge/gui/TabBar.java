package dev.skyforge.gui;

import dev.skyforge.ui.Argb;
import dev.skyforge.ui.Palette;
import dev.skyforge.ui.Rect;
import dev.skyforge.ui.Typo;
import dev.skyforge.ui.Ui;
import dev.skyforge.ui.widget.Ctx;
import dev.skyforge.ui.widget.Panel;
import dev.skyforge.ui.widget.Pressable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The pages as tabs under the header (dashboard of 15.12.2026, before: a side bar): every page with its name, always in sight, one click
 * or Ctrl+1 … 9 away. On the right what the page is for, while there is room. Too narrow for all names: only the open tab keeps its own.
 */
final class TabBar extends Panel {
	private static final int TAB_H = 22, APP = 14, NOTE_MIN = 90;
	private final List<Tab> tabs = new ArrayList<>();
	private final Object xKey = new Object(), wKey = new Object();
	private DashboardPage active;
	private boolean compact;
	private String note = "", shownNote = "";
	/** Where the tabs end, and where the line on the right starts. */
	private int tabsEnd, noteX;

	TabBar(Consumer<DashboardPage> onSelect) {
		for (DashboardPage p : DashboardPage.tabs()) {
			Tab t = add(new Tab(p));
			t.onClick(() -> onSelect.accept(p));
			tabs.add(t);
		}
	}

	void active(DashboardPage p) {
		active = p;
		layout(); // the open tab may be the only one with a name
	}

	/** One line on the right: what the open page is for, or its own subtitle. */
	void note(String s) {
		note = s == null ? "" : s;
		layoutNote();
	}

	@Override
	protected void layout() {
		int avail = b.w() - 2 * Ui.S12, full = 0;
		for (Tab t : tabs) full += t.fullWidth() + Ui.S4;
		compact = full - Ui.S4 > avail;
		int x = b.x() + Ui.S12, y = b.y() + (b.h() - TAB_H) / 2;
		for (int i = 0; i < tabs.size(); i++) {
			Tab t = tabs.get(i);
			t.named = !compact || t.page == active;
			int w = t.named ? t.fullWidth() : APP + 2 * Ui.S8;
			t.tooltip = t.page.label + " (Ctrl+" + (i + 1) + ")";
			t.bounds(new Rect(x, y, w, TAB_H));
			x += w + Ui.S4;
		}
		tabsEnd = x + Ui.S8;
		layoutNote();
	}

	private void layoutNote() {
		int room = b.right() - Ui.S12 - tabsEnd;
		shownNote = room < NOTE_MIN ? "" : Typo.fit(note, room, Typo.Role.MUTED);
		noteX = b.right() - Ui.S12 - Typo.width(shownNote, Typo.Role.MUTED);
	}

	@Override
	public void render(Ctx x) {
		x.c.rect(b, Palette.side());
		x.c.hline(b.x(), b.bottom() - x.c.hair(), b.w(), Palette.line());
		for (Tab t : tabs) {
			if (t.page != active) continue;
			float tx = x.motion.spring(xKey, t.bounds().x()), tw = x.motion.spring(wKey, t.bounds().w());
			x.c.round(tx, t.bounds().y(), tw, TAB_H, Ui.R_CONTROL, Palette.accentSoft());
		}
		renderChildren(x);
		if (!shownNote.isEmpty()) {
			x.c.text(shownNote, noteX, b.y() + (b.h() - Typo.capHeight(Typo.Role.MUTED)) / 2, Typo.Role.MUTED, Palette.text2());
		}
	}

	/** One page. */
	private final class Tab extends Pressable {
		final DashboardPage page;
		boolean named = true;

		Tab(DashboardPage page) {
			this.page = page;
		}

		int fullWidth() {
			return Ui.S8 + APP + 6 + Typo.width(page.label, Typo.Role.BODY) + Ui.S8;
		}

		@Override
		public void render(Ctx x) {
			boolean on = page == active;
			float hot = hoverT(x);
			if (!on && hot > 0) x.c.round(b, Ui.R_CONTROL, Argb.fade(Palette.hover(), hot * 1.5f));
			AppIcons.draw(x.c, page, b.x() + Ui.S8, b.y() + (b.h() - APP) / 2, APP);
			if (named) {
				x.c.text(page.label, b.x() + Ui.S8 + APP + 6, b.y() + (b.h() - Typo.capHeight(Typo.Role.BODY)) / 2, Typo.Role.BODY,
						on ? Palette.text1() : Argb.mix(Palette.text2(), Palette.text1(), hot));
			}
		}
	}
}
