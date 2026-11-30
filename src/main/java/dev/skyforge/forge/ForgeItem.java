package dev.skyforge.forge;

/**
 * One item of the forge world: its ID and name, its rarity (from the item list, "" when unknown), its group, its recipe (null for a raw
 * material) and how deep its tree goes (0 for a raw material, 1 for a recipe of raw materials ...).
 */
public record ForgeItem(String id, String name, String tier, Group group, ForgeData.Recipe recipe, int depth) {
	public boolean raw() {
		return recipe == null;
	}

	/** Made in the forge (not at the crafting table). */
	public boolean forged() {
		return recipe != null && recipe.forge();
	}

	/** Forge seconds of one run, 0 for a crafting recipe or a raw material. */
	public long seconds() {
		return forged() ? recipe.seconds() : 0;
	}
}
