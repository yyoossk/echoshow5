#!/usr/bin/env node
/*
 * Dashboard page smoke test (jsdom).
 *
 *   NODE_PATH=<jsdom node_modules> node dashboard-src/smoke.js <page.html>
 *
 * Loads the page with fetch/EventSource stubbed, then asserts:
 *   - the script runs and the key functions exist on window;
 *   - screen switching (show) moves the .on class;
 *   - parseNews extracts only title/link (CDATA + entities) — round 4;
 *   - loadRadar loads tiles only for the visible viewport — round 4:
 *     for a location whose bottom tile row falls off-screen it emits
 *     12 images (6 tiles × 2 layers) instead of 18, and for the
 *     default location (all rows visible) the full 18;
 *   - the deferred first-paint init (afterFirstPaint) actually runs
 *     the staged initial loads — round 4;
 *   - the first-run step (__openDashboardFirstRun) opens the
 *     settings panel and closing it reports onDashboardConfigured
 *     exactly once, and the first-launch cover (#setupcover) is
 *     shown while setup is unfinished, removed when the first-run
 *     panel opens, and never shown once setup is done — first-run
 *     flow (dashboard-only since the muse-echo removal). While the
 *     native first-run flow is pending, the page builds no wizard
 *     (the wizard is its own part and is never loaded on that path)
 *     and defers its first weather/news/today/calendar loads until
 *     the panel opens (__firstRunPanelOpened), together with the
 *     wallpaper decodes, the persisted station grid, the
 *     preconnect hints, the news tab build and the first clock
 *     render — first-run speed.
 *   - the pager has exactly 4 entries (dash/music/radio/alarm), the
 *     alarm screen builds its 7 weekday rows from the AlarmBridge
 *     state and writes edits back through it, tapping a row opens
 *     the time editor (steppers with exactly 1-minute steps edit a
 *     draft only — nothing is written until the register button is
 *     pressed, which also files the time as a preset; the preset
 *     list sets the draft on tap and deletes presets without
 *     touching any weekday's time), today's weekday label carries
 *     the accent colour and follows the date, every save toasts
 *     保存しました, the alarm screen carries the
 *     same wallpaper (bgimg + shade) as the other screens, the
 *     ringing overlay (__alarmRing) shows and its stop button
 *     reaches the bridge, and neither the core nor the settings
 *     part references any removed bridge surface (muse settings,
 *     live captions, the listen screen, the mic button) —
 *     muse-echo removal + alarm.
 *   - the settings panel's place-name field (#in-locname) and the
 *     locName config key are deleted in full (input, load/save
 *     wiring, heading use — in neither the core nor any part), the
 *     prefecture picker (#in-pref) remains, and the weather heading
 *     shows the selected prefecture's name — weather heading cleanup.
 *   - the weather hi/lo row's children cannot shrink (flex:none)
 *     and keep a wide gap, so the two temperatures can no longer be
 *     squeezed into each other — weather arrow overlap fix 2.
 *   - the memo line (.gomi) is confined to a wrapping box that can
 *     never reach the weather card's left edge, so its tomorrow
 *     half can no longer print over the hi/lo row when nothing is
 *     playing — weather arrow overlap fix 3.
 *   - the radio station grid is built lazily: empty at page load,
 *     populated the first time show('radio') runs — round 6;
 *   - fetchToday is conditional: it stores the response ETag,
 *     sends If-None-Match next time, and a 304 leaves the data
 *     (and the JSON parser) untouched — round 6;
 *   - round 7: parseNewsAsync matches parseNews (worker fallback in
 *     jsdom), the music library windows long lists to 30 rows with
 *     spacers, and __setScreenOff stops scheduler jobs (except the
 *     clock) until the screen returns.
 *   - round 8: radar reloads reuse the same tile elements (19), the
 *     equalizer starts fully stopped while silent (20), the only
 *     keyframes animate transform and no transition moves layout
 *     (17 audit), fit() is memoised on viewport size (23), and
 *     shapeWeatherAsync agrees with shapeWeather (26), and the
 *     weather icons are inline SVG, not emoji or external images (18).
 *   - round 10: preconnect hints for the fetch origins are added once
 *     after the first dash show (11), radar init/scheduler registration
 *     is deferred until openRadar (13), weather and news fetches are
 *     conditional (ETag stored per URL, If-None-Match sent, a 304 is
 *     never parsed and keeps the current display) (10), and the
 *     equalizer is fully stopped on screens that do not show it and
 *     resumes when the user navigates back (14).
 *   - round 11: music and radio initialisation is deferred until the
 *     screens are first opened (radioEnsureInit / musicEnsureInit,
 *     mirroring radar) and works identically on first open (11); and
 *     the clock job's deadline always lands on a minute boundary,
 *     including after a run (13).
 *   - round 12: the per-screen scripts (part-radar/radio/music/
 *     settings.js, sitting next to the page) are NOT loaded or parsed
 *     at page load — part-resident functions are absent and no part
 *     <script> exists — and are fetched and parsed only on first open
 *     of their screen, including a cold start straight into a
 *     deferred screen (store.mode = radio / music) without visiting
 *     home first; loading is idempotent (one script element per part,
 *     opening twice does not reload or break) (1). The last news and
 *     the built station list are persisted: a persisted copy renders
 *     before any fetch resolves, fresh data replaces it wholesale,
 *     and corrupt persisted data is ignored (2). Weather icons are
 *     defined once as SVG <symbol>s in a sprite and referenced with
 *     <use> per forecast row, in the main renderer and the worker
 *     alike (3).
 * The part files are served to jsdom by a request interceptor that
 * maps part-*.js URLs to the files next to the page (in the app they
 * are sibling assets loaded by relative URL from the same folder).
 * Exits non-zero on the first failed assertion count > 0.
 */
"use strict";
const fs = require("fs");
const path = require("path");
const { JSDOM, requestInterceptor } = require("jsdom");

const file = process.argv[2];
if (!file) { console.error("usage: smoke.js <page.html>"); process.exit(2); }
const html = fs.readFileSync(file, "utf8");
const pageDir = path.dirname(path.resolve(file));

let failures = 0;
function assert(cond, label) {
  if (cond) console.log("ok   - " + label);
  else { failures++; console.log("FAIL - " + label); }
}

/* Serve the deferred part scripts from the page's own directory;
   every other subresource gets an empty body (wallpapers etc.). */
const partInterceptor = requestInterceptor(async (request) => {
  const m = /\/(part-(?:radar|radio|music|settings|wizard)\.js)$/.exec(request.url);
  if (m) {
    return new Response(fs.readFileSync(path.join(pageDir, m[1])),
      { headers: { "Content-Type": "application/javascript" } });
  }
  return new Response("", { headers: { "Content-Type": "application/octet-stream" } });
});

const RSS_FIXTURE =
  '<?xml version="1.0" encoding="UTF-8"?><rss><channel>' +
  "<item><title>一面の見出し</title><link>https://example.com/a</link><description>説明文は使わない</description></item>" +
  "<item><title><![CDATA[CDATAの見出し]]></title><link>https://example.com/b</link></item>" +
  "<item><title>A&amp;B の見出し</title><link>https://example.com/c</link></item>" +
  "</channel></rss>";

const RADAR_FIXTURE = JSON.stringify({
  host: "https://tilecache.rainviewer.com",
  radar: { past: [{ time: 1700000000, path: "/v2/radar/1700000000" }] },
});

function makeDom(storeJson, withBridge, extraStore, bridgeExtra) {
  const errors = [];
  const dom = new JSDOM(html, {
    url: "https://localhost/",
    runScripts: "dangerously",
    resources: { interceptors: [partInterceptor] },
    pretendToBeVisual: true,
    beforeParse(window) {
      window.localStorage.setItem("echoshow5-fe-v1", storeJson || "{}");
      if (extraStore) {
        for (const k of Object.keys(extraStore)) window.localStorage.setItem(k, extraStore[k]);
      }
      if (withBridge) {
        window.__smokeConfiguredCount = 0;
        window.MuseBridge = {
          setupPhase: () => 2,
          onDashboardConfigured: () => { window.__smokeConfiguredCount++; },
        };
        if (bridgeExtra) Object.assign(window.MuseBridge, bridgeExtra);
        /* Alarm fixture: Monday on at 7:00, Wednesday off at 6:30
           (a second registered time, for the editor's chips), the
           rest off at 7:00. Writes are recorded and applied to the
           fixture so a re-read sees them, like the native store. */
        window.__smokeAlarmState = { days: [
          { on: true, hour: 7, minute: 0 },
          { on: false, hour: 7, minute: 0 },
          { on: false, hour: 6, minute: 30 },
          { on: false, hour: 7, minute: 0 },
          { on: false, hour: 7, minute: 0 },
          { on: false, hour: 7, minute: 0 },
          { on: false, hour: 7, minute: 0 },
        ] };
        window.__smokeAlarmWrites = [];
        window.__smokeStopRingingCount = 0;
        /* Preset fixture: null until first read, then seeded from
           the fixture week's distinct times (6:30 and 7:00), like
           the native store. Adds/removes are recorded. */
        window.__smokeAlarmPresets = null;
        window.__smokePresetOps = [];
        window.AlarmBridge = {
          getAlarmState: () => JSON.stringify(window.__smokeAlarmState),
          setDay: (i, on, hour, minute) => {
            window.__smokeAlarmWrites.push([i, on, hour, minute]);
            window.__smokeAlarmState.days[i] = { on, hour, minute };
          },
          stopRinging: () => { window.__smokeStopRingingCount++; },
          getAlarmPresets: () => {
            if (window.__smokeAlarmPresets === null) {
              const seen = new Set(window.__smokeAlarmState.days.map((d) => d.hour * 60 + d.minute));
              window.__smokeAlarmPresets = [...seen].sort((a, b) => a - b);
            }
            return JSON.stringify({ times: window.__smokeAlarmPresets });
          },
          addAlarmPreset: (hour, minute) => {
            window.__smokePresetOps.push(["add", hour, minute]);
            const t = hour * 60 + minute;
            if (window.__smokeAlarmPresets === null) window.AlarmBridge.getAlarmPresets();
            if (!window.__smokeAlarmPresets.includes(t)) {
              window.__smokeAlarmPresets.push(t);
              window.__smokeAlarmPresets.sort((a, b) => a - b);
            }
          },
          removeAlarmPreset: (hour, minute) => {
            window.__smokePresetOps.push(["remove", hour, minute]);
            const t = hour * 60 + minute;
            if (window.__smokeAlarmPresets === null) window.AlarmBridge.getAlarmPresets();
            window.__smokeAlarmPresets = window.__smokeAlarmPresets.filter((x) => x !== t);
          },
        };
      }
      window.fetch = (url) => {
        const u = String(url);
        if (u.includes("weather-maps.json")) {
          return Promise.resolve({ ok: true, json: () => Promise.resolve(JSON.parse(RADAR_FIXTURE)) });
        }
        if (u.includes("rss2json")) {
          return Promise.resolve({ ok: true, json: () => Promise.resolve({ status: "ok", items: [] }) });
        }
        return Promise.reject(new Error("offline in smoke test"));
      };
      window.EventSource = class { constructor() {} close() {} };
      window.addEventListener("error", (e) => errors.push(String(e.message || e.error)));
    },
  });
  return { dom, errors };
}

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
/* Poll until fn() is truthy (used to await deferred part loads and
   their knock-on effects); returns false on timeout. */
async function until(fn, timeoutMs) {
  const t0 = Date.now();
  for (;;) {
    let v = false;
    try { v = !!fn(); } catch (e) {}
    if (v) return true;
    if (Date.now() - t0 > (timeoutMs || 5000)) return false;
    await sleep(50);
  }
}

(async () => {
  // --- round 12 (1): nothing deferred is parsed at page load ---
  {
    const { dom } = makeDom(JSON.stringify({ setupDone: "1" }));
    const w = dom.window;
    await sleep(300);
    for (const name of ["radar", "radio", "music", "settings", "wizard"]) {
      assert(w.partDone(name) === false, "part-" + name + ".js is not loaded at page load (round 12-1)");
      assert(w.document.querySelector('script[src="part-' + name + '.js"]') === null,
        "no <script> for part-" + name + " exists at page load (round 12-1)");
    }
    assert(typeof w.buildStations === "undefined", "radio-resident buildStations is absent at page load (round 12-1)");
    assert(typeof w.fpRender === "undefined", "music-resident fpRender is absent at page load (round 12-1)");
    assert(typeof w.saveSettingsFromPanel === "undefined", "settings-resident saveSettingsFromPanel is absent at page load (round 12-1)");
    assert(typeof w.openWizard === "undefined", "wizard-resident openWizard is absent at page load (wizard split)");
    assert(typeof w.qrcode === "undefined", "qrcode library is deferred with the music part (round 12-1)");
    assert(typeof w.show === "function" && typeof w.__alarmRing === "function" &&
      typeof w.pauseAllPlayers === "function" && typeof w.__setDashActive === "function",
      "native bridge entry points stay in the core (round 12-1)");
    for (const name of ["radar", "radio", "music", "settings", "wizard"]) {
      const p = path.join(pageDir, "part-" + name + ".js");
      assert(fs.existsSync(p) && fs.statSync(p).size > 0, "part-" + name + ".js exists next to the page (round 12-1)");
    }
    assert(!html.includes("function buildStations"), "the generated page itself does not contain the radio part (round 12-1)");
    assert(!html.includes("function fpRenderRow"), "the generated page itself does not contain the music part (round 12-1)");
    dom.window.close();
  }

  // --- round 12 (1): cold start straight into the radio screen ---
  {
    const { dom } = makeDom(JSON.stringify({ setupDone: "1", mode: "radio" }));
    const w = dom.window;
    const ready = await until(() => w.radioInitDone === true &&
      w.document.getElementById("mgrid").children.length > 0);
    assert(ready, "cold start into radio loads the radio part and builds the grid (round 12-1)");
    assert(w.document.getElementById("scr-radio").classList.contains("on"), "cold start shows the radio screen (round 12-1)");
    assert(!w.document.getElementById("scr-dash").classList.contains("on"), "cold start never showed home first (round 12-1)");
    assert(w.partDone("radio") === true && w.partDone("music") === false && w.partDone("radar") === false,
      "cold start loads only the needed part (round 12-1)");
    // Idempotency: open again + explicit reload attempts change nothing.
    const gridCount = w.document.getElementById("mgrid").children.length;
    w.show("dash"); w.show("radio"); w.loadPart("radio"); w.radioEnsureInit();
    await sleep(200);
    assert(w.document.querySelectorAll('script[src="part-radio.js"]').length === 1,
      "the radio part is injected exactly once (round 12-1 idempotent)");
    assert(w.document.getElementById("mgrid").children.length === gridCount && w.radioInitDone === true,
      "reopening radio does not rebuild or break the grid (round 12-1 idempotent)");
    dom.window.close();
  }

  // --- round 12 (1): cold start straight into the music screen ---
  {
    const { dom } = makeDom(JSON.stringify({ setupDone: "1", mode: "music" }));
    const w = dom.window;
    const ready = await until(() => w.musicInitDone === true);
    assert(ready, "cold start into music loads the music part and initialises (round 12-1)");
    assert(w.document.getElementById("scr-music").classList.contains("on"), "cold start shows the music screen (round 12-1)");
    await until(() => w.document.querySelector("#fp-list .fempty") !== null);
    assert(w.document.querySelector("#fp-list .fempty") !== null, "cold-started music renders its empty state (round 12-1)");
    assert(typeof w.qrcode === "function", "qrcode library arrives with the music part (round 12-1)");
    dom.window.close();
  }

  // --- default location: structure, functions, switching ---
  {
    const { dom } = makeDom("{}");
    const w = dom.window;
    await sleep(300);
    for (const fn of ["show", "tick", "loadWeather", "loadNews", "parseNews", "parseNewsAsync", "newsWorkerMain", "setScreenOff", "loadRadar", "openRadar", "afterFirstPaint", "pauseAllPlayers", "schedEvery", "eqSync", "shapeWeather", "shapeWeatherAsync", "weatherWorkerMain", "fit", "addPreconnects", "condHeadersFor", "condStore", "condFetch", "radarEnsureInit"]) {
      assert(typeof w[fn] === "function", "window." + fn + " is a function");
    }

    // Round 6: the station grid is not built at page load.
    assert(w.document.getElementById("mgrid").children.length === 0, "station grid is empty at page load (lazy)");
    w.show("radio");
    await until(() => w.radioInitDone === true && w.document.getElementById("mgrid").children.length > 0);
    assert(w.document.getElementById("scr-radio").classList.contains("on"), "show('radio') turns the radio screen on");
    assert(!w.document.getElementById("scr-dash").classList.contains("on"), "show('radio') turns the dash screen off");
    assert(w.document.getElementById("mgrid").children.length > 0, "station grid is built on first radio open");
    w.show("dash");
    assert(w.document.getElementById("scr-dash").classList.contains("on"), "show('dash') returns");

    // parseNews: minimal fields only, CDATA + entities decoded.
    const items = w.parseNews(RSS_FIXTURE);
    assert(items.length === 3, "parseNews returns 3 items (got " + items.length + ")");
    assert(items[0] && items[0].title === "一面の見出し" && items[0].link === "https://example.com/a", "parseNews item 1 title/link");
    assert(items[1] && items[1].title === "CDATAの見出し", "parseNews CDATA title");
    assert(items[2] && items[2].title === "A&B の見出し", "parseNews entity title");

    // Round 7 (27): the worker-backed async parse returns the same items
    // (jsdom has no Worker, so this exercises the synchronous fallback;
    // the worker source itself must exist and be a real function).
    const aItems = await w.parseNewsAsync(RSS_FIXTURE);
    assert(aItems.length === 3 && aItems[0].title === "一面の見出し" && aItems[1].title === "CDATAの見出し",
      "parseNewsAsync returns the same 3 items as parseNews");
    assert(typeof w.__setScreenOff === "function", "window.__setScreenOff is a function");

    // Round 7 (15/20): the shipped CSS carries content-visibility for the
    // scrollable card lists, and generated/static images carry async
    // decoding hints (jsdom has no layout, so this is a source check).
    assert(html.includes("content-visibility:auto"), "content-visibility:auto is in the page CSS (round 7-15)");
    assert(html.includes("contain-intrinsic-size:auto 68px"), "station cards carry a contain-intrinsic-size (round 7-15)");
    assert(html.includes('decoding="async"'), "images carry decoding=async hints (round 7-20)");

    // Radar at the default location (Tokyo): the TOP tile row is
    // entirely above the viewport there, so 6 of 9 tiles load
    // (12 images), and the loaded rows are cy and cy+1.
    // (Round 12: the first loadRadar call loads the radar part first.)
    w.loadRadar();
    await until(() => w.document.querySelectorAll("#radar-tiles img").length > 0);
    await sleep(100);
    assert(typeof w.radarTileKeep === "function", "window.radarTileKeep is a function (after the radar part loads)");
    const imgs = w.document.querySelectorAll("#radar-tiles img");
    assert(imgs.length === 12, "radar (default location) loads 12 tile images (got " + imgs.length + ")");
    const tys = new Set();
    imgs.forEach((im) => { const m = im.src.match(/\/8\/\d+\/(\d+)\.png/); if (m) tys.add(m[1]); });
    assert(tys.has("100") && tys.has("101") && !tys.has("99"), "radar (Tokyo) loads tile rows 100+101, not 99 (got " + [...tys].join(",") + ")");

    // Round 8 (19): reloading the radar with the same frame reuses the
    // very same img elements — nothing is rebuilt or refetched.
    const before = [...w.document.querySelectorAll("#radar-tiles img")];
    w.loadRadar();
    await sleep(100);
    const after = [...w.document.querySelectorAll("#radar-tiles img")];
    assert(after.length === before.length && after.every((im, i) => im === before[i]),
      "radar reload reuses the same tile elements (round 8-19)");

    // Round 8 (20): nothing is playing at load, so the equalizer is
    // fully stopped (body.eqstop), not merely slowed.
    assert(w.document.body.classList.contains("eqstop"), "equalizer starts fully stopped when silent (round 8-20)");
    assert(html.includes("body.eqstop .eq i"), "eqstop CSS is in the page (round 8-20)");

    // Round 8 (17): the page's only keyframe animation is transform-
    // based; no transition animates a layout property.
    assert(html.includes("@keyframes eqb{0%,100%{transform:scaleY(.26)}50%{transform:scaleY(1)}}"),
      "the only keyframes animate transform only (round 8-17 audit)");
    assert(!/transition:[^;}]*\b(width|height|top|left|margin|padding)\b/.test(html),
      "no transition animates layout properties (round 8-17 audit)");

    // Round 8 (23): fit() memoises on the viewport size (source check —
    // jsdom cannot observe a skipped style write).
    assert(html.includes("fitLastW"), "fit() is memoised on viewport size (round 8-23)");
    w.fit();
    assert(w.document.getElementById("stage").style.transform.indexOf("scale(") === 0,
      "fit() sets the stage scale transform");

    // Round 8 (26): weather shaping — the synchronous fallback (jsdom
    // has no Worker) produces the full shaped result, and the async
    // entry point agrees with it.
    const wxNow = new Date(2026, 5, 15, 14, 30).getTime();
    const wxTimes = [];
    for (let h = 0; h < 24; h++) wxTimes.push("2026-06-15T" + String(h).padStart(2, "0") + ":00");
    const wxFixture = {
      current: { temperature_2m: 21.4, relative_humidity_2m: 55, weather_code: 0 },
      daily: { weather_code: [0], temperature_2m_max: [25.6], temperature_2m_min: [15.2] },
      hourly: {
        time: wxTimes,
        temperature_2m: wxTimes.map((_, i) => 10 + i),
        weather_code: wxTimes.map(() => 0),
        precipitation_probability: wxTimes.map(() => null),
      },
    };
    const shaped = w.shapeWeather(wxFixture, wxNow);
    assert(shaped.temp === 21 && shaped.cond === "晴れ" && shaped.hi === 26 && shaped.lo === 15 && shaped.hum === 55,
      "shapeWeather rounds and labels the current weather (round 8-26)");
    assert((shaped.cards.match(/hcard/g) || []).length === 4,
      "shapeWeather builds the 4 reachable hour cards (got " + (shaped.cards.match(/hcard/g) || []).length + ")");
    // Round 8 (18): weather icons are inline SVG markup — no emoji,
    // no external icon fetch.
    assert(shaped.icon.indexOf("<svg") === 0 && shaped.icon.indexOf("</svg>") > 0,
      "weather icon is inline SVG (round 8-18)");
    assert(!/[\u{1F300}-\u{1FAFF}\u{2600}-\u{27BF}]/u.test(shaped.icon),
      "weather icon carries no emoji (round 8-18)");
    assert(shaped.cards.includes("<svg"), "hour cards carry inline SVG icons (round 8-18)");
    assert(!html.includes("WICON = {"), "the old emoji icon map is gone (round 8-18)");
    // Round 12 (3): icons are <use> references into one sprite; each
    // kind is defined exactly once as a <symbol>.
    assert(shaped.icon.includes('<use href="#wx-sun"'),
      "weather icon references the sun symbol with <use> (round 12-3)");
    assert((shaped.cards.match(/<use href="#wx-/g) || []).length === 4,
      "every hour card references its icon with <use> (round 12-3)");
    assert((html.match(/<symbol id="wx-/g) || []).length === 7,
      "the sprite defines exactly 7 weather symbols (round 12-3)");
    for (const kind of ["sun", "partly", "cloud", "fog", "rain", "snow", "thunder"]) {
      assert((html.match(new RegExp('id="wx-' + kind + '"', "g")) || []).length === 1,
        "symbol wx-" + kind + " is defined exactly once (round 12-3)");
    }
    assert(w.weatherWorkerMain.toString().includes('<use href="#wx-'),
      "the weather worker emits the same <use> references (round 12-3)");
    const shapedAsync = await w.shapeWeatherAsync(wxFixture);
    // (The hour cards depend on the wall clock the async path reads
    // for itself, so only the time-independent fields are compared.)
    assert(shapedAsync.temp === shaped.temp && shapedAsync.cond === shaped.cond &&
      shapedAsync.hi === shaped.hi && shapedAsync.lo === shaped.lo && shapedAsync.hum === shaped.hum,
      "shapeWeatherAsync agrees with shapeWeather (round 8-26)");
    dom.window.close();
  }

  // --- Shunan location: the bottom tile row is off-screen ---
  {
    const { dom } = makeDom(JSON.stringify({ lat: "34.05", lon: "131.85" }));
    const w = dom.window;
    await sleep(300);
    w.loadRadar();
    await until(() => w.document.querySelectorAll("#radar-tiles img").length > 0);
    await sleep(100);
    const imgs = w.document.querySelectorAll("#radar-tiles img");
    assert(imgs.length === 12, "radar (Shunan) loads only the 12 visible tile images (got " + imgs.length + ")");
    const tys = new Set();
    imgs.forEach((im) => { const m = im.src.match(/\/8\/\d+\/(\d+)\.png/); if (m) tys.add(m[1]); });
    assert(tys.has("101") && tys.has("102") && !tys.has("103"), "radar (Shunan) loads tile rows 101+102, not 103 (got " + [...tys].join(",") + ")");
    dom.window.close();
  }

  // --- first-launch cover: hides the home until the panel opens ---
  {
    const { dom } = makeDom("{}", true, null, { setupPhase: () => 0 });
    const w = dom.window;
    await sleep(300);
    const cover = w.document.getElementById("setupcover");
    assert(cover && cover.style.display !== "none", "setup cover is shown at boot while setup is unfinished");
    let dashRet = "";
    for (let i = 0; i < 50 && dashRet !== "done"; i++) { dashRet = w.__openDashboardFirstRun(); if (dashRet !== "done") await sleep(100); }
    assert(dashRet === "done", "the first-run panel opens under the cover scenario");
    assert(cover.style.display === "none", "setup cover is removed when the first-run panel opens");
    dom.window.close();
  }
  {
    const { dom } = makeDom("{}", true, null, { setupPhase: () => 2 });
    const w = dom.window;
    await sleep(300);
    const cover = w.document.getElementById("setupcover");
    assert(cover && cover.style.display === "none", "setup cover is never shown once setup is done");
    dom.window.close();
  }

  // --- round 6: fetchToday sends If-None-Match and honours a 304 ---
  {
    const { dom } = makeDom("{}");
    const w = dom.window;
    await sleep(300);
    const calls = [];
    let jsonCalls = 0;
    w.fetch = (url, opts) => {
      calls.push({ url: String(url), headers: (opts && opts.headers) || {} });
      if (calls.length === 1) {
        return Promise.resolve({
          ok: true, status: 200,
          headers: { get: (h) => (h === "ETag" ? '"v1"' : null) },
          json: () => { jsonCalls++; return Promise.resolve({ events: [], tasks: [] }); },
        });
      }
      return Promise.resolve({
        ok: false, status: 304,
        headers: { get: () => null },
        json: () => { jsonCalls++; return Promise.reject(new Error("304 has no body")); },
      });
    };
    w.fetchToday();
    await sleep(100);
    assert(calls.length === 1 && !("If-None-Match" in calls[0].headers), "first fetchToday sends no If-None-Match");
    assert(w.todayEtag === '"v1"', "fetchToday stores the response ETag (got " + w.todayEtag + ")");
    const dataAfterFirst = w.todayData;
    assert(!!dataAfterFirst, "fetchToday parsed the first body");
    w.fetchToday();
    await sleep(100);
    assert(calls.length === 2 && calls[1].headers["If-None-Match"] === '"v1"', "second fetchToday sends the stored ETag");
    assert(jsonCalls === 1, "a 304 body is never parsed (json calls: " + jsonCalls + ")");
    assert(w.todayData === dataAfterFirst, "a 304 leaves today's data untouched");
    dom.window.close();
  }

  // --- round 7 (16): the music library list is virtualised when long ---
  {
    const { dom } = makeDom("{}");
    const w = dom.window;
    await sleep(300);
    w.show("music"); // round 11-11: the list (and its scroll listener) initialise on first open
    await until(() => w.musicInitDone === true);
    const tracks = [];
    for (let i = 0; i < 80; i++) {
      tracks.push({ id: "smoke" + i, name: "曲" + String(i).padStart(2, "0"), src: "srv", url: "",
        coverUrl: null, coverBlob: null, fav: false, lists: [], addedAt: i });
    }
    w.lib = tracks; w.fpView = "all";
    w.fpRebuildView(); w.fpRender();
    const box = w.document.getElementById("fp-list");
    let rows = box.querySelectorAll(".frow");
    assert(rows.length === 30, "virtualised library renders only a 30-row window (got " + rows.length + " of 80)");
    assert(!!box.querySelector(".fspacer"), "virtualised library uses spacer(s) for the off-window rows");
    assert(box.textContent.includes("曲00"), "virtualised window starts at the first track");
    box.scrollTop = 66 * 50;
    box.dispatchEvent(new w.Event("scroll"));
    rows = box.querySelectorAll(".frow");
    assert(rows.length === 30, "window stays 30 rows after scrolling (got " + rows.length + ")");
    assert(box.textContent.includes("曲50"), "scrolling moves the window to the scrolled-to tracks");
    assert(!box.textContent.includes("曲00"), "the first track is no longer in the DOM after scrolling away");
    dom.window.close();
  }

  // --- round 12 (1): first gear click loads the settings part and
  // opens the panel; saving preloads the radio/music parts and the
  // save completes exactly as before (panel closes, toast shows) ---
  {
    const { dom } = makeDom(JSON.stringify({ setupDone: "1" }), true);
    const w = dom.window;
    await sleep(300);
    assert(w.partDone("settings") === false, "settings part is not loaded before the first gear click (round 12-1)");
    w.document.getElementById("gear").click();
    const opened = await until(() => w.document.getElementById("panel").classList.contains("on"));
    assert(opened, "first gear click loads the settings part and opens the panel (round 12-1)");
    assert(w.partDone("radio") === false && w.partDone("music") === false,
      "opening settings alone does not load the radio/music parts (round 12-1)");
    w.document.getElementById("btn-save").click();
    const saved = await until(() => !w.document.getElementById("panel").classList.contains("on") &&
      w.document.getElementById("toast").textContent.includes("保存しました"));
    assert(saved, "settings save preloads the player parts and completes (round 12-1)");
    assert(w.partDone("radio") === true && w.partDone("music") === true,
      "settings save loaded the radio and music parts it reads (round 12-1)");
    dom.window.close();
  }

  // --- round 7 (28): screen-off stops scheduler jobs except the clock ---
  {
    const { dom } = makeDom("{}");
    const w = dom.window;
    await sleep(300);
    let runs = 0;
    w.schedEvery("smoketest", 300, () => { runs++; });
    await sleep(750);
    assert(runs >= 1, "test job runs while the screen is on (runs: " + runs + ")");
    w.__setScreenOff(true);
    assert(w.screenOff === true, "__setScreenOff(true) sets screenOff");
    const atOff = runs;
    await sleep(900);
    assert(runs === atOff, "test job does not run while the screen is off (runs: " + runs + ")");
    w.__setScreenOff(false);
    await sleep(750);
    assert(runs > atOff, "test job resumes when the screen returns (runs: " + runs + ")");
    dom.window.close();
  }

  // --- round 10 (11): preconnect hints are added after first dash show ---
  {
    const { dom } = makeDom("{}");
    const w = dom.window;
    await sleep(300);
    const links = [...w.document.querySelectorAll('link[rel="preconnect"]')];
    const hrefs = links.map((l) => l.getAttribute("href"));
    assert(links.length === w.PRECONNECT_ORIGINS.length, "preconnect links added for every fetch origin (got " + links.length + ")");
    for (const want of ["https://api.open-meteo.com", "https://api.rss2json.com", "https://api.allorigins.win", "https://api.codetabs.com", "https://api.rainviewer.com", "https://tilecache.rainviewer.com", "https://cyberjapandata.gsi.go.jp"]) {
      assert(hrefs.includes(want), "preconnect covers " + want);
    }
    w.addPreconnects();
    assert(w.document.querySelectorAll('link[rel="preconnect"]').length === links.length, "preconnect is added only once");
    dom.window.close();
  }

  // --- round 10 (13): radar init is deferred until first open ---
  {
    const { dom } = makeDom("{}");
    const w = dom.window;
    await sleep(300);
    assert(!w.radarInitDone, "radar is not initialised at page load (round 10-13)");
    assert(!w.schedJobs.radar, "radar scheduler job is not registered at page load (round 10-13)");
    w.openRadar();
    await until(() => w.radarInitDone === true);
    assert(w.radarInitDone === true, "openRadar runs the lazy radar init (round 10-13)");
    assert(!!w.schedJobs.radar, "radar scheduler job is registered on first open (round 10-13)");
    assert(w.document.getElementById("radar").classList.contains("on"), "openRadar still shows the radar screen");
    dom.window.close();
  }

  // --- round 10 (10): weather fetch is conditional; a 304 keeps the display ---
  {
    const { dom } = makeDom("{}");
    const w = dom.window;
    await sleep(300);
    const wxFixture = {
      current: { temperature_2m: 21.4, relative_humidity_2m: 55, weather_code: 0 },
      daily: { weather_code: [0], temperature_2m_max: [25.6], temperature_2m_min: [15.2] },
      hourly: { time: [], temperature_2m: [], weather_code: [], precipitation_probability: [] },
    };
    const calls = [];
    let jsonCalls = 0;
    w.fetch = (url, opts) => {
      const u = String(url);
      if (!u.includes("api.open-meteo.com")) return Promise.reject(new Error("offline in smoke test"));
      calls.push({ url: u, headers: (opts && opts.headers) || {} });
      if (calls.length === 1) {
        return Promise.resolve({ ok: true, status: 200,
          headers: { get: (h) => (h === "ETag" ? '"wx1"' : null) },
          json: () => { jsonCalls++; return Promise.resolve(wxFixture); } });
      }
      return Promise.resolve({ ok: false, status: 304,
        headers: { get: () => null },
        json: () => { jsonCalls++; return Promise.reject(new Error("304 has no body")); } });
    };
    w.loadWeather();
    await sleep(100);
    assert(w.document.getElementById("wx-temp").textContent === "21°", "weather 200 renders the temperature (round 10-10)");
    const wxUrl = calls[0] && calls[0].url;
    assert(w.condValidators[wxUrl] && w.condValidators[wxUrl].etag === '"wx1"', "weather ETag is stored per URL (round 10-10)");
    w.loadWeather();
    await sleep(100);
    assert(calls.length === 2 && calls[1].headers["If-None-Match"] === '"wx1"', "second weather fetch sends If-None-Match (round 10-10)");
    assert(jsonCalls === 1, "a weather 304 body is never parsed (round 10-10)");
    assert(w.document.getElementById("wx-temp").textContent === "21°", "a weather 304 keeps the current display (round 10-10)");
    dom.window.close();
  }

  // --- round 10 (10): news fetch is conditional; a 304 keeps the list ---
  {
    const { dom } = makeDom("{}");
    const w = dom.window;
    await sleep(300);
    w.store.newsCats = [{ label: "全体", src: "Yahoo!ニュース", url: "https://news.yahoo.co.jp/rss/topics/top-picks.xml" }];
    w.newsCat = w.store.newsCats[0].url;
    w.buildNewsTabs();
    const calls = [];
    let jsonCalls = 0;
    w.fetch = (url, opts) => {
      const u = String(url);
      if (!u.includes("api.rss2json.com")) return Promise.reject(new Error("offline in smoke test"));
      calls.push({ url: u, headers: (opts && opts.headers) || {} });
      if (calls.length === 1) {
        return Promise.resolve({ ok: true, status: 200,
          headers: { get: (h) => (h === "ETag" ? '"n1"' : null) },
          json: () => { jsonCalls++; return Promise.resolve({ status: "ok", items: [{ title: "見出し1", link: "https://example.com/1" }] }); } });
      }
      return Promise.resolve({ ok: false, status: 304,
        headers: { get: () => null },
        json: () => { jsonCalls++; return Promise.reject(new Error("304 has no body")); } });
    };
    w.loadNews();
    await sleep(100);
    assert(w.document.getElementById("news-list").textContent.includes("見出し1"), "news 200 renders the headline (round 10-10)");
    w.newsCache = {}; // the 30-min scheduler clears the cache before reloading
    w.loadNews();
    await sleep(100);
    assert(calls.length === 2 && calls[1].headers["If-None-Match"] === '"n1"', "second news fetch sends the stored ETag (round 10-10)");
    assert(jsonCalls === 1, "a news 304 body is never parsed (round 10-10)");
    assert(w.document.getElementById("news-list").textContent.includes("見出し1"), "a news 304 keeps the current list on screen (round 10-10)");
    assert(!w.document.getElementById("news-list").textContent.includes("取得できませんでした"), "a news 304 is not shown as an error (round 10-10)");
    dom.window.close();
  }

  // --- round 12 (2): persisted news renders before any fetch resolves,
  // fresh data replaces it wholesale, and the fresh copy is persisted ---
  {
    const catUrl = "https://news.yahoo.co.jp/rss/topics/top-picks.xml";
    const persisted = JSON.stringify({ url: catUrl, list: [{ title: "保存済みの見出し", link: "https://example.com/old" }] });
    const { dom } = makeDom(
      JSON.stringify({ setupDone: "1", newsCats: [{ label: "全体", src: "Yahoo!ニュース", url: catUrl }] }),
      false,
      { "echoshow5-news-v1": persisted });
    const w = dom.window;
    let resolveFetch = null;
    w.fetch = (url) => {
      const u = String(url);
      if (u.includes("rss2json")) return new Promise((res) => { resolveFetch = res; });
      return Promise.reject(new Error("offline in smoke test"));
    };
    await sleep(400);
    assert(w.document.getElementById("news-list").textContent.includes("保存済みの見出し"),
      "persisted news renders before any fetch resolves (round 12-2)");
    // Trigger the background refresh explicitly (the scheduler's route:
    // clear the in-page cache, then loadNews) with a fetch that stays
    // pending until this test resolves it.
    w.newsCache = {};
    w.loadNews();
    await sleep(100);
    assert(typeof resolveFetch === "function", "a background news fetch is in flight behind the persisted copy (round 12-2)");
    assert(w.document.getElementById("news-list").textContent.includes("保存済みの見出し"),
      "the persisted copy stays on screen while the refresh is pending (round 12-2)");
    resolveFetch({ ok: true, status: 200, headers: { get: () => null },
      json: () => Promise.resolve({ status: "ok", items: [{ title: "新しい見出し", link: "https://example.com/new" }] }) });
    await sleep(200);
    const nl = w.document.getElementById("news-list").textContent;
    assert(nl.includes("新しい見出し"), "fresh news renders when it arrives (round 12-2)");
    assert(!nl.includes("保存済みの見出し"), "fresh news replaces the persisted copy wholesale, never mixes (round 12-2)");
    const saved = JSON.parse(w.localStorage.getItem("echoshow5-news-v1") || "null");
    assert(saved && saved.list && saved.list[0] && saved.list[0].title === "新しい見出し",
      "the fresh news is persisted for the next launch (round 12-2)");
    dom.window.close();
  }

  // --- round 12 (2): corrupt persisted data is ignored ---
  {
    const { dom } = makeDom(
      JSON.stringify({ setupDone: "1", newsCats: [{ label: "全体", src: "Yahoo!ニュース", url: "https://news.yahoo.co.jp/rss/topics/top-picks.xml" }] }),
      false,
      { "echoshow5-news-v1": "{壊れたJSON", "echoshow5-stations-v1": "not json at all" });
    const w = dom.window;
    await sleep(400);
    assert(!w.document.getElementById("news-list").textContent.includes("保存済み"),
      "corrupt persisted news is ignored (round 12-2)");
    assert(typeof w.loadNews === "function" && typeof w.parseNews === "function",
      "the page still works with corrupt persisted data (round 12-2)");
    w.show("radio");
    const ready = await until(() => w.radioInitDone === true && w.document.getElementById("mgrid").children.length > 0);
    assert(ready, "corrupt persisted stations are ignored and the grid builds normally (round 12-2)");
    dom.window.close();
  }

  // --- round 12 (2): the built station list survives a relaunch ---
  {
    const first = makeDom(JSON.stringify({ setupDone: "1" }));
    const w1 = first.dom.window;
    await sleep(300);
    w1.show("radio");
    await until(() => w1.radioInitDone === true && w1.document.getElementById("mgrid").children.length > 0);
    const gridCount = w1.document.getElementById("mgrid").children.length;
    const savedRaw = w1.localStorage.getItem("echoshow5-stations-v1");
    const saved = JSON.parse(savedRaw || "null");
    assert(!!saved && typeof saved.fp === "string" && typeof saved.html === "string" && saved.html.includes("mcard"),
      "building the station grid persists its markup cache (round 12-2)");
    first.dom.window.close();

    const second = makeDom(JSON.stringify({ setupDone: "1" }), false,
      { "echoshow5-stations-v1": savedRaw });
    const w = second.dom.window;
    await sleep(300);
    assert(w.partDone("radio") === false, "the radio part is not loaded on the relaunch yet (round 12-2)");
    assert(w.document.getElementById("mgrid").children.length === gridCount,
      "persisted station cards are rendered at launch, before the radio part loads (round 12-2)");
    w.show("radio");
    await until(() => w.radioInitDone === true);
    assert(w.document.getElementById("mgrid").children.length === gridCount,
      "the persisted grid is reused (not rebuilt differently) on first radio open (round 12-2)");
    second.dom.window.close();
  }

  // --- round 10 (14): the equalizer stops on screens that do not show it ---
  {
    const { dom } = makeDom("{}");
    const w = dom.window;
    await sleep(300);
    assert(html.includes("body.eqoff .eq i"), "eqoff CSS is in the page (round 10-14)");
    const fpEl = w.document.getElementById("fplayer");
    let pausedStubbed = true;
    try { Object.defineProperty(fpEl, "paused", { configurable: true, get: () => false }); }
    catch (e) { pausedStubbed = false; }
    fpEl.src = "https://example.com/track.mp3";
    w.eqSync();
    if (pausedStubbed) {
      assert(!w.document.body.classList.contains("eqstop"), "eq runs while the file player is playing (round 10-14 setup)");
      assert(!w.document.body.classList.contains("eqoff"), "eq is allowed on the dash (now-playing eq) (round 10-14)");
      w.show("radio");
      assert(w.document.body.classList.contains("eqoff"), "eq stops when the user navigates to the radio screen while a file plays (round 10-14)");
      w.show("music");
      assert(!w.document.body.classList.contains("eqoff"), "eq resumes on the music screen (round 10-14)");
      w.show("dash");
      assert(!w.document.body.classList.contains("eqoff"), "eq resumes back on the dash (round 10-14)");
    } else {
      assert(w.document.body.classList.contains("eqoff"), "eq is off-screen stopped while silent (round 10-14)");
    }
    dom.window.close();
  }

  // --- round 11 (11): music/radio init is deferred until first open ---
  {
    const { dom } = makeDom("{}");
    const w = dom.window;
    await sleep(300);
    assert(typeof w.radioEnsureInit === "function", "window.radioEnsureInit is a function (round 11-11)");
    assert(typeof w.musicEnsureInit === "function", "window.musicEnsureInit is a function (round 11-11)");
    assert(!w.radioInitDone, "radio is not initialised at page load (round 11-11)");
    assert(!w.musicInitDone, "music is not initialised at page load (round 11-11)");
    assert(!w.schedJobs.elapsed, "elapsed job is not registered at page load (round 11-11)");
    assert(w.document.getElementById("fp-list").children.length === 0, "music list is not rendered at page load (round 11-11)");
    w.show("radio");
    await until(() => w.radioInitDone === true);
    assert(w.radioInitDone === true, "first radio open runs radioEnsureInit (round 11-11)");
    assert(!!w.schedJobs.elapsed, "elapsed job is registered on first radio open (round 11-11)");
    assert(w.document.getElementById("mgrid").children.length > 0, "station grid is built on first radio open after deferred init (round 11-11)");
    const npv = w.document.getElementById("np-vol");
    npv.value = "30";
    npv.dispatchEvent(new w.Event("input"));
    assert(w.store.musicVol === "30" && Math.abs(w.player.volume - 0.3) < 1e-9, "radio volume slider works on first open (round 11-11)");
    const elapsedJob = w.schedJobs.elapsed;
    w.radioEnsureInit();
    assert(w.schedJobs.elapsed === elapsedJob, "radioEnsureInit is idempotent (round 11-11)");
    w.show("music");
    await until(() => w.musicInitDone === true);
    assert(w.musicInitDone === true, "first music open runs musicEnsureInit (round 11-11)");
    await sleep(100);
    assert(w.document.querySelector("#fp-list .fempty") !== null, "music library renders its empty state on first open (round 11-11)");
    const fpv = w.document.getElementById("fp-vol");
    fpv.value = "40";
    fpv.dispatchEvent(new w.Event("input"));
    assert(w.store.fpVol === "40" && Math.abs(w.fplayer.volume - 0.4) < 1e-9, "music volume slider works on first open (round 11-11)");
    w.document.getElementById("fp-shuffle").click();
    assert(w.document.getElementById("fp-shuffle").classList.contains("on"), "music shuffle toggle works on first open (round 11-11)");
    dom.window.close();
  }

  // --- round 11 (13): clock minute alignment; the bridge polls are gone ---
  {
    const { dom } = makeDom("{}", true);
    const w = dom.window;
    await sleep(300);
    assert(w.schedJobs.clock && w.schedJobs.clock.align === true, "clock job is registered minute-aligned (round 11-13)");
    assert(w.schedJobs.clock.next % 60000 === 0, "clock deadline lands on a minute boundary (round 11-13)");
    w.schedJobs.clock.next = Date.now() - 1000;
    w.schedRun();
    assert(w.schedJobs.clock.next % 60000 === 0 && w.schedJobs.clock.next > Date.now(),
      "clock reschedules onto the next minute boundary after running (round 11-13)");
    assert(!w.schedJobs.micbtn, "no mic-state poll exists (the mic button is removed)");
    assert(!w.schedJobs.musepoll, "no muse-settings poll exists (the muse settings are removed)");
    dom.window.close();
  }

  // --- correctness audit: dead code / shadowed CSS stays out ---
  {
    const radarSrc = fs.readFileSync(path.join(pageDir, "part-radar.js"), "utf8");
    const musicSrc = fs.readFileSync(path.join(pageDir, "part-music.js"), "utf8");
    assert(!radarSrc.includes("function closeRadar"), "dead closeRadar is not in the radar part (audit)");
    assert(!html.includes("newsWorkerSeq"), "unused newsWorkerSeq is not in the core (audit)");
    assert(!musicSrc.includes("libDbOk"), "write-only libDbOk is not in the music part (audit)");
    assert(!html.includes("WD_CHARS"), "duplicated weekday array WD_CHARS is gone (audit)");
    assert((html.match(/#scr-dash \.shade\{/g) || []).length === 1,
      "the fully shadowed first .shade rule is gone (audit)");
    assert((html.match(/#scr-dash \.head\{/g) || []).length === 2,
      "the fully shadowed first .head rule is gone (audit)");
    assert(!html.includes(".head small"), "the .head small rule (no <small> exists) is gone (audit)");
  }

  // --- weather heading: the place-name field is deleted in full, and
  // the heading falls back to the selected prefecture's name ---
  {
    assert(!html.includes("in-locname") && !html.includes("locName"),
      "the core page carries no place-name field and no locName key (weather heading cleanup)");
    for (const part of ["part-radar.js", "part-radio.js", "part-music.js", "part-settings.js", "part-wizard.js"]) {
      const src = fs.readFileSync(path.join(pageDir, part), "utf8");
      assert(!src.includes("in-locname") && !src.includes("locName"),
        part + " carries no place-name field and no locName key (weather heading cleanup)");
    }
    const wxTimes = [];
    for (let h = 0; h < 24; h++) wxTimes.push("2026-06-15T" + String(h).padStart(2, "0") + ":00");
    const wxFixture = {
      current: { temperature_2m: 21.4, relative_humidity_2m: 55, weather_code: 0 },
      daily: { weather_code: [0], temperature_2m_max: [25.6], temperature_2m_min: [15.2] },
      hourly: {
        time: wxTimes,
        temperature_2m: wxTimes.map((_, i) => 10 + i),
        weather_code: wxTimes.map(() => 0),
        precipitation_probability: wxTimes.map(() => null),
      },
    };
    const wxNow = new Date(2026, 5, 15, 14, 30).getTime();
    // The settings panel keeps the prefecture picker and has no
    // place-name input; the heading follows the stored prefecture.
    const a = makeDom(JSON.stringify({ pref: "山口県" }));
    const aw = a.dom.window;
    await sleep(300);
    assert(aw.document.getElementById("in-locname") === null,
      "the settings panel has no place-name input (weather heading cleanup)");
    assert(aw.document.getElementById("in-pref") !== null,
      "the prefecture picker is still in the settings panel (weather heading cleanup)");
    aw.applyWeather(aw.shapeWeather(wxFixture, wxNow));
    assert(aw.document.getElementById("wx-loc").textContent === "山口県",
      "the weather heading shows the stored prefecture name (got '" +
        aw.document.getElementById("wx-loc").textContent + "')");
    a.dom.window.close();
    // A store with only coordinates (no prefecture name saved)
    // resolves to the same prefecture through the coordinates.
    const b = makeDom(JSON.stringify({ lat: "34.19", lon: "131.47" }));
    const bw = b.dom.window;
    await sleep(300);
    bw.applyWeather(bw.shapeWeather(wxFixture, wxNow));
    assert(bw.document.getElementById("wx-loc").textContent === "山口県",
      "the weather heading resolves the prefecture from the coordinates (got '" +
        bw.document.getElementById("wx-loc").textContent + "')");
    b.dom.window.close();
    // The default store resolves to Tokyo.
    const c = makeDom("{}");
    const cw = c.dom.window;
    await sleep(300);
    cw.applyWeather(cw.shapeWeather(wxFixture, wxNow));
    assert(cw.document.getElementById("wx-loc").textContent === "東京都",
      "the weather heading defaults to Tokyo (got '" +
        cw.document.getElementById("wx-loc").textContent + "')");
    c.dom.window.close();
  }

  // --- correctness audit: ICS titles are unescaped on every path ---
  {
    const { dom } = makeDom("{}");
    const w = dom.window;
    await sleep(300);
    const now = new Date();
    const dt = now.getFullYear() + String(now.getMonth() + 1).padStart(2, "0") + String(now.getDate()).padStart(2, "0");
    const ics = "BEGIN:VCALENDAR\r\nBEGIN:VEVENT\r\nDTSTART:" + dt + "T100000\r\n" +
      "SUMMARY:買い物\\, 牛乳\\; パン\r\nEND:VEVENT\r\nEND:VCALENDAR";
    const evs = w.parseIcsEvents(ics, now);
    assert(evs.length === 1 && evs[0].title === "買い物, 牛乳; パン" && evs[0].time === "10:00",
      "parseIcsEvents unescapes the SUMMARY (audit)");
    const raw = w.parseIcsRaw(ics);
    assert(raw.length === 1 && raw[0].title === "買い物, 牛乳; パン",
      "parseIcsRaw unescapes the SUMMARY the same way (audit)");
    const day = w.eventsOnDay(raw, now);
    assert(day.length === 1 && day[0].title === "買い物, 牛乳; パン",
      "eventsOnDay (day popup) shows the same unescaped title as today's list (audit)");
    dom.window.close();
  }

  // --- correctness audit: task done state is keyed by the LOCAL date ---
  {
    const prevTz = process.env.TZ;
    process.env.TZ = "Asia/Tokyo";
    // 2026-01-01 15:30 UTC is 2026-01-02 00:30 in Tokyo: the two
    // date keys differ, so a UTC-keyed done flag is observably wrong.
    const fixedMs = Date.UTC(2026, 0, 1, 15, 30);
    const { dom } = makeDom("{}", false,
      { "echoshow5-fe-v1-taskdone": JSON.stringify({ "2026-01-02|買い物": 1 }) });
    const w = dom.window;
    await sleep(300);
    const RealDate = w.Date;
    function FakeDate() { return new RealDate(fixedMs); }
    FakeDate.now = function () { return fixedMs; };
    FakeDate.prototype = RealDate.prototype;
    w.Date = FakeDate;
    w.todayData = { events: [], tasks: ["買い物"] };
    w.renderTodayBlock();
    const row = w.document.querySelector("#today .trow.task");
    assert(!!row && row.classList.contains("done"),
      "task done state is keyed by the local date, not UTC (audit)");
    if (row) row.click();
    const savedMap = JSON.parse(w.localStorage.getItem("echoshow5-fe-v1-taskdone") || "{}");
    assert(!("2026-01-02|買い物" in savedMap), "toggling a task writes the local-date key (audit)");
    w.Date = RealDate;
    if (prevTz === undefined) delete process.env.TZ; else process.env.TZ = prevTz;
    dom.window.close();
  }

  // --- bug fix: a pager-requested screen is the page's FIRST screen ---
  // Returning to the dashboard used to boot the recreated
  // page into its persisted mode (the screen the user had left) and
  // only switch to the requested screen when the native backstop got
  // to it — the old screen flashed. The boot now pulls the pending
  // mode from the bridge before its first show().
  {
    let pulls = 0;
    const { dom } = makeDom(JSON.stringify({ setupDone: "1", mode: "radio" }), true, null,
      { pendingPageMode: () => { pulls++; return "music"; } });
    const w = dom.window;
    await sleep(300);
    assert(w.document.getElementById("scr-music").classList.contains("on"),
      "boot with a pending mode shows the requested screen first (pager flash fix)");
    assert(!w.document.getElementById("scr-radio").classList.contains("on"),
      "the persisted previous screen is never shown when a mode is pending (pager flash fix)");
    assert(pulls === 1, "the pending mode is pulled exactly once, at boot (pager flash fix)");
    assert(JSON.parse(w.localStorage.getItem("echoshow5-fe-v1") || "{}").mode === "music",
      "the requested screen becomes the persisted mode (pager flash fix)");
    dom.window.close();
  }
  {
    let pulls = 0;
    const { dom } = makeDom(JSON.stringify({ setupDone: "1", mode: "radio" }), true, null,
      { pendingPageMode: () => { pulls++; return ""; } });
    const w = dom.window;
    await sleep(300);
    assert(w.document.getElementById("scr-radio").classList.contains("on"),
      "with nothing pending, boot still restores the persisted screen (pager flash fix)");
    assert(pulls === 1, "the pending mode is still pulled once when empty (pager flash fix)");
    dom.window.close();
  }
  {
    // A bridge without the new method (or no bridge at all) must not
    // break the boot: the pull is guarded and the fallback applies.
    const { dom } = makeDom(JSON.stringify({ setupDone: "1", mode: "radio" }), true);
    const w = dom.window;
    await sleep(300);
    assert(w.document.getElementById("scr-radio").classList.contains("on"),
      "a bridge without pendingPageMode boots into the persisted screen (pager flash fix)");
    dom.window.close();
  }

  // --- first-run step (dashboard-only): opens the settings panel ---
  {
    const { dom } = makeDom("{}", true);
    const w = dom.window;
    await sleep(300);
    assert(typeof w.__openDashboardFirstRun === "function", "window.__openDashboardFirstRun is a function");
    // The core stub loads the settings part first and the native
    // side retries until "done" — mirror that contract here.
    let ret = "";
    for (let i = 0; i < 50 && ret !== "done"; i++) { ret = w.__openDashboardFirstRun(); if (ret !== "done") await sleep(100); }
    assert(ret === "done", "__openDashboardFirstRun returns done (after the settings part loads)");
    const panel = w.document.getElementById("panel");
    assert(panel.classList.contains("on"), "first-run step opens the settings panel");
    assert(w.__openDashboardFirstRun() === "done", "the first-run entry point stays done once opened");
    w.document.getElementById("btn-close").click();
    assert(w.__smokeConfiguredCount === 1, "closing the first-run panel reports onDashboardConfigured exactly once");
    assert(!panel.classList.contains("on"), "closing the first-run panel closes it (no morph — there is no next step)");
    // The wizard lives in its own part: the panel's wizard button
    // reaches openWizard through it (loaded on demand).
    w.document.getElementById("btn-wizard").click();
    const wzReady = await until(() => w.document.getElementById("wizard").classList.contains("on"));
    assert(wzReady && w.partDone("wizard") === true,
      "the panel's wizard button loads the wizard part and opens the wizard (wizard split)");
    dom.window.close();
  }

  // --- first-run speed: while the native first-run flow is pending
  // (setupPhase not DONE), the page builds no wizard and starts no
  // first loads; the deferred loads start when the panel opens ---
  {
    const { dom } = makeDom("{}", true,
      { "echoshow5-stations-v1": JSON.stringify({ fp: "x", html: '<div class="stcard">局カード</div>' }) },
      { setupPhase: () => 1 });
    const w = dom.window;
    await sleep(300);
    assert(w.document.getElementById("setupcover").style.display !== "none",
      "the first-launch cover stays up while setup is unfinished (first-run speed)");
    assert(!w.document.getElementById("wizard").classList.contains("on"),
      "the page does not build the wizard when the native first-run flow drives (first-run speed)");
    assert(w.document.getElementById("wx-cond").textContent === "取得中…",
      "the first weather load has not started before the panel opens (got '" +
        w.document.getElementById("wx-cond").textContent + "')");
    assert(typeof w.__firstRunPanelOpened === "function", "the deferred-loads hook exists (first-run speed)");
    assert(w.document.getElementById("mgrid").children.length === 0,
      "the persisted station grid is not built before the panel opens (first-run speed 2)");
    assert(w.document.head.querySelectorAll('link[rel="preconnect"]').length === 0,
      "no preconnect hints are added before the panel opens (first-run speed 2)");
    // The news tab build and the first clock render are deferred
    // too: the static markup (the .nlab label, the --:-- clock)
    // must still be untouched. (Guard: near a minute boundary the
    // clock job itself may legitimately fire first.)
    assert(w.document.querySelector("#ntabs .nlab") !== null,
      "the news tabs are not built before the panel opens (first-run speed 3)");
    if (new Date().getSeconds() < 55) {
      assert(w.document.getElementById("dash-clock").textContent === "--:--",
        "the first clock render has not run before the panel opens (got '" +
          w.document.getElementById("dash-clock").textContent + "')");
    }
    const fetched = [];
    w.fetch = (url) => { fetched.push(String(url)); return Promise.reject(new Error("offline in smoke test")); };
    let ret = "";
    for (let i = 0; i < 50 && ret !== "done"; i++) { ret = w.__openDashboardFirstRun(); if (ret !== "done") await sleep(100); }
    assert(ret === "done", "__openDashboardFirstRun still returns done when setup is pending (first-run speed)");
    assert(w.document.getElementById("panel").classList.contains("on"),
      "the first-run panel opens when setup is pending (first-run speed)");
    assert(w.document.getElementById("setupcover").style.display === "none",
      "the cover lifts when the first-run panel opens (first-run speed)");
    await sleep(50);
    assert(fetched.some((u) => u.includes("api.open-meteo.com")),
      "the deferred weather load starts when the panel opens (fetched " + fetched.length + " URLs)");
    assert(w.partDone("settings") === true && w.partDone("wizard") === false &&
      typeof w.openWizard === "undefined",
      "the panel opens with the settings part only; the wizard part is never loaded (first-run speed 2)");
    assert(w.document.getElementById("mgrid").children.length > 0,
      "the persisted station grid is built once the panel is open (first-run speed 2)");
    assert(w.document.head.querySelectorAll('link[rel="preconnect"]').length > 0,
      "the preconnect hints are added once the panel is open (first-run speed 2)");
    assert(w.document.querySelector("#ntabs .nlab") === null,
      "the news tabs are built once the panel is open (first-run speed 3)");
    assert(/^\d{1,2}:\d{2}$/.test(w.document.getElementById("dash-clock").textContent),
      "the first clock render runs once the panel is open (got '" +
        w.document.getElementById("dash-clock").textContent + "')");
    dom.window.close();
  }

  // --- muse-echo removal: pager shape, no removed surfaces ---
  {
    const { dom } = makeDom("{}", true);
    const w = dom.window;
    await sleep(300);
    const btns = [...w.document.querySelectorAll("#pager button")];
    assert(btns.length === 4, "pager has exactly 4 entries (got " + btns.length + ")");
    assert(btns.map((b) => b.getAttribute("data-go")).join(",") === "dash,music,radio,alarm",
      "pager entries are dash/music/radio/alarm (got " + btns.map((b) => b.getAttribute("data-go")).join(",") + ")");
    assert(w.document.getElementById("pager-muse") === null, "the muse pager button is gone");
    assert(w.document.getElementById("micbtn") === null, "the mic button is gone");
    assert(w.document.getElementById("capbox") === null, "the live-captions box is gone");
    assert(w.document.getElementById("scr-listen") === null, "the listen screen is gone");
    assert(w.document.getElementById("tab-muse") === null, "the muse settings tab page is gone");
    assert(w.document.getElementById("tabbtn-muse") === null, "the muse settings tab button is gone");
    const settingsSrc = fs.readFileSync(path.join(pageDir, "part-settings.js"), "utf8");
    for (const bad of ["getMuseSettings", "getAllMuseSettings", "setMuseSetting", "museAction",
                       "getLiveCaptions", "LiveCaptions", "__museLive", "openMuse",
                       "micbtn", "capbox", "scr-listen", "MuseBridge.micOff"]) {
      assert(!html.includes(bad), "the page core does not reference " + bad + " (muse removal)");
      assert(!settingsSrc.includes(bad), "the settings part does not reference " + bad + " (muse removal)");
    }
    dom.window.close();
  }

  // --- weekly alarm: screen, bridge writes, ringing overlay ---
  {
    const { dom } = makeDom("{}", true);
    const w = dom.window;
    await sleep(300);
    assert(w.document.getElementById("scr-alarm") !== null, "the alarm screen exists");
    w.show("alarm");
    assert(w.document.getElementById("scr-alarm").classList.contains("on"), "show('alarm') turns the alarm screen on");
    assert(!w.document.getElementById("scr-dash").classList.contains("on"), "show('alarm') turns the dash screen off");
    const rows = w.document.querySelectorAll("#alarm-rows .arow");
    assert(rows.length === 7, "the alarm screen builds 7 weekday rows (got " + rows.length + ")");
    assert(rows[0].querySelector(".aday").textContent === "月曜日", "the first row is Monday");
    assert(rows[6].querySelector(".aday").textContent === "日曜日", "the last row is Sunday");
    assert(rows[0].querySelector(".aon").checked === true, "Monday reflects the bridge state (on)");
    assert(rows[0].querySelector(".atime").textContent === "7:00",
      "Monday reflects the bridge time 7:00 (got '" + rows[0].querySelector(".atime").textContent + "')");
    assert(rows[1].querySelector(".aon").checked === false, "Tuesday reflects the bridge state (off)");
    assert(rows[1].classList.contains("off"), "an off day row is dimmed");
    // Wallpaper: the alarm screen carries the same bgimg + shade
    // mechanism as the home, music and radio screens, lazy-loaded
    // by show() from data-bg.
    const abg = w.document.querySelector("#scr-alarm .bgimg");
    assert(abg !== null && abg.getAttribute("data-bg") === "wp-dash-1.webp",
      "the alarm screen carries a wallpaper image like the other screens");
    assert(abg !== null && abg.src.includes("wp-dash-1.webp"),
      "show('alarm') lazy-loads the alarm wallpaper (got '" + (abg && abg.src) + "')");
    assert(w.document.querySelector("#scr-alarm .shade") !== null,
      "the alarm screen carries the shade layer like the other screens");
    assert(w.document.getElementById("alarm-next").textContent.includes("次の目覚まし: 月曜日 7:00"),
      "the next-alarm label names Monday 7:00 (got '" + w.document.getElementById("alarm-next").textContent + "')");
    // The toggle writes through, and the save toasts at the bottom.
    const tue = rows[1].querySelector(".aon");
    tue.checked = true;
    tue.dispatchEvent(new w.Event("change"));
    assert(w.__smokeAlarmWrites.length === 1 && w.__smokeAlarmWrites[0].join(",") === "1,true,7,0",
      "toggling Tuesday on writes setDay(1, true, 7, 0) (got " + JSON.stringify(w.__smokeAlarmWrites) + ")");
    assert(!rows[1].classList.contains("off"), "the toggled-on row is no longer dimmed");
    const toastEl = w.document.getElementById("toast");
    assert(toastEl.textContent === "保存しました" && toastEl.style.display === "block",
      "saving an alarm change toasts 保存しました at the bottom of the page");
    // Tapping a row opens the time editor for that day.
    const pop = w.document.getElementById("alarmpop");
    assert(pop.style.display === "none", "the alarm editor starts closed");
    rows[0].querySelector(".atime").click();
    assert(pop.style.display === "flex", "tapping Monday's time opens the editor");
    assert(w.document.getElementById("alarmpop-title").textContent === "月曜日の目覚まし",
      "the editor names the tapped day (got '" + w.document.getElementById("alarmpop-title").textContent + "')");
    assert(pop.querySelector(".ah").textContent === "7" && pop.querySelector(".am").textContent === "00",
      "the editor starts from the day's time 7:00");
    // The chip row is gone: nothing in the editor applies instantly.
    assert(pop.querySelectorAll(".apop-chip").length === 0 &&
      w.document.getElementById("alarmpop-chips") === null,
      "the editor has no instant-apply chips any more (alarm editor rework)");
    // Steppers edit the draft only: 1-minute steps, wrap inside the
    // hour, and NOTHING is written until 登録 is pressed.
    pop.querySelector(".amp").click();
    assert(pop.querySelector(".am").textContent === "01",
      "one editor minute + step moves the draft by exactly 1 minute");
    pop.querySelector(".amm").click();
    pop.querySelector(".amm").click();
    assert(pop.querySelector(".am").textContent === "59",
      "editor minute - wraps 0 -> 59 within the hour in a 1-minute step (draft)");
    pop.querySelector(".ahp").click();
    assert(pop.querySelector(".ah").textContent === "8", "the hour stepper edits the draft too");
    assert(w.__smokeAlarmWrites.length === 1,
      "steppers write nothing before 登録 (got " + JSON.stringify(w.__smokeAlarmWrites) + ")");
    assert(rows[0].querySelector(".atime").textContent === "7:00",
      "the row still shows the saved time while the draft is edited");
    // Closing without 登録 discards the draft.
    w.document.getElementById("alarmpop-close").click();
    assert(pop.style.display === "none", "the editor close button closes the editor");
    assert(w.__smokeAlarmWrites.length === 1 &&
      w.__smokeAlarmState.days[0].hour === 7 && w.__smokeAlarmState.days[0].minute === 0,
      "closing without 登録 leaves the day untouched");
    // 登録 commits the draft, toasts, closes, and files a preset.
    rows[0].querySelector(".atime").click();
    assert(pop.querySelector(".ah").textContent === "7" && pop.querySelector(".am").textContent === "00",
      "reopening the editor starts from the saved time again (the draft was discarded)");
    pop.querySelector(".amp").click();
    w.document.getElementById("alarmpop-save").click();
    assert(w.__smokeAlarmWrites.length === 2 && w.__smokeAlarmWrites[1].join(",") === "0,true,7,1",
      "pressing 登録 writes setDay(0, true, 7, 1) (got " + JSON.stringify(w.__smokeAlarmWrites) + ")");
    assert(pop.style.display === "none", "登録 closes the editor");
    assert(rows[0].querySelector(".atime").textContent === "7:01", "the row repaints to the registered time");
    assert(toastEl.textContent === "保存しました" && toastEl.style.display === "block",
      "登録 toasts 保存しました");
    assert(JSON.parse(w.AlarmBridge.getAlarmPresets()).times.join(",") === "390,420,421",
      "登録 also files the time as a preset (got " +
        JSON.parse(w.AlarmBridge.getAlarmPresets()).times.join(",") + ")");
    // The preset list: seeded from the week, sorted; a tap sets the
    // draft (still uncommitted); 登録 then commits it.
    rows[1].querySelector(".atime").click();
    assert(w.document.getElementById("alarmpop-title").textContent === "火曜日の目覚まし",
      "tapping Tuesday's time opens the editor for Tuesday");
    w.document.getElementById("alarmpop-presets").click();
    const plist = w.document.getElementById("alarmplist");
    assert(plist.style.display === "flex", "the 登録ずみ時刻 button opens the preset list");
    let prows = [...plist.querySelectorAll(".apreset-row")];
    assert(prows.map((r) => r.querySelector(".apreset-time").textContent).join(",") === "6:30,7:00,7:01",
      "the preset list shows the registered times sorted (got " +
        prows.map((r) => r.querySelector(".apreset-time").textContent).join(",") + ")");
    prows[0].querySelector(".apreset-time").click();
    assert(plist.style.display === "none", "tapping a preset closes the list");
    assert(pop.querySelector(".ah").textContent === "6" && pop.querySelector(".am").textContent === "30",
      "tapping a preset sets it as the editor's draft");
    assert(w.__smokeAlarmWrites.length === 2, "picking a preset writes nothing by itself");
    w.document.getElementById("alarmpop-save").click();
    assert(w.__smokeAlarmWrites.length === 3 && w.__smokeAlarmWrites[2].join(",") === "1,true,6,30",
      "登録 commits the picked preset to Tuesday (got " + JSON.stringify(w.__smokeAlarmWrites) + ")");
    assert(JSON.parse(w.AlarmBridge.getAlarmPresets()).times.join(",") === "390,420,421",
      "registering an already-known time does not duplicate the preset");
    // Deleting a preset: inline confirmation, presets only — the
    // weekdays' set times do not move.
    rows[0].querySelector(".atime").click();
    w.document.getElementById("alarmpop-presets").click();
    prows = [...plist.querySelectorAll(".apreset-row")];
    const row700 = prows.find((r) => r.querySelector(".apreset-time") &&
      r.querySelector(".apreset-time").textContent === "7:00");
    row700.querySelector(".apreset-del").click();
    const confirmRow = [...plist.querySelectorAll(".apreset-row")]
      .find((r) => r.querySelector(".apreset-q"));
    assert(!!confirmRow && confirmRow.querySelector(".apreset-q").textContent.includes("7:00 を削除しますか？"),
      "tapping 削除 asks for confirmation inline (the playlist pattern)");
    assert(JSON.parse(w.AlarmBridge.getAlarmPresets()).times.join(",") === "390,420,421",
      "nothing is deleted before the confirmation");
    confirmRow.querySelector(".apreset-del.yes").click();
    assert(JSON.parse(w.AlarmBridge.getAlarmPresets()).times.join(",") === "390,421",
      "削除する removes the preset (got " +
        JSON.parse(w.AlarmBridge.getAlarmPresets()).times.join(",") + ")");
    assert(w.__smokeAlarmWrites.length === 3 &&
      w.__smokeAlarmState.days[0].hour === 7 && w.__smokeAlarmState.days[0].minute === 1 &&
      w.__smokeAlarmState.days[1].hour === 6 && w.__smokeAlarmState.days[1].minute === 30,
      "deleting a preset leaves every weekday's time untouched");
    prows = [...plist.querySelectorAll(".apreset-row")];
    assert(prows.length === 2, "the list repaints without the deleted preset");
    // Deleting the rest leaves the empty state.
    for (const label of ["6:30", "7:01"]) {
      const r = [...plist.querySelectorAll(".apreset-row")]
        .find((x) => x.querySelector(".apreset-time") && x.querySelector(".apreset-time").textContent === label);
      r.querySelector(".apreset-del").click();
      const cr = [...plist.querySelectorAll(".apreset-row")].find((x) => x.querySelector(".apreset-q"));
      cr.querySelector(".apreset-del.yes").click();
    }
    assert(plist.querySelector(".apreset-empty") !== null &&
      plist.querySelector(".apreset-empty").textContent === "登録ずみの時刻はありません",
      "an empty preset set shows the empty-state line");
    w.document.getElementById("alarmplist-close").click();
    assert(plist.style.display === "none", "the preset list close button closes the list");
    w.document.getElementById("alarmpop-close").click();
    assert(pop.style.display === "none", "the editor closes again");
    // Ringing overlay: native pushes __alarmRing, stop reaches the bridge.
    w.__alarmRing(true, "7:00");
    const ring = w.document.getElementById("alarmring");
    assert(ring.style.display === "flex", "__alarmRing(true) shows the ringing overlay above the alarm screen");
    assert(w.document.getElementById("alarmring-time").textContent === "7:00", "the ringing overlay shows the alarm time");
    w.document.getElementById("alarmring-stop").click();
    assert(w.__smokeStopRingingCount === 1, "the stop button calls AlarmBridge.stopRinging exactly once");
    assert(ring.style.display === "none", "the stop button hides the ringing overlay");
    w.__alarmRing(true, "8:55");
    assert(ring.style.display === "flex" && w.document.getElementById("alarmring-time").textContent === "8:55",
      "a second ring re-shows the overlay with the new time");
    w.__alarmRing(false);
    assert(ring.style.display === "none", "__alarmRing(false) hides the overlay (native-side stop)");
    dom.window.close();
  }

  // --- weekly alarm: today's weekday label is accented, and the
  // marker follows the actual date (recomputed on show and on the
  // minute tick, not only at first load) ---
  {
    const { dom } = makeDom("{}", true);
    const w = dom.window;
    await sleep(300);
    const RealDate = w.Date;
    // Anchor on a real Wednesday (alarm index 2), then roll over.
    let probe = new RealDate(2026, 5, 14, 12, 0);
    while (probe.getDay() !== 3) probe = new RealDate(probe.getTime() + 86400000);
    let fixedMs = probe.getTime();
    function FakeDate() {
      if (arguments.length) return new RealDate(...Array.from(arguments));
      return new RealDate(fixedMs);
    }
    FakeDate.now = function () { return fixedMs; };
    FakeDate.parse = RealDate.parse;
    FakeDate.UTC = RealDate.UTC;
    FakeDate.prototype = RealDate.prototype;
    w.Date = FakeDate;
    w.show("alarm");
    let rows = w.document.querySelectorAll("#alarm-rows .arow");
    let todays = [...rows].filter((r) => r.querySelector(".aday").classList.contains("today"));
    assert(todays.length === 1 && todays[0] === rows[2],
      "exactly today's (Wednesday) label carries the today marker (got " + todays.length + ")");
    assert(w.getComputedStyle(rows[2].querySelector(".aday")).color === "rgb(87, 230, 163)",
      "today's label is painted in the page's accent colour (got '" +
        w.getComputedStyle(rows[2].querySelector(".aday")).color + "')");
    assert(w.getComputedStyle(rows[0].querySelector(".aday")).color !== "rgb(87, 230, 163)",
      "the other days keep the normal label colour");
    // The date rolls over while the page sits open: the next
    // minute tick re-marks the new today.
    fixedMs += 86400000;
    w.tick();
    rows = w.document.querySelectorAll("#alarm-rows .arow");
    todays = [...rows].filter((r) => r.querySelector(".aday").classList.contains("today"));
    assert(todays.length === 1 && todays[0] === rows[3],
      "after the date changes, the marker follows to Thursday on the next tick");
    w.Date = RealDate;
    dom.window.close();
  }

  /* ===== バグ修正: 天気の最高/最低の矢印が重ならない形 =====
     最高/最低の行 (.hilo) には矢印2組だけを折り返しなしで並べ、
     レーダーボタンは行の外 (カード右上に絶対配置) に出す。
     さらに行の子は縮ませない (flex:none): 子が内容幅より狭く
     潰れると、折り返し禁止の文字が隣へはみ出して重なるため。
     jsdom はレイアウトを持たないので、ここでは計算済みスタイルで
     その契約だけを固定する (実寸の確認は実レンダリング側の仕事)。 */
  {
    const { dom } = makeDom(JSON.stringify({ setupDone: "1", mode: "dash" }), true);
    const w = dom.window;
    const hilo = w.document.querySelector("#scr-dash .hilo");
    const hiloStyle = w.getComputedStyle(hilo);
    assert(hiloStyle.display === "flex" && hiloStyle.whiteSpace === "nowrap",
      "the hi/lo line is a non-wrapping flex row (weather arrow overlap fix)");
    assert(hiloStyle.gap === "26px",
      "the hi/lo row keeps a wide 26px gap (weather arrow overlap fix 2, got '" + hiloStyle.gap + "')");
    const kids = Array.from(hilo.children).filter((k) => k.tagName === "B" || k.tagName === "SPAN");
    assert(kids.length === 2, "the hi/lo row has exactly the two temperature items");
    kids.forEach((k, i) => {
      const ks = w.getComputedStyle(k);
      assert(ks.flexShrink === "0" && ks.flexGrow === "0",
        "hi/lo item " + i + " can neither shrink nor grow (flex:none), so the temperatures cannot be squeezed into each other (got shrink=" + ks.flexShrink + " grow=" + ks.flexGrow + ")");
    });
    const radarStyle = w.getComputedStyle(w.document.getElementById("btn-radar"));
    assert(radarStyle.position === "absolute",
      "the radar button sits outside the hi/lo line, anchored to the card (weather arrow overlap fix)");
    /* バグ修正3: 重なりの相手は .hilo の中ではなく、左カラムを
       流れるメモ行 (.gomi) の「明日」側だった。.gomi の箱は
       天気カード (.wxnow、左端307px) に届かない幅に制限され、
       入り切らない分は箱の中で折り返す。左カラムの左端 (30px)
       + .gomi の最大幅が .wxnow の左端未満であることを、計算済み
       スタイルの数値で固定する。 */
    const gomi = w.document.querySelector("#scr-dash .gomi");
    const gomiStyle = w.getComputedStyle(gomi);
    assert(gomiStyle.flexWrap === "wrap",
      "the memo line wraps inside its own box (weather arrow overlap fix 3, got flexWrap='" + gomiStyle.flexWrap + "')");
    const colLeft = parseFloat(w.getComputedStyle(w.document.getElementById("dash-col")).left);
    const wxLeft = parseFloat(w.getComputedStyle(w.document.querySelector("#scr-dash .wxnow")).left);
    const gomiMax = parseFloat(gomiStyle.maxWidth);
    assert(!isNaN(gomiMax) && colLeft + gomiMax < wxLeft,
      "the memo line's box can never reach the weather card (" + colLeft + " + " + gomiMax +
        " < " + wxLeft + ") (weather arrow overlap fix 3)");
    const tomStyle = w.getComputedStyle(w.document.querySelector("#scr-dash .gomi .tom"));
    assert(tomStyle.marginLeft === "18px",
      "the tomorrow half no longer pushes 140px toward the weather card (got '" + tomStyle.marginLeft + "')");
    dom.window.close();
  }

  console.log(failures === 0 ? "SMOKE OK" : "SMOKE FAILED (" + failures + ")");
  process.exit(failures === 0 ? 0 : 1);
})().catch((e) => { console.error("SMOKE ERROR", e); process.exit(1); });
