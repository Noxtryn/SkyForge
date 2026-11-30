# SkyForge – Datenschutz / Privacy

## Deutsch

Der Assistent funktioniert ohne Internet: mit den lokalen Regeln oder mit deinem eigenen Ollama. Nur wenn du das Online-Modell erlaubst und die Regeln einen Satz nicht verstehen, schickt SkyForge die Frage an den Online-Dienst des Mod-Autors.

**Was gesendet wird** (nur mit Erlaubnis):
- dein Satz an den Assistenten (höchstens 300 Zeichen), je Frage einmal
- ein kurzer Kontext: Sprache, Namen deiner Forge-Ziele, Zahl deiner Forge-Slots (höchstens 600 Zeichen)
- eine zufällige Kennung dieser Installation (nicht mit dir oder deinem Konto verknüpft) und die Mod-Version
- einmal beim ersten Öffnen des Dashboards: eine Abfrage des Zustands (Kennung und Mod-Version, ohne Satz)

**Nie gesendet:** Spielername, UUID, Server, Inventar, Bestand, Lern-Dateien, Schlüssel.

**Wohin:** an den Online-Dienst des Mod-Autors bei Cloudflare (derselbe wie für SkyAttribute). Er gibt deinen Satz und den Kontext an Anthropic weiter (Modell Claude) und schickt nur einen Plan zurück (welche Werkzeuge der Mod antworten). Anthropic sieht den Dienst, nicht deine Internet-Adresse; Cloudflare sieht sie wie bei jeder Website.

**Was gespeichert wird:** nur Tageszähler, wie viele Fragen eine Installation und eine Internet-Adresse heute gestellt haben. Die Adresse steht dort nur als Hash mit einem täglich wechselnden Zufallswert; Zufallswert und Zähler werden nach dem Tag (UTC) gelöscht. Keine Fragen, keine Antworten, keine Protokolle im Dienst.

**Abschalten:** In der Karte „Nein“ wählen oder unter Settings › Assistant den Schalter „Online model“ ausschalten. Dann gibt es keine Verbindung mehr zum Dienst, und die lokalen Regeln (oder dein Ollama) antworten.

## English

The assistant works without the internet: with the local rules or with your own Ollama. Only if you allow the online model and the rules do not understand a sentence does SkyForge send the question to the mod author's online service.

**What is sent** (only with your permission):
- your sentence to the assistant (at most 300 characters), once per question
- a short context: language, names of your forge goals, number of your forge slots (at most 600 characters)
- a random ID of this installation (not linked to you or your account) and the mod version
- once when you first open the dashboard: a status request (ID and mod version, no sentence)

**Never sent:** player name, UUID, server, inventory, stock, learn files, keys.

**Where to:** to the mod author's online service on Cloudflare (the same as for SkyAttribute). It passes your sentence and the context to Anthropic (the Claude model) and only sends a plan back (which of the mod's tools answer). Anthropic sees the service, not your internet address; Cloudflare sees it like with any website.

**What is stored:** only daily counters of how many questions an installation and an internet address asked today. The address is stored only as a hash with a random value that changes every day; the random value and the counters are deleted after the day (UTC). No questions, no answers, no logs in the service.

**Turn it off:** choose "No" in the card, or switch off "Online model" in Settings › Assistant. Then there is no connection to the service at all, and the local rules (or your Ollama) answer.
