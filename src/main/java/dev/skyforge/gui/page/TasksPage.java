package dev.skyforge.gui.page;

import dev.skyforge.config.Settings;
import dev.skyforge.config.TodoStore;
import dev.skyforge.forge.ForgeCatalog;
import dev.skyforge.forge.ForgeDb;
import dev.skyforge.forge.ForgeItem;
import dev.skyforge.gui.DashboardPage;
import dev.skyforge.gui.Nav;
import dev.skyforge.gui.TasksCache;
import dev.skyforge.tasks.TaskEngine;
import dev.skyforge.tasks.TodoList;
import dev.skyforge.ui.Icon;
import dev.skyforge.ui.Palette;
import dev.skyforge.ui.Rect;
import dev.skyforge.ui.Typo;
import dev.skyforge.ui.Ui;
import dev.skyforge.ui.overlay.InputDialog;
import dev.skyforge.ui.overlay.MenuOverlay;
import dev.skyforge.ui.widget.Button;
import dev.skyforge.ui.widget.Card;
import dev.skyforge.ui.widget.Ctx;
import dev.skyforge.ui.widget.IconButton;
import dev.skyforge.ui.widget.ItemIcon;
import dev.skyforge.ui.widget.Label;
import dev.skyforge.ui.widget.Panel;
import dev.skyforge.ui.widget.SettingRow;
import dev.skyforge.ui.widget.Toggle;
import dev.skyforge.ui.widget.Widget;
import java.util.ArrayList;
import java.util.List;

/**
 * Tasks: what to do now, made by SkyForge from your plan, stock and forge (most useful first); the day ahead (what becomes ready and
 * what goes in then); your own tasks (tick, daily, priority, order); what becomes ready later. Built anew when the tasks or your own
 * list change.
 */
public final class TasksPage extends Page {
	private final Nav nav;
	private final List<Card> cards = new ArrayList<>();
	private int seenTasks = -1, seenTodos = -1;

	public TasksPage(Ctx ctx, Nav nav) {
		super(ctx);
		this.nav = nav;
		rebuild();
	}

	@Override
	public String subtitle() {
		int n = 0;
		for (TaskEngine.Task t : TasksCache.tasks()) if (t.kind() != TaskEngine.Kind.WAIT && t.kind() != TaskEngine.Kind.DONE) n++;
		n += TodoStore.get().open();
		return n == 0 ? "Nothing to do" : n + " to do";
	}

	private void rebuild() {
		children.clear();
		cards.clear();
		seenTasks = TasksCache.version();
		seenTodos = TodoStore.revision();
		ForgeCatalog c = ForgeDb.get();
		List<TaskEngine.Task> all = TasksCache.tasks();

		Card now = card("Now");
		int shown = 0;
		for (TaskEngine.Task t : all) {
			if (t.kind() == TaskEngine.Kind.WAIT) continue;
			now.add(new TaskRow(c, t));
			shown++;
		}
		if (shown == 0) now.add(new Label(ForgeDb.get() == null ? "Loading forge data…" : "Nothing to do for your plan right now. Pick a goal on the Planner page.",
				Typo.Role.MUTED).wrap());

		Card day = card("The next 24 hours");
		List<TaskEngine.DayItem> items = TasksCache.day();
		if (items.isEmpty()) day.add(new Label("Nothing planned yet - once the forge runs, its times show here.", Typo.Role.MUTED).wrap());
		for (TaskEngine.DayItem d : items) {
			Label l = new Label(ForgeFmt.when(d.at()) + "   " + d.text(), Typo.Role.BODY).wrap();
			if (d.kind() == TaskEngine.Kind.DONE) l.color(Palette.theme().success());
			else if (d.kind() == TaskEngine.Kind.START) l.color(Palette.accentText());
			day.add(l);
		}

		Card mine = card("My tasks");
		TodoList todos = TodoStore.get();
		for (TodoList.Todo t : todos.sorted()) mine.add(new TodoRow(t));
		if (todos.all().isEmpty()) mine.add(new Label("Your own reminders: \"Claim the King's reward\", \"Daily commissions\" (daily ones open again every day).",
				Typo.Role.MUTED).wrap());
		Button add = new Button("Add task", Button.Style.TINTED).icon(Icon.PLUS);
		add.onClick(() -> ctx.overlays.open(new InputDialog("New task", "What you want to remember", "", v -> {
			if (v.isBlank()) return;
			TodoStore.get().add(v);
			TodoStore.changed();
		}).maxLength(80)));
		mine.add(add);

		List<TaskEngine.Task> later = new ArrayList<>();
		for (TaskEngine.Task t : all) if (t.kind() == TaskEngine.Kind.WAIT) later.add(t);
		if (!later.isEmpty()) {
			Card l = card("Later");
			for (TaskEngine.Task t : later) l.add(new TaskRow(c, t));
		}

		Card set = card("Reminder");
		String[] modes = {"auto", "on", "off"};
		int sel = Math.max(0, java.util.Arrays.asList(modes).indexOf(Settings.get().forgeTitle));
		set.add(new SettingRow("Title when a slot is ready", "Auto: only while the HUD card is not on screen. Never a chat line",
				new dev.skyforge.ui.widget.Segmented(new String[] {"Auto", "On", "Off"}, sel, i -> {
					Settings.get().forgeTitle = modes[i];
					Settings.changed();
				})));
		requestLayout();
	}

	private Card card(String title) {
		Card c = add(new Card(title));
		cards.add(c);
		return c;
	}

	@Override
	protected void layout() {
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
				boolean wide = k instanceof TaskRow || k instanceof TodoRow;
				int kw = k instanceof Button bt ? Math.min(body.w(), bt.preferredWidth()) : body.w();
				k.bounds(wide ? new Rect(body.x() - Ui.S4, cy, body.w() + Ui.S8, kh) : new Rect(body.x(), cy, kw, kh));
				cy += kh + Ui.S4;
			}
			y += card.bounds().h() + Ui.GAP;
		}
		contentHeight = y - b.y();
	}

	private static int rowHeight(Widget k, int w) {
		if (k instanceof Label l) return l.heightFor(w);
		if (k instanceof TaskRow) return TaskRow.H;
		if (k instanceof TodoRow) return TodoRow.H;
		if (k instanceof SettingRow sr) return sr.height();
		return Ui.CONTROL_H;
	}

	@Override
	public void render(Ctx x) {
		if (TasksCache.version() != seenTasks || TodoStore.revision() != seenTodos) rebuild();
		renderChildren(x);
	}

	@Override
	public void shown() {
		rebuild();
	}

	static Icon icon(TaskEngine.Kind k) {
		return switch (k) {
			case COLLECT_SLOT, DONE -> Icon.CHECK;
			case START -> Icon.ANVIL;
			case CRAFT -> Icon.GRID;
			case GATHER -> Icon.BOX;
			case COINS -> Icon.STAR;
			case WAIT -> Icon.CLOCK;
		};
	}

	/** A task made by SkyForge: its picture, what to do, why or where; a click opens the item. */
	private final class TaskRow extends Panel {
		static final int H = 30;
		private final TaskEngine.Task task;
		private final ForgeItem item;
		private String t1 = "", t2 = "";

		TaskRow(ForgeCatalog c, TaskEngine.Task task) {
			this.task = task;
			this.item = c == null || task.item() == null ? null : c.item(task.item());
			if (item != null) tooltip = "Open " + item.name();
		}

		@Override
		public boolean interactive() {
			return item != null;
		}

		@Override
		public boolean mouseDown(Ctx x, double mx, double my, int button) {
			if (item == null || button != 0) return false;
			nav.open(DashboardPage.ITEM, item.id());
			return true;
		}

		@Override
		protected void layout() {
			String when = task.when() > 0 && task.kind() != TaskEngine.Kind.COLLECT_SLOT ? "  ·  " + ForgeFmt.when(task.when()) : "";
			t1 = Typo.fit(task.title(), b.w() - 34, Typo.Role.BODY);
			t2 = Typo.fit(task.detail() + when, b.w() - 34, Typo.Role.MUTED);
		}

		@Override
		public void render(Ctx x) {
			if (x.hover == this) x.c.round(b, Ui.R_CONTROL, Palette.hover());
			if (item != null) ItemIcon.draw(x, item, new Rect(b.x() + 4, b.y() + 7, 16, 16));
			else x.c.icon(icon(task.kind()), b.x() + 7.5f, b.y() + 10.5f, 1, Palette.accentText());
			int col = task.kind() == TaskEngine.Kind.COLLECT_SLOT || task.kind() == TaskEngine.Kind.DONE ? Palette.theme().success()
					: task.kind() == TaskEngine.Kind.START ? Palette.accentText() : Palette.text1();
			x.c.text(t1, b.x() + 28, b.y() + 5, Typo.Role.BODY, col);
			x.c.text(t2, b.x() + 28, b.y() + 17, Typo.Role.MUTED, Palette.text2());
		}
	}

	/** One of your own tasks: tick, text, daily / priority, and a menu. */
	private final class TodoRow extends Panel {
		static final int H = 26;
		private final TodoList.Todo todo;
		private final Toggle tick;
		private final IconButton menu = new IconButton(Icon.SLIDERS, "Task options");
		private String text = "", tag = "";

		TodoRow(TodoList.Todo todo) {
			this.todo = todo;
			tick = add(new Toggle(todo.done, v -> {
				todo.done = v;
				TodoStore.changed();
			}));
			add(menu);
			menu.onClick(this::openMenu);
		}

		private void openMenu() {
			TodoList l = TodoStore.get();
			List<MenuOverlay.Item> items = new ArrayList<>();
			items.add(MenuOverlay.Item.of("Rename…", Icon.SLIDERS, false, () -> ctx.overlays.open(new InputDialog("Rename task", "The new text", todo.text, v -> {
				if (v.isBlank()) return;
				todo.text = v.strip();
				TodoStore.changed();
			}).maxLength(80))));
			items.add(MenuOverlay.Item.of("Daily (opens again every day)", Icon.CLOCK, todo.daily, () -> {
				todo.daily = !todo.daily;
				TodoStore.changed();
			}));
			items.add(MenuOverlay.Item.of("Priority: normal", Icon.STAR_OUTLINE, todo.priority == 0, () -> priority(0)));
			items.add(MenuOverlay.Item.of("Priority: high", Icon.STAR, todo.priority == 1, () -> priority(1)));
			items.add(MenuOverlay.Item.of("Priority: top", Icon.STAR, todo.priority == 2, () -> priority(2)));
			items.add(MenuOverlay.Item.of("Move up", Icon.CHEVRON_UP, false, () -> {
				l.move(todo, -1);
				TodoStore.changed();
			}));
			items.add(MenuOverlay.Item.of("Move down", Icon.CHEVRON_DOWN, false, () -> {
				l.move(todo, 1);
				TodoStore.changed();
			}));
			items.add(MenuOverlay.Item.separator());
			items.add(MenuOverlay.Item.action("Delete", Icon.CROSS, () -> {
				l.remove(todo);
				TodoStore.changed();
			}));
			ctx.overlays.open(new MenuOverlay(menu.bounds(), items, null));
		}

		private void priority(int p) {
			todo.priority = p;
			TodoStore.changed();
		}

		@Override
		protected void layout() {
			tick.bounds(new Rect(b.x() + 4, b.y() + (H - Ui.SWITCH_H) / 2, Ui.SWITCH_W, Ui.SWITCH_H));
			menu.bounds(new Rect(b.right() - Ui.CONTROL_H - 2, b.y() + (H - Ui.CONTROL_H) / 2, Ui.CONTROL_H, Ui.CONTROL_H));
			tag = (todo.priority == 2 ? "top" : todo.priority == 1 ? "high" : "") + (todo.daily ? (todo.priority > 0 ? " · " : "") + "daily" : "");
			int room = b.w() - Ui.SWITCH_W - 16 - Ui.CONTROL_H - 8 - (tag.isEmpty() ? 0 : Typo.width(tag, Typo.Role.MUTED) + 8);
			text = Typo.fit(todo.text, room, Typo.Role.BODY);
		}

		@Override
		public void render(Ctx x) {
			int tx = b.x() + Ui.SWITCH_W + 12, ty = b.y() + (H - 7) / 2;
			x.c.text(text, tx, ty, Typo.Role.BODY, todo.done ? Palette.text3() : Palette.text1());
			if (!tag.isEmpty()) x.c.text(tag, tx + Typo.width(text, Typo.Role.BODY) + 8, ty, Typo.Role.MUTED,
					todo.priority > 0 ? Palette.theme().warning() : Palette.text2());
			renderChildren(x);
		}
	}
}
