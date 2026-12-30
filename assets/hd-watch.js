/* HindiAnimestuff — HD movie / series page.
 *
 * The video is an embedded player (iframe). Its OWN buttons (Season / Episode / Language, shown at the top of the
 * player) always work, because they run inside the player.
 * Buttons drawn by this page (always safe):  Fullscreen · Reload · Wide · Lights off
 * Language / Season / Episode chips OUTSIDE the player only appear when HD_CONTROLS = "params" (generate.py) —
 * i.e. after you have confirmed that the player understands URL parameters. Use  hd/<id>.html?debug=1  to test that.
 *
 *   window.HD_CFG = { id, title, type, embed, imdb, controls:"off"|"params", seasons:[{n,episodes}], audios:[..],
 *                     tvParams:"season={s}&episode={e}", langParam:"lang" }
 */
(function () {
  "use strict";
  var cfg = window.HD_CFG;
  if (!cfg || !cfg.embed) return;
  var $ = function (id) { return document.getElementById(id); };
  var frameBox = $("hdFrameBox"), start = $("hdStart"), label = $("hdStartLabel"), nowEl = $("hdNowEp");
  var seasonRow = $("hdSeasonRow"), epBox = $("hdEpBox"), langRow = $("hdLangRow");
  var btnPrev = $("hdPrev"), btnNext = $("hdNext");
  var btnFull = $("hdFull"), btnReload = $("hdReload"), btnWide = $("hdWide"), btnLights = $("hdLights"), dim = $("hdDim");

  function lsGet(k) { try { return localStorage.getItem(k); } catch (e) { return null; } }
  function lsSet(k, v) { try { localStorage.setItem(k, v); } catch (e) {} }

  var params = cfg.controls === "params";
  var seasons = params ? (cfg.seasons || []).filter(function (s) { return s && s.n > 0; }) : [];
  var audios = params ? (cfg.audios || []).filter(Boolean) : [];
  var isSeries = cfg.type === "TV Series";
  var useEps = params && isSeries && seasons.length > 0;

  var st = { s: useEps ? seasons[0].n : 0, e: 1, l: audios[0] || "", started: false, override: "" };
  var q = {};
  location.search.replace(/^\?/, "").split("&").forEach(function (p) { var kv = p.split("="); if (kv[0]) q[kv[0]] = decodeURIComponent(kv[1] || ""); });
  var saved = {};
  try { saved = JSON.parse(lsGet("hd:last:" + cfg.id) || "{}"); } catch (e) {}
  function pick(v, d) { return v !== undefined && v !== "" ? v : d; }
  if (useEps) {
    var sn = parseInt(pick(q.s, saved.s), 10), en = parseInt(pick(q.e, saved.e), 10);
    if (seasons.some(function (x) { return x.n === sn; })) st.s = sn;
    if (en > 0) st.e = en;
  }
  var ln = pick(q.l, saved.l);
  if (ln && audios.indexOf(ln) > -1) st.l = ln;

  function seasonInfo() { return seasons.filter(function (x) { return x.n === st.s; })[0] || { n: st.s, episodes: 0 }; }
  function seasonIdx() { for (var i = 0; i < seasons.length; i++) if (seasons[i].n === st.s) return i; return 0; }

  /* tvParams styles:  "season={s}&episode={e}" -> ?query     "/{s}/{e}" -> path appended     "#s={s}&e={e}" -> hash */
  function withParams(base, pattern, s, e) {
    var t = String(pattern).replace("{s}", s).replace("{e}", e);
    if (t.charAt(0) === "/") return base.replace(/\/+$/, "") + t;
    if (t.charAt(0) === "#") return base + t;
    return base + (base.indexOf("?") > -1 ? "&" : "?") + t;
  }
  function buildUrl() {
    if (st.override) return st.override;
    var u = cfg.embed;
    if (useEps) u = withParams(u, cfg.tvParams || "season={s}&episode={e}", st.s, st.e);
    if (audios.length > 1 && cfg.langParam && st.l) u += (u.indexOf("?") > -1 ? "&" : "?") + cfg.langParam + "=" + encodeURIComponent(st.l);
    return u;
  }

  function persist() {
    if (!params) { if (window.HA_RECENT) window.HA_RECENT.record({ k: "h", id: cfg.id }); return; }
    lsSet("hd:last:" + cfg.id, JSON.stringify({ s: st.s, e: st.e, l: st.l }));
    try {
      var qs = [];
      if (useEps) { qs.push("s=" + st.s); qs.push("e=" + st.e); }
      if (audios.length > 1 && st.l) qs.push("l=" + encodeURIComponent(st.l));
      history.replaceState(null, "", qs.length ? "?" + qs.join("&") : location.pathname);
    } catch (e) {}
    if (window.HA_RECENT) window.HA_RECENT.record({ k: "h", id: cfg.id, s: useEps ? st.s : "", ep: useEps ? st.e : "", l: audios.length > 1 ? st.l : "" });
  }

  /* ---------- play ---------- */
  function play() {
    var f = frameBox.querySelector("iframe");
    if (!f) {
      f = document.createElement("iframe");
      f.setAttribute("allowfullscreen", "");
      f.setAttribute("allow", "autoplay; fullscreen; picture-in-picture; encrypted-media");
      f.setAttribute("referrerpolicy", "origin");
      f.title = cfg.title;
      frameBox.appendChild(f);
    }
    f.src = buildUrl();
    if (start) start.hidden = true;
    st.started = true;
    persist();
    var dbg = $("hdDbgUrl"); if (dbg) dbg.textContent = f.src;
  }
  if (start) {
    start.addEventListener("click", play);
    start.addEventListener("keydown", function (e) { if (e.key === "Enter" || e.key === " ") { e.preventDefault(); play(); } });
  }

  /* ---------- buttons that always work ---------- */
  function inFs() { return document.fullscreenElement || document.webkitFullscreenElement; }
  function fakeFs(on) {
    frameBox.classList.toggle("hd-fakefs", on);
    document.body.classList.toggle("hd-noscroll", on);
    var x = $("hdFsExit"); if (x) x.hidden = !on;
  }
  if (btnFull) btnFull.addEventListener("click", function () {
    if (!st.started) play();
    if (frameBox.classList.contains("hd-fakefs")) return fakeFs(false);
    if (inFs()) { (document.exitFullscreen || document.webkitExitFullscreen).call(document); return; }
    var req = frameBox.requestFullscreen || frameBox.webkitRequestFullscreen;
    if (req) { try { var r = req.call(frameBox); if (r && r.catch) r.catch(function () { fakeFs(true); }); return; } catch (e) {} }
    fakeFs(true);                                     // browsers without the Fullscreen API (older iPhone Safari)
  });
  var fsx = $("hdFsExit"); if (fsx) fsx.addEventListener("click", function () { fakeFs(false); });
  if (btnReload) btnReload.addEventListener("click", function () {
    var f = frameBox.querySelector("iframe");
    if (!f) return play();
    var u = f.src; f.src = "about:blank"; setTimeout(function () { f.src = u; }, 60);
  });
  if (btnWide) btnWide.addEventListener("click", function () {
    var on = document.body.classList.toggle("hd-wide");
    btnWide.classList.toggle("is-on", on);
    btnWide.textContent = on ? "▭ Normal" : "⤢ Wide";
  });
  if (btnLights) btnLights.addEventListener("click", function () {
    var on = document.body.classList.toggle("hd-lights-off");
    btnLights.classList.toggle("is-on", on);
    btnLights.textContent = on ? "☀ Lights on" : "☾ Lights off";
  });
  if (dim) dim.addEventListener("click", function () { if (btnLights) btnLights.click(); });
  document.addEventListener("keydown", function (e) { if (e.key === "Escape") { fakeFs(false); if (document.body.classList.contains("hd-lights-off") && btnLights) btnLights.click(); } });

  /* ---------- chips outside the player (only HD_CONTROLS = "params") ---------- */
  function paintEpisodes() {
    if (!epBox || !useEps) return;
    var total = seasonInfo().episodes, h = "";
    if (total > 0) {
      h = '<div class="wp-ep-grid">';
      for (var i = 1; i <= total; i++) h += '<button type="button" class="wp-ep' + (i === st.e ? " is-active" : "") + '" data-e="' + i + '">' + i + "</button>";
      h += "</div>";
    } else {
      h = '<div class="hd-step"><button type="button" class="wp-btn" data-step="-1">&minus;</button>' +
          '<input id="hdEpInput" type="number" min="1" value="' + st.e + '" inputmode="numeric">' +
          '<button type="button" class="wp-btn" data-step="1">+</button></div>';
    }
    epBox.innerHTML = h;
  }
  function paintUi() {
    if (!params) return;
    var t = useEps ? "Season " + st.s + " · Episode " + st.e : "";
    if (nowEl) nowEl.textContent = t;
    if (label) label.textContent = t || "Tap to play";
    if (seasonRow) seasonRow.querySelectorAll("[data-s]").forEach(function (b) { b.classList.toggle("is-active", parseInt(b.getAttribute("data-s"), 10) === st.s); });
    if (langRow) langRow.querySelectorAll("[data-l]").forEach(function (b) { b.classList.toggle("is-active", b.getAttribute("data-l") === st.l); });
    paintEpisodes();
    var total = seasonInfo().episodes;
    if (btnPrev) btnPrev.disabled = !(st.e > 1 || seasonIdx() > 0);
    if (btnNext) btnNext.disabled = total ? (st.e >= total && seasonIdx() >= seasons.length - 1) : false;
  }
  function changed(scroll) { st.override = ""; paintUi(); persist(); if (st.started) play(); if (scroll && frameBox.scrollIntoView) frameBox.scrollIntoView({ behavior: "smooth", block: "start" }); }
  function setEp(n, scroll) { st.e = Math.max(1, n | 0); if (!st.started) { st.started = true; st.override = ""; play(); paintUi(); return; } changed(scroll); }
  function step(d) {
    var total = seasonInfo().episodes, n = st.e + d;
    if (total && n > total) { var i = seasonIdx(); if (i < seasons.length - 1) { st.s = seasons[i + 1].n; st.e = 1; return changed(true); } return; }
    if (n < 1) { var j = seasonIdx(); if (j > 0) { st.s = seasons[j - 1].n; st.e = seasons[j - 1].episodes || 1; return changed(true); } return; }
    setEp(n, true);
  }
  if (params) {
    if (seasonRow && useEps && seasons.length > 1) {
      seasonRow.innerHTML = seasons.map(function (x) { return '<button type="button" class="hd-chip" data-s="' + x.n + '">Season ' + x.n + "</button>"; }).join("");
      seasonRow.parentNode.hidden = false;
      seasonRow.addEventListener("click", function (e) { var b = e.target.closest("[data-s]"); if (b) { var n = parseInt(b.getAttribute("data-s"), 10); if (n !== st.s) { st.s = n; st.e = 1; changed(false); } } });
    }
    if (epBox && useEps) {
      epBox.parentNode.hidden = false;
      epBox.addEventListener("click", function (e) {
        var b = e.target.closest("[data-e]"); if (b) return setEp(parseInt(b.getAttribute("data-e"), 10), true);
        var s = e.target.closest("[data-step]"); if (s) { var inp = $("hdEpInput"); setEp((parseInt(inp && inp.value, 10) || st.e) + parseInt(s.getAttribute("data-step"), 10), false); }
      });
      epBox.addEventListener("change", function (e) { if (e.target.id === "hdEpInput") setEp(parseInt(e.target.value, 10) || 1, false); });
    }
    if (langRow && audios.length > 1) {
      langRow.innerHTML = audios.map(function (a) { return '<button type="button" class="hd-chip" data-l="' + a.replace(/"/g, "&quot;") + '">' + a.replace(/</g, "&lt;") + "</button>"; }).join("");
      langRow.parentNode.hidden = false;
      langRow.addEventListener("click", function (e) { var b = e.target.closest("[data-l]"); if (b) { st.l = b.getAttribute("data-l"); changed(false); } });
    }
    if (btnPrev) btnPrev.addEventListener("click", function () { step(-1); });
    if (btnNext) btnNext.addEventListener("click", function () { step(1); });
    paintUi();
  }

  /* ---------- ?debug=1 : find the parameter names this player understands ---------- */
  if (q.debug === "1") {
    var box = $("hdDebug");
    if (box) {
      box.hidden = false;
      var presets = [
        ["?season={s}&episode={e}", "season={s}&episode={e}"],
        ["?s={s}&e={e}", "s={s}&e={e}"],
        ["?season_id={s}&episode_id={e}", "season_id={s}&episode_id={e}"],
        ["?sea={s}&epi={e}", "sea={s}&epi={e}"],
        ["…/play/tt/{s}/{e}", "/{s}/{e}"],
        ["…/play/tt#season={s}&episode={e}", "#season={s}&episode={e}"]
      ];
      box.querySelector("#hdDbgPattern").innerHTML = presets.map(function (p) { return '<option value="' + p[1] + '">' + p[0] + "</option>"; }).join("");
      box.querySelector("#hdDbgApply").addEventListener("click", function () {
        var pat = box.querySelector("#hdDbgPattern").value, s = box.querySelector("#hdDbgS").value || 1, e = box.querySelector("#hdDbgE").value || 1;
        var lp = box.querySelector("#hdDbgLangParam").value.trim(), lv = box.querySelector("#hdDbgLang").value.trim();
        var u = withParams(cfg.embed, pat, s, e);
        if (lp && lv) u += (u.indexOf("?") > -1 ? "&" : "?") + encodeURIComponent(lp) + "=" + encodeURIComponent(lv);
        st.override = u; st.started = false; var f = frameBox.querySelector("iframe"); if (f) f.remove();
        play();
        box.querySelector("#hdDbgHint").innerHTML = 'If the player jumped to Season ' + s + ' · Episode ' + e + ', set in generate.py:<br><code>HD_CONTROLS = "params"</code> and <code>HD_TV_PARAMS = "' + pat + '"</code>' + (lp ? ' and <code>HD_LANG_PARAM = "' + lp + '"</code>' : "") + ", then run generate.py.";
      });
    }
  }
})();
