# Dashboard page source

`index.html` in this folder is the READABLE source of the dashboard
page. The app ships minified copies as its assets:

- Source (edit this): `dashboard-src/index.html`
- Shipped assets (generated, do not edit):
  `app/src/main/assets/dashboard/index.html` (the page, core script
  only) plus `part-radar.js` / `part-radio.js` / `part-music.js` /
  `part-settings.js` next to it (round 12: the per-screen scripts,
  loaded — and therefore parsed — only on first open of their
  screen; the qrcode library ships inside `part-music.js`)
- Minifier: `dashboard-src/minify.js` (Node, no dependencies)
- Smoke test: `dashboard-src/smoke.js` (jsdom)

In the source, part regions inside the main `<script>` are delimited
by marker comments `/*__PART__:<name>__*/` … `/*__ENDPART__*/`;
everything else is the core. The core owns the deferred loader
(`loadPart`/`loadParts`), facade stubs for the part entry points,
and every native bridge entry point (`show`, `__alarmRing`,
`__setDashActive`, `__setScreenOff`, `pauseAllPlayers`,
the first-run opener `__openDashboardFirstRun` as a stub). Note the source
file opened directly will not defer anything (the markers are just
comments there and the loader has no part files to fetch in that
layout beyond what the generated assets provide) — always test the
generated assets.

Regenerate the assets after every page change:

```sh
node dashboard-src/minify.js
NODE_PATH=<path to a node_modules containing jsdom> node dashboard-src/smoke.js app/src/main/assets/dashboard/index.html
```

The minifier is conservative (it preserves source newlines so
automatic semicolon insertion can never change, and emits strings,
template literals and regexes verbatim) and it verifies its own
work: EVERY output script (core and each part) must re-tokenize to
the exact token stream of its source segment, or it writes nothing
and fails. The smoke test loads the generated page in jsdom with
fetch stubbed (part files are served from the page's directory by a
request interceptor) and asserts the key functions exist, screen
switching works, the deferred parts load only on first open
(including cold starts straight into a deferred screen), and the
round-4 behaviours (minimal news parsing, radar tile culling,
transform-only wave animation) behave.
