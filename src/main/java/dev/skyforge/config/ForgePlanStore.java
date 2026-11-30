package dev.skyforge.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.skyforge.SkyForge;
import dev.skyforge.forgeplan.ForgeProfile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * The forge plan profiles (like {@code PlanStore}): {@code config/skyforge/forgeplans/<name>.json} each and {@code index.json} with the
 * order and the active one. Always at least one ("Forge goals"). Every change is saved at once; {@link #revision()} counts them.
 */
public final class ForgePlanStore {
	private static final List<ForgeProfile> PROFILES = new ArrayList<>();
	private static ForgeProfile active;
	private static int revision;
	private static boolean loaded;

	private ForgePlanStore() {}

	private static Path dir() {
		return ModPaths.root().resolve("forgeplans");
	}

	private static void ensureLoaded() {
		if (loaded) return;
		loaded = true;
		String activeName = null;
		try {
			Path idx = dir().resolve("index.json");
			List<String> order = new ArrayList<>();
			if (Files.isRegularFile(idx)) {
				JsonObject o = JsonParser.parseString(Files.readString(idx, StandardCharsets.UTF_8)).getAsJsonObject();
				if (o.has("active")) activeName = o.get("active").getAsString();
				if (o.get("order") instanceof JsonArray a) for (JsonElement e : a) order.add(e.getAsString());
			}
			if (Files.isDirectory(dir())) {
				List<Path> files;
				try (Stream<Path> s = Files.list(dir())) {
					files = s.filter(p -> p.getFileName().toString().endsWith(".json") && !p.getFileName().toString().equals("index.json")).sorted().toList();
				}
				for (Path f : files) {
					try {
						PROFILES.add(ForgeProfile.fromJson(Files.readString(f, StandardCharsets.UTF_8)));
					} catch (Exception e) {
						SkyForge.LOG.warn("forge plan file unreadable, skipped: " + f.getFileName(), e);
						Files.move(f, f.resolveSibling(f.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
					}
				}
				PROFILES.sort((a, b) -> Integer.compare(pos(order, a.name), pos(order, b.name)));
			}
		} catch (Exception e) {
			SkyForge.LOG.warn("forge plans could not be read", e);
		}
		if (PROFILES.isEmpty()) {
			ForgeProfile p = new ForgeProfile("Forge goals");
			PROFILES.add(p);
			save(p);
		}
		active = find(activeName);
		if (active == null) active = PROFILES.get(0);
		saveIndex();
	}

	private static int pos(List<String> order, String name) {
		int i = order.indexOf(name);
		return i < 0 ? Integer.MAX_VALUE : i;
	}

	public static ForgeProfile active() {
		ensureLoaded();
		return active;
	}

	public static List<ForgeProfile> all() {
		ensureLoaded();
		return List.copyOf(PROFILES);
	}

	/** Zählt jede Änderung (Ziele, Schalter, Profile). */
	public static int revision() {
		return revision;
	}

	private static ForgeProfile find(String name) {
		if (name == null) return null;
		for (ForgeProfile p : PROFILES) if (p.name.equals(name)) return p;
		return null;
	}

	/** Freier Name (hängt " 2", " 3" … an). */
	public static String freeName(String base) {
		ensureLoaded();
		String n = base;
		for (int i = 2; find(n) != null; i++) n = base + " " + i;
		return n;
	}

	public static void switchTo(ForgeProfile p) {
		ensureLoaded();
		active = p;
		changed(null);
	}

	public static ForgeProfile create(String name) {
		ensureLoaded();
		ForgeProfile p = new ForgeProfile(freeName(name.isBlank() ? "Plan" : name.trim()));
		PROFILES.add(p);
		active = p;
		changed(p);
		return p;
	}

	public static ForgeProfile duplicate(ForgeProfile src) {
		ensureLoaded();
		ForgeProfile p = src.copy(freeName(src.name + " copy"));
		PROFILES.add(PROFILES.indexOf(src) + 1, p);
		active = p;
		changed(p);
		return p;
	}

	public static void rename(ForgeProfile p, String name) {
		ensureLoaded();
		if (name == null || name.isBlank() || name.trim().equals(p.name)) return;
		deleteFile(p);
		p.name = freeName(name.trim());
		changed(p);
	}

	/** Löscht ein Profil (das letzte bleibt immer). */
	public static boolean delete(ForgeProfile p) {
		ensureLoaded();
		if (PROFILES.size() <= 1) return false;
		PROFILES.remove(p);
		deleteFile(p);
		if (active == p) active = PROFILES.get(0);
		changed(null);
		return true;
	}

	/** Importiertes Profil als NEUES Profil anlegen (nie ein vorhandenes überschreiben) und dorthin wechseln. */
	public static ForgeProfile importProfile(ForgeProfile p) {
		ensureLoaded();
		p.name = freeName(p.name == null || p.name.isBlank() ? "Imported forge plan" : p.name.trim());
		PROFILES.add(p);
		active = p;
		changed(p);
		return p;
	}

	/** Alle Profile als JSON und das aktive (für "Undo" des Assistenten). */
	public static Object snapshot() {
		ensureLoaded();
		return new Object[] {PROFILES.stream().map(ForgeProfile::toJson).toList(), active.name};
	}

	@SuppressWarnings("unchecked")
	public static void restore(Object snap) {
		ensureLoaded();
		Object[] s = (Object[]) snap;
		List<String> json = (List<String>) s[0];
		for (ForgeProfile p : PROFILES) deleteFile(p);
		PROFILES.clear();
		for (String j : json) PROFILES.add(ForgeProfile.fromJson(j));
		active = find((String) s[1]);
		if (active == null) active = PROFILES.get(0);
		revision++;
		for (ForgeProfile p : PROFILES) save(p);
		saveIndex();
	}

	/** Vergisst alles im Speicher; beim nächsten Zugriff wird neu gelesen (Sandbox des Selbsttests). */
	public static void reset() {
		PROFILES.clear();
		active = null;
		loaded = false;
		revision++;
	}

	/** Nach jeder Änderung an Zielen oder Schaltern des aktiven Profils aufrufen. */
	public static void changed() {
		changed(active());
	}

	private static void changed(ForgeProfile p) {
		revision++;
		if (p != null) save(p);
		saveIndex();
	}

	private static String slug(String name) {
		String s = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]+", "_").replaceAll("^_|_$", "");
		return s.isEmpty() ? "plan" : s;
	}

	private static Path file(ForgeProfile p) {
		return dir().resolve(slug(p.name) + ".json");
	}

	private static void deleteFile(ForgeProfile p) {
		try {
			Files.deleteIfExists(file(p));
		} catch (IOException e) {
			SkyForge.LOG.warn("forge plan file could not be deleted", e);
		}
	}

	private static void save(ForgeProfile p) {
		try {
			ModPaths.ensure(dir());
			Path f = file(p), tmp = f.resolveSibling(f.getFileName() + ".tmp");
			Files.writeString(tmp, p.toJson(), StandardCharsets.UTF_8);
			Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			SkyForge.LOG.warn("forge plan could not be saved", e);
		}
	}

	private static void saveIndex() {
		try {
			ModPaths.ensure(dir());
			JsonObject o = new JsonObject();
			o.addProperty("version", 1);
			o.addProperty("active", active == null ? "" : active.name);
			JsonArray order = new JsonArray();
			for (ForgeProfile p : PROFILES) order.add(p.name);
			o.add("order", order);
			Files.writeString(dir().resolve("index.json"), o.toString(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			SkyForge.LOG.warn("plan index could not be saved", e);
		}
	}
}
