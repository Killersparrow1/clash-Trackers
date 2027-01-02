# Adding a new season of crafted defenses

Every season (about 150 days) the Crafting Station gets three new crafted defenses with three modules each. The game data
we read is no longer updated for them, so we add them by hand with a script. It takes about ten minutes.

1. **Find the ids.** In Timers, an upgrade of a new module shows as "Unknown (number)". The module ids count up by one
   (for example 102000042 to 102000050) and each defense has an id of its own (103000014, 103000015, 103000016). Rocket
   Artillery, Mini-Minion Hive and Goblin Thrower were the first set. Check the numbers against an export.
2. **Copy the tables.** Open each defense on the Clash of Clans Wiki (Fandom), the Home Village page
   (`.../wiki/<Name>/Home_Village`), and copy the three module tables ("Module 1: ...", "Module 2: ...", "Module 3: ...").
3. **Make a text file** (anywhere, for example `season.txt`). Before each defense add a header line, then paste its three
   tables:
   ```
   # Rocket Artillery | 103000014 | 102000042
   Module 1: Hitpoints
   ...pasted rows...
   Module 2: Damage
   ...
   # Mini-Minion Hive | 103000015 | 102000045
   ```
   The header is `# name | defense id | id of its first module`.
4. **Run the script** from the root of this repository, with a local copy of `static_data.json` from `Clash-Trackers_assets`:
   ```
   node tools/add_crafted_season.cjs season.txt path/to/static_data.json new_static_data.json --assets path/to/Clash-Trackers_assets/assets
   ```
   `--assets` is optional; it checks that the pictures exist.
5. **Read the report.** It lists every module it read, and problems such as a missing level, a cost that does not go up or
   a Town Hall that goes down. With a problem, nothing is written. It also lists names missing from `names.json`,
   `names_ru.json` and `names_hi.json` (every id needs English, Russian and Hindi, or the name tests fail) and whether the
   picture folders have files.
6. **Upload** `new_static_data.json` as `assets/static_data.json` in `Clash-Trackers_assets`, together with the pictures in
   `assets/buildings/seasonal-defense/<name_with_underscores>/level_1.webp ...`. Add the missing names to the three name
   files in the app and push.
7. Road to max lists only the newest nine crafted modules, so the old season drops out by itself.

The script only adds defenses whose id is not in the file yet, so running it twice is safe.
