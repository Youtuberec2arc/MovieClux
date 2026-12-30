// Renders /recent.html (Recently Watched) from HA_RECENT + SITE_ITEMS (anime) + HD_ITEMS (HD movies & series)
(function () {
  "use strict";
  var grid = document.getElementById("rwGrid"), empty = document.getElementById("rwEmpty"), clr = document.getElementById("rwClear");
  var link = document.getElementById("rwLoginLink");
  if (!grid || !window.HA_RECENT) return;
  var R = window.HA_RECENT;
  function render() {
    var list = R.get().filter(function (e) { return R.lookup(e); });
    empty.style.display = list.length ? "none" : "block";
    if (clr) clr.style.display = list.length ? "" : "none";
    grid.innerHTML = list.map(function (e) { return R.cardHtml(e, R.lookup(e), true); }).join("");
  }
  grid.addEventListener("click", function (ev) {
    var b = ev.target.closest && ev.target.closest("[data-rw-key]");
    if (!b) return;
    ev.preventDefault(); ev.stopPropagation();
    R.remove(b.getAttribute("data-rw-key"));
  });
  if (clr) clr.addEventListener("click", function () { if (confirm("Clear your recently watched list?")) R.clear(); });
  if (link) link.addEventListener("click", function (e) { e.preventDefault(); var b = document.getElementById("loginBtn"); if (b) b.click(); });
  document.addEventListener("ha-recent-change", render);
  render();
})();
