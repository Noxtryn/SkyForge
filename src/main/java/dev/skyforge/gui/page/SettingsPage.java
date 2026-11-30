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
import dev.skyforge.ui.widget.SettingRow;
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

	public SettingsPage(Ctx ctx, Consumer<DashboardPage> navigate) {
		super(ctx);
		this.navigate = navigate;
		tabs = add(new Tabs(TABS, 0, i -> {
			ctx.focus(null);
			tab = i;
			build();
			requestLayout();
		}));
		build();
	}

	@Override
	public String subtitle() {
		return "Appearance and behaviour";
	}

	// ------------------------------------------------------------------ Inhalt

	private void build() {
		children.clear();
		children.add(tabs);
		cards.clear();
		cardRows.clear();
		sync.clear();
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
		row(c, new SettingRow("Theme", null, new Segmented(themeNames, themeSel, i -> {
			s.theme = Theme.ALL[i].id();
			Settings.changed();
		})));
		String[] amodes = {Settings.ASSIST_AUTO, Settings.ASSIST_RULES, Settings.ASSIST_MODEL};
		row(c, new SettingRow("Assistant", "Auto: a model on this PC when one is ready (Expert mode › Assistant to set it up)",
				new Segmented(new String[] {"Auto", "Rules only", "Model"}, indexOf(amodes, s.assistantMode), i -> {
					s.assistantMode = amodes[i];
					Settings.changed();
				})));
		String[] sizes = {Settings.SIZE_SMALL, Settings.SIZE_NORMAL, Settings.SIZE_LARGE};
		row(c, new SettingRow("Size", null, new Segmented(new String[] {"Small", "Normal", "Large"}, indexOf(sizes, s.size), i -> {
			s.size = sizes[i];
			Settings.changed();
		})));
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
	 * The assistant: how it answers (rules, a model on this PC, or a provider with your own key), the model's address and name, the
	 * own key (stored only in api-key.txt) and the consent for exactly that provider, the "Test" button. Network only on "Test" or a
	 * question.
	 */
	private void assistant() {
		Settings s = Settings.get();
		seenModel = dev.skyforge.gui.ModelRuntime.revision();
		Card how = card("How it answers");
		String[] modes = {Settings.ASSIST_AUTO, Settings.ASSIST_RULES, Settings.ASSIST_MODEL};
		row(how, new SettingRow("Mode", "Auto: a model when one is ready, else the rules. The rules always answer what they know - fast and exact",
				new Segmented(new String[] {"Auto", "Rules only", "Model"}, indexOf(modes, s.assistantMode), i -> {
					s.assistantMode = modes[i];
					Settings.changed();
				})));
		boolean cloud = dev.skyforge.gui.CloudRuntime.available();
		String[] sources = cloud ? new String[] {Settings.SOURCE_CLOUD, Settings.SOURCE_LOCAL, Settings.SOURCE_KEY} : new String[] {Settings.SOURCE_LOCAL, Settings.SOURCE_KEY};
		String[] labels = cloud ? new String[] {"Online (Claude)", "This PC", "Own key"} : new String[] {"This PC", "Own key"};
		row(how, new SettingRow("Model", cloud ? "Online: Claude through the author's service, nothing to set up" : "On this PC (Ollama) or a provider with your own key",
				new Segmented(labels, Math.max(0, java.util.Arrays.asList(sources).indexOf(s.modelSource)), i -> {
					s.modelSource = sources[i];
					Settings.changed();
				})));
		if (cloud) {
			row(how, new SettingRow("Online model", dev.skyforge.gui.CloudRuntime.stateLine(),
					new Toggle(dev.skyforge.gui.CloudRuntime.ON.equals(s.onlineModel), v -> {
						s.onlineModel = v ? dev.skyforge.gui.CloudRuntime.ON : dev.skyforge.gui.CloudRuntime.OFF;
						Settings.changed();
						if (v) dev.skyforge.gui.CloudRuntime.refresh();
					})));
		}
		row(how, new SettingRow("Model writes the first sentence", "Only from the facts the mod worked out; a little slower", new Toggle(s.modelText, v -> {
			s.modelText = v;
			Settings.changed();
		})));
		Button test = new Button("Test", Button.Style.TINTED);
		test.onClick(() -> {
			testResult = "Testing…";
			dev.skyforge.gui.ModelRuntime.test(r -> testResult = r);
		});
		row(how, new SettingRow("Status", testResult.isEmpty() ? "Now: " + dev.skyforge.gui.ModelRuntime.badge() : testResult, new Fixed(test, 60)));

		if (Settings.SOURCE_CLOUD.equals(s.modelSource) && cloud) {
			Card on = card("Online model");
			row(on, new Label(dev.skyforge.gui.CloudRuntime.CONSENT_EN, Typo.Role.MUTED).wrap());
		} else if (Settings.SOURCE_KEY.equals(s.modelSource)) {
			Card key = card("Own key");
			TextField url = new TextField("https://…/v1").maxLength(200);
			url.value(s.keyUrl);
			url.onSubmit(v -> {
				s.keyUrl = v.strip();
				Settings.changed();
			});
			row(key, new SettingRow("Provider address", "With the version path, e.g. https://api.groq.com/openai/v1. Enter to save", new Fixed(url, 170)));
			TextField model = new TextField("model name").maxLength(80);
			model.value(s.keyModel);
			model.onSubmit(v -> {
				s.keyModel = v.strip();
				Settings.changed();
			});
			row(key, new SettingRow("Model", "As the provider names it. Enter to save", new Fixed(model, 140)));
			TextField k = new TextField(dev.skyforge.config.KeyStore.has() ? dev.skyforge.config.KeyStore.masked() : "paste your key").maxLength(200);
			k.onSubmit(v -> {
				dev.skyforge.config.KeyStore.set(v.strip());
				ctx.overlays.toast("Key saved (only in api-key.txt)", Icon.CHECK, Palette.Status.SUCCESS);
				Settings.changed();
			});
			row(key, new SettingRow("API key", "Stored only in config/skyforge/api-key.txt, never in the settings or logs. Enter to save", new Fixed(k, 140)));
			String host = dev.skyforge.gui.ModelRuntime.host(s.keyUrl);
			row(key, new SettingRow("Allow sending to " + host, "Your question, your goal names and the number of forge slots - never your name, inventory or server",
					new Toggle(dev.skyforge.gui.ModelRuntime.keyConsented(), v -> {
						s.consentKey = v ? s.keyUrl.trim() : "";
						Settings.changed();
					})));
		} else {
			Card local = card("Model on this PC");
			TextField url = new TextField(Settings.DEFAULT_MODEL_URL).maxLength(200);
			url.value(s.modelUrl);
			url.onSubmit(v -> {
				String u = v.strip();
				if (!dev.skyforge.assistant.llm.HttpLlmClient.isLocal(u)) {
					ctx.overlays.open(new dev.skyforge.ui.overlay.DialogOverlay("Use an address outside this PC?",
							"Questions would go to " + dev.skyforge.gui.ModelRuntime.host(u) + ". Only do this for your own server.", "Allow", false, () -> {
								s.modelUrl = u;
								s.modelRemoteOk = u;
								Settings.changed();
								dev.skyforge.gui.ModelRuntime.check();
							}));
					return;
				}
				s.modelUrl = u;
				Settings.changed();
				dev.skyforge.gui.ModelRuntime.check();
			});
			row(local, new SettingRow("Address", "Ollama's address; Enter to save", new Fixed(url, 170)));
			TextField name = new TextField(Settings.DEFAULT_MODEL).maxLength(80);
			name.value(s.modelName);
			name.onSubmit(v -> {
				s.modelName = v.strip();
				Settings.changed();
				dev.skyforge.gui.ModelRuntime.check();
			});
			row(local, new SettingRow("Model", "e.g. qwen3.5:4b (install it with: ollama pull qwen3.5:4b)", new Fixed(name, 140)));
			var h = dev.skyforge.gui.ModelRuntime.health();
			String st = dev.skyforge.gui.ModelRuntime.checking() ? "Checking…" : h == null ? "Not checked yet" : switch (h.state()) {
				case READY -> "Ready";
				case MODEL_MISSING -> "Ollama runs, but the model is not installed";
				case NOT_FOUND -> "Ollama is not running on this PC";
				default -> "Error: " + h.message();
			};
			row(local, new SettingRow("Ollama", st, new Label("", Typo.Role.MUTED)));
		}
		Card note = card("What the model gets");
		row(note, new Label("Only what the rules do not understand goes to a model: your sentence, your goal names and the number of forge slots. "
				+ "The model only picks tools; every number comes from SkyForge, and every change still needs Apply.", Typo.Role.MUTED).wrap());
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
