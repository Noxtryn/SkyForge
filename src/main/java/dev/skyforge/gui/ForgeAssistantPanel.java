package dev.skyforge.gui;

import dev.skyforge.assistant.Lang;
import dev.skyforge.assistant.LocalAssistant;
import dev.skyforge.assistant.ModelAssistant;
import dev.skyforge.assistant.ModelNames;
import dev.skyforge.assistant.Nlu;
import dev.skyforge.assistant.Reply;
import dev.skyforge.config.ForgePlanStore;
import dev.skyforge.config.ForgeSlotsStore;
import dev.skyforge.config.Settings;
import dev.skyforge.forge.ForgeCatalog;
import dev.skyforge.forge.ForgeData;
import dev.skyforge.forge.ForgeDb;
import dev.skyforge.forge.ForgeItem;
import dev.skyforge.slots.ForgeSlots;
import dev.skyforge.tasks.TaskEngine;
import dev.skyforge.ui.Argb;
import dev.skyforge.ui.Icon;
import dev.skyforge.ui.Palette;
import dev.skyforge.ui.Rect;
import dev.skyforge.ui.Typo;
import dev.skyforge.ui.Ui;
import dev.skyforge.ui.widget.Button;
import dev.skyforge.ui.widget.Ctx;
import dev.skyforge.ui.widget.IconButton;
import dev.skyforge.ui.widget.ItemIcon;
import dev.skyforge.ui.widget.Label;
import dev.skyforge.ui.widget.Panel;
import dev.skyforge.ui.widget.ProgressBar;
import dev.skyforge.ui.widget.TextField;
import dev.skyforge.ui.widget.Widget;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The column "SkyForge AI" (phase 16), a chat like SkyAttribute's: a head with who answers ("Online · Claude Sonnet 5.5", "Local ·
 * Qwen 3.5 4B", "Offline · rules") and "new chat"; a greeting with the forge's state and three tips from the tasks, and three questions
 * to tap; the talk as bubbles - the player's on the right, the answers on the left with text, tables, bars, item pictures to click
 * and buttons (Apply / Cancel for a change, "Add as my tasks"); "Thinking…" while a model answers in its own thread; once, the question
 * whether the online model may help. Every chat is saved ({@link ChatHistory}, config/skyforge/chats/); the last one comes back after
 * a restart if it is from the last 24 hours. Scroll with the wheel; the newest is at the bottom.
 */
final class ForgeAssistantPanel extends Panel {
	private static final int HEAD = 22, GAP = 6, PAD = 6;
	private final Nav nav;
	private final TextField input = new TextField("Ask SkyForge…").maxLength(160);
	private final IconButton newChat = new IconButton(Icon.NEW_CHAT, "New chat");
	private static final LocalAssistant ASSISTANT = new LocalAssistant();

	/** One message: the player's sentence, or an answer (or the greeting / the consent question with {@code note}). */
	private static final class Entry {
		final String user;
		Reply reply;
		boolean thinking;
		String note;

		Entry(String user) {
			this.user = user;
		}
	}

	private static final List<Entry> HISTORY = new ArrayList<>();
	private static volatile Entry pendingEntry;
	private static volatile Reply arrived;
	private static volatile String source = "rules";
	private static boolean consentShown, restored;

	private final List<Bubble> bubbles = new ArrayList<>();
	private Bubble greeting;
	private float scroll; // px from the bottom
	private int contentH;
	private Rect body = Rect.ZERO;
	private int seenPlan = -1, seenTasks = -1, seenSlots = -1, seenCloud = -1;
	private boolean dirty = true;

	ForgeAssistantPanel(Nav nav) {
		this.nav = nav;
		ModelRuntime.checkSoon();
		input.onSubmit(this::ask);
		if (!restored) {
			restored = true;
			restore();
		}
		newChat.onClick(() -> {
			if (pendingEntry != null) return;
			HISTORY.clear();
			ChatHistory.newChat();
			scroll = 0;
			dirty = true;
		});
	}

	/** The last chat (saved text, item pictures) after a restart, if it is from the last 24 hours. */
	private static void restore() {
		if (!HISTORY.isEmpty()) return;
		dev.skyforge.chat.ChatLog last = ChatHistory.restore();
		if (last == null) return;
		Lang l = "de".equals(Settings.get().assistantLang) ? Lang.DE : ASSISTANT.lang();
		for (dev.skyforge.chat.ChatLog.Message m : last.messages()) {
			if (m.user()) {
				HISTORY.add(new Entry(m.text()));
				continue;
			}
			Entry e = !HISTORY.isEmpty() && HISTORY.getLast().reply == null ? HISTORY.getLast() : new Entry(null);
			if (e.user == null) HISTORY.add(e);
			List<Reply.Block> blocks = new ArrayList<>();
			if (!m.text().isBlank()) blocks.add(new Reply.Text(m.text(), false));
			if (!m.items().isEmpty()) blocks.add(new Reply.Items(m.items()));
			e.reply = new Reply(Nlu.Intent.UNKNOWN, l, blocks, null);
		}
	}

	private static Lang lang() {
		for (int i = HISTORY.size() - 1; i >= 0; i--) if (HISTORY.get(i).reply != null) return HISTORY.get(i).reply.lang();
		return "de".equals(Settings.get().assistantLang) ? Lang.DE : ASSISTANT.lang();
	}

	/** Asks (the input line, a button): the rules at once; a model in its own thread with "Thinking…". */
	void ask(String text) {
		if (text == null || text.isBlank() || ForgeDb.get() == null || pendingEntry != null) return;
		String q = text.strip();
		input.value("");
		Entry e = new Entry(q);
		HISTORY.add(e);
		ChatHistory.user(q);
		scroll = 0;
		dirty = true;
		ModelAssistant model = ModelRuntime.assistant(ASSISTANT);
		Nlu.Intent quick = Nlu.parse(ForgeDb.get(), q, ASSISTANT.lang()).intent();
		boolean local = model == null || quick == Nlu.Intent.APPLY || quick == Nlu.Intent.CANCEL || quick == Nlu.Intent.UNDO;
		if (local) {
			e.reply = ASSISTANT.respond(q, LiveWorld.INSTANCE);
			source = "rules";
			ChatHistory.answer(e.reply, source);
			return;
		}
		e.thinking = true;
		pendingEntry = e;
		ModelRuntime.submit(() -> {
			Reply r;
			try {
				r = model.respond(q, LiveWorld.INSTANCE, ModelAssistant.Listener.NONE, new dev.skyforge.assistant.llm.LlmClient.Cancel());
				source = model.lastSource();
			} catch (RuntimeException ex) {
				dev.skyforge.SkyForge.LOG.warn("SkyForge: assistant failed", ex);
				r = ASSISTANT.respond(q, LiveWorld.INSTANCE);
				source = "rules";
			}
			arrived = r;
		});
	}

	// ------------------------------------------------------------------ building

	private void rebuild() {
		dirty = false;
		seenPlan = ForgePlanCache.version();
		seenTasks = TasksCache.version();
		seenSlots = ForgeSlotsStore.revision();
		seenCloud = CloudRuntime.revision();
		children.clear();
		bubbles.clear();
		add(newChat);
		Lang l = lang();
		greeting = add(new Bubble(greetingBlocks(l), false, true));
		if (ModelRuntime.shouldAskForCloud() && !consentShown) bubbles.add(add(consentBubble(l)));
		for (Entry e : HISTORY) {
			if (e.user != null) bubbles.add(add(new Bubble(List.of(new Reply.Text(e.user, false)), true, false)));
			if (e.thinking) bubbles.add(add(new Bubble(List.of(new Reply.Text(l.t("Thinking…", "Denke nach…"), true)), false, false)));
			else if (e.reply != null) bubbles.add(add(new Bubble(e.reply.blocks(), false, false)));
		}
		add(input);
		layout();
	}

	/** Hi + the forge in one line + three tips from the tasks + three questions. */
	private List<Reply.Block> greetingBlocks(Lang l) {
		List<Reply.Block> b = new ArrayList<>();
		ForgeCatalog c = ForgeDb.get();
		if (c == null) {
			b.add(new Reply.Text(l.t("Loading the forge data…", "Lade die Forge-Daten…"), true));
			return b;
		}
		long now = System.currentTimeMillis();
		ForgeSlots fs = ForgeSlotsStore.get();
		String forge;
		if (fs.slots().isEmpty()) forge = l.t("I have not seen your forge yet - open it once.", "Deine Forge habe ich noch nicht gesehen - öffne sie einmal.");
		else {
			int ready = fs.ready(now), free = fs.free();
			long next = fs.nextDone(now);
			List<String> parts = new ArrayList<>();
			if (ready > 0) parts.add(l.t("%d ready", "%d fertig", ready));
			if (free > 0) parts.add(l.t("%d free", "%d frei", free));
			if (next > 0) parts.add(l.t("next in %s", "nächster in %s", duration((next - now) / 1000)));
			forge = l.t("Your forge: %s.", "Deine Forge: %s.", parts.isEmpty() ? l.t("all busy", "alles belegt") : String.join(", ", parts));
		}
		b.add(new Reply.Text(l.t("Hi! ", "Hi! ") + forge, false));
		int n = 0;
		for (TaskEngine.Task t : TasksCache.tasks()) {
			if (t.kind() == TaskEngine.Kind.WAIT) continue;
			if (n++ >= 3) break;
			b.add(new Reply.Text(n + ". " + t.title(), false));
		}
		if (n == 0) b.add(new Reply.Text(l.t("No goal yet - say \"add Divan's Drill\".", "Noch kein Ziel - sag \"füge Divan's Drill hinzu\"."), true));
		b.add(new Reply.Actions(List.of(new Reply.Action(l.t("What now?", "Was jetzt?"), Reply.Action.Kind.ASK, l.t("what should I forge now", "was soll ich jetzt forgen")),
				new Reply.Action(l.t("Plan my day", "Plane meinen Tag"), Reply.Action.Kind.ASK, l.t("plan my day", "plane meinen Tag")),
				new Reply.Action(l.t("What is missing?", "Was fehlt?"), Reply.Action.Kind.ASK, l.t("what is missing", "was fehlt")))));
		return b;
	}

	private Bubble consentBubble(Lang l) {
		List<Reply.Block> b = new ArrayList<>();
		b.add(new Reply.Text(l.t("May the online model help when the rules do not understand a sentence?", "Darf das Online-Modell helfen, wenn die Regeln einen Satz nicht verstehen?"), false));
		b.add(new Reply.Text(CloudRuntime.privacy(l), true));
		Bubble bub = new Bubble(b, false, false);
		Button yes = new Button(l.t("Allow", "Erlauben"), Button.Style.FILLED).pill();
		Button no = new Button(l.t("No, stay local", "Nein, lokal bleiben"), Button.Style.PLAIN).pill();
		yes.onClick(() -> decide(true));
		no.onClick(() -> decide(false));
		bub.addButton(yes);
		bub.addButton(no);
		return bub;
	}

	private void decide(boolean allow) {
		Settings s = Settings.get();
		s.onlineModel = allow ? CloudRuntime.ON : CloudRuntime.OFF;
		Settings.changed();
		consentShown = true;
		if (allow) CloudRuntime.refresh();
		dirty = true;
	}

	private void act(Reply.Action a) {
		switch (a.kind()) {
			case APPLY -> ask(lang() == Lang.DE ? "ja" : "yes");
			case CANCEL -> ask(lang() == Lang.DE ? "nein" : "no");
			case ASK -> ask(a.arg());
			case OPEN_ITEM -> nav.open(DashboardPage.ITEM, a.arg());
			case OPEN_PAGE -> nav.open(DashboardPage.byName(a.arg()), null);
		}
	}

	// ------------------------------------------------------------------ layout

	@Override
	protected void layout() {
		int x = b.x() + PAD, w = b.w() - 2 * PAD;
		newChat.bounds(new Rect(b.right() - PAD - Ui.CONTROL_H, b.y() + 2, Ui.CONTROL_H, Ui.CONTROL_H));
		input.bounds(new Rect(x, b.bottom() - PAD - Ui.CONTROL_H, w, Ui.CONTROL_H));
		body = new Rect(b.x(), b.y() + HEAD + 4, b.w(), Math.max(0, input.bounds().y() - GAP - (b.y() + HEAD + 4)));
		List<Bubble> all = new ArrayList<>();
		if (greeting != null) all.add(greeting);
		all.addAll(bubbles);
		int total = 0;
		int[] hs = new int[all.size()];
		for (int i = 0; i < all.size(); i++) {
			Bubble bu = all.get(i);
			int bw = bu.mine ? Math.min(w - 20, bu.preferredWidthFor(w - 20)) : w;
			hs[i] = bu.heightFor(bw);
			total += hs[i] + GAP;
		}
		contentH = total;
		scroll = Math.max(0, Math.min(scroll, Math.max(0, contentH - body.h())));
		// from the bottom up: the newest at the bottom
		int y = body.bottom() + (int) scroll;
		for (int i = all.size() - 1; i >= 0; i--) {
			Bubble bu = all.get(i);
			int bw = bu.mine ? Math.min(w - 20, bu.preferredWidthFor(w - 20)) : w;
			y -= hs[i];
			bu.bounds(new Rect(bu.mine ? b.right() - PAD - bw : x, y, bw, hs[i]));
			bu.visible = y + hs[i] > body.y() && y < body.bottom();
			y -= GAP;
		}
		// when everything fits, the talk starts at the top
		if (contentH < body.h()) {
			int shift = body.h() - contentH;
			for (Bubble bu : all) bu.bounds(new Rect(bu.bounds().x(), bu.bounds().y() - shift, bu.bounds().w(), bu.bounds().h()));
		}
	}

	@Override
	public boolean scroll(Ctx x, double mx, double my, double amount) {
		if (!body.contains(mx, my)) return super.scroll(x, mx, my, amount);
		scroll += (float) amount * 24;
		layout();
		return true;
	}

	@Override
	public void render(Ctx x) {
		if (!visible || b.w() <= 0) return;
		Reply got = arrived;
		Entry pe = pendingEntry;
		if (got != null && pe != null) {
			arrived = null;
			pe.reply = got;
			pe.thinking = false;
			ChatHistory.answer(got, source);
			pendingEntry = null;
			scroll = 0;
			dirty = true;
		}
		ForgePlanCache.poll();
		if (dirty || seenPlan != ForgePlanCache.version() || seenTasks != TasksCache.version() || seenSlots != ForgeSlotsStore.revision()
				|| seenCloud != CloudRuntime.revision()) rebuild();
		x.c.vline(b.x(), b.y(), b.h(), Palette.line());
		x.c.icon(Icon.SPARK, b.x() + PAD, b.y() + 7, 1, Palette.accentText());
		x.c.text("SkyForge AI", b.x() + PAD + 13, b.y() + 8, Typo.Role.HEADING, Palette.text1());
		String way = way();
		x.c.text(Typo.fit(way, b.w() - 2 * PAD - 90 - Ui.CONTROL_H, Typo.Role.MUTED), b.x() + PAD + 13 + Typo.width("SkyForge AI", Typo.Role.HEADING) + 8, b.y() + 8,
				Typo.Role.MUTED, ModelRuntime.route() != null ? Palette.Status.SUCCESS.color() : Palette.text3());
		x.c.pushClip(body);
		for (Widget w : children) if (w instanceof Bubble bu && bu.visible) bu.render(x);
		x.c.popClip();
		input.render(x);
		newChat.render(x);
	}

	/** "Online · Claude Sonnet 5.5", "Local · Qwen 3.5 4B", "Own key · …", "Offline · rules". */
	private static String way() {
		ModelRuntime.Route r = ModelRuntime.route();
		if (r == null) return "Offline · rules";
		Settings s = Settings.get();
		return switch (r) {
			case CLOUD -> "Online" + (CloudRuntime.model().isEmpty() ? "" : " · " + ModelNames.display(CloudRuntime.model()));
			case LOCAL -> "Local · " + ModelNames.display(s.modelName);
			case KEY -> "Own key · " + ModelNames.display(s.keyModel);
		};
	}

	@Override
	public Widget hit(double mx, double my) {
		if (!visible || !b.contains(mx, my)) return null;
		if (input.bounds().contains(mx, my)) return input.hit(mx, my);
		if (newChat.bounds().contains(mx, my)) return newChat.hit(mx, my);
		if (!body.contains(mx, my)) return this;
		for (Widget w : children) {
			if (w instanceof Bubble bu && bu.visible && bu.bounds().contains(mx, my)) {
				Widget h = bu.hit(mx, my);
				if (h != null) return h;
			}
		}
		return this;
	}

	static String duration(long seconds) {
		if (seconds <= 0) return "0m";
		long d = seconds / 86_400, h = seconds / 3600 % 24, m = seconds / 60 % 60;
		if (d > 0) return d + "d" + (h > 0 ? " " + h + "h" : "");
		if (h > 0) return h + "h" + (m > 0 ? " " + m + "m" : "");
		return Math.max(1, m) + "m";
	}

	// ------------------------------------------------------------------ a bubble

	/** One message as a bubble: text lines, table rows, bars, item chips with pictures, buttons as pills. */
	private final class Bubble extends Panel {
		final boolean mine, greet;
		private final List<Widget> rows = new ArrayList<>();
		private final List<Button> buttons = new ArrayList<>();
		private final List<String> plain = new ArrayList<>();

		Bubble(List<Reply.Block> blocks, boolean mine, boolean greet) {
			this.mine = mine;
			this.greet = greet;
			for (Reply.Block blk : blocks) {
				switch (blk) {
					case Reply.Text t -> {
						plain.add(t.text());
						rows.add(add(new Label(t.text(), t.muted() ? Typo.Role.MUTED : Typo.Role.BODY).wrap()));
					}
					case Reply.Table t -> {
						for (List<String> row : t.rows()) rows.add(add(new Label(String.join("  ·  ", row), Typo.Role.BODY).wrap()));
					}
					case Reply.Progress p -> {
						rows.add(add(new Label(p.label(), Typo.Role.MUTED)));
						rows.add(add(new ProgressBar((float) p.value())));
					}
					case Reply.Items i -> {
						for (String id : i.ids()) {
							if (rows.stream().filter(r -> r instanceof Chip).count() >= 6) break;
							ForgeCatalog c = ForgeDb.get();
							ForgeItem it = c == null ? null : c.item(id);
							if (it != null) rows.add(add(new Chip(it)));
						}
					}
					case Reply.Actions a -> {
						for (Reply.Action act : a.actions()) {
							Button bt = new Button(act.label(), act.kind() == Reply.Action.Kind.APPLY ? Button.Style.FILLED : Button.Style.TINTED).pill();
							bt.onClick(() -> act(act));
							addButton(bt);
						}
					}
				}
			}
		}

		void addButton(Button bt) {
			buttons.add(add(bt));
		}

		int preferredWidthFor(int max) {
			int w = 0;
			for (String t : plain) w = Math.max(w, Typo.width(t, Typo.Role.BODY));
			return Math.max(40, Math.min(max, w + 2 * PAD + 2));
		}

		int heightFor(int w) {
			int inner = w - 2 * PAD, h = PAD;
			for (Widget r : rows) h += rowH(r, inner) + 3;
			h += buttonsHeight(inner);
			return h + PAD - 3;
		}

		private int rowH(Widget r, int inner) {
			if (r instanceof Label l) return l.heightFor(inner);
			if (r instanceof ProgressBar) return ProgressBar.H;
			return Chip.H;
		}

		private int buttonsHeight(int inner) {
			if (buttons.isEmpty()) return 0;
			int lines = 1, x = 0;
			for (Button bt : buttons) {
				int bw = bt.preferredWidth();
				if (x > 0 && x + bw > inner) {
					lines++;
					x = 0;
				}
				x += bw + 4;
			}
			return 2 + lines * (Ui.PILL_H + 4);
		}

		@Override
		protected void layout() {
			int inner = b.w() - 2 * PAD, y = b.y() + PAD;
			for (Widget r : rows) {
				int h = rowH(r, inner);
				r.bounds(new Rect(b.x() + PAD, y, r instanceof Chip ch ? Math.min(inner, ch.preferredWidth()) : inner, h));
				y += h + 3;
			}
			int bx = b.x() + PAD;
			y += 2;
			for (Button bt : buttons) {
				int bw = Math.min(inner, bt.preferredWidth());
				if (bx > b.x() + PAD && bx + bw > b.x() + PAD + inner) {
					bx = b.x() + PAD;
					y += Ui.PILL_H + 4;
				}
				bt.bounds(new Rect(bx, y, bw, Ui.PILL_H));
				bx += bw + 4;
			}
		}

		@Override
		public void render(Ctx x) {
			int bg = mine ? Palette.accentSoft() : greet ? Argb.fade(Palette.surface(), 0.9f) : Palette.surface();
			x.c.round(b, 7, bg);
			if (!mine) x.c.outline(b, 7, x.c.hair(), Palette.line());
			renderChildren(x);
		}
	}

	/** An item as a small chip: picture and name; a click opens the item. */
	private final class Chip extends Widget {
		static final int H = 18;
		private final ForgeItem item;
		private final String name;

		Chip(ForgeItem item) {
			this.item = item;
			this.name = Typo.fit(item.name(), 140, Typo.Role.BODY);
			tooltip = "Open " + item.name();
		}

		@Override
		public int preferredWidth() {
			return 22 + Typo.width(name, Typo.Role.BODY) + 8;
		}

		@Override
		public boolean interactive() {
			return true;
		}

		@Override
		public boolean mouseDown(Ctx x, double mx, double my, int button) {
			if (button != 0) return false;
			nav.open(DashboardPage.ITEM, item.id());
			return true;
		}

		@Override
		public void render(Ctx x) {
			x.c.round(b, H / 2f, x.hover == this ? Palette.hover() : Palette.control());
			ItemIcon.draw(x, item, new Rect(b.x() + 3, b.y() + 1, 16, 16));
			x.c.text(name, b.x() + 22, b.y() + (H - 7) / 2, Typo.Role.BODY, Palette.text1());
		}
	}
}
