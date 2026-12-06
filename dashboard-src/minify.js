#!/usr/bin/env node
/*
 * Dashboard page minifier (round-4 lightweighting; round-12 split).
 *
 *   node dashboard-src/minify.js [src.html] [dst.html]
 *
 * Reads the readable page source (dashboard-src/index.html), minifies
 * its <style> and <script> blocks, and writes the shipped assets:
 *   - dst.html (app/src/main/assets/dashboard/index.html): the page
 *     with the CORE script only;
 *   - part-radar.js / part-radio.js / part-music.js /
 *     part-settings.js / part-wizard.js next to it: the per-screen
 *     scripts the core loads (and thereby parses) only on first
 *     open (round 12-1; the wizard was split out of the settings
 *     part later so the native first-run panel path never parses
 *     it).
 *   - first-run.html next to it: the first-run bootstrap page
 *     (settings panel only), assembled from the same source —
 *     see the /*__BOOT__*\/ and /*__BOOTONLY__*\/ regions and the
 *     assembly at the end of main().
 * The HTML structure itself is untouched.
 *
 * How the split is declared in the source: inside the main <script>,
 * regions between marker comments
 *     /*__PART__:<name>__*\/ ... /*__ENDPART__*\/
 * become that part's file; everything else is the core. The separate
 * qrcode <script> block belongs to the music part (its only user is
 * the music add page): it is prepended to part-music.js and removed
 * from the generated page.
 *
 * The JS minifier is deliberately conservative — it is a tokenizer,
 * not a parser:
 *   - comments are dropped, whitespace runs collapse;
 *   - a newline from the source is ALWAYS kept as a newline, so
 *     automatic-semicolon-insertion behaviour can never change;
 *   - spaces are removed only where the neighbouring tokens cannot
 *     merge (word/word, +/+, -/-, //, a number before a dot, a regex
 *     next to a word all keep their separator);
 *   - strings, template literals and regex literals are emitted
 *     verbatim.
 * Safety net: after minifying, EVERY output script (core and each
 * part) is re-tokenized and its token stream must equal its source
 * segment's token stream exactly (types and values, ignoring
 * whitespace and comments). If any check fails, the build FAILS and
 * nothing is written — a minifier bug can never silently ship a
 * changed page.
 *
 * The CSS minifier strips comments and collapses whitespace, removing
 * spaces only around { } : ; , (never inside calc(), strings or
 * url(), where spaces can be significant).
 */
"use strict";
const fs = require("fs");
const path = require("path");

/* ---------------- JS tokenizer ---------------- */

const PUNCTS = [
  ">>>=", "===", "!==", ">>>", "<<=", ">>=", "**=", "&&=", "||=", "??=",
  "...", "=>", "==", "!=", "<=", ">=", "&&", "||", "??", "?.", "++", "--",
  "+=", "-=", "*=", "/=", "%=", "&=", "|=", "^=", "<<", ">>", "**",
];
const REGEX_AFTER_KEYWORD = new Set([
  "return", "typeof", "case", "delete", "void", "in", "of",
  "instanceof", "new", "throw", "else", "do", "yield", "await",
]);

function isWordChar(c) { return /[A-Za-z0-9_$]/.test(c) || c.charCodeAt(0) > 127; }

function tokenize(src) {
  const tokens = []; // {t: 'word'|'num'|'str'|'tpl'|'re'|'punct', v, nl: newlineBefore}
  let i = 0, nl = false, prev = null;
  const n = src.length;
  function push(t, v) { const tok = { t, v, nl }; tokens.push(tok); prev = tok; nl = false; }
  while (i < n) {
    const c = src[i];
    if (c === "\n") { nl = true; i++; continue; }
    if (c === " " || c === "\t" || c === "\r" || c === "\f" || c === "\v") { i++; continue; }
    if (c === "/" && src[i + 1] === "/") { // line comment
      while (i < n && src[i] !== "\n") i++;
      continue;
    }
    if (c === "/" && src[i + 1] === "*") { // block comment
      const end = src.indexOf("*/", i + 2);
      const body = src.slice(i, end < 0 ? n : end + 2);
      if (body.includes("\n")) nl = true;
      i = end < 0 ? n : end + 2;
      continue;
    }
    if (c === '"' || c === "'") {
      let j = i + 1;
      while (j < n) {
        if (src[j] === "\\") { j += 2; continue; }
        if (src[j] === c) { j++; break; }
        if (src[j] === "\n") break;
        j++;
      }
      push("str", src.slice(i, j)); i = j; continue;
    }
    if (c === "`") { // template literal, with ${ } nesting
      let j = i + 1, depth = 0;
      while (j < n) {
        const d = src[j];
        if (d === "\\") { j += 2; continue; }
        if (d === "`" && depth === 0) { j++; break; }
        if (d === "$" && src[j + 1] === "{") { depth++; j += 2; continue; }
        if (d === "}" && depth > 0) { depth--; j++; continue; }
        if ((d === '"' || d === "'") && depth > 0) { // string inside ${ }
          let k = j + 1;
          while (k < n) { if (src[k] === "\\") { k += 2; continue; } if (src[k] === d) { k++; break; } k++; }
          j = k; continue;
        }
        if (d === "`" && depth > 0) { // nested template inside ${ }
          let k = j + 1, dd = 0;
          while (k < n) {
            if (src[k] === "\\") { k += 2; continue; }
            if (src[k] === "`" && dd === 0) { k++; break; }
            if (src[k] === "$" && src[k + 1] === "{") { dd++; k += 2; continue; }
            if (src[k] === "}" && dd > 0) { dd--; k++; continue; }
            k++;
          }
          j = k; continue;
        }
        j++;
      }
      push("tpl", src.slice(i, j)); i = j; continue;
    }
    if (c === "/") {
      const regexOk = !prev ||
        (prev.t === "punct" && prev.v !== ")" && prev.v !== "]" && prev.v !== "}") ||
        (prev.t === "word" && REGEX_AFTER_KEYWORD.has(prev.v));
      if (regexOk) {
        let j = i + 1, inClass = false, ok = false;
        while (j < n) {
          const d = src[j];
          if (d === "\\") { j += 2; continue; }
          if (d === "[") inClass = true;
          if (d === "]") inClass = false;
          if (d === "/" && !inClass) { ok = true; j++; break; }
          if (d === "\n") break;
          j++;
        }
        if (ok) {
          while (j < n && /[a-z]/i.test(src[j])) j++; // flags
          push("re", src.slice(i, j)); i = j; continue;
        }
      }
      // division (or /=)
      if (src[i + 1] === "=") { push("punct", "/="); i += 2; continue; }
      push("punct", "/"); i++; continue;
    }
    if (/[0-9]/.test(c) || (c === "." && /[0-9]/.test(src[i + 1] || ""))) {
      let j = i;
      if (src[j] === "0" && (src[j + 1] === "x" || src[j + 1] === "X")) {
        j += 2; while (j < n && /[0-9a-fA-F_]/.test(src[j])) j++;
      } else {
        while (j < n && /[0-9_]/.test(src[j])) j++;
        if (src[j] === ".") { j++; while (j < n && /[0-9_]/.test(src[j])) j++; }
        if (src[j] === "e" || src[j] === "E") {
          let k = j + 1;
          if (src[k] === "+" || src[k] === "-") k++;
          if (/[0-9]/.test(src[k] || "")) { j = k; while (j < n && /[0-9_]/.test(src[j])) j++; }
        }
      }
      if (src[j] === "n") j++; // bigint
      push("num", src.slice(i, j)); i = j; continue;
    }
    if (isWordChar(c)) {
      let j = i;
      while (j < n && isWordChar(src[j])) j++;
      push("word", src.slice(i, j)); i = j; continue;
    }
    let matched = null;
    for (const p of PUNCTS) if (src.startsWith(p, i)) { matched = p; break; }
    if (matched) { push("punct", matched); i += matched.length; continue; }
    push("punct", c); i++;
  }
  return tokens;
}

function needsSpace(a, b) {
  const aEnd = a.v[a.v.length - 1], bStart = b.v[0];
  const wordish = (t) => t.t === "word" || t.t === "num";
  if (wordish(a) && (wordish(b) || b.t === "str" || b.t === "tpl" || b.t === "re")) return true;
  if ((a.t === "str" || a.t === "tpl" || a.t === "re") && wordish(b)) return true;
  if (a.t === "re" && b.t === "re") return true;
  if (aEnd === "+" && bStart === "+") return true;
  if (aEnd === "-" && bStart === "-") return true;
  if (aEnd === "/" && (bStart === "/" || bStart === "*")) return true;
  if (a.t === "num" && b.v === ".") return true;
  if (isWordChar(aEnd) && isWordChar(bStart)) return true;
  return false;
}

function minifyJs(src) {
  const tokens = tokenize(src);
  let out = "";
  for (let k = 0; k < tokens.length; k++) {
    const tok = tokens[k];
    if (k > 0) {
      if (tok.nl) out += "\n";
      else if (needsSpace(tokens[k - 1], tok)) out += " ";
    }
    out += tok.v;
  }
  return out.trim() + "\n";
}

function verifyJs(src, minified, label) {
  const a = tokenize(src), b = tokenize(minified);
  if (a.length !== b.length) {
    throw new Error("JS token verification failed (" + label + "): token count " + a.length + " vs " + b.length);
  }
  for (let k = 0; k < a.length; k++) {
    if (a[k].t !== b[k].t || a[k].v !== b[k].v) {
      throw new Error("JS token verification failed (" + label + "): token " + k + ": " +
        a[k].t + " " + JSON.stringify(a[k].v.slice(0, 60)) +
        " vs " + b[k].t + " " + JSON.stringify(b[k].v.slice(0, 60)));
    }
  }
}

/* ---------------- CSS minifier ---------------- */

function minifyCss(src) {
  // Split out strings and url(...) so their contents stay verbatim.
  const parts = [];
  let i = 0, buf = "";
  const n = src.length;
  function flush() { if (buf) { parts.push({ raw: false, v: buf }); buf = ""; } }
  while (i < n) {
    const c = src[i];
    if (c === "/" && src[i + 1] === "*") {
      const end = src.indexOf("*/", i + 2);
      i = end < 0 ? n : end + 2;
      continue;
    }
    if (c === '"' || c === "'") {
      let j = i + 1;
      while (j < n) { if (src[j] === "\\") { j += 2; continue; } if (src[j] === c) { j++; break; } j++; }
      flush(); parts.push({ raw: true, v: src.slice(i, j) }); i = j; continue;
    }
    if (src.startsWith("url(", i)) {
      let j = src.indexOf(")", i + 4);
      j = j < 0 ? n : j + 1;
      flush(); parts.push({ raw: true, v: src.slice(i, j) }); i = j; continue;
    }
    buf += c; i++;
  }
  flush();
  let out = "";
  for (const p of parts) {
    if (p.raw) { out += p.v; continue; }
    let s = p.v.replace(/\s+/g, " ");
    s = s.replace(/\s*([{}:;,])\s*/g, "$1");
    s = s.replace(/;}/g, "}");
    out += s;
  }
  return out.trim();
}

/* ---------------- page assembly ---------------- */

function extractBlocks(html, tag) {
  const blocks = [];
  const open = "<" + tag + ">", close = "</" + tag + ">";
  let pos = 0;
  for (;;) {
    const s = html.indexOf(open, pos);
    if (s < 0) break;
    const e = html.indexOf(close, s + open.length);
    if (e < 0) break;
    blocks.push({ start: s + open.length, end: e, tagStart: s, tagEnd: e + close.length });
    pos = e + close.length;
  }
  return blocks;
}

const PART_NAMES = ["radar", "radio", "music", "settings", "wizard"];

/* Split the main script source into the core and the named parts.
   Marker comments are comments, so they never reach the token
   streams; the core is the concatenation of the unmarked segments.
   Two further region kinds serve the first-run bootstrap page
   (first-run.html, generated below): /*__BOOT__*\/ regions are
   shared — they stay in the core AND are collected, in source
   order, into the bootstrap script; /*__BOOTONLY__*\/ regions
   are excluded from the core and exist only in the bootstrap
   script (its stubs and self-start). */
function splitMainScript(src) {
  const re = /\/\*__(PART__:(\w+)|BOOT|BOOTONLY)__\*\//g;
  const parts = {};
  let core = "", boot = "", last = 0, m;
  while ((m = re.exec(src)) !== null) {
    core += src.slice(last, m.index);
    const isPart = m[2] !== undefined;
    const closer = isPart ? "/*__ENDPART__*/" : (m[1] === "BOOT" ? "/*__ENDBOOT__*/" : "/*__ENDBOOTONLY__*/");
    const end = src.indexOf(closer, re.lastIndex);
    if (end < 0) throw new Error("unclosed region: " + m[0]);
    const body = src.slice(re.lastIndex, end);
    if (isPart) {
      const name = m[2];
      if (!PART_NAMES.includes(name)) throw new Error("unknown part name: " + name);
      if (parts[name] !== undefined) throw new Error("duplicate part: " + name);
      parts[name] = body;
    } else if (m[1] === "BOOT") {
      core += body;
      boot += body;
    } else {
      boot += body;
    }
    last = end + closer.length;
    re.lastIndex = last;
  }
  core += src.slice(last);
  for (const name of PART_NAMES) {
    if (parts[name] === undefined) throw new Error("missing part region: " + name);
  }
  return { core, parts, boot };
}

/* Extract one element (with its nested same-tag children) from the
   source body by id — used to lift the settings panel, the wizard,
   the prefecture popups, the cover and the toast
   into the first-run bootstrap page verbatim, so the settings form
   exists in exactly one source. */
function extractElement(htmlSrc, id) {
  const idIdx = htmlSrc.indexOf('id="' + id + '"');
  if (idIdx < 0) throw new Error("bootstrap markup: element not found: #" + id);
  const tagStart = htmlSrc.lastIndexOf("<", idIdx);
  const tagName = /^<([a-zA-Z0-9]+)/.exec(htmlSrc.slice(tagStart, tagStart + 32))[1];
  const openRe = new RegExp("<" + tagName + "(?=[\\s>])", "g");
  const closeRe = new RegExp("</" + tagName + ">", "g");
  let depth = 0, pos = tagStart;
  for (;;) {
    openRe.lastIndex = pos; closeRe.lastIndex = pos;
    const mo = openRe.exec(htmlSrc), mc = closeRe.exec(htmlSrc);
    if (!mc) throw new Error("bootstrap markup: unclosed element: #" + id);
    if (mo && mo.index < mc.index) {
      const gt = htmlSrc.indexOf(">", mo.index);
      if (htmlSrc[gt - 1] !== "/") depth++;
      pos = gt + 1;
    } else {
      depth--;
      pos = mc.index + mc[0].length;
      if (depth === 0) return htmlSrc.slice(tagStart, pos);
    }
  }
}

function main() {
  const srcPath = process.argv[2] || "dashboard-src/index.html";
  const dstPath = process.argv[3] || "app/src/main/assets/dashboard/index.html";
  const html = fs.readFileSync(srcPath, "utf8");
  const dstDir = path.dirname(dstPath);

  const styleBlocks = extractBlocks(html, "style");
  const scriptBlocks = extractBlocks(html, "script");
  if (styleBlocks.length !== 1) throw new Error("expected 1 style block, got " + styleBlocks.length);
  if (scriptBlocks.length !== 2) throw new Error("expected 2 script blocks (qrcode + main), got " + scriptBlocks.length);

  const qrBlock = scriptBlocks.find((b) => html.slice(b.start, b.end).includes("var qrcode="));
  const mainBlock = scriptBlocks.find((b) => b !== qrBlock);
  if (!qrBlock || !mainBlock) throw new Error("could not identify the qrcode / main script blocks");
  const qrSrc = html.slice(qrBlock.start, qrBlock.end);
  const mainSrc = html.slice(mainBlock.start, mainBlock.end);

  const { core, parts, boot } = splitMainScript(mainSrc);

  // Verify every output script BEFORE writing anything.
  const minCore = minifyJs(core);
  verifyJs(core, minCore, "core");
  const minBoot = minifyJs(boot);
  verifyJs(boot, minBoot, "first-run bootstrap");
  const minQr = minifyJs(qrSrc);
  verifyJs(qrSrc, minQr, "qrcode (music part)");
  const minParts = {};
  for (const name of PART_NAMES) {
    minParts[name] = minifyJs(parts[name]);
    verifyJs(parts[name], minParts[name], "part-" + name);
  }
  const minStyle = minifyCss(html.slice(styleBlocks[0].start, styleBlocks[0].end));

  // Rebuild the page: minified style, the qrcode block removed
  // (it ships inside part-music.js), the main script replaced by
  // the minified core.
  const edits = [
    { ...styleBlocks[0], text: "\n" + minStyle + "\n" },
    { start: mainBlock.start, end: mainBlock.end, text: "\n" + minCore },
    { start: qrBlock.tagStart, end: qrBlock.tagEnd, text: "" },
  ].sort((a, b) => b.start - a.start);
  let out = html;
  for (const e of edits) out = out.slice(0, e.start) + e.text + out.slice(e.end);

  const banner = "<!-- GENERATED from dashboard-src/index.html by dashboard-src/minify.js — do not edit this file directly. -->\n";
  const doctypeEnd = out.indexOf("\n") + 1;
  out = out.slice(0, doctypeEnd) + banner + out.slice(doctypeEnd);

  const partBanner = "/* GENERATED from dashboard-src/index.html by dashboard-src/minify.js — do not edit this file directly. */\n\"use strict\";\n";
  const partContents = {
    radar: partBanner + minParts.radar,
    radio: partBanner + minParts.radio,
    music: partBanner + minQr + minParts.music,
    settings: partBanner + minParts.settings,
    wizard: partBanner + minParts.wizard,
  };

  fs.writeFileSync(dstPath, out);
  console.log("minified core: " + core.length + " -> " + out.length + " bytes (page, incl. HTML/CSS) -> " + dstPath);
  for (const name of PART_NAMES) {
    const p = path.join(dstDir, "part-" + name + ".js");
    fs.writeFileSync(p, partContents[name]);
    console.log("part-" + name + ".js: " + partContents[name].length + " bytes -> " + p);
  }

  /* The first-run bootstrap page: on a genuine first run the
     WebView loads this instead of the full page. It carries the
     same minified stylesheet and ONLY the settings-flow markup
     (cover, prefecture popups, toast, panel, wizard —
     extracted verbatim from the same source body) plus the
     bootstrap script (the shared /*__BOOT__*\/ core fragments and
     the /*__BOOTONLY__*\/ tail), which loads the real settings
     and wizard parts from this same folder. No dash/music/radio/
     alarm/news screen DOM, no other parts, no core remainder is
     parsed before the panel can open. After setup is saved, the
     native side loads the full page (and never returns). */
  const headEnd = html.indexOf("</head>") + "</head>".length;
  let bootHead = html.slice(0, styleBlocks[0].start) + "\n" + minStyle + "\n" + html.slice(styleBlocks[0].end, headEnd);
  const bootBanner = "<!-- GENERATED from dashboard-src/index.html by dashboard-src/minify.js — do not edit this file directly. -->\n";
  const bootDoctypeEnd = bootHead.indexOf("\n") + 1;
  bootHead = bootHead.slice(0, bootDoctypeEnd) + bootBanner + bootHead.slice(bootDoctypeEnd);
  const bootHtml = bootHead + "\n<body>\n" +
    '<div id="viewport"><div id="stage">\n' +
    extractElement(html, "setupcover") + "\n" +
    '<div style="display:none"><button id="btn-radar" type="button"></button><button id="radar-close" type="button"></button></div>\n' +
    extractElement(html, "prefpop") + "\n" +
    extractElement(html, "toast") + "\n" +
    extractElement(html, "panel") + "\n" +
    extractElement(html, "wizard") + "\n" +
    "</div></div>\n" +
    "<script>\n\"use strict\";\n" + minBoot + "</script>\n</body>\n</html>\n";
  const bootPath = path.join(dstDir, "first-run.html");
  fs.writeFileSync(bootPath, bootHtml);
  console.log("first-run bootstrap: script " + boot.length + " -> " + minBoot.length + " bytes; page " + bootHtml.length + " bytes -> " + bootPath);
}

main();
