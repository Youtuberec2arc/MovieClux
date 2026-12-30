#!/usr/bin/env node
/**
 * HindiAnimestuff - "Recently Upload" poster + Telegram poster (ongoing episodes)
 * ---------------------------------------------------------------------------
 * - The poster is your own artwork (banner-assets/template.png) with the list rows
 *   drawn on top, so it always looks exactly like the design - no time shown.
 * - AUTO mode reads data.json, finds ONGOING anime that got new episodes since the
 *   last post, makes the poster(s) and posts them to the channel.
 *
 * Needs:  node (v18+)  +  ImageMagick     ->  pkg install nodejs imagemagick
 *
 * Token (never hard-code it, never commit it):
 *   export BOT_TOKEN="123456:ABC..."          OR   telegram_config.json  {"bot_token":"..."}
 *
 * USAGE
 *   node generate-upload-banner.js --auto --post     # new episodes of ongoing anime -> channel
 *   node generate-upload-banner.js --auto            # preview only (poster saved, nothing sent)
 *   node generate-upload-banner.js --init            # mark everything currently on the site as "already posted"
 *   node generate-upload-banner.js --item "Overgeared|S01 · E08" --item "Naruto|S02 · E10" [--post]
 *   options: --data data.json  --channel @HindiDubAnimes4u  --out file.png  --caption "text"
 */
"use strict";
const fs = require("fs");
const path = require("path");
const { spawnSync } = require("child_process");

// ================================ CONFIG ================================
const ROOT = __dirname;
const ASSETS = path.join(ROOT, "banner-assets");
const TEMPLATE = path.join(ASSETS, "template.png");          // your poster, list area left empty
const FONT_TITLE = path.join(ASSETS, "fonts", "InstrumentSans-BoldItalic.ttf");
const FONT_PILL = path.join(ASSETS, "fonts", "Poppins-Medium.ttf");
const OUT_DIR = path.join(ROOT, "banner-output");
const STATE_FILE = path.join(ROOT, "posted_episodes.json");

const DEFAULT_CHANNEL = "@HindiDubAnimes4u";             // https://t.me/HindiDubAnimes4u
const SITE = "https://hindianimestuff.web.app";
const APK_URL = "https://latest-version.updateapk.workers.dev/";
const JOIN_URL = "https://t.me/LatestHindidubanimes";
const HANDLE = "@HindiAnimestuff";

// layout of the 1672x941 poster (measured from the design)
const ROW = { x: 62, w: 871, h: 68, pitch: 80, y0: 375, max: 5 };
const TITLE = { size: 33, x: 36, squeeze: 92, color: "#161616" };   // squeeze = text width % (condensed look)
const PILL = { w: 126, h: 38, right: 14, size: 21, bg: "#E4E4E6", color: "#333333" };
const CARD = { bg: "#F4F4F4", border: "#E2E2E2", bar: "#E11D1D" };
// =========================================================================

function die(msg) { console.error("ERROR: " + msg); process.exit(1); }
function sleep(ms) { return new Promise((r) => setTimeout(r, ms)); }
const esc = (s) => String(s).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");

/* ------------------------------ ImageMagick ------------------------------ */
let IM = null;
function im(args) {
  if (!IM) {
    for (const c of ["magick", "convert"]) {
      const r = spawnSync(c, ["-version"], { encoding: "utf8" });
      if (r.status === 0 && /ImageMagick/i.test(r.stdout)) { IM = c; break; }
    }
    if (!IM) die("ImageMagick not found.  Termux: pkg install imagemagick");
  }
  const r = spawnSync(IM, args, { encoding: "utf8", maxBuffer: 64 * 1024 * 1024 });
  if (r.status !== 0) die("ImageMagick failed: " + (r.stderr || "").trim().slice(0, 400));
  return r.stdout;
}
const label = (t) => "label:" + (t[0] === "@" ? "\\" + t : t).replace(/%/g, "%%");
function measure(font, size, text) {
  const out = im(["-font", font, "-pointsize", String(size), label(text), "-format", "%w %h", "info:"]).trim().split(" ");
  return { w: parseInt(out[0], 10), h: parseInt(out[1], 10) };
}
function fit(font, size, squeeze, text, maxW) {
  const wOf = (t) => measure(font, size, t).w * squeeze / 100;
  if (wOf(text) <= maxW) return text;
  let lo = 1, hi = text.length;
  while (lo < hi) {                       // longest prefix that still fits with the ellipsis
    const mid = Math.ceil((lo + hi) / 2);
    if (wOf(text.slice(0, mid).trim() + "...") <= maxW) lo = mid; else hi = mid - 1;
  }
  return text.slice(0, lo).trim() + "...";
}

/* ------------------------------ poster ------------------------------ */
function renderPoster(items, outfile) {
  if (!fs.existsSync(TEMPLATE)) die("missing " + TEMPLATE);
  fs.mkdirSync(path.dirname(outfile), { recursive: true });
  const args = [TEMPLATE];
  items.slice(0, ROW.max).forEach((it, i) => {
    const x = ROW.x, y = ROW.y0 + i * ROW.pitch, w = ROW.w, h = ROW.h;
    const pillX = x + w - PILL.right - PILL.w, pillY = y + Math.round((h - PILL.h) / 2);
    const title = fit(FONT_TITLE, TITLE.size, TITLE.squeeze, it.title, pillX - (x + TITLE.x) - 26);
    const tm = measure(FONT_TITLE, TITLE.size, title);
    const ep = it.ep || "";
    args.push(
      // card + red edge
      "-stroke", CARD.border, "-strokewidth", "1.5", "-fill", CARD.bg,
      "-draw", `roundrectangle ${x},${y} ${x + w},${y + h} 14,14`,
      "-stroke", "none", "-fill", CARD.bar,
      "-draw", `roundrectangle ${x},${y} ${x + 10},${y + h} 5,5`,
      // title
      "(", "-background", "none", "-fill", TITLE.color, "-font", FONT_TITLE, "-pointsize", String(TITLE.size), label(title),
      "-resize", `${TITLE.squeeze}%x100%`, ")",
      "-geometry", `+${x + TITLE.x}+${y + Math.round((h - tm.h) / 2)}`, "-composite"
    );
    if (ep) {
      const pm = measure(FONT_PILL, PILL.size, ep);
      args.push(
        "-fill", PILL.bg, "-draw", `roundrectangle ${pillX},${pillY} ${pillX + PILL.w},${pillY + PILL.h} 19,19`,
        "(", "-background", "none", "-fill", PILL.color, "-font", FONT_PILL, "-pointsize", String(PILL.size), label(ep), ")",
        "-geometry", `+${pillX + Math.round((PILL.w - pm.w) / 2)}+${pillY + Math.round((PILL.h - pm.h) / 2)}`, "-composite"
      );
    }
  });
  args.push(outfile);
  im(args);
  return outfile;
}

/* ------------------------------ data helpers ------------------------------ */
function isOngoing(it) {                  // same rule as generate.py -> is_ongoing()
  if (it.ongoing_manual === true) return !!it.ongoing;
  if (it.category !== "anime" || String(it.type || "").toLowerCase() === "movie") return false;
  const keys = Object.keys(it.episode_links || {});
  if (!keys.length) return false;
  const nums = keys.map((k) => parseInt(k.replace(/\D/g, "") || "0", 10));
  if (Math.min.apply(null, nums) > 1) return false;
  const total = parseInt(String(it.episodes == null ? "" : it.episodes).trim(), 10);
  if (!isNaN(total) && total > 0) return total > keys.length;
  return it.total_unknown === true;       // "4/?" - total not announced yet
}
function epNums(it) {
  return Object.keys(it.episode_links || {}).map((k) => parseInt(k.replace(/\D/g, "") || "0", 10)).filter((n) => n > 0).sort((a, b) => a - b);
}
const p2 = (n) => String(n).padStart(2, "0");
function seasonTag(it) { const m = String(it.season || "").match(/(\d+)/); return m ? "S" + p2(m[1]) : ""; }
function epLabel(it, nums) {
  const s = seasonTag(it);
  let e;
  if (nums.length === 1) e = "E" + p2(nums[0]);
  else if (nums[nums.length - 1] - nums[0] === nums.length - 1) e = "E" + p2(nums[0]) + "\u2013E" + p2(nums[nums.length - 1]);
  else e = nums.slice(-3).map((n) => "E" + p2(n)).join(", ");
  return s ? s + " \u2022 " + e : e;
}
function loadData(file) {
  if (!fs.existsSync(file)) die("data file not found: " + file);
  const items = JSON.parse(fs.readFileSync(file, "utf8")).items || [];
  const byId = new Map();
  for (const it of items) byId.set(it.id, it);          // last duplicate wins, like the site
  return [...byId.values()];
}
function loadState() { try { return JSON.parse(fs.readFileSync(STATE_FILE, "utf8")); } catch (e) { return null; } }
function saveState(s) { fs.writeFileSync(STATE_FILE, JSON.stringify(s, null, 1)); }
function snapshot(items) {
  const st = { created: new Date().toISOString(), items: {} };
  for (const it of items) {
    const n = epNums(it);
    if (it.category === "anime" && n.length) st.items[it.id] = { max: n[n.length - 1], ongoing: isOngoing(it) };
  }
  return st;
}

/* new episodes of ongoing anime since the last post */
function findUpdates(items, state) {
  const out = [];
  for (const it of items) {
    if (it.category !== "anime") continue;
    const nums = epNums(it); if (!nums.length) continue;
    const max = nums[nums.length - 1];
    const prev = state.items[it.id] || { max: 0, ongoing: false };
    if (max <= prev.max) continue;
    const nowOngoing = isOngoing(it);
    state.items[it.id] = { max, ongoing: nowOngoing, _new: true };
    if (!nowOngoing && !prev.ongoing) continue;          // finished long ago / bulk upload: not an "ongoing" post
    const fresh = nums.filter((n) => n > prev.max);
    out.push({ id: it.id, title: it.title, ep: epLabel(it, fresh), ongoing: nowOngoing, finished: !nowOngoing && prev.ongoing });
  }
  return out;
}

/* ------------------------------ Telegram post ------------------------------ */
function getToken() {
  if (process.env.BOT_TOKEN) return process.env.BOT_TOKEN.trim();
  try { return String(JSON.parse(fs.readFileSync(path.join(ROOT, "telegram_config.json"), "utf8")).bot_token || "").trim(); } catch (e) { return ""; }
}
function buildCaption(batch) {
  const line = "\u25C6\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u25C6";
  const rows = batch.map((u) =>
    "\uD83D\uDCFA <b>" + esc(u.title) + "</b>\n    \u21B3 <b>" + esc(u.ep) + "</b>  " + (u.finished ? "\u2705 <i>Completed</i>" : "\uD83D\uDFE2 <i>Ongoing</i>")
  ).join("\n\n");
  return "\uD83D\uDD25 <b>NEW EPISODES ADDED</b> \uD83D\uDD25\n<i>Hindi Dubbed \u2022 Fresh Upload</i>\n\n" + line + "\n" + rows + "\n" + line +
    "\n\n\u26A1 <b>480p \u2022 720p \u2022 1080p</b> \u2014 fast download + watch online\n<blockquote>POWERED BY " + HANDLE + "</blockquote>";
}
function buildMarkup(batch) {
  const kb = batch.map((u) => [{ text: "\u25B6 " + u.title.slice(0, 28) + " \u2022 " + u.ep.replace(/^.*\u2022\s*/, ""), url: SITE + "/pages/" + u.id + ".html" }]);
  kb.push([{ text: "\uD83D\uDCF1 Get App", url: APK_URL }, { text: "\uD83C\uDF10 Website", url: SITE + "/" }]);
  kb.push([{ text: "\uD83D\uDCE2 Join Channel", url: JOIN_URL }]);
  return { inline_keyboard: kb };
}
async function postPhoto(token, chat, file, caption, markup) {
  const fd = new FormData();
  fd.append("chat_id", chat); fd.append("parse_mode", "HTML"); fd.append("caption", caption.slice(0, 1020));
  fd.append("reply_markup", JSON.stringify(markup));
  fd.append("photo", new Blob([fs.readFileSync(file)], { type: "image/png" }), "banner.png");
  const r = await fetch("https://api.telegram.org/bot" + token + "/sendPhoto", { method: "POST", body: fd });
  const j = await r.json().catch(() => ({}));
  if (!j.ok) throw new Error("Telegram: " + (j.description || r.status));
  return j.result.message_id;
}

/* ------------------------------ main ------------------------------ */
function parseArgs() {
  const a = process.argv.slice(2), o = { items: [], auto: false, post: false, init: false, data: path.join(ROOT, "data.json"), channel: null, out: null, caption: null, help: false };
  for (let i = 0; i < a.length; i++) {
    const k = a[i];
    if (k === "-h" || k === "--help") o.help = true;
    else if (k === "--auto") o.auto = true;
    else if (k === "--post") o.post = true;
    else if (k === "--init") o.init = true;
    else if (k === "--data") o.data = path.resolve(a[++i]);
    else if (k === "--channel") o.channel = a[++i];
    else if (k === "--out") o.out = a[++i];
    else if (k === "--caption") o.caption = a[++i];
    else if (k === "--item") {
      const p = String(a[++i] || "").split("|").map((s) => s.trim());
      // new format: TITLE|EP   (old TIME|TITLE|EP is still accepted - the time is simply ignored)
      if (p.length >= 3) o.items.push({ title: p[1], ep: p[2] }); else if (p.length === 2) o.items.push({ title: p[0], ep: p[1] });
    }
  }
  return o;
}

async function main() {
  const o = parseArgs();
  if (o.help || (!o.auto && !o.init && !o.items.length)) { console.log(fs.readFileSync(__filename, "utf8").split("*/")[0].replace(/^[\s\S]*?\/\*\*/, "").replace(/^ \* ?/gm, "")); return; }
  const channel = o.channel || process.env.CHANNEL || DEFAULT_CHANNEL;

  let updates = [], state = null;
  if (o.init) {
    saveState(snapshot(loadData(o.data)));
    console.log("OK: current episodes marked as already posted (" + STATE_FILE + ").");
    return;
  }
  if (o.auto) {
    const items = loadData(o.data);
    state = loadState();
    if (!state) {
      saveState(snapshot(items));
      console.log("First run: saved the current episodes as the starting point (nothing posted).\nFrom now on only NEW episodes of ongoing anime are posted.");
      return;
    }
    updates = findUpdates(items, state);
    if (!updates.length) { saveState(state); console.log("No new ongoing episodes."); return; }
  } else {
    updates = o.items.map((u) => ({ id: "", title: u.title, ep: u.ep, ongoing: true }));
  }

  const stamp = new Date().toISOString().replace(/[:.]/g, "-").slice(0, 19);
  const batches = [];
  for (let i = 0; i < updates.length; i += ROW.max) batches.push(updates.slice(i, i + ROW.max));
  const token = o.post ? getToken() : "";
  if (o.post && !token) die('no bot token. Run:  export BOT_TOKEN="123456:ABC..."   (or telegram_config.json)');

  let posted = 0;
  for (let b = 0; b < batches.length; b++) {
    const batch = batches[b];
    const file = o.out && batches.length === 1 ? path.resolve(o.out) : path.join(OUT_DIR, "recently-upload-" + stamp + (batches.length > 1 ? "-" + (b + 1) : "") + ".png");
    renderPoster(batch, file);
    console.log("Poster:", file, "(" + batch.map((u) => u.title + " " + u.ep).join(" | ") + ")");
    if (!o.post) console.log("\n--- caption preview ---\n" + (o.caption || buildCaption(batch)).replace(/<[^>]+>/g, "") + "\n-----------------------\n");
    if (o.post) {
      const id = await postPhoto(token, channel, file, o.caption || buildCaption(batch), buildMarkup(batch.filter((u) => u.id).length ? batch.filter((u) => u.id) : []));
      console.log("Posted to " + channel + " (message " + id + ")");
      posted++;
      if (b < batches.length - 1) await sleep(3000);
    }
  }
  if (o.auto) {                      // remember what was posted only when it really was posted
    if (o.post && posted === batches.length) { for (const k in state.items) delete state.items[k]._new; saveState(state); }
    else console.log("Preview only - nothing marked as posted. Add --post to send.");
  }
}
main().catch((e) => die(e.message));
