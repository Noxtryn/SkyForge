package dev.skyforge.gui.page;

import dev.skyforge.config.Settings;
import dev.skyforge.gui.hud.HudCard;
import dev.skyforge.gui.hud.HudEditScreen;
import dev.skyforge.gui.hud.HudRenderer;
import dev.skyforge.gui.hud.HudState;
import dev.skyforge.hud.ForgeHud;
import dev.skyforge.ui.Icon;
import dev.skyforge.ui.Palette;
import dev.skyforge.ui.Rect;
import dev.skyforge.ui.Typo;
import dev.skyforge.ui.Ui;
import dev.skyforge.ui.widget.Button;
import dev.skyforge.ui.widget.Card;
import dev.skyforge.ui.widget.Ctx;
import dev.skyforge.ui.widget.Panel;
import dev.skyforge.ui.widget.Segmented;
import dev.skyforge.ui.widget.SettingRow;
import dev.skyforge.ui.widget.Slider;
import dev.skyforge.ui.widget.Toggle;
import dev.skyforge.ui.widget.Widget;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;

/**
 * HUD: a preview of the card (live, or an example while the game has nothing to show), where it shows, its place and look, what it
 * shows, and the "FORGE READY" title. Every change is saved at once and seen in the preview.
 */
public final class HudPage extends Page {
	private final List<Card> cards = new ArrayList<>();
	private final Preview preview = new Preview();
	private int seenSettings = -1;

	public HudPage(Ctx ctx) {
		super(ctx);
		build();
	}

	@Override
	public String subtitle() {
		return "Your forge in the game";
	}

	private static Toggle toggle(boolean v, Consumer<Boolean> set) {
		return new Toggle(v, b -> {
			set.accept(b);
			Settings.changed();
		});
	}

	private Card card(String title) {
		Card c = add(new Card(title));
		cards.add(c);
		return c;
	}

	private void build() {
		children.clear();
		cards.clear();
		seenSettings = Settings.revision();
		Settings s = Settings.get();
		add(preview);

		Card show = card("When it shows");
		show.add(new SettingRow("HUD", "The forge card in the game", toggle(s.hudEnabled, v -> s.hudEnabled = v)));
		show.add(new SettingRow("Where", "Mining islands: Dwarven Mines, Crystal Hollows, Deep Caverns, Gold Mine, Mineshafts",
				new Segmented(new String[] {"Mining islands", "All of SkyBlock"}, "skyblock".equals(s.hudWhere) ? 1 : 0, i -> {
					s.hudWhere = i == 1 ? "skyblock" : "mining";
					Settings.changed();
				})));
		show.add(new SettingRow("In menus", "Also while a menu is open (the chat always)", toggle(s.hudInMenus, v -> s.hudInMenus = v)));

		Card look = card("Place and look");
		Button move = new Button("Move on screen", Button.Style.FILLED).icon(Icon.PIN);
		move.tooltip = "Drag the card right in the game picture";
		move.onClick(() -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.level == null) {
				ctx.overlays.toast("Join a world to move the HUD", Icon.INFO, Palette.Status.INFO);
				return;
			}
			mc.gui.setScreen(new HudEditScreen(mc.gui.screen()));
		});
		look.add(new SettingRow("Position", where(s), new Fixed(move, Math.max(120, move.preferredWidth()))));
		String[] sizes = {Settings.SIZE_SMALL, Settings.SIZE_NORMAL, Settings.SIZE_LARGE};
		look.add(new SettingRow("Size", "Whole pixels, sharp at every GUI scale", new Segmented(new String[] {"Small", "Normal", "Large"}, indexOf(sizes, s.hudSize), i -> {
			s.hudSize = sizes[i];
			Settings.changed();
		})));
		look.add(new SettingRow("Opacity", "The card's background", new Fixed(new Slider(0.2, 1, 0.05, s.hudOpacity, v -> {
			s.hudOpacity = v;
			Settings.changed();
		}), 140)));
		look.add(new SettingRow("Wide", "More room for long names", toggle(s.hudDetailed, v -> s.hudDetailed = v)));

		Card what = card("What it shows");
		what.add(new SettingRow("Next task", "The first thing to do from the Tasks page", toggle(s.hudShowNext, v -> s.hudShowNext = v)));
		what.add(new SettingRow("Materials here", "Raw materials your plan needs that are found on this island", toggle(s.hudShowPlace, v -> s.hudShowPlace = v)));
		what.add(new SettingRow("Forge menu helper", "Frames on the slots and a panel beside the forge: what to collect, what to start where. Never clicks",
				toggle(s.forgeHelper, v -> s.forgeHelper = v)));
		String[] modes = {"auto", "on", "off"};
		what.add(new SettingRow("FORGE READY title", "Auto: only while the card is not on screen. Never a chat line",
				new Segmented(new String[] {"Auto", "On", "Off"}, Math.max(0, java.util.Arrays.asList(modes).indexOf(s.forgeTitle)), i -> {
					s.forgeTitle = modes[i];
					Settings.changed();
				})));
		requestLayout();
	}

	private static String where(Settings s) {
		String x = switch (s.hudAnchorX) {
			case Settings.ANCHOR_CENTER -> "center";
			case Settings.ANCHOR_END -> "right";
			default -> "left";
		};
		String y = switch (s.hudAnchorY) {
			case Settings.ANCHOR_START -> "top";
			case Settings.ANCHOR_END -> "bottom";
			default -> "middle";
		};
		return "Anchored " + y + " " + x + " (keeps its place at every GUI scale)";
	}

	private static int indexOf(String[] a, String v) {
		for (int i = 0; i < a.length; i++) if (a[i].equals(v)) return i;
		return 1;
	}

	@Override
	protected void layout() {
		int y = b.y();
		int w = Math.min(b.w(), 560);
		preview.bounds(new Rect(b.x(), y, w, preview.height()));
		y += preview.height() + Ui.GAP;
		for (Card c : cards) {
			int inner = w - 2 * Ui.PAD;
			int bodyH = 0;
			for (Widget r : c.children()) bodyH += r instanceof SettingRow sr ? sr.height() : Ui.ROW_H;
			c.bounds(new Rect(b.x(), y, w, c.heightFor(bodyH)));
			Rect body = c.body();
			int ry = body.y();
			boolean first = true;
			for (Widget r : c.children()) {
				int h = r instanceof SettingRow sr ? sr.height() : Ui.ROW_H;
				r.bounds(new Rect(body.x(), ry, inner, h));
				if (r instanceof SettingRow sr) sr.divider = !first;
				first = false;
				ry += h;
			}
			y += c.bounds().h() + Ui.GAP;
		}
		contentHeight = y - b.y() - Ui.GAP;
	}

	@Override
	public void render(Ctx x) {
		if (Settings.revision() != seenSettings) build();
		renderChildren(x);
	}

	/** The real card when the game has something to show, else an example; and how long it takes in the game. */
	private static final class Preview extends Widget {
		private final HudCard card = new HudCard();
		private String laid = "";
		private boolean sample;

		int height() {
			return Math.max(120, card.height() + 34);
		}

		@Override
		public void render(Ctx x) {
			ForgeHud.View v = HudState.view();
			boolean useSample = v.empty();
			String key = HudState.revision() + "|" + Settings.revision() + "|" + useSample;
			if (!key.equals(laid)) {
				card.layout(useSample ? ForgeHud.sample() : v, Settings.get().hudDetailed);
				laid = key;
				sample = useSample;
			}
			x.c.round(b, Ui.R_CONTROL, Palette.surface());
			x.c.text(sample ? "Preview (example)" : "Preview (live)", b.x() + Ui.PAD, b.y() + 8, Typo.Role.MUTED, Palette.text2());
			long ns = HudRenderer.lastNanos();
			String t = ns <= 0 ? "not drawn in the game right now" : String.format(Locale.ROOT, "in the game: %.3f ms per frame", ns / 1e6);
			x.c.text(t, b.right() - Ui.PAD - Typo.width(t, Typo.Role.MUTED), b.y() + 8, Typo.Role.MUTED, Palette.text3());
			card.render(x, b.x() + Ui.PAD, b.y() + 24, Settings.get().hudOpacity);
		}
	}

	/** A fixed width for a control in a setting row. */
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
