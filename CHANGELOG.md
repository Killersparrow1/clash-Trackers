# Changelog

All notable changes to this project are listed here. The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and versions follow [Semantic Versioning](https://semver.org/).

1.0.2 is the first version published on GitHub. Earlier versions were shared privately.

## [Unreleased]

### Added

- **Widgets:** the League and war stars widget now also shows your recent battles from the game servers: how many attacks and defenses, how many defenses lost 1, 2 or 3 stars, and a scrolling list of every battle in the log with its stars and destruction. It is taller by default; both looks have it. Needs Online data. Trophy changes per battle and your leaderboard rank are not shown because the game servers do not give them.
- **Widgets:** stacked widgets (Timers and Road to max) show small dots after the account name, one per account with the current one filled, so you can see that the name is tappable and which account you are on. With more than four accounts it shows a count such as 2/5. The Nothing look shows them as well, with a capital O for the current account and bullets for the others.
- **Support:** a "Share report" shortcut on the app icon (long-press) builds the diagnostic report and opens the share sheet without loading the main screen.
- **Support:** the diagnostic report shows when the launcher last loaded each widget list and, on Android 11 and newer, how the last runs of the app ended (for example not responding or killed for memory).
- **Road to max:** a row of chips under the title lets you measure the road against a later Town Hall (your own, up to the highest one): levels left, time, cost and the percentages are all recalculated for it. The choice is remembered; the Builder Base and the widget are not affected.
- **Clash tab:** January 2027 events from Supercell's calendar: Clash of Cards Season II, the Super Dragon Mini-Medal Event, the two Resource Collector Boosts (4x), Clan Rush and the Giant Giant and Super Valkyrie mass troop event. They come with the downloaded event list, so they show without an update once it is published. Event cards can now have their own picture. Supercell gives dates only, so the times (08:00 UTC, the usual daily change) are an assumption.
- **Clash tab:** the built-in events (Clan Games, Raid Weekend, CWL, league reset) can also get their picture from the downloaded event list, and the list is now read from the Clash-Trackers_assets repository first (the copy in this repository is the backup), so events can be changed without a pull request.

### Fixed

- **Widget:** the Timers list widget showed its compact layout (no footer, plain device font, blank Sync circle) until it was 320 dp tall on Android 12 and newer. The full layout now starts at 200 dp tall, and the compact Sync button shows its refresh arrow.
- **Pictures:** the new crafted defenses (Rocket Artillery, Mini-Minion Hive, Goblin Thrower) get their own picture, with the nearest lower level used when a level has none, until the asset site has them. Before, they showed the Crafting Station box. The Timers list and calendar also redraw a picture that arrives after the screen was drawn (before, it appeared only after leaving and reopening the screen).
- **Widget:** the League and war stars widget cut a long league name short (for example "Golem Leag...") even when there was room. The text now uses the width that is left and redraws when the widget is resized.
- **Timers:** a new crafted defense in the downloaded game data now gets its real name (before, it showed as "Unknown (number)" even when its modules were known).
- **Road to max:** the three new crafted defenses (Rocket Artillery, Mini-Minion Hive, Goblin Thrower) are now counted, with the cost, time and Town Hall of every module level. Before, only the previous season's defenses were listed. The previous season's crafted defenses no longer show in Road to max.
- **Road to max:** the Crafted Defenses time is no longer shorter than the slowest single defense needs. A defense upgrades one module at a time, so extra builders cannot speed it up (before, the card divided all the module time across your builders).
- **Road to max:** Cannons and Archer Towers that were merged into a Ricochet Cannon, Multi-Archer Tower or Multi-Gear Tower no longer show as missing copies (level 0 with the level 1 picture).
- **Road to max:** an item tile could keep showing the picture of an earlier level (for example Inferno Tower level 11 when you have level 12) after the right picture had been downloaded. The tiles and the item sheet now redraw when new pictures arrive.
- **Widget:** a backup redraw is now always planned 15 minutes ahead, in case the exact one is missed and the countdowns would run past zero.

### Changed

- **Game data and pictures:** ClashKing announced it will shut down most of its services in January 2027. The app now reads a copy of the same files from our own GitHub repository (Clash-Trackers_assets) first and the ClashKing site second, for the game data, the item pictures and the league and capital pictures, so pictures we add there are used. The weekly game-data check also reads it. The Raid Weekend and season end no longer ask ClashKing's dates service (it goes private); they use the usual schedule, which `events.json` can change.
- **Widgets:** when you have more than one account, the Stack accounts switch is on by default for a new Timers or Road to max widget (you can still turn it off in the setup screen).
- **Widgets:** the Minimal look is now called Nothing in the widget setup screens (the look itself is unchanged).
- **Widgets:** the Grid look now draws names, levels and short times in your app font, like the List look (the live seconds clock still uses the device font). The widget setup screens no longer show the theme choices when the Minimal look is selected, since it does not use them.
- **Widgets:** the Live seconds countdown now starts switched off (Settings, Personalization). The widgets show short times such as 1d 3h in your app font; switch it on for a ticking clock with seconds. Because the app only stores a setting that differs from its default, this also turns it off for anyone who had never changed it; switch it back on if you want the seconds.
- **Road to max:** the item sheet shows a small picture for each level your copies are at, with ×N when several share it (up to 12 copies), instead of a line like "10 ×2, 9 ×1".
- **Russian and Hindi:** the translations now cover the settings, widgets, Road to max, Bedtime level up, Clash tab, Online data, alerts and the other screens that were still in English. Hindi also shows the names of buildings, troops, spells, pets, equipment and helpers in Hindi.

## [4.5.0] - 2026-12-25

### Added

- **Widgets:** a "Stack accounts" switch in the setup screen of the main timers widget (List, Minimal and Grid looks) and of Road to max. When it is on the widget keeps its normal layout but shows one account at a time; tap the name at the top to switch to the next account.
- **Widget footer:** when the Builder's Apprentice or the Lab Assistant is on a job with the game's auto recurrence turned on, the footer shows "Apprentice : Auto recurring" (or "Assistant : Auto recurring") instead of the available-in time.
- **Widgets:** the event Goblin Builder's job now shows his picture in the round slot at the right end of the row (and on the grid tile) instead of the green GOBLIN label.
- **Setup:** after a reinstall, Quick setup opens again even when your saved village comes back.

### Changed

- **Widget:** the Next up stack now switches account only by tapping the card (each tap shows the next account; the dots open the app). The arrows and the setup choice for them are gone.

### Fixed

- **Clan war widget:** the labels (Your attacks, Other attacks, account name, Updated time, Clan Attacks and Defense, Sync) now use the font chosen in the app instead of the phone's font. The list now shows every attack, not only the newest 30, and each of your own attack tiles says who you attacked.
- **Widgets:** the labels (Sync, section titles, Bite, Soup and potion pills, footer lines) and the time text in rows (for example 1d 5h, 28m, Idle) now follow the font you chose in the app on every launcher. On some devices they fell back to the system font. The live seconds countdown uses the device font; turn it off to see the short times in your app font. The Next up widgets (single, Multi and stack) follow that setting too: with Live seconds countdown off they show the short time (1d 3h) in your app font instead of a ticking clock.

## [4.4.0] - 2026-12-20

Everything since 4.2.0, including what 4.3.0 and 4.3.1 shipped.

### Added

- **Widgets:** two new themes, Frosted glass (blurred wallpaper behind a milky pane with a light border) and Liquid glass (the wallpaper bent along the rim like a lens, with colour split and a lit edge). Both follow the system light or dark theme and work in every widget. With the optional wallpaper access (asked in the permission pop-up and in the widget setup, Android 10+) the glass shows the real blurred wallpaper; in the widget setup you drag a box to tell it where the widget sits. Without it, with a live wallpaper, or on a launcher where the position is off, the glass is tinted from the wallpaper colours. Pick them in the widget setup or under Settings > Widget theme. The glass fills the whole widget area.
- **Widget:** Next up stack, a new widget that shows one full-size card per account (the next job, its countdown and end time) with dots under it; tap the arrows to move between accounts. It is 3x1 by default (resizable), and its setup screen lets you tick which accounts are in the stack and put them in order. You choose how to switch account (arrows or a tap on the card) and what each account follows. With more than five accounts a counter (3 / 6) replaces the dots. Pick the look and which jobs count when adding it.
- **Clash tab:** the current war card opens with a tap and lists every attack (who attacked whom, stars and destruction) for our clan and the attacks made against us. Finished wars in the war log still show their totals only, because the game servers do not keep per-attack details for them.
- **Road to max:** the Builder Base has a walls card (progress, Builder Gold left and a tile per wall level).
- **Support:** "Report an issue" first shows a short "Try these first" sheet with quick fixes; the GitHub bug form now requires the diagnostic report and a screenshot.
- **Widget:** the Clan war widget scrolls, so all of the war fits at any size. A fixed header shows the clan, the war state, the account being shown and a Sync pill that fetches the war, your profile and the clan from the game servers. Below it: the score with a star between the totals, time left and end time, Clan Attacks and Clan Defense side by side, your attacks in one row (a tile each, with stars and destruction), the other attacks of the war and who still has attacks left. All themes and Minimal.
- **Settings:** turning off "Use the official game data" collapses the Online data card to just that switch.
- **Widget:** the helper footer has one row per helper, "Builder Apprentice Avl in : 1h" and "Lab Assistant Avl in : 45m", where the time is when that helper can work again; a free helper shows "Free".
- **Cards:** XP level and Road to max tiles on the Home Village card; Capital points, districts built and a next raid countdown on the Clan Capital card; tapping the Next finish bar scrolls the list to that upgrade.
- **Builder Base card:** Battle Machine and Battle Copter levels (with their pictures) and the Builder Base progress to max as tiles (Builder Hall picture, best medal on the Best tile).
- **Account cache:** every account keeps its last loaded profile, clan, war log and raid weekend, so switching accounts shows them at once and refreshes in the background.
- **Builder Base card:** the first card on the Timers tab is now a pager with the Home Village and a Builder Base card (Builder Hall picture and level, builders busy, next free, Star Laboratory, Builder Base trophies, best trophies and versus wins, league badge and clan badge). Swipe between them; the list below filters to the village you are on, with a light click-and-tick haptic when a card settles.
- **Road to max for the Builder Base:** the same cards, percentages and item sheets for the Builder Base (Builder Gold and Builder Elixir with their own pictures). A Material 3 switch in the header, with the Town Hall and Builder Hall pictures, changes village by tap or sideways swipe; on that page a swipe changes the village first and only then moves to the next or previous sub-tab.
- **Road to max widget:** the setup screen chooses Home Village or Builder Base.
- **Account profile button:** a choice of pictures, a background colour (or automatic from the picture), and a per-account alert bell in the account list.
- Next up widget: a progress ring around the icon, and Multi rows use the List progress bar.
- **Header:** the account button replaces the game button, with the Gold Pass and B.O.B. icons beside it at the same size. Swipe the account button up or down to change account (with a haptic tick), or tap it for the list.
- The profile refreshes by itself when you change account, after a 10 second pause so quick flicking through accounts does not fetch each time.
- Builders busy, next free builder and next lab moved from under the first card into the Home Village card (as on the Builder Base card), and the Home, Builder Base and Clan Capital cards are now the same height.
- The Builder Base and Clan Capital cards give the same tap effect and haptic as the other cards.
- Builder Base trophies use the game's hammer picture instead of the cup, and a League tile with the league medal sits beside them, as in the game.
- **Clan Capital card:** a third card in the Timers pager (with Online data and a clan): Capital Hall level, the clan's Capital league (with its badge), the Capital Hall picture, what you have contributed (with the Clan House picture), what you have looted in total, and the raid weekend: its state and time left, your attacks and loot, and the clan's loot, raids and districts.
- Clan Streak uses the game's flaming shield picture.

### Changed

- **Widget:** the rows of the Multi Next up widget are one line, at least as tall as the Upgrade timers rows (30 dp) and growing a little to use the space the widget was given: one line with the account and job on the left and the countdown on the right. The list scrolls when there are more accounts than fit.
- New bottom-bar icons (home with a stopwatch, bar chart with a trend arrow, crossed swords, gear with a hammer), now PNG pictures that follow the theme colours.
- The start-up animation is cut to about 1.2 seconds (it was about 3).
- Bedtime level up shows Builder Gold and Builder Elixir pictures for Builder Base and Star Laboratory costs.

### Fixed

- **Road to max:** Builder Base troops and the Battle Copter that unlock later (Hog Glider, Electrofire Wizard, Power P.E.K.K.A and others) are no longer shown as maxed when they are not. Their levels start higher in the game, which the data did not account for.
- **Road to max:** the walls card lists each wall level you have as its own tile with its count, instead of one tile for the lowest level.
- Stats: achievements the game shows with three stars, such as Dragon Slayer and Ungrateful Child, showed one star and an empty bar; a value at or past the target now counts as complete.
- Support page: a small animated pixel cat with a thank-you line at the bottom; tap the cat and it hops and tilts. The art is credited to its artist, with a link.
- **Widget:** the clock beside each running upgrade's time now turns its hand, one position for every twelfth (8.33%) of the upgrade.
- **What's new:** after an update, a sheet with the release notes of that version (read from the GitHub release) opens at about half the screen and scrolls. The update dialog shows the notes too.
- **B.O.B. tracker:** a finished task shows the green tick instead of "Done", and unfinished tasks are listed first, finished ones after.
- App icon card in Settings > Personalization (above Language): swipe through the launcher icons and tap one to use it. New icons: Flat, Hand drawn, Neon, Claymorphism and Neumorphism; later icons are added by dropping a PNG in `app/icons`.
- **Road to max:** a maxed item's sheet says "Congratulations, you maxed this!" instead of "0 levels left".
- **Road to max:** a maxed item's level sits on a gold flaming badge, as in the game, instead of the plain coloured pill.
- Builder Base card: the third builder showed only while three jobs were running; from Builder Hall 10 it now always counts three.
- Scrolling back up to the village cards on the Timers tab is smoother: their pictures, height and Road to max percentage are kept instead of being worked out again each time.
- **Widget:** a finished timer could keep counting past zero (for example "-44:22") when the phone had been idle for hours; the redraw alarm now also runs while the phone is in Doze.
- The Clan Capital card always said "Last raid weekend", even while a raid weekend was running; it now shows the countdown.
- The sixth builder guide skipped troops whose game data lists fewer than 18 levels (so it suggested Barbarian 13/18 over a nearly maxed Night Witch). It now prices the missing levels like the last known one.
- O.T.T.O.'s Outpost (and other items with an apostrophe in their name) showed no picture.
- The profile button's picture no longer leaves a gap inside its outline.

## [4.2.0] - 2026-12-11

### Added

- **Next up widget, Multi:** one scrolling row per registered account, each with its next job, a live countdown and when it ends. Set it when you place the widget; its width stops at about four columns.
- **Alert tap setting:** Settings > Notifications decides whether tapping a finish alert opens Clash of Clans or this app (the alert's button opens the other one).
- The Grid widget shows idle slots like the List.
- Support diagnostics report: device state, alert sound details (channels, Do Not Disturb, volumes), widget drawing and icon checks, the Shizuku watcher and the game install. No player tag, name or clipboard text.
- Release versions are Major.Minor.Patch, chosen with `[major]` or `[minor]` in the merge commit.
- The "Sync" shortcut on the app icon is now created by the app itself.

### Changed

- Stats shows completed achievements with the widget's green tick and three stars; the "Your war" card follows the app look.
- Shizuku auto-import text now says it needs wireless debugging (not root); the watcher stops counting as running if its clipboard calls keep failing.

## [4.1] - 2026-12-09

### Added

- **Online data (optional, your own API key):** profile card, Stats page (achievements per village, with the profile level), clan war, Your war, recent wars, raid weekend, an optional war reminder, and the Clan war and Trophies and league widgets. Pull down to refresh; a short guide shows the gesture a few times on a new install. Uses the official game API through the RoyaleAPI proxy, which is now credited in About.
- Widget picker previews for Next up, Clan war and Trophies; new default sizes for the widgets.

## [4.0] - 2026-12-07

Also covers the 2.x and 3.x releases, which were not logged one by one.

### Added


- Sub-tab and bottom-bar labels shrink to fit instead of breaking a word across two lines (large system text, large display size, wide fonts).

- **Fonts:** Settings > Personalization > Font lets you choose the Clash-style font (default), the phone's system font, or Clash, Supercell's own font from the Fan Kit (sized down to fit), which is now the default. The three Material app looks now carry Material icons. The widgets follow the chosen font too (the minimal widget keeps its dot-matrix font).
- **Helper chips:** idle helpers are grey, active ones in colour; tapping one opens a sheet with what it does and where it stands.

- **Helper alerts:** a notification when the Builder's Apprentice or Lab Assistant is ready again (from the cooldown in the last export), with its own notification channel so each can have its own sound. Switch in Settings.

- **Helpers card:** the Builder's Apprentice, Lab Assistant, Alchemist and (Gold Pass) Prospector with their pictures. The first two show ready, working or the time until ready; the Alchemist and Prospector show their level.

- The live builder notification no longer cuts the item name short ("Next free:" is gone from the title). Expanded, it has two rows: "Free today/tomorrow at ..." and "5 of 5 busy · 0 free".

- **Scroll motion blur** (Android 13+, on at High by default; Settings > Personalization turns it Off or lowers it) for the Timers, Plan and Clash lists and the swipe between pages.
- A **monthly support popup** (star on GitHub, share, discuss on Reddit, join the Telegram group; it stops for good once all four buttons have been used): at most once a month, 14 days apart, after the app has been in use for a minute. Developer options can show it for testing.
- If scrolling with the blur on looks choppy, the app **suggests turning the blur off** once; it never turns it off by itself.
- Haptics on buttons, chips and rows (a tap tick), switches and tick boxes (on and off ticks) and sliders (a tick per stop), following the phone's touch feedback setting.
- A light **haptic tick** when you change tab or sub-tab (firmer for a tab, lighter for a sub-tab; follows the phone's touch feedback setting).
- Settings > Support: the update card is smaller; checking for new versions is always on (the switch is gone).
- **Two APKs per release**: the normal one and a `PlayProtectSafe` one without the accessibility service (so Google Play Protect does not block it when sideloading). Same package and key; each build updates to its own kind. The Companion's automatic detection is the only thing the safe one lacks.
- **Glass look** (Settings > Personalization, off by default, Android 12+): the floating tab bar blurs and tints the page behind it, with a light rim and three strengths.
- Road to max lists show items you have not unlocked yet in **black and white**.
- A free **Star Laboratory** now has a row like the Laboratory does (timer list, widget list), with the picture of its level.
- Accessibility reminder: **Remind me later** (one week) and **Don't ask again**; Settings has a button to turn the reminder back on.
- Upgrades of buildings and traps show the picture of the level being upgraded to, not the highest level.
- Optional **Shizuku auto-import** (Settings > Shizuku auto-import): with Shizuku running through wireless debugging, tapping Copy in Clash of Clans imports the village by itself, using the normal import. It reads the clipboard only while the game is open and keeps only village data. While it works, the Clash Companion import button is hidden; it returns if Shizuku stops.
- A tappable **Clock Tower potion** chip on the widget (Builder Base heading, next to the Clock Tower cooldown): tap for one more hour of 10x, − to undo. It speeds up the Builder Base builders and the Star Laboratory in the widget's finish times.
- Town Hall 19 now shows its own picture (it was showing the Town Hall 18 one).
- **Town Hall 19 themes:** the export lists the Archer, Barbarian and Wizard Halls an account owns but not which one it uses, so tap the Town Hall picture on the Timers card to choose (offered when two or more are owned; the first owned one shows until you choose). A one-time bubble points it out.
- Separate finish alerts for the Town Hall village and the Builder Base (Settings > Notifications). A village you switch off is not replayed when you switch it on again.
- Timer cards show the highest level the item can reach at your Town Hall. Road to max has a search box, a details sheet for every item, and separate cards for Troops, Spells, Siege Machines and hero Equipment (ore costs).
- Road to max: Defences and Crafted Defenses cards, tap a card to open every item with its level, and event cards in Clash now have the game's pictures. Notification sounds can be checked one by one in developer options, and the event alert sound is louder.
- Clash Companion: a draggable golden import button and a Paste JSON notification while Clash of Clans is open (accessibility service, window events only), with the permission popup now also asking for the accessibility service and Install unknown apps.
- Event alerts for Clan Games, Raid Weekend, CWL, season end and league reset, with per-event switches, a lead time and a custom sound.
- Timers calendar view (pinch or +/− zoom, hour labels, up to 12 suggested upgrades per slot) and Builder Base in Bedtime level up and the calendar.
- Dev builds use their own package (`.dev`, "Clash Trackers Dev") so they install next to the released app.

### Changed

- The timer list no longer redraws every second while you scroll it, and icon lookups are cheaper.
- Releases from `main` are a non-debuggable release build (signed with the release key secrets when they exist, otherwise with the key earlier releases used).
- Road to max percentages are now weighted by upgrade time (walls by cost) instead of counting levels (heroes still show levels done, as ClashKing does), Traps are their own card, upgrades in progress are not counted as done, and the overall figure is the time done across the timed groups, so they line up with ClashKing.
- The Plan tab is now **Progress**.

### Changed

- Navigation motion: tabs now move on a spring and the page coming in scales from 0.96 to 1.0 as it settles; the page you are on plus one each side stay loaded, so swiping or jumping several tabs never shows a blank page. The header title (and the Open game button) slide and fade the same way the tabs moved, switching when the page passes the middle of a swipe.
- The bottom bar is now a floating pill (inset from the edges, fully rounded, solid colour, hairline border, soft shadow, no blur). The highlight slides between tabs on a spring. It slides down out of view when you scroll down a list and comes back on any upward scroll, when you reach the top, when scrolling stops for a moment, and whenever you swipe or tap a tab. Lists keep extra room at the bottom so nothing hides behind it. Wide screens keep the side rail.
- With the phone's "Remove animations" setting on: no scale, the header switches without sliding, the bar stays in place and the highlight moves without a spring.
- Plan > Road to max is now a set of cards: an overall progress summary, Time left (builders, laboratory, pet house), Resources left (Gold, Elixir, Dark Elixir, and Gold or Elixir for walls), and a card each for Buildings, Walls, Heroes, Lab and Pets with how much is done, the time left (or "No timer") and the cost left. The share done is the levels you have against the levels at your Town Hall maximum (a building or troop you do not have counts as level 0), and the overall figure is the average of the groups. The "Include walls" switch is gone because walls have their own card. Equipment and helpers are not included yet.
- Road to max builder time: work is still shared evenly between your builders, but never drops below the time the hero with the most work left needs (a hero is upgraded one level after another). The widget uses the same figure.
- New versions: the app now also checks GitHub for a new release in the background (about every 12 hours, only when online) and shows one notification per version, even when the app is closed. It follows the same switch as the check on open in Settings > Support > About.
- A short message when the app opens without internet, asking you to connect to get the latest game data and event dates.
- Settings > Game data now takes the game data straight from ClashKing: it downloads `static_data.json` (assets.clashk.ing, with the GitHub copy as a backup), asks first whether it changed (`Last-Modified`), converts it on the phone, checks it, and only then replaces the saved data (written to a temporary file and moved into place). Any failure leaves the data in use untouched. The project's own `data/max_data.json` on GitHub is no longer used.
- Clash > Events: the raid weekend and the season end come from the ClashKing API (`/v2/dates/current`, `/v2/dates/season-start-end`) when it is reachable and marked "ClashKing". The dates are saved on the phone, shown at once when the tab opens, work offline, refresh in the background (every 6 hours at most, on app open) and with the refresh button, and the last sync time is shown. Everything else, and anything the API cannot answer, still uses the existing schedule; times set in the schedule file win over the API. ClashKing says the season ends at 05:00 UTC; the old schedule assumed 08:00 UTC.
- Credits: ClashKing attribution with links to ClashKing, ClashKingAssets and the API documentation; the old package is credited only for the icons that are still built into the app.
- Everything now comes from ClashKing instead of the clash-of-clans-data package: names (English and Russian, the game's official wording; the Russian names are the game's own text now), upgrade times for the progress bars, costs and levels, and the list of where each picture is (`icon_paths.json`). The build no longer fetches the old package; the icons built into the app stay as placeholders. New tools: `gen_names_ck.cjs`, `gen_upgrade_times_ck.cjs`, `gen_icon_paths_ck.cjs`; the old generators are removed.
- The game data built into the app is now ClashKing's (Town Hall 19, 144 items), so new items such as the Squad Barracks have a name and get their picture instead of showing as "Unknown".
- Pictures now come from ClashKing's asset site (assets.clashk.ing): when the app opens it downloads each item's picture (all of them the first time, then again about once a week) and uses it ahead of the icon built into the app, which stays only as a placeholder until the download finishes. New buildings, troops and spells in newer game data get their name and picture by themselves.
- Cards give a very subtle giggle and a crisp haptic tick when you tap them (timers, village, sync, events, section cards). Scrolling and taps on buttons inside a card do not trigger it, and it follows the system touch feedback setting.
- A weekly GitHub Action checks ClashKing's game data (ClashKingAssets) for newer costs, times and Town Hall levels, and opens a pull request to main only when the numbers changed. `tools/gen_max_data_ck.cjs` converts it; the first pull request will bring Town Hall 19. ClashKing is credited under Support > Credits.
- Settings > Support: removed the "Works offline" card (the app now uses the internet for updates, events and game data). Credits are hidden behind a + / − header.

### Fixed

- Road to max widget: opening its setup no longer crashes (`ClassNotFoundException`); the setup screen had been cut out of the code by an earlier edit and is back.
- App look: Material light is now light even when the phone is in dark mode (the window background, splash and system bars follow the chosen look too). Material You still follows the phone.
- Widget: the Sync button is back to starting the quiet Sync screen (no app window). The stray launches were Back Tap set to the app's Sync shortcut, which is also allowed through the launch guard now.
- Personalization > Widget theme now changes every widget. A widget that had its own theme from its settings kept it and ignored the app-wide choice; picking a theme in the app now replaces those.
- With "Sync from clipboard when the app opens" switched off, the app no longer reads the clipboard at all (it used to read it and only skip the import, which still triggered Android's "pasted from clipboard" notice). The widget Sync button still syncs, since you asked for it.
- Road to max is always open on its own Plan sub-tab (no more + / − toggle).
- Widget: the Sync button now opens the app, which reads the copied village data when it opens. The invisible Sync screen is no longer started from the widget, because some ROMs sent it stray taps.
- Widget: only the Sync button starts a sync now (the title row no longer does), and a repeated Sync screen launch within 4 seconds is ignored, so stray launches stop covering other apps with "Sync failed".

### Added

- Clash > Events now refreshes its schedule quietly in the background every time the app opens (switchable) from `data/events.json` in the project's repository. The file can change the usual event times and add one-off events; the last good copy is kept for offline use.
- New **Clash** tab (4 tabs in total) with **Events**: countdowns to Clan Games, Raid Weekend, CWL sign-up and war days, the season end and the league reset, worked out offline from the usual schedule.
- Game data (levels, costs and times behind Road to max and Bedtime) now updates by itself: when the app opens (at most hourly, switchable in Settings) it downloads the project's `max_data.json`, checks it, and uses it when it is different and not for fewer Town Halls. An app update replaces downloaded data with its own. A card in Settings shows what is in use and has a manual check.
- App look in Settings > Personalization: Material You (follows the phone), Material light, Material dark, Clean, Classic and Game. The status and navigation bar icons follow the chosen look.
- Settings now has three sub-tabs: **Settings**, **Personalization** (the widget look and live countdown, with more looks planned) and **Support** (moved from its own tab). The hidden developer options now open by tapping the Settings tab 11 times quickly.
- Swipe sideways to move between tabs (Timers, Plan with its two sub-tabs, Settings, Support), and the page follows your finger as you swipe.
- Plan tab has two sub-tabs: **Road to max** and **Bedtime level up**. Bedtime can be filtered by Defence, Permanent (traps, guardians), Army (army buildings, troops, spells, siege, heroes, pets), Resource and New (new buildings), by Gold, Elixir or Dark Elixir, and sorted by soonest done, highest or lowest cost.
- In-app update: a dialog offers new releases when the app opens (every 12 hours at most, can be switched off in About); Support > About checks the latest GitHub release, downloads the APK and installs it through Android's installer. Adds the INTERNET and REQUEST_INSTALL_PACKAGES permissions, used only for this.
- Road to max: the Builders time is now per builder count (work divided by your builders, in the card and the widget); the total work is shown under it.
- New **Plan** tab (second tab). It holds Road to max (moved out of Timers) and **Bedtime**: pick when you sleep and see what to start in each free builder, lab or pet slot so it runs through the night and ends while you are awake. Estimates from base times.
- Timers: the account button opens an Accounts sheet (Town Hall picture, name, tag, tick on the current one, Rename and Delete, how to add another).
- Town Hall pictures: kept in their own folder (assets/townhall) at 384 px so the CI icon step no longer shrinks them to 64 px.
- Widget list rows are now embedded on Android 16 too (they were wrong icons from the list service on some phones).
- Town Hall pictures are now 384 px for a sharp card.
- Header: the Open game button is just the game icon now (no pill or text).
- Timers: the village card and the sync card are one card now, with the Town Hall picture (one per level up to TH18) and the sync button under the next finish.
- Support diagnostics and the copied report now count the Road to max widget and list its size.
- Road to max widget: pick the account in its setup screen and show the account name in its title.
- Widget picker: both widgets show a preview with sample data (Road to max 4x2, timers 4x4) and a title ("Upgrade timers", "Road to max") with a description.
- README: "Get it on Obtainium" button above the screenshots that opens the add-app screen.

**Widget**
- Clock Tower cooldown chip on the Builder Base line (List, Grid and Minimal). It counts down with the other pills, is gold while the boost runs, and stays as a gold check mark once the tower is ready. Read from the export; a Settings switch turns it off.
- Clock Tower ready alert: a notification with its own sound when the cooldown ends (once per export; own switch; needs finish alerts on).
- Study Soup: a **Soup** button and an active "time left" pill on the Lab line, read from the export. Its saving is adjustable in Settings.
- Active Builder Bite, research potion and pet potion are now read from the village export, like the builder potion.
- Widget styles Grid (progress rings) and Minimal (black, dot-matrix type), plus small layouts. Every style scrolls, so every timer fits at any size.
- Widget themes: Material You, Classic, Dark, Light and **Material dark** (Material You colours on a true black panel). Pick a default in Settings or override it per widget.

**App**
- **Road to max widget**: a second, resizable home-screen widget with the builder, lab and pet time (and, when wide, Gold, Elixir and Dark Elixir) to max your Town Hall. It uses the same five themes as the timer widget, follows the account selected in the app and refreshes on every sync.
- **Road to max** card on the Timers tab (collapsed): the builder, lab and pet time and the Gold, Elixir and Dark Elixir still needed to max your current Town Hall, with an optional walls total, each line with its building or resource icon. It is an estimate from the village export and bundled game data (base times and costs; no potions, helpers, events or Gold Pass). Regenerate the data with `tools/gen_max_data.cjs`.
- Three stat tiles under the village card: builders busy, next free builder and next lab. The village card also shows the total builder work left, and no longer repeats the tiles' builder and lab numbers.
- A highlighted "Next finish" chip, and a completion-time chip on every running timer card.
- Gold Pass: the export has no Gold Pass data, so you set it yourself in a popup that asks once a month (Gold with 10, 15 or 20% Builder and Research reductions, or Silver) and in Settings. It is used for each job's progress bar only, since exported times already include the discount. On Day 4 and Day 8 a dismissible banner asks whether your builder boost has gone up (the unlock days are not confirmed against the game).
- **Open game** button in the header (shows the installed game's icon) that opens Clash of Clans' More Settings, where Export Data is.
- App icon shortcuts: long-press the icon for Sync from clipboard and Open game.
- Idle reminder (off by default): a notification when a builder or the lab has sat free for 1 to 12 hours since your last sync.
- Themed app icon: on Android 13+ it follows your wallpaper colours when *Themed icons* is on.
- Sync from the clipboard when the app opens. Only a fresh Clash of Clans export is used, once.
- Notifications: custom finish sound, and a "Follow Do Not Disturb" switch (on by default).
- Support: Diagnostics starts with a health checklist and has Copy / Share report buttons. *Report an issue* copies the report (no player tag or name) and opens a GitHub issue. Also a **Check for updates** button (opens the latest release in the browser; the app stays offline) and *Request a feature* / *See open issues* buttons.
- README: how to get automatic updates with Obtainium.
- Tablet and foldable layouts, an in-app Help guide, a language picker with a first Russian translation, account Town Hall pictures in the switcher, and a short start-up animation.

### Changed

- The Boosts & Events card on the Timers tab is gone; potions, Hammer Jam and Bonanza come from the export. Account switcher and filter chips collapse while you scroll.
- Settings are grouped into cards (Gold Pass, Clock Tower, Notifications, Language). The Player name row was removed; rename an account from the account drop-down on the Timers tab.
- Support: Last crash, Widget diagnostics, Saved village and Widget text preview now sit in one collapsed Diagnostics card.
- Recent activity keeps the latest 100 entries and moved out of the Support tab.

### Fixed

- Android 17: the widget's rows are now sent inside the widget, which fixes wrong icons there (older Android is unchanged; it falls back to the old route and logs it if the rows are too large).
- Widget progress bars follow the chosen theme (fixes unreadable dark-on-dark rows in Light).
- When several upgrades finish together, only the first notification makes a sound.
- The small widget's row count follows its height and lists only running upgrades; its "+X more" label follows the language.
- The widget setup screen no longer hides its title under the status bar.
- The start-up screen no longer flashes a white icon before the animation.
- The notification icon is the new stopwatch image.

## [1.0.2] - 2026-11-03

### Fixed

- Fixed a crash at start-up on Android 10 that affected 1.0 and 1.0.1. It came from code optimization in the release build.

### Changed

- Release builds no longer use code shrinking or optimization, so the app runs reliably across phones and Android versions. The APK is larger as a result, about 9 MB instead of about 2 MB.

## 1.0.1 - 2026-11-03

### Added

- Crash reporting that stays on the phone: a crash screen, and a **Last crash** section in the app with Copy, Show and Clear.
- A notification that opens the crash screen when the app crashes in the background.

## 1.0 - 2026-11-03

First release.

### Added

- Home screen widget with builder, laboratory and pet house timers, live countdowns and progress bars.
- Sync from the game's village data export through the clipboard.
- Finish times that include Builder's Apprentice and Lab Assistant sessions, potions and Builder Bites.
- Support for the event Goblin Builder.
- Notifications when a builder, the lab or the pet house is free.
- Settings for boost strength, helper savings, helper interval and builder count.

[Unreleased]: https://github.com/Killersparrow1/clash-Trackers/compare/CT4.5.0...dev
[4.5.0]: https://github.com/Killersparrow1/clash-Trackers/releases/tag/CT4.5.0
[4.4.0]: https://github.com/Killersparrow1/clash-Trackers/releases/tag/CT4.4.0
[4.2.0]: https://github.com/Killersparrow1/clash-Trackers/releases/tag/CT4.2.0
[4.1]: https://github.com/Killersparrow1/clash-Trackers/releases/tag/CT4.1
[4.0]: https://github.com/Killersparrow1/clash-Trackers/releases/tag/CT4.0
[1.0.2]: https://github.com/Killersparrow1/clash-Trackers/releases/tag/v1.0.2
