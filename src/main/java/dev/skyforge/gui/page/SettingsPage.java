package dev.skyforge.gui.page;

import dev.skyforge.SkyForge;
import dev.skyforge.config.Settings;
import dev.skyforge.gui.DashboardPage;
import dev.skyforge.input.SkyForgeKeys;
import dev.skyforge.ui.Argb;
import dev.skyforge.ui.Icon;
import dev.skyforge.ui.Palette;
import dev.skyforge.ui.Rect;
import dev.skyforge.ui.Theme;
import dev.skyforge.ui.Typo;
import dev.skyforge.ui.Ui;
import dev.skyforge.ui.widget.Badge;
import dev.skyforge.ui.widget.Button;
import dev.skyforge.ui.widget.Card;
import dev.skyforge.ui.widget.Ctx;
import dev.skyforge.ui.widget.Label;
import dev.skyforge.ui.widget.ListRow;
import dev.skyforge.ui.widget.Panel;
import dev.skyforge.ui.widget.Segmented;
import dev.skyforge.ui.widget.IconButton;
import dev.skyforge.ui.widget.SettingRow;
import dev.skyforge.ui.widget.Slider;
import dev.skyforge.ui.widget.Swatches;
import dev.skyforge.ui.widget.Tabs;
import dev.skyforge.ui.widget.TextField;
import dev.skyforge.ui.widget.Toggle;
import dev.skyforge.ui.widget.Widget;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Einstellungen (Zahnrad): Appearance, General, About. Jede Änderung wird sofort gespeichert und live angewandt. */
public final class SettingsPage extends Page {
	private static final String[] TABS = {"Appearance", "General", "Assistant", "About"};
	private final Tabs tabs;
	private final Consumer<DashboardPage> navigate;
	private int tab;
	private final List<Card> cards = new ArrayList<>();
	private final List<List<Widget>> cardRows = new ArrayList<>();
	/** Gleicht Bedienelemente mit den Einstellungen ab (falls sie anderswo geändert wurden, z. B. Seitenleisten-Knopf). */
	private final List<Runnable> sync = new ArrayList<>();
	/** Redesign R6: one search over every setting of every tab, "Changed" (only what differs from the start), reset per entry. */
	private final TextField search = TextField.search("Search settings…");
	private final Button changed = new Button("Changed", Button.Style.PLAIN);
	private String query = "";
	private boolean onlyChanged;

	public SettingsPage(Ctx ctx, Consumer<DashboardPage> navigate) {
		super(ctx);
		this.navigate = navigate;
		tabs = add(new Tabs(TABS, 0, i -> {
			ctx.focus(null);
			tab = i;
			build();
			requestLayout();
		}));
		search.onChange(q -> {
			query = q == null ? "" : q.strip();
			build();
			requestLayout();
		});
		changed.tooltip = "Only what you changed from the start";
		changed.onClick(() -> {
			onlyChanged = !onlyChanged;
			build();
			requestLayout();
		});
		build();
	}

	@Override
	public String subtitle() {
		return "Appearance and behaviour";
	}

	// ------------------------------------------------------------------ Inhalt

	private void build() {
		children.clear();
		children.add(search);
		children.add(changed);
		children.add(tabs);
		cards.clear();
		cardRows.clear();
		sync.clear();
		changed.label(onlyChanged ? "Changed ✓" : "Changed");
		if (!query.isEmpty() || onlyChanged) {
			tabs.visible = false;
			results();
			return;
		}
		tabs.visible = Settings.get().expertMode;
		if (!Settings.get().expertMode) {
			simple();
			return;
		}
		switch (tab) {
			case 0 -> appearance();
			case 1 -> general();
			case 2 -> assistant();
			default -> about();
		}
	}

	/** Einfach-Modus: eine Seite, höchstens zehn Schalter. "Expert mode" zeigt alle Reiter wie bisher. */
	private void simple() {
		Settings s = Settings.get();
		Card c = card("Settings");
		row(c, new SettingRow("Expert mode", "Shows every page and every setting", new Toggle(s.expertMode, v -> {
			s.expertMode = v;
			Settings.changed();
		})));
		String[] themeNames = new String[Theme.ALL.length];
		int themeSel = 0;
		for (int i = 0; i < Theme.ALL.length; i++) {
			themeNames[i] = Theme.ALL[i].label();
			if (Theme.ALL[i].id().equals(s.theme)) themeSel = i;
		}
		if (!dev.skyforge.ui.SkyGlassLook.present()) {
			row(c, new SettingRow("Theme", null, new Segmented(themeNames, themeSel, i -> {
				s.theme = Theme.ALL[i].id();
				Settings.changed();
			})));
		}
		boolean cloud = dev.skyforge.gui.CloudRuntime.available();
		row(c, new SettingRow("Claude", "Answers what the rules do not understand (online)", new Toggle(cloud && dev.skyforge.gui.CloudRuntime.ON.equals(s.onlineModel), v -> {
			s.onlineModel = v ? dev.skyforge.gui.CloudRuntime.ON : dev.skyforge.gui.CloudRuntime.OFF;
			Settings.changed();
			if (v) dev.skyforge.gui.CloudRuntime.refresh();
		})));
		String[] sizes = {Settings.SIZE_SMALL, Settings.SIZE_NORMAL, Settings.SIZE_LARGE};
		row(c, new SettingRow("Size", null, new Segmented(new String[] {"Small", "Normal", "Large"}, indexOf(sizes, s.size), i -> {
			s.size = sizes[i];
			Settings.changed();
		})));
	}

	/**
	 * The search: every setting whose name, note, page or group holds the words (or, with "Changed", every one that differs from the
	 * start), grouped by page, each with its control - it acts at once, so what you set is what you see - and "↺" back to the start.
	 */
	@SuppressWarnings("unchecked")
	private void results() {
		String[] words = query.toLowerCase(java.util.Locale.ROOT).split("\\s+");
		java.util.Map<String, Card> byPage = new java.util.LinkedHashMap<>();
		int found = 0;
		for (java.util.Map<String, Object> e : dev.skyforge.compat.SettingsExport.list()) {
			Object now = ((java.util.function.Supplier<Object>) e.get("get")).get(), def = e.get("default");
			boolean differs = def != null && !sameValue(now, def);
			if (onlyChanged && !differs) continue;
			String hay = (e.get("label") + " " + e.getOrDefault("hint", "") + " " + e.get("page") + " " + e.get("group")).toLowerCase(java.util.Locale.ROOT);
			boolean all = true;
			for (String w : words) if (!w.isEmpty() && !hay.contains(w)) all = false;
			if (!all) continue;
			Card c = byPage.computeIfAbsent((String) e.get("page"), this::card);
			row(c, new SettingRow((String) e.get("label"), (String) e.get("hint"), control(e, now, def, differs)));
			found++;
		}
		if (found == 0) {
			Card none = card(onlyChanged && query.isEmpty() ? "Nothing changed" : "Nothing found");
			row(none, new Label(onlyChanged && query.isEmpty() ? "Every setting is as it was at the start." : "No setting matches \"" + query
					+ "\". Try one word, like \"hud\" or \"title\".", Typo.Role.MUTED).wrap());
		}
		if (onlyChanged && found > 0) {
			final int count = found;
			Card all = card("All of them");
			Button reset = new Button("Reset all " + count, Button.Style.PLAIN);
			reset.onClick(() -> ctx.overlays.open(new dev.skyforge.ui.overlay.DialogOverlay("Reset " + count + " settings?",
					"They go back to how they were at the start. Your plans and data stay.", "Reset", true, () -> {
						for (java.util.Map<String, Object> e : dev.skyforge.compat.SettingsExport.list()) {
							Object d = e.get("default");
							if (d != null) ((java.util.function.Consumer<Object>) e.get("set")).accept(d);
						}
						Settings.changed();
						build();
						requestLayout();
					})));
			row(all, new SettingRow("Back to the start", "Every setting listed above", new Fixed(reset, Math.max(90, reset.preferredWidth()))));
		}
	}

	private static boolean sameValue(Object a, Object b) {
		if (a instanceof Number x && b instanceof Number y) return Math.abs(x.doubleValue() - y.doubleValue()) < 1e-9;
		return java.util.Objects.equals(a, b);
	}

	/** The control of one entry; with "↺" next to it when it differs from the start. */
	@SuppressWarnings("unchecked")
	private Widget control(java.util.Map<String, Object> e, Object now, Object def, boolean differs) {
		java.util.function.Consumer<Object> set = (java.util.function.Consumer<Object>) e.get("set");
		Runnable done = () -> {
			Settings.changed();
			build();
			requestLayout();
		};
		Widget w;
		switch ((String) e.get("kind")) {
			case "toggle" -> w = new Toggle(Boolean.TRUE.equals(now), v -> {
				set.accept(v);
				done.run();
			});
			case "choice" -> {
				java.util.List<String> opts = (java.util.List<String>) e.get("options");
				String[] o = opts.toArray(String[]::new);
				int sel = Math.max(0, opts.indexOf(String.valueOf(now)));
				java.util.function.IntConsumer pick = i -> {
					set.accept(o[i]);
					done.run();
				};
				w = o.length <= 3 ? new Segmented(o, sel, pick) : new Fixed(new dev.skyforge.ui.widget.Dropdown(o, sel, pick), 130);
			}
			case "slider" -> w = new Fixed(new Slider(((Number) e.get("min")).doubleValue(), ((Number) e.get("max")).doubleValue(),
					((Number) e.get("step")).doubleValue(), now instanceof Number n ? n.doubleValue() : 0, v -> {
						set.accept(v);
						Settings.changed();
					}), 120);
			default -> w = new Label("", Typo.Role.MUTED);
		}
		if (!differs) return w;
		IconButton back = new IconButton(Icon.RESET, "Back to the start");
		back.onClick(() -> {
			set.accept(def);
			done.run();
		});
		return new WithReset(w, back);
	}

	/** A control and its "↺" button side by side. */
	private static final class WithReset extends Panel {
		private final Widget control, reset;

		WithReset(Widget control, Widget reset) {
			this.control = add(control);
			this.reset = add(reset);
		}

		@Override
		public int preferredWidth() {
			return control.preferredWidth() + Ui.S4 + Ui.CONTROL_H;
		}

		@Override
		public int preferredHeight() {
			return Math.max(control.preferredHeight(), Ui.CONTROL_H);
		}

		@Override
		protected void layout() {
			int cw = control.preferredWidth();
			reset.bounds(new Rect(b.right() - Ui.CONTROL_H, b.y() + (b.h() - Ui.CONTROL_H) / 2, Ui.CONTROL_H, Ui.CONTROL_H));
			control.bounds(new Rect(reset.bounds().x() - Ui.S4 - cw, b.y(), cw, b.h()));
		}
	}

	private Card card(String title) {
		Card c = add(new Card(title));
		cards.add(c);
		cardRows.add(new ArrayList<>());
		return c;
	}

	private void row(Card c, Widget w) {
		c.add(w);
		cardRows.get(cards.indexOf(c)).add(w);
	}

	private void appearance() {
		Settings s = Settings.get();
		if (dev.skyforge.ui.SkyGlassLook.present()) {
			// with SkyGlass the look (glass, accent, effects) comes from there and follows it at once (redesign R2)
			Card from = card("Look");
			row(from, new Label("Colours, glass and effects come from SkyGlass. Change them in SkyGlass › Look; SkyForge follows at once.",
					Typo.Role.MUTED).wrap());
		} else {
			lookCards(s);
		}
		layoutCards(s);
	}

	private void lookCards(Settings s) {
		Card look = card("Look");
		String[] themeNames = new String[Theme.ALL.length];
		int themeSel = 0;
		for (int i = 0; i < Theme.ALL.length; i++) {
			themeNames[i] = Theme.ALL[i].label();
			if (Theme.ALL[i].id().equals(s.theme)) themeSel = i;
		}
		row(look, new SettingRow("Theme", null, new Segmented(themeNames, themeSel, i -> {
			s.theme = Theme.ALL[i].id();
			Settings.changed();
		})));
		Swatches sw = new Swatches(Palette.ACCENTS, Palette.ACCENT_NAMES, s.accent, rgb -> {
			s.accent = rgb;
			Settings.changed();
		});
		row(look, new SettingRow("Accent", null, sw));
		TextField hex = new TextField("#RRGGBB").maxLength(7);
		hex.value(Argb.hex(s.accent));
		hex.onSubmit(v -> {
			int rgb = Argb.parseHex(v);
			if (rgb < 0) {
				ctx.overlays.toast("Use a colour like #40C8E0", Icon.WARNING, Palette.Status.WARNING);
				return;
			}
			s.accent = rgb;
			sw.selectedRgb = rgb;
			Settings.changed();
			ctx.overlays.toast("Accent colour set", Icon.CHECK, Palette.Status.SUCCESS);
		});
		row(look, new SettingRow("Custom accent", "Type a hex colour and press Enter", new Fixed(hex, 84)));
		row(look, new SettingRow("Background", "Behind the dashboard. Blur follows Minecraft's menu blur option",
				new Segmented(new String[] {"Dim", "Blur"}, Settings.BACKDROP_BLUR.equals(s.backdrop) ? 1 : 0, i -> {
					s.backdrop = i == 1 ? Settings.BACKDROP_BLUR : Settings.BACKDROP_DIM;
					Settings.changed();
				})));

	}

	private void layoutCards(Settings s) {
		Card layout = card("Layout");
		String[] sizes = {Settings.SIZE_SMALL, Settings.SIZE_NORMAL, Settings.SIZE_LARGE};
		row(layout, new SettingRow("Size", "Scales the whole dashboard in whole screen pixels",
				new Segmented(new String[] {"Small", "Normal", "Large"}, indexOf(sizes, s.size), i -> {
					s.size = sizes[i];
					Settings.changed();
				})));
		Toggle side = new Toggle(s.sidebarExpanded, v -> {
			s.sidebarExpanded = v;
			Settings.changed();
		});
		sync.add(() -> side.on = Settings.get().sidebarExpanded);
		row(layout, new SettingRow("Sidebar labels", "Show page names next to the icons", side));
		Toggle assist = new Toggle(s.assistantOpen, v -> {
			s.assistantOpen = v;
			Settings.changed();
		});
		sync.add(() -> assist.on = Settings.get().assistantOpen);
		row(layout, new SettingRow("Assistant", "The column on the right; folds away first when space is short", assist));

		if (dev.skyforge.ui.SkyGlassLook.present()) return;
		Card motion = card("Motion");
		String[] fx = {Settings.FX_OFF, Settings.FX_MINIMAL, Settings.FX_FULL};
		row(motion, new SettingRow("Effects", "Off: everything jumps. Minimal: soft movement. Full: a little extra shine",
				new Segmented(new String[] {"Off", "Minimal", "Full"}, indexOf(fx, s.effects), i -> {
					s.effects = fx[i];
					Settings.changed();
				})));
	}

	private void general() {
		Settings s = Settings.get();
		Card mode = card("Mode");
		row(mode, new SettingRow("Expert mode", "Off: the simple dashboard for new players", new Toggle(s.expertMode, v -> {
			s.expertMode = v;
			Settings.changed();
		})));
		Card keys = card("Keys and commands");
		Button keyBtn = new Button(SkyForgeKeys.openKey().getTranslatedKeyMessage().getString(), Button.Style.PLAIN);
		keyBtn.tooltip = "Change in Minecraft's Controls";
		sync.add(() -> keyBtn.label(SkyForgeKeys.openKey().getTranslatedKeyMessage().getString()));
		keyBtn.onClick(() -> {
			Minecraft mc = Minecraft.getInstance();
			mc.gui.setScreen(new KeyBindsScreen(mc.gui.screen(), mc.options));
		});
		row(keys, new SettingRow("Open dashboard", "Press again to close", new Fixed(keyBtn, Math.max(44, keyBtn.preferredWidth()))));
		row(keys, new SettingRow("Commands", null, new Label("/skyforge  ·  /skyf", Typo.Role.MUTED)));
		row(keys, new SettingRow("Show the way", "To the next raw material your plan needs; a line in the game, nothing moves for you", new Label("G", Typo.Role.MUTED)));
		row(keys, new SettingRow("Menu dump", "In any menu or your inventory", new Label("Ctrl+Shift+F", Typo.Role.MUTED)));
		row(keys, new SettingRow("Scoreboard and tab dump", null, new Label("/skyforge dump", Typo.Role.MUTED)));

		Card start = card("Start");
		row(start, new SettingRow("Remember last page", "Open the dashboard where you left it", new Toggle(s.rememberLastPage, v -> {
			s.rememberLastPage = v;
			Settings.changed();
		})));
		Button gallery = new Button("Open", Button.Style.TINTED);
		gallery.onClick(() -> navigate.accept(DashboardPage.GALLERY));
		row(start, new SettingRow("Component gallery", "Every building block in every state (/skyforge ui)", new Fixed(gallery, 60)));
	}

	private static volatile String testResult = "";
	private int seenModel = -1;

	/**
	 * The assistant: everyone uses Claude online through the author's service (owner, 30.11.2026: no local model, no own key). Here only
	 * whether it may be asked at all (consent), whether it writes the first sentence, and a test. Without the service or consent the
	 * rules answer.
	 */
	private void assistant() {
		Settings s = Settings.get();
		seenModel = dev.skyforge.gui.ModelRuntime.revision();
		Card how = card("Claude");
		boolean cloud = dev.skyforge.gui.CloudRuntime.available();
		row(how, new SettingRow("Online model", cloud ? dev.skyforge.gui.CloudRuntime.stateLine() : "This build has no online service: the rules answer",
				new Toggle(cloud && dev.skyforge.gui.CloudRuntime.ON.equals(s.onlineModel), v -> {
					s.onlineModel = v ? dev.skyforge.gui.CloudRuntime.ON : dev.skyforge.gui.CloudRuntime.OFF;
					Settings.changed();
					if (v) dev.skyforge.gui.CloudRuntime.refresh();
				})));
		row(how, new SettingRow("Claude writes the first sentence", "Only from the facts the mod worked out; a little slower", new Toggle(s.modelText, v -> {
			s.modelText = v;
			Settings.changed();
		})));
		Button test = new Button("Test", Button.Style.TINTED);
		test.onClick(() -> {
			testResult = "Testing…";
			dev.skyforge.gui.ModelRuntime.test(r -> testResult = r);
		});
		row(how, new SettingRow("Status", testResult.isEmpty() ? "Now: " + dev.skyforge.gui.ModelRuntime.badge() : testResult, new Fixed(test, 60)));
		Card note = card("What Claude gets");
		row(note, new Label(dev.skyforge.gui.CloudRuntime.CONSENT_EN, Typo.Role.MUTED).wrap());
		row(note, new Label("Only what the rules do not understand goes to Claude. It only picks tools; every number comes from SkyForge, "
				+ "and every change still needs Apply.", Typo.Role.MUTED).wrap());
	}

	private void about() {
		String version = FabricLoader.getInstance().getModContainer(SkyForge.MOD_ID)
				.map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?");
		Card mod = card("SkyForge");
		row(mod, new LogoRow("The forge planner for Hypixel SkyBlock: every recipe, your goals and the whole plan, made for Ironman."));
		row(mod, new SettingRow("Version", null, new Label(version, Typo.Role.MUTED)));
		row(mod, new SettingRow("Licence", null, new Label("MIT", Typo.Role.MUTED)));
		row(mod, new SettingRow("Built for", null, new Label("Minecraft 26.2 · Fabric", Typo.Role.MUTED)));

		Card credits = card("Credits and licences");
		row(credits, new ListRow(Icon.ANVIL, Palette::accent, "SkyForge", "MIT").badge(Badge.status("This mod", Palette.Status.ACCENT)));
		row(credits, new ListRow(Icon.BOX, Palette.Status.INFO::color, "NotEnoughUpdates-REPO (recipes, forge times)", "MIT"));
		row(credits, new ListRow(Icon.LIST, Palette.Status.INFO::color, "SkyblockRepo (item names and looks)", "MIT"));
		row(credits, new ListRow(Icon.PIN, Palette.Status.INFO::color, "SkyHanni-REPO (mining island paths)", "MIT"));
		dev.skyforge.forge.ForgeCatalog d = dev.skyforge.forge.ForgeDb.get();
		aboutWaitsForData = d == null && dev.skyforge.forge.ForgeDb.state() != dev.skyforge.forge.ForgeDb.State.FAILED;
		String state = switch (dev.skyforge.forge.ForgeDb.state()) {
			case READY -> "Forge data ready: " + d.all().size() + " items.";
			case FAILED -> "Forge data could not be loaded: " + dev.skyforge.forge.ForgeDb.error();
			default -> "Loading forge data…";
		};
		row(credits, new Label(state + " Licence texts are bundled next to the data.", Typo.Role.MUTED).wrap());
	}

	private boolean aboutWaitsForData;

	@Override
	public void render(Ctx x) {
		if (tab == 2 && dev.skyforge.gui.ModelRuntime.revision() != seenModel) {
			build();
			requestLayout();
		}
		if (aboutWaitsForData && dev.skyforge.forge.ForgeDb.state() != dev.skyforge.forge.ForgeDb.State.LOADING
				&& dev.skyforge.forge.ForgeDb.state() != dev.skyforge.forge.ForgeDb.State.NOT_STARTED) {
			aboutWaitsForData = false;
			build();
			requestLayout();
		}
		super.render(x);
	}

	private static int indexOf(String[] a, String v) {
		for (int i = 0; i < a.length; i++) if (a[i].equals(v)) return i;
		return 0;
	}

	// ------------------------------------------------------------------ Layout

	@Override
	protected void layout() {
		for (Runnable r : sync) r.run();
		int y = b.y();
		int sw = Math.min(b.w(), 560);
		int cw = Math.max(64, changed.preferredWidth());
		search.bounds(new Rect(b.x(), y, sw - cw - Ui.S8, Ui.CONTROL_H));
		changed.bounds(new Rect(b.x() + sw - cw, y, cw, Ui.CONTROL_H));
		y += Ui.CONTROL_H + Ui.GAP;
		tabs.bounds(new Rect(b.x(), y, b.w(), Tabs.H));
		if (tabs.visible) y += Tabs.H + Ui.GAP + 2;
		int w = Math.min(b.w(), 560);
		for (int i = 0; i < cards.size(); i++) {
			Card c = cards.get(i);
			List<Widget> rows = cardRows.get(i);
			int inner = w - 2 * Ui.PAD;
			int bodyH = 0;
			for (Widget r : rows) bodyH += rowHeight(r, inner);
			c.bounds(new Rect(b.x(), y, w, c.heightFor(bodyH)));
			Rect body = c.body();
			int ry = body.y();
			boolean first = true;
			for (Widget r : rows) {
				int h = rowHeight(r, inner);
				if (r instanceof ListRow) r.bounds(new Rect(body.x() - Ui.S4, ry, body.w() + Ui.S8, h));
				else r.bounds(new Rect(body.x(), ry, body.w(), h));
				if (r instanceof SettingRow sr) {
					sr.divider = !first;
				}
				first = false;
				ry += h;
			}
			y += c.bounds().h() + Ui.GAP;
		}
		contentHeight = y - b.y() - Ui.GAP;
	}

	private static int rowHeight(Widget r, int w) {
		if (r instanceof LogoRow) return LogoRow.H;
		if (r instanceof SettingRow sr) return sr.height();
		if (r instanceof Label l) return l.heightFor(w) + Ui.S8;
		return Ui.ROW_H;
	}

	/** Logo groß (128er-Fassung) mit Name und einem Satz. */
	private static final class LogoRow extends Widget {
		static final int H = 56;
		private final Label text;

		LogoRow(String line) {
			text = new Label(line, Typo.Role.MUTED).wrap();
		}

		@Override
		protected void layout() {
			int tx = b.x() + 48 + Ui.S12;
			text.bounds(new Rect(tx, b.y() + 22, b.w() - (tx - b.x()), 24));
		}

		@Override
		public void render(Ctx x) {
			dev.skyforge.ui.Logo.draw(x.c, b.x(), b.y() + 2, 48);
			x.c.text("SkyForge", b.x() + 48 + Ui.S12, b.y() + 6, Typo.Role.HEADING, Palette.text1());
			text.render(x);
		}
	}

	/** Gibt einem Baustein eine feste bevorzugte Breite (für Textfelder und Knöpfe in Einstellungs-Zeilen). */
	private static final class Fixed extends Panel {
		private final Widget inner;
		private final int width;

		Fixed(Widget inner, int width) {
			this.inner = add(inner);
			this.width = width;
		}

		@Override
		public int preferredWidth() {
			return width;
		}

		@Override
		public int preferredHeight() {
			return inner.preferredHeight();
		}

		@Override
		protected void layout() {
			inner.bounds(b);
		}
	}
}
