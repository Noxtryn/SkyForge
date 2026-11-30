package dev.skyforge;

import dev.skyforge.command.SkyForgeCommands;
import dev.skyforge.config.Settings;
import dev.skyforge.forge.ForgeDb;
import dev.skyforge.dump.ContainerDump;
import dev.skyforge.gui.DashboardPage;
import dev.skyforge.gui.DashboardScreen;
import dev.skyforge.input.SkyForgeKeys;
import dev.skyforge.ui.Palette;
import dev.skyforge.util.Guard;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Einziger Einstiegspunkt der Mod (Client). */
public final class SkyForge implements ClientModInitializer {
	public static final String MOD_ID = "skyforge";
	public static final Logger LOG = LoggerFactory.getLogger("SkyForge");

	/** Von Befehlen gesetzt: öffnet im nächsten Tick, wenn der Chat zu ist. */
	private static boolean openNextTick;
	private static DashboardPage openPage;
	private static String openArg;
	private static final java.util.List<Runnable> NEXT_TICK = new java.util.ArrayList<>();

	/** Im nächsten Tick ausführen (z. B. nach einem Befehl, wenn der Chat zu ist). */
	public static void nextTick(Runnable r) {
		synchronized (NEXT_TICK) {
			NEXT_TICK.add(r);
		}
	}

	@Override
	public void onInitializeClient() {
		long initStart = System.nanoTime(); // Einfluss auf den Spielstart (Endphase): steht im Log
		Settings.load();
		// the forge data is NOT loaded here but in the background when first needed (ForgeDb.request)
		ForgeDb.logger(LOG::info, t -> LOG.error("SkyForge: forge data failed to load", t));
		Palette.rebuild();
		Settings.onChange(Palette::rebuild);
		SkyForgeKeys.register();
		SkyForgeCommands.register();
		ContainerDump.register();
		dev.skyforge.record.Recorder.register();
		dev.skyforge.gui.hud.HudRenderer.register();
		dev.skyforge.gui.ForgeHelper.register();
		dev.skyforge.read.StockReader.register();

		ClientTickEvents.END_CLIENT_TICK.register(mc -> Guard.run("tick", () -> {
			if (openNextTick) {
				openNextTick = false;
				if (!Guard.disabled(DashboardScreen.GUARD)) {
					mc.gui.setScreen(new DashboardScreen(openPage, openArg));
				}
			}
			java.util.List<Runnable> run;
			synchronized (NEXT_TICK) {
				run = new java.util.ArrayList<>(NEXT_TICK);
				NEXT_TICK.clear();
			}
			for (Runnable r : run) Guard.run("next-tick", r);
			SkyForgeKeys.tick(mc);
			dev.skyforge.read.StockReader.tick(mc);
		}));
		LOG.info("SkyForge: client init {} ms", (System.nanoTime() - initStart) / 1_000_000);
	}

	/** Öffnet das Dashboard im nächsten Tick ({@code page} null = Startseite nach Einstellung). */
	public static void requestOpen(DashboardPage page) {
		requestOpen(page, null);
	}

	/** Wie {@link #requestOpen(DashboardPage)}, mit Argument (z. B. Shard-ID). */
	public static void requestOpen(DashboardPage page, String arg) {
		openArg = arg;
		openPage = page;
		openNextTick = true;
	}

	public static void openDashboard(Minecraft mc, DashboardPage page) {
		if (Guard.disabled(DashboardScreen.GUARD)) return;
		mc.gui.setScreen(new DashboardScreen(page));
	}
}
