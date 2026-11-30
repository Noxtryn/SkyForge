package dev.skyforge.assistant;

import java.util.List;

/**
 * An answer of the assistant (no Minecraft): blocks - text, item chips, a table, a bar, buttons - and maybe a change that only counts
 * after "Apply". {@code intent} says what was understood (the tests check it).
 */
public record Reply(Nlu.Intent intent, Lang lang, List<Block> blocks, Changeset pending) {
	public sealed interface Block permits Text, Items, Table, Progress, Actions {
	}

	public record Text(String text, boolean muted) implements Block {
	}

	/** Item chips (ids), with their picture, clickable. */
	public record Items(List<String> ids) implements Block {
	}

	public record Table(List<String> header, List<List<String>> rows) implements Block {
	}

	public record Progress(String label, double value) implements Block {
	}

	public record Actions(List<Action> actions) implements Block {
	}

	/** A button: open an item, open a page, ask this, apply or drop the pending change. */
	public record Action(String label, Kind kind, String arg) {
		public enum Kind {
			OPEN_ITEM, OPEN_PAGE, ASK, APPLY, CANCEL
		}
	}

	/** Everything said, as plain text (the tests, the copy button). */
	public String text() {
		StringBuilder b = new StringBuilder();
		for (Block x : blocks) {
			switch (x) {
				case Text t -> b.append(t.text()).append('\n');
				case Table t -> {
					for (List<String> r : t.rows()) b.append(String.join(" | ", r)).append('\n');
				}
				case Progress p -> b.append(p.label()).append('\n');
				case Actions a -> {
					for (Action ac : a.actions()) b.append('[').append(ac.label()).append("] ");
					b.append('\n');
				}
				case Items i -> b.append(String.join(", ", i.ids())).append('\n');
			}
		}
		return b.toString().strip();
	}
}
