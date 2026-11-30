package dev.skyforge.config;

import com.google.gson.JsonParser;
import dev.skyforge.SkyForge;
import dev.skyforge.slots.ForgeSlots;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.function.Consumer;

/**
 * The forge of the active SkyBlock profile ({@code config/skyforge/forge/<profile>.json}): slots, their end as a clock time, the slot
 * count and Quick Forge. Follows the profile of {@link ForgeStockStore}. Saved right away on a change (it changes rarely).
 */
public final class ForgeSlotsStore {
	private static ForgeSlots slots;
	private static String loadedFor;
	private static int revision, seenSlotsRevision;

	private ForgeSlotsStore() {
	}

	private static Path file(String profile) {
		String s = profile == null ? "" : profile.replaceAll("[^A-Za-z0-9_-]", "");
		return ModPaths.root().resolve("forge").resolve((s.isEmpty() ? "default" : s) + ".json");
	}

	/** The forge of the active profile. */
	public static ForgeSlots get() {
		String p = ForgeStockStore.profile();
		if (slots == null || !p.equals(loadedFor)) {
			loadedFor = p;
			slots = new ForgeSlots();
			try {
				Path f = file(p);
				if (Files.isRegularFile(f)) slots = ForgeSlots.fromJson(JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject());
			} catch (Exception e) {
				SkyForge.LOG.warn("forge slots unreadable, starting empty", e);
			}
			seenSlotsRevision = slots.revision();
			revision++;
		}
		return slots;
	}

	/** A reading: {@code change} works on the slots; saved when something changed. */
	public static void edit(Consumer<ForgeSlots> change) {
		ForgeSlots s = get();
		change.accept(s);
		if (s.revision() != seenSlotsRevision) {
			seenSlotsRevision = s.revision();
			revision++;
			save();
		}
	}

	/** Counts every change and profile switch. */
	public static int revision() {
		get();
		return revision;
	}

	private static void save() {
		try {
			Path f = file(loadedFor);
			ModPaths.ensure(f.getParent());
			Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
			Files.writeString(tmp, slots.toJson().toString(), StandardCharsets.UTF_8);
			Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
		} catch (Exception e) {
			SkyForge.LOG.warn("forge slots could not be saved", e);
		}
	}
}
