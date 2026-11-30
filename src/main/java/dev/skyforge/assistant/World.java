package dev.skyforge.assistant;

import dev.skyforge.forge.ForgeCatalog;
import dev.skyforge.forgeplan.ForgePlanResult;
import dev.skyforge.forgeplan.ForgeProfile;
import dev.skyforge.forgeplan.ForgeScheduler;
import dev.skyforge.slots.ForgeSlots;
import dev.skyforge.tasks.TaskEngine;
import dev.skyforge.tasks.TodoList;
import java.util.List;
import java.util.Map;

/**
 * What the assistant sees and may change (no Minecraft in the interface): the item data, the active plan profile and its result, what
 * you have, the forge, the tasks, your own tasks. In the game the stores stand behind it; the tests use one in memory. Changes only go
 * through {@link Changeset}s the player applied.
 */
public interface World {
	ForgeCatalog catalog();

	/** The active plan profile (changed in place, then {@link #changed()}). */
	ForgeProfile profile();

	List<String> profileNames();

	/** Switches to a plan profile by name; false when there is none. */
	boolean switchProfile(String name);

	/** Creates a plan profile and switches to it. */
	void createProfile(String name);

	/** The plan profile changed: save and work the plan out again. */
	void changed();

	/** What you have now, by item id. */
	Map<String, Long> stock();

	/** Where an item lies ("sacks 1,240 · inventory 5"), "" when unknown. */
	String where(String id);

	void setStock(String id, long n);

	ForgePlanResult plan();

	/** The schedule with what you have (null without a plan). */
	ForgeScheduler.Schedule schedule();

	List<TaskEngine.Task> tasks();

	List<TaskEngine.DayItem> day();

	ForgeSlots slots();

	int slotCount();

	TodoList todos();

	void todosChanged();

	long now();
}
