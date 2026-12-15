# Changelog

## Next

- **A new, clearer dashboard:** the side bar is gone. Every page is now a tab with its name right under the header - always all of them,
  also without expert mode. Home starts with the one thing to do now in big letters and the button that does it (collect from the forge, start a part, gather),
  below it the tiles and what comes after that.
- **Everything one step away:** `Ctrl+K` (or `Ctrl+F`) opens the search, which is wide now and finds pages as well as items: arrow keys
  choose, Enter opens; before you type it lists every page. `Ctrl+1` to `Ctrl+9` open the tabs. The setting "Sidebar labels" is gone with
  the side bar.
- **Also builds for Minecraft 26.4** (`gradlew build -Pmc=26.4`), from the same code as 26.2 and 26.3: what is called differently there is in `src/mc26.4/rules.txt`, the few other
  places carry a mark (`#mc26.4`, `#mc<26.4`; the marks are explained in `build.gradle`). Everything is as before, the forge helper still lies under the tooltip. Tested without the game.

## 0.16.8 (2026-11-30) - knows much more

- **SkyGlass AI can ask SkyForge** (inside SkyGlass): when you ask SkyGlass AI about anything forged, Claude asks SkyForge one sentence
  and gets the worked-out plan back - every raw material with what you have and what is missing, every forge and craft step, the time
  with your slots and Quick Forge. A goal is only proposed there; you apply it in SkyGlass with "Apply in SkyForge" (and can undo it).
  The model can neither apply nor undo. No network in SkyForge for this - the rules answer.
- **No daily limit, a smarter AI:** the limit of questions a day is gone; free questions are answered by Claude Opus 5.5, which thinks
  them through (an answer can take up to about three minutes).
- **Asks the web for everything else:** a question that is no command for SkyForge - any item, any part of SkyBlock, also with typos
  ("wie bekomm ich terminatr") - goes to the same AI as SkyGlass AI: Claude searches the web thoroughly, reads the wiki pages and
  knows every SkyBlock item from Hypixel's own list. No more "I cannot help"; the sources stand under the answer. A plan it gives can become your tasks with one Apply.

## 0.16.7 (2026-11-30) – settings: search, changed, reset

- Search settings: one search field at the top of the settings finds every setting of every tab by its name, its note, its page
  or its group ("hud", "title", "claude" …). The results are the real controls - they act at once, so you see the effect right away.
- "Changed": shows only what differs from the start. Each changed setting has a ↺ button back to the start, and "Reset all"
  (with a question first) puts every one of them back. Your plans and data are never touched.
- For SkyGlass: every setting it shows now also tells its start value, so SkyGlass can offer the same reset.

## 0.16.6 (2026-11-30) – real app icons

- Every page has a real app icon now, drawn in SkyGlass's style (a rounded square with a colour gradient, a white symbol with a
  soft shadow and a fine gloss) - in the sidebar and on the home tiles. They are drawn in 1024 x 1024 (docs/brand/app-icons/) and
  come in two sharp sizes, so they stay crisp at every GUI scale.
- The logo comes in a third, larger size for high GUI scales, and the mod icon in the mod list is 512 x 512 now.

## 0.16.5 (2026-11-30) – a modern chat

- Your chats: the clock at the top of SkyForge AI lists your saved chats (title or first question, how long ago); one click opens
  one, and new messages go on in it.
- Wide chat: the corners button lets the chat take the whole room of the page, in a readable middle column; once more and the
  page is back.
- Every answer shows its time underneath, and a small copy button next to it copies the whole answer.
- Three suggestions ("What now?", "Plan my day", "What is missing?") stay above the input once the chat has started, and a
  send button sits next to it.

## 0.16.4 (2026-11-30) – a real dashboard

- Home is a dashboard now: a row of tiles - Plan (how far, how long), Forge (ready, running, next in …), Tasks (how many, the first) and Materials (what was read, when). Every tile opens its page; below them the cards as before.
- The sidebar is grouped like SkyGlass's settings (Overview · Forge · Collection · More): every page has its own app icon, a coloured square with a white
  symbol; with labels shown, the group names stand above, narrow there is a thin line between the groups.
- The plan button at the top shows your own skin's face in a round frame (like SkyGlass).
- Settings changed in SkyGlass are saved once you stop moving a slider (not on every step).

## 0.16.3 (2026-11-30) – one look with SkyGlass

- With SkyGlass installed, SkyForge takes its look from SkyGlass: accent colour, glass density and tint, and the effects level
  (Off / Minimal / Full). Change them in SkyGlass and SkyForge follows within a quarter of a second - dashboard and HUD card. The own
  look settings are hidden then (the page says where they are now).
- SkyForge's settings can be shown and changed inside SkyGlass (AI Tools › SkyForge), in SkyGlass's style; changes are saved at once.
  (The SkyGlass side comes with the next SkyGlass build.)
- Without SkyGlass nothing changes.

## 0.16.2 (2026-11-30) – only Claude

- Everyone uses Claude now: the choice between a model on your PC, your own key and online is gone. One switch "Claude" (on = you
  allow the online questions); off or without the service, the rules answer as before. Old settings are moved to Claude by themselves.
- Start of the big redesign (both mods alike, in SkyGlass's style): plan in docs/REDESIGN.md.

## 0.16.1 (2026-11-30) – chats are saved

- Every SkyForge AI chat is saved (`config/skyforge/chats/`, one file per chat, in the format SkyGlass and SkyAttribute share), so it
  survives a restart: the last chat comes back if it is from the last 24 hours. "New chat" starts a new file; the old one stays.
  Saved are your questions, the answers as text and the item pictures - not the buttons.
- SkyForge also comes inside SkyGlass (AI Tools) and opens from there; SkyGlass AI shows your SkyForge chats (read only).

## 0.16.0 (2026-11-30) – SkyForge AI, the chat – now with Claude

- The SkyForge AI column is a real chat: a greeting with your forge (ready, free, next in …) and three tips, your questions and the
  answers as bubbles, item pictures to click, buttons, "Thinking…", scrolling, "New chat".
- The online model is Claude (Sonnet 5.5), through the author's service – nothing to set up. It is asked only when the rules do not
  understand a sentence, and only after you allowed it once (the chat asks). Every number still comes from SkyForge.
- "Add as my tasks": the next things to do become your own tasks with one Apply (and can be undone).

## 0.15.0 (2026-11-30) – SkyForge AI with a model

- SkyForge AI can use a language model: on this PC (Ollama) or a provider with your own key (Settings › Assistant). The rules still
  answer everything they know at once; only what they do not understand goes to the model, which picks SkyForge's tools – every number
  comes from SkyForge, every change still needs Apply.
- Several wishes in one sentence: "add Divan's Drill and plan my day".
- Typical flows: "maxed mining gear as fast as possible", "plane mir Divan's Drill".
- The column shows "Thinking…" while a model answers, and who answers (offline / local model / own key).

## 0.14.0 (2026-11-30) – SkyForge AI answers (offline)

- Type into the SkyForge AI column, in English or German: "what should I forge now", "was fehlt", "how long does Refined Mithril
  take", "was brauche ich für Divan's Drill", "plan my day", "wie lange noch", "what uses Refined Diamond".
- Tell it things: "I have 3000 mithril", "add 5 Mithril Plates", "ich habe 4 Slots", "quick forge 20%", "pause Divan's Drill",
  "neuer Plan Gemstones". Every change is shown first and only happens after Apply – and can be undone.
- Works without the internet and without a model; item names are understood loosely ("dr-x655", "refined ti", "mithril plates").

## 0.13.0 (2026-11-30) – Help in the forge menu

- In the forge: a green frame on every slot that is ready to collect, an accent frame on the free slot to fill now with the part
  that goes in, and a small panel beside the menu with what to do.
- When you pick a recipe: the one to start now is framed, other parts of your plan that could start get a soft frame.
- It only shows – SkyForge cannot click a slot at all. Can be turned off on the HUD page.

## 0.12.0 (2026-11-30) – The way to your materials

- Press G: a line in the game leads to where the next raw material your plan needs is mined – the nearest matching area of the
  Dwarven Mines, the Crystal Hollows or the Deep Caverns, with name and distance at the goal. On another island it says where to go.
- Every gemstone by its zone (Jade, Amethyst, Amber, Sapphire, Topaz, Ruby), glacite, umber and tungsten to the Glacite Tunnels' gate.
- "Show the way" for any material on the Materials page. The HUD shows the way in one line.
- It only shows the way – nothing moves, turns or clicks for you.

## 0.11.0 (2026-11-30) – The HUD

- A small forge card in the game: every slot with its part, time left or "ready", and a thin bar; the next task; the raw materials
  your plan needs that are found on the island you are on.
- Shown on the mining islands (or everywhere in SkyBlock, as you like). Move it right in the game picture, three sizes, opacity.
- The "FORGE READY" title is auto / on / off – auto shows it only while the card is not on screen. Never a chat line.
- The HUD page shows a live preview.

## 0.10.0 (2026-11-30) – Tasks that plan themselves

- A Tasks page: SkyForge makes your tasks from your plan, your stock and your forge – collect a ready slot, start what goes in now,
  craft what the forge waits on, collect the materials the longest forging needs (where, and how long at your pace), coins.
- The next 24 hours: when which slot is ready and what goes in then.
- Your own tasks: tick them, daily ones open again every day, priority and order.
- A short title in the game when a forge slot is ready (never a chat line; can be turned off).
- Home and SkyForge AI show the first three tasks.

## 0.9.0 (2026-11-30) – The forge page

- A Forge page: every slot live (time left, how far, ready), what to start now and in which slot, and a timeline of the next days.
- SkyForge plays your forge forward: the part with the longest chain goes in first and no slot stays empty while something can
  start. It says when everything is done – with what you have, and once every material is there.
- Home and the SkyForge AI column say what to put into which slot now and when your goals are done.

## 0.8.0 (2026-11-30) – SkyForge sees your forge

- Reads your forge slots from the tab list ("Forges") and the forge menu: what runs, when it is done (kept as a clock time, so it
  survives a restart), what is ready, which slots are free.
- Reads Quick Forge from the Heart of the Mountain. Your plan uses the game's slots and Quick Forge ("Use the game's values" in the
  planner; changing them by hand turns it off).
- Home lists every slot with its time left or "ready".

## 0.7.0 (2026-11-30) – SkyForge sees what you have

- Reads your stock by looking only: the inventory, every sack you open (and the [Sacks] messages in between), Ender Chest pages,
  backpacks, the vault and chests on your island. Shops and other menus are left alone. One stock per SkyBlock profile.
- A new Materials page: everything your goals need – have / need, where it lies, when it was last seen. Set a count by hand; the
  next change the game shows takes over again. Places SkyForge has read can be forgotten.
- Home shows what was read and when.

## 0.6.0 (2026-11-30) – The first version to play

- A new Home: your plan with progress and time left, the next three steps, your forge slots. Without a goal: pick one of three
  templates.
- The sidebar of a forge mod: Home, Items, Planner, Forge, Materials, Tasks, Profile, HUD (the last five are on their way).
- The right column "SkyForge AI" shows your plan in a few sentences and the next three steps; the chat comes later.
- The search on top and `/skyforge item <name>` find forge items.
- Own keys: **N** opens the dashboard, **Ctrl+Shift+F** dumps a menu. No HUD, no online service – it runs next to SkyAttribute
  without getting in its way.
- A new anvil logo. The attribute-shard part SkyForge was copied from is gone.

## 0.5.0 (2026-11-30) – The planner page

- The Planner page: plan profiles, goals as cards with progress and a menu (amount, pause, HUD, order, delete), "Add goal" with item
  search or a template.
- Overview: how long with your slots and Quick Forge, how far you are, the next steps with "Done".
- Tree: the whole recipe tree to fold open; keep a part whole when you get it elsewhere.
- Materials: raw materials and parts, have / need; click to say how many you have (read from the game later).
- Steps: every forge and craft run, bottom up. "Add to plan" on every item page.

## 0.4.0 (2026-11-30) – The planner core

- Goals (an item and how many), goal sets as profiles, parts you keep whole, forge slots and Quick Forge.
- Eight templates to start with: maxed mining gear, Divan's Drill, Titanium Drill DR-X655, the gemstone drill line, Titanium
  accessories, a refined stock, Mithril Plates, Glacite gear.
- The plan of all goals together: how far each goal is, how long it takes with your slots, and the next steps in the order they
  matter - into the forge now, craft now, collect, coins. Tested with real recipes.

## 0.3.0 (2026-11-30) – Items in the dashboard

- New page "Items" in the sidebar: every forge recipe as cards or a list, with search, order and filters.
- An item's own page: its picture, rarity and group, the recipe (each ingredient opens its own page), the whole tree summed up (raw
  materials, forge time in one slot and the longest chain), and what it is used for.

## 0.2.0 (2026-11-30) – The forge catalog

- Every forge recipe and everything in their trees, sorted into groups (drills, drill parts, armor, equipment, accessories, refined,
  gemstones, parts, tools, pets, materials), with what each is used for, how deep its tree goes, its rarity and its picture.
- Search by name, ID or the words players use ("dr-x655", "divan drill"), filters and order. Tested.

## 0.1.0 (2026-11-30) – SkyForge begins

- New mod SkyForge, built like SkyAttribute, for the forge. First step: the project and the forge core - every recipe of the item
  data, the planner (tree to the raw materials, what you have taken off, forge time with slots and Quick Forge, steps), tested.

## Before: SkyAttribute's history (the project SkyForge was copied from)

## 1.0.0-rc.5 (2026-11-29)

### Traps, as the game writes them (0.15)
- **HUNT line:** "HUNT - 4 of your Hunting Traps caught something!" now counts as 4 full traps – on the HUD ("Traps 5/5 · 4 full"), as
  "TRAP FULL", as the next step ("Collect 4 full traps") and on the Profile page. The line names no trap numbers, so the mod does not guess
  which ones; it reminds you that clicking that line in chat collects them. **The mod never clicks it.**
- **Tab widget "Shard Traps":** the real lines ("Trap 1: Empty") are read. A text the mod does not know no longer resets a full trap.
- **Collecting:** "You also picked up the trap …" counts one trap as collected.
- **Hunting Box lines:** "You sent 2 Piranha Shards to your Hunting Box." – when the same shards leave your inventory at that moment it is a
  move (your total stays the same); otherwise they are new, and with the pickup line they count as caught from a trap ("From traps" on the
  Profile page).
- Placing reads both "(1/5 Hunting Traps placed)" and "(1/5 traps placed)". `/skyforge demo traps` shows all of this with the real lines.

### SkyForge Cloud (service, needs a new deployment)
- The answer format is "loose" by default (the strict format failed at Groq); the operator status shows "Provider: groq" again.
- `cloudCheck` passes at 8 of 10 sentences and no longer prints a fixed Groq price. The probe says whether a refused plan broke the schema or
  hit the length cap.
- Daily limits are now 20 online questions per player, 40 per internet address and 500 in total (set in the service on 2026-11-29, no new
  deployment needed). Most of each request now comes from Groq's cache, so a question counts only about 180 tokens, and Groq's free plan
  limits by requests (30 a minute, 1,000 a day). The probe works out from its own measurement what Groq carries and recommends the limits.

## 1.0.0-rc.4 (2026-11-29)

### SkyForge AI (0.16)
- The assistant column is now a chat: your question on the right, the answer on the left with a small AI icon.
- **Header:** the mod's icon, "SkyForge AI" and a status line with a dot – green "Online · GPT-OSS 20B", blue
  "Local · Qwen 3.5 4B" or grey "Offline · simple answers" – and how many online questions are left today. The online model's
  name comes from SkyForge Cloud (needs the updated service).
- While an answer is worked out: three pulsing dots, and the send button becomes stop. Answers type in word by word, fast; a
  click or Enter shows everything at once (Effects "Off": no typing, "Full": a soft fade on top).
- Tables and lists sit in a calm card and wrap instead of cutting words off ("Hunting (Pocket…" is gone). Shard chips and
  buttons (Apply, Undo, Open path) are round pills. The newest answer stays in view.
- Empty chat: a greeting and three suggestions. The assistant's own tips are one line ("3 tips") that folds open – nothing covers
  the conversation any more.
- The online model asks once, as its first message: only your sentence and a short context are sent, never your name or UUID.
  "Turn online on" or "Local only", and a privacy link. Never cut off, even on the smallest dashboard.
- Round input field; placeholder and suggestions in the language of the conversation ("Frag die KI…" / "Ask the AI…"). Enter
  sends, the up arrow brings back your last question. The rest of the dashboard stays English.
- The mod's sentences vary now (several phrasings per case, English and German). They still come from the mod – no second model
  call, so each question stays one request to the online model.
- Only a rules answer gets a small "simple answer" under it; the old "Model (cloud)" badge on every answer is gone.

## 1.0.0-rc.3 (2026-11-29)

- SkyForge Cloud runs on Groq's free plan: 10 online questions per player and day (20 per address, 70 in total), then the
  rules answer.
- "I have 40 newts and want max hunter fortune": when the online model forgets the "set stock" part, the mod adds it itself (it
  still waits for Apply).

## 1.0.0-rc.2 (2026-11-29)

### Hunter tools (0.14)
- **Traps:** the mod reads your Huntraps from the chat line, the Hunting Toolkit and the tab list ("Shard Traps"): where, since when, full.
  One line on the HUD on the island where they lie ("Traps 3/5 · 2 full"), a full trap is your next step on Home and in the simple mode,
  and **J** leads you to it. "TRAP FULL" as a title (off by default if SkyGlass is installed). Nothing is clicked, aimed or collected for you.
- **Milestones:** the seven David's Cloak milestones as the game shows them (next level, bar, "2,666 / 3,000" or "Max") on the Profile page.
- **Shards per hour:** this session's catches, active time and rate, per island, on the Profile page ("Reset") and in the detailed HUD.
- **Assistant:** "are my traps full", "how far am I with the milestones", "how many shards per hour" (English and German).
- The chat reader knows the game's capture lines (CAPTURE!, CHARM!, LOOT SHARE, "x2") and no longer reads the wrong name on them.
- `/skyforge demo traps` and `/skyforge demo cloak` (single player) show the readers with the real menu formats.

## 1.0.0-rc.1 (2026-11-29)

First release candidate. Everything below, checked in a development client; Hypixel-only parts are listed in `docs/ABSCHLUSS.md`.

### Guide (0.12)
- Press **J** to see the way to the shards your plan still needs: a line in the world, arrow and distance on the HUD.
- Walking ways (steps, jumps over gaps, ladders) or teleport ways (shortest line through open space).
- The mobs you need get an outline in your accent colour – only mobs you can see, only while you still need the shard.
- Known places from the SkyHanni island maps, and spots the mod learns where you caught a shard.
- "Show the way" on Home and on every gathering row in the Planner.

### Simple mode (0.12)
- New players start with a three-step start, a Home that shows one next action, a short sidebar and one settings page.
- "Expert mode" shows every page and setting as before; players who had the mod keep it on.

### AI without setup (0.13)
- The assistant can use SkyForge Cloud: no Ollama, no key. One consent card, one switch ("Online model").
- Only your sentence and a short context are sent; never your name, UUID, server or inventory (`PRIVACY.md`).
- The service can be paused, rate-limited and set to a minimum version without a new mod release.

### Fusion helper (0.11)
- Panel next to the Fusion Machine, next step, counts, target lock, wrong-result guard, one click per key press.
- The real menu layout is enabled once all its states are verified.

### Earlier
- 0.10 HUD · 0.9 local language model (Ollama) · 0.8 self-test, reading the profile · 0.7 assistant · 0.6 goal planner ·
  0.5 fusion calculator · 0.4 shard lexicon · 0.3 shard data · 0.2 design system · 0.1 foundation.

### Mod Menu
- The SkyForge entry in Mod Menu opens the dashboard; closing it returns to the mod list. Mod Menu stays optional.

### Fixes in this round
- Player chat (guild, party, private) is never read or learned.
- The assistant's plan steps follow the conversation language.
- Notices in the fusion panel no longer overlap the panel or the title.
