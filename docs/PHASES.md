# SkyForge – Phasen (Plan vom 30.11.2026, ausführlich)

**Ziel (Besitzer, 30.11.2026):** Der Forge-Planer aus SkyGlass wird eine eigene Mod, **genau so aufgebaut wie SkyAttribute** –
dasselbe Dashboard (Seitenleiste links, Hauptfenster, Assistent rechts, oben Profil-Wechsler, Suche, Zahnrad), dieselben Themes,
Config, Profile, HUD, Leser, Selbsttest, **KI-Assistent auf die Forge abgestimmt**, dazu **automatische Aufgaben**, die die Forge
planen. Danach werden SkyAttribute und SkyForge in SkyGlass eingehängt.

**Ausgangspunkt:** Kopie von SkyAttribute 1.0.0-rc.5, umbenannt (`dev.skyforge`, Mod-ID `skyforge`, `/skyforge`, `/skyf`). Jede
Shard-Stelle bekommt ihr Forge-Gegenstück; die Bausteine (Design-System `ui`, Widgets, Overlays, Rahmen, Settings, Profile,
Assistent-Spalte, Cloud-Client, Selbsttest, Guard) bleiben unverändert.

## Gegenstücke (SkyAttribute → SkyForge)

| SkyAttribute | SkyForge |
|---|---|
| `data` (Shard, Rarity, Category, ShardDb, ShardQuery, StatAlias) | `forge` (ForgeItem, Recipe, Group, ForgeData, ForgeDb, ForgeQuery, UsedIn, ItemAlias) |
| `fusion` (Fusion-Rechner) | `forge.ForgePlan` + `forge.Scheduler` (Slots optimal belegen) |
| `planner` (Goal, PlanProfile, Templates, Planner, Actions) | gleiche Namen, Ziele = Item + Menge, Vorlagen „Maxed Mining Gear“ … |
| `hunt` (Fallen, Sitzung, Milestones) | `slots` (Forge-Slots: was läuft, Ende, abgeholt), Sammelraten je Rohstoff |
| `guide` (Mob → Stelle, Wegsuche) | `sources` (Rohstoff → Insel/Bereich, Weg dorthin) |
| `read` (Shard-Menüs, Box, Chat) | `read` (Forge-Menü, HotM, Sacks, Inventar, Lager, Forge-Chatzeilen) |
| `fusionhelp` (Fusion-Helfer) | `forgehelp` (im Forge-Menü zeigen, was rein soll – klickt nie) |
| Seiten Home, Shards, Shard, Planner, Fusion, My Shards, Profile, HUD, Settings | Home, Items, Item, Planner, Forge, Materials, **Tasks**, Profile, HUD, Settings |
| Assistent „SkyAttribute AI“ (Shard-Werkzeuge) | „SkyForge AI“ (Forge-Werkzeuge, plant den Tag) |

## Regeln für jede Phase

- Wie in SkyAttribute: nur bauen, was in der Phase steht; Phasenbericht (gebaut · Versionen · Abweichungen · nicht getestet ·
  offene Fragen); `docs/TESTEN.md` führen; abgesichert bauen (`util/Guard`); Daten-Logik ohne Minecraft und mit JUnit-Tests;
  ab Phase 19 Selbsttest (`gradlew runAutotest`) bis sauber.
- **Nichts klickt, nichts wird automatisiert im Spiel.** „Automatische Aufgaben“ heißt: SkyForge **plant und zeigt** Aufgaben
  von selbst – der Spieler handelt.
- Ironman: nie Bazaar/AH voraussetzen. FPS zuerst. Keine Chatzeilen der Mod (außer Antworten auf eigene Befehle).
- Version 0.N.0 je Phase; Installation zum Prüfen in **Nebula und Nebula(1)** (wie SkyGlass), ab der ersten spielbaren Phase (6).

---

## Phase 1 – Projekt und Forge-Kern ✔ (30.11.2026)

Projekt angelegt, umbenannt, baut. `forge.ForgeData` (Rezepte aus `items.json.gz`, NEU-REPO MIT) und `forge.ForgePlan` (Baum,
Bestand, Zeit mit Slots/Quick Forge, Schritte, mehrere Ziele) aus SkyGlass; `ForgePlanTest` 6/6.

## Phase 2 – Forge-Daten wie die Shard-Daten ✔ (30.11.2026)

Gebaut: `forge.ForgeItem`, `Group` (+ `data/groups.json`, Regeln auf der ID), `ForgeCatalog` (Forge-Rezepte und ihre Bäume, „wird
gebraucht für“, Tiefe, Aliase aus `data/aliases.json`), `ForgeDb` (Hintergrund), `ForgeQuery` (Suche Name/ID/Alias/Initialen,
Filter Gruppe/Art/Favoriten, Sortierung Name/Zeit/Schritte), `ItemLooks` (Bilddaten aus `sbrepo_items.tsv.gz`, SkyblockRepo MIT),
`LegacyItems` (1.8-Material → heutiges Item, aus SkyGlass), Widget `ui.widget.ItemIcon`. `ForgeCatalogTest` 5/5 (Gruppen für 21
Items, Suche „dr-x655“/„DRX655“/„divan drill“, Filter, Seltenheit), mit `ForgePlanTest` 11/11 grün. ItemIcon nicht im Spiel gesehen.

Plan war:

- `ForgeItem` (ID, Name, Seltenheit, Material/Textur für das Bild, Rezept, Gruppe), `Recipe` (Art FORGE/CRAFT/NPC, Zeit, Menge,
  Zutaten), `Group` (Bohrer, Spitzhacken, Rüstung, Accessoires, Refined, Platten/Teile, Gemstones, Kristalle, Treibstoff, Pets,
  Sonstiges – aus Rezeptbaum + Namen, Regeln in Daten, nicht im Code verstreut).
- `ForgeDb` (Laden im Hintergrund beim ersten Bedarf, Zustand LOADING/READY/FAILED – wie `ShardDb`), `ForgeQuery` (Suche
  unscharf über Namen und Aliase, Filter Art/Gruppe/„nur Forge“/„kann ich jetzt“, Sortierung Name/Zeit/Tiefe), `UsedIn`
  (umgekehrte Rezepte: wofür wird Refined Titanium gebraucht), `ItemAlias` („DR-X655“ = Titanium Drill DR-X655, „divan drill“).
- Item-Bilder: Item-Liste mit Material/Textur (SkyblockRepo, MIT, wie SkyGlass `sbrepo_items.tsv.gz`) + Widget `ItemIcon`
  (wie `ShardIcon`: Kopf/Item, Kachel solange die Skin lädt).
- Tests: Laden, Gruppen stimmen für 20 bekannte Items, Suche („refined", „dr-x", Tippfehler), UsedIn (Refined Mithril → Mithril
  Plate …), keine Zyklen beim Auflösen.

## Phase 3 – Seiten Items und Item ✔ (30.11.2026)

Gebaut: `gui.page.ItemsPage` (Karten/Liste, Suche, Sortierung Name/Zeit/Schritte, Filter Forge/Crafting/Materialien,
Favoriten, Gruppen), `ItemGrid`, `ItemRow`, `ItemPage` (Bild, Seltenheit/Gruppe/Art, Rezept mit klickbaren Zutaten und Coins,
„Der ganze Baum“ mit Rohstoffen und Zeiten, „Wird gebraucht für“), `ForgeFmt`; Seitenleiste „Items“ (`DashboardPage.ITEMS/ITEM`).
Kompiliert; nicht im Spiel gesehen (Installation erst ab Phase 6, siehe dort). „Als Ziel“ kommt mit dem Planer (Phase 4/5).

Plan war:

- `ItemsPage` (Raster/Liste wie `ShardsPage`, Filter-Chips, Suche, virtuelle Liste), `ItemPage` (wie `ShardPage`: Bild, Name,
  Rezept als Karte, Forge-Zeit, Teile-Baum klein, „Wird gebraucht für“, Knopf „Als Ziel“). `ItemGrid`, `ItemRow`.
- Suche oben findet Items (wie Shards heute). Galerie zeigt die neuen Bausteine.

## Phase 4 – Planer-Kern ✔ (30.11.2026)

Gebaut (Paket `forgeplan`, ohne Minecraft): `ForgeGoal` (Item + Menge, Pause, HUD), `ForgeProfile` (Ziele in Reihenfolge = Vorrang,
Teile „ganz lassen“, Slots 1–7 (Standard 2), Quick Forge, „aus dem Spiel“, JSON tolerant), `ForgeTemplates` (8 Vorlagen: Maxed
mining gear, Divan's Drill, DR-X655, Gemstone-Bohrer, Titanium-Accessoires, Refined-Vorrat, Mithril Plates, Glacite-Ausrüstung),
`ForgePlanner` (ein Plan über alle aktiven Ziele, Fortschritt je Ziel, **nächste Schritte** FORGE_NOW → CRAFT_NOW → COLLECT → COINS,
DONE erst, wenn die Ziel-Items da sind; `describe` für den Assistenten), `ForgePlanResult`, `ForgeActions` (Forge gestartet,
abgeholt, gecraftet), `config.ForgePlanStore` (`config/skyforge/forgeplans/`, wie PlanStore). `ForgePlannerTest` 10 Fälle, alle 21
Forge-Tests grün. Gefunden und behoben: der Kern meldete „fertig“, sobald alle Rohstoffe da waren, auch mit Forging offen.

Plan war:

- `planner`: `Goal` (Item + Menge, Pause, Priorität), `PlanProfile` (Ziel-Sets wie heute), `Templates` (Maxed Mining Gear:
  Divan's Drill, Gemstone Gauntlet, Divan-Rüstung; Titanium-Bohrer-Weg; Refined-Materialien-Vorrat; Mithril-Plate-Vorrat),
  `Planner` (ForgePlan über alle aktiven Ziele, Teile „ganz lassen“, Zwischenstufen aus dem Bestand), `PlanResult`, `Actions`
  (forgeStarted, collected, crafted). Speicher wie `PlanStore`. Tests (`PlannerTest`).

## Phase 5 – Planer-Seite ✔ (30.11.2026)

Gebaut: `gui/page/ForgePlannerPage` (links Plan-Profil mit Menü – neu, kopieren, umbenennen, löschen – und Ziel-Karten mit Bild,
Fortschritt und Menü: Menge, Item öffnen, HUD, Pause, hoch/runter, löschen; „Add goal“ mit Item-Suche (Name, ID, Alias, Menge
dahinter) und den 8 Vorlagen; ohne Ziel drei Start-Vorlagen). Rechts die Tabs Overview (Zeit mit Slots/Quick Forge, Fortschritt,
eine Slot-Zeit, längste Kette, Warnungen; nächste Schritte mit „Done“; Slots und Quick Forge als Stepper), Tree (`ForgeTree`:
aufklappen, Item öffnen, „Keep whole“/„Break down“), Materials (Rohstoffe und Teile habe/brauche, Klick setzt den Bestand von Hand)
und Steps (jeder Forge-/Craft-Lauf von unten nach oben, „Done“). `config.ForgeStockStore` (Bestand von Hand, `forgestock.json`, bis
Phase 7 ihn liest), `gui.ForgePlanCache` (rechnet nur bei Änderung). Item-Seite: „Add to plan“. Nichts im Spiel gesehen.

Plan war:

- `PlannerPage` wie heute (Ziele, Fortschritt, Hinzufügen-Dialog mit Item-Suche), `PlanTree` mit Forge-Baum (Knoten: Bild, Name,
  habe/brauche, Forge/Craft, Zeit; zuklappen; „ganz lassen“), Rohstoffliste habe/brauche, Teile, Schritte, Zeit (gesamt, Kette,
  mit Slots), Slots/Quick Forge einstellbar (bis das Spiel sie liefert).

## Phase 6 – Home, Seitenleiste, Shard-Teil raus (erste spielbare Version) ✔ (30.11.2026)

Gebaut: Seitenleiste Home, Items, Planner, Forge, Materials, Tasks, Profile, HUD (Forge, Materials, Tasks, Profile, HUD zeigen
„on its way“ bis zu ihrer Phase; Einfach-Modus: Home, Items, Planner, Tasks). Neue `HomePage` (Plan mit Fortschritt und Zeit, die
nächsten drei Schritte, Forge-Slots, „From the game“; leer: „Pick a goal“ mit drei Vorlagen). Rechte Spalte `ForgeAssistantPanel`
(„SkyForge AI“: Plan in Sätzen, nächste drei Schritte, Knopf zum Planer; der Chat folgt in 14–16). Suche oben und `/skyforge item`
finden Forge-Items. Shard-Teil komplett raus (Pakete `data`, `fusion`, `fusionhelp`, `hunt`, `guide`, `planner`, `read`, `hud`,
`assistant`, `gui.hud/fusion/guide`, Shard-Seiten, Selbsttest, Soak, AutoTest, Cloud/Modell-Laufzeit, Shard-Daten und -Tests).
Tasten: Dashboard **N** (nicht L: das sind in Minecraft die Fortschritte), Dump **Strg+Shift+F**; kein HUD, keine Cloud, kein
Netzwerk – nichts stört SkyAttribute in derselben Instanz. Eigenes Amboss-Logo (`tools/MakeForgeArt.java` → `art/logo.png` →
`tools/MakeLogo.java`). 29 Tests grün. Installiert in Nebula und Nebula(1).

Plan war:

- Seitenleiste mit Home, Items, Planner, Forge, Materials, Tasks, Profile, HUD, Settings – Aufbau genau wie SkyAttribute.
- `HomePage`: aktiver Plan (Fortschritt, Zeit bis fertig), die nächsten drei Aufgaben, Forge-Slots auf einen Blick, zuletzt
  Gelesenes. Leer: „Wähle ein Ziel“ mit drei Vorlagen.
- Shard-Pakete und -Seiten entfernen (`data` Shards, `fusion`, `fusionhelp`, `hunt`, `guide`, Shard-Leser), Tests mit.
- Logo/Icon SkyForge (`tools/MakeLogo.java`; Bild vom Besitzer über `art/`, sonst ein eigenes Amboss-Logo).
- **Tasten und Doppelungen**: SkyForge ist eine Kopie und hat dieselbe Taste K, dieselbe Dump-Taste, dieselbe HUD-Karte und
  denselben Cloud-Dienst wie SkyAttribute. Vor der ersten Installation: eigene Tasten (Dashboard L, Dump Strg+Shift+F),
  eigene HUD-ID, Cloud aus, bis Phase 17 entschieden ist – sonst stören sich beide Mods in derselben Instanz.
- **Installieren zum Prüfen** in Nebula und Nebula(1).

## Phase 7 – Bestand lesen, Seite Materials ✔ (30.11.2026)

Gebaut: `stock.StockBook` (Bestand eines SkyBlock-Profils je Quelle: Säcke, Inventar, Ender-Chest-Seiten, Rucksäcke, Vault, Truhen;
Zeit des Lesens und je Item die letzte Änderung; „von Hand“ gilt, bis das Spiel bei dem Item eine Änderung zeigt; JSON),
`stock.StockText` (Sack-Lore „Stored: …/…“, Edelsteine je Qualität, Hover-Zeilen der „[Sacks]“-Nachricht, Profil aus der Tab-Liste,
Lager-Titel – Läden und die Forge nie), `read.StockReader` (nur in SkyBlock: Inventar jede Sekunde ohne offenes Menü, Sack-Menüs, Lager
nach 3 ruhigen Ticks, Truhen über den zuletzt angeklickten Block, „[Sacks]“-Nachricht; Unbekanntes einmal nach `learn/`), `read.Learn`
(aus SkyAttribute). `config.ForgeStockStore` jetzt je Profil (`config/skyforge/stock/<profil>.json`, `index.json`, alte
`forgestock.json` wird zu „von Hand“ übernommen), speichert höchstens alle 5 s und beim Beenden. Neue `MaterialsPage` (für den Plan:
habe/brauche, wo, wann gesehen, von Hand setzen / „Use what the game shows“, Item öffnen; ohne Plan: was gesehen wurde; „Where
SkyForge looked“ mit Vergessen). Home zeigt, was gelesen wurde. Tests `StockBookTest` (4), `StockTextTest` (6), 39 grün. **Nicht
gebaut:** Demo-Menüs (Besitzer testet auf Hypixel) und die Forge-Ausgaben im Inventar als eigene Quelle (zählen schon als Inventar).
Annahmen (auf Hypixel nicht gesehen): Formate wie in SkyGlass gelesen („Stored:“, „[Sacks]“-Hover), Lager-Titel wie SkyAttribute.

Plan war:

- `read`: Sacks (Menü „Sack of Sacks“/einzelne Sacks + Chatzeile „[Sacks] +N“ mit Hover), Inventar, Ender Chest, Rucksäcke,
  Truhen auf der eigenen Insel (`StorageKey` wie heute; Läden nie), Forge-Ausgaben im Inventar. `StockStore` je SkyBlock-Profil,
  Herkunft und Zeit je Wert. Learn-Ordner, Demo-Menüs.
- `MaterialsPage` (wie My Shards): alles, was für die Ziele zählt – habe/brauche, woher, zuletzt gesehen; von Hand korrigieren.

## Phase 8 – Forge-Menü und HotM lesen ✔ (30.11.2026)

Gebaut: `slots.ForgeText` (Dauer „2d 4h“/„1h 2m 3s“/„1:02:05“; Tab-Widget „Forges:“ – Kopf belegt im SkyHanni-REPO, Zeilen
„1) Item: 3h 4m“/„Ready“/„EMPTY“/„LOCKED“ angenommen; Forge-Menü-Items mit „Time Remaining“/„Click to claim“/leer/gesperrt; Quick
Forge aus der HotM-Lore „… forge by 15.5%“, nicht freigeschaltet = 0), `slots.ForgeSlots` (je Slot Ende als Uhrzeit, überlebt
Neustarts; „Ready“ behält die bekannte Zeit; Minuten-Uhr wackelt nicht; Zahl der Slots ohne gesperrte; Quick Forge; JSON),
`config.ForgeSlotsStore` (`config/skyforge/forge/<profil>.json`, folgt dem Profil des Bestands), `read.ForgeReader` (Tab jede Sekunde,
Forge-Menü und HotM beim Öffnen; jedes Format beim ersten Sehen nach `learn/`). Der Plan nimmt Slots und Quick Forge aus dem Spiel,
solange „Use the game's values“ an ist (Planer › Overview › Forge; von Hand ändern schaltet es aus). Home zeigt jeden Slot mit Restzeit
oder „ready“. Tests `ForgeTextTest` (4), `ForgeSlotsTest` (3), 46 grün. **Nicht gebaut:** Forge-Chatzeilen (Format unbekannt; die
Tab-Zeile deckt gestartet/abgeholt ab) und `/skyforge demo forge`. **Annahmen** bis zu den ersten Learn-Dateien des Besitzers.

Plan war:

- Forge-Menü („The Forge“): je Slot leer/läuft (Item, Restzeit)/fertig; Forge-Chatzeilen (gestartet/abgeholt); HotM: Anzahl
  Slots (Forge-Perk), Quick Forge-Stufe. `slots.ForgeSlots` (Ende als Uhrzeit, überlebt Neustarts), je Profil. Demo
  `/skyforge demo forge`. Tests mit echten Zeilen, sobald Learn-Dateien da sind (Annahmen markieren).

## Phase 9 – Forge-Seite und Scheduler ✔ (30.11.2026)

Gebaut: `forgeplan.ForgeScheduler` (spielt die Forge in der Zeit durch: laufende Slots geben ihr Teil am Ende ab, fertige sofort;
was schon in der Forge liegt, zählt gegen die Läufe samt ihrer Unterteile; Craften sofort, sobald die Zutaten da sind; freie Slots
bekommen das Teil mit der längsten Kette; zwei Arten: mit dem Bestand – hält an fehlenden Rohstoffen und sagt welche – und als ob alle
Rohstoffe da wären; höchstens 6000 Läufe). `gui.ForgeScheduleCache` (neu nur bei Plan-, Slot- oder Minutenwechsel). Neue `ForgePage`:
Slots live mit Restzeit, Fortschritt und „ready“; „Start now“ (Slot, Teil, fertig um, warum); „When is everything done“ (mit Bestand
/ wenn alles da ist); Zeitleiste der nächsten Tage je Slot (`ForgeTimeline`, höchstens eine Woche, Hover nennt Teil und Zeiten).
Home und die Spalte „SkyForge AI“ sagen, was jetzt in welchen Slot gehört und wann alles fertig ist. `ForgeSchedulerTest` (5), 51 grün.

Plan war:

- `forge.Scheduler`: welche Teile in welcher Reihenfolge in welche Slots, damit das Ziel am frühesten fertig ist (längste Kette
  zuerst, Slots nie leer, solange Zutaten da sind); „wenn du jetzt X startest, ist alles am Y fertig“.
- `ForgePage`: Slots live (Restzeit, fertig), Zeitleiste der nächsten Tage (Balken je Slot), „jetzt starten“-Vorschläge.

## Phase 10 – Automatische Aufgaben (Tasks) ✔ (30.11.2026)

Gebaut (Paket `tasks`, ohne Minecraft): `TaskEngine` (Aufgaben von selbst, nach Wirkung sortiert: fertigen Slot abholen → jetzt
starten (aus dem Scheduler, längste Kette zuerst) → craften, worauf ein Forge-Lauf wartet („Then Refined Mithril can go into the
forge.“) → Rohstoffe sammeln (worauf die längste Forge wartet; Ort und „~2h at your pace“) → Coins (Ironman: NPC/Bank) → was später
fertig wird; Tagesplan der nächsten 24 h), `Places` (Ort je Material: Dwarven Mines, Crystal Hollows, Glacite Tunnels, Deep
Caverns …), `RateMeter` (Tempo je Material: nur Zuwachs, Pausen über 10 min beginnen neu), `TodoList` (eigene Aufgaben: Häkchen,
täglich, Priorität, Reihenfolge). `config.TodoStore` (todos.json), `gui.TasksCache`, `read.Reminder` (Titel „Forge ready“, wenn ein
Slot im Spiel fertig wird – keine Chatzeile, abschaltbar, nicht beim Start für schon fertige). Neue `TasksPage` (Now, The next 24
hours, My tasks, Later, Reminder). Home („Next“) und die Spalte „SkyForge AI“ zeigen die ersten drei Aufgaben. `TasksTest` (11), 62
grün. HUD folgt in Phase 11.

Plan war:

- `tasks`: Regel-Motor ohne Minecraft, der aus Plan, Bestand, Slots, Uhrzeit und Insel **von selbst Aufgaben erzeugt**, sortiert
  nach Wirkung auf die Fertig-Zeit:
  - „Slot 2 frei – Refined Mithril starten (Zutaten da)“, „Mithril Plate fertig – abholen“ (mit Zeitpunkt),
  - „12.400 Mithril sammeln – Dwarven Mines“ (mit Rate: „~1 h 40 bei deinem Tempo“),
  - „Enchanted Mithril craften (160×) – dann Refined Mithril starten“,
  - „Coins: 50 M fehlen für Divan's Drill“ (Ironman: nur NPC-Wege).
- Tagesplan („Plan für heute“): wann welche Slots frei werden, was dann rein soll; Erinnerung als Titel, wenn ein Slot fertig ist.
- Eigene Aufgaben (aus SkyGlass' Todos): Text, Häkchen, täglich zurücksetzen, Reihenfolge, Priorität.
- `TasksPage`, Aufgaben auf Home und im HUD. Tests (`TasksTest`) mit vielen Szenarien.

## Phase 11 – HUD ✔ (30.11.2026)

Gebaut: `hud.ForgeHud` (ohne Minecraft, getestet: Zeilen je Slot mit Teil, Restzeit oder „ready“, Balken; Kopf „1 ready“ / „next in
2h“; nächste Aufgabe; Rohstoffe, die auf dieser Insel liegen), `hud.HudPlacement` (aus SkyAttribute), `gui.hud.HudState` (neu nur bei
Änderung oder alle 30 s), `HudCard`, `HudRenderer` (eigene ID `skyforge:forge_hud`, nur in SkyBlock, Standard nur auf den Mining-Inseln,
nicht bei F1/F3, Menüs nach Einstellung), `HudEditScreen` (ziehen, R zurücksetzen). Insel aus der Tab-Liste („Area:“,
`StockText.area`, `Places.inArea/miningArea`). Neue `HudPage` (Vorschau live/Beispiel mit Zeichenzeit, wann/wo, Ort und Aussehen, was
es zeigt). Titel „FORGE READY“ jetzt auto/an/aus (`Settings.forgeTitle`; auto = nur, wenn die Karte nicht im Bild ist), auch auf der
Tasks-Seite. `ForgeHudTest` (4), 66 grün.

Plan war:

- In der bestehenden HUD-Karte: Slots mit Restzeit, „fertig“, die nächste Aufgabe, fehlende Rohstoffe auf der passenden Insel.
  Titel „FORGE READY“ (auto/an/aus). Bearbeiten-Modus, Vorschau wie heute.

## Phase 12 – Führung zu den Rohstoffen ✔ (30.11.2026)

Gebaut: `sources.Sources` (Rohstoff → Insel und Bereiche: Mithril/Titanium → Rampart's Quarry, Upper Mines, Cliffside Veins, Royal
Mines, Lava Springs, Far Reserve und die Mithril Deposits; Glacite, Umber, Tungsten und Onyx/Aquamarine/Citrine/Peridot → Great Ice
Wall (Eingang der Glacite Tunnels); The Mist; Crystal Hollows: Jade Mithril Deposits, Amethyst Jungle, Amber Goblin Holdout,
Sapphire Precursor Remnants, Topaz Magma Fields, Ruby überall, Jasper nur Fairy Grotto ohne festen Ort; Hard Stone, Sludge Juice,
Treasurite; Deep Caverns: Diamond Reserve, Obsidian Sanctuary, Lapis Quarry, Pigmen's Den, Slimehill, Gunpowder Mines; Gold/Iron/Coal
im Hub). Edelstein-Zonen per Web-Suche geprüft (Wiki/Guides; Amber und Sapphire widersprechen sich in einer Quelle).
`sources.MineGraph` (Wege-Graphen der drei Mining-Inseln aus dem SkyHanni-REPO, MIT, Lizenz daneben; über SkyGlass; kürzester Weg
zum nächsten Punkt eines passenden Bereichs, Dijkstra). `gui.guide.GuideRuntime` (Taste **G** – J ist SkyAttributes Führung; Ziel =
von Hand gewählt (Materials › „Show the way“) oder die erste Sammel-Aufgabe; auf der falschen Insel „go to the Dwarven Mines
(/warp mines)“ als Text; höchstens einmal pro Sekunde neu), `GuideRender` + `Curve` (Linie 96 Blöcke voraus, Name/Bereich/Entfernung
am Ziel; mit Tiefe), `mixin.GameRendererMixin` wieder da. HUD: Zeile „➜ Mithril · Rampart's Quarry · 120 m“; mit Führung auch
außerhalb der Mining-Inseln. `SourcesTest` (3), 69 grün. **Nicht gebaut:** Wegsuche durch die geladene Welt (der Graph reicht bis in
den Bereich; das letzte Stück läuft man selbst).

Plan war:

- `sources`: Rohstoff → Insel/Bereich (Mithril → Dwarven Mines, Titanium, Gemstones je Bereich der Crystal Hollows, Glacite/Umber/
  Tungsten → Glacite Tunnels, Treasurite, Sludge Juice …), Weg dorthin mit der Wegsuche aus SkyGlass (wie `guide`). Taste J.

## Phase 13 – Forge-Helfer im Menü ✔ (30.11.2026)

Gebaut: `forgehelp.ForgeHelp` (ohne Minecraft, getestet: im Forge-Menü grüner Rahmen um fertige Slots „collect“, Akzent-Rahmen um den
freien Slot, den der Scheduler jetzt füllen will, mit dem Teil; in den Auswahl-Menüs der Forge (Titel mit „forge“, „process“,
„refine“, „casting“, „drill parts“ – nie „The Forge“ selbst, nie Läden) Akzent-Rahmen um das Rezept für jetzt, leiser Rahmen um
weitere startbare Teile des Plans; Panel-Zeilen, sonst die nächste Aufgabe). `gui.ForgeHelper` (Rahmen und Panel neben dem Menü,
höchstens viermal pro Sekunde neu), `gui.UnderTooltip` + `mixin.ScreenMixin` (aus SkyGlass: unter dem Tooltip zeichnen).
Einstellung `forgeHelper` (HUD-Seite). **Klickt nie:** der aus SkyAttribute kopierte Klick-Invoker (`slotClicked`) ist aus
`ContainerScreenAccessor` entfernt – SkyForge kann gar keinen Slot klicken. `ForgeHelpTest` (3), 72 grün. Annahme: Lore der
Forge-Slots wie in Phase 8, bis Learn-Dateien da sind.

Plan war:

- Im Forge-Menü zeigen, welches Rezept als Nächstes in welchen Slot gehört und ob die Zutaten da sind (Markierung, Panel).
  **Klickt nie**, wie der Fusion-Helfer.

## Phase 14 – Assistent: Regeln und Werkzeuge ✔ (30.11.2026)

Gebaut (Paket `assistant`, ohne Minecraft, eigener Code – nicht der Shard-Assistent): `Lang` (de/en nach Wörtern, sonst die Sprache
des Gesprächs; jeder Satz zweisprachig über `Lang.t`), `ItemFinder` (Item aus bis zu sechs Wörtern: Name, ID, Spieler-Wörter aus
`aliases.json`, Plural; kleine Wörter nie allein; Zahlen „3000“, „3.000“, „3,000“, „3k“, „1.5m“), `Nlu` (26 Absichten in fester
Reihenfolge: Änderungen vor Fragen), `Reply` (Text, Item-Chips, Tabelle, Balken, Knöpfe), `Changeset` (AddGoal, InsertGoal,
RemoveGoal, PauseGoal, SetStock, SetSlots, SetQuickForge, SwitchProfile, CreateProfile, TodoDone – jede gibt ihr Undo zurück),
`World` (was der Assistent sieht/ändern darf), `LocalAssistant` (Rezept, Item, verwendet in, Forge-Zeit, Stand, jetzt forgen, Slots,
was fehlt, Tagesplan, Aufgaben, Bestand; Änderungen nur als Vorschlag mit Apply/Cancel, „ja“/„nein“ geht auch; Undo bis 20 Schritte).
`gui.LiveWorld` (die Stores dahinter). Spalte „SkyForge AI“ hat jetzt ein Eingabefeld, drei Frage-Knöpfe und zeigt die letzte Antwort
mit Knöpfen (einfach; die volle Chat-Spalte ist Phase 16). `AssistantTest` (7 Tests, 120 Sätze de/en ohne Fehler) mit `MemoryWorld`.
79 Tests grün. Werkzeug-Namen wie im Plan sind Methoden von `LocalAssistant`; als eigene Werkzeug-Liste fürs Modell kommen sie in
Phase 15.

Plan war:

- `Tools` für die Forge: `search_items`, `item_info`, `recipe`, `used_in`, `plan_compute` (nächste Schritte, jetzt möglich, Dauer),
  `whats_missing`, `forge_now` (was jetzt in welchen Slot), `slots_info`, `day_plan`, `stock_info`, `add_goal`, `set_stock`,
  `set_slots`/`set_quick_forge`, `pause_goal`, `delete_goal`, `profile_*`, `task_done`. Änderungen nur per Changeset + Apply, Undo.
- `Nlu`/`Lexicon`/`ItemAlias` (Item-Namen unscharf, de/en), `Texts` (alle Sätze zweisprachig), `LocalAssistant` offline.
  `AssistantTest` mit 100+ Sätzen („was brauche ich für Divan's Drill“, „wie lange noch“, „was soll ich jetzt forgen“, „ich habe
  3000 Mithril“, „plane meinen Tag“).

## Phase 15 – Assistent: Modell ✔ (30.11.2026)

Gebaut: `assistant.llm` (LlmClient, HttpLlmClient, ConsentGate aus SkyAttribute, ohne CloudClient), `config.KeyStore`, `gui.ModelRuntime`
(Weg Local/Own key, Auto/Rules/Model, Prüfen, „Test“; Cloud erst Phase 17), `ModelAssistant` (Ablauf → Regeln, auch mehrere Wünsche
in einem Satz → Modell nur für Unverstandenes; Schritt 1 JSON mit bis zu 3 Werkzeugen oder Rückfrage, Schritt 2 erster Satz aus den
Fakten; Rückfall auf die Regeln), `ModelPlan` (22 Werkzeuge: recipe, item_info, used_in, forge_time, plan_status, forge_now,
slots_info, whats_missing, day_plan, tasks, stock_info, set_stock, add_goal, delete_goal, pause_goal, resume_goal, set_slots,
set_quick_forge, profile_create, profile_switch, task_done, help; Schema, Anleitung, Prüfung), `Playbook` (Vorlagen als Abläufe).
Spalte: „Thinking…“ im eigenen Thread, Abzeichen offline / local model / own key, „(model)“ an der Frage. Einstellungen: Reiter
„Assistant“ (Modus, Weg, Adresse, Modell, eigener Schlüssel mit Einwilligung, „Test“, was hinausgeht), im Einfach-Modus eine Zeile.
`ModelAssistantTest` (9) mit Fixtures, 88 grün. docs/ASSISTANT.md. **Keine Messreihe:** kein Ollama auf dem PC.
**SkyAttribute (Wunsch des Besitzers, ab jetzt jede neue Funktion auch dort):** rc.6 mit getipptem ja/nein/rückgängig.

Plan war:

- `ModelAssistant`-Anleitung für die Forge (kurz, mit Werkzeugen), `ModelPlan`-Prüfung, `Playbook` (typische Abläufe:
  „Maxed Mining Gear“, „Divan's Drill so schnell wie möglich“), `ModelBench`-Sätze und Fixtures, Messreihe in docs/ASSISTANT.md.

## Phase 16 – Assistent-Spalte „SkyForge AI“ ✔ (30.11.2026)

Gebaut: `gui.ForgeAssistantPanel` als Chat wie in SkyAttribute: Kopf mit Weg und Modell („Online · Claude Sonnet 5.5“, „Local · …“,
„Offline · rules“, `ModelNames` aus SkyAttribute) und „New chat“; Begrüßung mit dem Stand der Forge (fertig/frei/nächster in …), drei
Tipps aus den Aufgaben und drei Frage-Knöpfen; Blasen (eigene rechts, Antworten links) mit Text, Tabellenzeilen, Balken, Item-Chips mit
Bild (Klick öffnet das Item) und Knöpfen als Pillen; „Thinking…“ im eigenen Thread; Scrollen mit dem Mausrad, Neuestes unten; der Verlauf
bleibt, solange das Spiel läuft; einmal die Frage, ob das Online-Modell helfen darf (Text aus PRIVACY.md). Neu im Assistenten: Vorschläge
als eigene Aufgaben – „Add as my tasks“ unter Tagesplan und Aufgaben, Absicht `ADD_TASKS`, Werkzeug `add_tasks`, Änderung `AddTodos`
(Apply, Undo, keine Dopplung). 90 Tests grün.

## Phase 17 (vorgezogen, Entscheidung des Besitzers 30.11.2026) – Cloud mit Claude

„Alles auf mein Claude API Key nun für alle“: der Cloud-Dienst (seit 30.11.2026 eigener Ordner `../SkyGlass-Cloud`, früher `SkyAttribute/cloud`) fragt jetzt **Claude Sonnet 5.5**
über Anthropics offizielles SDK (`src/claude.js`, JSON nach Anleitung – Anthropic lehnt das Plan-Schema als „too complex“ ab, die Mod prüft jeden Plan –, Anleitung im Zwischenspeicher, effort low, Server-Rückfall
bei Ablehnung), für **beide Mods** (`"app":"skyforge"` mit eigener Anleitung `src/prompt-skyforge.json`, erzeugt von
`CloudPromptTest` nach `build/cloud/`). Grenzen 50 / 100 / 2000 je Installation / Adresse / Tag. Der Schlüssel liegt nur als Geheimnis
`ANTHROPIC_KEY` im Dienst, nie in einer Jar. SkyForge: `assistant.llm.CloudClient`, `gui.CloudRuntime`, `config.CloudConfig` aus
SkyAttribute, Weg CLOUD in `ModelRuntime` (Auto: lokales Modell, eigener Schlüssel, sonst online), Standard „Online (Claude)“, Schalter
„Online model“, Einwilligung im Chat, neue PRIVACY.md. Gebaut mit derselben Cloud-Adresse wie SkyAttribute. **Ausrollen: Besitzer**
(Befehle in SkyAttribute/docs/CLOUD-SETUP.md, Abschnitt „Seit 30.11.2026“). Dienst-Tests 51 grün.

Plan war (Phase 16):

- Wie heute, abgestimmt: Begrüßung mit dem Stand der Slots, „3 Tipps“ aus den Aufgaben, Karten mit Item-Bildern, Knöpfe
  „Plane meinen Tag“, „Was jetzt forgen?“, „Was fehlt?“; die KI schlägt Aufgaben vor und legt sie mit Apply an.

## Phase 17 – Cloud

- „SkyForge Cloud“: eigener Dienst oder derselbe wie SkyAttribute mit eigenem Pfad (**Besitzer entscheidet**), Einwilligung,
  Tagesgrenzen, Probe, cloudCheck/cloudBench für die Forge-Sätze.

## Phase 18 – Einfach-Modus, Settings, Profile

- Erster Start in drei Schritten (Ziel wählen, Slots/Quick Forge, Bestand lesen lassen), Einfach-Modus, Settings ≤ 10 Schalter
  im Einfach-Modus, Themes, Profile (Ziel-Sets) poliert.

## Phase 19 – Selbsttest

- `runAutotest`-Tour über alle Seiten, Dialoge, HUD, Assistent; Bilder, Bericht, 0 Fehler; Dauerlauf; letzte Shard-Reste raus.

## Phase 20 – Doku und SkyForge 1.0 RC

- README, CHANGELOG, THIRD_PARTY (NEU-REPO, SkyblockRepo, SkyHanni-REPO), PRIVACY, TESTEN, Hypixel-Prüfliste; 1.0.0-rc.1.

## Phase 21 – Forge-Planer aus SkyGlass heraus

- In SkyGlass `planner/DashboardScreen` (Tab Forge), `ForgePlan` und den Forge-Teil von `PlannerStore` entfernen; `ForgeData` und
  `Stock` bleiben (Rezept-Panel, Profit-Tracker). Wo SkyGlass auf den Planer zeigte: „In SkyForge öffnen“, wenn installiert.

## Phase 22 – SkyAttribute und SkyForge in SkyGlass einhängen

- **Weg (Besitzer entscheidet vorher):** (a) SkyGlass erkennt die installierten Mods und zeigt sie als Kategorien in seiner
  Seitenleiste (öffnet ihr Dashboard, gemeinsamer Glas-Look über eine kleine API), oder (b) beide stecken in der SkyGlass-Jar
  (Jar-in-Jar) und erscheinen dort fest. Gemeinsame Profile/Theme-Farben, eine Taste, ein Updater.
