package dev.skyforge.input;

import dev.skyforge.SkyForge;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import com.mojang.blaze3d.platform.InputConstants;

/**
 * SkyForge's keys (change them under Options > Controls): N opens the dashboard (K is SkyAttribute's, L is Advancements), G shows the
 * way to the next raw material (J is SkyAttribute's guide).
 */
public final class SkyForgeKeys {
	private static KeyMapping openDashboard, guide;

	private SkyForgeKeys() {}

	public static void register() {
		KeyMapping.Category category = KeyMapping.Category.register(
				Identifier.fromNamespaceAndPath(SkyForge.MOD_ID, "main"));
		openDashboard = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.skyforge.open_dashboard", InputConstants.KEY_N, category));
		guide = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyforge.guide", InputConstants.KEY_G, category));
	}

	public static KeyMapping openKey() {
		return openDashboard;
	}

	public static KeyMapping guideKey() {
		return guide;
	}

	public static void tick(Minecraft mc) {
		while (openDashboard.consumeClick()) {
			if (mc.gui.screen() == null) {
				SkyForge.openDashboard(mc, null);
			}
		}
		while (guide.consumeClick()) {
			if (mc.gui.screen() == null) dev.skyforge.gui.guide.GuideRuntime.toggle();
		}
		dev.skyforge.gui.guide.GuideRuntime.tick(mc);
	}
}
