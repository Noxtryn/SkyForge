package dev.skyforge.assistant;

import dev.skyforge.forge.ForgeCatalog;
import dev.skyforge.forge.ForgeData;
import dev.skyforge.forge.ForgeItem;
import dev.skyforge.forge.ForgePlan;
import dev.skyforge.forgeplan.ForgeGoal;
import dev.skyforge.forgeplan.ForgePlanResult;
import dev.skyforge.forgeplan.ForgeProfile;
import dev.skyforge.forgeplan.ForgeScheduler;
import dev.skyforge.slots.ForgeSlots;
import dev.skyforge.tasks.TaskEngine;
import dev.skyforge.tasks.TodoList;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The assistant without a model (no Minecraft, tested): understands German and English ({@link Nlu}), answers from the tools over
 * the plan, what you have, the forge, the tasks and the day, and proposes changes that only happen after "Apply" - every applied change
 * can be undone. Never says anything it did not work out.
 */
public final class LocalAssistant {
	private Changeset pending;
	private final List<Changeset> undo = new ArrayList<>();
	private Lang lang = Lang.EN;
	private final ZoneId zone;

	public LocalAssistant() {
		this(ZoneId.systemDefault());
	}

	public LocalAssistant(ZoneId zone) {
		this.zone = zone;
	}

	public Changeset pending() {
		return pending;
	}

	/** Several answers as one ("add X and plan my day", the model's calls): their blocks, and their changes as one Apply. */
	Reply combine(List<Reply> parts, Lang l) {
		List<Reply.Block> b = new ArrayList<>();
		List<Changeset.Change> changes = new ArrayList<>();
		Nlu.Intent first = parts.isEmpty() ? Nlu.Intent.UNKNOWN : parts.get(0).intent();
		for (Reply r : parts) {
			if (r.pending() != null) {
				changes.addAll(r.pending().changes());
				continue;
			}
			for (Reply.Block x : r.blocks()) if (!(x instanceof Reply.Actions)) b.add(x);
		}
		if (changes.isEmpty()) return new Reply(first, l, List.copyOf(b), null);
		Reply p = propose(first, l, new Changeset(changes));
		b.addAll(p.blocks());
		return new Reply(first, l, List.copyOf(b), p.pending());
	}

	/** A template from {@link Playbook} as one proposal. */
	Reply playbook(dev.skyforge.forgeplan.ForgeTemplates.Template tp, Lang l) {
		Reply p = propose(Nlu.Intent.ADD_GOAL, l, Playbook.changes(tp));
		List<Reply.Block> b = new ArrayList<>();
		b.add(text(l.t("\"%s\": %s. After Apply, ask \"what should I forge now\" - the longest chain goes in first.",
				"\"%s\": %s. Nach dem Übernehmen frag \"was soll ich jetzt forgen\" - die längste Kette kommt zuerst in die Forge.", tp.name(), tp.about())));
		b.addAll(p.blocks());
		return new Reply(Nlu.Intent.ADD_GOAL, l, List.copyOf(b), p.pending());
	}

	public Lang lang() {
		return lang;
	}

	public Reply respond(String text, World w) {
		Nlu.Parse p = Nlu.parse(w.catalog(), text == null ? "" : text, lang);
		return run(p, w);
	}

	/** What the rules understood (or the model asked for, {@link ModelAssistant}), answered. */
	public Reply run(Nlu.Parse p, World w) {
		ForgeCatalog c = w.catalog();
		lang = p.lang();
		Lang l = lang;
		return switch (p.intent()) {
			case APPLY -> apply(w, l);
			case CANCEL -> {
				boolean had = pending != null;
				pending = null;
				yield reply(p.intent(), l, text(had ? l.t("Okay, nothing changed.", "Okay, nichts geändert.") : l.t("There is nothing to cancel.", "Es gibt nichts abzubrechen.")));
			}
			case UNDO -> undo(w, l);
			case HELP -> help(l);
			case SET_SLOTS -> propose(p.intent(), l, Changeset.of(new Changeset.SetSlots((int) Math.max(1, Math.min(7, p.number())), false)));
			case SET_QUICK_FORGE -> propose(p.intent(), l, Changeset.of(new Changeset.SetQuickForge((int) Math.max(0, Math.min(30, p.number())), false)));
			case SET_STOCK -> propose(p.intent(), l, Changeset.of(new Changeset.SetStock(p.itemId(), p.number())));
			case STOCK -> stock(w, p, l);
			case ADD_GOAL -> addGoal(w, p, l);
			case REMOVE_GOAL, PAUSE_GOAL, RESUME_GOAL -> goalChange(w, p, l);
			case PROFILE_NEW -> p.rest().isEmpty() ? reply(p.intent(), l, text(l.t("What should the new plan be called? Say \"new plan Divan\".",
					"Wie soll der neue Plan heißen? Sag \"neuer Plan Divan\"."))) : propose(p.intent(), l, Changeset.of(new Changeset.CreateProfile(p.rest())));
			case PROFILE_SWITCH -> switchProfile(w, p, l);
			case TASK_DONE -> taskDone(w, p, l);
			case ADD_TASKS -> addTasks(w, l);
			case DAY -> day(w, l);
			case FORGE_NOW -> forgeNow(w, l);
			case SLOTS -> slots(w, l);
			case MISSING -> missing(w, l);
			case FORGE_TIME -> forgeTime(w, p, l);
			case PLAN_STATUS -> status(w, l);
			case TASKS -> tasks(w, l);
			case USED_IN -> usedIn(c, p, l);
			case RECIPE -> recipe(w, p, l);
			case ITEM_INFO -> info(w, p, l);
			case UNKNOWN -> reply(p.intent(), l, text(l.t("I did not get that. Try \"what should I forge now\", \"what is missing\", \"plan my day\" or an item name.",
					"Das habe ich nicht verstanden. Versuch \"was soll ich jetzt forgen\", \"was fehlt\", \"plane meinen Tag\" oder einen Item-Namen.")),
					asks(l));
		};
	}

	// ------------------------------------------------------------------ building answers

	private static Reply.Text text(String s) {
		return new Reply.Text(s, false);
	}

	private static Reply.Text muted(String s) {
		return new Reply.Text(s, true);
	}

	private Reply reply(Nlu.Intent i, Lang l, Reply.Block... blocks) {
		return new Reply(i, l, List.of(blocks), null);
	}

	private Reply reply(Nlu.Intent i, Lang l, List<Reply.Block> blocks) {
		return new Reply(i, l, List.copyOf(blocks), null);
	}

	private static Reply.Actions asks(Lang l) {
		return new Reply.Actions(List.of(new Reply.Action(l.t("What now?", "Was jetzt?"), Reply.Action.Kind.ASK, l.t("what should I forge now", "was soll ich jetzt forgen")),
				new Reply.Action(l.t("What is missing?", "Was fehlt?"), Reply.Action.Kind.ASK, l.t("what is missing", "was fehlt")),
				new Reply.Action(l.t("Plan my day", "Plane meinen Tag"), Reply.Action.Kind.ASK, l.t("plan my day", "plane meinen Tag"))));
	}

	/**
	 * A free answer of the online model (30.11.2026: a question that is no command for SkyForge): its paragraphs, the hosts of its
	 * sources, and its "TODOS:" lines as tasks to Apply (like "Add as my tasks"). Pure, so the tests check it.
	 */
	public Reply freeAnswer(String answer, String hosts, Lang l) {
		List<String> todos = new ArrayList<>();
		StringBuilder words = new StringBuilder();
		boolean inTodos = false;
		for (String line : (answer == null ? "" : answer).split("\n")) {
			String s = line.strip();
			if (s.replace("*", "").equalsIgnoreCase("TODOS:")) {
				inTodos = true;
				continue;
			}
			if (inTodos) {
				String t = s.replaceFirst("^(?:[-*•]|\\d{1,2}[.)])\\s+", "").replaceAll("\\s*\\((?:daily|täglich)\\)\\s*$", "").strip();
				if (!t.isEmpty() && !t.equals(s) || s.startsWith("-")) {
					if (!t.isEmpty() && todos.size() < 8) todos.add(t.length() > 80 ? t.substring(0, 79) + "…" : t);
				}
				continue;
			}
			words.append(line).append('\n');
		}
		List<Reply.Block> b = new ArrayList<>();
		for (String para : words.toString().strip().split("\n\\s*\n")) if (!para.isBlank()) b.add(text(para.strip()));
		if (b.isEmpty()) b.add(text("…"));
		if (hosts != null && !hosts.isBlank()) b.add(new Reply.Text(l.t("Sources: ", "Quellen: ") + hosts, true));
		if (todos.isEmpty()) return new Reply(Nlu.Intent.UNKNOWN, l, List.copyOf(b), null);
		Reply p = propose(Nlu.Intent.ADD_TASKS, l, Changeset.of(new Changeset.AddTodos(todos)));
		b.addAll(p.blocks());
		return new Reply(Nlu.Intent.UNKNOWN, l, List.copyOf(b), p.pending());
	}

	private Reply propose(Nlu.Intent i, Lang l, Changeset cs) {
		pending = cs;
		List<Reply.Block> b = new ArrayList<>();
		b.add(text(l.t("Shall I do this?", "Soll ich das machen?")));
		for (String d : cs.describe(l)) b.add(text("• " + d));
		b.add(new Reply.Actions(List.of(new Reply.Action(l.t("Apply", "Übernehmen"), Reply.Action.Kind.APPLY, ""),
				new Reply.Action(l.t("Cancel", "Abbrechen"), Reply.Action.Kind.CANCEL, ""))));
		return new Reply(i, l, List.copyOf(b), cs);
	}

	private Reply apply(World w, Lang l) {
		if (pending == null) return reply(Nlu.Intent.APPLY, l, text(l.t("There is nothing to apply.", "Es gibt nichts zu übernehmen.")));
		Changeset cs = pending;
		pending = null;
		undo.add(cs.apply(w));
		while (undo.size() > 20) undo.remove(0);
		List<Reply.Block> b = new ArrayList<>();
		b.add(text(l.t("Done: %s.", "Erledigt: %s.", String.join(", ", cs.describe(l)))));
		ForgePlanResult r = w.plan();
		if (r != null && !r.empty() && r.estimateSeconds >= 0 && !r.complete)
			b.add(muted(l.t("The plan now: %d %% done, about %s of forging.", "Der Plan jetzt: %d %% fertig, etwa %s Forge-Zeit.", pct(r.totalProgress),
					duration(r.estimateSeconds))));
		b.add(new Reply.Actions(List.of(new Reply.Action(l.t("Undo", "Rückgängig"), Reply.Action.Kind.ASK, l.t("undo", "rückgängig")))));
		return reply(Nlu.Intent.APPLY, l, b);
	}

	private Reply undo(World w, Lang l) {
		if (undo.isEmpty()) return reply(Nlu.Intent.UNDO, l, text(l.t("There is nothing to undo.", "Es gibt nichts rückgängig zu machen.")));
		Changeset cs = undo.remove(undo.size() - 1);
		cs.apply(w);
		return reply(Nlu.Intent.UNDO, l, text(l.t("Undone: %s.", "Rückgängig gemacht: %s.", String.join(", ", cs.describe(l)))));
	}

	private Reply help(Lang l) {
		return reply(Nlu.Intent.HELP, l, text(l.t("Hi! I know your forge plan, your stock and your slots. Ask me what to forge now, what is missing, how long it takes, "
				+ "what an item needs - or tell me \"I have 3000 mithril\", \"add Divan's Drill\", \"I have 4 slots\".",
				"Hi! Ich kenne deinen Forge-Plan, deinen Bestand und deine Slots. Frag mich, was du jetzt forgen sollst, was fehlt, wie lange es dauert, "
						+ "was ein Item braucht - oder sag \"ich habe 3000 Mithril\", \"füge Divan's Drill hinzu\", \"ich habe 4 Slots\".")), asks(l));
	}

	private Reply stock(World w, Nlu.Parse p, Lang l) {
		ForgeItem it = p.item().item();
		long n = w.stock().getOrDefault(it.id(), 0L);
		String where = w.where(it.id());
		List<Reply.Block> b = new ArrayList<>();
		b.add(text(l.t("You have %s %s.", "Du hast %s %s.", amount(n), it.name())));
		if (!where.isEmpty()) b.add(muted(where));
		ForgePlanResult r = w.plan();
		if (r != null && r.plan != null) {
			for (ForgePlan.Line line : r.plan.raws) {
				if (line.id.equals(it.id()) && line.missing() > 0) b.add(muted(l.t("Your plan still needs %s more.", "Dein Plan braucht noch %s mehr.", amount(line.missing()))));
			}
		}
		return reply(p.intent(), l, b);
	}

	private Reply addGoal(World w, Nlu.Parse p, Lang l) {
		ForgeItem it = p.item().item();
		if (it.raw()) return reply(p.intent(), l, text(l.t("%s is a raw material - there is nothing to make. Pick a part or a tool.",
				"%s ist ein Rohstoff - da gibt es nichts herzustellen. Nimm ein Teil oder ein Werkzeug.", it.name())));
		long n = p.number() > 0 ? Math.min(p.number(), 10_000) : 1;
		return propose(p.intent(), l, Changeset.of(new Changeset.AddGoal(it.id(), n)));
	}

	private Reply goalChange(World w, Nlu.Parse p, Lang l) {
		ForgeItem it = p.item().item();
		ForgeGoal g = null;
		for (ForgeGoal x : w.profile().goals) if (x.item.equals(it.id())) g = x;
		if (g == null) return reply(p.intent(), l, text(l.t("%s is not one of your goals.", "%s ist keins deiner Ziele.", it.name())));
		Changeset.Change ch = switch (p.intent()) {
			case REMOVE_GOAL -> new Changeset.RemoveGoal(g.id, g.item);
			case PAUSE_GOAL -> new Changeset.PauseGoal(g.id, g.item, true);
			default -> new Changeset.PauseGoal(g.id, g.item, false);
		};
		return propose(p.intent(), l, Changeset.of(ch));
	}

	private Reply switchProfile(World w, Nlu.Parse p, Lang l) {
		String want = p.rest().toLowerCase(Locale.ROOT);
		for (String n : w.profileNames()) {
			if (!want.isEmpty() && (n.toLowerCase(Locale.ROOT).equals(want) || n.toLowerCase(Locale.ROOT).contains(want)))
				return propose(p.intent(), l, Changeset.of(new Changeset.SwitchProfile(n)));
		}
		return reply(p.intent(), l, text(l.t("Your plans: %s. Which one?", "Deine Pläne: %s. Welcher?", String.join(", ", w.profileNames()))));
	}

	private Reply taskDone(World w, Nlu.Parse p, Lang l) {
		String want = p.rest().toLowerCase(Locale.ROOT);
		TodoList.Todo best = null;
		for (TodoList.Todo t : w.todos().all()) {
			String tt = t.text.toLowerCase(Locale.ROOT);
			if (!want.isEmpty() && !t.done && (tt.contains(want) || want.contains(tt))) best = t;
		}
		if (best == null) return reply(p.intent(), l, text(l.t("I found no open task like that in your own tasks.", "Ich finde keine offene eigene Aufgabe dazu.")));
		return propose(p.intent(), l, Changeset.of(new Changeset.TodoDone(best.id, best.text, true)));
	}

	private boolean noPlan(World w) {
		ForgePlanResult r = w.plan();
		return r == null || r.empty() || r.plan == null;
	}

	private Reply needPlan(Nlu.Intent i, Lang l) {
		return reply(i, l, text(l.t("You have no goal yet. Tell me one, like \"add Divan's Drill\" or \"I want 5 Mithril Plates\".",
				"Du hast noch kein Ziel. Sag mir eins, z. B. \"füge Divan's Drill hinzu\" oder \"ich will 5 Mithril Plates\".")));
	}

	private Reply day(World w, Lang l) {
		List<TaskEngine.DayItem> d = w.day();
		List<Reply.Block> b = new ArrayList<>();
		if (d.isEmpty()) {
			if (noPlan(w)) return needPlan(Nlu.Intent.DAY, l);
			b.add(text(l.t("Nothing in the forge happens in the next 24 hours by itself. Start with this:", "In den nächsten 24 Stunden passiert in der Forge nichts von selbst. Fang damit an:")));
		} else {
			b.add(text(l.t("Your next 24 hours:", "Deine nächsten 24 Stunden:")));
			List<List<String>> rows = new ArrayList<>();
			for (TaskEngine.DayItem x : d) rows.add(List.of(when(x.at(), l, w.now()), x.text()));
			b.add(new Reply.Table(List.of(l.t("When", "Wann"), l.t("What", "Was")), rows));
		}
		addTasks(b, w, l, 3);
		b.add(new Reply.Actions(List.of(addTasksButton(l))));
		return reply(Nlu.Intent.DAY, l, b);
	}

	private void addTasks(List<Reply.Block> b, World w, Lang l, int max) {
		int n = 0;
		for (TaskEngine.Task t : w.tasks()) {
			if (t.kind() == TaskEngine.Kind.WAIT) continue;
			if (n++ >= max) break;
			b.add(text(n + ". " + t.title()));
			if (!t.detail().isEmpty()) b.add(muted("   " + t.detail()));
		}
	}

	/** The next three things to do (not the waiting ones) as own tasks - a proposal, Apply makes them. */
	private Reply addTasks(World w, Lang l) {
		List<String> texts = new ArrayList<>();
		for (TaskEngine.Task t : w.tasks()) {
			if (t.kind() == TaskEngine.Kind.WAIT || t.kind() == TaskEngine.Kind.DONE) continue;
			if (texts.size() >= 3) break;
			boolean have = false;
			for (TodoList.Todo td : w.todos().all()) if (!td.done && td.text.equalsIgnoreCase(t.title())) have = true;
			if (!have) texts.add(t.title());
		}
		if (texts.isEmpty()) return reply(Nlu.Intent.ADD_TASKS, l, text(l.t("Nothing new to put on your list.", "Nichts Neues für deine Liste.")));
		return propose(Nlu.Intent.ADD_TASKS, l, Changeset.of(new Changeset.AddTodos(texts)));
	}

	private static Reply.Action addTasksButton(Lang l) {
		return new Reply.Action(l.t("Add as my tasks", "Als meine Aufgaben"), Reply.Action.Kind.ASK, l.t("add these as tasks", "als Aufgaben anlegen"));
	}

	private Reply forgeNow(World w, Lang l) {
		if (noPlan(w)) return needPlan(Nlu.Intent.FORGE_NOW, l);
		List<Reply.Block> b = new ArrayList<>();
		long now = w.now();
		for (ForgeSlots.Slot s : w.slots().slots())
			if (s.ready(now) && !s.empty()) b.add(text(l.t("Slot %d is ready: collect %s first.", "Slot %d ist fertig: hol zuerst %s ab.", s.number(), s.item().isEmpty() ? "it" : s.item())));
		ForgeScheduler.Schedule sch = w.schedule();
		List<String> ids = new ArrayList<>();
		if (sch != null) {
			for (ForgeScheduler.Run r : sch.startNow()) {
				b.add(text(l.t("Slot %d: start %s (%s).", "Slot %d: starte %s (%s).", r.slot(), ForgeData.name(r.item()), duration((r.end() - r.start()) / 1000))));
				ids.add(r.item());
			}
		}
		if (ids.isEmpty()) {
			if (sch != null && sch.freeNow() == 0) b.add(text(l.t("Every slot is busy.", "Alle Slots sind belegt.")));
			else if (sch != null && !sch.missing().isEmpty())
				b.add(text(l.t("Nothing can start yet - missing: %s.", "Noch kann nichts starten - es fehlt: %s.", missingText(sch.missing()))));
			else b.add(text(l.t("Nothing to forge right now.", "Gerade gibt es nichts zu forgen.")));
		} else {
			b.add(new Reply.Items(ids));
			if (sch.doneAt() > 0) b.add(muted(l.t("Then everything is done %s.", "Dann ist alles fertig: %s.", when(sch.doneAt(), l, now))));
		}
		return reply(Nlu.Intent.FORGE_NOW, l, b);
	}

	private Reply slots(World w, Lang l) {
		ForgeSlots fs = w.slots();
		long now = w.now();
		if (fs.slots().isEmpty()) return reply(Nlu.Intent.SLOTS, l, text(l.t("I have not seen your forge yet - open it once (or show the Forges widget in the tab list).",
				"Deine Forge habe ich noch nicht gesehen - öffne sie einmal (oder zeig das Forges-Widget in der Tab-Liste).")));
		List<List<String>> rows = new ArrayList<>();
		for (ForgeSlots.Slot s : fs.slots()) {
			String st = s.empty() ? l.t("free", "frei") : s.ready(now) ? l.t("ready", "fertig") : s.secondsLeft(now) >= 0 ? duration(s.secondsLeft(now)) : l.t("running", "läuft");
			rows.add(List.of(String.valueOf(s.number()), s.empty() ? "-" : s.item(), st));
		}
		return reply(Nlu.Intent.SLOTS, l, text(l.t("Your forge (%d slots):", "Deine Forge (%d Slots):", w.slotCount())),
				new Reply.Table(List.of("#", l.t("Part", "Teil"), l.t("Status", "Stand")), rows));
	}

	private Reply missing(World w, Lang l) {
		if (noPlan(w)) return needPlan(Nlu.Intent.MISSING, l);
		ForgePlanResult r = w.plan();
		if (r.complete) return reply(Nlu.Intent.MISSING, l, text(l.t("Nothing is missing - every goal is done.", "Nichts fehlt - jedes Ziel ist fertig.")));
		List<List<String>> rows = new ArrayList<>();
		List<String> ids = new ArrayList<>();
		for (ForgePlan.Line line : r.plan.collectNext) {
			if (rows.size() >= 8) break;
			rows.add(List.of(ForgeData.name(line.id), amount(line.missing()), amount(line.have) + " / " + amount(line.fullNeed())));
			if (!ForgeData.COINS.equals(line.id)) ids.add(line.id);
		}
		if (rows.isEmpty()) return reply(Nlu.Intent.MISSING, l, text(l.t("No raw material is missing - the rest is forging and crafting.",
				"Es fehlt kein Rohstoff mehr - der Rest ist Forgen und Craften.")));
		return reply(Nlu.Intent.MISSING, l, text(l.t("Still to collect (what the longest forging waits on first):", "Noch zu sammeln (worauf die längste Forge wartet, zuerst):")),
				new Reply.Table(List.of(l.t("Material", "Rohstoff"), l.t("Missing", "Fehlt"), l.t("Have / need", "Habe / brauche")), rows), new Reply.Items(ids));
	}

	private Reply forgeTime(World w, Nlu.Parse p, Lang l) {
		ForgeItem it = p.item().item();
		ForgeData.Recipe r = ForgeData.recipe(it.id());
		if (r == null || !r.forge()) return reply(p.intent(), l, text(it.raw() ? l.t("%s is a raw material - it is mined, not forged.", "%s ist ein Rohstoff - der wird abgebaut, nicht geforgt.", it.name())
				: l.t("%s is crafted, not forged - it takes no time.", "%s wird gecraftet, nicht geforgt - das dauert nichts.", it.name())));
		int qf = w.profile().quickForge;
		long s = Math.round(r.seconds() * (100 - qf) / 100.0);
		List<Reply.Block> b = new ArrayList<>();
		b.add(text(l.t("%s takes %s in the forge", "%s braucht %s in der Forge", it.name(), duration(s)) + (qf > 0 ? l.t(" (with your Quick Forge %d %%).", " (mit deinem Quick Forge %d %%).", qf) : ".")));
		ForgePlan whole = ForgePlan.of(it.id(), 1, w.stock(), w.profile().keptWhole, w.profile().slots, qf);
		if (whole.estimateSeconds > s) b.add(muted(l.t("The whole tree, from what you have, with %d slots: about %s.", "Der ganze Baum, ab deinem Bestand, mit %d Slots: etwa %s.",
				w.profile().slots, duration(whole.estimateSeconds))));
		return reply(p.intent(), l, b);
	}

	private Reply status(World w, Lang l) {
		if (noPlan(w)) return needPlan(Nlu.Intent.PLAN_STATUS, l);
		ForgePlanResult r = w.plan();
		ForgeProfile p = w.profile();
		List<Reply.Block> b = new ArrayList<>();
		List<String> goals = new ArrayList<>();
		for (ForgeGoal g : p.activeGoals()) goals.add(g.label(w.catalog()));
		b.add(text(l.t("Plan \"%s\": %s.", "Plan \"%s\": %s.", p.name, String.join(", ", goals))));
		b.add(new Reply.Progress(l.t("%d %% of the materials", "%d %% der Rohstoffe", pct(r.totalProgress)), r.totalProgress));
		if (r.complete) b.add(text(l.t("Everything is made!", "Alles ist fertig!")));
		else {
			ForgeScheduler.Schedule sch = w.schedule();
			if (sch != null && sch.doneAt() > 0) b.add(text(l.t("With what you have, everything is done %s.", "Mit deinem Bestand ist alles fertig: %s.", when(sch.doneAt(), l, w.now()))));
			else if (r.estimateSeconds >= 0) b.add(text(l.t("About %s of forging with %d slots, once every material is there.",
					"Etwa %s Forge-Zeit mit %d Slots, sobald alle Rohstoffe da sind.", duration(r.estimateSeconds), p.slots)));
			if (sch != null && !sch.missing().isEmpty()) b.add(muted(l.t("Still missing: %s.", "Es fehlt noch: %s.", missingText(sch.missing()))));
		}
		return reply(Nlu.Intent.PLAN_STATUS, l, b);
	}

	private Reply tasks(World w, Lang l) {
		if (noPlan(w) && w.tasks().isEmpty()) return needPlan(Nlu.Intent.TASKS, l);
		List<Reply.Block> b = new ArrayList<>();
		b.add(text(l.t("What to do now, the most useful first:", "Was jetzt zu tun ist, das Wichtigste zuerst:")));
		addTasks(b, w, l, 5);
		if (b.size() == 1) b.add(text(l.t("Nothing right now - the forge is working.", "Gerade nichts - die Forge arbeitet.")));
		else b.add(new Reply.Actions(List.of(addTasksButton(l))));
		return reply(Nlu.Intent.TASKS, l, b);
	}

	private Reply usedIn(ForgeCatalog c, Nlu.Parse p, Lang l) {
		ForgeItem it = p.item().item();
		List<ForgeItem> used = c.usedIn(it.id());
		if (used.isEmpty()) return reply(p.intent(), l, text(l.t("No forge recipe takes %s.", "Kein Forge-Rezept braucht %s.", it.name())));
		List<String> names = new ArrayList<>(), ids = new ArrayList<>();
		for (ForgeItem u : used) {
			if (names.size() >= 10) break;
			names.add(u.name());
			ids.add(u.id());
		}
		return reply(p.intent(), l, text(l.t("%s goes into: %s%s.", "%s steckt in: %s%s.", it.name(), String.join(", ", names), used.size() > 10 ? " …" : "")), new Reply.Items(ids));
	}

	private Reply recipe(World w, Nlu.Parse p, Lang l) {
		ForgeItem it = p.item().item();
		ForgeData.Recipe r = ForgeData.recipe(it.id());
		if (r == null) return info(w, p, l);
		Map<String, Long> have = w.stock();
		List<List<String>> rows = new ArrayList<>();
		List<String> ids = new ArrayList<>();
		for (ForgeData.Ing in : r.inputs()) {
			rows.add(List.of(ForgeData.name(in.id()), amount(in.amount()), amount(have.getOrDefault(in.id(), 0L))));
			if (!ForgeData.COINS.equals(in.id())) ids.add(in.id());
		}
		List<Reply.Block> b = new ArrayList<>();
		String how = r.forge() ? l.t("forged in %s", "in %s geforgt", duration(Math.round(r.seconds() * (100 - w.profile().quickForge) / 100.0)))
				: l.t("crafted", "gecraftet");
		b.add(text(l.t("%s is %s from:", "%s wird %s aus:", it.name(), how)));
		b.add(new Reply.Table(List.of(l.t("Ingredient", "Zutat"), l.t("Need", "Brauche"), l.t("Have", "Habe")), rows));
		ForgePlan whole = ForgePlan.of(it.id(), Math.max(1, p.number()), have, w.profile().keptWhole, w.profile().slots, w.profile().quickForge);
		List<String> raws = new ArrayList<>();
		for (ForgePlan.Line line : whole.raws) {
			if (raws.size() >= 5) break;
			raws.add(amount(line.need) + " " + ForgeData.name(line.id));
		}
		if (!raws.isEmpty()) b.add(muted(l.t("All the way down: %s%s.", "Bis ganz unten: %s%s.", String.join(", ", raws), whole.raws.size() > 5 ? " …" : "")));
		b.add(new Reply.Items(ids));
		b.add(new Reply.Actions(List.of(new Reply.Action(l.t("Add as goal", "Als Ziel"), Reply.Action.Kind.ASK, l.t("add %s", "füge %s hinzu", it.name())),
				new Reply.Action(l.t("Open", "Öffnen"), Reply.Action.Kind.OPEN_ITEM, it.id()))));
		return reply(p.intent(), l, b);
	}

	private Reply info(World w, Nlu.Parse p, Lang l) {
		ForgeItem it = p.item().item();
		List<Reply.Block> b = new ArrayList<>();
		String kind = it.raw() ? l.t("a raw material", "ein Rohstoff") : it.forged() ? l.t("forged (%s)", "geforgt (%s)", duration(it.seconds())) : l.t("crafted", "gecraftet");
		b.add(text(l.t("%s: %s. You have %s.", "%s: %s. Du hast %s.", it.name(), kind, amount(w.stock().getOrDefault(it.id(), 0L)))));
		int used = w.catalog().usedIn(it.id()).size();
		if (used > 0) b.add(muted(l.t("Goes into %d forge recipes.", "Steckt in %d Forge-Rezepten.", used)));
		List<Reply.Action> acts = new ArrayList<>();
		if (!it.raw()) acts.add(new Reply.Action(l.t("What does it need?", "Was braucht es?"), Reply.Action.Kind.ASK, l.t("recipe %s", "Rezept %s", it.name())));
		if (!it.raw()) acts.add(new Reply.Action(l.t("Add as goal", "Als Ziel"), Reply.Action.Kind.ASK, l.t("add %s", "füge %s hinzu", it.name())));
		acts.add(new Reply.Action(l.t("Open", "Öffnen"), Reply.Action.Kind.OPEN_ITEM, it.id()));
		b.add(new Reply.Actions(acts));
		return reply(Nlu.Intent.ITEM_INFO, l, b);
	}

	// ------------------------------------------------------------------ words

	private static String missingText(Map<String, Long> m) {
		List<String> parts = new ArrayList<>();
		for (Map.Entry<String, Long> e : m.entrySet()) {
			if (parts.size() >= 3) break;
			parts.add(amount(e.getValue()) + " " + ForgeData.name(e.getKey()));
		}
		return String.join(", ", parts);
	}

	static int pct(float f) {
		return Math.round(f * 100);
	}

	static String amount(long n) {
		return String.format(Locale.ROOT, "%,d", n);
	}

	static String duration(long seconds) {
		if (seconds <= 0) return "0m";
		long d = seconds / 86_400, h = seconds / 3600 % 24, m = seconds / 60 % 60;
		if (d > 0) return d + "d" + (h > 0 ? " " + h + "h" : "");
		if (h > 0) return h + "h" + (m > 0 ? " " + m + "m" : "");
		return Math.max(1, m) + "m";
	}

	/** "at 14:20", "tomorrow at 09:00", "on Tue at 14:20" (German: "um 14:20", "morgen um 09:00", "am Di um 14:20"). */
	String when(long ms, Lang l, long now) {
		LocalDateTime t = LocalDateTime.ofInstant(Instant.ofEpochMilli(ms), zone), n = LocalDateTime.ofInstant(Instant.ofEpochMilli(now), zone);
		String hm = String.format(Locale.ROOT, "%02d:%02d", t.getHour(), t.getMinute());
		long days = java.time.temporal.ChronoUnit.DAYS.between(n.toLocalDate(), t.toLocalDate());
		if (days == 0) return l.t("at %s", "um %s", hm);
		if (days == 1) return l.t("tomorrow at %s", "morgen um %s", hm);
		String day = t.getDayOfWeek().getDisplayName(java.time.format.TextStyle.SHORT, l == Lang.DE ? Locale.GERMAN : Locale.ENGLISH);
		return l.t("on %s at %s", "am %s um %s", day, hm);
	}
}
