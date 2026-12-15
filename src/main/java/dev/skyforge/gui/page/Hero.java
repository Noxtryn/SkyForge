package dev.skyforge.gui.page;

import dev.skyforge.ui.Icon;
import dev.skyforge.ui.Palette;
import dev.skyforge.ui.Rect;
import dev.skyforge.ui.Typo;
import dev.skyforge.ui.Ui;
import dev.skyforge.ui.widget.Button;
import dev.skyforge.ui.widget.Ctx;
import dev.skyforge.ui.widget.Panel;

import java.util.List;

/**
 * The one thing to do now, on top of Home (dashboard of 15.12.2026): a short heading, the action in big letters, why, and the button that
 * does it - next to it one more way. Text is wrapped in the layout only.
 */
final class Hero extends Panel {
	private static final int STACK_W = 440;
	private final String head, title, why;
	private Button first, second;
	private Typo.Role titleRole = Typo.Role.TITLE;
	private List<String> titleLines = List.of(), whyLines = List.of();

	Hero(String head, String title, String why) {
		this.head = head;
		this.title = title == null ? "" : title;
		this.why = why == null ? "" : why;
	}

	/** The button that does it. */
	Hero action(String label, Icon icon, Runnable r) {
		first = add(new Button(label, Button.Style.FILLED).icon(icon));
		first.onClick(r);
		return this;
	}

	/** One more way, quieter. */
	Hero other(String label, Runnable r) {
		second = add(new Button(label, Button.Style.PLAIN));
		second.onClick(r);
		return this;
	}

	private int buttonsW() {
		return (first == null ? 0 : first.preferredWidth()) + (second == null ? 0 : second.preferredWidth() + Ui.S8);
	}

	private boolean stacked(int w) {
		return w < STACK_W && first != null;
	}

	/** Breaks the text for a width and tells the height. */
	int heightFor(int w) {
		int textW = w - 2 * Ui.PAD - (stacked(w) || first == null ? 0 : buttonsW() + Ui.S16);
		titleRole = Typo.width(title, Typo.Role.TITLE) <= textW ? Typo.Role.TITLE : Typo.Role.HEADING;
		titleLines = cut(Typo.wrapLines(title, textW, titleRole), 2, textW, titleRole);
		whyLines = why.isEmpty() ? List.of() : cut(Typo.wrapLines(why, textW, Typo.Role.MUTED), 2, textW, Typo.Role.MUTED);
		int h = 2 * Ui.S12 + Typo.lineHeight(Typo.Role.MUTED) + Ui.S4 + titleLines.size() * (Typo.lineHeight(titleRole) + 2)
				+ (whyLines.isEmpty() ? 0 : Ui.S4 + whyLines.size() * (Typo.lineHeight(Typo.Role.MUTED) + 2));
		return h + (stacked(w) ? Ui.S8 + Ui.CONTROL_H : 0);
	}

	private static List<String> cut(List<String> lines, int max, int w, Typo.Role r) {
		if (lines.size() <= max) return lines;
		List<String> out = new java.util.ArrayList<>(lines.subList(0, max));
		out.set(max - 1, Typo.fit(out.get(max - 1) + " " + lines.get(max), w, r));
		return out;
	}

	@Override
	protected void layout() {
		heightFor(b.w());
		if (first == null) return;
		boolean st = stacked(b.w());
		int y = st ? b.bottom() - Ui.S12 - Ui.CONTROL_H : b.y() + (b.h() - Ui.CONTROL_H) / 2;
		int x = st ? b.x() + Ui.PAD : b.right() - Ui.PAD - buttonsW();
		first.bounds(new Rect(x, y, first.preferredWidth(), Ui.CONTROL_H));
		if (second != null) second.bounds(new Rect(first.bounds().right() + Ui.S8, y, second.preferredWidth(), Ui.CONTROL_H));
	}

	@Override
	public void render(Ctx x) {
		x.c.card(b, Palette.surface());
		x.c.round(b, Ui.R_CARD, Palette.accentSoft());
		int tx = b.x() + Ui.PAD, y = b.y() + Ui.S12;
		x.c.text(head, tx, y, Typo.Role.MUTED, Palette.accentText());
		y += Typo.lineHeight(Typo.Role.MUTED) + Ui.S4;
		for (String l : titleLines) {
			x.c.text(l, tx, y, titleRole, Palette.text1());
			y += Typo.lineHeight(titleRole) + 2;
		}
		y += Ui.S4;
		for (String l : whyLines) {
			x.c.text(l, tx, y, Typo.Role.MUTED, Palette.text2());
			y += Typo.lineHeight(Typo.Role.MUTED) + 2;
		}
		renderChildren(x);
	}
}
