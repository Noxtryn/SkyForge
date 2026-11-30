package dev.skyforge.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyforge.SkyForge;
import dev.skyforge.stock.StockBook;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;

/**
 * What you have, per SkyBlock profile ({@code config/skyforge/stock/<profile>.json}): a {@link StockBook} filled by the game readers
 * (sacks, inventory, storage) and corrected by hand on the Materials page. The profile comes from the tab list; until it is known the
 * last one is used. Saved at most every five seconds (and on a profile switch). {@link #revision()} counts every change.
 */
public final class ForgeStockStore {
	private static StockBook book;
	private static String profile;
	private static boolean loaded, dirty;
	private static long savedAt;
	private static int revision, seenBookRevision;

	private ForgeStockStore() {
	}

	private static Path dir() {
		return ModPaths.root().resolve("stock");
	}

	private static String safe(String name) {
		String s = name == null ? "" : name.replaceAll("[^A-Za-z0-9_-]", "");
		return s.isEmpty() ? "default" : s;
	}

	private static void ensureLoaded() {
		if (loaded) return;
		loaded = true;
		String last = null;
		try {
			Path idx = dir().resolve("index.json");
			if (Files.isRegularFile(idx)) {
				JsonObject o = JsonParser.parseString(Files.readString(idx, StandardCharsets.UTF_8)).getAsJsonObject();
				if (o.has("profile")) last = o.get("profile").getAsString();
			}
		} catch (Exception e) {
			SkyForge.LOG.warn("stock index unreadable", e);
		}
		profile = last == null ? "default" : last;
		book = load(profile);
		migrateOld();
	}

	/** 0.5/0.6 kept one list set by hand (forgestock.json): it becomes the by-hand counts of the current profile, once. */
	private static void migrateOld() {
		Path old = ModPaths.root().resolve("forgestock.json");
		if (!Files.isRegularFile(old)) return;
		try {
			JsonObject o = JsonParser.parseString(Files.readString(old, StandardCharsets.UTF_8)).getAsJsonObject();
			long now = System.currentTimeMillis();
			if (o.get("counts") instanceof JsonObject c) c.entrySet().forEach(e -> book.setManual(e.getKey(), e.getValue().getAsLong(), now));
			Files.move(old, old.resolveSibling("forgestock.json.old"), StandardCopyOption.REPLACE_EXISTING);
			dirty = true;
			save();
		} catch (Exception e) {
			SkyForge.LOG.warn("old forge stock not taken over", e);
		}
	}

	private static StockBook load(String name) {
		try {
			Path f = dir().resolve(safe(name) + ".json");
			if (Files.isRegularFile(f)) return StockBook.fromJson(JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject());
		} catch (Exception e) {
			SkyForge.LOG.warn("stock of a profile unreadable, starting empty", e);
		}
		return new StockBook();
	}

	/** The book of the active profile (read only for pages; change it through the methods here or {@link #edit}). */
	public static StockBook book() {
		ensureLoaded();
		return book;
	}

	/** The SkyBlock profile whose stock is shown. */
	public static String profile() {
		ensureLoaded();
		return profile;
	}

	/** The tab list named a profile: switch to its stock (saved first). */
	public static void switchProfile(String name) {
		ensureLoaded();
		if (name == null || safe(name).equals(safe(profile))) return;
		if (dirty) save();
		profile = name;
		book = load(name);
		revision++;
		writeIndex();
		SkyForge.LOG.info("SkyForge: SkyBlock profile detected, stock switched");
	}

	/** A change through the readers: {@code change} works on the book; saved later. */
	public static void edit(java.util.function.Consumer<StockBook> change) {
		ensureLoaded();
		change.accept(book);
		touched();
	}

	private static void touched() {
		if (book.revision() != seenBookRevision) {
			seenBookRevision = book.revision();
			revision++;
			dirty = true;
		}
	}

	public static long count(String id) {
		ensureLoaded();
		return book.count(id);
	}

	/** By hand (the Materials page, the planner). */
	public static void set(String id, long n) {
		edit(b -> b.setManual(id, n, System.currentTimeMillis()));
	}

	public static void add(String id, long n) {
		set(id, Math.max(0, count(id) + n));
	}

	/** Back to what the game shows. */
	public static void useReading(String id) {
		edit(b -> b.clearManual(id));
	}

	/** A copy of everything (for the planner and the done steps; give it back with {@link #replace}). */
	public static Map<String, Long> snapshot() {
		ensureLoaded();
		return new HashMap<>(book.totals());
	}

	/** A changed copy back (after a done step): every item whose count changed is set by hand. */
	public static void replace(Map<String, Long> counts) {
		ensureLoaded();
		Map<String, Long> before = book.totals();
		long now = System.currentTimeMillis();
		edit(b -> {
			for (Map.Entry<String, Long> e : counts.entrySet()) {
				long v = e.getValue() == null ? 0 : e.getValue();
				if (before.getOrDefault(e.getKey(), 0L) != v) b.setManual(e.getKey(), v, now);
			}
			for (String id : before.keySet()) if (!counts.containsKey(id)) b.setManual(id, 0, now);
		});
	}

	public static int revision() {
		ensureLoaded();
		return revision;
	}

	/** From the client tick: save when something changed, at most every five seconds. */
	public static void tick() {
		if (!loaded) return;
		touched();
		if (dirty && System.currentTimeMillis() - savedAt > 5000) save();
	}

	/** Save now if something changed (the game closes). */
	public static void flush() {
		if (!loaded) return;
		touched();
		if (dirty) save();
	}

	private static void save() {
		dirty = false;
		savedAt = System.currentTimeMillis();
		try {
			ModPaths.ensure(dir());
			Path f = dir().resolve(safe(profile) + ".json");
			Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
			Files.writeString(tmp, book.toJson().toString(), StandardCharsets.UTF_8);
			Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
			writeIndex();
		} catch (Exception e) {
			SkyForge.LOG.warn("stock could not be saved", e);
		}
	}

	private static void writeIndex() {
		try {
			ModPaths.ensure(dir());
			JsonObject o = new JsonObject();
			o.addProperty("profile", profile);
			Files.writeString(dir().resolve("index.json"), o.toString(), StandardCharsets.UTF_8);
		} catch (Exception e) {
			SkyForge.LOG.warn("stock index could not be saved", e);
		}
	}
}
