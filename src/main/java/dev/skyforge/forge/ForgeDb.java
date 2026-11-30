package dev.skyforge.forge;

import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Access to the forge catalog for the mod - like {@code ShardDb} in SkyAttribute: built once, on first need, in a background thread
 * (not while the mod starts, never while drawing). If building fails the mod stays usable: {@link #state()} is FAILED and
 * {@link #error()} says why.
 */
public final class ForgeDb {
	public enum State {
		NOT_STARTED, LOADING, READY, FAILED
	}

	private static final AtomicReference<State> STATE = new AtomicReference<>(State.NOT_STARTED);
	private static volatile ForgeCatalog data;
	private static volatile String error;
	private static volatile long loadMillis = -1;
	private static volatile Consumer<String> log = s -> {};
	private static volatile Consumer<Throwable> logError = t -> {};

	private ForgeDb() {
	}

	public static void logger(Consumer<String> info, Consumer<Throwable> err) {
		log = info;
		logError = err;
	}

	/** Starts building, if not done yet. Returns at once. */
	public static void request() {
		if (!STATE.compareAndSet(State.NOT_STARTED, State.LOADING)) return;
		Thread t = new Thread(ForgeDb::loadNow, "SkyForge forge data");
		t.setDaemon(true);
		t.start();
	}

	/** Builds right here (tests, the self-test). */
	public static ForgeCatalog loadNowForTest() {
		STATE.set(State.LOADING);
		loadNow();
		return data;
	}

	private static void loadNow() {
		long start = System.nanoTime();
		try {
			ForgeCatalog c = ForgeCatalog.build();
			loadMillis = (System.nanoTime() - start) / 1_000_000;
			data = c;
			STATE.set(State.READY);
			log.accept("forge data loaded: " + c.size() + " items, " + c.forgeItems().size() + " forge recipes in " + loadMillis + " ms");
		} catch (Throwable e) {
			error = e.getClass().getSimpleName() + (e.getMessage() != null ? ": " + e.getMessage() : "");
			STATE.set(State.FAILED);
			logError.accept(e);
		}
	}

	public static State state() {
		return STATE.get();
	}

	/** The catalog, or null while it is not built. Starts building when needed. */
	public static ForgeCatalog get() {
		ForgeCatalog d = data;
		if (d == null) request();
		return d;
	}

	public static String error() {
		return error;
	}

	public static long loadMillis() {
		return loadMillis;
	}
}
