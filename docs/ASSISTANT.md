# SkyForge AI – der Assistent

Stand 0.15.0 (30.11.2026).

## Wie er antwortet

1. **Abläufe** (`Playbook`): „maxed mining gear so schnell wie möglich“, „plane mir Divan's Drill“ → die Ziele der Vorlage als eine
   Änderung (Apply). Ohne Modell.
2. **Regeln** (`Nlu`, `LocalAssistant`): alles, was sie kennen – auch mehrere Wünsche in einem Satz („füge Divan's Drill hinzu und plane
   meinen Tag“). Schnell, genau, ohne Netz. 120 Testsätze de/en.
3. **Modell** (`ModelAssistant`): nur, was die Regeln nicht verstehen (oder ein Item mit vielen fremden Wörtern drumherum). Schritt 1:
   Satz + Werkzeug-Liste + kurzer Kontext (Sprache, Zielnamen, Zahl der Slots) → festes JSON (bis zu drei Werkzeuge oder eine Rückfrage),
   geprüft von `ModelPlan` (unbekanntes Werkzeug, fehlendes Item/Zahl/Name = ungültig). Die Mod führt die Werkzeuge mit den Antworten der
   Regeln aus; Zahlen kommen nie vom Modell. Schritt 2 (Einstellung „Model writes the first sentence“): das Modell schreibt den ersten Satz
   nur aus diesen Fakten.
4. **Rückfall**: kein Modell, zu langsam, Unsinn → die Regeln (im Modus „Model“ mit einem kleinen Hinweis warum).

Änderungen gelten immer erst nach **Apply** (oder „ja“), „Rückgängig“ geht 20 Schritte zurück.

## Wege zum Modell (Einstellungen › Assistant, Expert mode)

- **This PC (Ollama)**: Adresse `http://localhost:11434`, Modell z. B. `qwen3.5:4b` (`ollama pull qwen3.5:4b`). Eine Adresse außerhalb des
  PCs erst nach einer Warnung.
- **Own key**: OpenAI-kompatibler Anbieter (z. B. Groq), Adresse mit Versionspfad, Modell, Schlüssel (nur in
  `config/skyforge/api-key.txt`), gesendet wird erst nach der Einwilligung für genau diese Adresse.
- **Online (Claude)**, Standard seit 0.16.0: Claude Sonnet 5.5 über den Dienst des Autors (`../SkyGlass-Cloud`, derselbe für SkyAttribute und SkyGlass, Schlüssel nur
  dort). Erst nach der Einwilligung im Chat; Grenzen 50 je Installation, 100 je Adresse, 2000 gesamt pro Tag.

Was hinausgeht: der Satz, die Namen der Ziele, die Zahl der Slots. Nie Spielername, Inventar, Server.

## Messung

Noch keine: auf dem PC des Besitzers lief beim Bau (30.11.2026) kein Ollama. Die Tests (`ModelAssistantTest`) laufen mit einem
Test-Modell aus festen Antworten (Fixtures): Regeln zuerst ohne Modell-Aufruf, zwei Wünsche in einem Satz, Modell-Werkzeuge, Apply,
Rückfrage, Unsinn/unbekanntes Werkzeug/Zeitüberschreitung → Regeln, Satz aus den Fakten, Abläufe, Prüfung des JSON.
Nächster Schritt, sobald ein Modell da ist: dieselben Sätze wie in SkyAttributes `ModelBench` gegen das echte Modell laufen lassen.
