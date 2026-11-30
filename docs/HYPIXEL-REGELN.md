# Hypixel-Regeln: was im Spiel etwas auslöst

Grundsatz: SkyForge zeigt und rechnet. Die Mod klickt nie von selbst, wiederholt keinen Klick, bewegt nicht, zielt nicht und schickt
keine Pakete außer denen, die Minecraft für eine Eingabe des Spielers ohnehin schickt. Stand 0.16.0 (30.11.2026).

## Alles, was auf eine Taste oder einen Klick hin im Spiel wirkt

| Auslöser | Was passiert | Grenze im Code |
|---|---|---|
| Taste N | Dashboard auf/zu | nur Bildschirm |
| Taste G | Führung an/aus: nur Linie, Text am Ziel, HUD-Zeile | `GuideRuntime`: keine Bewegung, kein Zielen, kein Klick |
| Forge-Menü / Auswahl-Menü offen | Rahmen auf Slots, Panel daneben | `ForgeHelper`: nur zeichnen; es gibt keinen Klick-Weg im Code |
| Strg+Shift+F | Menü-Dump in eine Datei | nur lesen |
| `/skyforge …`, `/skyf …` | Dashboard, Item-Seite, Mitschnitt, Dump | nur lesen und anzeigen |
| Tab-Liste „Forges:“, Forge-Menü und HotM öffnen | Slots, Restzeit und Quick Forge werden **gelesen** | `ForgeReader`: kein Klick |
| Slot wird fertig | kurzer **Titel** im Spiel („Forge ready“), keine Chatzeile | `Reminder`: nur anzeigen, auto/an/aus |
| HUD-Karte | Slots, nächste Aufgabe, Rohstoffe der Insel | `HudRenderer`: nur zeichnen |
| Menü öffnen (Sack, Ender Chest, Rucksack, Vault, Truhe), Inventar, „[Sacks]“-Nachricht | der Bestand wird **gelesen** | `StockReader`: kein Klick, kein Befehl, nur in SkyBlock |

## Netzwerk

Nur der Assistent, nur wenn ein Modell eingerichtet ist und die Regeln einen Satz nicht verstehen: an Ollama auf diesem PC an den Anbieter des eigenen Schlüssels (nach Einwilligung für genau
diese Adresse) oder an den Online-Dienst des Autors (Claude; nach der Einwilligung im Chat). Gesendet: der Satz, Zielnamen, Zahl der Slots.

## Später (eigene Phasen, jeweils hier eintragen)


## Nicht gebaut

Kein Auto-Klicken, kein Halten-und-Wiederholen, keine Makros, kein Bewegen oder Drehen der Kamera, keine Pakete von sich aus.
