package dev.skyforge.read;

import dev.skyforge.config.ForgeStockStore;
import dev.skyforge.forge.ForgeDb;
import dev.skyforge.mixin.PlayerTabOverlayAccessor;
import dev.skyforge.stock.StockBook;
import dev.skyforge.stock.StockText;
import dev.skyforge.util.Guard;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;

/**
 * Reads what you have, only by looking (never a click, never a command): the inventory every second (not while a menu is open, so moving
 * items does not count twice), a sack you open (its "Stored" lines), the "[Sacks] +12 items" message (its hover lines), and storage you
 * open - Ender Chest pages, backpacks, the vault, chests on your island (by the block you clicked). Shops and every other menu are left
 * alone. The SkyBlock profile comes from the tab list; nothing is read outside SkyBlock. What it does not understand goes once into
 * {@code config/skyforge/learn/} (without player names).
 */
public final class StockReader {
	private static final String GUARD = "stock-reader";
	private static AbstractContainerScreen<?> watched;
	private static long menuSig;
	private static int menuStable = -1;
	private static int ticks;
	private static boolean skyblock;
	private static BlockPos lastBlock;
	private static long lastBlockAt;
	private static final IdentityHashMap<CustomData, String> IDS = new IdentityHashMap<>();
	private static final Set<String> LEARNED = new HashSet<>();

	private StockReader() {
	}

	public static void register() {
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> ForgeStockStore.flush());
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (screen instanceof AbstractContainerScreen<?> cs) {
				watched = cs;
				menuSig = 0;
				menuStable = 0;
				ScreenEvents.remove(screen).register(s -> {
					if (watched == s) watched = null;
				});
			}
		});
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!overlay) Guard.run(GUARD + "-chat", () -> chat(message));
		});
		// chests have no title of their own: remember the block clicked last (only read, nothing changed)
		net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (level.isClientSide() && hit != null) {
				lastBlock = hit.getBlockPos().immutable();
				lastBlockAt = System.currentTimeMillis();
			}
			return InteractionResult.PASS;
		});
	}

	/** Whether SkyForge thinks you are in SkyBlock now (the sidebar says so). */
	public static boolean inSkyBlock() {
		return skyblock;
	}

	private static volatile String area;

	/** The area the tab list names ("Dwarven Mines"), or null. */
	public static String area() {
		return skyblock ? area : null;
	}

	public static void tick(Minecraft mc) {
		ForgeStockStore.tick();
		Guard.run(GUARD, () -> {
			if (mc.player == null || mc.level == null) {
				skyblock = false;
				return;
			}
			ticks++;
			if (ticks % 20 == 1) {
				skyblock = sidebarSaysSkyBlock(mc);
				if (skyblock) profile(mc);
			}
			if (!skyblock || ForgeDb.get() == null) {
				if (ForgeDb.get() == null) ForgeDb.request();
				return;
			}
			if (watched != null && mc.gui.screen() == watched) menu(mc, watched);
			if (ticks % 20 == 10 && !(mc.gui.screen() instanceof AbstractContainerScreen<?>)) inventory(mc);
			if (ticks % 20 == 15) ForgeReader.tab(mc);
			if (ticks % 20 == 5) Reminder.tick(mc);
			if (ticks % 400 == 7) dev.skyforge.gui.TasksCache.observe();
		});
	}

	// ------------------------------------------------------------------ items

	/** The SkyBlock id of a stack ("" for none), read once per item data. */
	static String id(ItemStack s) {
		if (s == null || s.isEmpty()) return "";
		CustomData d = s.get(DataComponents.CUSTOM_DATA);
		if (d == null) return "";
		synchronized (IDS) {
			String id = IDS.get(d);
			if (id != null) return id;
		}
		var t = d.copyTag();
		String id = t.getStringOr("id", t.getCompoundOrEmpty("ExtraAttributes").getStringOr("id", ""));
		synchronized (IDS) {
			if (IDS.size() > 8192) IDS.clear();
			IDS.put(d, id);
		}
		return id;
	}

	private static Map<String, Long> counts(Iterable<ItemStack> stacks) {
		Map<String, Long> m = new LinkedHashMap<>();
		for (ItemStack s : stacks) {
			String id = id(s);
			if (!id.isEmpty()) m.merge(id, (long) s.getCount(), Long::sum);
		}
		return m;
	}

	private static void inventory(Minecraft mc) {
		Inventory inv = mc.player.getInventory();
		List<ItemStack> l = new ArrayList<>();
		for (int i = 0; i < inv.getContainerSize(); i++) l.add(inv.getItem(i));
		Map<String, Long> m = counts(l);
		long now = System.currentTimeMillis();
		ForgeStockStore.edit(b -> b.replace(StockBook.INVENTORY, "Inventory", m, now));
	}

	// ------------------------------------------------------------------ menus

	private static void menu(Minecraft mc, AbstractContainerScreen<?> s) {
		long sig = s.getTitle().getString().hashCode();
		List<ItemStack> stacks = new ArrayList<>();
		for (Slot slot : s.getMenu().slots) {
			if (slot.container instanceof Inventory) continue;
			ItemStack st = slot.getItem();
			stacks.add(st);
			sig = sig * 31 + System.identityHashCode(st) * 7L + st.getCount();
		}
		if (sig != menuSig) {
			menuSig = sig;
			menuStable = 0;
			return;
		}
		if (menuStable < 0 || ++menuStable != 3) return; // unchanged for three ticks: read once (again after the next change)
		String title = s.getTitle().getString();
		long now = System.currentTimeMillis();
		if (ForgeReader.menu(mc, title, stacks)) return;
		if (StockText.sackMenu(title)) {
			sack(mc, title, stacks, now);
			return;
		}
		StockText.Storage st = StockText.storage(title);
		if (st == null) return;
		if (st.needsPos()) {
			// a chest: only with a freshly clicked position (else we would not know which one)
			if (lastBlock == null || now - lastBlockAt > 3000) return;
			st = StockText.chest(lastBlock.getX(), lastBlock.getY(), lastBlock.getZ());
		}
		StockText.Storage key = st;
		Map<String, Long> m = counts(stacks);
		ForgeStockStore.edit(b -> b.replace(key.key(), key.label(), m, now));
	}

	private static void sack(Minecraft mc, String title, List<ItemStack> stacks, long now) {
		Map<String, Long> m = new LinkedHashMap<>();
		List<String> unknown = new ArrayList<>();
		for (ItemStack st : stacks) {
			if (st.isEmpty()) continue;
			ItemLore lore = st.get(DataComponents.LORE);
			if (lore == null) continue;
			List<String> lines = new ArrayList<>();
			for (Component c : lore.lines()) lines.add(c.getString());
			StockText.sackItem(st.getHoverName().getString(), lines, unknown).forEach((k, v) -> m.merge(k, v, Long::sum));
		}
		if (!m.isEmpty()) ForgeStockStore.edit(b -> b.putSome(StockBook.SACKS, "Sacks", m, now));
		if (!unknown.isEmpty() && LEARNED.add("sack:" + StockText.strip(title))) {
			Learn.write("sack", "sack-" + StockText.strip(title), "menu: " + StockText.strip(title) + "\nnames not known:\n" + String.join("\n", unknown), names(mc));
		}
	}

	// ------------------------------------------------------------------ chat

	private static void chat(Component msg) {
		if (!skyblock) return;
		String plain = msg.getString();
		if (!StockText.SACK_MSG.matcher(StockText.strip(plain)).find()) return;
		if (ForgeDb.get() == null) return;
		List<String> lines = new ArrayList<>();
		msg.visit((style, text) -> {
			HoverEvent h = style.getHoverEvent();
			if (h instanceof HoverEvent.ShowText st) {
				for (String l : st.value().getString().split("\n")) if (!lines.contains(l)) lines.add(l);
			}
			return Optional.empty();
		}, Style.EMPTY);
		List<String> unclear = new ArrayList<>();
		List<StockText.SackChange> changes = StockText.sackLines(lines, unclear);
		long now = System.currentTimeMillis();
		if (!changes.isEmpty()) ForgeStockStore.edit(b -> {
			for (StockText.SackChange c : changes) b.sackDelta(c.id(), c.delta(), now);
		});
		if (!unclear.isEmpty() && LEARNED.add("sackchat:" + unclear.get(0).replaceAll("[\\d,]+", "#"))) {
			Learn.write("chat", "sacks-" + unclear.get(0).replaceAll("[\\d,]+", "#"), "message: " + plain + "\nnot understood:\n" + String.join("\n", unclear),
					names(Minecraft.getInstance()));
		}
	}

	// ------------------------------------------------------------------ tab list and sidebar

	private static boolean sidebarSaysSkyBlock(Minecraft mc) {
		Objective side = mc.level.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
		return side != null && StockText.strip(side.getDisplayName().getString()).toUpperCase(Locale.ROOT).contains("SKYBLOCK");
	}

	private static void profile(Minecraft mc) {
		var conn = mc.getConnection();
		if (conn == null) return;
		List<String> tab = new ArrayList<>();
		var overlay = mc.gui.hud.getTabList();
		PlayerTabOverlayAccessor acc = (PlayerTabOverlayAccessor) overlay;
		if (acc.skyforge$getHeader() != null) tab.addAll(List.of(acc.skyforge$getHeader().getString().split("\n")));
		for (PlayerInfo p : conn.getListedOnlinePlayers()) tab.add(overlay.getNameForDisplay(p).getString());
		if (acc.skyforge$getFooter() != null) tab.addAll(List.of(acc.skyforge$getFooter().getString().split("\n")));
		String p = StockText.profile(tab);
		if (p != null) ForgeStockStore.switchProfile(p);
		area = StockText.area(tab);
	}

	static Set<String> names(Minecraft mc) {
		Set<String> n = new HashSet<>();
		if (mc.player != null) n.add(mc.player.getGameProfile().name());
		var conn = mc.getConnection();
		if (conn != null) for (PlayerInfo p : conn.getListedOnlinePlayers()) n.add(p.getProfile().name());
		return n;
	}
}
