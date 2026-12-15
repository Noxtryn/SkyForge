# SkyForge – Arbeitsanweisung für Claude

Zu Beginn jeder Sitzung lesen und am Ende jeder Phase aktualisieren (Abschnitt „Aktueller Stand“ und `docs/PHASES.md`).

## Ziel der Mod

Forge-Planer für Hypixel SkyBlock, vor allem für Ironman: der Forge-Planer aus SkyGlass als eigene Mod, **genau so aufgebaut wie
SkyAttribute** (Wunsch des Besitzers, 30.11.2026) – nur mit Forge-Daten statt Shards. Später werden SkyAttribute und SkyForge in
SkyGlass eingehängt (Phase 10).

- **Dashboard** wie SkyAttribute: Seiten als Reiter oben (seit 15.12.2026, vorher Seitenleiste), Hauptfenster Mitte, Assistent rechts, oben Profil-Wechsler, Suche, Zahnrad.
- **Forge-Wissen**: jedes Item mit Forge- oder Crafting-Rezept, Zeit, Zutaten, wofür es gebraucht wird.
- **Planer**: Ziel (z. B. Divan's Drill) → Baum bis zu den Rohstoffen, habe/brauche, Teile, Forge-Zeit mit Slots und Quick Forge,
  Schritte („jetzt in die Forge“, „als Nächstes sammeln“), ohne Bazaar.
- **Forge-Slots und HUD**: was läuft, wann fertig, nächster Schritt.
- **Profile**: Ziel-Sets; Bestand je SkyBlock-Profil. **Assistent** wie in SkyAttribute, mit Forge-Werkzeugen.

**Forge-Pakete:** `forge` (Daten: `ForgeData`, `ForgePlan`, `ForgeCatalog`, `ForgeDb`, `ForgeQuery`, `Group`, `ItemLooks`,
`LegacyItems`), `forgeplan` (Planer: `ForgeGoal`, `ForgeProfile`, `ForgeTemplates`, `ForgePlanner`, `ForgePlanResult`,
`ForgeActions`), `config.ForgePlanStore`, Seiten `gui.page.ItemsPage`/`ItemPage`, Widget `ui.widget.ItemIcon`.

**Stand der Umstellung:** Das Projekt ist eine umbenannte Kopie von SkyAttribute 1.0.0-rc.5. Der Shard-Teil ist seit 0.6.0
(Phase 6) entfernt; geblieben sind Design-System, Dashboard-Rahmen, Einstellungen, Dump und Mitschnitt. Alte Shard-Dokumente:
`docs/from-skyattribute/` (nur zum Nachlesen).

## Arbeitsweise in Phasen

- Etwa 12 Phasen. Jede Phase kommt als eigener Prompt vom Nutzer; geschrieben vom **Planer-Claude** (der zweite Claude,
  der mit dem Nutzer SkyGlass baut und SkyForge plant).
- Nur bauen, was in der aktuellen Phase steht. Späteren Phasen nicht vorgreifen, aber das Fundament passend legen.
- Fehlt Wissen zu 26.2, Hypixel oder zum Plan: Block **„Frage an den Planer-Claude“** schreiben. Der Nutzer bringt die
  Antwort. Weiterarbeiten, wenn der nächste Schritt nicht davon abhängt.
- Jede Phase endet mit einem **Phasenbericht** als ein Block zum Kopieren:
  gebaut (Dateien/Pakete) · Versionen · Abweichungen vom Prompt + Grund · nicht getestet · offene Fragen.
- Ehrlich sagen, was gebaut, getestet und nicht getestet ist.
- **Seit Phase 8 testet Claude selbst**: `gradlew runAutotest` startet den Entwicklungs-Client (Offline-Konto, Ordner
  `run/`, frische Testwelt), fährt den Selbsttest ab und beendet das Spiel. Danach `run/config/skyforge/selftest/<Zeit>/`
  lesen (report.txt) und die Bilder ansehen (`java tools/ContactSheet.java <ordner>`; Assistent-Spalte vorher/nachher:
  `java tools/BeforeAfter.java <neu> <alt>`). Schleife bis sauber. Nie mit dem
  Konto des Nutzers, nie auf Hypixel, seine laufende Instanz nie anfassen.
- **Seit Phase 2: nicht nach Tests oder Screenshots fragen**, auch nicht am Phasenende. Stattdessen `docs/TESTEN.md`
  führen (eine abhakbare Liste nach Phase, wächst mit). Der Nutzer testet später gesammelt.
- **Abgesichert bauen**, weil nichts getestet ist: Fehler in Zeichnen/Tick/Tasten abfangen, einmal loggen, den Teil
  abschalten (`util/Guard`). Annahmen im Code und im Phasenbericht markieren und an den Minecraft-Quellen prüfen.
- **Installieren** in Prism „Nebula(1)“ nur, wenn der eigene Test sauber ist, Minecraft dort geschlossen ist und der
  Phasen-Prompt es sagt. Es liegt immer nur eine `skyforge-*.jar` im mods-Ordner.
- Dump-Runde macht der Nutzer später in einem Zug; was Dumps braucht, wartet (bis zum Lexikon nicht nötig).
- Am Phasenende nur den Phasenbericht schicken.
- **Kein Commit, kein Push**, ohne dass der Nutzer es sagt.
- Antworten auf Deutsch, kurz und klar.

## Technik

- Minecraft **26.2**, Fabric, reine Client-Mod, **Java 25**. Mod-ID `skyforge`, Paket `dev.skyforge`, Lizenz MIT.
- Fabric Loader 0.20.1, Fabric API 0.161.0+26.2, Loom 1.19-SNAPSHOT (Plugin `net.fabricmc.fabric-loom`), Gradle 9.8.2 (Wrapper).
- 26.2 ist **nicht obfuskiert**: keine `mappings`-Zeile, `implementation` statt `modImplementation`, Mojang-Namen,
  kein remapJar. Alte Anleitungen (Yarn, `DrawContext`) stimmen nicht.
- APIs im Zweifel in den **Minecraft-Quellen** nachsehen statt raten (seit Phase 3, Vineflower erlaubt): `gradlew genSources`
  erzeugt `.gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-merged-*/26.2/*-sources.jar`; einzelne Dateien mit
  `unzip` nach `build/mcsrc/` holen. `javap` bleibt für schnelle Signaturen.
- GUI: `extractRenderState(GuiGraphicsExtractor, …)` sammelt Elemente; **viele kleine Elemente sind teuer**.
  Layout nur in `init()` / bei Inhaltswechsel berechnen, nicht pro Frame.
- Am Bytecode geprüft: ein eigenes `GuiElementRenderState` (Pipeline `RenderPipelines.GUI`, `addVertexWith2DPose` +
  `setColor`, 4 Vertices pro Quad) ist EIN Element; `addGuiElement` legt neue Elemente über alles, was sie überlappen.
  `nextStratum()` = neue oberste Ebene. Scissor wird mit der Pose umgerechnet und verschachtelt geschnitten. `EditBox`
  ohne Rahmen zeichnet ihren Text genau bei (x, y). In der Welt zeichnet `Screen.extractBackground` nur einen Verlauf;
  Unschärfe nur über `extractBlurredBackground` (einmal pro Frame). `Window.getWidth()` = Framebuffer-Breite.
- Wichtige 26.2-Namen (geprüft): Screen öffnen `mc.gui.setScreen(s)`, aktueller Screen `mc.gui.screen()`,
  HUD-Teile `mc.gui.hud` (`getChat()`, `getTabList()`), Tasten `KeyMappingHelper.registerKeyMapping`,
  `KeyMapping.Category.register(Identifier)` (Lang-Key `key.category.<ns>.<path>`), Eingaben als `KeyEvent` /
  `MouseButtonEvent`, `Identifier` statt `ResourceLocation`.
- **Kein `new ItemStack(...)` in statischen Feldern** („Components not bound yet“).
- Ein Source Set, `"environment": "client"`, ein Client-Einstiegspunkt (`dev.skyforge.SkyForge`).
- Mixins nur in `dev.skyforge.mixin` und nur, wenn es kein Fabric-Event gibt.
- Alle Dateien unter `config/skyforge/` (`ModPaths`). Einstellungen: `settings.json` (`Settings`, tolerant
  gegenüber alten/kaputten Dateien, Versionsfeld `configVersion`, aktuell 2). Ändern: Feld setzen, dann
  `Settings.changed()` (speichert, erhöht `revision`; offene Screens legen sich neu an, die Palette wird neu berechnet).
- Bauen: `gradlew build --offline` (alles im Cache) → `build/libs/skyforge-<version>.jar`. Der Build führt die
  JUnit-Tests der Forge-Daten und des Planers aus (`src/test`, JUnit 5.12.2).
- Logo: eigener Amboss, `java tools/MakeForgeArt.java` zeichnet `art/logo.png` (nicht in der Jar). `java tools/MakeLogo.java` erzeugt `assets/skyforge/icon.png`
  (256, Mod-Icon) und `textures/gui/logo_64.png` / `logo_128.png` (runde Ecken eingebacken, `.mcmeta` mit blur);
  gezeichnet über `ui.Logo` (ein GUI-Element, Textur lädt beim ersten Zeichnen).

## Regeln

- Eigener Code. Nichts aus anderen Mods kopieren, keine Mod-Jars dekompilieren. Feature-Listen ansehen ist ok.
- Daten nur aus Quellen mit Bündel-Lizenz (MIT, Apache-2.0, CC0), Lizenztext daneben. Hypixel-Wiki (CC BY-NC-SA):
  keine Texte übernehmen; Fakten (Namen, Zahlen) sind frei.
- Hypixel-Regeln: anzeigen und rechnen. Nicht selbst klicken, keine Pakete verändern, nichts automatisieren.
  Fusion-Helfer-Umfang entscheidet der Nutzer in dessen Phase. Vorher nichts bauen, was klickt.
- Ironman: nie voraussetzen, dass man im Bazaar/AH kauft.
- FPS zuerst: nichts pro Frame berechnen, was man zwischenspeichern kann.
- Keine Chatzeilen der Mod, außer als Antwort auf eigene Befehle/Tasten (z. B. Dump-Dateiname).
- Keine privaten Daten in Dateien (Pfade mit Benutzernamen, E-Mail, Schlüssel). Dumps nennen nur den Dateinamen.
- Nichts herunterladen, ohne zu fragen.

## Paketübersicht (Stand 0.6.0)

- `dev.skyforge` – Einstiegspunkt `SkyForge` (Tick: Dashboard öffnen, Tasten)
- `.forge` – Forge-Daten ohne Minecraft: `ForgeData` (Rezepte aus NEU-REPO, Tupel Sekunden/Menge/Zutaten), `ForgePlan` (Baum,
  Bestand, Teile ganz lassen, Slots, Quick Forge, Reihenfolge), `ForgeCatalog` (Items, Bäume, usedIn, Tiefe, Aliase),
  `ForgeDb` (Laden im Hintergrund), `ForgeQuery` (Suche, Filter, Sortierung), `ForgeItem`, `Group`, `ItemLooks`, `LegacyItems`
- `.forgeplan` – Planer ohne Minecraft: `ForgeGoal`, `ForgeProfile`, `ForgeTemplates`, `ForgePlanner`, `ForgePlanResult`, `ForgeActions`,
  `ForgeScheduler` (Forge in der Zeit: Slots, Reihenfolge, fertig um; getestet)
- `.config` – `ModPaths` (`config/skyforge/`), `Settings`, `Favorites`, `ForgePlanStore` (forgeplans/), `ForgeStockStore`
  (Bestand je SkyBlock-Profil, stock/<profil>.json; von Hand und gelesen), `InstallId`
- `.stock` – ohne Minecraft, getestet: `StockBook` (Quellen, Zeiten, von Hand bis zur nächsten Änderung), `StockText` (Sack-Lore,
  „[Sacks]“-Hover, Profil, Lager-Titel)
- `.tasks` – ohne Minecraft, getestet: `TaskEngine` (Aufgaben + Tagesplan), `Places`, `RateMeter`, `TodoList`; Speicher
  `config.TodoStore`, Cache `gui.TasksCache`, Erinnerung `read.Reminder` (Titel, nie Chat)
- `.hud` – ohne Minecraft, getestet: `ForgeHud` (Inhalt der Karte), `HudPlacement`; `.gui.hud` – `HudState`, `HudCard`, `HudRenderer`
  (ID `skyforge:forge_hud`, nur SkyBlock, Standard Mining-Inseln), `HudEditScreen`
- `.sources` – ohne Minecraft, getestet: `Sources` (Rohstoff → Insel/Bereiche), `MineGraph` (Wege-Graphen aus dem SkyHanni-REPO,
  `data/mining_graphs.json.gz`); `.gui.guide` – `GuideRuntime` (Taste G), `GuideRender`, `Curve`; `mixin.GameRendererMixin` (Gizmos)
- `.forgehelp` – ohne Minecraft, getestet: `ForgeHelp` (Rahmen und Panel-Zeilen im Forge- und Auswahl-Menü); `gui.ForgeHelper`
  zeichnet sie über `gui.UnderTooltip` (`mixin.ScreenMixin`, unter dem Tooltip). **Kein Klick-Invoker** im `ContainerScreenAccessor`.
- `.assistant` – ohne Minecraft, getestet: `ModelAssistant` (Modell nur für Unverstandenes; `ModelPlan` Schema/Prüfung, `Playbook`),
  `assistant.llm` (Ollama / eigener Schlüssel, `ConsentGate`), `LocalAssistant` (Antworten + Vorschläge mit Apply/Undo), `Nlu` (Absichten de/en),
  `ItemFinder` (Item aus dem Satz, Zahlen), `Lang` (zweisprachig), `Reply`, `Changeset`, `World`; im Spiel `gui.LiveWorld`, `gui.ModelRuntime`, Spalte
  `gui.ForgeAssistantPanel` (Eingabe, letzte Antwort, Thinking…)
- `.read` – `StockReader` (Inventar, Säcke, Lager, Chat, Profil; nur in SkyBlock, nie ein Klick), `ForgeReader` (Tab „Forges:“,
  Forge-Menü, Quick Forge im HotM), `Learn` (learn/-Dateien)
- `.slots` – ohne Minecraft, getestet: `ForgeText` (Dauer, Tab-Zeilen, Menü-Items, Quick Forge), `ForgeSlots` (Slots mit Ende als
  Uhrzeit, Anzahl, Quick Forge); Speicher `config.ForgeSlotsStore` (forge/<profil>.json)
- `.command` – `/skyforge`, Alias `/skyf`: Dashboard, `ui` (Galerie), `item <name>`, `record` (Mitschnitt), `dump`
- `.input` – Taste N (Dashboard auf/zu; K ist SkyAttribute, L sind die Fortschritte), G (Weg zum Rohstoff; J ist SkyAttribute)
- `.dump` – Strg+Shift+F Menü-Dump, `/skyforge dump` Welt/Scoreboard/Tab; `.record` – Mitschnitt von Chat und Menüs
- `.util` – `Guard` (Fehler abfangen, einmal loggen, Teil abschalten)
- `.ui`, `.ui.widget`, `.ui.overlay` – Design-System aus SkyAttribute (Theme, Palette, Typo, Canvas, Icon mit `ANVIL`/`CLOCK`,
  Bausteine, Overlays); `ItemIcon` zeichnet ein Forge-Item (Kopf/Item, Kachel solange die Skin lädt)
- `.gui` – `DashboardScreen`, `DashboardRoot` (Rahmen, Verlauf, Suche nach Items), `TabBar` (Seiten als Reiter), `ProfileButton` (Plan-Profile),
  `ForgeAssistantPanel` (rechte Spalte „SkyForge AI“: Plan in Sätzen + nächste drei Schritte; der Chat kommt in Phase 14–16),
  `ForgePlanCache`, `ForgeScheduleCache`, `SearchResults`, `PageHost`, `Nav`, `DashboardPage`
- `.gui.page` – `HomePage`, `HudPage`, `TasksPage`, `MaterialsPage`, `ForgePage` (+ `ForgeTimeline`), `ItemsPage` (+ `ItemGrid`, `ItemRow`), `ItemPage`, `ForgePlannerPage` (+ `ForgeTree`), `SettingsPage`
  (Appearance, General, About), `GalleryPage`, `ComingSoonPage` (Profile), `ForgeFmt`
- `.compat` – `ModMenuEntry` (Mod Menu öffnet das Dashboard; Mod Menu nur zum Bauen aus `libs/`)
- `.mixin` – `PlayerTabOverlayAccessor`, `FontAccessor`, `HudTitleMixin` (Titel für den Mitschnitt), `ContainerScreenAccessor`

Der Shard-Teil von SkyAttribute (Shard-Daten, Fusion, Hunt, Guide, Leser, HUD, Assistent, Cloud, Selbsttest) ist seit 0.6.0 raus.
Wer etwas davon für eine spätere Phase braucht (Assistent 14–16, HUD 11, Selbsttest 19), nimmt es aus `Desktop/SkyAttribute` und
baut es auf Forge um.

## Neue Seite bauen

Klasse in `gui.page`, erbt von `Page`. Im Konstruktor Bausteine mit `add(...)` anlegen, in `layout()` mit `bounds(Rect)`
platzieren (Maße nur aus `Ui`, Farben nur aus `Palette`, Text nur über Bausteine/`Typo`) und `contentHeight` setzen; der
Rahmen scrollt selbst. In `DashboardPage` eintragen und in `DashboardRoot.create` erzeugen. Lange Listen: `VirtualList`
in einem `ScrollArea` (oder ein eigenes virtuelles Widget wie `ItemGrid`/`ForgeTree`). Menüs, Dialoge, Hinweise über
`ctx.overlays`. Inhalt geändert: `requestLayout()`. Navigation über `Nav` (Seite mit Argument öffnen, zurück).
Seiten mit Forge-Daten zeigen Lade-/Fehler-Zustand, solange `ForgeDb.get()` null ist, und bauen neu, wenn sich
`ForgeDb.state()` oder `ForgePlanCache.version()` ändert.

## Aktueller Stand

Dashboard neu (15.12.2026, Wunsch des Besitzers: übersichtlicher, alles schnell erreichbar; **gebaut und getestet für 26.2, 26.3 und 26.4, nie im Spiel gesehen**): `gui.TabBar` statt
`Sidebar` (alle gebauten Seiten als Reiter, auch ohne Expert mode), breite Suche mit Seiten (`SearchResults`, `DashboardPage.find`), Tasten Strg+K/Strg+F und
Strg+1 … 9, Home mit `gui.page.Hero` (die eine nächste Handlung). Gleich in beiden Mods. `Settings.sidebarExpanded` hat keine Wirkung mehr.

0.16.9 (5.12.2026, im SkyGlass-Workspace, Wunsch des Besitzers: Schutz gegen das Leersaugen der Credits): SkyGlass reicht seine Anmeldung über die Brücke weiter („token:<32 hex>“, `compat.SkyGlassBridge`), `CloudClient` schickt sie bei `/v1/plan` und `/v1/chat` als „Authorization: Bearer“ mit - die Fragen zählen dann nicht als Gast (Gäste-Budget des Dienstes, `../SkyGlass-Cloud/src/store.js`). Mit Cloud-Adresse für 26.2 und 26.3 gebaut, in SkyGlass' `libs/nested` gelegt; nichts im Spiel gesehen.

0.16.0 = Phase 16 „Chat-Spalte“ + Phase 17 vorgezogen „Cloud mit Claude“ (30.11.2026): `gui.ForgeAssistantPanel` (Chat, Begrüßung,
Blasen, Item-Chips, Einwilligung), `ADD_TASKS`/`AddTodos`; Cloud: `CloudClient` (sendet `"app":"skyforge"`), `CloudRuntime`,
`CloudConfig`, Weg CLOUD; der Dienst (heute `../SkyGlass-Cloud`) fragt Claude Sonnet 5.5 für beide Mods (Anleitung
`../SkyGlass-Cloud/src/prompt-skyforge.json` aus `CloudPromptTest`; nach jeder Werkzeug-Änderung neu kopieren). Bauen mit
`gradlew build -PcloudUrl=<Adresse aus SkyAttributes Jar>`. 90 Tests grün. Nichts im Spiel gesehen; Dienst noch nicht ausgerollt
(Besitzer). **Jede neue Funktion auch in SkyAttribute.** 0.16.1 (SkyGlass AI 2): Chats werden gespeichert, `chat.ChatLog`/`chat.ChatStore` (gemeinsames Format
„skyglass-chat“ v1 mit SkyAttribute und SkyGlass; in allen drei Mods gleich halten), `gui.ChatHistory`; 94 Tests grün.
Nächste Phase: 18 (Einfach-Modus, Settings, Profile), siehe `docs/PHASES.md`.

**Cloud-Dienst seit 30.11.2026 in eigenem Ordner `../SkyGlass-Cloud`** (Wunsch des Besitzers; früher `SkyAttribute/cloud`): ein Dienst für
SkyGlass, SkyAttribute und SkyForge, Worker-Name und Adresse unverändert (`skyattribute-cloud`). Ältere Stellen mit `cloud/` meinen diesen Ordner.

## Minecraft 26.3 (seit 4.12.2026, Wunsch des Nutzers)

`gradlew build -Pmc=26.3` baut `skyforge-<version>+mc26.3.jar` aus denselben Quellen. `src/main` ist die 26.2-Fassung; was in 26.3
anders ist, steht mit Marken im Code (`// #mc26.2` am Zeilenende, `//#mc26.3 <code>`, Blöcke - erklärt in `build.gradle`) und
möglichst nur in `util/Mc` (Maustasten über `Mc.button(e)` - nie `e.button()` direkt; Links über `Mc.openUri`; Tasten mit
`InputConstants.KEY_…`, kein GLFW mehr). Die Mixins sind mit SkyGlass' `tools/dev/mixin_audit.py --dir …` gegen 26.3 geprüft.
**26.3 wurde nie gestartet.**
