package dev.skyforge.assistant;

import dev.skyforge.forge.ForgeData;
import dev.skyforge.forgeplan.ForgeGoal;
import dev.skyforge.forgeplan.ForgeProfile;
import dev.skyforge.tasks.TodoList;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Changes the assistant proposes; they only happen after "Apply", and each gives back its undo (no Minecraft, tested). One change set
 * is one question's worth: applied together, undone together.
 */
public record Changeset(List<Change> changes) {
	public sealed interface Change permits AddGoal, InsertGoal, RemoveGoal, PauseGoal, SetStock, SetSlots, SetQuickForge, SwitchProfile, CreateProfile, TodoDone, AddTodos, RemoveTodos {
		String describe(Lang l);

		/** Does it and returns what undoes it. */
		Change apply(World w);
	}

	public record AddGoal(String item, long amount) implements Change {
		public String describe(Lang l) {
			return l.t("Add goal: %s", "Ziel hinzufügen: %s", label(item, amount));
		}

		public Change apply(World w) {
			ForgeGoal g = ForgeGoal.of(item, amount);
			w.profile().goals.add(g);
			w.changed();
			return new RemoveGoal(g.id, item);
		}
	}

	public record RemoveGoal(String goalId, String item) implements Change {
		public String describe(Lang l) {
			return l.t("Remove goal: %s", "Ziel löschen: %s", ForgeData.name(item));
		}

		public Change apply(World w) {
			List<ForgeGoal> gs = w.profile().goals;
			for (int i = 0; i < gs.size(); i++) {
				if (!gs.get(i).id.equals(goalId)) continue;
				ForgeGoal g = gs.remove(i);
				w.changed();
				return new InsertGoal(g.item, g.amount, g.paused, i);
			}
			return new AddGoal(item, 1);
		}
	}

	/** Puts a removed goal back where it was (the undo of {@link RemoveGoal}). */
	public record InsertGoal(String item, long amount, boolean paused, int index) implements Change {
		public String describe(Lang l) {
			return l.t("Add goal: %s", "Ziel hinzufügen: %s", label(item, amount));
		}

		public Change apply(World w) {
			ForgeGoal g = ForgeGoal.of(item, amount);
			g.paused = paused;
			List<ForgeGoal> gs = w.profile().goals;
			gs.add(Math.max(0, Math.min(index, gs.size())), g);
			w.changed();
			return new RemoveGoal(g.id, item);
		}
	}

	public record PauseGoal(String goalId, String item, boolean paused) implements Change {
		public String describe(Lang l) {
			return paused ? l.t("Pause goal: %s", "Ziel pausieren: %s", ForgeData.name(item)) : l.t("Resume goal: %s", "Ziel fortsetzen: %s", ForgeData.name(item));
		}

		public Change apply(World w) {
			ForgeGoal g = w.profile().goal(goalId);
			boolean old = g != null && g.paused;
			if (g != null) {
				g.paused = paused;
				w.changed();
			}
			return new PauseGoal(goalId, item, old);
		}
	}

	public record SetStock(String item, long count) implements Change {
		public String describe(Lang l) {
			return l.t("You have %s %s", "Du hast %s %s", String.format(Locale.ROOT, "%,d", count), ForgeData.name(item));
		}

		public Change apply(World w) {
			long old = w.stock().getOrDefault(item, 0L);
			w.setStock(item, count);
			return new SetStock(item, old);
		}
	}

	public record SetSlots(int slots, boolean fromGame) implements Change {
		public String describe(Lang l) {
			return l.t("Forge slots: %d", "Forge-Slots: %d", slots);
		}

		public Change apply(World w) {
			ForgeProfile p = w.profile();
			Change undo = new SetSlots(p.slots, p.fromGame);
			p.slots = ForgeProfile.clampSlots(slots);
			p.fromGame = fromGame;
			w.changed();
			return undo;
		}
	}

	public record SetQuickForge(int percent, boolean fromGame) implements Change {
		public String describe(Lang l) {
			return l.t("Quick Forge: %d %%", "Quick Forge: %d %%", percent);
		}

		public Change apply(World w) {
			ForgeProfile p = w.profile();
			Change undo = new SetQuickForge(p.quickForge, p.fromGame);
			p.quickForge = Math.max(0, Math.min(30, percent));
			p.fromGame = fromGame;
			w.changed();
			return undo;
		}
	}

	public record SwitchProfile(String name) implements Change {
		public String describe(Lang l) {
			return l.t("Switch to the plan \"%s\"", "Zum Plan \"%s\" wechseln", name);
		}

		public Change apply(World w) {
			String old = w.profile().name;
			w.switchProfile(name);
			return new SwitchProfile(old);
		}
	}

	public record CreateProfile(String name) implements Change {
		public String describe(Lang l) {
			return l.t("New plan \"%s\"", "Neuer Plan \"%s\"", name);
		}

		public Change apply(World w) {
			String old = w.profile().name;
			w.createProfile(name);
			return new SwitchProfile(old);
		}
	}

	public record TodoDone(String todoId, String text, boolean done) implements Change {
		public String describe(Lang l) {
			return done ? l.t("Tick off: %s", "Abhaken: %s", text) : l.t("Open again: %s", "Wieder öffnen: %s", text);
		}

		public Change apply(World w) {
			for (TodoList.Todo t : w.todos().all()) {
				if (!t.id.equals(todoId)) continue;
				boolean old = t.done;
				t.done = done;
				w.todosChanged();
				return new TodoDone(todoId, text, old);
			}
			return new TodoDone(todoId, text, !done);
		}
	}

	/** Own tasks from the assistant's suggestions (phase 16): added at the end, undone together. */
	public record AddTodos(List<String> texts) implements Change {
		public String describe(Lang l) {
			return l.t("Add %d task%s: %s", "%d Aufgabe%s anlegen: %s", texts.size(), texts.size() == 1 ? "" : l == Lang.DE ? "n" : "s", String.join("; ", texts));
		}

		public Change apply(World w) {
			List<String> ids = new ArrayList<>();
			for (String t : texts) ids.add(w.todos().add(t).id);
			w.todosChanged();
			return new RemoveTodos(ids, texts);
		}
	}

	public record RemoveTodos(List<String> ids, List<String> texts) implements Change {
		public String describe(Lang l) {
			return l.t("Remove %d task%s", "%d Aufgabe%s entfernen", ids.size(), ids.size() == 1 ? "" : l == Lang.DE ? "n" : "s");
		}

		public Change apply(World w) {
			for (TodoList.Todo t : w.todos().all()) if (ids.contains(t.id)) w.todos().remove(t);
			w.todosChanged();
			return new AddTodos(texts);
		}
	}

	static String label(String item, long amount) {
		return amount > 1 ? String.format(Locale.ROOT, "%,d × %s", amount, ForgeData.name(item)) : ForgeData.name(item);
	}

	public static Changeset of(Change... c) {
		return new Changeset(List.of(c));
	}

	public List<String> describe(Lang l) {
		List<String> out = new ArrayList<>();
		for (Change c : changes) out.add(c.describe(l));
		return out;
	}

	/** Applies all and returns the change set that undoes them (in reverse order). */
	public Changeset apply(World w) {
		List<Change> undo = new ArrayList<>();
		for (Change c : changes) undo.add(0, c.apply(w));
		return new Changeset(undo);
	}
}
