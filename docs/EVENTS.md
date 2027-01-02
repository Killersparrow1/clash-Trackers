> This guide is also kept in the README of [Clash-Trackers_assets](https://github.com/Killersparrow1/Clash-Trackers_assets), where `assets/events.json` lives.

## Events list (`assets/events.json`)

The Clash tab of [Clash-Trackers](https://github.com/Killersparrow1/clash-Trackers) shows game events with countdowns. The app works out the usual events itself. **This file only adds one-off events and changes what the app already knows.** Edit it here on GitHub, commit to `main`, and phones pick it up. There is no pull request and no app update.

### How the app uses it

- Every time the app opens, it downloads `assets/events.json` from this repository's `main` branch (not more than once a minute). The last good copy is kept, so it works offline.
- GitHub serves the raw file with a short cache, so a change can take about 5 minutes to reach phones. Restart the app after that.
- A broken file is ignored and the app keeps the last good copy. A typo cannot break the app, but the change will not show either.
- If this file cannot be reached, the app falls back to `data/events.json` in the app repository.
- The app reads only two keys: `overrides` and `extra`. Any key that starts with an underscore (`_template_overrides`, `_template_extra`) is help for the editor and is ignored.
- All times are UTC, written like `2027-02-01T08:00:00Z`. The app shows them in the phone's own time.
- Limits: the file must be under 256 KB, at most 20 one-off events, a name up to 60 characters, an id up to 40.

### The two parts of the file

| Key | What it is for |
| --- | --- |
| `extra` | One-off events (a special event, a sale, a season event). Shown from the moment they are in the file; they start counting down to their start, and are hidden when they end. |
| `overrides` | Changes to the built-in events the app already knows (dates, times, picture). Empty means "use the app's usual values". |

### Add a one-off event (`extra`)

Copy the block from `_template_extra` into the `extra` list. Put a comma between events.

```json
{
  "id": "clan_rush_2701",
  "name": "Clan Rush",
  "start": "2027-01-14T08:00:00Z",
  "end": "2027-01-20T08:00:00Z",
  "icon": "events/clan_rush.webp"
}
```

| Field | Rule |
| --- | --- |
| `id` | Unique. Put the month in it (`clan_rush_2701`). It must not be one of the built-in ids below. If you leave it out, the name is used. |
| `name` | Shown as the card title. Required. |
| `start`, `end` | UTC date and time. `end` must be after `start`. Supercell usually gives dates only; the app has used 08:00 UTC (the daily change) for both, with `end` at 08:00 the day after the last date. An event described as "24 hours" ends 24 hours after it starts. |
| `icon` | Optional picture, see below. Without it the event shows the default trophy medal. |

An event that is wrong in a way the app can read (no name, `end` before `start`, id equal to a built-in id) is silently left out.

### Change a built-in event (`overrides`)

Copy the block for the event from `_template_overrides` into `overrides`, and keep only the keys you want to change. Keys you leave out keep the app's usual value.

| Event | Id | Keys | Usual value today |
| --- | --- | --- | --- |
| Clan Games | `clan_games` | `day`, `hour`, `lengthDays` | day 22, 08:00, 6 days |
| Raid Weekend | `raid_weekend` | `weekday`, `hour`, `lengthDays` | Friday (5), 07:00, 3 days |
| CWL sign-up and preparation | `cwl_signup` | `day`, `hour`, `lengthDays` | day 1, 08:00, 3 days |
| CWL war days | `cwl_wars` | `day`, `hour`, `lengthDays` | day 4, 08:00, 7 days |
| Season end (and Gold Pass end) | `season_end` | `day`, `hour` | day 1, 08:00 |
| League reset | `league_reset` | `anchor`, `periodDays` | from 2025-11-03T05:00:00Z, every 28 days |

Allowed values (anything outside is ignored): `day` 1 to 28 (day of the month), `hour` 0 to 23, `lengthDays` 1 to 31, `weekday` 1 (Monday) to 7 (Sunday), `periodDays` 1 to 365, `anchor` a UTC date and time.

Every built-in event can also take an `icon`.

Example: Clan Games start on the 20th at 09:00 UTC, last 5 days, with a new picture:

```json
"overrides": {
  "clan_games": { "day": 20, "hour": 9, "lengthDays": 5, "icon": "events/clan_games.webp" }
}
```

Good to know:

- The Raid Weekend and the season end use the app's usual schedule (the app no longer asks ClashKing for dates). If Supercell changes them, set the schedule keys for `raid_weekend` or `season_end` in `overrides`. An `icon` on its own changes nothing else.
- These settings apply to every month. If only one month is different, add that month as a one-off event in `extra`, or change it and change it back afterwards.
- Phones show a one-off event in the same list, sorted by how soon it starts or ends. Event alerts (if switched on in the app) also cover one-off events.

### Pictures for events

`icon` is a path inside `assets/` of this repository, written **without** the `assets/` part:

- `troops/super_dragon/icon.webp` means the file `assets/troops/super_dragon/icon.webp`.
- Use a picture that is already here (troops, heroes, pets, decorations, resources, buildings, and so on), or upload your own, for example to `assets/events/`.
- Rules: only letters, digits and `_ - . / '`, no `..`, and the name must end in `.webp`. Under 200 characters.
- Your own pictures: transparent WebP, about 320 x 320 pixels, under about 200 KB (the app will not load more than 300 KB). Remove any watermark first (AI image tools add one in the corner).
- If the path is wrong or the file is missing, the app shows the bundled picture (the trophy medal for one-off events), so a mistake never breaks the list.
- Do not overwrite a picture under the same name. Phones that have already shown it keep their saved copy. Upload it under a new name and change the path.
- Phones with an older version of the app ignore `icon` (the picture support is new) and show the default medal. They still show the event and its countdown.

### Checklist for a new month

1. Read the month's calendar post on Supercell's Clash of Clans news blog (https://supercell.com/en/games/clashofclans/blog/). Look again later in the month for posts that change a date.
2. Add each event as one-off in `extra`. Skip what the app already covers by rule (Clan Games, CWL, Raid Weekend, season end, league reset) unless Supercell moves them. Skip skins, scenery and cosmetics.
3. For each event pick a picture, or upload one to `assets/events/`.
4. Check the JSON is valid (paste it into any JSON checker, or look for a missing comma or quote).
5. Commit to `main`. Wait about 5 minutes, restart the app, open the Clash tab.
6. Delete events that have ended now and then. The app hides them anyway.

### Automatic check

The workflow `.github/workflows/validate.yml` checks `assets/events.json` and `assets/static_data.json` every time you commit them. Open the **Actions** tab (or look for the red cross next to the commit) and read the messages: it points at the exact problem (invalid JSON, an unknown event id, a value out of range, an `end` before `start`, a picture that does not exist). A green tick means the app will read the file as you meant it.

### If an event does not show

- Has 5 minutes passed and has the app been fully closed and opened again?
- Is the JSON valid? (A missing comma makes the app ignore the whole file.)
- Is `end` later than `start` and later than now?
- Is the `id` different from every built-in id in the table above?
- Is the file at exactly `assets/events.json` on the `main` branch?
- Picture missing? Check the path, the `.webp` ending and that the file exists at `assets/<path>`.
