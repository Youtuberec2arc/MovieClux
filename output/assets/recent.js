/* HindiAnimestuff — Recently Watched (replaces the old Watchlist)
 *   window.HA_RECENT = { get(), record(entry), remove(key), clear(), label(entry) }
 *   entry = { k: "a" | "h", id, ep?, s?, ts }     k "a" = anime watch page, "h" = HD movie/series
 * Saved in localStorage; account.js syncs it to the logged-in account (Firestore users/{uid}.recent).
 * On anime watch pages it records automatically (opening the page + every episode change) — player.js is untouched.
 * On pages that have <div id="rwRow"> (home) it draws the "Continue watching" row.
 */
(function () {
  "use strict";
  var KEY = "ha_recent", MAX = 30;
  var ROOT = document.body.getAttribute("data-root") || "";

  function lsGet(k) { try { return localStorage.getItem(k); } catch (e) { return null; } }
  function lsSet(k, v) { try { localStorage.setItem(k, v); } catch (e) {} }
  function esc(s) { return String(s == null ? "" : s).replace(/[&<>"']/g, function (c) { return { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]; }); }
  function keyOf(e) { return e.k + ":" + e.id; }

  function get() {
    try {
      var a = JSON.parse(lsGet(KEY) || "[]");
      if (!Array.isArray(a)) return [];
      return a.filter(function (e) { return e && e.id && (e.k === "a" || e.k === "h"); }).sort(function (x, y) { return (y.ts || 0) - (x.ts || 0); });
    } catch (e) { return []; }
  }
  function save(list, fromCloud) {
    list = list.sort(function (x, y) { return (y.ts || 0) - (x.ts || 0); }).slice(0, MAX);
    lsSet(KEY, JSON.stringify(list));
    document.dispatchEvent(new CustomEvent("ha-recent-change", { detail: { list: list, fromCloud: !!fromCloud } }));
  }
  function record(entry) {
    if (!entry || !entry.id) return;
    var e = { k: entry.k === "h" ? "h" : "a", id: String(entry.id), ts: Date.now() };
    if (entry.ep != null && entry.ep !== "") e.ep = String(entry.ep);
    if (entry.s != null && entry.s !== "") e.s = String(entry.s);
    if (entry.l) e.l = String(entry.l);
    var list = get().filter(function (x) { return keyOf(x) !== keyOf(e); });
    list.unshift(e);
    save(list, false);
  }
  function remove(key) { save(get().filter(function (x) { return keyOf(x) !== key; }), false); }
  function clear() { save([], false); }
  // cloud merge: newest timestamp per title wins
  function merge(cloud) {
    var map = {};
    get().concat(Array.isArray(cloud) ? cloud : []).forEach(function (e) {
      if (!e || !e.id) return;
      var k = keyOf(e);
      if (!map[k] || (e.ts || 0) > (map[k].ts || 0)) map[k] = e;
    });
    var list = Object.keys(map).map(function (k) { return map[k]; });
    save(list, true);
    return get();
  }

  /* ---------- catalog lookups (anime: SITE_ITEMS, HD: HD_ITEMS) ---------- */
  function lookup(e) {
    var src = e.k === "h" ? (window.HD_ITEMS || []) : (window.SITE_ITEMS || []);
    for (var i = src.length - 1; i >= 0; i--) if (src[i].id === e.id) return src[i];   // last duplicate wins (same rule as the site)
    return null;
  }
  function href(e) {
    if (e.k === "h") {
      var q = [];
      if (e.s) q.push("s=" + encodeURIComponent(e.s));
      if (e.ep) q.push("e=" + encodeURIComponent(e.ep));
      if (e.l) q.push("l=" + encodeURIComponent(e.l));
      return ROOT + "hd/" + encodeURIComponent(e.id) + ".html" + (q.length ? "?" + q.join("&") : "");
    }
    return ROOT + "watch/" + encodeURIComponent(e.id) + ".html" + (e.ep ? "?ep=" + encodeURIComponent(e.ep) : "");
  }
  function label(e) {
    if (e.k === "h") return e.s ? "S" + e.s + (e.ep ? " · E" + e.ep : "") : "Continue";
    return e.ep && e.ep !== "main" ? "EP " + e.ep : "Continue";
  }
  function poster(p) { return /^https?:\/\//.test(p) ? p : ROOT + p; }
  function cardHtml(e, it, withX) {
    var meta = e.k === "h" ? ((it.type || "") + (it.year ? " · " + it.year : "")) : ((it.type || "") + (it.season ? " · " + it.season : ""));
    return '<div class="card" data-id="' + esc(e.id) + '">' +
      '<a class="card-link" href="' + esc(href(e)) + '"><div class="thumb-wrap">' +
        '<img src="' + esc(poster(it.poster)) + '" alt="' + esc(it.title) + '" loading="lazy">' +
        '<div class="thumb-scrim"></div>' +
        (e.k === "h" ? '<div class="hd-badge">HD</div>' : '') +
        '<div class="rw-chip">' + esc(label(e)) + '</div>' +
      '</div><div class="info"><div class="title">' + esc(it.title) + '</div><div class="meta">' + esc(meta) + '</div></div></a>' +
      (withX ? '<button class="rw-x" data-rw-key="' + esc(e.k + ":" + e.id) + '" aria-label="Remove" title="Remove">&times;</button>' : '') +
    '</div>';
  }
  window.HA_RECENT = { get: get, record: record, remove: remove, clear: clear, merge: merge, lookup: lookup, href: href, label: label, cardHtml: cardHtml };

  /* ---------- auto-record on anime watch pages (no change to player.js) ---------- */
  function boot() {
    var cfg = window.PLAYER_CFG;
    if (cfg && cfg.sid) {
      var nowEp = document.getElementById("wpNowEp");
      var last = null;
      var snap = function () {
        var q = /[?&]ep=([^&]+)/.exec(location.search);
        var ep = q ? decodeURIComponent(q[1]) : (lsGet("wp:last:" + cfg.sid) || (cfg.eps && cfg.eps[0] && cfg.eps[0].key) || "");
        if (ep !== last) { last = ep; record({ k: "a", id: cfg.sid, ep: ep }); }
      };
      snap();
      if (nowEp && window.MutationObserver) new MutationObserver(function () { setTimeout(snap, 50); }).observe(nowEp, { childList: true, characterData: true, subtree: true });
      window.addEventListener("beforeunload", snap);
    }
    drawRow();
  }

  /* ---------- home: "Continue watching" row ---------- */
  function drawRow() {
    var row = document.getElementById("rwRow");
    if (!row) return;
    var list = get().filter(function (e) { return lookup(e); }).slice(0, 12);
    if (!list.length) { row.hidden = true; return; }
    row.hidden = false;
    row.querySelector(".rw-scroller").innerHTML = list.map(function (e) { return cardHtml(e, lookup(e), false); }).join("");
  }
  document.addEventListener("ha-recent-change", drawRow);
  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", boot); else boot();
})();
