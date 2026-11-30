package dev.skyforge.gui.page;

import dev.skyforge.forge.ForgeItem;
import dev.skyforge.ui.Argb;
import dev.skyforge.ui.Icon;
import dev.skyforge.ui.Palette;
import dev.skyforge.ui.Rect;
import dev.skyforge.ui.Typo;
import dev.skyforge.ui.Ui;
import dev.skyforge.ui.widget.Ctx;
import dev.skyforge.ui.widget.ItemIcon;
import dev.skyforge.ui.widget.Pressable;

/** A row with the item's picture, a title, a grey line beside it and a value on the right (like ShardRow); a click opens the item. */
final class ItemRow extends Pressable {
	static final int H = 26;
	final ForgeItem item;
	private final String title, sub, value;
	private String shownTitle = "", shownSub = "", shownValue = "";
	private int valueW, titleW;

	ItemRow(ForgeItem item, String title, String sub, String value) {
		this.item = item;
		this.title = title;
		this.sub = sub;
		this.value = value;
	}

	@Override
	public int preferredHeight() {
		return H;
	}

	@Override
	protected void layout() {
		int avail = b.w() - 30 - Ui.S8 - Ui.ICON - Ui.S8;
		shownValue = value == null ? "" : Typo.fit(value, avail / 3, Typo.Role.BODY);
		valueW = Typo.width(shownValue, Typo.Role.BODY);
		int rest = avail - valueW - (valueW > 0 ? Ui.S12 : 0);
		shownTitle = Typo.fit(title, Math.min(rest, Math.max(rest / 2, Typo.width(title, Typo.Role.BODY))), Typo.Role.BODY);
		titleW = Typo.width(shownTitle, Typo.Role.BODY);
		shownSub = sub == null ? "" : Typo.fit(sub, rest - titleW - Ui.S8, Typo.Role.MUTED);
	}

	@Override
	public void render(Ctx x) {
		float hot = hoverT(x);
		if (hot > 0) x.c.round(b, Ui.R_CONTROL, Argb.fade(Palette.hover(), hot * 1.5f));
		ItemIcon.draw(x, item, new Rect(b.x() + 4, b.y() + (b.h() - 18) / 2, 18, 18));
		int ty = b.y() + (b.h() - 7) / 2;
		x.c.text(shownTitle, b.x() + 30, ty, Typo.Role.BODY, Palette.text1());
		x.c.text(shownSub, b.x() + 30 + titleW + Ui.S8, ty, Typo.Role.MUTED, Palette.text2());
		int right = b.right() - Ui.S4 - Ui.ICON;
		x.c.icon(Icon.CHEVRON_RIGHT, right, b.y() + (b.h() - Ui.ICON) / 2f, 1, Palette.text3());
		if (valueW > 0) x.c.text(shownValue, right - Ui.S8 - valueW, ty, Typo.Role.BODY, Palette.accentText());
	}
}
