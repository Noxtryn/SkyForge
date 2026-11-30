package dev.skyforge.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.skyforge.SkyForge;
import dev.skyforge.forge.ForgeCatalog;
import dev.skyforge.forge.ForgeDb;
import dev.skyforge.forge.ForgeItem;
import dev.skyforge.forge.ForgeQuery;
import dev.skyforge.dump.WorldDump;
import dev.skyforge.gui.DashboardPage;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

/**
 * /skyforge and the alias /skyf: dashboard, ui (gallery), item &lt;name&gt;, record, dump.
 * Ob der Server selbst einen Befehl "skyf" kennt, schreibt /skyforge dump in die Datei.
 */
public final class SkyForgeCommands {
	public static final String MAIN = "skyforge";
	public static final String ALIAS = "skyf";

	private SkyForgeCommands() {}

	public static void register() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
			register(dispatcher, MAIN);
			register(dispatcher, ALIAS);
		});
	}

	/** Suggestions: forge item names (the data loads in the background on first use). */
	private static final SuggestionProvider<FabricClientCommandSource> ITEM_NAMES = (ctx, builder) -> {
		ForgeCatalog c = ForgeDb.get();
		if (c == null) ForgeDb.request();
		else {
			String typed = builder.getRemaining().toLowerCase(Locale.ROOT);
			int n = 0;
			for (ForgeItem it : c.all()) {
				if (it.raw()) continue;
				if (it.name().toLowerCase(Locale.ROOT).startsWith(typed) && n++ < 50) builder.suggest(it.name());
			}
		}
		return builder.buildFuture();
	};

	private static void register(CommandDispatcher<FabricClientCommandSource> d, String name) {
		d.register(literal(name)
				.executes(ctx -> {
					SkyForge.requestOpen(null);
					return 1;
				})
				.then(literal("ui").executes(ctx -> {
					SkyForge.requestOpen(DashboardPage.GALLERY);
					return 1;
				}))
				.then(literal("item").executes(ctx -> {
					SkyForge.requestOpen(DashboardPage.ITEMS);
					return 1;
				}).then(argument("name", StringArgumentType.greedyString()).suggests(ITEM_NAMES).executes(ctx -> {
					String q = StringArgumentType.getString(ctx, "name");
					ForgeCatalog c = ForgeDb.get();
					String target = q;
					if (c != null) {
						List<ForgeItem> hits = ForgeQuery.search(c, q, 1);
						if (hits.isEmpty()) {
							ctx.getSource().sendError(Component.literal("SkyForge: no item matches \"" + q + "\""));
							return 0;
						}
						target = hits.get(0).id();
					}
					SkyForge.requestOpen(DashboardPage.ITEM, target);
					return 1;
				})))
				.then(literal("record").executes(ctx -> {
					try {
						boolean was = dev.skyforge.record.Recorder.running();
						String f = dev.skyforge.record.Recorder.toggle();
						ctx.getSource().sendFeedback(Component.literal("SkyForge record " + (was ? "stopped: " : "started: ") + f));
						return 1;
					} catch (Exception e) {
						dev.skyforge.SkyForge.LOG.warn("SkyForge: record failed", e);
						ctx.getSource().sendError(Component.literal("SkyForge record failed (see log)"));
						return 0;
					}
				}))
				.then(literal("dump").executes(ctx -> {
					FabricClientCommandSource src = ctx.getSource();
					try {
						String fileName = WorldDump.write(src.getClient());
						src.sendFeedback(Component.literal("SkyForge: " + fileName));
					} catch (Throwable e) {
						SkyForge.LOG.warn("Dump fehlgeschlagen", e);
						src.sendError(Component.literal("SkyForge: Dump fehlgeschlagen (siehe Log)"));
					}
					return 1;
				})));
	}
}
