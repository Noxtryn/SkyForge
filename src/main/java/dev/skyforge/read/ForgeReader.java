package dev.skyforge.read;

import dev.skyforge.config.ForgeSlotsStore;
import dev.skyforge.forge.ForgeData;
import dev.skyforge.slots.ForgeText;
import dev.skyforge.stock.StockText;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

/**
 * Reads the forge, only by looking: the tab list's "Forges:" widget every second (in SkyBlock), the forge menu ("The Forge") when you
 * open it, and the Quick Forge perk when you open the Heart of the Mountain. The first time each is seen, its lines go into the learn
 * folder (the formats were not seen on Hypixel yet), so the patterns can be sharpened. Never a click.
 */
final class ForgeReader {
	private static final Set<String> LEARNED = new HashSet<>();

	private ForgeReader() {
	}

	private static String idOf(String name) {
		return ForgeData.idOf(StockText.strip(name));
	}

	/** Every second from {@link StockReader}: the tab list's forge widget. */
	static void tab(Minecraft mc) {
		var conn = mc.getConnection();
		if (conn == null) return;
		List<PlayerInfo> infos = new ArrayList<>(conn.getListedOnlinePlayers());
		infos.sort(Comparator.<PlayerInfo>comparingInt(i -> -i.getTabListOrder())
				.thenComparing(i -> i.getTeam() == null ? "" : i.getTeam().getName())
				.thenComparing(i -> i.getProfile().name(), String.CASE_INSENSITIVE_ORDER));
		List<String> tab = new ArrayList<>(infos.size());
		for (PlayerInfo p : infos) tab.add(mc.gui.hud.getTabList().getNameForDisplay(p).getString());
		List<String> lines = ForgeText.widget(tab, "Forges");
		if (lines.isEmpty()) return;
		List<ForgeText.SlotLine> slots = ForgeText.tab(lines);
		long now = System.currentTimeMillis();
		ForgeSlotsStore.edit(f -> f.read(slots, ForgeReader::idOf, now));
		boolean unclear = slots.isEmpty() || slots.stream().anyMatch(s -> s.state() == ForgeText.State.UNKNOWN);
		if (LEARNED.add("tab") || unclear && LEARNED.add("tab-unclear")) {
			Learn.write("forge", unclear ? "forge-tab-unclear" : "forge-tab", "Forges widget lines:\n" + String.join("\n", lines) + "\n\nread as:\n" + slots,
					StockReader.names(mc));
		}
	}

	/** A menu that stood still for three ticks (from {@link StockReader}). True when it was the forge or the Heart of the Mountain. */
	static boolean menu(Minecraft mc, String title, List<ItemStack> stacks) {
		if (ForgeText.forgeMenu(title)) {
			forge(mc, title, stacks);
			return true;
		}
		if (ForgeText.hotmMenu(title)) {
			hotm(mc, stacks);
			return true;
		}
		return false;
	}

	private static List<String> lore(ItemStack st) {
		List<String> lines = new ArrayList<>();
		ItemLore lore = st.get(DataComponents.LORE);
		if (lore != null) for (Component c : lore.lines()) lines.add(c.getString());
		return lines;
	}

	private static void forge(Minecraft mc, String title, List<ItemStack> stacks) {
		List<ForgeText.SlotLine> slots = new ArrayList<>();
		StringBuilder seen = new StringBuilder();
		for (ItemStack st : stacks) {
			if (st.isEmpty()) continue;
			String name = st.getHoverName().getString();
			List<String> lore = lore(st);
			ForgeText.SlotLine l = ForgeText.menuItem(slots.size() + 1, name, lore);
			if (l != null) slots.add(l);
			if (seen.length() < 12_000) seen.append("item: ").append(StockText.strip(name)).append('\n').append(String.join("\n", lore.stream().map(StockText::strip).toList()))
					.append("\n  -> ").append(l).append("\n\n");
		}
		long now = System.currentTimeMillis();
		if (!slots.isEmpty()) ForgeSlotsStore.edit(f -> f.read(slots, ForgeReader::idOf, now));
		if (LEARNED.add("menu")) Learn.write("forge", "forge-menu", "menu: " + StockText.strip(title) + "\n\n" + seen, StockReader.names(mc));
	}

	private static void hotm(Minecraft mc, List<ItemStack> stacks) {
		for (ItemStack st : stacks) {
			if (st.isEmpty()) continue;
			String name = st.getHoverName().getString();
			if (!StockText.strip(name).toLowerCase(java.util.Locale.ROOT).contains("quick forge")) continue;
			List<String> lore = lore(st);
			double pct = ForgeText.quickForge(name, lore);
			long now = System.currentTimeMillis();
			if (pct >= 0) ForgeSlotsStore.edit(f -> f.quickForge(pct, now));
			if (LEARNED.add("hotm") || pct < 0 && LEARNED.add("hotm-unclear")) {
				Learn.write("hotm", pct < 0 ? "quick-forge-unclear" : "quick-forge", "item: " + StockText.strip(name) + "\n"
						+ String.join("\n", lore.stream().map(StockText::strip).toList()) + "\n\nread as: " + pct + " %", StockReader.names(mc));
			}
			return;
		}
	}
}
