package dev.skyforge.gui.page;

import dev.skyforge.forge.ForgeCatalog;
import dev.skyforge.forge.ForgeItem;
import dev.skyforge.forge.ForgePlan;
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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The forge plan's recipe tree, folding open (like PlanTree in SkyAttribute): a row per visible node - indented, its picture, name,
 * how many are needed and how many come from what you have, forge or craft and its time. A click on the arrow folds it open or shut;
 * on the name it opens the item; "Keep whole" / "Break down" on the right stops a part from being broken into its materials (it then
 * counts as a material you get elsewhere). Only visible rows are drawn; what is open is remembered while the game runs.
 */
final class ForgeTree extends Widget {
	static final int ROW_H = 22;
	private static final Set<String> OPEN = new HashSet<>();
	private static boolean seeded;

	private record Row(ForgePlan.Node node, ForgeItem item, String name, String right, boolean goal) {
	}

	private final ForgeCatalog c;
	private final ForgePlan plan;
	private final Set<String> kept;
	private final Consumer<String> onOpen, onToggleKeep;
	private final Runnable onChange;
	private final List<Row> rows = new ArrayList<>();
	private int pressed = -1;
	private int pressedPart; // 0 arrow, 1 name, 2 keep

	ForgeTree(ForgeCatalog c, ForgePlan plan, Set<String> kept, Consumer<String> onOpen, Consumer<String> onToggleKeep, Runnable onChange) {
		this.c = c;
		this.plan = plan;
		this.kept = kept;
		this.onOpen = onOpen;
		this.onToggleKeep = onToggleKeep;
		this.onChange = onChange;
		if (!seeded) { // the first time: the goals and their direct parts open
			seeded = true;
			open(plan.root, 2);
		}
		flatten();
	}

	private static void open(ForgePlan.Node n, int levels) {
		if (levels <= 0) return;
		OPEN.add(n.key);
		for (ForgePlan.Node k : n.kids) open(k, levels - 1);
	}

	private void flatten() {
		rows.clear();
		if (ForgePlan.ALL.equals(plan.root.id)) for (ForgePlan.Node k : plan.root.kids) add(k, true);
		else add(plan.root, true);
	}

	private void add(ForgePlan.Node n, boolean goal) {
		ForgeItem it = c.item(n.id);
		String name = it != null ? it.name() : n.id;
		String right;
		if (n.cycle) right = "loops back";
		else if (n.stopped) right = "kept whole";
		else if (n.raw) right = "material";
		else if (it != null && it.forged()) right = "forge " + ForgeFmt.duration(plan.seconds(n.recipe())) + (n.crafts > 1 ? " × " + n.crafts : "");
		else right = n.crafts > 0 ? "craft × " + n.crafts : "craft";
		rows.add(new Row(n, it, name, right, goal));
		if (OPEN.contains(n.key)) for (ForgePlan.Node k : n.kids) add(k, false);
	}

	int heightFor() {
		return rows.size() * ROW_H;
	}

	@Override
	public boolean interactive() {
		return true;
	}

	private int rowAt(double my) {
		int i = (int) Math.floor((my - b.y()) / ROW_H);
		return i >= 0 && i < rows.size() ? i : -1;
	}

	private int partAt(int i, double mx) {
		Row r = rows.get(i);
		int x = b.x() + r.node().depth * 12;
		if (ForgePlan.ALL.equals(plan.root.id)) x -= 12;
		if (mx < x + 14) return 0;
		if (canKeep(r) && mx > b.right() - 74) return 2;
		return 1;
	}

	private static boolean canKeep(Row r) {
		return !r.goal() && (r.node().stopped || (!r.node().raw && !r.node().cycle));
	}

	@Override
	public Widget hit(double mx, double my) {
		Widget w = super.hit(mx, my);
		if (w == null) return null;
		int i = rowAt(my);
		tooltip = i < 0 ? null : partAt(i, mx) == 2 ? (rows.get(i).node().stopped ? "Break it down into its materials again" : "Keep it whole: you get it elsewhere")
				: null;
		return i >= 0 ? this : null;
	}

	@Override
	public boolean mouseDown(Ctx x, double mx, double my, int button) {
		if (button != 0) return false;
		pressed = rowAt(my);
		if (pressed < 0) return false;
		pressedPart = partAt(pressed, mx);
		x.capture(this);
		return true;
	}

	@Override
	public void mouseUp(Ctx x, double mx, double my, int button) {
		int i = rowAt(my);
		if (i >= 0 && i == pressed && partAt(i, mx) == pressedPart) {
			Row r = rows.get(i);
			switch (pressedPart) {
				case 0 -> {
					if (!r.node().kids.isEmpty()) {
						if (!OPEN.remove(r.node().key)) OPEN.add(r.node().key);
						flatten();
						onChange.run();
					}
				}
				case 2 -> onToggleKeep.accept(r.node().id);
				default -> {
					if (r.item() != null) onOpen.accept(r.item().id());
				}
			}
		}
		pressed = -1;
	}

	@Override
	public void render(Ctx x) {
		Rect view = x.view != null ? x.view : b;
		int first = Math.max(0, (view.y() - b.y()) / ROW_H), last = Math.min(rows.size() - 1, (view.bottom() - b.y()) / ROW_H);
		int hover = x.hover == this ? rowAt(x.my()) : -1;
		int shift = ForgePlan.ALL.equals(plan.root.id) ? 12 : 0;
		for (int i = first; i <= last; i++) {
			Row r = rows.get(i);
			Rect row = new Rect(b.x(), b.y() + i * ROW_H, b.w(), ROW_H);
			if (i == hover) x.c.round(row, Ui.R_CONTROL, Argb.fade(Palette.hover(), 1.5f));
			int ix = b.x() + r.node().depth * 12 - shift;
			if (!r.node().kids.isEmpty()) {
				x.c.icon(OPEN.contains(r.node().key) ? Icon.CHEVRON_DOWN : Icon.CHEVRON_RIGHT, ix + 2, row.y() + (ROW_H - 9) / 2f, 1, Palette.text2());
			}
		}
		for (int i = first; i <= last; i++) {
			Row r = rows.get(i);
			int ix = b.x() + r.node().depth * 12 - shift;
			if (r.item() != null) ItemIcon.draw(x, r.item(), new Rect(ix + 14, b.y() + i * ROW_H + 3, 16, 16));
		}
		for (int i = first; i <= last; i++) {
			Row r = rows.get(i);
			ForgePlan.Node n = r.node();
			int ix = b.x() + n.depth * 12 - shift, y = b.y() + i * ROW_H + (ROW_H - 7) / 2;
			String keep = canKeep(r) ? (n.stopped ? "Break down" : "Keep whole") : "";
			int keepW = keep.isEmpty() ? 0 : 74;
			int rightW = Typo.width(r.right(), Typo.Role.MUTED);
			String amount = ForgeFmt.amount(n.need) + " ×";
			int ax = ix + 34;
			x.c.text(amount, ax, y, Typo.Role.MUTED, Palette.text2());
			int nx = ax + Typo.width(amount, Typo.Role.MUTED) + 4;
			boolean done = n.missing() == 0 && n.need > 0;
			String have = n.fromStock > 0 ? (done ? "  ✔ have" : "  have " + ForgeFmt.amount(n.fromStock)) : "";
			int room = b.right() - keepW - rightW - Ui.S12 - nx;
			x.c.text(Typo.fit(r.name() + have, Math.max(20, room), Typo.Role.BODY), nx, y, Typo.Role.BODY, done ? Palette.theme().success() : Palette.text1());
			x.c.text(r.right(), b.right() - keepW - rightW - Ui.S8, y, Typo.Role.MUTED, n.stopped ? Palette.theme().warning() : Palette.text3());
			if (!keep.isEmpty()) x.c.text(keep, b.right() - 70, y, Typo.Role.MUTED, Palette.accentText());
		}
	}
}
