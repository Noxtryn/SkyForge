package dev.skyforge.config;

import com.google.gson.JsonParser;
import dev.skyforge.SkyForge;
import dev.skyforge.tasks.TodoList;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;

/** Your own tasks ({@code config/skyforge/todos.json}, the same for every profile); daily ones open again on a new day. */
public final class TodoStore {
	private static TodoList list;
	private static int revision;

	private TodoStore() {
	}

	private static Path file() {
		return ModPaths.root().resolve("todos.json");
	}

	public static TodoList get() {
		if (list == null) {
			list = new TodoList();
			try {
				if (Files.isRegularFile(file())) list = TodoList.fromJson(JsonParser.parseString(Files.readString(file(), StandardCharsets.UTF_8)).getAsJsonObject());
			} catch (Exception e) {
				SkyForge.LOG.warn("own tasks unreadable, starting empty", e);
			}
		}
		if (list.resetDaily(LocalDate.now())) changed();
		return list;
	}

	public static int revision() {
		get();
		return revision;
	}

	/** After a change: count it and save. */
	public static void changed() {
		revision++;
		try {
			ModPaths.ensure(file().getParent());
			Path tmp = file().resolveSibling("todos.json.tmp");
			Files.writeString(tmp, list.toJson().toString(), StandardCharsets.UTF_8);
			Files.move(tmp, file(), StandardCopyOption.REPLACE_EXISTING);
		} catch (Exception e) {
			SkyForge.LOG.warn("own tasks could not be saved", e);
		}
	}
}
