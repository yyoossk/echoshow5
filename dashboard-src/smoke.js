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
 *   - the pager has exactly 6 boxes (dash/music/radio/news/alarm
 *     screens plus the settings button), the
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
 *   - round 83: scrolling the music list while a track plays renders
 *     the scrolled-to rows (the window follows the scroll, not the
 *     playing track; the follow-snap fires only on a track change and
 *     moves the scroll position with it), the row ✕ first turns the
 *     row into a 「…」を削除しますか？ confirmation (cancel keeps the
 *     track, confirm removes it), and rows use the small thumbnail
 *     source when the track has one.
 *   - round 84: srv tracks whose covers are not cached acquire them
 *     through a background queue (one fetch at a time, no playback
 *     needed, already-held covers never refetched), and a cover
 *     arrival rewrites only that track's row thumbnail — other rows'
 *     img nodes are never recreated (the flicker fix).
 *   - round 87: a weekday holds a LIST of alarms (bridge state
 *     {days:[{alarms:[{id,on,hour,minute}]}]}): a day renders every
 *     alarm, an empty day shows 登録なし plus its add button, adding
 *     goes through the wheel editor and writes only on 登録, and
 *     each alarm's toggle / delete (inline confirmation) / edit acts
 *     on that alarm's id only. When the song changes — including the
 *     automatic advance on 'ended' — the music list scrolls so the
 *     playing row is inside the visible viewport, not merely inside
 *     the 30-row window; the user's own scrolling afterwards is left
 *     alone (no round-83 regression).
 *   - round 88: the alarm screen shows ONE row per weekday — the
 *     weekday label, an オン state (lit while any of the day's
 *     alarms is on, dimmed when all are off or the day is empty)
 *     and the day's alarm times lined up left-to-right in time
 *     order (an empty day shows 登録なし in the row). Tapping a
 *     weekday row opens that day's popup, which holds the round-87
 *     per-alarm rows (toggle / wheel edit / inline-confirm delete)
 *     and the day's add button. The alarm sound choice is two
 *     items only — いつものアラーム音 (tap selects at once) and
 *     追加したファイル, which shows the selected file's display
 *     name (未選択 when none) and opens a list popup of the music
 *     files; picking one selects it and closes the popup, and an
 *     empty library shows ファイルがありません.
 *   - round 89: a sideways swipe switches pages in pager order
 *     (dash → music → radio → news → alarm → settings panel),
 *     left for next and right for previous, stopping at the ends
 *     with no wraparound, one page per gesture however long the
 *     slide. It fires only on a clear horizontal slide (at least
 *     12% of the window width, at least 72px, and at least 2.5x
 *     the vertical movement, judged once at touchend), and never
 *     for: vertical or steep diagonal drags, short slides,
 *     gestures starting on a button / input / slider / time
 *     wheel / horizontally scrollable strip (the news tag strip
 *     when it actually overflows), multi-touch gestures, or
 *     while a panel / popup / editor is open. The click that a
 *     real browser would fire after a switching swipe is
 *     swallowed once, so the element under the finger does not
 *     also trigger.
 *   - round 91: the pager gains a muse button (id pager-muse,
 *     between the alarm and settings boxes) that opens the native
 *     Muse conversation screen through MuseBridge.openMuse.
 *     It is an action button like the settings box's panel open,
 *     not a page: SWIPE_ORDER is unchanged, so swiping never
 *     lands on it.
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
 *   - round 72: saving the first-run panel reports setup
 *     completion (the save path used to be the one close path that
 *     never called onDashboardConfigured, so the panel reopened on
 *     every relaunch) and a saved state relaunches straight to the
 *     dashboard; home news items carry no tag label and their
 *     headlines wrap instead of clipping; the calendar's
 *     has-events dot appears only on days with real, titled,
 *     non-cancelled events; a dedicated news screen sits in the
 *     pager (tag chips filter the list, the list scrolls, and the
 *     days-to-show stepper on the screen and in the settings panel
 *     write the one store.newsDays); and the first-run bootstrap
 *     page (first-run.html, generated next to the page) contains
 *     the settings-flow markup only — no screen DOM — and still
 *     opens the panel and reports completion on save; and the
 *     weather card's pin + 「天気」 header is deleted, with the
 *     radar button moved into that top-left spot (still wired);
 *     the standalone settings icon is deleted and a settings box
 *     in the pager (right of the alarm box) opens the panel; and
 *     the calendar panel is extended upward (top 80px → 14px)
 *     without moving the weather card.
 *   - round 73: home news loses the rest of its furniture — the
 *     per-item source pill (the read-aloud button next to it is a
 *     separate element and stays) and the tag/tab row above the
 *     headlines (#ntabs / buildNewsTabs are gone entirely; the
 *     home list simply shows the default category's headlines);
 *     the calendar header's static 「●予定あり」 legend is
 *     removed (the per-day dots stay); and the news and alarm
 *     screens get their own wallpapers (wp-news.webp with a
 *     newspaper on the table, wp-alarm.webp — darker and calmer,
 *     with an alarm clock on the windowsill) instead of sharing
 *     the home screen's wp-dash-1.webp; the news screen's tag
 *     strip stays a single row and slides sideways (nowrap +
 *     overflow-x auto, chips never wrap); the settings panel
 *     gets its own wallpaper (wp-settings.webp, created by
 *     panelBgEnsure on first open, under the panel's shade);
 *     and the first-run bootstrap references no wallpaper at
 *     all (the dead CONFIG bgFile entry is gone and
 *     panelBgEnsure is a no-op stub there).
 *   - round 74: the home read-aloud icon moves to the LEFT of
 *     each headline at 13px (the height of the source-name text
 *     in the 1804 pill) and nothing icon-like stays on the
 *     right; the home headline column widens to 498px (right
 *     edge 528, before the calendar panel); the news and alarm
 *     wallpapers are redone with their theme elements large in
 *     the foreground; the alarm screen's shade and row
 *     transparency match the news screen's; the alarm editor's
 *     steppers become large vertical slide wheels; and the
 *     news fetch's permanent latch is fixed — a stored-validator
 *     304 with no data held no longer counts as "unchanged":
 *     the validator is dropped and the route is retried
 *     unconditionally, so after radio playback plus a
 *     cache-clearing refresh, reopening the news screen fetches
 *     headlines again (the pre-fix code fails that block).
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

function makeDom(storeJson, withBridge, extraStore, bridgeExtra, alarmFixture) {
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
          { alarms: [ { id: 1, on: true, hour: 7, minute: 0 } ] },
          { alarms: [ { id: 1, on: false, hour: 7, minute: 0 } ] },
          { alarms: [ { id: 1, on: false, hour: 6, minute: 30 } ] },
          { alarms: [ { id: 1, on: false, hour: 7, minute: 0 } ] },
          { alarms: [ { id: 1, on: false, hour: 7, minute: 0 } ] },
          { alarms: [ { id: 1, on: false, hour: 7, minute: 0 } ] },
          { alarms: [ { id: 1, on: false, hour: 7, minute: 0 } ] },
        ] };
        window.__smokeAlarmWrites = [];
        window.__smokeStopRingingCount = 0;
        /* Preset fixture: null until first read, then seeded from
           the fixture week's distinct times (6:30 and 7:00), like
           the native store. Adds/removes are recorded. */
        if (alarmFixture) window.__smokeAlarmState = alarmFixture;
        window.__smokeAlarmPresets = null;
        window.__smokePresetOps = [];
        window.__smokeAlarmSounds = [
          { id: "1700000000000_A Song.mp3", name: "A Song.mp3" },
          { id: "1700000001000_B Song.mp3", name: "B Song.mp3" },
        ];
        window.__smokeAlarmSoundSel = { kind: "ring", id: "", name: "", exists: false };
        window.__smokeAlarmSoundOps = [];
        window.__smokeSnoozeMin = 10;
        window.__smokeSnoozeOps = [];
        window.__smokeSnoozeCount = 0;
        window.AlarmBridge = {
          getAlarmState: () => JSON.stringify(window.__smokeAlarmState),
          addAlarm: (day, hour, minute) => {
            const d = window.__smokeAlarmState.days[day];
            const id = d.alarms.reduce((m, a) => Math.max(m, a.id), 0) + 1;
            d.alarms.push({ id, on: true, hour, minute });
            d.alarms.sort((a, b) => (a.hour * 60 + a.minute) - (b.hour * 60 + b.minute) || (a.id - b.id));
            window.__smokeAlarmWrites.push(["add", day, hour, minute]);
            return id;
          },
          deleteAlarm: (day, id) => {
            const d = window.__smokeAlarmState.days[day];
            d.alarms = d.alarms.filter((a) => a.id !== id);
            window.__smokeAlarmWrites.push(["del", day, id]);
          },
          setAlarmEnabled: (day, id, on) => {
            window.__smokeAlarmState.days[day].alarms.forEach((a) => { if (a.id === id) a.on = on; });
            window.__smokeAlarmWrites.push(["on", day, id, on]);
          },
          setAlarmTime: (day, id, hour, minute) => {
            const d = window.__smokeAlarmState.days[day];
            d.alarms.forEach((a) => { if (a.id === id) { a.hour = hour; a.minute = minute; } });
            d.alarms.sort((a, b) => (a.hour * 60 + a.minute) - (b.hour * 60 + b.minute) || (a.id - b.id));
            window.__smokeAlarmWrites.push(["time", day, id, hour, minute]);
          },
          createAlarmSet: (day, hour, minute) => {
            const d = window.__smokeAlarmState.days[day];
            const id = d.alarms.reduce((m, a) => Math.max(m, a.id), 0) + 1;
            const setId = d.alarms.reduce((m, a) => Math.max(m, a.set || 0), 0) + 1;
            d.alarms.push({ id, on: true, hour, minute, set: setId });
            d.alarms.sort((a, b) => (a.hour * 60 + a.minute) - (b.hour * 60 + b.minute) || (a.id - b.id));
            window.__smokeAlarmWrites.push(["setnew", day, hour, minute]);
            return JSON.stringify({ id, setId });
          },
          addAlarmToSet: (day, setId, hour, minute) => {
            const d = window.__smokeAlarmState.days[day];
            if (!d.alarms.some((a) => a.set === setId)) return -1;
            const id = d.alarms.reduce((m, a) => Math.max(m, a.id), 0) + 1;
            d.alarms.push({ id, on: true, hour, minute, set: setId });
            d.alarms.sort((a, b) => (a.hour * 60 + a.minute) - (b.hour * 60 + b.minute) || (a.id - b.id));
            window.__smokeAlarmWrites.push(["setadd", day, setId, hour, minute]);
            return id;
          },
          stopRinging: () => { window.__smokeStopRingingCount++; },
          getAlarmSounds: () => JSON.stringify({ sounds: window.__smokeAlarmSounds }),
          getAlarmSoundSel: () => JSON.stringify(window.__smokeAlarmSoundSel),
          setAlarmSound: (kind, id) => {
            window.__smokeAlarmSoundOps.push([kind, id]);
            window.__smokeAlarmSoundSel = kind === "file"
              ? { kind: "file", id, name: (window.__smokeAlarmSounds.find((s) => s.id === id) || {}).name || id, exists: true }
              : { kind: "ring", id: "", name: "", exists: false };
          },
          getSnoozeMinutes: () => window.__smokeSnoozeMin,
          setSnoozeMinutes: (m) => { window.__smokeSnoozeOps.push(m); window.__smokeSnoozeMin = m; },
          snooze: () => { window.__smokeSnoozeCount++; },
          getAlarmPresets: () => {
            if (window.__smokeAlarmPresets === null) {
              const seen = new Set(window.__smokeAlarmState.days.flatMap((d) => d.alarms.map((a) => a.hour * 60 + a.minute)));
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
    box.scrollTop = w.FP_ROW_H * 50;
    box.dispatchEvent(new w.Event("scroll"));
    rows = box.querySelectorAll(".frow");
    assert(rows.length === 30, "window stays 30 rows after scrolling (got " + rows.length + ")");
    assert(box.textContent.includes("曲50"), "scrolling moves the window to the scrolled-to tracks");
    assert(!box.textContent.includes("曲00"), "the first track is no longer in the DOM after scrolling away");
    dom.window.close();
  }

  // --- round 83: scrolling while a track is playing must not blank the
  // list (the window no longer snaps back to the playing track on every
  // render); the follow-snap happens only when the track changes and
  // moves the scroll position with it; the row ✕ asks before deleting;
  // rows prefer the small thumbnail source ---
  {
    const { dom } = makeDom("{}");
    const w = dom.window;
    await sleep(300);
    w.show("music");
    await until(() => w.musicInitDone === true);
    const tracks = [];
    for (let i = 0; i < 80; i++) {
      tracks.push({ id: "r83-" + i, name: "曲" + String(i).padStart(2, "0"), src: "idb", url: "", blob: null,
        coverUrl: null, coverBlob: null, fav: false, lists: [], addedAt: i });
    }
    w.lib = tracks; w.fpView = "all";
    /* track 0 is the playing one; scroll far away from it */
    w.fpCur = tracks[0];
    w.fpRebuildView(); w.fpRender();
    assert(w.fpIdx === 0, "playing track index is tracked (round 83)");
    const box = w.document.getElementById("fp-list");
    box.scrollTop = w.FP_ROW_H * 50;
    box.dispatchEvent(new w.Event("scroll"));
    let rows = box.querySelectorAll(".frow");
    assert(rows.length === 30, "window stays 30 rows after scrolling while playing (got " + rows.length + ")");
    assert(box.textContent.includes("曲50"), "scrolled-to tracks are rendered while another track plays (round 83 fix)");
    assert(!box.textContent.includes("曲00"), "the window no longer snaps back to the playing track on scroll (round 83 fix)");
    assert(w.fpWinStart > 0, "the window follows the scroll position, not the playing track (round 83 fix)");
    /* scroll back to the top while the LAST track plays: rows must show */
    w.fpCur = tracks[79];
    w.fpRebuildView(); w.fpRender();
    box.scrollTop = 0;
    box.dispatchEvent(new w.Event("scroll"));
    assert(box.textContent.includes("曲00"), "scrolling back to the top renders the top rows while the last track plays (round 83 fix)");
    /* changing the track follows it AND moves the scroll position along */
    box.scrollTop = 0;
    box.dispatchEvent(new w.Event("scroll"));
    w.fpPlay(60);
    assert(w.fpWinStart === 50, "track change snaps the window to the new track (start " + w.fpWinStart + ")");
    assert(box.scrollTop === 50 * w.FP_ROW_H, "track change moves the scroll position with the window (scrollTop " + box.scrollTop + ")");
    assert(box.textContent.includes("曲60"), "the newly playing track is rendered after the follow-snap");
    /* --- delete confirmation --- */
    w.fpCur = null; w.fpIdx = -1;
    w.fpRebuildView(); w.fpRender();
    box.scrollTop = 0;
    box.dispatchEvent(new w.Event("scroll"));
    const rowOf = (name) => Array.from(box.querySelectorAll(".frow")).find(r => r.textContent.includes(name));
    const btnOf = (row, label) => Array.from(row.querySelectorAll("button")).find(b => b.textContent === label);
    btnOf(rowOf("曲10"), "✕").click();
    let row = rowOf("曲10");
    assert(!!row && row.textContent.includes("「曲10」を削除しますか？"), "tapping ✕ turns the row into a delete confirmation (round 83)");
    assert(w.lib.length === 80, "nothing is deleted before confirming");
    btnOf(row, "やめる").click();
    assert(w.lib.length === 80 && !!rowOf("曲10"), "cancelling the confirmation keeps the track");
    assert(!rowOf("曲10").textContent.includes("削除しますか"), "cancelling restores the normal row");
    btnOf(rowOf("曲10"), "✕").click();
    btnOf(rowOf("曲10"), "削除する").click();
    assert(w.lib.length === 79, "confirming deletes the track (lib " + w.lib.length + ")");
    assert(!w.fpList.some(t => t.name === "曲10"), "the deleted track leaves the current view");
    /* --- rows prefer the small thumbnail --- */
    const tThumb = { id: "r83-th", name: "サムネ曲", src: "idb", url: "", blob: null,
      coverUrl: "https://x/cover384", coverBlob: null, thumbUrl: "https://x/thumb96", fav: false, lists: [], addedAt: 90 };
    const tCover = { id: "r83-cv", name: "カバー曲", src: "idb", url: "", blob: null,
      coverUrl: "https://x/cover384", coverBlob: null, thumbUrl: null, fav: false, lists: [], addedAt: 91 };
    w.lib = [tThumb, tCover]; w.fpView = "all";
    w.fpRebuildView(); w.fpRender();
    const imgs = box.querySelectorAll("img.fthumb");
    assert(imgs.length === 2, "both covered tracks render an img thumb");
    assert(imgs[0].src === "https://x/thumb96", "a row uses the small thumbnail when one exists (got " + imgs[0].src + ")");
    assert(imgs[1].src === "https://x/cover384", "a row falls back to the cover when no thumbnail exists yet");
    dom.window.close();
  }

  // --- round 84: srv covers are fetched in the background, one at a
  // time, without any playback; a cover arrival rewrites only that
  // track's row (other rows' thumbnail nodes are never recreated);
  // a track whose cover is already held is never fetched ---
  {
    const { dom } = makeDom("{}");
    const w = dom.window;
    await sleep(300);
    w.show("music");
    await until(() => w.musicInitDone === true);
    /* jsdom has no object URLs and cannot decode images: give blobs
       stable fake URLs and make Image fail fast, so downscaleTo
       resolves the original blob (its cannot-decode path). */
    let urlSeq = 0;
    w.URL.createObjectURL = () => "blob:smoke/" + (++urlSeq);
    w.URL.revokeObjectURL = () => {};
    w.Image = class {
      set src(v) { const cb = this.onerror; setTimeout(() => { if (cb) cb(new w.Event("error")); }, 0); }
      get src() { return ""; }
    };
    /* a minimal MP3: ID3v2.3 header + one APIC frame */
    const jpeg = [0xFF, 0xD8, 0xFF, 0xE0, 0x00, 0x10, 1, 2, 3, 4];
    const payload = [0].concat(Array.from(Buffer.from("image/jpeg\0")), [3, 0], jpeg);
    const frameBody = [].concat(Array.from(Buffer.from("APIC")),
      [(payload.length >>> 24) & 0xFF, (payload.length >>> 16) & 0xFF, (payload.length >>> 8) & 0xFF, payload.length & 0xFF, 0, 0], payload);
    const tagSize = frameBody.length;
    const mp3Bytes = new Uint8Array([].concat(
      [0x49, 0x44, 0x33, 3, 0, 0, (tagSize >>> 21) & 0x7F, (tagSize >>> 14) & 0x7F, (tagSize >>> 7) & 0x7F, tagSize & 0x7F],
      frameBody, [0xFF, 0xFB, 0x90, 0x00]));
    const mp3Blob = new w.Blob([mp3Bytes], { type: "audio/mpeg" });
    const fetchCount = {};
    let active = 0, maxActive = 0;
    w.fetch = (url) => {
      const u = String(url);
      fetchCount[u] = (fetchCount[u] || 0) + 1;
      active++; if (active > maxActive) maxActive = active;
      return Promise.resolve({ blob: () => new Promise((res) => setTimeout(() => { active--; res(mp3Blob); }, 30)) });
    };
    const tracks = [];
    for (let i = 0; i < 5; i++) {
      tracks.push({ id: "r84-" + i, name: "背景" + i, src: "srv", url: "https://srv/t" + i,
        coverUrl: null, coverBlob: null, fav: false, lists: [], addedAt: i });
    }
    const cached = { id: "r84-c", name: "済み曲", src: "srv", url: "https://srv/cached",
      coverUrl: "https://x/cached-cover", coverBlob: mp3Blob, fav: false, lists: [], addedAt: 5 };
    const bare = { id: "r84-b", name: "無地曲", src: "idb", url: "", blob: null,
      coverUrl: null, coverBlob: null, fav: false, lists: [], addedAt: 6 };
    tracks.push(cached, bare);
    w.lib = tracks; w.fpView = "all";
    w.fpRebuildView(); w.fpRender();
    const box = w.document.getElementById("fp-list");
    const rowOf = (name) => Array.from(box.querySelectorAll(".frow")).find(r => r.textContent.includes(name));
    const cachedImgBefore = rowOf("済み曲").querySelector("img.fthumb");
    const bareTileBefore = rowOf("無地曲").firstChild;
    assert(!!cachedImgBefore, "the already-covered track renders its thumbnail upfront (round 84)");
    w.srvCoverSweep();
    const filled = await until(() => tracks.slice(0, 5).every(t => !!t.coverBlob), 20000);
    assert(filled, "unplayed srv tracks acquire covers through the background queue (round 84)");
    for (let i = 0; i < 5; i++) {
      assert(fetchCount["https://srv/t" + i] === 1, "srv track " + i + " is fetched exactly once (got " + (fetchCount["https://srv/t" + i] || 0) + ")");
      const img = rowOf("背景" + i).querySelector("img.fthumb");
      assert(!!img && img.src === tracks[i].coverUrl, "the fetched track's row shows its cover without a list rebuild (round 84)");
    }
    assert(!fetchCount["https://srv/cached"], "a track whose cover is already held is never fetched (round 84)");
    assert(maxActive === 1, "cover fetches run one at a time (max concurrent " + maxActive + ")");
    assert(rowOf("済み曲").querySelector("img.fthumb") === cachedImgBefore,
      "a cover arrival does not recreate other rows' thumbnail nodes (round 84)");
    assert(rowOf("無地曲").firstChild === bareTileBefore,
      "a cover arrival does not touch rows without covers (round 84)");
    assert(w.srvCoverQueue.length === 0 && w.srvCoverBusy === false, "the cover queue drains and idles (round 84)");
    const totalFetches = Object.values(fetchCount).reduce((a, b) => a + b, 0);
    w.srvCoverSweep();
    await sleep(1200);
    assert(Object.values(fetchCount).reduce((a, b) => a + b, 0) === totalFetches,
      "re-sweeping fetches nothing once covers are held (round 84)");
    dom.window.close();
  }

  // --- round 85: (a) the ID3 cover parser stays bounded and safe on
  // malformed/oversized tags — a v2.4 tag in the shape of the file
  // the user sent (text frames first, then one large APIC, all with
  // synchsafe sizes) yields its cover; an APIC whose bytes are not
  // an image is skipped instead of stored; an APIC frame size that
  // overflows the declared tag terminates with no cover.
  // (b) the row pitch constant matches the fixed CSS row height, and
  // tapping ✕ on a bottom row opens the delete confirmation in
  // place: the re-render itself moves neither the window nor the
  // scroll position; cancelling also keeps the position. ---
  {
    const { dom } = makeDom("{}");
    const w = dom.window;
    await sleep(300);
    w.show("music"); /* the cover parser lives in the music part */
    await until(() => w.musicInitDone === true);
    const ss = (n) => [(n >>> 21) & 0x7F, (n >>> 14) & 0x7F, (n >>> 7) & 0x7F, n & 0x7F];
    const u32 = (n) => [(n >>> 24) & 0xFF, (n >>> 16) & 0xFF, (n >>> 8) & 0xFF, n & 0xFF];
    const frame = (id, body, v4) => [].concat(Array.from(Buffer.from(id)), v4 ? ss(body.length) : u32(body.length), [0, 0], body);
    const tag = (frames, v4) => {
      const body = frames.reduce((a, f) => a.concat(f), []);
      return new Uint8Array([].concat([0x49, 0x44, 0x33, v4 ? 4 : 3, 0, 0], ss(body.length), body, [0xFF, 0xFB, 0x90, 0x00]));
    };
    const apic = (imgBytes) => [0].concat(Array.from(Buffer.from("image/jpeg\0")), [3, 0], imgBytes);
    const jpegBig = [0xFF, 0xD8, 0xFF, 0xE0].concat(new Array(300000).fill(7));
    const goodV4 = tag([frame("TIT2", [3, 65, 0, 66, 0], true), frame("APIC", apic(jpegBig), true)], true);
    const cov = w.id3Cover(goodV4);
    assert(!!cov && cov.size === jpegBig.length,
      "a v2.4 tag with a large APIC after text frames yields its cover (round 85, got " + (cov && cov.size) + ")");
    const notImg = tag([frame("APIC", apic([1, 2, 3, 4, 5, 6, 7, 8]), true)], true);
    assert(w.id3Cover(notImg) === null,
      "an APIC whose bytes are not an image is skipped, not stored (round 85)");
    const overflowBody = apic([]);
    const overflow = new Uint8Array([].concat(
      [0x49, 0x44, 0x33, 4, 0, 0], ss(10 + overflowBody.length),
      Array.from(Buffer.from("APIC")), ss(400000), [0, 0], overflowBody, [0xFF, 0xFB]));
    assert(w.id3Cover(overflow) === null,
      "an APIC frame size overflowing the declared tag ends with no cover (round 85)");
    const goodV3 = tag([frame("APIC", apic([0xFF, 0xD8, 0xFF, 0xE0, 1, 2, 3]), false)], false);
    const cov3 = w.id3Cover(goodV3);
    assert(!!cov3 && cov3.size === 7, "a normal v2.3 APIC still yields its cover (round 85 regression)");

    assert(w.FP_ROW_H === 68, "the row pitch is the fixed 60px row height + 8px gap (round 85, got " + w.FP_ROW_H + ")");
    const tracks = [];
    for (let i = 0; i < 80; i++) {
      tracks.push({ id: "r85-" + i, name: "曲" + String(i).padStart(2, "0"), src: "idb", url: "", blob: null,
        coverUrl: null, coverBlob: null, fav: false, lists: [], addedAt: i });
    }
    w.lib = tracks; w.fpView = "all";
    w.fpRebuildView(); w.fpRender();
    const box = w.document.getElementById("fp-list");
    const rowOf = (name) => Array.from(box.querySelectorAll(".frow")).find(r => r.textContent.includes(name));
    const btnOf = (row, label) => Array.from(row.querySelectorAll("button")).find(b => b.textContent === label);
    box.scrollTop = w.FP_ROW_H * 55;
    box.dispatchEvent(new w.Event("scroll"));
    assert(w.fpWinStart === 50, "scrolled window starts at 50 (got " + w.fpWinStart + ")");
    const stBefore = box.scrollTop;
    btnOf(rowOf("曲79"), "✕").click();
    const qRow = rowOf("曲79");
    assert(!!qRow && qRow.textContent.includes("「曲79」を削除しますか？"),
      "✕ on a bottom row opens the delete confirmation in that row (round 85)");
    assert(w.fpWinStart === 50, "opening the confirmation does not move the window (got " + w.fpWinStart + ")");
    assert(box.scrollTop === stBefore, "opening the confirmation does not move the scroll position");
    /* re-rendering again (e.g. a cover arriving) still moves nothing */
    w.fpRender();
    assert(w.fpWinStart === 50 && box.scrollTop === stBefore,
      "a further re-render at the bottom moves neither window nor scroll position (round 85)");
    assert(!!rowOf("曲79") && rowOf("曲79").textContent.includes("削除しますか"),
      "the confirmation stays on the bottom row across re-renders (round 85)");
    btnOf(rowOf("曲79"), "やめる").click();
    assert(w.lib.length === 80 && !!rowOf("曲79"), "cancelling at the bottom keeps the track");
    assert(w.fpWinStart === 50 && box.scrollTop === stBefore,
      "cancelling keeps the window and the scroll position (round 85)");
    dom.window.close();
  }

  // --- round 12 (1): first settings-button click loads the settings
  // part and opens the panel; saving preloads the radio/music parts
  // and the save completes exactly as before (panel closes, toast
  // shows). Round 72: the entry is the pager's settings button —
  // the standalone gear icon is gone. ---
  {
    const { dom } = makeDom(JSON.stringify({ setupDone: "1" }), true);
    const w = dom.window;
    await sleep(300);
    assert(w.document.getElementById("gear") === null, "the standalone gear icon is gone (round 72 item 7)");
    assert(w.partDone("settings") === false, "settings part is not loaded before the first settings click (round 12-1)");
    w.document.getElementById("pager-settings").click();
    const opened = await until(() => w.document.getElementById("panel").classList.contains("on"));
    assert(opened, "first settings-button click loads the settings part and opens the panel (round 12-1)");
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
    assert(html.includes("newsWorkerSeq"), "newsWorkerSeq is present and used for worker request ids (round 74; it was unused in an earlier round, now it tags parse requests)");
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
    // The first clock render is deferred too: the static markup
    // (the --:-- clock) must still be untouched. (Guard: near a
    // minute boundary the clock job itself may legitimately fire
    // first.) The home news tab row no longer exists at all
    // (round 73 item B), before or after the panel opens.
    assert(w.document.getElementById("ntabs") === null,
      "the home news has no tag/tab row (round 73 item B)");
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
    assert(w.document.getElementById("ntabs") === null,
      "the home news still has no tag/tab row after the panel opens (round 73 item B)");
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
    assert(btns.length === 7, "pager has exactly 7 boxes (got " + btns.length + ")");
    assert(btns.map((b) => b.getAttribute("data-go")).join(",") === "dash,music,radio,news,alarm,,",
      "pager order is dash/music/radio/news/alarm/muse/settings (got " + btns.map((b) => b.getAttribute("data-go")).join(",") + ")");
    assert(btns[5].id === "pager-muse" && btns[5].getAttribute("aria-label") === "ミューズ",
      "the muse box sits between the alarm and settings boxes (round 91)");
    assert(btns[6].id === "pager-settings" && btns[6].getAttribute("aria-label") === "設定",
      "the settings box sits immediately right of the muse box (round 72 item 7, round 91)");
    assert(w.document.getElementById("gear") === null, "the standalone gear icon is gone (round 72 item 7)");
    assert(w.document.getElementById("micbtn") === null, "the mic button is gone");
    assert(w.document.getElementById("capbox") === null, "the live-captions box is gone");
    assert(w.document.getElementById("scr-listen") === null, "the listen screen is gone");
    assert(w.document.getElementById("tab-muse") === null, "the muse settings tab page is gone");
    assert(w.document.getElementById("tabbtn-muse") === null, "the muse settings tab button is gone");
    const settingsSrc = fs.readFileSync(path.join(pageDir, "part-settings.js"), "utf8");
    for (const bad of ["getMuseSettings", "getAllMuseSettings", "setMuseSetting", "museAction",
                       "getLiveCaptions", "LiveCaptions", "__museLive",
                       "micbtn", "capbox", "scr-listen", "MuseBridge.micOff"]) {
      assert(!html.includes(bad), "the page core does not reference " + bad + " (muse removal)");
      assert(!settingsSrc.includes(bad), "the settings part does not reference " + bad + " (muse removal)");
    }
    assert(!settingsSrc.includes("openMuse"), "the settings part does not reference openMuse (muse removal)");
    assert(html.includes("MuseBridge.openMuse"), "the page core opens the muse screen via MuseBridge.openMuse (round 91)");
    dom.window.close();
  }

  // --- weekly alarm: one row per weekday (round 88); tapping a
  // row opens that day's popup, where each alarm is toggled /
  // edited / deleted as before; bridge writes, ringing overlay ---
  {
    const { dom } = makeDom("{}", true);
    const w = dom.window;
    await sleep(300);
    w.show("alarm");
    let lines = w.document.querySelectorAll("#alarm-rows .aday-line");
    assert(lines.length === 7, "the alarm screen builds 7 weekday rows (got " + lines.length + ")");
    assert(lines[0].querySelector(".aday").textContent === "月曜日" &&
      lines[6].querySelector(".aday").textContent === "日曜日", "weekday labels run Monday..Sunday");
    assert([...lines[0].querySelectorAll(".atime-chip")].map((c) => c.textContent).join(",") === "7:00",
      "Monday's row lines up its alarm time (got '" +
        [...lines[0].querySelectorAll(".atime-chip")].map((c) => c.textContent).join(",") + "')");
    assert(lines[0].querySelector(".aon-state").classList.contains("off") === false,
      "Monday's row shows オン lit because its alarm is on");
    assert(lines[1].querySelector(".aon-state").classList.contains("off"),
      "a day whose alarms are all off shows the dimmed オン state");
    /* Wallpaper: the alarm screen carries the same bgimg + shade
       mechanism as the other screens, lazy-loaded by show() from
       data-bg — with its OWN wallpaper (wp-alarm.webp). */
    const abg = w.document.querySelector("#scr-alarm .bgimg");
    assert(abg !== null && abg.getAttribute("data-bg") === "wp-alarm.webp",
      "the alarm screen carries its own wallpaper image");
    assert(abg !== null && abg.src.includes("wp-alarm.webp"),
      "show('alarm') lazy-loads the alarm wallpaper (got '" + (abg && abg.src) + "')");
    assert(w.document.querySelector("#scr-alarm .shade") !== null,
      "the alarm screen carries the shade layer like the other screens");
    const anext = w.document.getElementById("alarm-next");
    assert(anext.textContent.includes("次の目覚まし: 月曜日 7:00"),
      "next-alarm label names Monday 7:00 (got '" + anext.textContent + "')");
    /* The day popup: tapping Tuesday's row opens it; the toggle
       inside writes straight through the bridge for that alarm. */
    const daypop = w.document.getElementById("alarmdaypop");
    lines[1].click();
    assert(daypop.style.display === "flex", "tapping a weekday row opens its popup");
    assert(w.document.getElementById("alarmdaypop-title").textContent === "火曜日",
      "the popup names the weekday (got '" + w.document.getElementById("alarmdaypop-title").textContent + "')");
    const tueRow0 = daypop.querySelector(".arow");
    assert(!!tueRow0 && tueRow0.classList.contains("off") && tueRow0.querySelector(".aon").checked === false,
      "an off alarm renders dimmed with its toggle off (in the day popup)");
    const tueBox = tueRow0.querySelector(".aon");
    tueBox.checked = true;
    tueBox.dispatchEvent(new w.Event("change"));
    assert(w.__smokeAlarmWrites.length === 1, "one bridge write after the toggle");
    assert(JSON.stringify(w.__smokeAlarmWrites[0]) === '["on",1,1,true]',
      "the toggle writes setAlarmEnabled for Tuesday's alarm (got " + JSON.stringify(w.__smokeAlarmWrites[0]) + ")");
    assert(daypop.querySelector(".arow").classList.contains("off") === false,
      "the toggled alarm's row is no longer dimmed");
    lines = w.document.querySelectorAll("#alarm-rows .aday-line");
    assert(lines[1].querySelector(".aon-state").classList.contains("off") === false,
      "the weekday row's オン lights up once one of its alarms is on");
    assert(w.document.getElementById("toast").textContent.includes("保存しました"),
      "the toggle confirms with the saved toast (got '" + w.document.getElementById("toast").textContent + "')");
    w.document.getElementById("alarmdaypop-close").click();
    assert(daypop.style.display === "none", "the popup's close button hides it");
    /* The editor: wheels move a draft; nothing is written until 登録. */
    lines[0].click();
    daypop.querySelector(".atime").click();
    const pop = w.document.getElementById("alarmpop");
    assert(pop.style.display === "flex", "tapping the time opens the editor");
    assert(w.document.getElementById("alarmpop-title").textContent === "月曜日の目覚まし",
      "the editor names the weekday (got '" + w.document.getElementById("alarmpop-title").textContent + "')");
    assert(w.alarmDraft.hour === 7 && w.alarmDraft.minute === 0, "the editor draft starts at the alarm's time");
    assert(pop.querySelector("#awheel-hour .awheel-item.sel").textContent === "7" &&
      pop.querySelector("#awheel-minute .awheel-item.sel").textContent === "00",
      "the wheels centre on the draft (7:00)");
    assert(pop.querySelectorAll(".apop-chip").length === 0 && w.document.getElementById("alarmpop-chips") === null,
      "the editor has no quick-set chips");
    w.alarmWheelStep("hour", 1);
    assert(w.alarmDraft.hour === 8, "the hour wheel steps the draft (got " + w.alarmDraft.hour + ")");
    assert(pop.querySelector("#awheel-hour .awheel-item.sel").textContent === "8",
      "the hour wheel recentres on the stepped value");
    w.alarmWheelStep("hour", -1);
    w.alarmWheelStep("minute", 1);
    assert(w.alarmDraft.hour === 7 && w.alarmDraft.minute === 1, "wheel steps compose on the draft");
    assert(w.__smokeAlarmWrites.length === 1, "wheel steps write nothing before 登録");
    assert(daypop.querySelector(".atime").textContent === "7:00", "the row still shows the old time while editing");
    /* Close discards the draft entirely. */
    w.document.getElementById("alarmpop-close").click();
    assert(pop.style.display === "none", "the editor's close button hides the editor");
    assert(w.__smokeAlarmWrites.length === 1, "closing the editor writes nothing");
    assert(w.__smokeAlarmState.days[0].alarms[0].hour === 7 && w.__smokeAlarmState.days[0].alarms[0].minute === 0,
      "the stored time is untouched after discarding");
    /* Reopen, step the minute wheel, and commit with 登録. */
    daypop.querySelector(".atime").click();
    assert(w.alarmDraft.hour === 7 && w.alarmDraft.minute === 0, "reopening restarts from the stored time");
    w.alarmWheelDragBy("minute", -56);
    w.alarmWheelRelease("minute");
    assert(w.alarmDraft.minute === 1, "dragging the minute wheel steps the draft (got " + w.alarmDraft.minute + ")");
    assert(pop.querySelector("#awheel-minute .awheel-item.sel").textContent === "01",
      "the minute wheel recentres on the dragged value");
    w.document.getElementById("alarmpop-save").click();
    assert(w.__smokeAlarmWrites.length === 2, "登録 writes once");
    assert(JSON.stringify(w.__smokeAlarmWrites[1]) === '["time",0,1,7,1]',
      "登録 writes the draft time for Monday's alarm (got " + JSON.stringify(w.__smokeAlarmWrites[1]) + ")");
    assert(pop.style.display === "none", "登録 closes the editor");
    assert(daypop.querySelector(".atime").textContent === "7:01", "the popup row shows the committed time");
    lines = w.document.querySelectorAll("#alarm-rows .aday-line");
    assert(lines[0].querySelector(".atime-chip").textContent === "7:01",
      "the weekday row's time chip shows the committed time");
    assert(w.document.getElementById("toast").textContent.includes("保存しました"),
      "登録 confirms with the saved toast");
    assert(JSON.parse(w.AlarmBridge.getAlarmPresets()).times.join(",") === "390,420,421",
      "登録 files the committed time as a preset (got " + JSON.stringify(w.AlarmBridge.getAlarmPresets()) + ")");
    /* 登録ずみ時刻: the editor's presets popup lists the filed times;
       tapping one fills the draft (the commit still needs 登録). */
    w.document.getElementById("alarmdaypop-close").click();
    lines[1].click();
    daypop.querySelector(".atime").click();
    assert(w.document.getElementById("alarmpop-title").textContent === "火曜日の目覚まし",
      "the editor opens for the tapped day");
    const plist = w.document.getElementById("alarmplist");
    assert(plist.style.display === "none", "the presets list starts hidden");
    w.document.getElementById("alarmpop-presets").click();
    assert(plist.style.display === "flex", "登録ずみ時刻 opens the presets list");
    assert(w.document.getElementById("alarmpop").style.display === "flex",
      "the editor stays open under the presets list");
    let prows = plist.querySelectorAll(".apreset-row");
    assert(prows.length === 3, "the list shows the three filed times (got " + prows.length + ")");
    assert([...prows].map((r) => r.querySelector(".apreset-time").textContent).join(",") === "6:30,7:00,7:01",
      "preset rows are sorted by time (got " +
        [...prows].map((r) => r.querySelector(".apreset-time").textContent).join(",") + ")");
    prows[0].querySelector(".apreset-time").click();
    assert(plist.style.display === "none", "choosing a preset closes the list");
    assert(w.alarmDraft.hour === 6 && w.alarmDraft.minute === 30,
      "choosing a preset fills the draft (got " + w.alarmDraft.hour + ":" + w.alarmDraft.minute + ")");
    assert(pop.querySelector("#awheel-hour .awheel-item.sel").textContent === "6" &&
      pop.querySelector("#awheel-minute .awheel-item.sel").textContent === "30",
      "the wheels recentre on the chosen preset");
    assert(w.__smokeAlarmWrites.length === 2, "choosing a preset writes nothing by itself");
    w.document.getElementById("alarmpop-save").click();
    assert(JSON.stringify(w.__smokeAlarmWrites[2]) === '["time",1,1,6,30]',
      "登録 after a preset writes that time for Tuesday's alarm (got " + JSON.stringify(w.__smokeAlarmWrites[2]) + ")");
    assert(JSON.parse(w.AlarmBridge.getAlarmPresets()).times.join(",") === "390,420,421",
      "committing an already-filed time adds no duplicate preset");
    /* A preset's 削除 asks in place; deleting never touches the
       weekday alarms themselves. */
    w.document.getElementById("alarmdaypop-close").click();
    lines = w.document.querySelectorAll("#alarm-rows .aday-line");
    lines[0].click();
    daypop.querySelector(".atime").click();
    w.document.getElementById("alarmpop-presets").click();
    prows = plist.querySelectorAll(".apreset-row");
    const delRow = [...prows].find((r) => r.querySelector(".apreset-time").textContent === "7:00");
    assert(!!delRow, "the 7:00 preset row exists");
    delRow.querySelector(".apreset-del").click();
    let qrow = [...plist.querySelectorAll(".apreset-row")].find((r) => r.querySelector(".apreset-q"));
    assert(!!qrow && qrow.querySelector(".apreset-q").textContent.includes("7:00 を削除しますか？"),
      "tapping a preset's 削除 asks in place (got '" + (qrow ? qrow.querySelector(".apreset-q").textContent : "none") + "')");
    assert(JSON.parse(w.AlarmBridge.getAlarmPresets()).times.join(",") === "390,420,421",
      "nothing is deleted before the confirmation");
    qrow.querySelector(".apreset-del.yes").click();
    assert(JSON.parse(w.AlarmBridge.getAlarmPresets()).times.join(",") === "390,421",
      "confirming removes just that preset (got " + JSON.stringify(w.AlarmBridge.getAlarmPresets()) + ")");
    assert(w.__smokeAlarmWrites.length === 3, "deleting a preset writes no weekday change");
    assert(w.__smokeAlarmState.days[0].alarms[0].hour === 7 && w.__smokeAlarmState.days[0].alarms[0].minute === 1 &&
      w.__smokeAlarmState.days[1].alarms[0].hour === 6 && w.__smokeAlarmState.days[1].alarms[0].minute === 30,
      "the weekday alarms keep their times after a preset delete");
    prows = plist.querySelectorAll(".apreset-row");
    assert(prows.length === 2, "the list re-renders without the deleted preset");
    for (const label of ["6:30", "7:01"]) {
      const row = [...plist.querySelectorAll(".apreset-row")]
        .find((r) => r.querySelector(".apreset-time") && r.querySelector(".apreset-time").textContent === label);
      row.querySelector(".apreset-del").click();
      const crow = [...plist.querySelectorAll(".apreset-row")].find((r) => r.querySelector(".apreset-q"));
      crow.querySelector(".apreset-del.yes").click();
    }
    assert(JSON.parse(w.AlarmBridge.getAlarmPresets()).times.join(",") === "", "all presets can be deleted");
    assert(plist.querySelector(".apreset-empty") !== null &&
      plist.querySelector(".apreset-empty").textContent === "登録ずみの時刻はありません",
      "an empty preset list says so");
    w.document.getElementById("alarmplist-close").click();
    assert(plist.style.display === "none", "the presets list's close button hides it");
    w.document.getElementById("alarmpop-close").click();
    w.document.getElementById("alarmdaypop-close").click();
    /* The ringing overlay: native pushes __alarmRing; the big
       stop button reaches the bridge. */
    w.__alarmRing(true, "7:00");
    const ring = w.document.getElementById("alarmring");
    assert(ring.style.display === "flex", "__alarmRing(true) shows the ringing overlay");
    assert(w.document.getElementById("alarmring-time").textContent === "7:00",
      "the ringing overlay shows the alarm time");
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
    let rows = w.document.querySelectorAll("#alarm-rows .aday-line");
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
    rows = w.document.querySelectorAll("#alarm-rows .aday-line");
    todays = [...rows].filter((r) => r.querySelector(".aday").classList.contains("today"));
    assert(todays.length === 1 && todays[0] === rows[3],
      "after the date changes, the marker follows to Thursday on the next tick");
    w.Date = RealDate;
    dom.window.close();
  }

  // --- round 87/88: several alarms per weekday — the weekday row
  // lines the day's times up in time order (round 88), the day
  // popup renders every alarm, an empty day shows 登録なし plus
  // its add button (in the popup), adding goes through the wheel
  // editor, and each alarm's toggle / delete (inline
  // confirmation) / edit acts on that alarm only ---
  {
    const fx = { days: [
      { alarms: [ { id: 1, on: true, hour: 6, minute: 30 }, { id: 2, on: false, hour: 7, minute: 0 }, { id: 3, on: true, hour: 8, minute: 15 } ] },
      { alarms: [] },
      { alarms: [ { id: 1, on: true, hour: 7, minute: 45 } ] },
      { alarms: [] }, { alarms: [] }, { alarms: [] }, { alarms: [] },
    ] };
    const { dom } = makeDom("{}", true, null, null, fx);
    const w = dom.window;
    await sleep(300);
    w.show("alarm");
    let lines = w.document.querySelectorAll("#alarm-rows .aday-line");
    assert(lines.length === 7, "the alarm screen builds 7 weekday rows (round 87)");
    const monChips = lines[0].querySelectorAll(".atime-chip");
    assert(monChips.length === 3, "Monday's row lines up all 3 of its alarm times (got " + monChips.length + ", round 88)");
    assert([...monChips].map((c) => c.textContent).join(",") === "6:30,7:00,8:15",
      "Monday's times render in time order in the row (round 88)");
    assert(monChips[0].classList.contains("off") === false && monChips[1].classList.contains("off") &&
      monChips[2].classList.contains("off") === false,
      "only the disabled alarm's time is dimmed in the row (round 88)");
    assert(lines[0].querySelector(".aon-state").classList.contains("off") === false,
      "Monday's オン is lit because at least one of its alarms is on (round 88)");
    const tue = lines[1];
    assert(tue.querySelector(".aempty") !== null && tue.querySelector(".aempty").textContent === "登録なし",
      "a day with no alarms shows 登録なし in its row (round 88)");
    /* The next-alarm label scans every alarm of every day. */
    {
      const names = ["月曜日", "火曜日", "水曜日", "木曜日", "金曜日", "土曜日", "日曜日"];
      const now = new Date();
      let want = "目覚ましは設定されていません";
      outer:
      for (let off = 0; off < 8; off++) {
        const di = (now.getDay() + 6 + off) % 7;
        let best = null;
        for (const a of fx.days[di].alarms) {
          if (!a.on) continue;
          const t = new Date(now.getFullYear(), now.getMonth(), now.getDate() + off, a.hour, a.minute, 0, 0);
          if (t.getTime() > now.getTime() && (!best || t.getTime() < best.t)) best = { a, t };
        }
        if (best) {
          want = "次の目覚まし: " + names[di] + " " + best.a.hour + ":" + String(best.a.minute).padStart(2, "0");
          break outer;
        }
      }
      assert(w.document.getElementById("alarm-next").textContent === want,
        "the next-alarm label names the earliest enabled alarm across all days (got '" +
          w.document.getElementById("alarm-next").textContent + "', want '" + want + "', round 87)");
    }
    /* Add flow: Tuesday's row opens its popup; the popup's add
       button opens the editor in add mode; nothing is written
       until 登録; the new alarm lands on Tuesday only. */
    tue.click();
    const daypop = w.document.getElementById("alarmdaypop");
    assert(daypop.style.display === "flex", "tapping the empty day's row opens its popup (round 88)");
    assert(w.document.getElementById("alarmdaypop-title").textContent === "火曜日",
      "the popup names the tapped day (round 88)");
    assert(daypop.querySelector(".aempty") !== null && daypop.querySelector(".aempty").textContent === "登録なし",
      "the popup also shows 登録なし for the empty day (round 88)");
    assert(daypop.querySelector("#alarmdaypop-add") !== null,
      "the popup carries its add button (round 88)");
    const writesBefore = w.__smokeAlarmWrites.length;
    w.document.getElementById("alarmdaypop-add").click();
    const pop = w.document.getElementById("alarmpop");
    assert(pop.style.display === "flex", "the add button opens the wheel editor (round 87)");
    assert(w.document.getElementById("alarmpop-title").textContent === "火曜日の目覚ましを追加",
      "the editor names the day and the add mode (got '" + w.document.getElementById("alarmpop-title").textContent + "', round 87)");
    assert(w.alarmDraft.hour === 7 && w.alarmDraft.minute === 0, "a new alarm's draft starts at 7:00 (round 87)");
    w.alarmWheelStep("hour", 2);
    assert(w.alarmDraft.hour === 9, "the wheels edit the new alarm's draft (round 87)");
    assert(w.__smokeAlarmWrites.length === writesBefore, "adding writes nothing before 登録 (round 87)");
    w.document.getElementById("alarmpop-save").click();
    assert(JSON.stringify(w.__smokeAlarmWrites[w.__smokeAlarmWrites.length - 1]) === '["add",1,9,0]',
      "登録 adds the alarm to Tuesday through the bridge (got " + JSON.stringify(w.__smokeAlarmWrites) + ", round 87)");
    const tueRows = daypop.querySelectorAll(".arow");
    assert(tueRows.length === 1 && tueRows[0].querySelector(".atime").textContent === "9:00" &&
      tueRows[0].querySelector(".aon").checked === true,
      "the added alarm appears on Tuesday, switched on (round 87)");
    assert(daypop.querySelector(".aempty") === null, "the popup's empty note goes away once a day has an alarm (round 87)");
    lines = w.document.querySelectorAll("#alarm-rows .aday-line");
    assert([...lines[1].querySelectorAll(".atime-chip")].map((c) => c.textContent).join(",") === "9:00" &&
      lines[1].querySelector(".aempty") === null,
      "the added alarm's time appears in Tuesday's row (round 88)");
    assert(fx.days[1].alarms.length === 1 && fx.days[1].alarms[0].on === true && fx.days[0].alarms.length === 3,
      "the add touched Tuesday only (round 87)");
    w.document.getElementById("alarmdaypop-close").click();
    /* Per-alarm toggle: Monday's disabled 7:00 (id 2) only. */
    lines[0].click();
    const cb = daypop.querySelectorAll(".arow")[1].querySelector(".aon");
    cb.checked = true;
    cb.dispatchEvent(new w.Event("change"));
    assert(JSON.stringify(w.__smokeAlarmWrites[w.__smokeAlarmWrites.length - 1]) === '["on",0,2,true]',
      "toggling writes setAlarmEnabled for that alarm's id (round 87)");
    assert(fx.days[0].alarms.find((a) => a.id === 2).on === true &&
      fx.days[0].alarms.find((a) => a.id === 1).on === true &&
      fx.days[0].alarms.find((a) => a.id === 3).on === true,
      "the toggle changed only that alarm (round 87)");
    /* Delete: confirmation in place, cancel keeps, confirm removes
       only that alarm. */
    daypop.querySelectorAll(".arow")[2].querySelector(".adel").click();
    const confirmRow = daypop.querySelectorAll(".arow")[2];
    assert(!!confirmRow.querySelector(".adel-q") && confirmRow.querySelector(".adel-q").textContent.includes("8:15 を削除しますか？"),
      "tapping ✕ asks for confirmation in place on that alarm's row (round 87)");
    assert(fx.days[0].alarms.length === 3, "nothing is deleted before the confirmation (round 87)");
    confirmRow.querySelector(".adel-no").click();
    assert(daypop.querySelectorAll(".arow").length === 3 &&
      daypop.querySelectorAll(".arow")[2].querySelector(".atime").textContent === "8:15",
      "やめる restores the alarm row untouched (round 87)");
    daypop.querySelectorAll(".arow")[2].querySelector(".adel").click();
    daypop.querySelectorAll(".arow")[2].querySelector(".adel-yes").click();
    assert(JSON.stringify(w.__smokeAlarmWrites[w.__smokeAlarmWrites.length - 1]) === '["del",0,3]',
      "削除する deletes through the bridge with that alarm's id (round 87)");
    assert([...daypop.querySelectorAll(".arow")].map((r) => r.querySelector(".atime").textContent).join(",") === "6:30,7:00",
      "only the deleted alarm is gone from Monday (round 87)");
    lines = w.document.querySelectorAll("#alarm-rows .aday-line");
    assert([...lines[0].querySelectorAll(".atime-chip")].map((c) => c.textContent).join(",") === "6:30,7:00",
      "Monday's row loses only the deleted alarm's time (round 88)");
    assert(fx.days[0].alarms.map((a) => a.id).join(",") === "1,2" && fx.days[2].alarms.length === 1,
      "the delete removed only that alarm; other days are untouched (round 87)");
    /* Edit: changing Monday's 6:30 (id 1) touches that alarm only. */
    daypop.querySelectorAll(".arow")[0].querySelector(".atime").click();
    assert(w.document.getElementById("alarmpop-title").textContent === "月曜日の目覚まし",
      "editing an existing alarm keeps the plain editor title (round 87)");
    w.alarmWheelStep("minute", 5);
    w.document.getElementById("alarmpop-save").click();
    assert(JSON.stringify(w.__smokeAlarmWrites[w.__smokeAlarmWrites.length - 1]) === '["time",0,1,6,35]',
      "登録 writes the new time for that alarm's id only (round 87)");
    assert(fx.days[0].alarms.find((a) => a.id === 1).hour === 6 && fx.days[0].alarms.find((a) => a.id === 1).minute === 35 &&
      fx.days[0].alarms.find((a) => a.id === 2).hour === 7,
      "the edit changed only that alarm's time (round 87)");
    lines = w.document.querySelectorAll("#alarm-rows .aday-line");
    assert(lines[0].querySelector(".atime-chip").textContent === "6:35",
      "Monday's row shows the edited time (round 88)");
    dom.window.close();
  }

  // --- round 88: the day popup's individual toggles drive the
  // weekday row's オン state (lit while any of the day's alarms is
  // on, dimmed when all are off), and an empty music library shows
  // ファイルがありません in the sound list popup ---
  {
    const fx = { days: [
      { alarms: [ { id: 1, on: true, hour: 6, minute: 30 }, { id: 2, on: false, hour: 7, minute: 0 } ] },
      { alarms: [ { id: 1, on: false, hour: 7, minute: 0 } ] },
      { alarms: [] },
      { alarms: [ { id: 1, on: true, hour: 5, minute: 45 } ] },
      { alarms: [] }, { alarms: [] }, { alarms: [] },
    ] };
    const { dom } = makeDom("{}", true, null, null, fx);
    const w = dom.window;
    await sleep(300);
    w.show("alarm");
    let lines = w.document.querySelectorAll("#alarm-rows .aday-line");
    assert(lines[1].querySelector(".aon-state").classList.contains("off"),
      "a day with every alarm off shows the dimmed オン (round 88)");
    assert(lines[3].querySelector(".aon-state").classList.contains("off") === false,
      "a day with an alarm on shows the lit オン (round 88)");
    assert(lines[2].querySelector(".aon-state").classList.contains("off"),
      "an empty day also shows the dimmed オン (round 88)");
    lines[0].click();
    const daypop = w.document.getElementById("alarmdaypop");
    assert(daypop.querySelectorAll(".arow").length === 2, "the popup lists Monday's two alarms (round 88)");
    let cb = daypop.querySelectorAll(".arow")[0].querySelector(".aon");
    cb.checked = false;
    cb.dispatchEvent(new w.Event("change"));
    lines = w.document.querySelectorAll("#alarm-rows .aday-line");
    assert(lines[0].querySelector(".aon-state").classList.contains("off"),
      "with every Monday alarm off, the row's オン dims (round 88)");
    cb = daypop.querySelectorAll(".arow")[1].querySelector(".aon");
    cb.checked = true;
    cb.dispatchEvent(new w.Event("change"));
    lines = w.document.querySelectorAll("#alarm-rows .aday-line");
    assert(lines[0].querySelector(".aon-state").classList.contains("off") === false,
      "turning one alarm back on lights the row's オン again (round 88)");
    w.document.getElementById("alarmdaypop-close").click();
    /* Empty library: the sound list popup says so. */
    w.__smokeAlarmSounds = [];
    w.show("dash");
    w.show("alarm");
    const frow = w.document.querySelectorAll("#alarm-sound-list .sndrow")[1];
    assert(!!frow, "the file item is present even with an empty library (round 88)");
    frow.click();
    const sndpop = w.document.getElementById("alarmsndpop");
    assert(sndpop.style.display === "flex", "the file item opens the list popup even with an empty library (round 88)");
    assert(sndpop.querySelector(".asnd-empty") !== null &&
      sndpop.querySelector(".asnd-empty").textContent === "ファイルがありません",
      "an empty library shows ファイルがありません (round 88)");
    assert(sndpop.querySelectorAll(".asnd-row").length === 0, "no file rows are offered for an empty library (round 88)");
    dom.window.close();
  }

  // --- round 90: time sets. A set groups several times on one
  // weekday; the weekday row shows it as ONE chip (its earliest
  // time), the day popup as one row (badge + count), and tapping
  // that row opens the set's own popup, where each time keeps the
  // ordinary per-alarm toggle / edit / delete. Creating a set and
  // adding to it go through the wheel editor like any add. ---
  {
    const fx = { days: [
      { alarms: [ { id: 1, on: true, hour: 6, minute: 30 },
                  { id: 2, on: true, hour: 8, minute: 0, set: 1 },
                  { id: 3, on: false, hour: 8, minute: 10, set: 1 },
                  { id: 4, on: true, hour: 8, minute: 20, set: 1 } ] },
      { alarms: [ { id: 1, on: false, hour: 7, minute: 0, set: 1 },
                  { id: 2, on: false, hour: 7, minute: 10, set: 1 } ] },
      { alarms: [] },
      { alarms: [ { id: 1, on: true, hour: 5, minute: 45 } ] },
      { alarms: [] }, { alarms: [] }, { alarms: [] },
    ] };
    const { dom } = makeDom("{}", true, null, null, fx);
    const w = dom.window;
    await sleep(300);
    w.show("alarm");
    let lines = w.document.querySelectorAll("#alarm-rows .aday-line");
    /* The weekday row: the set is one chip with its earliest time. */
    let monChips = lines[0].querySelectorAll(".atime-chip");
    assert([...monChips].map((c) => c.textContent).join(",") === "6:30,8:00",
      "Monday's row shows the solo time and the set's earliest time only (got '" +
        [...monChips].map((c) => c.textContent).join(",") + "', round 90)");
    assert(monChips[1].getAttribute("data-set-id") === "1" && !monChips[1].classList.contains("off"),
      "the set chip is marked as a set and lit while a member is on (round 90)");
    let tueChips = lines[1].querySelectorAll(".atime-chip");
    assert(tueChips.length === 1 && tueChips[0].textContent === "7:00" && tueChips[0].classList.contains("off"),
      "an all-off set shows one dimmed chip with its earliest time (round 90)");
    assert(lines[1].querySelector(".aon-state").classList.contains("off"),
      "a day whose only alarms are an all-off set shows the dimmed オン (round 90)");
    assert(lines[0].querySelector(".aon-state").classList.contains("off") === false,
      "set members count toward the weekday's オン (round 90)");
    /* The next-alarm label scans set members like any alarm. */
    {
      const names = ["月曜日", "火曜日", "水曜日", "木曜日", "金曜日", "土曜日", "日曜日"];
      const now = new Date();
      let want = "目覚ましは設定されていません";
      outer:
      for (let off = 0; off < 8; off++) {
        const di = (now.getDay() + 6 + off) % 7;
        let best = null;
        for (const a of fx.days[di].alarms) {
          if (!a.on) continue;
          const t = new Date(now.getFullYear(), now.getMonth(), now.getDate() + off, a.hour, a.minute, 0, 0);
          if (t.getTime() > now.getTime() && (!best || t.getTime() < best.t)) best = { a, t };
        }
        if (best) {
          want = "次の目覚まし: " + names[di] + " " + best.a.hour + ":" + String(best.a.minute).padStart(2, "0");
          break outer;
        }
      }
      assert(w.document.getElementById("alarm-next").textContent === want,
        "the next-alarm label considers set members (got '" +
          w.document.getElementById("alarm-next").textContent + "', want '" + want + "', round 90)");
    }
    /* The day popup: the set is one row with badge + count. */
    lines[0].click();
    const daypop = w.document.getElementById("alarmdaypop");
    const setpop = w.document.getElementById("alarmsetpop");
    let popRows = daypop.querySelectorAll("#alarmdaypop-rows .arow");
    assert(popRows.length === 2, "Monday's popup shows the solo row plus one set row (got " + popRows.length + ", round 90)");
    const setRow = daypop.querySelector(".aset-row");
    assert(!!setRow && setRow.querySelector(".aset-badge").textContent === "セット" &&
      setRow.querySelector(".aset-count").textContent === "3件" &&
      setRow.querySelector(".atime").textContent === "8:00",
      "the set row carries the セット badge, the count and the earliest time (round 90)");
    assert(setRow.classList.contains("off") === false, "the set row is lit while a member is on (round 90)");
    /* Opening the set: members keep their ordinary rows. */
    setRow.click();
    assert(setpop.style.display === "flex", "tapping the set row opens the set popup (round 90)");
    assert(w.document.getElementById("alarmsetpop-title").textContent.includes("月曜日のセット"),
      "the set popup names the weekday and the set (got '" +
        w.document.getElementById("alarmsetpop-title").textContent + "', round 90)");
    let memberRows = setpop.querySelectorAll(".arow");
    assert(memberRows.length === 3 &&
      [...memberRows].map((r) => r.querySelector(".atime").textContent).join(",") === "8:00,8:10,8:20",
      "the set popup lists the member times in order (round 90)");
    assert(memberRows[0].querySelector(".aon").checked === true &&
      memberRows[1].querySelector(".aon").checked === false &&
      memberRows[2].querySelector(".aon").checked === true,
      "each member keeps its own toggle state (round 90)");
    /* Toggling members off one by one: the bridge writes are the
       ordinary per-alarm ones; once every member is off, the set
       row and the weekday chip dim (the day itself stays lit via
       the solo 6:30). */
    let cb = memberRows[0].querySelector(".aon");
    cb.checked = false;
    cb.dispatchEvent(new w.Event("change"));
    assert(JSON.stringify(w.__smokeAlarmWrites[w.__smokeAlarmWrites.length - 1]) === '["on",0,2,false]',
      "a member toggle writes setAlarmEnabled for that member's id (round 90)");
    cb = setpop.querySelectorAll(".arow")[2].querySelector(".aon");
    cb.checked = false;
    cb.dispatchEvent(new w.Event("change"));
    w.document.getElementById("alarmsetpop-close").click();
    assert(setpop.style.display === "none", "the set popup's close button hides it (round 90)");
    assert(daypop.querySelector(".aset-row").classList.contains("off"),
      "with every member off, the set row in the day popup dims (round 90)");
    lines = w.document.querySelectorAll("#alarm-rows .aday-line");
    monChips = lines[0].querySelectorAll(".atime-chip");
    assert(monChips[1].classList.contains("off") &&
      lines[0].querySelector(".aon-state").classList.contains("off") === false,
      "the set chip dims while the day's オン stays lit via the solo alarm (round 90)");
    /* Turn one member back on: chip and set row light up again. */
    daypop.querySelector(".aset-row").click();
    cb = setpop.querySelectorAll(".arow")[0].querySelector(".aon");
    cb.checked = true;
    cb.dispatchEvent(new w.Event("change"));
    w.document.getElementById("alarmsetpop-close").click();
    lines = w.document.querySelectorAll("#alarm-rows .aday-line");
    assert(lines[0].querySelectorAll(".atime-chip")[1].classList.contains("off") === false,
      "one member back on lights the set chip again (round 90)");
    /* Adding a time inside the set: the editor opens in add-to-set
       mode; nothing is written until 登録; the member lands in the
       set and the day popup's count follows. */
    daypop.querySelector(".aset-row").click();
    const writesBeforeAdd = w.__smokeAlarmWrites.length;
    w.document.getElementById("alarmsetpop-add").click();
    const pop = w.document.getElementById("alarmpop");
    assert(pop.style.display === "flex", "the set popup's add button opens the wheel editor (round 90)");
    assert(w.document.getElementById("alarmpop-title").textContent === "月曜日のセットに時刻を追加",
      "the editor names the add-to-set mode (got '" +
        w.document.getElementById("alarmpop-title").textContent + "', round 90)");
    assert(w.alarmDraft.hour === 7 && w.alarmDraft.minute === 0, "the add-to-set draft starts at 7:00 (round 90)");
    w.alarmWheelStep("hour", 2);
    assert(w.__smokeAlarmWrites.length === writesBeforeAdd, "adding to a set writes nothing before 登録 (round 90)");
    w.document.getElementById("alarmpop-save").click();
    assert(JSON.stringify(w.__smokeAlarmWrites[w.__smokeAlarmWrites.length - 1]) === '["setadd",0,1,9,0]',
      "登録 adds the time to the set through the bridge (got " +
        JSON.stringify(w.__smokeAlarmWrites[w.__smokeAlarmWrites.length - 1]) + ", round 90)");
    assert(pop.style.display === "none" && setpop.style.display === "flex",
      "登録 closes the editor and returns to the still-open set popup (round 90)");
    memberRows = setpop.querySelectorAll(".arow");
    assert(memberRows.length === 4 &&
      [...memberRows].map((r) => r.querySelector(".atime").textContent).join(",") === "8:00,8:10,8:20,9:00",
      "the added time appears inside the set (round 90)");
    assert(fx.days[0].alarms.filter((a) => a.set === 1).length === 4,
      "the bridge state holds the new member in the same set (round 90)");
    w.document.getElementById("alarmsetpop-close").click();
    assert(daypop.querySelector(".aset-row .aset-count").textContent === "4件",
      "the day popup's set row count follows the add (round 90)");
    /* Editing a member's time uses the ordinary editor and write. */
    daypop.querySelector(".aset-row").click();
    setpop.querySelectorAll(".arow")[1].querySelector(".atime").click();
    assert(w.document.getElementById("alarmpop-title").textContent === "月曜日の目覚まし",
      "editing a member keeps the plain editor title (round 90)");
    w.alarmWheelStep("minute", 5);
    w.document.getElementById("alarmpop-save").click();
    assert(JSON.stringify(w.__smokeAlarmWrites[w.__smokeAlarmWrites.length - 1]) === '["time",0,3,8,15]',
      "登録 writes the member's new time by id (round 90)");
    assert([...setpop.querySelectorAll(".arow")].map((r) => r.querySelector(".atime").textContent).join(",") === "8:00,8:15,8:20,9:00",
      "the member list re-sorts after the edit (round 90)");
    /* Deleting a member inside the set: in-place confirmation. */
    const lastRow = setpop.querySelectorAll(".arow")[3];
    lastRow.querySelector(".adel").click();
    const confirmRow = setpop.querySelectorAll(".arow")[3];
    assert(!!confirmRow.querySelector(".adel-q") && confirmRow.querySelector(".adel-q").textContent.includes("9:00 を削除しますか？"),
      "a member's ✕ asks for confirmation in place (round 90)");
    confirmRow.querySelector(".adel-yes").click();
    assert(JSON.stringify(w.__smokeAlarmWrites[w.__smokeAlarmWrites.length - 1]) === '["del",0,5]',
      "削除する deletes the member by id (round 90)");
    assert(setpop.querySelectorAll(".arow").length === 3 &&
      fx.days[0].alarms.filter((a) => a.set === 1).length === 3,
      "only that member is gone from the set (round 90)");
    w.document.getElementById("alarmsetpop-close").click();
    w.document.getElementById("alarmdaypop-close").click();
    /* Creating a set on an empty day: セットを追加 in the day
       popup, first time via the editor, then it behaves like any
       set. Deleting its only member dissolves it. */
    lines = w.document.querySelectorAll("#alarm-rows .aday-line");
    lines[2].click();
    assert(daypop.querySelector(".aempty") !== null, "Wednesday starts empty in its popup (round 90)");
    w.document.getElementById("alarmdaypop-setadd").click();
    assert(pop.style.display === "flex" &&
      w.document.getElementById("alarmpop-title").textContent === "水曜日のセットを追加",
      "セットを追加 opens the editor in create-set mode (got '" +
        w.document.getElementById("alarmpop-title").textContent + "', round 90)");
    w.alarmWheelStep("hour", 1);
    w.document.getElementById("alarmpop-save").click();
    assert(JSON.stringify(w.__smokeAlarmWrites[w.__smokeAlarmWrites.length - 1]) === '["setnew",2,8,0]',
      "登録 creates the set through the bridge (got " +
        JSON.stringify(w.__smokeAlarmWrites[w.__smokeAlarmWrites.length - 1]) + ", round 90)");
    const wedSetRow = daypop.querySelector(".aset-row");
    assert(!!wedSetRow && wedSetRow.querySelector(".aset-count").textContent === "1件" &&
      wedSetRow.querySelector(".atime").textContent === "8:00",
      "the new set appears in Wednesday's popup as a one-time set row (round 90)");
    assert(fx.days[2].alarms.length === 1 && fx.days[2].alarms[0].set === 1,
      "the bridge state holds Wednesday's set with its first time (round 90)");
    lines = w.document.querySelectorAll("#alarm-rows .aday-line");
    const wedChips = lines[2].querySelectorAll(".atime-chip");
    assert(wedChips.length === 1 && wedChips[0].textContent === "8:00" &&
      wedChips[0].getAttribute("data-set-id") === "1",
      "Wednesday's row shows the new set as one representative chip (round 90)");
    wedSetRow.click();
    assert(setpop.style.display === "flex" && setpop.querySelectorAll(".arow").length === 1,
      "the new set opens with its single member (round 90)");
    setpop.querySelector(".arow .adel").click();
    setpop.querySelector(".arow .adel-yes").click();
    assert(JSON.stringify(w.__smokeAlarmWrites[w.__smokeAlarmWrites.length - 1]) === '["del",2,1]',
      "deleting the set's last member writes the ordinary delete (round 90)");
    assert(setpop.style.display === "none", "the set popup closes itself once the set is gone (round 90)");
    assert(daypop.querySelector(".aset-row") === null && daypop.querySelector(".aempty") !== null,
      "the dissolved set leaves the day empty again (round 90)");
    lines = w.document.querySelectorAll("#alarm-rows .aday-line");
    assert(lines[2].querySelector(".aempty") !== null &&
      lines[2].querySelector(".aon-state").classList.contains("off"),
      "Wednesday's row is back to 登録なし with a dimmed オン (round 90)");
    dom.window.close();
  }

  // --- round 87: when the song changes (including the automatic
  // advance on 'ended'), the list scrolls so the playing row is
  // inside the visible viewport — not merely inside the 30-row
  // window; afterwards the user's own scrolling is left alone
  // (the round-83 fix must not regress) ---
  {
    const { dom } = makeDom("{}");
    const w = dom.window;
    await sleep(300);
    w.show("music");
    await until(() => w.musicInitDone === true);
    const box = w.document.getElementById("fp-list");
    Object.defineProperty(box, "clientHeight", { configurable: true, value: w.FP_ROW_H * 6 });
    const tracks = [];
    for (let i = 0; i < 48; i++) {
      tracks.push({ id: "r87-" + i, name: "曲" + String(i).padStart(2, "0"), src: "idb", url: "", blob: null,
        coverUrl: null, coverBlob: null, fav: false, lists: [], addedAt: i });
    }
    w.lib = tracks; w.fpView = "all";
    w.fpRebuildView(); w.fpRender();
    const visible = (idx) => {
      const top = idx * w.FP_ROW_H, bot = top + w.FP_ROW_H;
      return top >= box.scrollTop && bot <= box.scrollTop + box.clientHeight;
    };
    w.fpPlay(2);
    assert(w.fpIdx === 2 && visible(2), "the tapped track starts out visible (round 87)");
    /* Automatic advance, six songs: the playing row moves below the
       viewport while staying inside the rendered window. */
    for (let k = 0; k < 6; k++) w.fplayer.dispatchEvent(new w.Event("ended"));
    assert(w.fpIdx === 8, "the 'ended' event advances to the next track (idx " + w.fpIdx + ", round 87)");
    assert(box.scrollTop === 9 * w.FP_ROW_H - box.clientHeight,
      "the list scrolls so the advanced-to row sits at the viewport's bottom edge (scrollTop " + box.scrollTop + ", round 87)");
    assert(visible(8), "the playing row is inside the viewport after auto-advance (round 87)");
    assert(box.textContent.includes("曲08"), "the playing row is rendered after auto-advance (round 87)");
    /* Advance beyond the window: window and scroll move together. */
    for (let k = 0; k < 27; k++) w.fplayer.dispatchEvent(new w.Event("ended"));
    assert(w.fpIdx === 35, "auto-advance reaches track 35 (round 87)");
    box.dispatchEvent(new w.Event("scroll")); /* the scroll the follow itself causes */
    assert(visible(35), "the playing row stays visible after advancing beyond the window (round 87)");
    assert(box.textContent.includes("曲35"), "the playing row is rendered after advancing beyond the window (round 87)");
    /* The user scrolls away by hand: no snap-back, no blank list. */
    box.scrollTop = 0;
    box.dispatchEvent(new w.Event("scroll"));
    w.fpRender();
    assert(box.scrollTop === 0 && w.fpWinStart === 0, "manual scrolling is left alone after the follow (round 87)");
    assert(box.textContent.includes("曲00") && !box.textContent.includes("曲35"),
      "the list shows the user's scroll position, not the playing track (round 87)");
    /* Short lists (no virtualisation) follow the same way. */
    w.lib = tracks.slice(0, 10); w.fpView = "all";
    w.fpRebuildView(); w.fpRender();
    box.scrollTop = 0;
    w.fpPlay(0);
    for (let k = 0; k < 8; k++) w.fplayer.dispatchEvent(new w.Event("ended"));
    assert(w.fpIdx === 8 && box.scrollTop === 9 * w.FP_ROW_H - box.clientHeight && visible(8),
      "a short list also scrolls the playing row into view on auto-advance (round 87)");
    dom.window.close();
  }


  /* ===== バグ修正: 天気の最高/最低の矢印が重ならない形 =====
     最高/最低の行 (.hilo) には矢印2組だけを折り返しなしで並べ、
     レーダーボタンは行の外に出す（ラウンド72で、見出しを消して
     空いたカード左上に移動）。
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
    /* ラウンド72 項目6（ユーザー指示）: 見出しのピンと「天気」の
       文字は削除し、レーダーボタンはその空いた左上（.wxnow の
       先頭・通常フロー）に置く。最高/最低の行の中には無いこと、
       ボタンの配線（クリックでレーダーが開く）が生きていること
       をここで固定する。 */
    const wxnow = w.document.querySelector("#scr-dash .wxnow");
    assert(wxnow.querySelector(".whead") === null,
      "the weather card header (pin + 天気 label) is gone (round 72 item 6)");
    const radarBtn = w.document.getElementById("btn-radar");
    assert(radarBtn !== null && radarBtn.parentElement === wxnow && wxnow.firstElementChild === radarBtn,
      "the radar button sits at the top of the weather card (round 72 item 6)");
    assert(w.getComputedStyle(radarBtn).position === "static",
      "the radar button is in flow at the card's top-left, not overlaid (round 72 item 6)");
    assert(w.document.querySelector("#scr-dash .hilo #btn-radar") === null,
      "the radar button is not inside the hi/lo line (weather arrow overlap fix)");
    radarBtn.click();
    const radarOpened = await until(() => w.document.getElementById("radar").classList.contains("on"));
    assert(radarOpened, "the radar button still opens the radar (round 72 item 6)");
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

  /* ===== round 72: 初回設定の保存で完了が伝わること =====
     保存ボタンは、閉じるボタンとウィザードと並ぶ「設定を終える」
     経路の1つ。ここが onDashboardConfigured を呼ばないと、
     ネイティブの完了印が立たず、次回起動でパネルが勝手に開く。 */
  {
    const { dom } = makeDom("{}", true, null, { setupPhase: () => 1 });
    const w = dom.window;
    await sleep(300);
    let ret = "";
    for (let i = 0; i < 50 && ret !== "done"; i++) { ret = w.__openDashboardFirstRun(); if (ret !== "done") await sleep(100); }
    assert(ret === "done", "first-run panel opens for the save-path test (round 72)");
    w.document.getElementById("btn-save").click();
    const reported = await until(() => w.__smokeConfiguredCount >= 1);
    assert(reported, "saving the first-run panel reports onDashboardConfigured (round 72 item 1)");
    await sleep(200);
    assert(w.__smokeConfiguredCount === 1, "the save reports completion exactly once (got " + w.__smokeConfiguredCount + ")");
    assert(!w.document.getElementById("panel").classList.contains("on"), "the panel closes after save (round 72 item 1)");
    const savedStore = JSON.parse(w.localStorage.getItem("echoshow5-fe-v1") || "{}");
    assert(savedStore.setupDone === "1", "the save sets the page-side setupDone marker (round 72 item 1)");
    dom.window.close();
  }

  /* ===== round 72: 保存済みの状態で再起動したら何も開かない ===== */
  {
    const { dom } = makeDom(JSON.stringify({ setupDone: "1" }), true);
    const w = dom.window;
    await sleep(400);
    assert(!w.document.getElementById("panel").classList.contains("on"),
      "a saved state relaunches without the settings panel (round 72 item 1)");
    assert(!w.document.getElementById("wizard").classList.contains("on"),
      "a saved state relaunches without the wizard (round 72 item 1)");
    dom.window.close();
  }
  {
    /* ページ側の完了印が無くても、ネイティブが完了 (DONE) なら
       取り込んでウィザードを開かない（ブートストラップ経由の
       完了や、旧ビルドで保存した端末の移行経路）。 */
    const { dom } = makeDom("{}", true);
    const w = dom.window;
    await sleep(400);
    const adopted = JSON.parse(w.localStorage.getItem("echoshow5-fe-v1") || "{}");
    assert(adopted.setupDone === "1", "a native-DONE state is adopted into the page marker (round 72 item 1)");
    assert(!w.document.getElementById("wizard").classList.contains("on"),
      "a native-DONE state does not open the wizard (round 72 item 1)");
    assert(!w.document.getElementById("panel").classList.contains("on"),
      "a native-DONE state does not open the panel (round 72 item 1)");
    dom.window.close();
  }

  /* ===== round 72: ホームのニュースはタグなし・見出しは折り返す ===== */
  {
    const { dom } = makeDom(JSON.stringify({
      setupDone: "1",
      newsCats: [{ label: "全体", src: "Yahoo!ニュース", url: "https://example.com/top.xml" }],
    }), true);
    const w = dom.window;
    await sleep(300);
    const LONG = "とても長い見出しです。これは折り返して全文が読めることを確かめるための見出しです。途中で切れてはいけません。";
    w.renderNews([{ title: LONG, link: "https://example.com/a" }, { title: "短い見出し", link: "" }]);
    const items = [...w.document.querySelectorAll("#news-list .nitem")];
    assert(items.length === 2, "home news renders the items (round 72 item 2)");
    assert(items.every((n) => n.querySelector(".cat") === null),
      "home news items carry no tag label (round 72 item 2)");
    assert(items[0].querySelector(".ttl").textContent === LONG,
      "the home headline text is complete in the DOM (round 72 item 2)");
    const ttlStyle = w.getComputedStyle(items[0].querySelector(".ttl"));
    assert(ttlStyle.whiteSpace === "normal",
      "home headlines wrap (white-space:normal, got '" + ttlStyle.whiteSpace + "') (round 72 item 2)");
    assert(w.getComputedStyle(items[0]).alignItems === "flex-start",
      "home news items align to the first line (round 72 item 2)");
    dom.window.close();
  }

  /* ===== round 73: ホームのニュースは見出しと読み上げだけ／カレンダーの凡例なし／画面ごとの壁紙 ===== */
  {
    const { dom } = makeDom(JSON.stringify({
      setupDone: "1",
      newsCats: [{ label: "全体", src: "Yahoo!ニュース", url: "https://example.com/top.xml" }],
    }), true);
    const w = dom.window;
    await sleep(300);
    w.renderNews([{ title: "見出しその1", link: "https://example.com/a" }, { title: "見出しその2", link: "" }]);
    const items = [...w.document.querySelectorAll("#news-list .nitem")];
    assert(items.length === 2, "home news renders the items (round 73)");
    assert(items.every((n) => n.querySelector(".src") === null),
      "home news items carry no source pill (round 73 item A)");
    assert(!w.document.getElementById("news-list").textContent.includes("Yahoo!ニュース"),
      "the source name text is gone from home news (round 73 item A)");
    assert(items.every((n) => n.querySelector(".spk") !== null),
      "the read-aloud icon is still on each home headline (round 73 item A)");
    /* Round 74 item A: the icon moved to the LEFT of the headline
       at 13px (the height of the 1804 pill's small source text);
       nothing icon-like remains on the right. */
    assert(items.every((n) => n.firstElementChild === n.querySelector(".spk") &&
      n.querySelector(".spk").nextElementSibling === n.querySelector(".ttl")),
      "the read-aloud icon sits at the LEFT of each home headline (round 74 item A)");
    assert(items.every((n) => n.querySelector(".ttl").nextElementSibling === null),
      "nothing icon-like remains on the right of home headlines (round 74 item A)");
    assert(w.getComputedStyle(items[0].querySelector(".spk")).fontSize === "13px",
      "the left icon is 13px — the height of the 1804 pill's small source text (round 74 item A)");
    /* Round 74 item B: the headline column is widened rightward,
       stopping 12px before the calendar panel's left edge (540).
       (jsdom reports no used width, so read the CSS rule itself.) */
    let newsRuleWidth = "";
    for (const sheet of w.document.styleSheets) {
      for (const rule of sheet.cssRules) {
        if (rule.selectorText === "#scr-dash .news") newsRuleWidth = rule.style.width;
      }
    }
    assert(newsRuleWidth === "498px",
      "the home headline column is widened to 498px (right edge 528, before the calendar panel) (round 74 item B, got '" + newsRuleWidth + "')");
    assert(w.document.getElementById("ntabs") === null && typeof w.buildNewsTabs === "undefined",
      "no tag/tab row and no tab builder on the home screen (round 73 item B)");
    assert(w.document.querySelector("#calpanel .callegend") === null,
      "the calendar header has no static 予定あり legend element (round 73 item C; round 79's header mark is the dynamic #cal-evmark)");
    assert(w.document.querySelector("#scr-news .bgimg").getAttribute("data-bg") === "wp-news.webp",
      "the news screen uses its own wallpaper (round 73 wallpapers)");
    assert(w.document.querySelector("#scr-alarm .bgimg").getAttribute("data-bg") === "wp-alarm.webp",
      "the alarm screen uses its own wallpaper (round 73 wallpapers)");
    assert(w.document.getElementById("dash-bg").getAttribute("src") === "wp-dash-1.webp",
      "the home screen keeps its wallpaper (round 73 wallpapers)");
    /* 設定画面の壁紙: パネルを初めて開いたときに panelBgEnsure が
       背景（wp-settings.webp＋影）をインラインで載せる。 */
    w.document.getElementById("pager-settings").click();
    const panelReady = await until(() =>
      w.document.getElementById("panel").classList.contains("on") &&
      w.document.getElementById("panel").getAttribute("data-wpbg") === "1");
    assert(panelReady, "opening the settings panel applies its wallpaper (round 73 settings wallpaper)");
    assert(w.document.getElementById("panel").style.backgroundImage.includes("wp-settings.webp"),
      "the settings panel background is wp-settings.webp under the shade (round 73 settings wallpaper)");
    /* ラウンド75: 設定パネルの影はニュース画面と同一値 (.55/.30/.18)
       で、壁紙の見え方を揃える。地色は透明、文字には影が付く。 */
    const pbg = w.document.getElementById("panel").style.backgroundImage;
    assert(pbg.includes("rgba(7, 13, 30, 0.55)") && pbg.includes("rgba(7, 13, 30, 0.3)") && pbg.includes("rgba(7, 13, 30, 0.18)"),
      "the settings panel shade matches the news screen (.55/.30/.18) (round 75 settings transparency, got '" + pbg + "')");
    assert(!pbg.includes("0.9") && !pbg.includes("0.82") && !pbg.includes("0.76"),
      "the old heavy settings shade (.90/.82/.76) is gone (round 75 settings transparency)");
    assert(w.document.getElementById("panel").style.backgroundColor === "transparent",
      "the settings panel base colour is cleared so the wallpaper shows through (round 75 settings transparency)");
    assert(w.document.getElementById("panel").style.textShadow.includes("1px 5px") &&
      w.document.getElementById("panel").style.textShadow.includes("rgba(0, 0, 0, 0.9)"),
      "the settings panel text carries the news-style shadow for readability (round 75 settings transparency, got '" +
        w.document.getElementById("panel").style.textShadow + "')");
    dom.window.close();
  }

  /* ===== round 73: ニュース画面のタグは1行のまま横へ滑る ===== */
  {
    const P2 = (n) => String(n).padStart(2, "0");
    const ago = (n, hh) => {
      const d = new Date(Date.now() - n * 86400000);
      return d.getFullYear() + "-" + P2(d.getMonth() + 1) + "-" + P2(d.getDate()) + " " + P2(hh) + ":00:00";
    };
    const cats = [];
    for (let i = 1; i <= 9; i++) cats.push({ label: "タグ" + i, src: "Yahoo!ニュース", url: "https://example.com/c" + i + ".xml" });
    const { dom } = makeDom(JSON.stringify({ setupDone: "1", newsCats: cats }), true);
    const w = dom.window;
    await sleep(300);
    w.fetch = (url) => {
      const u = String(url);
      if (u.includes("rss2json")) {
        const m = u.match(/c(\d)\.xml/);
        const items = m ? [{ title: "タグ" + m[1] + "の見出し", link: "https://example.com/x", pubDate: ago(0, 10) }] : [];
        return Promise.resolve({ ok: true, status: 200,
          headers: { get: () => null },
          json: () => Promise.resolve({ status: "ok", items }),
          text: () => Promise.resolve("") });
      }
      return Promise.reject(new Error("offline in smoke test"));
    };
    w.show("news");
    const strip = w.document.getElementById("news-tags");
    const chipsReady = await until(() => strip.querySelectorAll("button").length === 10);
    assert(chipsReady, "all-tags plus nine tag chips are in the strip (got " +
      strip.querySelectorAll("button").length + ") (round 73 tag strip)");
    const stripStyle = w.getComputedStyle(strip);
    assert(stripStyle.flexWrap === "nowrap",
      "the tag strip never wraps (flex-wrap:nowrap, got '" + stripStyle.flexWrap + "') (round 73 tag strip)");
    assert(stripStyle.overflowX === "auto",
      "the tag strip scrolls sideways (overflow-x:auto, got '" + stripStyle.overflowX + "') (round 73 tag strip)");
    const chipStyle = w.getComputedStyle(strip.querySelectorAll("button")[9]);
    assert(chipStyle.flexShrink === "0" || chipStyle.flex === "none",
      "tag chips do not shrink to fit (round 73 tag strip)");
    const last = strip.querySelectorAll("button")[9];
    assert(last.textContent === "タグ9", "the last tag is in the DOM beyond the visible row (round 73 tag strip)");
    last.click();
    const filtered = await until(() =>
      [...w.document.querySelectorAll("#news-full-list .nitem .ttl")].some((e) => e.textContent.includes("タグ9の見出し")));
    assert(filtered, "the off-row tag stays tappable and filters the list (round 73 tag strip)");
    assert(strip.querySelectorAll("button")[9].classList.contains("sel"),
      "the tapped off-row tag shows the selected state (round 73 tag strip)");
    dom.window.close();
  }

  /* ===== round 73: ラジオ再生後にニュース画面が読み込み中で固まらない =====
     再現手順: ニュースを開く→ラジオを再生→定期リフレッシュが
     ニュース画面のキャッシュを消す（ラジオ画面に居る間）→
     ニュース画面を開き直す。修正前は取得が始まらず読み込み中の
     まま固まった。ついでに、全取得が失敗した場合も読み込み中が
     解除される（フェイルセーフ）ことを確認する。 */
  {
    const P2 = (n) => String(n).padStart(2, "0");
    const today = (hh) => {
      const d = new Date();
      return d.getFullYear() + "-" + P2(d.getMonth() + 1) + "-" + P2(d.getDate()) + " " + P2(hh) + ":00:00";
    };
    const okFetch = (url) => {
      const u = String(url);
      if (u.includes("rss2json")) {
        return Promise.resolve({ ok: true, status: 200,
          headers: { get: () => null },
          json: () => Promise.resolve({ status: "ok", items: [
            { title: "固まり再現の見出し1", link: "https://example.com/1", pubDate: today(10) },
            { title: "固まり再現の見出し2", link: "https://example.com/2", pubDate: today(9) },
          ] }),
          text: () => Promise.resolve("") });
      }
      if (u.includes("somafm.com/channels.json")) {
        return Promise.resolve({ ok: true, status: 200, headers: { get: () => null },
          json: () => Promise.resolve({ channels: [] }), text: () => Promise.resolve("{}") });
      }
      return Promise.reject(new Error("offline in smoke test"));
    };
    const { dom } = makeDom(JSON.stringify({
      setupDone: "1",
      newsCats: [{ label: "全体", src: "Yahoo!ニュース", url: "https://example.com/top.xml" }],
    }), true);
    const w = dom.window;
    await sleep(300);
    w.fetch = okFetch;
    w.show("news");
    const firstOk = await until(() =>
      w.document.getElementById("news-full-list").textContent.includes("固まり再現の見出し1"));
    assert(firstOk, "the news screen loads its headlines on first open (round 73 radio-news)");
    /* ラジオを再生する（メディア要素は実機相当に差し替え） */
    w.show("radio");
    const radioReady = await until(() => typeof w.togglePlay === "function");
    assert(radioReady, "the radio part loads (round 73 radio-news)");
    const pl = w.document.getElementById("player");
    pl.play = () => Promise.resolve(); pl.pause = () => {};
    w.togglePlay(w.musicStations()[0]);
    await sleep(200);
    assert(!!w.eval("curPlay.url"), "a radio station is playing (round 73 radio-news)");
    /* 30分ごとの定期リフレッシュが、ラジオ画面に居る間に
       ニュース画面のキャッシュを消した状態を再現する */
    w.eval("newsCache = {}; newsPageCache = {};");
    w.show("news");
    const healed = await until(() =>
      w.document.getElementById("news-full-list").textContent.includes("固まり再現の見出し1"));
    assert(healed, "after radio playback and a cache-clearing refresh, the news screen reloads its headlines (round 73 radio-news)");
    assert(!w.document.getElementById("news-full-list").textContent.includes("読み込み中"),
      "the news screen is not stuck on the loading indication (round 73 radio-news)");
    dom.window.close();
  }
  {
    /* フェイルセーフ: 全ての取得が失敗しても読み込み中で固まらない */
    const { dom } = makeDom(JSON.stringify({
      setupDone: "1",
      newsCats: [{ label: "全体", src: "Yahoo!ニュース", url: "https://example.com/top.xml" }],
    }), true);
    const w = dom.window;
    await sleep(300);
    w.fetch = () => Promise.reject(new Error("offline in smoke test"));
    w.show("news");
    const failed = await until(() =>
      w.document.getElementById("news-full-list").textContent.includes("取得できませんでした"), 15000);
    assert(failed, "when every news fetch fails, the loading state clears into a failure message (round 73 radio-news fail-safe)");
    assert(!w.document.getElementById("news-full-list").textContent.includes("読み込み中"),
      "a failed load never leaves the loading indication up (round 73 radio-news fail-safe)");
    dom.window.close();
  }

  /* ===== round 74: ニュース取得の永久ラッチ（検証子 304 の罠） =====
     実機の症状: ラジオ再生の後などにニュース画面を開いても、見出しが
     二度と出ない（表示は「取得できませんでした」で固まらないが、
     データが永遠に来ない）。仕組み: 成功した取得が rss2json の
     ETag を localStorage に残し、後の取得は If-None-Match 付きに
     なる。定期リフレッシュがニュース画面のキャッシュ（メモリのみ）
     を消した後は、手元にデータが無いのに 304 が「未変更」扱いされ、
     予備路にも行かず、開き直しても同じ 304 で永久に直らない。
     修正: 手元にデータが無い場合の 304 は「未変更」ではない。
     検証子を捨てて、その経路を無条件でもう一度取りに行く。 */
  {
    const P2 = (n) => String(n).padStart(2, "0");
    const todayStr = (hh) => {
      const d = new Date();
      return d.getFullYear() + "-" + P2(d.getMonth() + 1) + "-" + P2(d.getDate()) + " " + P2(hh) + ":00:00";
    };
    let condCalls = 0;
    const latchFetch = (url, opts) => {
      const u = String(url);
      if (u.includes("rss2json")) {
        const inm = opts && opts.headers && opts.headers["If-None-Match"];
        if (inm) {
          condCalls++;
          return Promise.resolve({ ok: false, status: 304, headers: { get: () => null },
            json: () => Promise.reject(new Error("304 has no body")), text: () => Promise.resolve("") });
        }
        return Promise.resolve({ ok: true, status: 200,
          headers: { get: (h) => (h === "ETag" ? '"n74"' : null) },
          json: () => Promise.resolve({ status: "ok", items: [
            { title: "ラッチ再現の見出し", link: "https://example.com/1", pubDate: todayStr(10) }] }),
          text: () => Promise.resolve("") });
      }
      if (u.includes("somafm.com/channels.json")) {
        return Promise.resolve({ ok: true, status: 200, headers: { get: () => null },
          json: () => Promise.resolve({ channels: [] }), text: () => Promise.resolve("{}") });
      }
      return Promise.reject(new Error("offline in smoke test"));
    };
    const { dom } = makeDom(JSON.stringify({
      setupDone: "1",
      newsCats: [{ label: "全体", src: "Yahoo!ニュース", url: "https://example.com/top.xml" }],
    }), true);
    const w = dom.window;
    await sleep(300);
    w.fetch = latchFetch;
    w.show("news");
    const firstOk = await until(() =>
      w.document.getElementById("news-full-list").textContent.includes("ラッチ再現の見出し"));
    assert(firstOk, "the news screen loads headlines before the latch sequence (round 74 news latch)");
    assert(w.condValidators && Object.keys(w.condValidators).some((k) => k.includes("rss2json")),
      "the successful fetch stored a validator for the rss2json URL (round 74 news latch)");
    /* ラジオを再生し、再生中に定期リフレッシュが両キャッシュを
       消した状態を作ってから、ニュース画面を開き直す */
    w.show("radio");
    const radioReady = await until(() => typeof w.togglePlay === "function");
    assert(radioReady, "the radio part loads (round 74 news latch)");
    const pl = w.document.getElementById("player");
    pl.play = () => Promise.resolve(); pl.pause = () => {};
    w.togglePlay(w.musicStations()[0]);
    await sleep(150);
    assert(!!w.eval("curPlay.url"), "a radio station is playing (round 74 news latch)");
    w.eval("newsCache = {}; newsPageCache = {};");
    w.show("news");
    const healed = await until(() =>
      w.document.getElementById("news-full-list").textContent.includes("ラッチ再現の見出し"), 6000);
    assert(condCalls >= 1, "the reopen really sent the stored validator and met a 304 (round 74 news latch)");
    assert(healed, "after radio playback and a cache-clearing refresh, reopening the news screen fetches headlines again even though the route answers 304 to the stored validator (round 74 news latch)");
    dom.window.close();
  }
  {
    /* ホーム側: 検証子だけが残っていて手元にデータが無い状態で
       loadNews しても、304 で「読み込み中」のまま固まらないこと。 */
    const rssUrl = "https://api.rss2json.com/v1/api.json?rss_url=" +
      encodeURIComponent("https://example.com/top.xml") + "&count=4";
    const condSeed = {}; condSeed[rssUrl] = { etag: '"n74"', lm: null };
    const { dom } = makeDom(JSON.stringify({
      setupDone: "1",
      newsCats: [{ label: "全体", src: "Yahoo!ニュース", url: "https://example.com/top.xml" }],
    }), true, { "echoshow5-fe-v1-cond": JSON.stringify(condSeed) });
    const w = dom.window;
    await sleep(300);
    w.fetch = (url, opts) => {
      const u = String(url);
      if (u.includes("rss2json")) {
        const inm = opts && opts.headers && opts.headers["If-None-Match"];
        if (inm) return Promise.resolve({ ok: false, status: 304, headers: { get: () => null },
          json: () => Promise.reject(new Error("304 has no body")), text: () => Promise.resolve("") });
        return Promise.resolve({ ok: true, status: 200,
          headers: { get: (h) => (h === "ETag" ? '"n74"' : null) },
          json: () => Promise.resolve({ status: "ok", items: [
            { title: "ホーム側ラッチの見出し", link: "https://example.com/9" }] }),
          text: () => Promise.resolve("") });
      }
      return Promise.reject(new Error("offline in smoke test"));
    };
    w.eval("newsCache = {}; lastNews = [];");
    w.loadNews();
    const okHome = await until(() =>
      w.document.getElementById("news-list").textContent.includes("ホーム側ラッチの見出し"), 6000);
    assert(okHome, "home loadNews recovers from a stored-validator 304 when it holds no data (round 74 news latch)");
    dom.window.close();
  }
  {
    /* 失敗がラッチしないこと: 全経路が失敗する状態で開いて失敗表示に
       なり、閉じて、復旧してから開き直すと、新しい取得が走って
       見出しが出る。 */
    const P2 = (n) => String(n).padStart(2, "0");
    const d0 = new Date();
    const pub = d0.getFullYear() + "-" + P2(d0.getMonth() + 1) + "-" + P2(d0.getDate()) + " 10:00:00";
    const { dom } = makeDom(JSON.stringify({
      setupDone: "1",
      newsCats: [{ label: "全体", src: "Yahoo!ニュース", url: "https://example.com/top.xml" }],
    }), true);
    const w = dom.window;
    await sleep(300);
    let calls = 0, up = false;
    w.fetch = (url) => {
      const u = String(url);
      if (u.includes("rss2json") || u.includes("allorigins") || u.includes("codetabs")) {
        calls++;
        if (!up) return Promise.reject(new Error("offline in smoke test"));
        return Promise.resolve({ ok: true, status: 200, headers: { get: () => null },
          json: () => Promise.resolve({ status: "ok", items: [
            { title: "復旧後の見出し", link: "https://example.com/2", pubDate: pub }] }),
          text: () => Promise.resolve("") });
      }
      return Promise.reject(new Error("offline in smoke test"));
    };
    w.show("news");
    const failed = await until(() =>
      w.document.getElementById("news-full-list").textContent.includes("取得できませんでした"), 15000);
    assert(failed, "the news screen shows the failure message while the feed is down (round 74 news latch)");
    const callsAfterFail = calls;
    w.show("dash");
    up = true;
    w.show("news");
    const healed2 = await until(() =>
      w.document.getElementById("news-full-list").textContent.includes("復旧後の見出し"), 6000);
    assert(healed2, "reopening the news screen after a failure fetches again and shows headlines (round 74 news latch)");
    assert(calls > callsAfterFail, "the reopen attempted a new fetch (round 74 news latch)");
    dom.window.close();
  }
  {
    /* 戻ってこない取得がラッチしないこと: 1回目の取得が永久に
       応答しなくても、開き直せば新しい取得が始まり、そちらが
       届けば見出しが出る。 */
    const P2 = (n) => String(n).padStart(2, "0");
    const d0 = new Date();
    const pub = d0.getFullYear() + "-" + P2(d0.getMonth() + 1) + "-" + P2(d0.getDate()) + " 10:00:00";
    const { dom } = makeDom(JSON.stringify({
      setupDone: "1",
      newsCats: [{ label: "全体", src: "Yahoo!ニュース", url: "https://example.com/top.xml" }],
    }), true);
    const w = dom.window;
    await sleep(300);
    let calls = 0, hang = true;
    w.fetch = (url) => {
      const u = String(url);
      if (u.includes("rss2json")) {
        calls++;
        if (hang) return new Promise(() => {});
        return Promise.resolve({ ok: true, status: 200, headers: { get: () => null },
          json: () => Promise.resolve({ status: "ok", items: [
            { title: "再取得の見出し", link: "https://example.com/3", pubDate: pub }] }),
          text: () => Promise.resolve("") });
      }
      return Promise.reject(new Error("offline in smoke test"));
    };
    w.show("news");
    await sleep(300);
    const callsHung = calls;
    assert(callsHung >= 1, "the first open started a fetch that never settles (round 74 news latch)");
    w.show("dash");
    hang = false;
    w.show("news");
    const healed3 = await until(() =>
      w.document.getElementById("news-full-list").textContent.includes("再取得の見出し"), 6000);
    assert(calls > callsHung, "reopening while a fetch hangs starts a NEW fetch (round 74 news latch)");
    assert(healed3, "the new fetch delivers headlines even though the first one never settled (round 74 news latch)");
    dom.window.close();
  }

  /* ===== round 72: カレンダーの「予定あり」は本当にある日だけ ===== */
  {
    const now = new Date();
    const Y = now.getFullYear(), M = now.getMonth() + 1;
    const P2 = (n) => String(n).padStart(2, "0");
    const D = (d, t) => "" + Y + P2(M) + P2(d) + (t || "");
    const ICS = ["BEGIN:VCALENDAR", "VERSION:2.0", "PRODID:-//smoke//EN",
      "BEGIN:VEVENT", "UID:s@x", "DTSTART:" + D(10, "T100000"), "DTEND:" + D(10, "T110000"), "SUMMARY:会議", "END:VEVENT",
      "BEGIN:VEVENT", "UID:a@x", "DTSTART;VALUE=DATE:" + D(15), "DTEND;VALUE=DATE:" + D(16), "SUMMARY:記念日", "END:VEVENT",
      "BEGIN:VEVENT", "UID:w@x", "DTSTART:" + D(1, "T090000"), "DTEND:" + D(1, "T093000"), "RRULE:FREQ=WEEKLY", "SUMMARY:週次定例", "END:VEVENT",
      "BEGIN:VEVENT", "UID:y@x", "DTSTART;VALUE=DATE:" + (Y - 3) + P2(M) + P2(20), "DTEND;VALUE=DATE:" + (Y - 3) + P2(M) + P2(21), "RRULE:FREQ=YEARLY", "SUMMARY:誕生日", "END:VEVENT",
      "BEGIN:VEVENT", "UID:e@x", "DTSTART:" + D(12, "T120000"), "DTEND:" + D(12, "T130000"), "SUMMARY:", "END:VEVENT",
      "BEGIN:VEVENT", "UID:c@x", "DTSTART:" + D(18, "T120000"), "DTEND:" + D(18, "T130000"), "SUMMARY:中止になった予定", "STATUS:CANCELLED", "END:VEVENT",
      "END:VCALENDAR"].join("\r\n");
    const GURL72 = "https://calendar.google.com/calendar/ical/abc/basic.ics";
    const { dom } = makeDom(JSON.stringify({ setupDone: "1", calGoogleUrl: GURL72 }), true);
    const w = dom.window;
    await sleep(300);
    /* ラウンド76: 取得元は Google の iCal URL。同じ ICS をその
       URL の中身として流し、点の付け方は従来どおりかを見る。 */
    w.fetch = (url, opts) => {
      if (String(url) === GURL72) return Promise.resolve({
        ok: true, status: 200, headers: { get: () => null },
        text: () => Promise.resolve(ICS),
      });
      return Promise.reject(new Error("offline in smoke test"));
    };
    w.fetchCalendar();
    const dim = new Date(Y, M, 0).getDate();
    const expected = new Set([10, 15, 20]);
    for (let d = 1; d <= dim; d += 7) expected.add(d); /* weekly from the 1st */
    const settled = await until(() => {
      const dotted = new Set([...w.document.querySelectorAll("#cal-grid .cday")]
        .filter((c) => c.querySelector("i")).map((c) => +c.getAttribute("data-k").slice(8)));
      return dotted.size === expected.size && [...expected].every((d) => dotted.has(d));
    });
    const dotted = new Set([...w.document.querySelectorAll("#cal-grid .cday")]
      .filter((c) => c.querySelector("i")).map((c) => +c.getAttribute("data-k").slice(8)));
    assert(settled, "calendar dots land exactly on the real event days (got " +
      [...dotted].sort((a, b) => a - b).join(",") + ") (round 72 calendar)");
    assert(!dotted.has(12), "a day with only an untitled event gets no dot (round 72 calendar)");
    assert(!dotted.has(18), "a day with only a cancelled event gets no dot (round 72 calendar)");
    /* ラウンド72 項目8: カレンダーは上へ拡大（top 80px → 14px）。
       天気カードの位置・幅は変えない（左への被りを作らない）。 */
    const calStyle = w.getComputedStyle(w.document.getElementById("calpanel"));
    assert(calStyle.top === "14px",
      "the calendar panel is extended upward (top:14px, got '" + calStyle.top + "') (round 72 item 8)");
    const wxStyle = w.getComputedStyle(w.document.querySelector("#scr-dash .wxnow"));
    assert(wxStyle.left === "307px" && wxStyle.width === "246px",
      "the weather card did not move or grow (round 72 item 8)");
    dom.window.close();
  }

  /* ===== round 72: ニュース画面（タグ絞り込み・表示日数の共有） ===== */
  {
    const DAY = 86400000;
    const P2 = (n) => String(n).padStart(2, "0");
    const ago = (n, hh) => {
      const d = new Date(Date.now() - n * DAY);
      return d.getFullYear() + "-" + P2(d.getMonth() + 1) + "-" + P2(d.getDate()) + " " + P2(hh) + ":00:00";
    };
    const LONG = "サッカー日本代表、最終予選で劇的な逆転勝利　延長後半に決勝点が生まれる展開となりました";
    const NEWS = {
      top: [
        { title: "今日のトップ見出し", link: "https://example.com/t0", pubDate: ago(0, 9) },
        { title: "3日前のトップ見出し", link: "https://example.com/t3", pubDate: ago(3, 12) },
        { title: "5日前のトップ見出し", link: "https://example.com/t5", pubDate: ago(5, 12) },
      ],
      sports: [
        { title: LONG, link: "https://example.com/s1", pubDate: ago(1, 22) },
        { title: "昨日のスポーツ見出し", link: "https://example.com/s2", pubDate: ago(2, 18) },
      ],
    };
    const { dom } = makeDom(JSON.stringify({
      setupDone: "1",
      newsCats: [
        { label: "全体", src: "Yahoo!ニュース", url: "https://example.com/top.xml" },
        { label: "スポーツ", src: "Yahoo!ニュース", url: "https://example.com/sports.xml" },
      ],
    }), true);
    const w = dom.window;
    await sleep(300);
    w.fetch = (url) => {
      const u = String(url);
      if (u.includes("rss2json")) {
        const items = u.includes("sports") ? NEWS.sports : NEWS.top;
        return Promise.resolve({ ok: true, status: 200,
          headers: { get: () => null },
          json: () => Promise.resolve({ status: "ok", items }),
          text: () => Promise.resolve("") });
      }
      return Promise.reject(new Error("offline in smoke test"));
    };
    assert(w.document.querySelector('#pager button[data-go="news"]') !== null,
      "the pager has a news entry (round 72 news screen)");
    w.show("news");
    assert(w.document.getElementById("scr-news").classList.contains("on"),
      "show('news') turns the news screen on (round 72 news screen)");
    const listCount = () => w.document.querySelectorAll("#news-full-list .nitem .ttl").length;
    const titles = () => [...w.document.querySelectorAll("#news-full-list .nitem .ttl")].map((e) => e.textContent);
    const loaded = await until(() => listCount() === 3);
    assert(loaded, "the all-tags list shows the last 3 days by default (got " + listCount() + ": " + titles().join(" / ") + ") (round 72 news screen)");
    assert(titles().includes(LONG), "the long headline is complete on the news screen (round 72 news screen)");
    const chips = [...w.document.querySelectorAll("#news-tags button")];
    assert(chips.length === 3 && chips[0].textContent === "すべて" && chips[0].classList.contains("sel"),
      "the tag row starts on すべて (round 72 news screen)");
    chips[2].click();
    assert(listCount() === 2 && titles().every((t) => NEWS.sports.some((s) => s.title === t)),
      "tapping the スポーツ chip filters to that tag only (got " + titles().join(" / ") + ") (round 72 news screen)");
    [...w.document.querySelectorAll("#news-tags button")][0].click();
    assert(listCount() === 3, "tapping すべて restores the merged list (round 72 news screen)");
    /* 表示日数: 画面側のステッパー → store と一覧へ反映 */
    w.document.getElementById("nd-plus").click();
    w.document.getElementById("nd-plus").click();
    let st = JSON.parse(w.localStorage.getItem("echoshow5-fe-v1") || "{}");
    assert(st.newsDays === "5", "the news screen stepper writes store.newsDays=5 (got " + st.newsDays + ") (round 72 news screen)");
    assert(w.document.getElementById("nd-val").textContent === "5日", "the news screen shows 5日 (round 72 news screen)");
    assert(listCount() === 4 && titles().includes("3日前のトップ見出し"),
      "5 days reaches the 3-day-old headline but not the 5-day-old one (got " + titles().join(" / ") + ") (round 72 news screen)");
    /* 設定側のステッパー → 同じ store を読み書きし、画面側へも反映 */
    w.document.getElementById("pager-settings").click();
    const panelOpen = await until(() => w.document.getElementById("panel").classList.contains("on"));
    assert(panelOpen, "the settings panel opens over the news screen (round 72 news screen)");
    assert(w.document.getElementById("in-newsdays-val").textContent === "5日",
      "the panel stepper shows the same 5日 (round 72 news screen)");
    w.document.getElementById("in-newsdays-minus").click();
    st = JSON.parse(w.localStorage.getItem("echoshow5-fe-v1") || "{}");
    assert(st.newsDays === "4", "the panel stepper writes the same store.newsDays (got " + st.newsDays + ") (round 72 news screen)");
    assert(w.document.getElementById("nd-val").textContent === "4日",
      "the news screen reflects the panel's change (round 72 news screen)");
    dom.window.close();
  }

  /* ===== round 72: 初回設定ブートストラップ (first-run.html) ===== */
  {
    const bootPath = path.join(pageDir, "first-run.html");
    assert(fs.existsSync(bootPath), "first-run.html is generated next to the page (round 72 item 3)");
    const bootHtml = fs.readFileSync(bootPath, "utf8");
    assert(bootHtml.includes('id="panel"'), "the bootstrap carries the settings panel (round 72 item 3)");
    assert(!bootHtml.includes('id="gear"') && !bootHtml.includes('id="pager"'),
      "the bootstrap has no settings icon or pager (round 72 items 3+7)");
    assert(bootHtml.includes('id="wizard"') && bootHtml.includes('id="prefpop"'),
      "the bootstrap carries the wizard and the prefecture popups (round 72 item 3)");
    for (const scr of ["scr-dash", "scr-music", "scr-radio", "scr-alarm", "scr-news"]) {
      assert(!bootHtml.includes('id="' + scr + '"'),
        "the bootstrap has no " + scr + " markup (round 72 item 3)");
    }
    assert(bootHtml.length < html.length / 2,
      "the bootstrap page is less than half the full page (" + bootHtml.length + " vs " + html.length + ") (round 72 item 3)");
    assert(!bootHtml.includes("wp-"),
      "the bootstrap references no wallpaper asset at all (round 73 first-run)");
    const bootDom = new JSDOM(bootHtml, {
      url: "https://localhost/",
      runScripts: "dangerously",
      resources: { interceptors: [partInterceptor] },
      pretendToBeVisual: true,
      beforeParse(window) {
        window.localStorage.setItem("echoshow5-fe-v1", "{}");
        window.__smokeConfiguredCount = 0;
        window.MuseBridge = {
          setupPhase: () => 1,
          onDashboardConfigured: () => { window.__smokeConfiguredCount++; },
        };
        window.fetch = () => Promise.reject(new Error("offline in smoke test"));
        window.EventSource = class { constructor() {} close() {} };
      },
    });
    const w = bootDom.window;
    await sleep(300);
    assert(typeof w.__openDashboardFirstRun === "function", "the bootstrap exposes the first-run entry (round 72 item 3)");
    assert(typeof w.show === "undefined", "the bootstrap has no full-page screen switching (round 72 item 3)");
    assert(typeof w.buildRadioInputs === "function", "the bootstrap shares the real radio-input builder (round 72 item 3)");
    let ret = "";
    for (let i = 0; i < 50 && ret !== "done"; i++) { ret = w.__openDashboardFirstRun(); if (ret !== "done") await sleep(100); }
    assert(ret === "done", "the bootstrap opens the first-run panel (round 72 item 3)");
    assert(w.document.getElementById("panel").classList.contains("on"),
      "the bootstrap panel is open (round 72 item 3)");
    assert(w.document.getElementById("panel").getAttribute("data-wpbg") === null &&
      w.document.getElementById("panel").style.backgroundImage === "",
      "the bootstrap panel opens with no wallpaper (round 73 first-run)");
    assert(w.document.getElementById("setupcover").style.display === "none",
      "the bootstrap cover lifts when the panel opens (round 72 item 3)");
    w.document.getElementById("btn-save").click();
    const reported = await until(() => w.__smokeConfiguredCount >= 1);
    assert(reported, "saving on the bootstrap reports setup completion (round 72 items 1+3)");
    const bst = JSON.parse(w.localStorage.getItem("echoshow5-fe-v1") || "{}");
    assert(bst.setupDone === "1", "the bootstrap save sets the page-side marker (round 72 items 1+3)");
    bootDom.window.close();
  }

  /* ===== round 74: 目覚まし画面の透過はニュース画面と同じ ===== */
  {
    const { dom } = makeDom(JSON.stringify({ setupDone: "1" }), true);
    const w = dom.window;
    await sleep(300);
    const newsShade = w.getComputedStyle(w.document.querySelector("#scr-news .shade")).backgroundImage;
    const alarmShade = w.getComputedStyle(w.document.querySelector("#scr-alarm .shade")).backgroundImage;
    assert(newsShade.includes("rgba(7, 13, 30, 0.55)") && alarmShade === newsShade,
      "the alarm shade matches the news shade (.55 -> .30 -> .18) (round 74 item D, got '" + alarmShade + "')");
    w.show("alarm");
    const rowReady = await until(() => w.document.querySelector("#scr-alarm .aday-line") !== null);
    assert(rowReady, "the alarm rows render for the transparency check (round 74 item D)");
    const newsItemBg = w.getComputedStyle(w.document.querySelector("#scr-news .nlist .nitem")).backgroundColor;
    const alarmRowBg = w.getComputedStyle(w.document.querySelector("#scr-alarm .aday-line")).backgroundColor;
    assert(newsItemBg === "rgba(0, 0, 0, 0)" && alarmRowBg === newsItemBg,
      "the alarm rows carry no background, like the news list items (round 74 item D, got '" + alarmRowBg + "')");
    dom.window.close();
  }

  /* ===== round 75: 時刻ホイールは transform で連続に動き、惰性と吸着で止まる ===== */
  {
    const { dom } = makeDom(JSON.stringify({ setupDone: "1" }), true);
    const w = dom.window;
    await sleep(300);
    w.show("alarm");
    const rowsReady = await until(() => w.document.querySelector("#alarm-rows .aday-line") !== null);
    assert(rowsReady, "the alarm rows render for the wheel smoothness check (round 75)");
    w.document.querySelector("#alarm-rows .aday-line").click();
    w.document.querySelector("#alarmdaypop .arow .atime").click();
    const pop = w.document.getElementById("alarmpop");
    assert(pop.style.display === "flex", "the editor opens for the wheel smoothness check (round 75)");
    const list = pop.querySelector("#awheel-minute .awheel-list");
    const nodesBefore = [...list.children];
    assert(nodesBefore.length === 7,
      "the minute wheel renders a fixed pool of 7 item nodes (round 75, got " + nodesBefore.length + ")");
    /* 半項目のドラッグ: 位置が項目単位に段々にならず中間にあり、
       項目ノードは作り直されず同じものが transform で動く。 */
    w.alarmWheelDragBy("minute", -28);
    const midPos = w.alarmWheelPos.minute;
    assert(Math.abs(midPos - 0.5) < 0.001,
      "a half-item drag leaves the wheel at a continuous half position (round 75, got " + midPos + ")");
    const nodesMid = [...list.children];
    assert(nodesMid.length === nodesBefore.length && nodesMid.every((n, i) => n === nodesBefore[i]),
      "dragging reuses the same item nodes — no DOM rebuild per move (round 75)");
    const ys = nodesMid.map((n) => parseFloat((n.style.transform.match(/translateY\((-?[\d.]+)px\)/) || [])[1]));
    assert(ys.every((y) => isFinite(y)) && ys.some((y) => Math.abs(y % 56) > 0.01),
      "mid-drag item positions are fractional pixels, not whole-item steps (round 75, got " + ys.join(",") + ")");
    /* 項目の途中でのリリース: 即座には確定せず、アニメーションで
       吸着してから中央の値が下書きに入る。 */
    w.alarmWheelRelease("minute");
    assert(w.alarmWheelPos.minute !== Math.round(w.alarmWheelPos.minute),
      "release starts an animated snap instead of jumping instantly (round 75)");
    const settled = await until(() =>
      w.alarmWheelAnim.minute === 0 && w.alarmWheelPos.minute === Math.round(w.alarmWheelPos.minute), 3000);
    assert(settled && w.alarmDraft.minute === 1,
      "the wheel snaps smoothly and settles centred on the nearest value in the draft (round 75, got pos=" +
        w.alarmWheelPos.minute + " draft=" + w.alarmDraft.minute + ")");
    /* 速いフリック: 離した位置を惰性で越えてから減速して止まる。 */
    w.alarmWheelDragBy("minute", -20);
    await sleep(30);
    w.alarmWheelDragBy("minute", -20);
    await sleep(30);
    w.alarmWheelDragBy("minute", -20);
    const flickPos = w.alarmWheelPos.minute;
    w.alarmWheelRelease("minute");
    const flickSettled = await until(() =>
      w.alarmWheelAnim.minute === 0 && w.alarmWheelPos.minute === Math.round(w.alarmWheelPos.minute), 4000);
    assert(flickSettled && w.alarmWheelPos.minute > flickPos + 0.5,
      "a flick glides past the release point on momentum before settling (round 75, from " +
        flickPos.toFixed(2) + " to " + w.alarmWheelPos.minute + ")");
    assert(w.alarmDraft.minute === w.alarmWheelValue("minute"),
      "after the glide the draft matches the centred value (round 75)");
    w.document.getElementById("alarmpop-close").click();
    assert(w.alarmWheelAnim.minute === 0 && w.alarmWheelAnim.hour === 0,
      "closing the editor stops the wheel animations (round 75)");
    dom.window.close();
  }

  /* ===== round 76: 設定は Google の iCal URL だけが戻り、CalDAV と Yahoo は消えた ===== */
  {
    const { dom } = makeDom(JSON.stringify({
      setupDone: "1", calGoogleUrl: "https://example.com/old.ics", calYahooUrl: "https://example.com/old2.ics",
    }), true);
    const w = dom.window;
    await sleep(300);
    w.document.getElementById("pager-settings").click();
    const opened = await until(() =>
      w.document.getElementById("panel").classList.contains("on"));
    assert(opened, "the settings panel opens for the calendar fields check (round 76 settings)");
    assert(w.document.getElementById("in-calyahoo") === null,
      "the Yahoo iCal URL field stays deleted (round 76 settings)");
    assert(w.document.getElementById("in-caldav-server") === null &&
      w.document.getElementById("in-caldav-user") === null &&
      w.document.getElementById("in-caldav-pass") === null &&
      w.document.getElementById("btn-caldav-save") === null,
      "the CalDAV fields and their save button are gone (round 76 caldav removal)");
    const gcalEl = w.document.getElementById("in-calgoogle");
    assert(gcalEl !== null, "the Google iCal URL field is back (round 76 google restore)");
    assert(gcalEl.value === "https://example.com/old.ics",
      "the Google field is filled from the stored config (round 76 google restore, got '" + gcalEl.value + "')");
    gcalEl.value = "https://calendar.google.com/calendar/ical/abc/basic.ics";
    await new Promise((res) => w.loadParts(["radio", "music"], res));
    w.saveSettingsFromPanel();
    const stored = JSON.parse(w.localStorage.getItem("echoshow5-fe-v1") || "{}");
    assert(stored.calGoogleUrl === "https://calendar.google.com/calendar/ical/abc/basic.ics",
      "the bottom save stores the Google iCal URL (round 76 google restore)");
    assert(!("calYahooUrl" in stored),
      "saving drops the Yahoo iCal key for good (round 76 settings)");
    w.document.getElementById("pager-settings").click();
    await until(() => w.document.getElementById("panel").classList.contains("on"));
    assert(w.document.getElementById("in-calgoogle").value === "https://calendar.google.com/calendar/ical/abc/basic.ics",
      "the Google URL round-trips through save and reopen (round 76 google restore)");
    dom.window.close();
  }

  /* ===== round 76: Google の iCal URL から予定と点が入る ===== */
  {
    const now = new Date();
    const Y = now.getFullYear(), M = now.getMonth() + 1, TD = now.getDate();
    const P2 = (n) => String(n).padStart(2, "0");
    const D = (d, t) => "" + Y + P2(M) + P2(d) + (t || "");
    const ICS = ["BEGIN:VCALENDAR", "VERSION:2.0", "PRODID:-//smoke//EN",
      "BEGIN:VEVENT", "UID:g1@x", "DTSTART:" + D(TD, "T150000"), "DTEND:" + D(TD, "T160000"),
      "SUMMARY:Googleの予定", "END:VEVENT",
      "BEGIN:VEVENT", "UID:g2@x", "DTSTART:" + D(20), "DTEND:" + D(21),
      "SUMMARY:20日の予定", "END:VEVENT", "END:VCALENDAR"].join("\r\n");
    const GURL = "https://calendar.google.com/calendar/ical/abc/basic.ics";
    const { dom } = makeDom(JSON.stringify({ setupDone: "1", calGoogleUrl: GURL }), true);
    const w = dom.window;
    await sleep(300);
    w.fetch = (url, opts) => {
      if (String(url) === GURL) return Promise.resolve({
        ok: true, status: 200,
        headers: { get: (h) => (h === "ETag" ? "\"g-etag-1\"" : null) },
        text: () => Promise.resolve(ICS),
      });
      return Promise.reject(new Error("offline in smoke test"));
    };
    w.fetchCalendar();
    const got = await until(() => w.calEvents && w.calEvents.list.some((e) => e.title === "Googleの予定"));
    assert(got, "the Google iCal feed feeds today's list through the ICS pipeline (round 76 google)");
    assert(w.document.getElementById("today").textContent.includes("Googleの予定"),
      "today's block shows the Google event (round 76 google)");
    w.renderCal();
    const key20 = Y + "-" + P2(M) + "-20";
    const cell20 = w.document.querySelector('#cal-grid [data-k="' + key20 + '"]');
    assert(cell20 && cell20.classList.contains("has"), "day 20 is dotted from the Google feed (round 76 google)");
    assert(w.localStorage.getItem("echoshow5-fe-v1-cal-etag-" + GURL) === "\"g-etag-1\"",
      "the feed's ETag is stored for the next conditional fetch (round 76 google)");
    dom.window.close();
  }

  /* ===== round 76: Google フィードの 304 は、予定を持っていないとラッチしない ===== */
  {
    const now = new Date();
    const Y = now.getFullYear(), M = now.getMonth() + 1, TD = now.getDate();
    const P2 = (n) => String(n).padStart(2, "0");
    const D = (d, t) => "" + Y + P2(M) + P2(d) + (t || "");
    const ICS = ["BEGIN:VCALENDAR", "VERSION:2.0", "PRODID:-//smoke//EN",
      "BEGIN:VEVENT", "UID:g304@x", "DTSTART:" + D(TD, "T090000"), "DTEND:" + D(TD, "T100000"),
      "SUMMARY:304のあとの予定", "END:VEVENT", "END:VCALENDAR"].join("\r\n");
    const GURL = "https://calendar.google.com/calendar/ical/abc/basic.ics";
    const EKEY = "echoshow5-fe-v1-cal-etag-" + GURL;
    const { dom } = makeDom(JSON.stringify({ setupDone: "1", calGoogleUrl: GURL }), true,
      { [EKEY]: "\"stale-etag\"" });
    const w = dom.window;
    await sleep(300);
    const seenValidators = [];
    w.fetch = (url, opts) => {
      const u = String(url);
      if (u === GURL) {
        const inm = (opts && opts.headers && opts.headers["If-None-Match"]) || "";
        seenValidators.push(inm);
        if (inm) return Promise.resolve({ ok: false, status: 304, headers: { get: () => null }, text: () => Promise.resolve("") });
        return Promise.resolve({ ok: true, status: 200,
          headers: { get: (h) => (h === "ETag" ? "\"fresh-etag\"" : null) },
          text: () => Promise.resolve(ICS) });
      }
      return Promise.reject(new Error("offline in smoke test"));
    };
    w.fetchCalendar();
    const got = await until(() => w.calEvents && w.calEvents.list.some((e) => e.title === "304のあとの予定"));
    assert(got, "a 304 with no held events discards the stale validator and refetches (round 76 google 304)");
    assert(seenValidators[0] === "\"stale-etag\"" && seenValidators.includes(""),
      "the first attempt sent the stored validator, the refetch sent none (round 76 google 304, got " +
        JSON.stringify(seenValidators) + ")");
    assert(w.localStorage.getItem(EKEY) === "\"fresh-etag\"",
      "the stale validator is replaced by the fresh ETag (round 76 google 304)");
    let calls304 = 0;
    w.fetch = (url, opts) => {
      if (String(url) === GURL) { calls304++; return Promise.resolve({ ok: false, status: 304, headers: { get: () => null }, text: () => Promise.resolve("") }); }
      return Promise.reject(new Error("offline in smoke test"));
    };
    w.fetchCalendar();
    await sleep(400);
    assert(calls304 === 1 && w.calEvents && w.calEvents.list.some((e) => e.title === "304のあとの予定"),
      "a 304 while events are held counts as unchanged and keeps them (round 76 google 304)");
    dom.window.close();
  }

  /* ===== round 76: 設定の入力欄は透明（項目A）・表示日数の大きさ（項目B） ===== */
  {
    const { dom } = makeDom(JSON.stringify({ setupDone: "1" }), true);
    const w = dom.window;
    await sleep(300);
    w.document.getElementById("pager-settings").click();
    await until(() => w.document.getElementById("panel").classList.contains("on"));
    const inputBg = w.getComputedStyle(w.document.getElementById("in-todayurl")).backgroundColor;
    assert(inputBg === "rgba(0, 0, 0, 0)" || inputBg === "transparent",
      "the settings input fields are transparent like the alarm rows (round 76 inputs, got " + inputBg + ")");
    const valCs = w.getComputedStyle(w.document.getElementById("in-newsdays-val"));
    const btnCs = w.getComputedStyle(w.document.getElementById("in-newsdays-minus"));
    assert(parseFloat(valCs.fontSize) >= parseFloat(btnCs.fontSize),
      "the day-count text is at least the stepper buttons' text size (round 76 stepper, val=" +
        valCs.fontSize + " btn=" + btnCs.fontSize + ")");
    assert(btnCs.width === "42px" && btnCs.height === "42px",
      "the settings stepper buttons are 42px circles (round 76 stepper, got " +
        btnCs.width + "x" + btnCs.height + ")");
    dom.window.close();
  }

  /* ===== round 76/88: アラームの音は2項目から選び、ファイルは一覧ポップアップから。スヌーズ間隔は5分単位 ===== */
  {
    const { dom } = makeDom(JSON.stringify({ setupDone: "1" }), true);
    const w = dom.window;
    await sleep(300);
    w.show("alarm");
    const rowsReady = await until(() =>
      w.document.querySelectorAll("#alarm-sound-list .sndrow").length === 2);
    assert(rowsReady, "the alarm page shows exactly two sound choices (round 88 alarm sound)");
    const rows = w.document.querySelectorAll("#alarm-sound-list .sndrow");
    assert(rows[0].textContent.includes("いつものアラーム音") && rows[0].classList.contains("sel"),
      "the ringtone is the default selection (round 76 alarm sound)");
    assert(rows[1].textContent.includes("追加したファイル") &&
      rows[1].querySelector(".snd-name").textContent === "未選択",
      "the file item shows 未選択 before any file is picked (round 88 alarm sound)");
    rows[1].click();
    const sndpop = w.document.getElementById("alarmsndpop");
    assert(sndpop.style.display === "flex", "tapping the file item opens the file list popup (round 88 alarm sound)");
    const srows = sndpop.querySelectorAll(".asnd-row");
    assert(srows.length === 2 && srows[0].textContent.includes("A Song.mp3") && srows[1].textContent.includes("B Song.mp3"),
      "the popup lists the music files by their display names (round 88 alarm sound)");
    srows[0].click();
    assert(JSON.stringify(w.__smokeAlarmSoundOps) === JSON.stringify([["file", "1700000000000_A Song.mp3"]]),
      "picking a file in the popup writes the selection to the native side (round 88 alarm sound, got " +
        JSON.stringify(w.__smokeAlarmSoundOps) + ")");
    assert(sndpop.style.display === "none", "picking a file closes the popup (round 88 alarm sound)");
    const rows2 = w.document.querySelectorAll("#alarm-sound-list .sndrow");
    assert(rows2[1].classList.contains("sel") && rows2[1].querySelector(".snd-name").textContent === "A Song.mp3",
      "the file item shows the picked file's name as selected (round 88 alarm sound)");
    assert(rows2[0].classList.contains("sel") === false,
      "the ringtone item is no longer selected once a file is picked (round 88 alarm sound)");
    rows2[1].click();
    assert(sndpop.style.display === "flex" && sndpop.querySelectorAll(".asnd-row")[0].classList.contains("sel"),
      "reopening the popup marks the currently selected file (round 88 alarm sound)");
    w.document.getElementById("alarmsndpop-close").click();
    assert(sndpop.style.display === "none", "the popup's close button hides it without changing the selection (round 88 alarm sound)");
    assert(JSON.stringify(w.__smokeAlarmSoundOps) === JSON.stringify([["file", "1700000000000_A Song.mp3"]]),
      "closing the popup writes nothing (round 88 alarm sound)");
    rows2[0].click();
    assert(JSON.stringify(w.__smokeAlarmSoundOps[w.__smokeAlarmSoundOps.length - 1]) === JSON.stringify(["ring", ""]),
      "tapping the ringtone item selects it at once (round 88 alarm sound, got " +
        JSON.stringify(w.__smokeAlarmSoundOps) + ")");
    const rows3 = w.document.querySelectorAll("#alarm-sound-list .sndrow");
    assert(rows3[0].classList.contains("sel") && rows3[1].querySelector(".snd-name").textContent === "未選択",
      "back on the ringtone, the file item shows 未選択 again (round 88 alarm sound)");
    assert(w.document.getElementById("snz-val").textContent === "10分",
      "the snooze interval starts at the 10-minute default (round 76 snooze)");
    w.document.getElementById("snz-plus").click();
    assert(w.__smokeSnoozeOps[w.__smokeSnoozeOps.length - 1] === 15 &&
      w.document.getElementById("snz-val").textContent === "15分",
      "the plus button steps the interval by 5 minutes (round 76 snooze)");
    w.document.getElementById("snz-minus").click();
    w.document.getElementById("snz-minus").click();
    w.document.getElementById("snz-minus").click();
    assert(w.document.getElementById("snz-val").textContent === "5分",
      "the interval never goes below 5 minutes (round 76 snooze)");
    w.__alarmRing(true, "7:00");
    assert(w.document.getElementById("alarmring").style.display === "flex",
      "the ringing overlay shows (round 76 snooze)");
    w.document.getElementById("alarmring-snooze").click();
    assert(w.__smokeSnoozeCount === 1, "the overlay's snooze button books a snooze natively (round 76 snooze)");
    assert(w.document.getElementById("alarmring").style.display === "none",
      "snoozing hides the ringing overlay (round 76 snooze)");
    dom.window.close();
  }

  /* ===== round 76: 端末内カレンダー（項目E） ===== */
  {
    const { dom } = makeDom(JSON.stringify({ setupDone: "1" }), true);
    const w = dom.window;
    await sleep(300);
    const occ = (date, rep, y, m, d) => w.calLocalOccursOn({ date, repeat: rep }, new Date(y, m, d));
    assert(occ("2026-01-05", "none", 2026, 0, 5) && !occ("2026-01-05", "none", 2026, 0, 6),
      "a one-off event occurs only on its day (round 76 local cal)");
    assert(occ("2026-01-05", "daily", 2026, 0, 5) && occ("2026-01-05", "daily", 2026, 5, 30) && !occ("2026-01-05", "daily", 2026, 0, 4),
      "daily repeats from the start day on (round 76 local cal)");
    assert(occ("2026-01-05", "weekly", 2026, 0, 12) && !occ("2026-01-05", "weekly", 2026, 0, 13),
      "weekly repeats on the same weekday (round 76 local cal)");
    assert(occ("2026-01-31", "monthly", 2026, 0, 31) && occ("2026-01-31", "monthly", 2026, 2, 31) &&
      occ("2026-01-31", "monthly", 2026, 1, 28) && !occ("2026-01-31", "monthly", 2026, 1, 27),
      "monthly repeats on the 31st, clamped to Feb 28 in February (round 76 local cal)");
    assert(occ("2024-02-29", "yearly", 2024, 1, 29) && occ("2024-02-29", "yearly", 2025, 1, 28) &&
      !occ("2024-02-29", "yearly", 2025, 1, 27) && !occ("2024-02-29", "yearly", 2025, 2, 1),
      "yearly Feb 29 clamps to Feb 28 in non-leap years (round 76 local cal)");
    w.document.getElementById("pager-settings").click();
    await until(() => w.document.getElementById("panel").classList.contains("on"));
    w.document.getElementById("btn-caledit").click();
    assert(w.document.getElementById("caledit").style.display === "flex",
      "the settings カレンダー entry opens the calendar editor (round 76 local cal)");
    assert(w.document.querySelectorAll("#ce-grid .cday").length >= 28,
      "the editor shows a month grid (round 76 local cal)");
    const todayKey = w.dkeyOf(new Date());
    w.document.querySelector('#ce-grid [data-k="' + todayKey + '"]').click();
    assert(w.document.getElementById("ce-day-view").style.display === "",
      "tapping a day opens the day view (round 76 local cal)");
    w.document.getElementById("ce-add").click();
    assert(w.document.getElementById("ce-form").style.display === "",
      "the add button opens the event form (round 76 local cal)");
    w.document.getElementById("ce-title-in").value = "歯医者";
    w.ceWheels.sh.step(6); w.ceWheels.sm.step(30); w.ceWheels.eh.step(6);
    assert(w.ceDraft.sh === 15 && w.ceDraft.sm === 30 && w.ceDraft.eh === 16,
      "the wheels set the draft times (round 76 local cal, got " + JSON.stringify(w.ceDraft) + ")");
    w.document.querySelector('#ce-rep [data-rep="weekly"]').click();
    w.document.getElementById("ce-save").click();
    const stored1 = JSON.parse(w.localStorage.getItem("echoshow5-fe-v1") || "{}");
    assert((stored1.calLocal || []).length === 1 && stored1.calLocal[0].title === "歯医者" &&
      stored1.calLocal[0].sh === 15 && stored1.calLocal[0].sm === 30 && stored1.calLocal[0].repeat === "weekly",
      "saving stores the local event with the wheel-set times (round 76 local cal)");
    assert(w.document.getElementById("ce-day-view").style.display === "" &&
      w.document.getElementById("ce-day-list").textContent.includes("歯医者"),
      "the saved event is listed in the day view (round 76 local cal)");
    w.document.getElementById("ce-add").click();
    w.document.getElementById("ce-title-in").value = "逆転";
    w.ceWheels.eh.step(-2);
    w.document.getElementById("ce-save").click();
    const stored2 = JSON.parse(w.localStorage.getItem("echoshow5-fe-v1") || "{}");
    assert((stored2.calLocal || []).length === 1 &&
      w.document.getElementById("ce-form").style.display === "",
      "an end before the start is rejected and not saved (round 76 local cal)");
    w.document.getElementById("ce-form-back").click();
    w.document.getElementById("ce-add").click();
    w.document.getElementById("ce-title-in").value = "会議";
    w.document.getElementById("ce-save-tpl").click();
    const stored3 = JSON.parse(w.localStorage.getItem("echoshow5-fe-v1") || "{}");
    assert((stored3.calLocal || []).length === 2 && (stored3.calTemplates || []).length === 1 &&
      stored3.calTemplates[0].title === "会議",
      "保存した予定に追加 registers a template as well (round 76 local cal)");
    const other = new Date(); other.setDate(other.getDate() + 3);
    const otherKey = w.dkeyOf(other);
    w.ceShowDay(otherKey);
    const tplBtn = w.document.querySelector("#ce-tpl-list .ce-ev");
    assert(tplBtn && tplBtn.textContent.includes("会議"),
      "the saved-events list shows the template on another day (round 76 local cal)");
    tplBtn.click();
    const stored4 = JSON.parse(w.localStorage.getItem("echoshow5-fe-v1") || "{}");
    const copied = (stored4.calLocal || []).filter((e) => e.date === otherKey);
    assert(copied.length === 1 && copied[0].title === "会議" && copied[0].sh === 9 && copied[0].eh === 10,
      "one tap copies the template onto the day with its times (round 76 local cal)");
    w.document.querySelector("#ce-tpl-list .ce-tpl-del").click();
    const stored5 = JSON.parse(w.localStorage.getItem("echoshow5-fe-v1") || "{}");
    assert((stored5.calTemplates || []).length === 0 && (stored5.calLocal || []).length === 3,
      "deleting a template keeps the placed events (round 76 local cal)");
    dom.window.close();
  }

  /* ===== round 76: 端末内の予定がホームに出て、フィードと共存する ===== */
  {
    const now = new Date();
    const Y = now.getFullYear(), M = now.getMonth() + 1, TD = now.getDate();
    const P2 = (n) => String(n).padStart(2, "0");
    const D = (d, t) => "" + Y + P2(M) + P2(d) + (t || "");
    const ICS = ["BEGIN:VCALENDAR", "VERSION:2.0", "PRODID:-//smoke//EN",
      "BEGIN:VEVENT", "UID:mix@x", "DTSTART:" + D(TD, "T080000"), "DTEND:" + D(TD, "T090000"),
      "SUMMARY:フィードの予定", "END:VEVENT", "END:VCALENDAR"].join("\r\n");
    const GURL = "https://calendar.google.com/calendar/ical/abc/basic.ics";
    const todayKey = Y + "-" + P2(M) + "-" + P2(TD);
    const { dom } = makeDom(JSON.stringify({
      setupDone: "1", calGoogleUrl: GURL,
      calLocal: [{ id: "lx1", title: "端末の予定", date: todayKey, sh: 18, sm: 0, eh: 19, em: 0, repeat: "none" }],
    }), true);
    const w = dom.window;
    await sleep(300);
    w.fetch = (url, opts) => {
      if (String(url) === GURL) return Promise.resolve({
        ok: true, status: 200, headers: { get: () => null }, text: () => Promise.resolve(ICS) });
      return Promise.reject(new Error("offline in smoke test"));
    };
    w.fetchCalendar();
    const both = await until(() => {
      const t = w.document.getElementById("today").textContent;
      return t.includes("フィードの予定") && t.includes("端末の予定");
    });
    assert(both, "today's lines show the feed event and the local event together (round 76 local cal)");
    w.renderCal();
    const cell = w.document.querySelector('#cal-grid [data-k="' + todayKey + '"]');
    assert(cell && cell.classList.contains("has"), "today is dotted with local + feed events (round 76 local cal)");
    w.showDayPop(todayKey);
    const popText = w.document.getElementById("dp-list").textContent;
    assert(popText.includes("端末の予定") && popText.includes("この端末"),
      "the day pop lists the local event with its source label (round 76 local cal)");
    dom.window.close();
  }

  /* ===== round 79: 「予定あり」は見出し行の右端、セルは点だけ =====
     ラウンド77/78 でセル内に入れた文字の印は廃止。セルは日付＋
     曜日の1行＋予定のある日の小さい緑の点だけに戻し、「予定あり」
     はカレンダーの見出し行（年月と同じ行）の右端に、その月に
     予定があれば出す。
     ===== round 80: 曜日はセルから消し、見出しの年月の横へ =====
     セルは日付の数字だけ（曜日文字なし）。今日の曜日は見出しの
     年月の直後に全角括弧で付く（例: 2026年12月（月））。 */
  {
    const now = new Date();
    const P2 = (n) => String(n).padStart(2, "0");
    const Y = now.getFullYear(), M = now.getMonth();
    const keyOf = (d) => Y + "-" + P2(M + 1) + "-" + P2(d);
    const todayKey = keyOf(now.getDate());
    const d20 = keyOf(20);
    const { dom } = makeDom(JSON.stringify({
      setupDone: "1",
      calLocal: [
        { id: "lx1", title: "端末の予定", date: todayKey, sh: 18, sm: 0, eh: 19, em: 0, repeat: "none" },
        { id: "lx2", title: "20日の予定", date: d20, sh: 13, sm: 0, eh: 14, em: 0, repeat: "none" },
      ],
    }), true);
    const w = dom.window;
    await sleep(300);
    /* 時計の日付の横には何も出ない（置き場所はカレンダーの中だけ） */
    assert(w.document.getElementById("dash-date-ev") === null,
      "nothing is added next to the clock date (round 77 item 1)");
    w.renderCal();
    const cellToday = w.document.querySelector('#cal-grid [data-k="' + todayKey + '"]');
    const cell20 = w.document.querySelector('#cal-grid [data-k="' + d20 + '"]');
    const wdToday = "日月火水木金土"[now.getDay()];
    /* セルの中には「予定あり」の文字は無い。点だけがある */
    assert(cellToday && !cellToday.textContent.includes("予定あり") && cellToday.querySelector("i") !== null,
      "today's cell has the small dot and no 予定あり text label (round 79)");
    assert(cell20 && !cell20.textContent.includes("予定あり") && cell20.querySelector("i") !== null,
      "the 20th's cell has the small dot and no 予定あり text label (round 79)");
    assert(cellToday.querySelector(".dwd") === null &&
      cellToday.textContent.trim() === String(now.getDate()) &&
      cell20.querySelector(".dwd") === null &&
      cell20.textContent.trim() === "20",
      "day cells show the date number only, no weekday letter (round 80)");
    assert(w.getComputedStyle(cellToday).flexDirection === "row" &&
      cellToday.children[0].classList.contains("dtop"),
      "the day cell is still a single row holding the date (round 80)");
    /* ラウンド81: 数字はセルの真ん中、点はセルの左上 */
    const csToday = w.getComputedStyle(cellToday);
    assert(csToday.justifyContent === "center" && csToday.alignItems === "center",
      "the date number is centred in its cell, horizontally and vertically (round 81)");
    const dsDot = w.getComputedStyle(cellToday.querySelector("i"));
    assert(dsDot.position === "absolute" && dsDot.top === "3px" && dsDot.left === "3px" &&
      dsDot.bottom !== "3px",
      "the event dot sits at the top-left corner of the cell, not the bottom centre (round 81)");
    assert(w.document.getElementById("cal-title").textContent ===
      Y + "年" + (M + 1) + "月（" + wdToday + "）",
      "the header shows today's weekday in full-width parentheses right after the year-month (round 80)");
    /* 予定の無い日には点も文字も出ない */
    const emptyDay = [1, 2, 3, 4, 5, 6, 8, 9, 10, 11].find((d) => d !== now.getDate() && d !== 20);
    const cell5 = w.document.querySelector('#cal-grid [data-k="' + keyOf(emptyDay) + '"]');
    assert(cell5 && !cell5.textContent.includes("予定あり") && cell5.querySelector("i") === null,
      "a day without events shows neither the dot nor a text label (round 79)");
    /* 見出し行: 年月の右端に緑の丸＋「予定あり」が出る */
    const head = w.document.querySelector("#calpanel .calhead");
    const mark = w.document.getElementById("cal-evmark");
    assert(mark && mark.parentElement === head && mark.style.display === "flex" &&
      mark.textContent.includes("予定あり") && mark.querySelector("i") !== null,
      "the header row shows the green circle + 予定あり at its right end when the month has events (round 79)");
    assert(head.children[head.children.length - 1] === mark &&
      head.children[0] === w.document.getElementById("cal-title"),
      "the header mark is the last element of the year-month header row (round 79)");
    assert(!w.document.getElementById("cal-grid").classList.contains("dense"),
      "the grid has no dense mode any more (round 79)");
    dom.window.close();
  }

  /* ===== round 79: 予定の無い月は見出しの印も出ない ===== */
  {
    const { dom } = makeDom(JSON.stringify({ setupDone: "1", calLocal: [] }), true);
    const w = dom.window;
    await sleep(300);
    w.renderCal();
    const mark = w.document.getElementById("cal-evmark");
    assert(mark && mark.style.display === "none",
      "the header 予定あり mark is hidden when the month has no events (round 79)");
    assert(w.document.querySelectorAll("#cal-grid .cday i").length === 0,
      "no day cell has a dot in a month without events (round 79)");
    dom.window.close();
  }

  /* ===== round 79: 予定のある曜日が多い月でも点だけ（dense 廃止） ===== */
  {
    const now = new Date();
    const P2 = (n) => String(n).padStart(2, "0");
    const Y = now.getFullYear(), M = now.getMonth();
    const keyOf = (d) => Y + "-" + P2(M + 1) + "-" + P2(d);
    /* 1〜7日は必ず7つの異なる曜日を含む */
    const many = [1, 2, 3, 4, 5, 6, 7].map((d) => ({
      id: "mx" + d, title: "予定" + d, date: keyOf(d), sh: 9, sm: 0, eh: 10, em: 0, repeat: "none",
    }));
    const { dom } = makeDom(JSON.stringify({ setupDone: "1", calLocal: many }), true);
    const w = dom.window;
    await sleep(300);
    w.renderCal();
    assert(!w.document.getElementById("cal-grid").classList.contains("dense"),
      "a month with events on 7 weekdays has no dense class (round 79)");
    const cell3 = w.document.querySelector('#cal-grid [data-k="' + keyOf(3) + '"]');
    assert(cell3 && cell3.querySelector("i") !== null && !cell3.textContent.includes("予定あり"),
      "event-heavy months still use dots only, no text labels in cells (round 79)");
    assert(w.document.getElementById("cal-evmark").style.display === "flex",
      "the header mark shows in an event-heavy month (round 79)");
    dom.window.close();
  }

  /* ===== round 82: 編集画面の点もホームと同じ緑の点で、セルの左上 ===== */
  {
    const now = new Date();
    const P2 = (n) => String(n).padStart(2, "0");
    const todayKey = now.getFullYear() + "-" + P2(now.getMonth() + 1) + "-" + P2(now.getDate());
    const d20Key = now.getFullYear() + "-" + P2(now.getMonth() + 1) + "-" + P2(20);
    const { dom } = makeDom(JSON.stringify({
      setupDone: "1",
      calLocal: [
        { id: "ex1", title: "編集画面の予定", date: todayKey, sh: 10, sm: 0, eh: 11, em: 0, repeat: "none" },
        { id: "ex2", title: "20日の予定", date: d20Key, sh: 13, sm: 0, eh: 14, em: 0, repeat: "none" },
      ],
    }), true);
    const w = dom.window;
    await sleep(300);
    /* ホーム側の点（基準。当日セルは地色が違うため通常日の20日で比べる） */
    w.renderCal();
    const homeDot = w.document.querySelector('#cal-grid [data-k="' + d20Key + '"] i');
    assert(homeDot !== null, "the home calendar shows its dot on the 20th (round 82 setup)");
    const hs = w.getComputedStyle(homeDot);
    /* 編集画面を開く */
    w.document.getElementById("pager-settings").click();
    await until(() => w.document.getElementById("panel").classList.contains("on"));
    w.document.getElementById("btn-caledit").click();
    const ceCell = w.document.querySelector('#ce-grid [data-k="' + d20Key + '"]');
    assert(ceCell !== null, "the editor grid has the 20th's cell (round 82)");
    const ceDot = ceCell.querySelector("i");
    assert(ceDot !== null, "the editor cell shows the event mark (round 82)");
    const es = w.getComputedStyle(ceDot);
    assert(es.position === "absolute" && es.top === "3px" && es.left === "3px" && es.bottom !== "4px",
      "the editor mark sits at the top-left of the cell, not the bottom centre (round 82)");
    assert(es.width === hs.width && es.height === hs.height &&
      es.backgroundColor === hs.backgroundColor && es.borderRadius === hs.borderRadius,
      "the editor mark is the same dot as the home calendar's (size, colour, shape) (round 82)");
    /* 予定の無い日には編集画面でも点は出ない */
    const bare = [...w.document.querySelectorAll("#ce-grid .cday")].find((c) => c.querySelector("i") === null && !c.classList.contains("emp"));
    assert(bare !== undefined, "editor days without events have no mark (round 82)");
    dom.window.close();
  }

  /* ===== round 77 fix: ホームの見出しは合計4件まで ===== */
  {
    const { dom } = makeDom(JSON.stringify({
      setupDone: "1",
      newsCats: [{ label: "全体", src: "Yahoo!ニュース", url: "https://example.com/top.xml" }],
    }), true);
    const w = dom.window;
    await sleep(300);
    const SIX = [1, 2, 3, 4, 5, 6].map((n) => ({ title: "見出し" + n, link: "https://example.com/" + n }));
    /* 今日の予定ブロックがある状態（以前は2件に絞られていた） */
    w.document.getElementById("scr-dash").classList.add("has-today");
    w.renderNews(SIX);
    let items = [...w.document.querySelectorAll("#news-list .nitem")];
    assert(items.length === 4,
      "home news shows 4 headlines even with the today block (round 77 fix, got " + items.length + ")");
    assert(items[3].textContent.includes("見出し4"),
      "the 4th home headline is the 4th item (round 77 fix)");
    /* 今日の予定ブロックが無い状態でも4件 */
    w.document.getElementById("scr-dash").classList.remove("has-today");
    w.renderNews(SIX);
    items = [...w.document.querySelectorAll("#news-list .nitem")];
    assert(items.length === 4,
      "home news shows 4 headlines without the today block too (round 77 fix, got " + items.length + ")");
    /* 4件未満しか無ければ、その件数だけ */
    w.renderNews(SIX.slice(0, 3));
    items = [...w.document.querySelectorAll("#news-list .nitem")];
    assert(items.length === 3,
      "home news shows all 3 when only 3 exist (round 77 fix, got " + items.length + ")");
    dom.window.close();
  }

  /* ===== round 77 fix: ホームの再生中タイトルのマーキー ===== */
  {
    const seedMq = JSON.stringify({ setupDone: "1" });
    function mqDom(){
      return makeDom(seedMq, true);
    }
    function setWidths(w, sw, cw){
      const view = w.document.getElementById("np-title");
      const inner = w.document.getElementById("np-title-in");
      Object.defineProperty(inner, "scrollWidth", { configurable: true, get: () => sw });
      Object.defineProperty(view, "clientWidth", { configurable: true, get: () => cw });
      return { view, inner };
    }
    /* 見切れる長い名前: スクロールの対象になり、末尾位置まで流れる */
    {
      const { dom } = mqDom();
      const w = dom.window;
      await sleep(300);
      const { inner } = setWidths(w, 400, 200);
      inner.textContent = "音楽： とても長い曲の名前です。これは表示領域に入りきらないので流れます";
      w.npMarqueeSync();
      assert(inner.dataset.mq === "run",
        "an overflowing now-playing title gets the scrolling treatment (round 77 marquee)");
      await sleep(1900);
      assert(inner.style.transform === "translateX(-200px)",
        "the marquee moves toward the end of the title (round 77 marquee, got '" + inner.style.transform + "')");
      dom.window.close();
    }
    /* 収まる短い名前: 静止表示のまま */
    {
      const { dom } = mqDom();
      const w = dom.window;
      await sleep(300);
      const { inner } = setWidths(w, 120, 200);
      inner.textContent = "音楽： 短い曲";
      w.npMarqueeSync();
      assert(!inner.dataset.mq && !inner.style.transform,
        "a short now-playing title stays static (round 77 marquee)");
      dom.window.close();
    }
    /* アニメーションを減らす環境: 流さず省略記号で切る */
    {
      const { dom } = mqDom();
      const w = dom.window;
      await sleep(300);
      Object.defineProperty(w, "matchMedia", { configurable: true,
        value: () => ({ matches: true, addEventListener: () => {}, addListener: () => {} }) });
      const { inner } = setWidths(w, 400, 200);
      inner.textContent = "音楽： とても長い曲の名前です。これは表示領域に入りきらないので流れます";
      w.npMarqueeSync();
      assert(inner.dataset.mq === "off" && inner.classList.contains("mq-off") && !inner.style.transform,
        "with reduced motion the title is ellipsized, not scrolled (round 77 marquee)");
      dom.window.close();
    }
  }

  /* ===== round 89: 横スライドでの画面切替（誤爆防止つき） ===== */
  {
    const seedSw = JSON.stringify({ setupDone: "1" });
    function touchEv(w, type, target, x, y, touches) {
      const e = new w.Event(type, { bubbles: true, cancelable: true });
      const t = { identifier: 7, clientX: x, clientY: y, target: target };
      e.touches = touches || ((type === "touchend" || type === "touchcancel") ? [] : [t]);
      e.changedTouches = [t];
      target.dispatchEvent(e);
      return e;
    }
    function swipe(w, target, x1, y1, x2, y2) {
      touchEv(w, "touchstart", target, x1, y1);
      touchEv(w, "touchmove", target, Math.round((x1 + x2) / 2), Math.round((y1 + y2) / 2));
      touchEv(w, "touchend", target, x2, y2);
    }
    function onId(w, id) { return w.document.getElementById(id).classList.contains("on"); }

    /* 順方向: ページャーの並び順どおりに全ページを進む */
    {
      const { dom } = makeDom(seedSw, true);
      const w = dom.window;
      await sleep(300);
      const scr = (id) => w.document.getElementById(id);
      assert(onId(w, "scr-dash"), "swipe tour starts on home (round 89)");
      /* 特大のスライドでも1ジェスチャでは1ページだけ進む */
      swipe(w, scr("scr-dash"), 700, 240, 100, 240);
      assert(onId(w, "scr-music") && !onId(w, "scr-radio"),
        "a long left swipe on home moves exactly one page to music (round 89)");
      swipe(w, scr("scr-music"), 700, 240, 300, 250);
      assert(onId(w, "scr-radio"), "left swipe on music goes to radio (round 89)");
      swipe(w, scr("scr-radio"), 700, 240, 300, 230);
      assert(onId(w, "scr-news"), "left swipe on radio goes to news (round 89)");
      swipe(w, scr("scr-news"), 700, 240, 300, 240);
      assert(onId(w, "scr-alarm"), "left swipe on news goes to alarm (round 89)");
      /* 設定の位置では、ページャーのタップと同じく設定パネルが開く */
      swipe(w, scr("scr-alarm"), 700, 240, 300, 240);
      const panelOpened = await until(() => w.document.getElementById("panel").classList.contains("on"));
      assert(panelOpened, "left swipe on alarm opens the settings panel, like the pager tap (round 89)");
      assert(onId(w, "scr-alarm"), "opening the panel leaves the alarm screen underneath (round 89)");
      /* パネル表示中はスライドしても切り替わらない */
      swipe(w, scr("scr-alarm"), 300, 240, 700, 240);
      await sleep(150);
      assert(w.document.getElementById("panel").classList.contains("on") && onId(w, "scr-alarm"),
        "a swipe while the settings panel is open changes nothing (round 89)");
      w.document.getElementById("btn-close").click();
      await until(() => !w.document.getElementById("panel").classList.contains("on"));
      dom.window.close();
    }

    /* 逆方向と端: 前のページへ戻り、両端では止まる */
    {
      const { dom } = makeDom(seedSw, true);
      const w = dom.window;
      await sleep(300);
      const scr = (id) => w.document.getElementById(id);
      swipe(w, scr("scr-dash"), 200, 240, 600, 240);
      assert(onId(w, "scr-dash"), "right swipe on home (the first page) goes nowhere (round 89)");
      w.show("alarm");
      swipe(w, scr("scr-alarm"), 200, 240, 600, 240);
      assert(onId(w, "scr-news"), "right swipe on alarm goes back to news (round 89)");
      swipe(w, scr("scr-news"), 200, 240, 600, 250);
      assert(onId(w, "scr-radio"), "right swipe on news goes back to radio (round 89)");
      dom.window.close();
    }

    /* 誤爆防止: 縦・斜め・短い・操作要素の上・複数指では切り替わらない */
    {
      const { dom } = makeDom(seedSw, true);
      const w = dom.window;
      await sleep(300);
      const scr = (id) => w.document.getElementById(id);
      w.show("music");
      await until(() => w.musicInitDone === true);
      const list = w.document.getElementById("fp-list");
      /* 縦ドラッグ（リストのスクロール相当） */
      swipe(w, list, 500, 200, 520, 430);
      assert(onId(w, "scr-music"), "a vertical drag on the music list does not switch pages (round 89)");
      /* 急な斜めドラッグ（横が縦の2.5倍未満） */
      swipe(w, list, 300, 100, 460, 300);
      assert(onId(w, "scr-music"), "a steep diagonal drag does not switch pages (round 89)");
      /* 短い横移動（しきい値未満） */
      swipe(w, list, 400, 240, 340, 240);
      assert(onId(w, "scr-music"), "a short slide below the threshold does not switch pages (round 89)");
      /* シークバー・音量スライダーの上の横ドラッグ */
      swipe(w, w.document.getElementById("fp-seek"), 300, 100, 700, 100);
      assert(onId(w, "scr-music"), "a horizontal drag on the seek slider does not switch pages (round 89)");
      swipe(w, w.document.getElementById("fp-vol"), 300, 100, 700, 100);
      assert(onId(w, "scr-music"), "a horizontal drag on the volume slider does not switch pages (round 89)");
      /* ページャーボタンの上で始まったジェスチャ */
      swipe(w, w.document.querySelector('#pager button[data-go="radio"]'), 300, 450, 700, 450);
      assert(onId(w, "scr-music"), "a slide starting on a pager button does not switch pages (round 89)");
      /* 複数指のタッチ */
      {
        const t1 = { identifier: 1, clientX: 700, clientY: 240, target: list };
        const t2 = { identifier: 2, clientX: 720, clientY: 260, target: list };
        touchEv(w, "touchstart", list, 700, 240, [t1, t2]);
        touchEv(w, "touchend", list, 300, 240);
        assert(onId(w, "scr-music"), "a two-finger touch does not switch pages (round 89)");
      }
      /* 時刻ホイールの上のドラッグ（ホイール自体の除外。ポップアップ
         が閉じていても効くことを単体で確かめる） */
      w.show("alarm");
      swipe(w, w.document.getElementById("awheel-hour"), 400, 200, 700, 200);
      assert(onId(w, "scr-alarm"), "a drag on the time wheel does not switch pages (round 89)");
      /* 曜日ポップアップ表示中は切り替わらない */
      w.document.getElementById("alarmdaypop").style.display = "flex";
      swipe(w, scr("scr-alarm"), 700, 240, 300, 240);
      assert(onId(w, "scr-alarm") && !w.document.getElementById("panel").classList.contains("on"),
        "a swipe while the weekday popup is open changes nothing (round 89)");
      w.document.getElementById("alarmdaypop").style.display = "none";
      /* ニュースのタグ帯（実際に横へあふれているとき）の上の横ドラッグ */
      w.show("news");
      const tags = w.document.getElementById("news-tags");
      Object.defineProperty(tags, "scrollWidth", { configurable: true, get: () => 900 });
      Object.defineProperty(tags, "clientWidth", { configurable: true, get: () => 320 });
      swipe(w, tags, 700, 100, 300, 100);
      assert(onId(w, "scr-news"), "a horizontal drag on the overflowing news tag strip does not switch pages (round 89)");
      dom.window.close();
    }

    /* 切り替え直後の click は1回だけ飲み込まれる（開始点の要素が
       続けて発火しないための保険） */
    {
      const { dom } = makeDom(seedSw, true);
      const w = dom.window;
      await sleep(300);
      const home = w.document.getElementById("scr-dash");
      let clicks = 0;
      home.addEventListener("click", () => { clicks++; });
      swipe(w, home, 700, 240, 300, 240);
      assert(onId(w, "scr-music"), "the swipe itself switched to music (round 89 click swallow)");
      home.dispatchEvent(new w.MouseEvent("click", { bubbles: true, cancelable: true }));
      assert(clicks === 0, "the click right after a switching swipe is swallowed once (round 89)");
      home.dispatchEvent(new w.MouseEvent("click", { bubbles: true, cancelable: true }));
      assert(clicks === 1, "only the first click after a swipe is swallowed (round 89)");
      dom.window.close();
    }
  }

  /* ===== round 91: ページャーのミューズボタンがネイティブの
     会話画面を開く（スワイプ対象には入らない） ===== */
  {
    const seedSw = JSON.stringify({ setupDone: "1" });
    let museOpens = 0;
    const { dom } = makeDom(seedSw, true, null, { openMuse: () => { museOpens++; } });
    const w = dom.window;
    await sleep(300);
    const btn = w.document.getElementById("pager-muse");
    assert(btn !== null, "the muse pager button exists (round 91)");
    btn.click();
    assert(museOpens === 1, "tapping the muse button calls MuseBridge.openMuse once (round 91)");
    assert(w.SWIPE_ORDER.join(",") === "dash,music,radio,news,alarm,settings",
      "SWIPE_ORDER is unchanged: swiping never lands on the muse button (round 91)");
    assert(w.document.getElementById("scr-dash").classList.contains("on"),
      "opening the muse screen does not switch the dashboard page (round 91)");
    dom.window.close();
  }

  console.log(failures === 0 ? "SMOKE OK" : "SMOKE FAILED (" + failures + ")");
  process.exit(failures === 0 ? 0 : 1);
})().catch((e) => { console.error("SMOKE ERROR", e); process.exit(1); });
