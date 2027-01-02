<p align="center">
  <img src="docs/screenshots/clash%20trackers%20icon.png" alt="Clash Trackers app icon" width="140">
</p>

<h1 align="center">Clash Trackers</h1>

<p align="center"><b>Upgrade timers, potions and home-screen widgets for Clash of Clans, with a Material 3 Expressive interface.</b></p>

<p align="center">
  <a href="https://github.com/Killersparrow1/clash-Trackers/releases/latest"><img src="docs/pill_download.png" alt="Download the latest release" height="60"></a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.killersparrow1.clashtrackers%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2FKillersparrow1%2Fclash-trackers%22%2C%22author%22%3A%22Killersparrow1%22%2C%22name%22%3A%22Clash%20Trackers%22%7D"><img src="docs/pill_obtainium.png" alt="Get it on Obtainium" height="60"></a>
</p>
<p align="center">
  <a href="https://shizuku.rikka.app/"><img src="docs/pill_shizuku.png" alt="Works with Shizuku" height="60"></a>
  <a href="https://github.com/Killersparrow1/clash-Trackers/issues/new"><img src="docs/pill_issue.png" alt="Report an issue" height="60"></a>
  <a href="https://t.me/clashtrackers"><img src="docs/pill_telegram.png" alt="Join the Telegram group" height="60"></a>
</p>

<div align="center">

<img src="docs/chip_android.png" alt="Android 8.0+" height="36">
<img src="docs/chip_m3.png" alt="Material 3 Expressive" height="36">
<img src="docs/chip_privacy.png" alt="No tracking" height="36">
<a href="LICENSE"><img src="docs/chip_mit.png" alt="MIT license" height="36"></a>
<a href="https://github.com/Killersparrow1/clash-Trackers/releases"><img src="https://raw.githubusercontent.com/Killersparrow1/clash-Trackers/badges/chip_downloads.svg" alt="Total downloads" height="36"></a>

[Screenshots](#screenshots) · [Highlights](#highlights) · [Quick setup](#quick-setup) · [Permissions](#permissions) · [Build](#building-from-source) · [Disclaimer](#disclaimer)

</div>

A modern Android app and widgets that track your Home Village and Builder Base upgrade timers, potions and game events in real time, and plan what to upgrade next. Game data, pictures and event dates come from [ClashKing](https://clashk.ing) and are cached on the phone, so the last good copy stays available offline. ClashKing announced it will shut down most of its services in January 2027, so the app also keeps a copy of those files in [its own repository](https://github.com/Killersparrow1/Clash-Trackers_assets) and reads it first, with the original as the second source.

> **Unofficial fan project.** Not affiliated with, endorsed, sponsored or approved by Supercell. See the [Disclaimer](#disclaimer).

---

## Screenshots

<p align="center"><sub>Scroll down to view all screenshots.</sub></p>

<p align="center">
  <img src="docs/screenshots/1.png" width="900" alt="Clash Trackers screenshot 1">
</p>

<p align="center">
  <img src="docs/screenshots/2.png" width="900" alt="Clash Trackers screenshot 2">
</p>

<p align="center">
  <img src="docs/screenshots/3.png" width="900" alt="Clash Trackers screenshot 3">
</p>


---
## In Game Village Import
<p align="center">
  <img src="docs/screenshots/On_game_village_import.png" alt="App Looks- screenshots" width="900">

  <p align="center"> Draggable on-screen Village Import floating button, removable with a double tap. </p>
</p>

## Looks
<p align="center">
  <img src="docs/screenshots/applooks.png" alt="App Looks - Screenshots" width="900">
</p>

---

## Widget Themes
### List Widget
<p align="center">
  <img src="docs/screenshots/widgetlist.png" alt="List Widget" width="900">
</p>

---

### Grid Widget
<p align="center">
  <img src="docs/screenshots/widgetgrid.png" alt="Grid Widget" width="900">
</p>

## Highlights

### Timers
- **One dashboard** for builders, the event Goblin Builder, the Laboratory, the Pet House and the Builder Base (Night Village builders and Star Laboratory), with expressive cards, category chips and wavy progress bars.
- **Finish time on every card**, calculated from the same finish time as the countdown (boosts, potions and helpers included).
- **Stat tiles and totals**: builders busy, next free builder, next lab, and the total builder and lab time left.
- **Sync on open**: copy your village in Clash of Clans (**Settings > Data Export > Copy**) and open the app. Only a real village export is used, and each export once.
- **Multiple accounts**: every export carries a player tag, so each tag becomes its own account with a switcher, rename and delete. Different widgets can show different accounts.
- **Account button** at the top right: a picture of your choice (with a background colour, or one picked automatically from the picture). Tap it for the account list, or swipe it up or down to change account. The list has a bell per account to mute that account's alerts.
- **Header icons** next to it: the Gold Pass (tap to set it) and B.O.B.'s Hut, which is hidden once you have the sixth builder.
- **Builder Base card**: the first card on Timers is a pager. Swipe sideways between the **Home Village**, **Builder Base** and (with Online data and a clan) **Clan Capital** cards (Builder Hall picture, builders busy, next free, Star Laboratory, Builder Base league medal, trophies and best with the hammer, versus wins, clan badge; the Capital card has the Capital Hall, Capital league, contribution and the raid weekend figures); the list below follows the village you are on.
- **Sixth builder guide**: the B.O.B. card lists what is left to unlock the sixth builder (gear-ups, a Star Laboratory troop at level 18, a Builder Base defence, Battle Machine and Copter, B.O.B Control) and picks the quickest troop and defence.
- **Gold Pass** (set once a month) for the things the export cannot tell, such as a job's full length for its progress bar.
- **Calendar view**: a switch next to *Village upgrades* turns the cards into a timeline of every builder, lab and pet slot, with what Bedtime level up would start next after each running upgrade (up to 12 per slot, 3 weeks ahead). Pinch, or use **+ / −**, to zoom; zoomed in, hour labels appear.
- **Max level on every card**: a line such as "Level 21 of 21 at Town Hall 16" shows the highest level the item can reach at your Town Hall, and when this upgrade gets it there.
- Launcher shortcuts for Sync and Open game.

### Boosts and potions
- Home Village Builder Potion, Builder Bites, Study Soup, Research and Pet potions with the game's stacking rules, read straight from the export.
- Builder Base Clock Tower and Clock Tower Potion, detected from the export, with a ready chip on the widget and an optional ready alert.
- Hammer Jam and Builder Base Bonanza reductions are already in the exported times.
- A time-segment simulation handles boost start, expiry and overlap without drift; state survives reboots.

### Progress tab
- **Road to max**: time and resources still needed to max your Town Hall, with a card for **Buildings, Defences, Crafted Defenses, Traps, Walls, Heroes, Troops, Spells, Siege Machines, Equipment and Pets**. Tap a card to open a grid of every item with its level, tap an item for its details (levels of each copy, time and cost left), or use the search box to find an item by name. An estimate from your export plus ClashKing's game data; potions, helpers, events and the Gold Pass are not counted.
- **Bedtime level up**: set when you sleep and it lists what to start in each free builder, lab, pet, Builder Base builder or Star Laboratory slot so upgrades run through the night and finish after you wake.
- **Builder Base**: a Home Village / Builder Base switch in the top bar of Road to max (tap it, or swipe sideways; on that page a swipe changes the village before it changes the sub-tab) shows the same cards for the Builder Base, in Builder Gold and Builder Elixir.
- A **Road to max widget** shows the same numbers on the home screen, for the Home Village or the Builder Base (chosen in its setup).
- Bedtime level up and the Timers calendar include the Builder Base (builders, Battle Machine / Copter, Star Laboratory).

### How Road to max is calculated
- **Time and resources left** (the cards): for every item you own, the app adds up the cost and time of each level from your current level to the highest level your Town Hall allows (ClashKing's game data). Missing buildings start from level 0, and troops and spells you have not unlocked start at level 1, which is free. Heroes, spells, siege machines and hero equipment (paid in shiny, glowy and starry ore, with no timer) are included; Builder Base items and helpers are not. Crafted Defenses (the Crafting Station's modules) only count if you own a Crafting Station, and may change or go away as the game does.
- **Builder time**: the building and hero work is shared evenly between your builders, but it never drops below the time the hero with the most work left needs, because a hero is upgraded one level after another. Laboratory (troops, spells and siege machines together) and pet time are separate.
- **Percentage done**: for each group (Buildings, Defences, Crafted Defenses, Traps, Pets) it is the upgrade time already done divided by the total upgrade time up to your Town Hall's maximum, so a 20-day level counts for far more than a 2-hour one (this is how ClashKing does it too). **Heroes, Troops, Spells, Siege Machines and Equipment** show the share of levels done (an item you do not have counts as level 0), and Walls, which have no timer, the share of their cost. Equipment is paid in ore and has no timer. The overall figure is the time done across all the timed groups together (walls left out), so a big group counts for more than a small one. Tap a card to see every item, tap an item for its details, or search for an item by name above the cards.
- **Upgrades in progress** are not counted as done: the item keeps its current level and the whole next level is still left, as in ClashKing. Copies you do not have count as not started, and if the export lists more copies than your Town Hall allows, the lowest extra ones are ignored.
- **Levels left**: each card also shows how many levels are still to do (a plain count).
- **Matching ClashKing**: with the same village data the levels left and time left of Buildings, Traps, Crafted Defenses, Heroes and Troops match ClashKing's. Small differences remain in Defences and Equipment, and the Town Hall's own levels are not counted.
- **Not counted**: potions, helpers, events and the Gold Pass, and loot you do not yet have in storage.

### Clash tab
- **Live event schedule** (each event has its own picture) with countdowns in your local time: raid weekend, season end, Clan Games, Clan War League signup and wars, league reset.
- **Sources**: raid weekend and season end come from the [ClashKing API](https://api.clashk.ing/swagger/index.html). Everything else (ClashKing has no endpoint for it) is worked out from the game's usual UTC schedule, and `assets/events.json` in [Clash-Trackers_assets](https://github.com/Killersparrow1/Clash-Trackers_assets) can override any event, give it a picture, and add one-off events (with `data/events.json` in this repository as the backup). How to edit it is described in that repository's README, under "Events list".
- **Always instant**: the last good schedule is stored on the phone and shown the moment the tab opens. It refreshes in the background about every 6 hours, or on demand with the refresh button, and shows when it last synced. A failed refresh never throws the cache away.

### Online data (optional)
- Off until you save your own key from the [Clash of Clans developer site](https://developer.clashofclans.com) in **Settings > Online data** (the screen lists the address to allow for the key). The key stays on the phone, is excluded from backups and is never logged.
- With it on, the app reads your public profile and clan from the official game servers: a **profile card** on Timers (name, Town Hall, ranked league, clan and war stars, donated and received; it refreshes when you change account, after a short pause), a **Stats** page under Progress, and on the Clash tab a **clan war** card, **Your war** (attacks left, stars, best destruction), the clan card with **recent wars**, and the **raid weekend** card. An optional **war reminder** warns before a war ends with attacks left.
- **Stats** is one scrolling list: your experience level at the top, then Home Village, Builder Base and Clan Capital achievements with their stars, a tick when completed and a progress bar when not.
- **Pull down to refresh** the online data on any of these screens. For a new install, a short transparent guide shows the gesture a few times at random, then never again.
- If the servers cannot be reached (or the game is in maintenance) the app shows the last saved data and says so. Nothing here changes how timers are calculated; village data still comes from the export.

### Game data (Settings)
- Costs, times, levels, names (English and Russian) and per-Town-Hall counts come from ClashKing's [ClashKingAssets](https://github.com/ClashKingInc/ClashKingAssets) (`static_data.json`), so new Town Halls and items arrive without an app update. The project keeps its own copy of the files the app uses (pictures and `static_data.json`) in [Clash-Trackers_assets](https://github.com/Killersparrow1/Clash-Trackers_assets), so the app keeps working if ClashKing goes away.
- **Check for new data** (or the automatic option) downloads from `assets.clashk.ing`, with the GitHub copy as a backup, converts the file on the phone, validates it and only then swaps it in atomically. A failed or invalid update leaves the data in use untouched. **Use the built-in data** goes back to what shipped with the app.
- Pictures are downloaded from `assets.clashk.ing` into the phone's storage and used in place of the built-in ones; the weekly refresh picks up new items.
- A weekly GitHub Action regenerates the bundled files from ClashKing and opens a pull request only when something changed (see [Game data pipeline](#game-data-pipeline)).

### Widgets
- **Three styles** per widget: **List** (a progress bar per timer), **Grid** (progress rings with the building icon) and **Nothing** (black, dot-matrix, one red accent).
- **Five widgets**: **Timers** (the full list or grid), **Next up**, **Road to max**, **Clan war** and **League and war stars** with a scrolling battle log (the last two need Online data). The picker shows a preview of each.
- **Next up** shows the job that finishes first, with a live countdown and the time it ends, for one account or, with **Multi**, one row per registered account in a scrolling list, with a progress ring around the icon. Choose what it follows (builders, Laboratory, pets, Builder Base). Its width stops at about four columns.
- **Five themes**: Material You, Classic, Dark, Material dark and Light, set as a default in Settings and overridable per widget (Nothing keeps its own look).
- Live per-second countdowns, scrolling at any size, goblin badges, helper assignment (Builder's Apprentice and Lab Assistant) with predicted finish times, and exact alarms for re-rendering at completion edges.
- A picker asks which account each widget should show. The Grid style shows idle slots too, like the List.
- **Stack accounts**: a switch in the setup of the Timers and Road to max widgets. The widget keeps its layout and shows one account at a time; tap the name at the top to switch to the next one. Small dots after the name show how many accounts there are and which one you are on.
- The footer shows each helper's availability, or **Auto recurring** while it is on a job with the game's auto recurrence turned on. The event Goblin Builder's job shows his picture in the round slot at the end of the row.

### Interface
- **Four tabs**: Timers, Progress, Clash and Settings (sub-tabs: Progress has Road to max and Bedtime level up; Clash has Events; Settings has Settings, Personalization and Support), with swipe to switch.
- **Six app looks** in **Settings > Personalization > App look**: Material You (follows your phone), Material light and Material dark (always light or always dark, whatever the phone is set to), and the fixed Clean, Classic and Game palettes. Widgets have their own theme.
- Material You colour on Android 12+, a themed launcher icon on Android 13+, a navigation rail on tablets and a two-column Timers screen on wide displays.
- Spring-based tab swiping, a header that slides with the tabs, and a floating pill tab bar (switch it off in Personalization for a docked bar) that hides while you scroll down and returns on scrolling up (all of it off with the phone's "Remove animations" setting).
- A subtle wiggle and light haptic feedback when you press cards, and a small tick when you change tab (a firmer one for a tab, a lighter one for a sub-tab; it follows the phone's touch feedback setting).
- **Scroll motion blur** (Android 13+, on by default): lists and the swipe between pages blur a little in the direction they move, more the faster you scroll. A three-step slider in **Settings > Personalization** sets it to Off, Low or High. If scrolling looks choppy on a weaker phone, the app suggests turning it off once; it never turns it off by itself.
- **Glass look** (optional, off by default, Android 12+): the floating tab bar blurs and tints the page behind it with a light rim, in three strengths. Switch it on in **Settings > Personalization > Tab bar**.
- In Personalization, **App look** and **Widget compatibility** (the widget theme, shown with colour dots like the app looks) are collapsible cards that open one at a time.
- A **monthly support popup** (star on GitHub, share the app, discuss on Reddit, join the Telegram group): at most once a month, at least 14 days apart, after the app has been in use for a minute, and never again once all four buttons have been used. It needs no extra permission and sends nothing anywhere.
- Lilita One for headings and numbers; filter chips that get out of the way as you scroll.
- **Languages**: English and Russian, chosen in **Settings > Language**. New text is added in English first. See [Adding a language](CONTRIBUTING.md#adding-a-language).

### Clash Companion (optional)
- **In-game import button**: while Clash of Clans is open, a small golden button offers a one-tap import of the village you copied (**Settings > Data Export > Copy**). It is a normal import, so the main app never opens. Tap to import, drag to move it (the spot is remembered), double-tap to hide it until you reopen the game. A green or red mark shows the result.
- A matching **Paste JSON** notification action is shown while the game is open.
- It needs the **Clash Companion accessibility service** (switch it on from the permission popup or **Settings > Import assistant**). The service only receives "which app is in front" events: it cannot read the screen, and nothing is sent anywhere. Android cannot tell the home village from a battle, so the button also shows in battles; double-tap to get rid of it. Sideloaded installs on Android 13+ may first need **App info > ⋮ > Allow restricted settings**.

### Shizuku auto-import (optional)
- With [Shizuku](https://shizuku.rikka.app/) running (wireless debugging, no root), tapping **Copy** in Clash of Clans imports your village by itself. Turn it on in **Settings > Shizuku auto-import**.
- It reads the clipboard only while Clash of Clans is open, and only keeps village data. While it works, the in-game import button is hidden; the button returns if Shizuku stops.

### Notifications
- **Event alerts**: when Clan Games, Raid Weekend, CWL signup or wars start, and 1 hour, 6 hours or 1 day before they end (season end and league reset: before they happen). Choose the events and the lead time in **Settings > Event alerts**; the event sound is a bundled file you can replace. Finish alerts when a builder, the lab or a pet is free, with the Clash of Clans sound; a Clock Tower ready alert; an optional idle reminder (off by default).
- **Separate villages**: in **Settings > Notifications** the Town Hall village and the Builder Base have their own alert switches. Turn Builder Base off (builders, Star Laboratory, Clock Tower) and you still get Town Hall alerts, or the other way round.
- **Alert tap:** a switch in **Settings > Notifications** decides whether tapping a finish alert opens Clash of Clans or this app; the button on the alert opens the other one.
- **Developer options** (tap the Settings tab 11 times) has a sound check: send a real test notification on each channel or play each sound file, including the title-screen easter eggs.
- A switch makes alerts follow Do Not Disturb (default) or ring through it like an alarm.

### Updates, support and diagnostics
- **Update notification**: a background check (about every 12 hours, online only) posts one notification when a new release is out, even if the app is closed.
- **In-app update**: **Settings > Support > About > Check for updates** looks up the latest GitHub release, shows what is new, downloads the APK and hands it to Android's installer. Builds use a fixed signing key, so updates install over the old version. [Obtainium](https://github.com/ImranR98/Obtainium) also works: add `https://github.com/Killersparrow1/clash-Trackers`.
- **Troubleshooting and FAQ**: see [Troubleshooting & FAQ](#troubleshooting--faq).
- **Issues and feature requests** open [GitHub Issues](https://github.com/Killersparrow1/clash-Trackers/issues/); *Report an issue* copies a diagnostic report first. **Settings > Support** also links to the [Telegram group](https://t.me/clashtrackers).
- **Diagnostics**: a health checklist (saved village, notifications, exact alarms, battery restriction, icons) and a copyable report with app, Android, launcher and widget info (including how each widget last drew), device state (memory, storage, battery saver, standby bucket, network), what decides alert sounds (channels, Do Not Disturb, volumes), the Shizuku watcher, whether the game is installed, recent activity and the last crash. It never includes your player tag, name or clipboard text.
- A short toast on launch asks you to connect when there is no internet.

### Privacy
- No account, no ads, no tracking. Your village data stays on the phone.
- The internet is used for: the update check and APK download from GitHub, game data and pictures from `assets.clashk.ing` (and the GitHub copy in Clash-Trackers_assets), and event dates from `api.clashk.ing`. None of these requests carry your village, player tag or name.
- **Only if you turn on Online data:** requests to the official Clash of Clans API through the [RoyaleAPI proxy](https://docs.royaleapi.com/proxy.html) (`cocproxy.royaleapi.dev`) carry your own key and the player or clan tag being looked up. Nothing is sent until a key is saved.
- The clipboard is read when you tap **Sync** or open the app, and only a Clash of Clans village export is used.

---

## Quick setup

1. **Get the APK** from the latest [release](https://github.com/Killersparrow1/clash-Trackers/releases/latest), through Obtainium, or build it with GitHub Actions. Every release has two files: `ClashTrackers-CT<version>.apk` (everything, including the Clash Companion) and `ClashTrackers-CT<version>-PlayProtectSafe.apk` (the same app without the accessibility service). If Google Play Protect shows "App blocked to protect your device" for the first one, install the PlayProtectSafe one. They share the package name and signing key, so either installs over the other, and each updates itself to its own kind.
2. **Open Clash of Clans**: **Settings > Data Export > Copy**.
3. **Open Clash Trackers**: the village syncs automatically (or tap **Import village from clipboard**).
4. **Add a widget**: long-press the home screen, choose **Widgets > Clash Trackers**, pick the account, style and theme.
5. **More accounts**: switch account in Clash of Clans, copy its export and open the app again.
6. **Notifications**: turn on finish alerts in **Settings > Notifications**.

---

## How the data flows

| What | Source | Stored | Fallback |
|---|---|---|---|
| Costs, times, levels, counts | ClashKing `static_data.json` | `max_data_downloaded.json` (replaced only after validation) | Data bundled in the app |
| Names (EN, RU) and upgrade times | Bundled, regenerated from ClashKing | App assets | n/a |
| Pictures | `assets.clashk.ing` | `remote_icons/` in app storage | Built-in icons |
| Raid weekend, season end | `api.clashk.ing/v2/dates` | `clashking_dates.json` | Built-in schedule |
| Clan Games, CWL, league reset | Built-in schedule (UTC) | n/a | `events.json` overrides (also a picture) |
| Your village and timers | Clash of Clans export | App storage (DataStore) | n/a |

Raid weekend and season end use the API only while the cached answer is fresh (under 14 days old) and sane; otherwise the built-in schedule takes over.

---

## Architecture

```
clash-trackers/
├── app/src/main/java/com/killersparrow1/clashtrackers/
│   ├── core/      # Pure Kotlin: parser, boost and timer engines, plan logic, events
│   │   ├── ClashKingData.kt    # ClashKing static_data.json -> the app's game data format
│   │   ├── ClashKingDates.kt   # /v2/dates parsing and the cached dates model
│   │   ├── GameEvents.kt       # Event schedule (API dates first, algorithm as fallback)
│   │   ├── RoadToMax.kt, Bedtime.kt, TimerEngine.kt, BoostEngine.kt, ExportParser.kt ...
│   ├── data/      # DataStore state, game data store (validated, atomic install)
│   ├── online/    # Optional official API client (key store, models, profile, clan, war, raid)
│   ├── update/    # DataUpdater, ClashKingDatesStore, RemoteIcons, EventsStore, AppUpdater, Connectivity
│   ├── ui/        # Compose Material 3 Expressive screens (Timers, Plan, Clash, Settings, About)
│   ├── widget/    # RemoteViews widgets, renderers, account picker
│   ├── notify/ sync/ locale/ crash/
├── app/src/test/  # Unit tests (parser, engines, game data conversion, dates, localisation)
├── tools/         # Node generators that build the bundled game data from ClashKing
└── .github/workflows/  # build-apk.yml, update-game-data.yml, update-downloads-chip.yml
```

### Game data pipeline
`tools/gen_*_ck.cjs` convert ClashKingAssets into `max_data.json`, `upgrade_times.json`, `names.json`, `names_ru.json` and `icon_paths.json`. `ClashKingData.kt` does the same conversion on the phone for downloaded updates; keep the two in step. The weekly **Update game data** workflow runs the generators and opens a pull request to `main` only when the output changed, and refuses results with fewer Town Halls or a drop of more than 10% in items.

---

## Building from source

**Cloud build:** push to your fork, open **Actions > Build APK > Run workflow** and download `ClashTrackers-debug-apk`. CI runs the unit tests first.

**Local build:** Android SDK (Platform 37, Build-Tools 36) and JDK 21+.

```sh
git clone https://github.com/Killersparrow1/clash-Trackers.git
cd clash-Trackers
./gradlew :app:testDebugUnitTest
./gradlew assembleDebug
```

---

## Troubleshooting & FAQ

### General issues

Before reporting an issue, try these steps:

1. Clear the app's cache and data.
2. Uninstall Clash Trackers and install it again.
3. If the issue still persists, report it on [GitHub Issues](https://github.com/Killersparrow1/clash-Trackers/issues) or ask for help in our Telegram group.

### Importing your village

**Nothing happens when I open the app.**
In Clash of Clans go to **Settings > Data Export > Copy**, then open Clash Trackers. Only a real village export is used, and each export is used once. If you already imported it, copy it again. You can also tap **Import village from clipboard**.

**It says the clipboard has no village.**
Something else was copied after the export. Copy the export again and open the app straight away.

**I play with more than one account.**
Switch account in Clash of Clans, copy its export and open the app again. Every export carries a player tag, so each tag becomes its own account.

**My timers look old.**
The app shows the village as of your last export. Copy a fresh export after you start or collect upgrades.

### Widgets

**A widget shows old or wrong times.**
- Allow exact alarms: **Settings > Apps > Clash Trackers > Alarms & reminders**.
- Set the app's battery usage to **Unrestricted** so the phone doesn't freeze the widget.
- Remove the widget and add it again.
- Open the app once after a reboot.

**A timer keeps counting after it finished.**
The widget redraws when a job finishes. If your phone delayed that redraw, open the app or wait for the next refresh. Turning off battery restriction for the app prevents it.

**The widget font or numbers look different from the app.**
Some launchers ignore the font a widget asks for. This depends on the launcher, not on the app.

**The widget is missing from the picker.**
Restart the launcher, or reboot the phone after an update.

### Notifications

**I get no alerts when an upgrade finishes.**
- Allow notifications for the app.
- Allow exact alarms and set battery usage to **Unrestricted**.
- Check the switches in **Settings > Notifications**. The Town Hall village and the Builder Base have separate switches.
- Alerts follow Do Not Disturb by default. Change this in the same screen.

**The alert sound is too loud or startles me.**
Open Android's notification settings for Clash Trackers, pick the channel (for example finish alerts) and change its sound or volume there.

**Tapping an alert opens the wrong app.**
**Settings > Notifications** has a switch that decides whether a tap opens Clash of Clans or Clash Trackers. The button on the alert opens the other one.

### Clash Companion (in-game import button)

**The golden button doesn't show.**
- Switch on the **Clash Companion** accessibility service (**Settings > Import assistant**).
- On Android 13 and newer, sideloaded apps may first need **App info > ⋮ > Allow restricted settings**.
- If you double-tapped the button to hide it, reopen the game.

**Google Play Protect blocks the install.**
Install the **PlayProtectSafe** APK from the release. It is the same app without the accessibility service, and it installs over the other one.

**Does the service read my screen?**
No. It only learns which app is in front, and nothing is sent anywhere.

### Shizuku sync issues

If Shizuku sync isn't working:

- Make sure Shizuku is running and connected through **Wireless Debugging**.
- If you're using Shizuku's rooted mode, switch to the **Wireless Debugging method** instead. Rooted mode is not supported for this feature.
- Turn it on in **Settings > Shizuku auto-import**, and grant the permission in the Shizuku app.
- Shizuku stops when the phone restarts, so start it again after a reboot.

### Online data and profile

**The profile, war or Stats cards are empty.**
Online data is off until you save your own key in **Settings > Online data**. Create the key on the [Clash of Clans developer site](https://developer.clashofclans.com) and allow the address the screen lists.

**It shows "last saved data".**
The game servers can't be reached or are in maintenance. Pull down to refresh later. Timers are not affected, because they come from the export.

**Is my key safe?**
It stays on the phone, is left out of backups and is never logged.

### Road to max and progress

**The percentages differ from another site.**
They are an estimate from your export plus ClashKing's game data. Potions, helpers, events and the Gold Pass are not counted. See *How Road to max is calculated* in the README.

**An item I just upgraded still shows the old level.**
Copy a fresh export. An upgrade in progress is not counted as done.

**New Town Hall or items are missing.**
**Settings > Game data > Check for new data** downloads the latest data without an app update.

### Updates

**How do I update?**
**Settings > Support > About > Check for updates** downloads the new APK and hands it to Android's installer. [Obtainium](https://github.com/ImranR98/Obtainium) also works.

**The update won't install over my version.**
Android only updates over an app with the same signing key. Debug builds (the `.dev` package) are a separate app and don't update the release one.

### Other questions

**Does the app need an account or collect data?**
No. There is no account, no ads and no tracking. Your village stays on the phone.

**Does it work on iPhone?**
No, it is an Android app.

**Is it official?**
No. It is unofficial and not endorsed by Supercell. See the Fan Content Policy at www.supercell.com/fan-content-policy.

**The app is not in my language.**
English and Russian are available in **Settings > Language**. See [Adding a language](CONTRIBUTING.md#adding-a-language) to help.

### Reporting a bug

If the issue persists, open **Settings > Support > About > Report an issue**. The diagnostic report is copied for you. The bug form on GitHub asks for:

- A short description, with the steps to reproduce it if you can.
- Your phone and app version.
- The diagnostic report (paste it; it never includes your player tag or name).
- A screenshot or screen recording.

Please don't paste your village export, because it contains your player tag. This helps contributors investigate the problem faster.

### Still need help?

Report the issue on [GitHub Issues](https://github.com/Killersparrow1/clash-Trackers/issues) or reach out to the community through our Telegram group. We're happy to help!

---

## Permissions

| Permission | Purpose |
|---|---|
| `INTERNET` | Game data, pictures and event dates from ClashKing, the update check and download from GitHub, and (only with a key saved) the official game API. |
| `ACCESS_NETWORK_STATE` | Detects whether the phone is online, for the launch toast. |
| `USE_EXACT_ALARM` / `SCHEDULE_EXACT_ALARM` | Exact alarms to re-render the widget when upgrades finish. |
| `POST_NOTIFICATIONS` | Finish, Clock Tower and idle alerts. |
| `RECEIVE_BOOT_COMPLETED` | Reschedules alarms after a reboot. |
| `REQUEST_INSTALL_PACKAGES` | Hands a downloaded update to Android's installer. |
| Shizuku permission (granted in the Shizuku app, not a manifest permission) | Optional auto-import only: lets a small helper read the clipboard while Clash of Clans is open. |
| Accessibility service (user-enabled, not a manifest permission) | Clash Companion only: learns when Clash of Clans is in front. Window-change events only; it never reads screen content. |

---

## Credits

- **[ClashKing](https://clashk.ing)**: game data, names, upgrade times and pictures from [ClashKingAssets](https://github.com/ClashKingInc/ClashKingAssets) (GPL-3.0, data only; no code copied; our copy of the files the app uses lives in [Clash-Trackers_assets](https://github.com/Killersparrow1/Clash-Trackers_assets)), and event dates from the [ClashKing API](https://api.clashk.ing/swagger/index.html). Thank you to the ClashKing team.
- **[Supercell Fan Kit](https://fankit.supercell.com)**: the profile pictures (emotes) and some game pictures, used under Supercell's Fan Content Policy.
- **[Clash of Clans Wiki (Fandom)](https://clashofclans.fandom.com)**: upgrade costs, times and levels of the newest crafted defenses, copied from the community wiki. Thank you to its editors.
- **Design ideas**: Material 3 UI ideas from [Hy4ri/clash-timers](https://github.com/Hy4ri/clash-timers/tree/feat/material-app-ui).
- **[RoyaleAPI](https://royaleapi.com)**: the [proxy](https://docs.royaleapi.com/proxy.html) that connects the app to the official Clash of Clans API. Thank you to the RoyaleAPI team.
- **Built-in icons** (shown until the current pictures download) and the Study Soup and Clock Tower level images: [clash-of-clans-data](https://github.com/chiefpansancolt/clash-of-clans-data) by Christopher Pezza (MIT). This is the only thing still taken from that package.
- **Scroll motion blur**: modelled on the blur in [Essentials](https://github.com/sameerasw/essentials) by Sameera Sandakelum (MIT); a separate implementation.
- **Fonts**: [Lilita One](app/src/main/res/font/lilita_one.ttf) by Juan Montoreano and [Doto](https://github.com/oliverlalan/Doto) by The Doto Project Authors, both SIL Open Font License 1.1 (licences in `app/src/main/assets/licenses/`). The optional Clash font ([`clash_regular.ttf`](app/src/main/res/font/clash_regular.ttf), [`clash_bold.ttf`](app/src/main/res/font/clash_bold.ttf)) is Supercell's (converted from OTF to TTF outlines), taken from the [Supercell Fan Kit](https://fankit.supercell.com), and is not under the OFL or the MIT licence; it is used under Supercell's Fan Content Policy.

Thank you to everyone on [r/ClashOfClans](https://www.reddit.com/r/ClashOfClans/) who tried the app, reported bugs, shared test exports and suggested features. Contributions are welcome; see [CONTRIBUTING.md](CONTRIBUTING.md).

---

## License

The source code is licensed under the [MIT License](LICENSE). Game assets, names, logos and audio belong to Supercell and are not covered by it; see [NOTICE](NOTICE) for the full list: the ClashKing data, the fonts (SIL OFL 1.1), the libraries (Apache 2.0, including Shizuku) and the Shizuku and Obtainium logos.

## Disclaimer

This material is unofficial and is not endorsed by Supercell. For more information see Supercell's Fan Content Policy: [www.supercell.com/fan-content-policy](https://www.supercell.com/fan-content-policy).

## Releasing (maintainers)

- **Dev builds:** Actions > **Build APK** > **Run workflow** on `dev`, then download the APK. Nothing is published.
- **Production:** merging into `main` runs the same build, then the **release** job waits for approval (Actions > the run > **Review deployments** > `production`). Not approving means no release.
- **After approval** it takes the next version from the newest `CT` tag as Major.Minor.Patch. Put `[major]` or `[minor]` in the merge commit message to choose (`CT3.4.2` to `CT4.0.0` or `CT3.5.0`); with neither it is a patch (`CT3.4.3`). Older two-part tags count as `X.Y.0`. It tags the built commit and publishes a GitHub Release with `ClashTrackers-CT3.4.3.apk` and generated notes.
- **One-time setup:** Settings > **Environments** > New environment `production` > **Required reviewers**, add yourself, before merging. Also enable Settings > Actions > General > **Allow GitHub Actions to create and approve pull requests** for the weekly game data pull request.
- Dev and release builds share one version rule. Builds from any branch except `main` use the package `com.killersparrow1.clashtrackers.dev` and the name **Clash Trackers Dev**, so they install **next to** the released app with their own data, widgets and permissions. Dev builds do not check for updates. Locally: `./gradlew assembleDebug -PdevBuild=true`.
