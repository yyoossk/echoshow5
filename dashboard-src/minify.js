#!/usr/bin/env node
/*
 * Dashboard page minifier (round-4 lightweighting).
 *
 *   node dashboard-src/minify.js [src.html] [dst.html]
 *
 * Reads the readable page source (dashboard-src/index.html), minifies
 * its <style> and <script> blocks in place, and writes the shipped
 * asset (app/src/main/assets/dashboard/index.html). The HTML structure
 * itself is untouched.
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
 * Safety net: after minifying, the output is re-tokenized and the
 * token stream must equal the source's token stream exactly (types
 * and values, ignoring whitespace and comments). If it doesn't, the
 * build FAILS and nothing is written — a minifier bug can never
 * silently ship a changed page.
 *
 * The CSS minifier strips comments and collapses whitespace, removing
 * spaces only around { } : ; , (never inside calc(), strings or
 * url(), where spaces can be significant).
 */
"use strict";
const fs = require("fs");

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

function verifyJs(src, minified) {
  const a = tokenize(src), b = tokenize(minified);
  if (a.length !== b.length) return "token count " + a.length + " vs " + b.length;
  for (let k = 0; k < a.length; k++) {
    if (a[k].t !== b[k].t || a[k].v !== b[k].v) {
      return "token " + k + ": " + a[k].t + " " + JSON.stringify(a[k].v.slice(0, 60)) +
        " vs " + b[k].t + " " + JSON.stringify(b[k].v.slice(0, 60));
    }
  }
  return null;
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
    blocks.push({ start: s + open.length, end: e });
    pos = e + close.length;
  }
  return blocks;
}

function main() {
  const srcPath = process.argv[2] || "dashboard-src/index.html";
  const dstPath = process.argv[3] || "app/src/main/assets/dashboard/index.html";
  const html = fs.readFileSync(srcPath, "utf8");

  const styleBlocks = extractBlocks(html, "style");
  const scriptBlocks = extractBlocks(html, "script");
  if (styleBlocks.length !== 1) throw new Error("expected 1 style block, got " + styleBlocks.length);
  if (scriptBlocks.length < 1) throw new Error("no script blocks found");

  // Verify every script block before touching anything.
  const minScripts = scriptBlocks.map((b) => {
    const src = html.slice(b.start, b.end);
    const min = minifyJs(src);
    const err = verifyJs(src, min);
    if (err) throw new Error("JS token verification failed: " + err);
    return min;
  });
  const minStyle = minifyCss(html.slice(styleBlocks[0].start, styleBlocks[0].end));

  // Rebuild from the end backwards so offsets stay valid.
  const edits = [
    { ...styleBlocks[0], text: "\n" + minStyle + "\n" },
    ...scriptBlocks.map((b, k) => ({ ...b, text: "\n" + minScripts[k] })),
  ].sort((a, b) => b.start - a.start);
  let out = html;
  for (const e of edits) out = out.slice(0, e.start) + e.text + out.slice(e.end);

  const banner = "<!-- GENERATED from dashboard-src/index.html by dashboard-src/minify.js — do not edit this file directly. -->\n";
  const doctypeEnd = out.indexOf("\n") + 1;
  out = out.slice(0, doctypeEnd) + banner + out.slice(doctypeEnd);

  fs.writeFileSync(dstPath, out);
  const pct = Math.round((1 - out.length / html.length) * 100);
  console.log("minified: " + html.length + " -> " + out.length + " bytes (-" + pct + "%) -> " + dstPath);
}

main();
