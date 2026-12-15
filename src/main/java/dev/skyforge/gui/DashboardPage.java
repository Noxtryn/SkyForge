package dev.skyforge.gui;

import dev.skyforge.ui.Icon;

/**
 * The dashboard's pages, in the order of the tabs ({@link #tabs}): those with a {@code group}, each with its app colour. Settings (gear),
 * the page of one item and the Gallery (/skyforge ui) have no tab.
 */
public enum DashboardPage {
	HOME("Home", Icon.HOME, "Overview", 0x0A84FF, "Your forge at a glance"),
	PLANNER("Planner", Icon.TARGET, "Forge", 0xFF9F0A, "Your goals and the whole plan to reach them"),
	FORGE("Forge", Icon.ANVIL, "Forge", 0xFF6B35, "Your forge slots: what runs and when it is ready"),
	TASKS("Tasks", Icon.CLOCK, "Forge", 0x30D158, "Your day: what to do next, worked out from the plan"),
	ITEMS("Items", Icon.BOX, "Collection", 0x5E5CE6, "Every forge recipe and what is in it"),
	MATERIALS("Materials", Icon.LIST, "Collection", 0x40C8E0, "What you have and what the plan still needs"),
	/** Not built yet: no tab until it is. */
	PROFILE("Profile", Icon.USER, null, 0xBF5AF2, "What the mod read about your SkyBlock profile"),
	HUD("HUD", Icon.HUD, "More", 0x8E8E93, "The small card in the game: what it shows and where"),
	SETTINGS("Settings", Icon.GEAR, null, 0x8E8E93, "Look, keys and more"),
	/** One forge item (argument: item ID); "Items" is the marked tab then. */
	ITEM("Item", Icon.BOX, null, 0x5E5CE6, "One forge item in detail"),
	GALLERY("Gallery", Icon.GRID, null, 0x8E8E93, "Every building block of the interface");

	public final String label;
	public final Icon icon;
	/** What kind of page it is; null = no tab. */
	public final String group;
	/** The app colour (RGB) behind the white symbol. */
	public final int tint;
	/** "What is this for": one line under the title. */
	public final String purpose;

	DashboardPage(String label, Icon icon, String group, int tint, String purpose) {
		this.label = label;
		this.icon = icon;
		this.group = group;
		this.tint = tint;
		this.purpose = purpose;
	}

	private static final java.util.List<DashboardPage> TABS = java.util.Arrays.stream(values()).filter(p -> p.group != null).toList();

	/** The pages with a tab, in order (Ctrl+1 … 9). */
	public static java.util.List<DashboardPage> tabs() {
		return TABS;
	}

	/**
	 * Pages for the search: nothing typed = every tab and Settings; else those whose name has a word that starts so.
	 *
	 * @param purpose look in "what is it for" instead of the name
	 */
	static java.util.List<DashboardPage> find(String query, boolean purpose) {
		String q = query == null ? "" : query.strip().toLowerCase(java.util.Locale.ROOT);
		java.util.List<DashboardPage> out = new java.util.ArrayList<>();
		for (DashboardPage p : values()) {
			if (p.group == null && p != SETTINGS) continue;
			String text = " " + (purpose ? p.purpose : p.label).toLowerCase(java.util.Locale.ROOT);
			if (q.isEmpty() || text.contains(" " + q)) out.add(p);
		}
		return out;
	}

	public static DashboardPage byName(String name) {
		for (DashboardPage p : values()) {
			if (p.name().equals(name)) return p;
		}
		return HOME;
	}
}
