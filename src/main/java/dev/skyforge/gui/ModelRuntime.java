package dev.skyforge.gui;

import dev.skyforge.SkyForge;
import dev.skyforge.assistant.LocalAssistant;
import dev.skyforge.assistant.ModelAssistant;
import dev.skyforge.assistant.llm.ConsentGate;
import dev.skyforge.assistant.llm.HttpLlmClient;
import dev.skyforge.assistant.llm.LlmClient;
import dev.skyforge.config.KeyStore;
import dev.skyforge.config.Settings;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * The way to the model (from SkyAttribute, same author, without the cloud until phase 17): Local (Ollama on this PC) or Own key (an
 * OpenAI-compatible provider with the player's key, only after consent for exactly that address - {@link ConsentGate}). Mode Auto: the
 * local model when it is ready, else the own key when set up and allowed, else the rules; "Rules": never a model; "Model": always the
 * chosen way, rules with a note when it fails. Network only on request (a question, opening the dashboard, Settings, "Test"), in its
 * own thread.
 */
public final class ModelRuntime {
	public enum Route {LOCAL, KEY, CLOUD}

	/** The online model: after so many seconds the rules answer (no network, slow service). */
	public static final int CLOUD_TIMEOUT_SECONDS = 8;

	private static final ExecutorService EXEC = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "SkyForge model");
		t.setDaemon(true);
		return t;
	});
	private static ModelAssistant assistant;
	private static LlmClient client;
	private static String key = "";
	private static volatile LlmClient.Health health;
	private static volatile String healthFor = "";
	private static volatile boolean checking;
	private static volatile int revision;
	private static volatile long checkedAt;

	private ModelRuntime() {
	}

	static LlmClient.Config localConfig() {
		Settings s = Settings.get();
		LlmClient.Config.Protocol p = switch (s.modelProtocol) {
			case Settings.PROTOCOL_OLLAMA -> LlmClient.Config.Protocol.OLLAMA;
			case Settings.PROTOCOL_OPENAI -> LlmClient.Config.Protocol.OPENAI;
			default -> LlmClient.Config.Protocol.AUTO;
		};
		return new LlmClient.Config(s.modelUrl, s.modelName, p, s.modelKeepAlive, s.modelCpuOnly, s.modelThink, 4096);
	}

	static int timeout(Route r) {
		Settings s = Settings.get();
		if (r == Route.LOCAL) return s.modelCpuOnly ? Math.max(60, s.modelTimeout) : s.modelTimeout;
		if (r == Route.CLOUD) return CLOUD_TIMEOUT_SECONDS;
		return Math.max(25, s.modelTimeout);
	}

	public static boolean keyConsented() {
		Settings s = Settings.get();
		return !s.keyUrl.isBlank() && s.keyUrl.trim().equals(s.consentKey);
	}

	static boolean keyReady() {
		Settings s = Settings.get();
		return KeyStore.has() && !s.keyUrl.isBlank() && !s.keyModel.isBlank() && keyConsented();
	}

	public static boolean localReady() {
		LlmClient.Health h = health;
		Settings s = Settings.get();
		return addressAllowed(s.modelUrl) && h != null && h.state() == LlmClient.State.READY && healthFor.equals(s.modelUrl + "|" + s.modelName);
	}

	/** The way for the next answer, or null (the rules answer). */
	public static Route route() {
		Settings s = Settings.get();
		if (Settings.ASSIST_RULES.equals(s.assistantMode)) return null;
		if (Settings.ASSIST_MODEL.equals(s.assistantMode)) {
			if (Settings.SOURCE_KEY.equals(s.modelSource)) return Route.KEY;
			if (Settings.SOURCE_CLOUD.equals(s.modelSource)) return CloudRuntime.available() ? Route.CLOUD : null;
			return addressAllowed(s.modelUrl) ? Route.LOCAL : null;
		}
		if (localReady()) return Route.LOCAL;
		if (keyReady()) return Route.KEY;
		if (CloudRuntime.usable()) return Route.CLOUD;
		return null;
	}

	/** The small badge in the column: "offline", "local model", "own key". */
	public static String badge() {
		Route r = route();
		return r == null ? "offline" : r == Route.LOCAL ? "local model" : r == Route.KEY ? "own key" : "online";
	}

	public static boolean addressAllowed(String url) {
		return HttpLlmClient.isLocal(url) || url.trim().equals(Settings.get().modelRemoteOk);
	}

	private static LlmClient build(Route r) {
		Settings s = Settings.get();
		return switch (r) {
			case LOCAL -> new HttpLlmClient(localConfig());
			case KEY -> new ConsentGate(new HttpLlmClient(new LlmClient.Config(s.keyUrl.trim(), s.keyModel.trim(), LlmClient.Config.Protocol.OPENAI, 0, false,
					false, 0), new HttpLlmClient.Remote(KeyStore.get(), s.keyReasoning.trim())), ModelRuntime::keyConsented);
			case CLOUD -> new ConsentGate(CloudRuntime.client(), CloudRuntime::allowed);
		};
	}

	/** The client's key: way and settings (of the API key only a check value, never the key). */
	private static String keyFor(Route r) {
		Settings s = Settings.get();
		return switch (r) {
			case LOCAL -> "L|" + localConfig() + "|" + timeout(r);
			case KEY -> "K|" + s.keyUrl + "|" + s.keyModel + "|" + s.keyReasoning + "|" + Integer.toHexString(KeyStore.get().hashCode()) + "|" + timeout(r);
			case CLOUD -> "C|" + dev.skyforge.config.CloudConfig.url() + "|" + timeout(r);
		};
	}

	/** The assistant with the model of the current way (or null: the rules answer). */
	public static synchronized ModelAssistant assistant(LocalAssistant local) {
		Route r = route();
		if (r == null) return null;
		String k = keyFor(r);
		if (client == null || assistant == null || assistant.local() != local || !k.equals(key)) {
			client = build(r);
			assistant = new ModelAssistant(client, local, timeout(r));
			key = k;
		}
		return assistant.options(!Settings.ASSIST_MODEL.equals(Settings.get().assistantMode), Settings.get().modelText);
	}

	/**
	 * Should the column ask once whether the online model may help? Only when this jar has the online service, it is not decided yet,
	 * mode is Auto and no other model is ready.
	 */
	public static boolean shouldAskForCloud() {
		Settings s = Settings.get();
		return CloudRuntime.available() && CloudRuntime.ASK.equals(s.onlineModel) && Settings.ASSIST_AUTO.equals(s.assistantMode) && !localReady() && !keyReady();
	}

	/** Answers off the game thread (the model takes seconds). */
	public static void submit(Runnable r) {
		EXEC.submit(r);
	}

	public static LlmClient.Health health() {
		return health;
	}

	public static boolean checking() {
		return checking;
	}

	public static int revision() {
		return revision;
	}

	/** Checks Ollama on this PC (own thread). */
	public static void check() {
		if (checking) return;
		checking = true;
		HttpLlmClient c = new HttpLlmClient(localConfig());
		String forKey = Settings.get().modelUrl + "|" + Settings.get().modelName;
		EXEC.submit(() -> {
			try {
				health = c.health();
				healthFor = forKey;
			} catch (Throwable t) {
				health = new LlmClient.Health(LlmClient.State.ERROR, "", "", List.of(), t.getClass().getSimpleName());
			} finally {
				checking = false;
				checkedAt = System.currentTimeMillis();
				revision++;
			}
		});
	}

	/** Opening the dashboard: in mode Auto/Model check the local model in the background (at most once a minute). */
	public static void checkSoon() {
		CloudRuntime.fetchOnce(); // the online model's state, once a session (only with consent; otherwise no connection)
		Settings s = Settings.get();
		if (Settings.ASSIST_RULES.equals(s.assistantMode) || !addressAllowed(s.modelUrl)) return;
		if (checking || System.currentTimeMillis() - checkedAt < 60_000) return;
		check();
	}

	/** The "Test" button: check and ask a tiny question; the result as one sentence. Nothing goes out without consent. */
	public static void test(Consumer<String> done) {
		if (checking) return;
		checking = true;
		Route route = route() != null ? route() : Settings.SOURCE_KEY.equals(Settings.get().modelSource) ? Route.KEY
				: Settings.SOURCE_CLOUD.equals(Settings.get().modelSource) && CloudRuntime.available() ? Route.CLOUD : Route.LOCAL;
		LlmClient c = build(route);
		EXEC.submit(() -> {
			String out;
			try {
				LlmClient.Health h = c.health();
				if (route == Route.LOCAL) {
					health = h;
					healthFor = Settings.get().modelUrl + "|" + Settings.get().modelName;
				}
				if (h.state() != LlmClient.State.READY) out = h.message();
				else if (route == Route.CLOUD) out = "Ready: the online model answers" + (h.models().isEmpty() ? "" : " (" + h.models().get(0) + ")");
				else {
					long t0 = System.nanoTime();
					LlmClient.Result r = c.chat(new LlmClient.Request(List.of(LlmClient.Msg.user("Reply with the single word OK.")), null, 8,
							System.nanoTime() + 60_000_000_000L), LlmClient.Progress.NONE, new LlmClient.Cancel());
					long ms = (System.nanoTime() - t0) / 1_000_000;
					String where = route == Route.LOCAL ? "" : " via " + host(Settings.get().keyUrl);
					out = "Ready" + where + ": answered \"" + r.content().replaceAll("\\s+", " ").trim() + "\" in " + String.format(Locale.ROOT, "%.1f", ms / 1000.0) + " s";
				}
			} catch (LlmClient.LlmException e) {
				out = switch (e.kind) {
					case UNAVAILABLE -> "Nothing answered: " + e.getMessage();
					case TIMEOUT -> "No answer within 60 s";
					case AUTH -> "The provider rejected the key";
					case LIMIT -> "Limit reached at the provider";
					case CONSENT -> "Not allowed to send yet";
					default -> e.kind + ": " + e.getMessage();
				};
			} catch (Throwable t) {
				SkyForge.LOG.warn("SkyForge: model test failed ({})", t.getClass().getSimpleName());
				out = "Test failed: " + t.getClass().getSimpleName();
			} finally {
				checking = false;
			}
			done.accept(out);
			revision++;
		});
	}

	public static String host(String url) {
		try {
			String h = URI.create(url.trim()).getHost();
			return h == null ? url : h;
		} catch (RuntimeException e) {
			return url;
		}
	}
}
