package dev.skyforge.assistant;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * The instructions and the schema SkyForge's model step uses, as the cloud service needs them ({@code prompt-skyforge.json}): written to
 * {@code build/cloud/prompt-skyforge.json} on every build. Copy it to {@code ../SkyGlass-Cloud/src/} (the service's own folder since 30.11.2026) after a change of the tools
 * (the service keeps the instructions, so it is no free chat for anyone).
 */
class CloudPromptTest {
	@Test
	void writesThePromptForTheService() throws Exception {
		JsonObject o = new JsonObject();
		o.addProperty("version", 1);
		o.addProperty("app", "skyforge");
		o.addProperty("system", ModelPlan.instructions());
		o.add("schema", JsonParser.parseString(ModelPlan.schema()));
		Path out = Path.of("build", "cloud", "prompt-skyforge.json");
		Files.createDirectories(out.getParent());
		Files.writeString(out, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(o) + "\n", StandardCharsets.UTF_8);
		assertTrue(Files.size(out) > 500);
		assertTrue(ModelPlan.instructions().length() < 4000, "short: every question carries it");
	}
}
