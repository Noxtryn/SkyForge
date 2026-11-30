package dev.skyforge.read;

import dev.skyforge.config.ForgeSlotsStore;
import dev.skyforge.config.Settings;
import dev.skyforge.slots.ForgeSlots;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * A short title when a forge slot becomes ready while you play ("Forge ready" / the part) - never a chat line. Slots that were ready
 * already when the game started are not announced again; each slot run once. Can be turned off on the Tasks page.
 */
final class Reminder {
	private static final Set<String> SAID = new HashSet<>();
	private static boolean primed;

	private Reminder() {
	}

	static void tick(Minecraft mc) {
		if (mc.player == null) return;
		long now = System.currentTimeMillis();
		ForgeSlots fs = ForgeSlotsStore.get();
		for (ForgeSlots.Slot s : fs.slots()) {
			if (!s.ready(now) || s.empty()) continue;
			String key = s.number() + "|" + s.item() + "|" + (s.doneAt() / 60_000);
			if (!SAID.add(key) || !primed) continue;
			String mode = Settings.get().forgeTitle;
			if ("off".equals(mode)) continue;
			if (mc.gui.screen() != null) {
				SAID.remove(key); // say it once you are back in the game
				continue;
			}
			if (!"on".equals(mode) && dev.skyforge.gui.hud.HudRenderer.visible(mc)) continue; // auto: the HUD card says "ready" already
			mc.gui.hud.resetTitleTimes();
			mc.gui.hud.setSubtitle(Component.literal("§7Slot " + s.number() + ": §f" + (s.item().isEmpty() ? "ready to collect" : s.item())));
			mc.gui.hud.setTitle(Component.literal("§6Forge ready"));
			return; // one at a time
		}
		primed = true;
	}
}
