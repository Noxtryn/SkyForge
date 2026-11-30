package dev.skyforge.forgeplan;

import dev.skyforge.forge.ForgeData;
import java.util.Map;

/**
 * What a done step does to what you have (like {@code Actions} in SkyAttribute) - the "Done" buttons of the plan, the assistant's
 * changes, later the readers of the game: a forge run started takes its ingredients, picking it up adds the item; a craft takes the
 * ingredients and adds what it makes. Never below zero; no Minecraft.
 */
public final class ForgeActions {
	private ForgeActions() {
	}

	/** Whether {@code times} runs of the recipe of {@code item} can be made from {@code have}. */
	public static boolean canMake(Map<String, Long> have, String item, long times) {
		ForgeData.Recipe r = ForgeData.recipe(item);
		if (r == null || r.npc() || times <= 0) return false;
		for (ForgeData.Ing in : r.inputs()) {
			if (ForgeData.COINS.equals(in.id())) continue;
			if (have.getOrDefault(in.id(), 0L) < in.amount() * times) return false;
		}
		return true;
	}

	/** {@code times} runs went into the forge: their ingredients leave what you have. False (nothing changed) when they are not all there. */
	public static boolean forgeStarted(Map<String, Long> have, String item, long times) {
		if (!canMake(have, item, times)) return false;
		take(have, ForgeData.recipe(item), times);
		return true;
	}

	/** {@code n} of an item were picked up from the forge (or found): they join what you have. */
	public static void collected(Map<String, Long> have, String item, long n) {
		if (n > 0) have.merge(item, n, Long::sum);
	}

	/** {@code times} crafts: the ingredients go, what one craft makes times {@code times} comes. False when the ingredients are not all there. */
	public static boolean crafted(Map<String, Long> have, String item, long times) {
		if (!canMake(have, item, times)) return false;
		ForgeData.Recipe r = ForgeData.recipe(item);
		take(have, r, times);
		collected(have, item, (long) r.count() * times);
		return true;
	}

	private static void take(Map<String, Long> have, ForgeData.Recipe r, long times) {
		for (ForgeData.Ing in : r.inputs()) {
			if (ForgeData.COINS.equals(in.id())) continue;
			long left = have.getOrDefault(in.id(), 0L) - in.amount() * times;
			if (left > 0) have.put(in.id(), left);
			else have.remove(in.id());
		}
	}
}
