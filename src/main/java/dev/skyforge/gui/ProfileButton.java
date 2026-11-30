package dev.skyforge.gui;

import dev.skyforge.config.ForgePlanStore;
import dev.skyforge.forgeplan.ForgeProfile;
import dev.skyforge.ui.Argb;
import dev.skyforge.ui.Icon;
import dev.skyforge.ui.Palette;
import dev.skyforge.ui.Typo;
import dev.skyforge.ui.Ui;
import dev.skyforge.ui.overlay.DialogOverlay;
import dev.skyforge.ui.overlay.InputDialog;
import dev.skyforge.ui.overlay.MenuOverlay;
import dev.skyforge.ui.widget.Ctx;
import dev.skyforge.ui.widget.Pressable;

import java.util.ArrayList;
import java.util.List;

/** The plan switcher in the header: switch, create, rename, duplicate, delete plans. */
final class ProfileButton extends Pressable {
	private String shown = "";
	private String shownFor = "";
	private boolean open;

	ProfileButton() {
		tooltip = "Plan profile";
	}

	@Override
	public int preferredWidth() {
		return 112;
	}

	@Override
	protected void layout() {
		shownFor = ForgePlanStore.active().name;
		shown = Typo.fit(shownFor, b.w() - 2 * Ui.S8 - 2 * Ui.ICON - 2 * Ui.S4, Typo.Role.BODY);
	}

	@Override
	protected void click(Ctx x) {
		open = true;
		List<MenuOverlay.Item> items = new ArrayList<>();
		ForgeProfile active = ForgePlanStore.active();
		for (ForgeProfile p : ForgePlanStore.all()) {
			items.add(MenuOverlay.Item.of(p.name + "  (" + p.goals.size() + (p.goals.size() == 1 ? " goal)" : " goals)"), null, p == active,
					() -> ForgePlanStore.switchTo(p)));
		}
		items.add(MenuOverlay.Item.separator());
		items.add(MenuOverlay.Item.action("New profile…", Icon.PLUS, () -> x.overlays.open(new InputDialog("New plan profile",
				"A plan holds goals, parts kept whole, slots and Quick Forge. What you have stays the same.", "", v -> ForgePlanStore.create(v)))));
		items.add(MenuOverlay.Item.of("Rename…", Icon.SLIDERS, false, () -> x.overlays.open(new InputDialog("Rename profile", "New name",
				active.name, v -> ForgePlanStore.rename(active, v)))));
		items.add(MenuOverlay.Item.of("Duplicate", Icon.BOX, false, () -> ForgePlanStore.duplicate(active)));
		if (ForgePlanStore.all().size() > 1) {
			items.add(MenuOverlay.Item.of("Delete…", Icon.CROSS, false, () -> x.overlays.open(new DialogOverlay("Delete \"" + active.name + "\"?",
					"Its goals are removed. What you have stays.", "Delete", true, () -> ForgePlanStore.delete(active)))));
		}
		x.overlays.open(new MenuOverlay(b, items, () -> open = false));
	}

	@Override
	public void render(Ctx x) {
		if (!shownFor.equals(ForgePlanStore.active().name)) layout();
		float hot = Math.max(hoverT(x), open ? 1f : 0f);
		x.c.round(b, Ui.R_CONTROL, Argb.mix(Palette.control(), Argb.mix(Palette.control(), Palette.text1(), 0.10f), hot));
		// a round frame with your skin's face (redesign R3, like SkyGlass); the person symbol until the game knows the skin
		int fs = 12, fx = b.x() + 5, fy = b.y() + (b.h() - fs) / 2;
		x.c.round(fx - 1, fy - 1, fs + 2, fs + 2, (fs + 2) / 2f, Palette.accent());
		if (!x.c.face(fx + 1, fy + 1, fs - 2)) x.c.icon(Icon.USER, fx + (fs - Ui.ICON) / 2f, fy + (fs - Ui.ICON) / 2f, 1, Palette.onAccent());
		x.c.text(shown, b.x() + Ui.S8 + Ui.ICON + Ui.S4 + 2, b.y() + (b.h() - Typo.capHeight(Typo.Role.BODY)) / 2, Typo.Role.BODY, Palette.text1());
		x.c.icon(Icon.CHEVRON_DOWN, b.right() - Ui.S8 - Ui.ICON, b.y() + (b.h() - Ui.ICON) / 2f + 1, 1, Palette.text2());
	}
}
