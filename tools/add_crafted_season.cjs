#!/usr/bin/env node
// Adds a season's crafted defenses to static_data.json from level tables copied out of the Clash of Clans wiki.
//
//   node tools/add_crafted_season.cjs <pasted.txt> <static_data.json in> <static_data.json out> [--assets <assets folder>]
//
// <pasted.txt> holds, for each defense, one header line and the three module tables pasted as they are on the wiki page:
//
//   # Rocket Artillery | 103000014 | 102000042
//   Module 1: Hitpoints
//   ... table rows copied from the page ...
//   Module 2: Damage
//   ...
//   # Mini-Minion Hive | 103000015 | 102000045
//
// The header is "# name | defense id | id of its first module"; the modules get consecutive ids in the order they are pasted.
// A table row is: level, one or more values, cost, build time, experience, Town Hall (level 1 has N/A for cost, time and
// experience). The resource comes from the "Elixir", "Gold" or "Dark Elixir" heading of the cost column.
// The ids are the ones the game uses: a defense shows up as "Unknown (number)" in Timers until it is in the data.
//
// It prints a report: what it read, what looks wrong, which names are missing from the app's name files and which pictures
// are missing in the asset repository. Nothing is written when there is an error.
'use strict';
const fs = require('fs');
const path = require('path');

const args = process.argv.slice(2);
const flag = args.indexOf('--assets');
let assetsDir = null;
if (flag >= 0) { assetsDir = args[flag + 1]; args.splice(flag, 2); }
if (args.length !== 3) {
  console.error('Usage: node tools/add_crafted_season.cjs <pasted.txt> <static_data.json in> <static_data.json out> [--assets <assets folder>]');
  process.exit(2);
}
const [pastedFile, inFile, outFile] = args;

const errors = [];
const notes = [];
const fail = (m) => errors.push(m);

const RESOURCES = ['Dark Elixir', 'Elixir', 'Gold'];
const ROW = /^(\d+)\s+(.+?)\s+(N\/A|[\d,]+)\s+(N\/A|(?:\d+d)?(?:\s*\d+h)?(?:\s*\d+m)?)\s+(N\/A|\d+)\s+(\d+)\s*$/;

function seconds(t) {
  let s = 0;
  for (const m of t.matchAll(/(\d+)\s*([dhm])/g)) s += Number(m[1]) * { d: 86400, h: 3600, m: 60 }[m[2]];
  return s;
}

// ---- read the pasted text
const defenses = [];
let defense = null;
let module_ = null;
for (const raw of fs.readFileSync(pastedFile, 'utf8').split(/\r?\n/)) {
  const line = raw.trim();
  if (!line) continue;
  let m = line.match(/^#\s*(.+?)\s*\|\s*(\d+)\s*\|\s*(\d+)\s*$/);
  if (m) { defense = { name: m[1], id: Number(m[2]), firstModule: Number(m[3]), modules: [] }; defenses.push(defense); module_ = null; continue; }
  if (!defense) continue;
  m = line.match(/^Module\s*(\d+)\s*:\s*(.+)$/i);
  if (m) { module_ = { n: Number(m[1]), label: m[2].trim(), resource: null, levels: [] }; defense.modules.push(module_); continue; }
  if (!module_) continue;
  m = line.match(ROW);
  if (m) {
    const values = m[2].split(/\s+/).filter((x) => x !== 'N/A');
    module_.levels.push({
      level: Number(m[1]), values,
      cost: m[3] === 'N/A' ? 0 : Number(m[3].replace(/,/g, '')),
      time: m[4] === 'N/A' ? 0 : seconds(m[4]),
      th: Number(m[6]),
    });
    continue;
  }
  if (!module_.resource && module_.levels.length === 0) {
    const r = RESOURCES.find((x) => line === x || line.startsWith(x + ' ') || line.startsWith(x + '\t'));
    if (r) module_.resource = r;
  }
}

// ---- check what was read
if (defenses.length === 0) fail('No defense header found. Each defense needs a line like "# Rocket Artillery | 103000014 | 102000042".');
for (const d of defenses) {
  if (d.modules.length !== 3) fail(`${d.name}: found ${d.modules.length} modules, expected 3 ("Module 1: ...", "Module 2: ...", "Module 3: ...").`);
  d.modules.forEach((mod, i) => {
    const w = `${d.name} module ${mod.n} (${mod.label})`;
    mod.id = d.firstModule + i;
    if (!mod.resource) fail(`${w}: no Elixir, Gold or Dark Elixir heading found above the rows.`);
    if (mod.levels.length < 2) { fail(`${w}: only ${mod.levels.length} level rows were read.`); return; }
    mod.levels.forEach((l, j) => {
      if (l.level !== j + 1) fail(`${w}: rows are not 1, 2, 3 ... in order (row ${j + 1} says level ${l.level}).`);
      if (j > 0 && (!l.cost || !l.time)) fail(`${w} level ${l.level}: cost or time is missing.`);
      if (j > 0 && l.cost <= mod.levels[j - 1].cost && j > 1) fail(`${w} level ${l.level}: cost does not go up (${l.cost}).`);
      if (j > 0 && l.th < mod.levels[j - 1].th) fail(`${w} level ${l.level}: Town Hall goes down.`);
    });
    if (mod.levels.length !== 10) notes.push(`${w}: ${mod.levels.length} levels (earlier seasons had 10).`);
    notes.push(`${w}: ${mod.resource}, ${mod.levels.length} levels, id ${mod.id}`);
  });
}

// ---- add them to static_data.json
const data = JSON.parse(fs.readFileSync(inFile, 'utf8'));
const station = (data.buildings || []).find((b) => b._id === 1000097);
if (!station || !Array.isArray(station.seasonal_defenses)) fail('static_data.json has no Crafting Station (1000097) with seasonal_defenses.');
else {
  for (const d of defenses) {
    if (station.seasonal_defenses.some((x) => x._id === d.id)) { notes.push(`${d.name} (${d.id}) is already in static_data.json, left as it is.`); d.skip = true; continue; }
    station.seasonal_defenses.push({
      _id: d.id, name: d.name, info: '', TID: { name: '', info: '' },
      modules: d.modules.map((mod) => ({
        _id: mod.id, name: `${d.name} ${mod.label}`, upgrade_resource: mod.resource,
        levels: mod.levels.map((l) => ({
          level: l.level, required_townhall: l.th, build_cost: l.cost, build_time: l.time,
          ability_data: { values: l.values.map((v) => Number(v.replace(/,/g, '')) || v) },
        })),
      })),
    });
  }
}

// ---- names and pictures the app still needs
const root = path.resolve(__dirname, '..');
for (const lang of ['names.json', 'names_ru.json', 'names_hi.json']) {
  const f = path.join(root, 'app/src/main/assets', lang);
  if (!fs.existsSync(f)) continue;
  const names = JSON.parse(fs.readFileSync(f, 'utf8')).names;
  const en = lang === 'names.json' ? null : JSON.parse(fs.readFileSync(path.join(root, 'app/src/main/assets/names.json'), 'utf8')).names;
  for (const d of defenses) {
    for (const id of [d.id, ...d.modules.map((m) => m.id)]) {
      if (d.skip) continue;
      const label = id === d.id ? d.name : (d.modules.find((m) => m.id === id) || {}).label;
      if (!(String(id) in names)) notes.push(`MISSING in ${lang}: ${id} (${label}). Add it (the name tests need English, Russian and Hindi for every id).`);
      else if (en && names[String(id)] === en[String(id)]) notes.push(`NOT TRANSLATED in ${lang}: ${id} (${label}) is the same as English.`);
    }
  }
}
if (assetsDir) {
  for (const d of defenses) {
    const slugs = [d.name.toLowerCase().replace(/[^a-z0-9]+/g, '_'), d.name.toLowerCase().replace(/[^a-z0-9_]+/g, '-')];
    const found = slugs.find((s) => fs.existsSync(path.join(assetsDir, 'buildings/seasonal-defense', s)));
    if (!found) { notes.push(`NO PICTURES: no folder buildings/seasonal-defense/${slugs[0]} in ${assetsDir}.`); continue; }
    const files = fs.readdirSync(path.join(assetsDir, 'buildings/seasonal-defense', found)).filter((f) => /^level_\d+\.webp$/.test(f));
    notes.push(`Pictures for ${d.name}: ${files.length} files in seasonal-defense/${found} (level_1 to level_${files.length}).`);
  }
}

console.log(notes.join('\n'));
if (errors.length) {
  console.error('\nNothing written. Problems:\n- ' + errors.join('\n- '));
  process.exit(1);
}
fs.writeFileSync(outFile, JSON.stringify(data, null, 2) + '\n');
console.log(`\nWrote ${outFile}. Upload it to the asset repository as assets/static_data.json.`);
