package dev.skyforge.gui;

import dev.skyforge.SkyForge;
import dev.skyforge.assistant.Reply;
import dev.skyforge.chat.ChatLog;
import dev.skyforge.chat.ChatStore;
import dev.skyforge.config.ModPaths;

import java.util.ArrayList;
import java.util.List;

/**
 * Saves the SkyForge AI chat in the shared format ({@code config/skyforge/chats/<id>.json}, {@link ChatLog}) so it survives a restart
 * and SkyGlass AI can read it. One file per chat; "New chat" starts the next file. Saving is a small whole-file write per message.
 */
final class ChatHistory {
	static final String MOD = "skyforge";
	/** The last chat comes back after a restart if it changed within this time. */
	static final long RESTORE_MS = 24L * 60 * 60 * 1000;
	private static ChatLog current;

	private ChatHistory() {
	}

	static ChatStore store() {
		return new ChatStore(ModPaths.root().resolve("chats"));
	}

	static void user(String text) {
		long now = System.currentTimeMillis();
		if (current == null) current = ChatLog.start(MOD, now);
		current.user(text, now);
		save();
	}

	static void answer(Reply r, String via) {
		if (current == null || r == null) return;
		List<String> items = new ArrayList<>();
		StringBuilder text = new StringBuilder();
		for (Reply.Block b : r.blocks()) {
			switch (b) {
				case Reply.Items i -> items.addAll(i.ids());
				case Reply.Text t -> text.append(t.text()).append('\n');
				case Reply.Table t -> {
					for (List<String> row : t.rows()) text.append(String.join(" | ", row)).append('\n');
				}
				case Reply.Progress p -> text.append(p.label()).append('\n');
				case Reply.Actions a -> {
					// buttons are not saved (they only work in the moment)
				}
			}
		}
		current.assistant(text.toString().strip(), System.currentTimeMillis(), via, items);
		save();
	}

	/** The saved chats, newest first (at most {@code max}), for the chat list (redesign R4). */
	static List<ChatLog> recent(int max) {
		try {
			List<ChatLog> all = store().list();
			return all.size() > max ? new ArrayList<>(all.subList(0, max)) : all;
		} catch (RuntimeException e) {
			return new ArrayList<>();
		}
	}

	/** Opens a saved chat: new messages go on in it. */
	static void open(ChatLog chat) {
		current = chat;
	}

	/** "New chat": the next message starts a new file (the old one stays). */
	static void newChat() {
		current = null;
	}

	/** The newest chat if it is recent (once, at the first open after the start), else null. */
	static ChatLog restore() {
		try {
			ChatLog last = store().latest();
			if (last == null || System.currentTimeMillis() - last.updated() > RESTORE_MS) return null;
			current = last;
			return last;
		} catch (RuntimeException e) {
			SkyForge.LOG.warn("SkyForge: chats unreadable", e);
			return null;
		}
	}

	private static void save() {
		try {
			store().save(current);
		} catch (Exception e) {
			SkyForge.LOG.warn("SkyForge: chat could not be saved", e);
		}
	}
}
