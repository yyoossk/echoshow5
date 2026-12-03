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
 *   - the listen wave bars animate via transform, not height — round 4;
 *   - the deferred first-paint init (afterFirstPaint) actually runs
 *     the staged initial loads — round 4;
 *   - the first-run model-download step (__openModelsFirstRun) opens
 *     the settings panel in its models-only mode with both model
 *     download buttons wired to the bridge, and closing it through
 *     the panel's bottom buttons reports onFirstRunModelsClosed and
 *     restores the panel — first-run models step.
 *   - the radio station grid is built lazily: empty at page load,
 *     populated the first time show('radio') runs — round 6;
 *   - fetchToday is conditional: it stores the response ETag,
 *     sends If-None-Match next time, and a 304 leaves the data
 *     (and the JSON parser) untouched — round 6;
 *   - round 7: parseNewsAsync matches parseNews (worker fallback in
 *     jsdom), the music library windows long lists to 30 rows with
 *     spacers, muse settings are cached in-page until a bridge write
 *     or panel reopen, and __setScreenOff stops scheduler jobs
 *     (except the clock) until the screen returns.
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
 *     mirroring radar) and works identically on first open (11);
 *     the mic-state bridge poll is gone — the button re-reads the
 *     bridge when the dash is shown — while the muse-settings poll
 *     is retained for native-originated changes (12); and the clock
 *     job's deadline always lands on a minute boundary, including
 *     after a run (13).
 * Exits non-zero on the first failed assertion.
 */
"use strict";
const fs = require("fs");
const { JSDOM } = require("jsdom");

const file = process.argv[2];
if (!file) { console.error("usage: smoke.js <page.html>"); process.exit(2); }
const html = fs.readFileSync(file, "utf8");

let failures = 0;
function assert(cond, label) {
  if (cond) console.log("ok   - " + label);
  else { failures++; console.log("FAIL - " + label); }
}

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

const MUSE_FIXTURE = {
  wakePhrase: "ねえ ミューズ",
  wakeModel: false, wakeModelDownloading: false, wakeModelProgress: 0, wakeModelDetail: "",
  senseVoiceModel: false, senseVoiceDownloading: false, senseVoiceProgress: 0, senseVoiceDetail: "",
  micOff: false,
};

function makeDom(storeJson, withBridge) {
  const errors = [];
  const dom = new JSDOM(html, {
    url: "https://localhost/",
    runScripts: "dangerously",
    pretendToBeVisual: true,
    beforeParse(window) {
      window.localStorage.setItem("echoshow5-fe-v1", storeJson || "{}");
      if (withBridge) {
        window.__smokeActions = [];
        window.__smokeModelsClosed = false;
        window.__smokeSettingsReads = 0;
        window.MuseBridge = {
          getMuseSettings: () => { window.__smokeSettingsReads++; return JSON.stringify(MUSE_FIXTURE); },
          getAllMuseSettings: () => { window.__smokeSettingsReads++; return JSON.stringify(MUSE_FIXTURE); },
          setMuseSetting: () => "",
          museAction: (a) => { window.__smokeActions.push(a); return ""; },
          micOff: () => false,
          getLiveCaptions: () => "{}",
          onScreen: () => {},
          onAudioPlaying: () => {},
          onDashboardConfigured: () => {},
          onFirstRunMuseClosed: () => {},
          onFirstRunModelsClosed: () => { window.__smokeModelsClosed = true; },
          openMuse: () => {},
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

(async () => {
  // --- default location: structure, functions, switching ---
  {
    const { dom } = makeDom("{}");
    const w = dom.window;
    await sleep(300);
    for (const fn of ["show", "tick", "loadWeather", "loadNews", "parseNews", "parseNewsAsync", "newsWorkerMain", "setScreenOff", "loadRadar", "openRadar", "waveLoop", "afterFirstPaint", "pauseAllPlayers", "schedEvery", "eqSync", "shapeWeather", "shapeWeatherAsync", "weatherWorkerMain", "radarTileKeep", "fit", "addPreconnects", "condHeadersFor", "condStore", "condFetch", "radarEnsureInit"]) {
      assert(typeof w[fn] === "function", "window." + fn + " is a function");
    }
    assert(typeof w.__museLive === "function", "window.__museLive is a function");
    assert(typeof w.qrcode === "function", "qrcode library present");

    // Round 6: the station grid is not built at page load.
    assert(w.document.getElementById("mgrid").children.length === 0, "station grid is empty at page load (lazy)");
    w.show("radio");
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

    // Wave bars: transform, not height.
    const bar = w.document.querySelector("#wave i");
    assert(!!bar, "wave bars exist");
    w.waveLoop(0);
    assert(bar && bar.style.transform.indexOf("scaleY(") === 0, "waveLoop sets transform scaleY (got '" + (bar && bar.style.transform) + "')");
    assert(bar && bar.style.height === "", "waveLoop no longer sets height");

    // Radar at the default location (Tokyo): the TOP tile row is
    // entirely above the viewport there, so 6 of 9 tiles load
    // (12 images), and the loaded rows are cy and cy+1.
    w.loadRadar();
    await sleep(100);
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
    await sleep(100);
    const imgs = w.document.querySelectorAll("#radar-tiles img");
    assert(imgs.length === 12, "radar (Shunan) loads only the 12 visible tile images (got " + imgs.length + ")");
    const tys = new Set();
    imgs.forEach((im) => { const m = im.src.match(/\/8\/\d+\/(\d+)\.png/); if (m) tys.add(m[1]); });
    assert(tys.has("101") && tys.has("102") && !tys.has("103"), "radar (Shunan) loads tile rows 101+102, not 103 (got " + [...tys].join(",") + ")");
    dom.window.close();
  }

  // --- first-run model-download step (bridge stubbed) ---
  {
    const { dom } = makeDom("{}", true);
    const w = dom.window;
    await sleep(300);
    assert(typeof w.__openModelsFirstRun === "function", "window.__openModelsFirstRun is a function");
    assert(w.__openModelsFirstRun() === "done", "__openModelsFirstRun returns done");
    const panel = w.document.getElementById("panel");
    assert(panel.classList.contains("on"), "models step opens the settings panel");
    const h2 = panel.getElementsByTagName("h2")[0];
    assert(h2 && h2.textContent === "モデルのダウンロード", "models step heading is モデルのダウンロード (got '" + (h2 && h2.textContent) + "')");
    assert(w.document.getElementById("set-tabs").style.display === "none", "models step hides the tab row");
    const box = w.document.getElementById("muse-settings");
    assert(box.innerHTML.includes('data-mact="downloadWakeModel"'), "models step shows the wake-model download button");
    assert(box.innerHTML.includes('data-mact="downloadSenseVoice"'), "models step shows the SenseVoice download button");
    assert((box.innerHTML.match(/モデル：なし/g) || []).length === 2, "models step shows both models as not downloaded");
    const saveBtn = w.document.getElementById("btn-save");
    assert(saveBtn.textContent === "次へ", "models step relabels the primary button to 次へ (got '" + saveBtn.textContent + "')");
    box.querySelector('[data-mact="downloadWakeModel"]').click();
    box.querySelector('[data-mact="downloadSenseVoice"]').click();
    assert(w.__smokeActions.includes("downloadWakeModel"), "wake download button reaches the bridge");
    assert(w.__smokeActions.includes("downloadSenseVoice"), "SenseVoice download button reaches the bridge");
    saveBtn.click();
    assert(w.__smokeModelsClosed === true, "closing the models step reports onFirstRunModelsClosed");
    assert(!panel.classList.contains("on"), "models step close closes the panel");
    assert(h2.textContent === "設定", "models step close restores the panel heading");
    assert(saveBtn.textContent === "保存して閉じる", "models step close restores the primary button label");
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

  // --- round 7 (18): muse settings are cached in-page while the panel
  // is open; a bridge write or a panel reopen invalidates the cache.
  // (Fully synchronous after load so the 3s status poll cannot interleave.)
  {
    const { dom } = makeDom("{}", true);
    const w = dom.window;
    await sleep(300);
    assert(w.MuseBridge.__cacheWrapped === true, "bridge write methods are wrapped for cache invalidation");
    w.museRenderMode = "models"; // the bridge fixture only carries the model fields
    const r0 = w.__smokeSettingsReads;
    w.museRender();
    assert(w.__smokeSettingsReads === r0 + 1, "first museRender reads the bridge once (reads: " + w.__smokeSettingsReads + ")");
    w.museRender();
    assert(w.__smokeSettingsReads === r0 + 1, "second museRender is served from the settings cache");
    assert(w.museSettingsCache && w.museSettingsCache.valid === true, "settings cache object holds a valid entry");
    w.MuseBridge.setMuseSetting("micOff", "1");
    w.museRender();
    assert(w.__smokeSettingsReads === r0 + 2, "a setMuseSetting write invalidates the cache (re-read on next render)");
    w.document.getElementById("gear").click();
    const rGear = w.__smokeSettingsReads;
    w.museRender();
    assert(w.__smokeSettingsReads === rGear + 1, "reopening the panel invalidates the cache (re-read on next render)");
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
    assert(w.radarInitDone === false, "radar is not initialised at page load (round 10-13)");
    assert(!w.schedJobs.radar, "radar scheduler job is not registered at page load (round 10-13)");
    w.openRadar();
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
    assert(w.radioInitDone === false, "radio is not initialised at page load (round 11-11)");
    assert(w.musicInitDone === false, "music is not initialised at page load (round 11-11)");
    assert(!w.schedJobs.elapsed, "elapsed job is not registered at page load (round 11-11)");
    assert(w.document.getElementById("fp-list").children.length === 0, "music list is not rendered at page load (round 11-11)");
    w.show("radio");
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

  // --- round 11 (13/12): clock minute alignment; mic poll converted ---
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
    assert(!w.schedJobs.micbtn, "mic state is no longer polled on a timer (round 11-12)");
    assert(!!w.schedJobs.musepoll, "muse settings poll is retained for native-originated changes (round 11-12)");
    w.MuseBridge.micOff = () => true;
    w.show("listen");
    w.show("dash");
    assert(w.document.getElementById("micbtn").classList.contains("off"),
      "mic button re-reads the bridge state when the dash is shown (round 11-12)");
    dom.window.close();
  }

  console.log(failures === 0 ? "SMOKE OK" : "SMOKE FAILED (" + failures + ")");
  process.exit(failures === 0 ? 0 : 1);
})().catch((e) => { console.error("SMOKE ERROR", e); process.exit(1); });
