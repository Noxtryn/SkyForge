package dev.skyforge.assistant;

import dev.skyforge.assistant.llm.LlmClient;
import dev.skyforge.forge.ForgeCatalog;
import dev.skyforge.forgeplan.ForgeGoal;
import dev.skyforge.forgeplan.ForgeTemplates;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The assistant with a language model (Ollama on this PC, or a provider with the player's own key), built like SkyAttribute's: the
 * model never computes.
 * <ol>
 * <li>First the mod itself: a typical flow ({@link Playbook}), then the rules ({@link Nlu}) - also for several requests in one sentence
 * ("add Divan's Drill and plan my day"). Fast, exact, no model needed.</li>
 * <li>Only what the rules do not understand goes to the model: sentence + tool list + a short context in, a fixed JSON out (up to
 * three tool calls or one question back), checked by {@link ModelPlan}; the mod runs the calls with the rules' own answers. Changes still
 * need Apply.</li>
 * <li>Optionally the model writes the first sentence over the results ({@code modelText}), only from those facts.</li>
 * </ol>
 * No model, too slow, nonsense or an unknown tool: the rules answer (in mode "Model" with a small note why). No Minecraft, tested.
 */
public final class ModelAssistant {
	/** Progress for the column (from the worker thread). */
	public interface Listener {
		Listener NONE = s -> {
		};

		void status(String s);
	}

	private final LlmClient client;
	private final LocalAssistant local;
	private final long timeoutNanos;
	private volatile boolean quiet = true;
	private volatile boolean modelText;
	/** Who answered last: "rules" or "model". */
	private volatile String lastSource = "rules";

	public ModelAssistant(LlmClient client, LocalAssistant local, int timeoutSeconds) {
		this.client = client;
		this.local = local;
		this.timeoutNanos = Math.max(1, timeoutSeconds) * 1_000_000_000L;
	}

	/** {@code quiet}: no note when the rules answer instead (mode Auto); {@code text}: the model writes the first sentence. */
	public ModelAssistant options(boolean quiet, boolean text) {
		this.quiet = quiet;
		this.modelText = text;
		return this;
	}

	public LocalAssistant local() {
		return local;
	}

	public String lastSource() {
		return lastSource;
	}

	private static final String[] JOINS = {" and then ", " und dann ", " and also ", " und auch ", " and ", " und ", "; ", ". ", "? "};

	public Reply respond(String text, World w, Listener listener, LlmClient.Cancel cancel) {
		lastSource = "rules";
		ForgeCatalog c = w.catalog();
		String t = text == null ? "" : text.strip();
		Lang lang = Lang.of(t, local.lang());
		ForgeTemplates.Template tp = Playbook.match(t);
		if (tp != null) return local.playbook(tp, lang);
		Nlu.Parse whole = Nlu.parse(c, t, local.lang());
		// several requests in one sentence: each part the rules understand
		List<Nlu.Parse> parts = split(c, t, lang);
		if (parts.size() >= 2) {
			List<Reply> rs = new ArrayList<>();
			for (Nlu.Parse p : parts) rs.add(local.run(p, w));
			return local.combine(rs, lang);
		}
		// an item and many words around it the rules did not use ("could u put three of them plates on my list"): the model reads it
		boolean loose = whole.intent() == Nlu.Intent.ITEM_INFO && whole.item() != null
				&& ItemFinder.words(t).length - (whole.item().to() - whole.item().from()) > 3;
		if (whole.intent() != Nlu.Intent.UNKNOWN && !loose) return local.run(whole, w);
		// the model, for what the rules do not understand
		String why;
		try {
			listener.status(lang.t("Thinking…", "Denke nach…"));
			long deadline = System.nanoTime() + timeoutNanos;
			LlmClient.Result res = client.chat(new LlmClient.Request(List.of(LlmClient.Msg.system(ModelPlan.instructions()),
					LlmClient.Msg.user(context(w, lang) + "\nPlayer: " + t)), ModelPlan.schema(), 300, deadline, false, t, context(w, lang)),
					LlmClient.Progress.NONE, cancel);
			ModelPlan.Plan plan = ModelPlan.parse(res.content(), c, lang);
			lastSource = "model";
			if (plan.calls().isEmpty()) {
				// no command for SkyForge: a free question - SkyGlass's chat answers it (web search, every item), never "I cannot"
				Reply free = free(t, w, lang, listener, cancel);
				return free != null ? free : new Reply(Nlu.Intent.UNKNOWN, lang, List.of(new Reply.Text(plan.ask(), false)), null);
			}
			List<Reply> rs = new ArrayList<>();
			for (Nlu.Parse p : plan.calls()) rs.add(local.run(p, w));
			Reply r = local.combine(rs, lang);
			if (modelText && client.canWriteText() && r.pending() == null) r = withSentence(r, t, lang, cancel);
			return r;
		} catch (ModelPlan.Invalid e) {
			Reply free = free(t, w, lang, listener, cancel);
			if (free != null) return free;
			why = lang.t("the model gave no usable answer", "das Modell gab keine brauchbare Antwort");
		} catch (LlmClient.LlmException e) {
			why = switch (e.kind) {
				case TIMEOUT -> lang.t("the model took too long", "das Modell war zu langsam");
				case CANCELLED -> lang.t("cancelled", "abgebrochen");
				case CONSENT -> lang.t("sending is not allowed yet (Settings)", "Senden ist noch nicht erlaubt (Einstellungen)");
				case AUTH -> lang.t("the provider rejected the key", "der Anbieter hat den Schlüssel abgelehnt");
				case LIMIT -> lang.t("limit reached at the provider", "Grenze beim Anbieter erreicht");
				default -> lang.t("the model is not reachable", "das Modell ist nicht erreichbar");
			};
		}
		Reply r = local.run(whole, w);
		if (quiet) return r;
		List<Reply.Block> b = new ArrayList<>(r.blocks());
		b.add(new Reply.Text(lang.t("(Rules answered: %s.)", "(Die Regeln haben geantwortet: %s.)", why), true));
		return new Reply(r.intent(), r.lang(), List.copyOf(b), r.pending());
	}

	/**
	 * A free question to the online chat (30.11.2026, the owner: "er soll viel mehr wissen ... und nicht sagen er kann mir nicht
	 * helfen"): only with SkyForge's cloud (Claude), else null and the old answer stays.
	 */
	private Reply free(String question, World w, Lang lang, Listener listener, LlmClient.Cancel cancel) {
		if (!(client instanceof dev.skyforge.assistant.llm.CloudClient cc)) return null;
		try {
			listener.status(lang.t("Searching the web…", "Suche im Internet…"));
			dev.skyforge.assistant.llm.CloudClient.FreeAnswer a = cc.freeChat(question, context(w, lang) + " Asked in SkyForge (the forge planner).", cancel);
			lastSource = "model";
			return local.freeAnswer(a.text(), dev.skyforge.assistant.llm.CloudClient.hosts(a.sources()), lang);
		} catch (LlmClient.LlmException e) {
			return null;
		}
	}

	/** Parts of a sentence joined by "and"/"und"/";" that each are a known request; empty when it is one request. */
	static List<Nlu.Parse> split(ForgeCatalog c, String text, Lang lang) {
		String low = " " + text.toLowerCase(Locale.ROOT) + " ";
		for (String j : JOINS) {
			if (!low.contains(j)) continue;
			String[] bits = (" " + text + " ").split("(?i)" + java.util.regex.Pattern.quote(j));
			if (bits.length < 2 || bits.length > ModelPlan.MAX_CALLS) continue;
			List<Nlu.Parse> out = new ArrayList<>();
			for (String b : bits) {
				if (b.isBlank()) continue;
				Nlu.Parse p = Nlu.parse(c, b.strip(), lang);
				if (p.intent() == Nlu.Intent.UNKNOWN || p.intent() == Nlu.Intent.APPLY || p.intent() == Nlu.Intent.CANCEL) return List.of();
				out.add(p);
			}
			if (out.size() >= 2 && out.stream().map(Nlu.Parse::intent).distinct().count() >= 2 || out.size() >= 2 && differentItems(out)) return out;
			return List.of();
		}
		return List.of();
	}

	private static boolean differentItems(List<Nlu.Parse> ps) {
		return ps.stream().map(Nlu.Parse::itemId).distinct().count() == ps.size();
	}

	/** A few facts for the model: the goals, the slots, the language. Never names, never the inventory. */
	static String context(World w, Lang lang) {
		List<String> goals = new ArrayList<>();
		for (ForgeGoal g : w.profile().activeGoals()) goals.add(g.label(w.catalog()));
		return "Language: " + (lang == Lang.DE ? "German" : "English") + ". Goals: " + (goals.isEmpty() ? "none" : String.join(", ", goals))
				+ ". Forge slots: " + w.slotCount() + ".";
	}

	/** Step 2: the model writes the first sentence over the facts of the answer (only from them); on any trouble the mod's own stays. */
	private Reply withSentence(Reply r, String question, Lang lang, LlmClient.Cancel cancel) {
		try {
			String facts = r.text();
			LlmClient.Result res = client.chat(new LlmClient.Request(List.of(LlmClient.Msg.system("Answer the Hypixel SkyBlock player in one or two short sentences in "
					+ (lang == Lang.DE ? "German" : "English") + ", using ONLY the facts given. Do not add numbers, items or advice that are not in the facts."),
					LlmClient.Msg.user("Question: " + question + "\nFacts:\n" + facts)), null, 120, System.nanoTime() + timeoutNanos), LlmClient.Progress.NONE, cancel);
			String s = res.content() == null ? "" : res.content().strip();
			if (s.isEmpty() || s.length() > 400) return r;
			List<Reply.Block> b = new ArrayList<>();
			b.add(new Reply.Text(s, false));
			boolean replaced = false;
			for (Reply.Block x : r.blocks()) {
				if (!replaced && x instanceof Reply.Text) {
					replaced = true;
					continue;
				}
				b.add(x);
			}
			return new Reply(r.intent(), r.lang(), List.copyOf(b), r.pending());
		} catch (Exception e) {
			return r;
		}
	}
}
