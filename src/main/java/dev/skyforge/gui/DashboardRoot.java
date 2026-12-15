package dev.skyforge.gui;

import dev.skyforge.config.Settings;
import dev.skyforge.forge.ForgeDb;
import dev.skyforge.gui.page.ComingSoonPage;
import dev.skyforge.gui.page.GalleryPage;
import dev.skyforge.gui.page.HomePage;
import dev.skyforge.gui.page.Page;
import dev.skyforge.gui.page.SettingsPage;
import dev.skyforge.ui.Argb;
import dev.skyforge.ui.Icon;
import dev.skyforge.ui.Motion;
import dev.skyforge.ui.Palette;
import dev.skyforge.ui.Rect;
import dev.skyforge.ui.Typo;
import dev.skyforge.ui.Ui;
import dev.skyforge.ui.widget.Badge;
import dev.skyforge.ui.widget.Ctx;
import dev.skyforge.ui.widget.Widget;
import dev.skyforge.ui.widget.IconButton;
import dev.skyforge.ui.widget.Panel;
import dev.skyforge.ui.widget.TextField;

import java.util.EnumMap;
import java.util.Map;

/**
 * Der Rahmen des Dashboards (seit 15.12.2026): Kopfzeile (Logo, Zurück, Titel, breite Suche, Profil, Assistent, Zahnrad), darunter
 * die Seiten als Reiter ({@link TabBar}), dann Hauptfenster und Assistent. Wird es schmal, klappt der Assistent ein.
 */
final class DashboardRoot extends Panel implements Nav {
	private final Ctx ctx;
	private final TabBar tabs;
	private final ForgeAssistantPanel assistant;
	private final PageHost host = new PageHost();
	private final TextField search;
	private final ProfileButton profile;
	private final IconButton assistToggle;
	private final IconButton gear;
	private final DataStatus dataStatus;
	private final Map<DashboardPage, Page> pages = new EnumMap<>(DashboardPage.class);

	private DashboardPage current = DashboardPage.HOME;
	private String currentArg;
	private final IconButton backButton;
	/** Verlauf: Seite, Argument, Scroll-Stand. */
	private record Entry(DashboardPage page, String arg, float scroll) {}
	private final java.util.ArrayDeque<Entry> history = new java.util.ArrayDeque<>();
	private SearchResults searchResults;
	private Rect dash = Rect.ZERO, header = Rect.ZERO;
	private String shownTitle = "", shownTitleSource = "";
	/** Where the title starts without the back button, and where the search ends. */
	private int titleX, searchRight;

	DashboardRoot(Ctx ctx) {
		this.ctx = ctx;
		tabs = add(new TabBar(this::select));
		assistant = add(new ForgeAssistantPanel(this));
		add(host);
		search = add(TextField.search("Search items and pages (Ctrl+K)"));
		search.onChange(this::searchChanged);
		search.onSubmit(s -> {
			if (searchResults != null && ctx.overlays.top() == searchResults) searchResults.confirmKey(ctx);
		});
		backButton = add(new IconButton(Icon.CHEVRON_LEFT, "Back (Alt+Left)"));
		backButton.onClick(this::back);
		profile = add(new ProfileButton());
		assistToggle = add(new IconButton(Icon.SPARK, "Assistant"));
		assistToggle.onClick(this::toggleAssistant);
		dataStatus = add(new DataStatus());
		ForgeDb.request(); // forge data loads in the background the first time the dashboard opens
		gear = add(new IconButton(Icon.GEAR, "Settings"));
		gear.onClick(() -> select(current == DashboardPage.SETTINGS ? DashboardPage.HOME : DashboardPage.SETTINGS));
	}

	/** Aktuelle Seite (Selbsttest). */
	Page currentPage() {
		return pages.get(current);
	}

	/** Seite scrollen (Selbsttest). */
	void scrollPage(float y) {
		host.scroll().scrollTo(y);
	}

	TextField search() {
		return search;
	}

	/** Ctrl+K / Ctrl+F: the search is ready to type; nothing typed yet shows every page. */
	void openSearch() {
		ctx.focus(search);
		if (search.value().isBlank()) results("");
		else searchChanged(search.value());
	}

	/** Ctrl+1 … 9: the tab with that number (from 0). */
	boolean selectTab(int i) {
		if (i < 0 || i >= DashboardPage.tabs().size()) return false;
		select(DashboardPage.tabs().get(i));
		return true;
	}

	DashboardPage current() {
		return current;
	}

	private void toggleAssistant() {
		Settings s = Settings.get();
		if (!s.assistantOpen) {
			s.assistantOpen = true;
			Settings.changed();
			if (!assistantFits()) {
				ctx.overlays.toast("Not enough room: make the window wider or the size smaller", Icon.INFO, Palette.Status.WARNING);
			}
		} else {
			s.assistantOpen = false;
			Settings.changed();
		}
	}

	private boolean assistantFits() {
		return dash.w() - Ui.ASSIST_W >= Ui.MAIN_MIN_W;
	}

	/** Reiter, Zahnrad: wie {@link #open} ohne Argument. */
	void select(DashboardPage p) {
		open(p, null);
	}

	@Override
	public void open(DashboardPage p, String arg) {
		if (started) {
			history.push(new Entry(current, currentArg, host.scroll().scrollTarget()));
			while (history.size() > 50) history.removeLast();
		}
		show(p, arg, 0f);
	}

	@Override
	public boolean back() {
		Entry e = history.poll();
		if (e == null) return false;
		show(e.page, e.arg, e.scroll);
		return true;
	}

	private boolean started;

	private void show(DashboardPage p, String arg, float scrollY) {
		started = true;
		ctx.overlays.closeAll();
		ctx.focus(null);
		current = p;
		currentArg = arg;
		Page page = pages.computeIfAbsent(p, this::create);
		page.open(arg);
		tabs.active(p == DashboardPage.ITEM ? DashboardPage.ITEMS : p);
		gear.active = p == DashboardPage.SETTINGS;
		backButton.visible = !history.isEmpty();
		host.show(ctx, p, page, scrollY);
		layoutHeaderTitle();
		if (p != DashboardPage.GALLERY) {
			Settings.get().lastPage = (p == DashboardPage.ITEM ? DashboardPage.ITEMS : p).name();
			Settings.save();
		}
	}

	/** Suche in der Kopfzeile: Seiten und Treffer als Liste darunter, Pfeiltasten wählen, Enter öffnet. */
	private void searchChanged(String text) {
		if (text == null || text.isBlank()) {
			if (searchResults != null) ctx.overlays.close(searchResults);
			return;
		}
		results(text);
	}

	private void results(String text) {
		dev.skyforge.forge.ForgeCatalog d = ForgeDb.get();
		java.util.List<dev.skyforge.forge.ForgeItem> hits = d == null || text.isBlank() ? java.util.List.of()
				: dev.skyforge.forge.ForgeQuery.search(d, text, 40);
		java.util.List<DashboardPage> found = DashboardPage.find(text, false);
		if (found.isEmpty() && hits.isEmpty()) found = DashboardPage.find(text, true);
		if (searchResults == null || ctx.overlays.top() != searchResults) {
			searchResults = new SearchResults(search.bounds(), (page, arg) -> {
				search.value("");
				open(page, arg);
			});
			ctx.overlays.open(searchResults);
		}
		searchResults.set(found, hits);
	}

	private Page create(DashboardPage p) {
		return switch (p) {
			case SETTINGS -> new SettingsPage(ctx, this::select);
			case GALLERY -> new GalleryPage(ctx, this::select);
			case ITEMS -> new dev.skyforge.gui.page.ItemsPage(ctx, this);
			case ITEM -> new dev.skyforge.gui.page.ItemPage(ctx, this);
			case PLANNER -> new dev.skyforge.gui.page.ForgePlannerPage(ctx, this);
			case HOME -> new HomePage(ctx, this);
			case MATERIALS -> new dev.skyforge.gui.page.MaterialsPage(ctx, this);
			case FORGE -> new dev.skyforge.gui.page.ForgePage(ctx, this);
			case TASKS -> new dev.skyforge.gui.page.TasksPage(ctx, this);
			case HUD -> new dev.skyforge.gui.page.HudPage(ctx);
			default -> new ComingSoonPage(ctx, p);
		};
	}

	/** Layout des ganzen Rahmens im Dashboard-Rechteck. */
	void place(Rect dash) {
		this.dash = dash;
		bounds(dash);
	}

	@Override
	protected void layout() {
		Settings s = Settings.get();
		Rect d = dash;
		header = new Rect(d.x(), d.y(), d.w(), Ui.HEADER_H);
		tabs.bounds(new Rect(d.x(), header.bottom(), d.w(), Ui.TABS_H));
		int bodyY = tabs.bounds().bottom();
		int bodyH = Math.max(0, d.bottom() - bodyY);

		int assistW = s.assistantOpen && assistantFits() ? Ui.ASSIST_W : 0; // schmal: der Assistent klappt ein
		if (s.assistantOpen && s.assistantWide) assistW = d.w(); // the wide chat (redesign R4): the page steps aside
		assistant.visible = assistW > 0;
		assistant.bounds(new Rect(d.right() - assistW, bodyY, assistW, bodyH));
		host.bounds(new Rect(d.x(), bodyY, Math.max(0, d.w() - assistW), bodyH));
		assistToggle.active = assistW > 0;
		assistToggle.tooltip = assistW > 0 ? "Hide assistant" : "Show assistant";

		// Kopfzeile von rechts nach links
		int cy = header.y() + (header.h() - Ui.CONTROL_H) / 2;
		int x = header.right() - Ui.S12;
		gear.bounds(new Rect(x - Ui.CONTROL_H, cy, Ui.CONTROL_H, Ui.CONTROL_H));
		x = gear.bounds().x() - Ui.S4;
		assistToggle.bounds(new Rect(x - Ui.CONTROL_H, cy, Ui.CONTROL_H, Ui.CONTROL_H));
		x = assistToggle.bounds().x() - Ui.S8;
		int pw = d.w() >= 560 ? profile.preferredWidth() : 84;
		profile.bounds(new Rect(x - pw, cy, pw, Ui.CONTROL_H));
		searchRight = profile.bounds().x() - Ui.S8;
		titleX = d.x() + Ui.S12 + 20 + Ui.S8;
		backButton.bounds(new Rect(titleX - 2, cy, Ui.CONTROL_H, Ui.CONTROL_H));
		int stW = dataStatus.preferredWidth();
		dataStatus.bounds(new Rect(searchRight - stW, header.y() + (header.h() - Badge.H) / 2, stW, Badge.H));
		layoutHeaderTitle();
	}

	private int titleStart() {
		return backButton.visible ? backButton.bounds().right() + Ui.S8 : titleX;
	}

	/** Titel (Name der Mod, auf Unterseiten deren Titel), die Suche im ganzen Platz daneben, die Zeile rechts neben den Reitern. */
	private void layoutHeaderTitle() {
		int right = dataStatus.visible ? dataStatus.bounds().x() - Ui.S8 : searchRight;
		int tx = titleStart();
		Page p = pages.get(current);
		String title = p != null && p.title() != null ? p.title() : current.group != null ? "SkyForge" : current.label;
		shownTitle = Typo.fit(title, Math.max(0, (right - tx) / 2 - Ui.S16), Typo.Role.TITLE);
		int sx = tx + Typo.width(shownTitle, Typo.Role.TITLE) + Ui.S16;
		search.bounds(new Rect(sx, header.y() + (header.h() - Ui.CONTROL_H) / 2, Math.max(0, right - sx), Ui.CONTROL_H));
		String sub = p != null ? p.subtitle() : null;
		tabs.note(sub == null || !Settings.get().expertMode ? current.purpose : sub);
	}

	/** Loading state of the forge data in der Kopfzeile; verschwindet, sobald sie bereit sind. */
	private final class DataStatus extends Widget {
		private ForgeDb.State shown = null;
		private String text = "";
		private int textW;

		@Override
		public int preferredWidth() {
			return Typo.width("Loading forge data", Typo.Role.BODY) + 22;
		}

		@Override
		public boolean interactive() {
			return visible;
		}

		void update() {
			ForgeDb.State st = ForgeDb.state();
			if (st == shown) return;
			shown = st;
			visible = st != ForgeDb.State.READY;
			text = st == ForgeDb.State.FAILED ? "Forge data error" : "Loading forge data";
			textW = Typo.width(text, Typo.Role.BODY);
			tooltip = st == ForgeDb.State.FAILED ? "Could not load the forge data: " + ForgeDb.error() + ". Everything else works." : null;
			layoutHeaderTitle();
		}

		@Override
		public void render(Ctx x) {
			boolean failed = shown == ForgeDb.State.FAILED;
			int col = failed ? Palette.theme().danger() : Palette.theme().info();
			x.c.round(b, b.h() / 2f, Argb.fade(col, 0.18f));
			// pulsierender Punkt (bei Effects aus: ruhig)
			float pulse = Motion.off() || failed ? 1f : 0.55f + 0.45f * (float) Math.abs(Math.sin(System.nanoTime() / 3.0e8));
			x.c.round(b.x() + 6, b.y() + b.h() / 2f - 2, 4, 4, 2, Argb.fade(col, pulse));
			x.c.text(text, b.x() + 14, b.y() + (b.h() - Typo.capHeight(Typo.Role.BODY)) / 2, Typo.Role.BODY,
					Palette.theme().dark() ? col : Argb.shade(col, -0.25f));
		}
	}

	/** Titel neu setzen (when a page knows its title late). */
	void refreshTitle() {
		layoutHeaderTitle();
	}

	@Override
	public void render(Ctx x) {
		dataStatus.update();
		Page cp = pages.get(current);
		if (cp != null && cp.title() != null && !shownTitleSource.equals(cp.title())) {
			shownTitleSource = cp.title();
			layoutHeaderTitle();
		}
		// Fenster: Schatten + Grundfläche in einem Element
		x.c.shadow(dash.x(), dash.y(), dash.w(), dash.h(), Ui.R_WINDOW, 18, 6, Math.max(Palette.theme().shadow(), 0x26000000));
		x.c.round(dash, Ui.R_WINDOW, Palette.window());
		x.c.outline(dash, Ui.R_WINDOW, x.c.hair(), Palette.line());
		x.c.pushClip(dash);
		// Kopfzeile
		x.c.hline(dash.x(), header.bottom() - x.c.hair(), dash.w(), Palette.line());
		Rect tile = new Rect(dash.x() + Ui.S12, header.y() + (header.h() - 20) / 2, 20, 20);
		dev.skyforge.ui.Logo.draw(x.c, tile.x(), tile.y(), tile.w());
		int ty = header.y() + (header.h() - Typo.capHeight(Typo.Role.TITLE)) / 2;
		x.c.text(shownTitle, titleStart(), ty, Typo.Role.TITLE, Palette.text1());
		renderChildren(x);
		x.c.popClip();
	}
}
