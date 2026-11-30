package dev.skyforge.assistant;

import com.google.gson.JsonParser;
import dev.skyforge.assistant.llm.CloudClient;
import dev.skyforge.assistant.llm.LlmClient;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 30.11.2026: a question that is no SkyForge command goes to the free chat; its answer, sources and TODOS become a reply. */
class FreeChatTest {
	@Test
	void bodyForTheChat() {
		CloudClient c = new CloudClient("https://cloud.test/", "a".repeat(32), "0.16.7", null);
		var o = JsonParser.parseString(c.freeBody("wie bekomm ich terminatr", "Goals: none.")).getAsJsonObject();
		assertEquals("skyforge", o.get("app").getAsString());
		assertEquals("user", o.getAsJsonArray("messages").get(0).getAsJsonObject().get("role").getAsString());
		assertEquals("wie bekomm ich terminatr", o.getAsJsonArray("messages").get(0).getAsJsonObject().get("text").getAsString());
	}

	@Test
	void answerAndErrors() throws Exception {
		CloudClient.FreeAnswer a = CloudClient.parseFree(200, "{\"text\":\"Aus F7.\",\"sources\":[{\"title\":\"Wiki\",\"url\":\"https://wiki.hypixel.net/Terminator\"},{\"url\":\"javascript:x\"}],\"left\":19}");
		assertEquals("Aus F7.", a.text());
		assertEquals(1, a.sources().size());
		assertEquals("wiki.hypixel.net", CloudClient.hosts(a.sources()));
		assertEquals(LlmClient.LlmException.Kind.LIMIT, assertThrows(LlmClient.LlmException.class, () -> CloudClient.parseFree(429, "{\"error\":\"limit\"}")).kind);
		assertEquals(LlmClient.LlmException.Kind.BAD_RESPONSE, assertThrows(LlmClient.LlmException.class, () -> CloudClient.parseFree(200, "{}")).kind);
	}

	@Test
	void replyWithSourcesAndTasks() {
		LocalAssistant la = new LocalAssistant();
		Reply r = la.freeAnswer("Erst Mithril.\n\nDann Titanium.\nTODOS:\n- 10 Commissions machen (daily)\n- Titanium sammeln", "wiki.hypixel.net", Lang.DE);
		String all = r.text();
		assertTrue(all.startsWith("Erst Mithril."), all);
		assertTrue(all.contains("Quellen: wiki.hypixel.net"), all);
		assertFalse(all.contains("TODOS"), all);
		assertNotNull(r.pending(), "the tasks wait for Apply");
		assertTrue(all.contains("10 Commissions machen"), all);
		Reply plain = la.freeAnswer("Nur eine Antwort.", "", Lang.EN);
		assertNull(plain.pending());
		assertEquals(List.of("Nur eine Antwort."), plain.blocks().stream().map(b -> ((Reply.Text) b).text()).toList());
	}
}
