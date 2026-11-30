package dev.skyforge.gui;

import dev.skyforge.ui.Icon;

/** The dashboard's pages. Those with {@code inSidebar} stand in the sidebar; Settings (gear), Item and Gallery (/skyforge ui) not. */
public enum DashboardPage {
	HOME("Home", Icon.HOME, true, "Your next step and how far you are"),
	ITEMS("Items", Icon.BOX, true, "Every forge recipe and what is in it"),
	PLANNER("Planner", Icon.TARGET, true, "Your goals and the whole plan to reach them"),
	FORGE("Forge", Icon.ANVIL, true, "Your forge slots: what runs and when it is ready"),
	MATERIALS("Materials", Icon.LIST, true, "What you have and what the plan still needs"),
	TASKS("Tasks", Icon.CLOCK, true, "Your day: what to do next, worked out from the plan"),
	PROFILE("Profile", Icon.USER, true, "What the mod read about your SkyBlock profile"),
	HUD("HUD", Icon.HUD, true, "The small card in the game: what it shows and where"),
	SETTINGS("Settings", Icon.GEAR, false, "Look, keys and more"),
	/** One forge item (argument: item ID); "Items" is marked in the sidebar then. */
	ITEM("Item", Icon.BOX, false, "One forge item in detail"),
	GALLERY("Gallery", Icon.GRID, false, "Every building block of the interface");

	public final String label;
	public final Icon icon;
	public final boolean inSidebar;
	/** "What is this for": one line under the title. */
	public final String purpose;

	DashboardPage(String label, Icon icon, boolean inSidebar, String purpose) {
		this.label = label;
		this.icon = icon;
		this.inSidebar = inSidebar;
		this.purpose = purpose;
	}

	public static DashboardPage byName(String name) {
		for (DashboardPage p : values()) {
			if (p.name().equals(name)) return p;
		}
		return HOME;
	}
}
