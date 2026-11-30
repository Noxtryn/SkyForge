package dev.skyforge.assistant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skyforge.assistant.llm.LlmClient;
import dev.skyforge.forge.ForgeCatalog;
import dev.skyforge.forge.ForgeDb;
import dev.skyforge.forgeplan.ForgeGoal;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The assistant with a model: a model that answers from fixtures (no network), the check of its JSON, the rules first, the fallbacks. */
class ModelAssistantTest {
	private static ForgeCatalog c;

	@BeforeAll
	static void load() {
		c = ForgeDb.loadNowForTest();
		assertNotNull(c);
	}

	/** Answers with the given texts in turn; counts calls; can fail like a real one. */
	static final class Fixture implements LlmClient {
		final Deque<String> answers = new ArrayDeque<>();
		final List<Request> seen = new ArrayList<>();
		LlmException fail;

		Fixture(String... a) {
			answers.addAll(List.of(a));
		}

		public Health health() {
			return new Health(State.READY, "fixture", "1", List.of("fixture"), "");
		}

		public Result chat(Request r, Progress p, Cancel cancel) throws LlmException {
			seen.add(r);
			if (fail != null) throw fail;
			return new Result(answers.isEmpty() ? "" : answers.poll(), "", 0, 10, 0, 10);
		}

		public void unload() {
		}

		public Memory memory() {
			return new Memory(0, 0);
		}
	}

	private static ModelAssistant model(Fixture f) {
		return new ModelAssistant(f, new LocalAssistant(ZoneOffset.UTC), 5).options(false, false);
	}

	@Test
	void theRulesComeFirstWithoutAModelCall() {
		Fixture f = new Fixture();
		MemoryWorld w = new MemoryWorld(c);
		Reply r = model(f).respond("what should I forge now", w, ModelAssistant.Listener.NONE, new LlmClient.Cancel());
		assertEquals(Nlu.Intent.FORGE_NOW, r.intent());
		assertTrue(f.seen.isEmpty(), "no model call for what the rules know");
	}

	@Test
	void twoRequestsInOneSentenceWithoutTheModel() {
		Fixture f = new Fixture();
		MemoryWorld w = new MemoryWorld(c);
		ModelAssistant m = model(f);
		Reply r = m.respond("add 2 refined mithril and how long does refined titanium take", w, ModelAssistant.Listener.NONE, new LlmClient.Cancel());
		assertTrue(f.seen.isEmpty());
		assertNotNull(r.pending(), "the change waits for Apply");
		assertTrue(r.text().contains("Refined Titanium takes 12h in the forge."), r.text());
		assertTrue(r.text().contains("Add goal: 2 × Refined Mithril"), r.text());
		m.local().respond("yes", w);
		assertEquals(2, w.profile().goals.get(0).amount);
	}

	@Test
	void theModelMapsWhatTheRulesDoNotKnow() {
		Fixture f = new Fixture("{\"calls\":[{\"tool\":\"slots_info\"},{\"tool\":\"whats_missing\"}],\"ask\":\"\"}");
		MemoryWorld w = new MemoryWorld(c);
		w.profile().goals.add(ForgeGoal.of("REFINED_MITHRIL", 1));
		ModelAssistant m = model(f);
		Reply r = m.respond("gimme the lowdown on my furnace thing plus whatever I lack", w, ModelAssistant.Listener.NONE, new LlmClient.Cancel());
		assertEquals(1, f.seen.size());
		assertNotNull(f.seen.get(0).jsonSchema(), "step 1 is structured output");
		assertEquals("model", m.lastSource());
		assertTrue(r.text().contains("not seen your forge"), r.text());
		assertTrue(r.text().contains("Mithril | 25,600"), r.text());
	}

	@Test
	void modelChangesStillNeedApply() {
		Fixture f = new Fixture("{\"calls\":[{\"tool\":\"add_goal\",\"item\":\"mithril plates\",\"number\":3}]}");
		MemoryWorld w = new MemoryWorld(c);
		ModelAssistant m = model(f);
		Reply r = m.respond("yo could u put three of them plate thingies on my list", w, ModelAssistant.Listener.NONE, new LlmClient.Cancel());
		assertNotNull(r.pending());
		assertTrue(w.profile().goals.isEmpty());
		m.local().respond("ja", w);
		assertEquals("MITHRIL_PLATE", w.profile().goals.get(0).item);
		assertEquals(3, w.profile().goals.get(0).amount);
	}

	@Test
	void aQuestionBack() {
		Fixture f = new Fixture("{\"calls\":[],\"ask\":\"Welches Item meinst du?\"}");
		Reply r = model(f).respond("bau mir das ding", new MemoryWorld(c), ModelAssistant.Listener.NONE, new LlmClient.Cancel());
		assertEquals("Welches Item meinst du?", r.text());
	}

	@Test
	void nonsenseAndErrorsFallBackToTheRules() {
		MemoryWorld w = new MemoryWorld(c);
		Reply bad = model(new Fixture("this is not json")).respond("blorp the zorp", w, ModelAssistant.Listener.NONE, new LlmClient.Cancel());
		assertEquals(Nlu.Intent.UNKNOWN, bad.intent());
		assertTrue(bad.text().contains("(Rules answered: the model gave no usable answer.)"), bad.text());
		Reply tool = model(new Fixture("{\"calls\":[{\"tool\":\"buy_on_bazaar\",\"item\":\"mithril\"}]}")).respond("blorp", w, ModelAssistant.Listener.NONE,
				new LlmClient.Cancel());
		assertTrue(tool.text().contains("no usable answer"), "an unknown tool is refused");
		Fixture down = new Fixture();
		down.fail = new LlmClient.LlmException(LlmClient.LlmException.Kind.TIMEOUT, "slow");
		Reply slow = model(down).respond("blorp", w, ModelAssistant.Listener.NONE, new LlmClient.Cancel());
		assertTrue(slow.text().contains("the model took too long"), slow.text());
		Reply quiet = new ModelAssistant(down, new LocalAssistant(ZoneOffset.UTC), 5).options(true, false).respond("blorp", w, ModelAssistant.Listener.NONE,
				new LlmClient.Cancel());
		assertTrue(!quiet.text().contains("Rules answered"), "mode Auto: no note");
	}

	@Test
	void theModelWritesTheFirstSentenceFromTheFactsOnly() {
		Fixture f = new Fixture("{\"calls\":[{\"tool\":\"forge_time\",\"item\":\"refined mithril\"}]}", "Refined Mithril braucht 6 Stunden.");
		ModelAssistant m = new ModelAssistant(f, new LocalAssistant(ZoneOffset.UTC), 5).options(false, true);
		Reply r = m.respond("sag mal wegen dem refined mithril zeug, dauer?", new MemoryWorld(c), ModelAssistant.Listener.NONE, new LlmClient.Cancel());
		assertEquals("Refined Mithril braucht 6 Stunden.", ((Reply.Text) r.blocks().get(0)).text());
		assertNull(f.seen.get(1).jsonSchema(), "step 2 is plain text");
		assertTrue(f.seen.get(1).messages().get(1).content().contains("Refined Mithril takes 6h") || f.seen.get(1).messages().get(1).content().contains("braucht 6h"));
	}

	@Test
	void playbookFlows() {
		Fixture f = new Fixture();
		MemoryWorld w = new MemoryWorld(c);
		ModelAssistant m = model(f);
		Reply r = m.respond("I want maxed mining gear as fast as possible", w, ModelAssistant.Listener.NONE, new LlmClient.Cancel());
		assertTrue(f.seen.isEmpty());
		assertEquals(6, r.pending().changes().size(), "drill, four armour pieces, pendant");
		Reply d = m.respond("plane mir Divan's Drill so schnell wie möglich", w, ModelAssistant.Listener.NONE, new LlmClient.Cancel());
		assertEquals(1, d.pending().changes().size());
		assertNull(Playbook.match("what does divan's drill need"), "a question stays a question");
	}

	@Test
	void theCheckOfTheJson() throws Exception {
		assertThrows(ModelPlan.Invalid.class, () -> ModelPlan.parse("{\"calls\":[{\"tool\":\"set_stock\",\"item\":\"mithril\"}]}", c, Lang.EN), "no number");
		assertThrows(ModelPlan.Invalid.class, () -> ModelPlan.parse("{\"calls\":[{\"tool\":\"recipe\",\"item\":\"qwzx\"}]}", c, Lang.EN), "no such item");
		assertThrows(ModelPlan.Invalid.class, () -> ModelPlan.parse("{\"calls\":[]}", c, Lang.EN), "nothing at all");
		ModelPlan.Plan p = ModelPlan.parse("Sure! {\"calls\":[{\"tool\":\"set_stock\",\"item\":\"Mithril\",\"number\":2500}]}", c, Lang.EN);
		assertEquals("MITHRIL_ORE", p.calls().get(0).itemId());
		assertEquals(2500, p.calls().get(0).number());
		assertTrue(ModelPlan.schema().contains("\"forge_now\""));
		assertTrue(ModelPlan.instructions().contains("never answer or compute"));
	}
}
