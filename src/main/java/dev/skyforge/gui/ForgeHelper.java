package dev.skyforge.gui;

import dev.skyforge.config.Settings;
import dev.skyforge.forge.ForgeData;
import dev.skyforge.forge.ForgePlan;
import dev.skyforge.forgehelp.ForgeHelp;
import dev.skyforge.forgeplan.ForgePlanResult;
import dev.skyforge.forgeplan.ForgeScheduler;
import dev.skyforge.mixin.ContainerScreenAccessor;
import dev.skyforge.read.StockReader;
import dev.skyforge.slots.ForgeText;
import dev.skyforge.tasks.TaskEngine;
import dev.skyforge.ui.Argb;
import dev.skyforge.ui.Canvas;
import dev.skyforge.ui.Icon;
import dev.skyforge.ui.Palette;
import dev.skyforge.ui.Typo;
import dev.skyforge.util.Guard;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

/**
 * The forge helper: in the forge menu and the menus it opens to pick a recipe, frames on the slots (green: collect; accent: start this
 * here / this recipe now; soft: also possible) and a small panel beside the menu with what to do. It only draws - SkyForge cannot click a
 * slot at all. Worked out at most four times a second while the menu is open; under the tooltip.
 */
public final class ForgeHelper {
	static final String GUARD = "forge-helper";
	private static final int W = 150, LINE = 11, PAD = 6;

	private ForgeHelper() {
	}

	public static void register() {
		UnderTooltip.init();
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof AbstractContainerScreen<?> cs)) return;
			String title = screen.getTitle().getString();
			boolean forge = ForgeText.forgeMenu(title), pick = ForgeHelp.pickMenu(title);
			if (!forge && !pick) return;
			State st = new State(forge);
			UnderTooltip.register(screen, (s, g, mx, my, pt) -> Guard.run(GUARD, () -> draw(cs, g, st)));
		});
	}

	private static final class State {
		final boolean forge;
		ForgeHelp.View view = ForgeHelp.View.NONE;
		long at;

		State(boolean forge) {
			this.forge = forge;
		}
	}

	private static List<String> lore(ItemStack st) {
		List<String> l = new ArrayList<>();
		ItemLore lore = st.get(DataComponents.LORE);
		if (lore != null) for (Component c : lore.lines()) l.add(c.getString());
		return l;
	}

	private static ForgeHelp.View compute(AbstractContainerScreen<?> cs, boolean forge) {
		List<ForgeHelp.Item> items = new ArrayList<>();
		for (Slot s : cs.getMenu().slots) {
			if (s.container instanceof Inventory || !s.hasItem()) continue;
			ItemStack st = s.getItem();
			items.add(new ForgeHelp.Item(s.index, st.getHoverName().getString(), lore(st)));
		}
		List<ForgeHelp.Suggest> now = new ArrayList<>();
		ForgeScheduler.Schedule real = ForgeScheduleCache.real();
		if (real != null) for (ForgeScheduler.Run r : real.startNow()) now.add(new ForgeHelp.Suggest(r.slot(), r.item(), ForgeData.name(r.item()), (r.end() - r.start()) / 1000));
		if (forge) {
			String next = "";
			for (TaskEngine.Task t : TasksCache.tasks()) {
				if (t.kind() == TaskEngine.Kind.WAIT) continue;
				next = t.title();
				break;
			}
			return ForgeHelp.forge(items, now, next);
		}
		List<String> can = new ArrayList<>();
		ForgePlanResult r = ForgePlanCache.result();
		if (r != null && r.plan != null) for (ForgePlan.Step s : r.plan.ready) if (s.forge()) can.add(ForgeData.name(s.id()));
		return ForgeHelp.pick(items, now, can);
	}

	private static void draw(AbstractContainerScreen<?> cs, GuiGraphicsExtractor g, State st) {
		if (!Settings.get().forgeHelper || !StockReader.inSkyBlock()) return;
		long now = System.currentTimeMillis();
		if (now - st.at > 250) {
			st.at = now;
			st.view = compute(cs, st.forge);
		}
		ForgeHelp.View v = st.view;
		if (v.marks().isEmpty() && v.lines().isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		int gui = Math.max(1, (int) Math.round(mc.getWindow().getGuiScale()));
		ContainerScreenAccessor a = (ContainerScreenAccessor) cs;
		int left = a.skyforge$leftPos(), top = a.skyforge$topPos(), iw = a.skyforge$imageWidth();
		Canvas c = new Canvas(g, gui);
		try {
			for (ForgeHelp.Mark m : v.marks()) {
				Slot s = slot(cs, m.index());
				if (s == null) continue;
				int col = switch (m.kind()) {
					case READY -> Palette.Status.SUCCESS.color();
					case START, PICK -> Palette.accent();
					case CAN -> Argb.fade(Palette.accent(), 0.45f);
				};
				float x = left + s.x, y = top + s.y;
				c.outline(x - 1, y - 1, 18, 18, 2, 1, col);
				if (m.kind() != ForgeHelp.Kind.CAN) c.outline(x - 2, y - 2, 20, 20, 3, 1, Argb.fade(col, 0.45f));
			}
			if (!v.lines().isEmpty()) {
				List<String> lines = new ArrayList<>();
				for (String l : v.lines()) if (lines.size() < 6) lines.add(Typo.fit(l, W - 2 * PAD, Typo.Role.BODY));
				int h = PAD + 12 + lines.size() * LINE + PAD - 2;
				int spaceR = cs.width - (left + iw) - 4;
				int px = spaceR >= W ? left + iw + 4 : Math.max(2, left - 4 - W);
				int py = Math.max(2, Math.min(top, cs.height - h - 2));
				c.round(px, py, W, h, 4, Argb.fade(Palette.window() | 0xFF000000, 0.94f));
				c.outline(px, py, W, h, 4, c.hair(), Palette.line());
				c.icon(Icon.ANVIL, px + PAD, py + PAD - 1, 1, Palette.accentText());
				c.text("SkyForge", px + PAD + 12, py + PAD, Typo.Role.BODY, Palette.text1());
				int y = py + PAD + 12;
				for (int i = 0; i < lines.size(); i++) {
					c.text(lines.get(i), px + PAD, y, Typo.Role.BODY, i == 0 ? Palette.accentText() : Palette.text2());
					y += LINE;
				}
			}
			c.flush();
		} catch (RuntimeException e) {
			c.unwind();
			throw e;
		}
	}

	private static Slot slot(AbstractContainerScreen<?> cs, int index) {
		for (Slot s : cs.getMenu().slots) if (s.index == index && s.isActive()) return s;
		return null;
	}
}
