// Renders /watchlist.html from the watchlist ids (HA_WL, see account.js) + the embedded SITE_ITEMS catalog.
(function () {
  "use strict";
  var ROOT = document.body.getAttribute("data-root") || "";
  var grid = document.getElementById("wlGrid");
  var emptyMsg = document.getElementById("wlEmptyMsg");
  if (!grid) return;

  function esc(s) { return String(s == null ? "" : s).replace(/[&<>"']/g, function (c) { return { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]; }); }
  function poster(p) { return /^https?:\/\//.test(p) ? p : ROOT + p; }

  function render() {
    var ids = (window.HA_WL && window.HA_WL.get()) || JSON.parse(localStorage.getItem("watchlist_ids") || "[]");
    var byId = {};
    (window.SITE_ITEMS || []).forEach(function (it) { byId[it.id] = it; });
    var items = ids.map(function (id) { return byId[id]; }).filter(Boolean);
    emptyMsg.style.display = items.length ? "none" : "block";
    grid.innerHTML = items.map(function (it) {
      var ep = it.episode_tag ? esc(String(it.episode_tag).replace(/E /g, "EP ")) : "";
      return '<div class="card" data-id="' + esc(it.id) + '">' +
        '<a class="card-link" href="' + ROOT + 'pages/' + esc(it.id) + '.html">' +
          '<div class="thumb-wrap"><img src="' + esc(poster(it.poster)) + '" alt="' + esc(it.title) + '" loading="lazy">' +
            '<div class="thumb-scrim"></div>' +
            (it.ongoing ? '<div class="ongoing-badge"><i></i>ONGOING</div>' : '') +
            (ep ? '<div class="ep-badge">' + ep + '</div>' : '') +
          '</div>' +
          '<div class="info"><div class="title">' + esc(it.title) + '</div><div class="meta">' + esc(it.type || "") + (it.season ? " \u00b7 " + esc(it.season) : "") + '</div></div>' +
        '</a>' +
        '<button class="wl-card-x" data-wl-id="' + esc(it.id) + '" aria-label="Remove from watchlist" title="Remove">&times;</button>' +
      '</div>';
    }).join("");
  }
  render();
  document.addEventListener("ha-wl-change", render);
  var link = document.getElementById("wlLoginLink");
  if (link) link.addEventListener("click", function (e) { e.preventDefault(); var b = document.getElementById("loginBtn"); if (b) b.click(); });
})();
