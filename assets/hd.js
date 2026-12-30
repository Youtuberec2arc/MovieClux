/* HindiAnimestuff — HD Movies & Series hub (hd.html): search + type tabs + genre chips + sort + pagination.
 * Data: window.HD_ITEMS (assets/hd-data.js). URL driven:  hd.html?type=movies|series&genre=Action&s=<text>&sort=new|rating|az&page=2
 */
(function () {
  "use strict";
  var ALL = window.HD_ITEMS || [];
  var grid = document.getElementById("hdGrid"), pager = document.getElementById("hdPager"), emptyEl = document.getElementById("hdEmpty");
  var countEl = document.getElementById("hdCount"), qIn = document.getElementById("hdQ"), chipsEl = document.getElementById("hdGenres");
  var sortEl = document.getElementById("hdSort"), tabsEl = document.getElementById("hdTabs");
  if (!grid) return;
  var PER = parseInt(grid.getAttribute("data-per"), 10) || 24;
  var ROOT = document.body.getAttribute("data-root") || "";

  function esc(s) { return String(s == null ? "" : s).replace(/[&<>"']/g, function (c) { return { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]; }); }
  function norm(s) { return String(s || "").toLowerCase().normalize("NFKD").replace(/[\u0300-\u036f]/g, "").replace(/[^a-z0-9]+/g, " ").trim(); }
  function qs() { var o = {}; location.search.replace(/^\?/, "").split("&").forEach(function (p) { var kv = p.split("="); if (kv[0]) o[kv[0]] = decodeURIComponent((kv[1] || "").replace(/\+/g, " ")); }); return o; }
  var state = (function () { var q = qs(); return { type: q.type || "", genre: q.genre || "", s: q.s || "", sort: q.sort || "new", page: Math.max(1, parseInt(q.page, 10) || 1) }; })();

  // newest first = last scraped first (data keeps scrape order)
  var items = ALL.map(function (it, i) { it._i = i; it._n = norm(it.title + " " + (it.year || "") + " " + (it.genres || []).join(" ") + " " + (it.industry || []).join(" ")); return it; });

  function filtered() {
    var t = norm(state.s);
    var list = items.filter(function (it) {
      if (state.type && it.category !== state.type) return false;
      if (state.genre && (it.genres || []).concat(it.industry || []).indexOf(state.genre) === -1) return false;
      if (t && it._n.indexOf(t) === -1) return false;
      return true;
    });
    if (state.sort === "rating") list.sort(function (a, b) { return (parseFloat(b.rating) || 0) - (parseFloat(a.rating) || 0); });
    else if (state.sort === "az") list.sort(function (a, b) { return a.title.localeCompare(b.title); });
    else list.sort(function (a, b) { return b._i - a._i; });
    return list;
  }

  function card(it) {
    return '<div class="card" data-id="' + esc(it.id) + '"><a class="card-link" href="' + ROOT + 'hd/' + esc(it.id) + '.html">' +
      '<div class="thumb-wrap"><img src="' + esc(it.poster) + '" alt="' + esc(it.title) + '" loading="lazy" onerror="this.src=\'' + ROOT + 'assets/logo.svg\'">' +
      '<div class="thumb-scrim"></div>' +
      '<div class="hd-badge">' + (it.category === "series" ? "Series" : "HD") + '</div>' +
      (it.rating ? '<div class="hd-rate">&#9733; ' + esc(it.rating) + '</div>' : '') +
      '</div><div class="info"><div class="title">' + esc(it.title) + '</div>' +
      '<div class="meta">' + esc(it.type || "") + (it.year ? " · " + esc(it.year) : "") + '</div></div></a></div>';
  }

  function url() {
    var p = [];
    if (state.type) p.push("type=" + state.type);
    if (state.genre) p.push("genre=" + encodeURIComponent(state.genre));
    if (state.s) p.push("s=" + encodeURIComponent(state.s));
    if (state.sort !== "new") p.push("sort=" + state.sort);
    if (state.page > 1) p.push("page=" + state.page);
    return location.pathname + (p.length ? "?" + p.join("&") : "");
  }
  function go(push) { try { history[push ? "pushState" : "replaceState"](null, "", url()); } catch (e) {} render(); }

  function pagerHtml(total) {
    var pages = Math.ceil(total / PER); if (pages <= 1) return "";
    var cur = state.page, h = '<button data-p="' + (cur - 1) + '"' + (cur <= 1 ? " disabled" : "") + '>&lsaquo;</button>';
    var from = Math.max(1, cur - 2), to = Math.min(pages, cur + 2);
    if (from > 1) h += '<button data-p="1">1</button>' + (from > 2 ? "<button disabled>…</button>" : "");
    for (var i = from; i <= to; i++) h += '<button data-p="' + i + '"' + (i === cur ? ' class="is-active"' : "") + ">" + i + "</button>";
    if (to < pages) h += (to < pages - 1 ? "<button disabled>…</button>" : "") + '<button data-p="' + pages + '">' + pages + "</button>";
    return h + '<button data-p="' + (cur + 1) + '"' + (cur >= pages ? " disabled" : "") + '>&rsaquo;</button>';
  }

  function genreChips() {
    if (!chipsEl) return;
    var cnt = {};
    items.forEach(function (it) { (it.genres || []).concat(it.industry || []).forEach(function (g) { cnt[g] = (cnt[g] || 0) + 1; }); });
    var names = Object.keys(cnt).sort(function (a, b) { return cnt[b] - cnt[a]; }).slice(0, 30);
    chipsEl.innerHTML = '<button class="hd-chip' + (state.genre ? "" : " is-active") + '" data-g="">All</button>' +
      names.map(function (g) { return '<button class="hd-chip' + (state.genre === g ? " is-active" : "") + '" data-g="' + esc(g) + '">' + esc(g) + "</button>"; }).join("");
  }

  function render() {
    var list = filtered(), total = list.length, pages = Math.max(1, Math.ceil(total / PER));
    if (state.page > pages) state.page = pages;
    var slice = list.slice((state.page - 1) * PER, state.page * PER);
    grid.innerHTML = slice.map(card).join("");
    emptyEl.hidden = total > 0;
    if (countEl) countEl.textContent = total + " title" + (total === 1 ? "" : "s");
    if (pager) pager.innerHTML = pagerHtml(total);
    if (qIn && qIn.value !== state.s) qIn.value = state.s;
    if (sortEl) sortEl.value = state.sort;
    if (tabsEl) tabsEl.querySelectorAll("[data-t]").forEach(function (b) { b.classList.toggle("is-active", b.getAttribute("data-t") === state.type); });
    genreChips();
  }

  var tm = null;
  if (qIn) qIn.addEventListener("input", function () { clearTimeout(tm); tm = setTimeout(function () { state.s = qIn.value.trim(); state.page = 1; go(false); }, 180); });
  if (sortEl) sortEl.addEventListener("change", function () { state.sort = sortEl.value; state.page = 1; go(true); });
  if (tabsEl) tabsEl.addEventListener("click", function (e) { var b = e.target.closest("[data-t]"); if (!b) return; state.type = b.getAttribute("data-t"); state.page = 1; go(true); });
  if (chipsEl) chipsEl.addEventListener("click", function (e) { var b = e.target.closest("[data-g]"); if (!b) return; state.genre = b.getAttribute("data-g"); state.page = 1; go(true); });
  if (pager) pager.addEventListener("click", function (e) { var b = e.target.closest("[data-p]"); if (!b || b.disabled) return; state.page = parseInt(b.getAttribute("data-p"), 10); go(true); window.scrollTo({ top: 0, behavior: "smooth" }); });
  window.addEventListener("popstate", function () { var q = qs(); state = { type: q.type || "", genre: q.genre || "", s: q.s || "", sort: q.sort || "new", page: Math.max(1, parseInt(q.page, 10) || 1) }; render(); });
  render();
})();
