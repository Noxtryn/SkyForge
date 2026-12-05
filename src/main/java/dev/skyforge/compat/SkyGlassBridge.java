package dev.skyforge.compat;

import dev.skyforge.config.ModPaths;
import dev.skyforge.gui.DashboardPage;
import dev.skyforge.gui.DashboardScreen;
import java.util.function.Function;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;

/**
 * The bridge to SkyGlass (AI Tools, 30.11.2026): SkyGlass finds this class through the entrypoint "skyglass" in fabric.mod.json and
 * knows nothing else of SkyForge. Only Java types cross it, so neither mod needs the other to build or run:
 * <ul>
 * <li>a {@link Screen} (the screen to go back to): returns the dashboard (Home) that returns there when closed</li>
 * <li>"name" / "version": the mod's name and version</li>
 * <li>"chats": the folder of the saved chats (format "skyglass-chat", {@code chat.ChatLog})</li>
 * <li>"context": a few lines for SkyGlass AI (AI 5): the goals, the next tasks, the forge slots - never names or the inventory</li>
 * <li>"settings": SkyForge's settings for SkyGlass's settings app ({@link SettingsExport}); "settings-saved": save after a change</li>
 * <li>SkyForge as a tool of SkyGlass AI ({@link dev.skyforge.assistant.ToolTalk}, 30.11.2026): "ask" = true (it can be asked),
 * "ask-begin" (a new question), "ask:&lt;one sentence&gt;" = a map with "text" (the rules' answer with the whole plan) and "proposed" (a change
 * that waits, "" when none), "ask-pending" (that change in words), "ask-apply" / "ask-undo" (the player's click in SkyGlass - never
 * the model) = what was done. All on the client thread.</li>
 * </ul>
 * Anything else returns null.
 */
public final class SkyGlassBridge implements Function<Object, Object> {
	private static final dev.skyforge.assistant.ToolTalk TALK = new dev.skyforge.assistant.ToolTalk();

	@Override
	public Object apply(Object in) {
		if (in instanceof Screen parent) return new DashboardScreen(DashboardPage.HOME).parent(parent);
		if (!(in instanceof String s)) return null;
		if (s.startsWith("ask:")) return ask(s.substring(4));
		if (s.startsWith("token:")) { // 5.12.2026: SkyGlass's sign-in for the service ("" = none): no guest's questions then
			dev.skyforge.assistant.llm.CloudClient.bearer(s.substring(6));
			return Boolean.TRUE;
		}
		var world = dev.skyforge.gui.LiveWorld.INSTANCE;
		return switch (s) {
			case "ask" -> {
				dev.skyforge.forge.ForgeDb.request(); // the item data loads in the background, ready when the first question comes
				yield Boolean.TRUE;
			}
			case "ask-begin" -> {
				dev.skyforge.forge.ForgeDb.request();
				TALK.begin(world);
				yield Boolean.TRUE;
			}
			case "ask-pending" -> TALK.pending();
			case "ask-apply" -> TALK.apply(world);
			case "ask-undo" -> TALK.undo(world);
			case "name" -> "SkyForge";
			case "version" -> FabricLoader.getInstance().getModContainer("skyforge").map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("");
			case "chats" -> ModPaths.root().resolve("chats").toString();
			case "context" -> context();
			case "settings" -> SettingsExport.list();
			case "settings-saved" -> {
				SettingsExport.saved();
				yield Boolean.TRUE;
			}
			default -> null;
		};
	}

	/** One sentence of the model, answered by the rules: {"text", "proposed"}. Never throws. */
	private static java.util.Map<String, Object> ask(String sentence) {
		try {
			var out = TALK.ask(sentence, dev.skyforge.gui.LiveWorld.INSTANCE);
			return java.util.Map.of("text", out.text(), "proposed", out.proposed());
		} catch (RuntimeException e) {
			return java.util.Map.of("text", "SkyForge could not answer this (" + e.getClass().getSimpleName() + "). Answer from the wiki this time.", "proposed", "");
		}
	}

	/** At most about 600 characters; empty when nothing is planned yet. Read on the render thread. */
	static String context() {
		try {
			var w = dev.skyforge.gui.LiveWorld.INSTANCE;
			if (w.catalog() == null) return "";
			java.util.List<String> goals = new java.util.ArrayList<>();
			for (var g : w.profile().activeGoals()) goals.add(g.label(w.catalog()));
			java.util.List<String> next = new java.util.ArrayList<>();
			for (var t : dev.skyforge.gui.TasksCache.tasks()) {
				if (next.size() >= 3) break;
				next.add(t.title());
			}
			if (goals.isEmpty() && next.isEmpty()) return "";
			String s = "SkyForge (forge planner): goals " + (goals.isEmpty() ? "none" : String.join(", ", goals)) + "; next steps: "
					+ (next.isEmpty() ? "none" : String.join("; ", next)) + "; forge slots: " + w.slotCount() + ".";
			return s.length() > 600 ? s.substring(0, 599) + "…" : s;
		} catch (RuntimeException e) {
			return "";
		}
	}
}
