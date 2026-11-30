package dev.skyforge.gui.page;

import dev.skyforge.forge.ForgeData;
import dev.skyforge.forgeplan.ForgeScheduler;
import dev.skyforge.ui.Argb;
import dev.skyforge.ui.Palette;
import dev.skyforge.ui.Rect;
import dev.skyforge.ui.Typo;
import dev.skyforge.ui.Ui;
import dev.skyforge.ui.widget.Ctx;
import dev.skyforge.ui.widget.Widget;
import java.util.ArrayList;
import java.util.List;

/**
 * The forge's next days as bars, one row per slot: what runs now (darker) and what the schedule puts in next, with hour marks on top.
 * The bars are worked out on layout, not per frame; hovering a bar names the part and its time.
 */
final class ForgeTimeline extends Widget {
	static final int ROW = 20, HEAD = 14, LABEL = 18;

	/** A bar: slot row, from, to (ms), what, whether it already runs. */
	record Bar(int slot, long from, long to, String item, boolean running) {
	}

	private final List<Bar> bars;
	private final int slots;
	private final long now, end;
	private final List<Rect> rects = new ArrayList<>();
	private final List<String> names = new ArrayList<>();

	ForgeTimeline(List<ForgeScheduler.SlotNow> current, List<ForgeScheduler.Run> runs, int slots, long now) {
		this.slots = Math.max(1, slots);
		this.now = now;
		List<Bar> b = new ArrayList<>();
		long last = now + 6 * 3_600_000L;
		for (ForgeScheduler.SlotNow s : current) {
			if (s.freeAt() <= now) continue;
			b.add(new Bar(s.number(), now, s.freeAt(), s.item(), true));
			last = Math.max(last, s.freeAt());
		}
		for (ForgeScheduler.Run r : runs) {
			b.add(new Bar(r.slot(), r.start(), r.end(), r.item(), false));
			last = Math.max(last, r.end());
		}
		this.bars = b;
		this.end = Math.min(last, now + 7 * 86_400_000L); // a week at most
	}

	int heightFor() {
		return HEAD + slots * ROW;
	}

	private long step() {
		long span = end - now, h = 3_600_000L;
		if (span <= 12 * h) return 2 * h;
		if (span <= 36 * h) return 6 * h;
		if (span <= 4 * 86_400_000L) return 12 * h;
		return 24 * h;
	}

	private int x(long t) {
		int x0 = b.x() + LABEL, w = b.w() - LABEL;
		return x0 + (int) Math.round((double) (Math.min(end, Math.max(now, t)) - now) / Math.max(1, end - now) * w);
	}

	@Override
	protected void layout() {
		rects.clear();
		names.clear();
		for (Bar bar : bars) {
			int x1 = x(bar.from()), x2 = Math.max(x1 + 2, x(bar.to()) - 1);
			rects.add(new Rect(x1, b.y() + HEAD + (bar.slot() - 1) * ROW + 3, x2 - x1, ROW - 6));
			String n = bar.item() == null ? "?" : ForgeData.name(bar.item());
			names.add(Typo.fit(n, x2 - x1 - 6, Typo.Role.MUTED));
		}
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
		for (int i = 0; i < rects.size(); i++) {
			if (rects.get(i).contains(mx, my)) {
				Bar bar = bars.get(i);
				tooltip = (bar.item() == null ? "?" : ForgeData.name(bar.item())) + " · " + ForgeFmt.when(bar.from()) + " → " + ForgeFmt.when(bar.to())
						+ (bar.running() ? " (in the forge)" : "");
			}
		}
		return this;
	}

	@Override
	public void render(Ctx x) {
		// rows
		for (int s = 1; s <= slots; s++) {
			Rect row = new Rect(b.x() + LABEL, b.y() + HEAD + (s - 1) * ROW + 3, b.w() - LABEL, ROW - 6);
			x.c.round(row, Ui.R_CONTROL, Argb.fade(Palette.hover(), 1.2f));
		}
		for (int i = 0; i < rects.size(); i++) {
			Bar bar = bars.get(i);
			x.c.round(rects.get(i), Ui.R_CONTROL, bar.running() ? Palette.accent() : Argb.fade(Palette.accent(), 0.45f));
		}
		// hour marks
		long st = step();
		java.time.ZoneId zone = java.time.ZoneId.systemDefault();
		long first = (now / st + 1) * st;
		if (st >= 24 * 3_600_000L) { // whole days at midnight
			first = java.time.LocalDate.ofInstant(java.time.Instant.ofEpochMilli(now), zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
		}
		for (long t = first; t < end; t += st) {
			int px = x(t);
			x.c.vline(px, b.y() + HEAD - 2, slots * ROW, Argb.fade(Palette.line(), 0.8f));
			String lab = ForgeFmt.when(t);
			if (px + Typo.width(lab, Typo.Role.MUTED) < b.right()) x.c.text(lab, px + 2, b.y(), Typo.Role.MUTED, Palette.text3());
		}
		x.c.text("now", b.x() + LABEL, b.y(), Typo.Role.MUTED, Palette.accentText());
		for (int s = 1; s <= slots; s++) x.c.text(String.valueOf(s), b.x() + 4, b.y() + HEAD + (s - 1) * ROW + (ROW - 7) / 2, Typo.Role.MUTED, Palette.text2());
		for (int i = 0; i < rects.size(); i++) {
			Rect r = rects.get(i);
			if (r.w() < 24 || names.get(i).isEmpty()) continue;
			x.c.text(names.get(i), r.x() + 3, r.y() + (r.h() - 7) / 2, Typo.Role.MUTED, bars.get(i).running() ? Palette.onAccent() : Palette.text1());
		}
	}
}
