/* HindiAnimestuff — tiny view counter (Firestore REST, no SDK download).
 * Counts: total, per day, per page (anime / hd / other). Only YOU can read the numbers (admin page + Firestore rules).
 * A page is counted once per browser session. Bots / prerender are skipped.
 */
(function () {
  "use strict";
  var CFG = (window.__HAC || {}).fb;
  if (!CFG || !CFG.projectId || !CFG.apiKey) return;
  if (/bot|crawl|spider|headless|lighthouse|preview/i.test(navigator.userAgent || "")) return;
  var ROOT = document.body.getAttribute("data-root") || "";

  function ss(k, v) { try { if (v === undefined) return sessionStorage.getItem(k); sessionStorage.setItem(k, v); } catch (e) {} return null; }
  function ls(k, v) { try { if (v === undefined) return localStorage.getItem(k); localStorage.setItem(k, v); } catch (e) {} return null; }

  var path = location.pathname.replace(/\/index\.html$/, "/");
  var kind = "site", id = path.replace(/^\/+/, "").replace(/\.html$/, "") || "home", title = document.title.slice(0, 100);
  var m;
  if ((m = path.match(/\/hd\/([^\/]+)\.html$/))) { kind = "hd"; id = decodeURIComponent(m[1]); }
  else if ((m = path.match(/\/watch\/([^\/]+)\.html$/))) { kind = "watch"; id = decodeURIComponent(m[1]); }
  else if ((m = path.match(/\/pages\/([^\/]+)\.html$/))) { kind = "anime"; id = decodeURIComponent(m[1]); }
  else if ((m = path.match(/\/download\/([^\/]+)\.html$/))) { kind = "download"; id = decodeURIComponent(m[1]); }
  id = id.replace(/[^A-Za-z0-9_\-.]/g, "_").slice(0, 100);

  var once = "ha:v:" + kind + ":" + id;
  if (ss(once)) return;
  ss(once, "1");

  var d = new Date(), day = d.getFullYear() + "-" + ("0" + (d.getMonth() + 1)).slice(-2) + "-" + ("0" + d.getDate()).slice(-2);
  var newToday = ls("ha:day") !== day;
  if (newToday) ls("ha:day", day);

  var base = "projects/" + CFG.projectId + "/databases/(default)/documents/";
  function write(docId, fields, withUnique) {
    var tr = [{ fieldPath: "views", increment: { integerValue: "1" } }];
    if (withUnique) tr.push({ fieldPath: "uniques", increment: { integerValue: "1" } });
    var mask = Object.keys(fields);
    return { update: { name: base + "stats/" + docId, fields: fields }, updateMask: { fieldPaths: mask }, updateTransforms: tr };
  }
  var writes = [
    write("total", { kind: { stringValue: "total" } }, newToday),
    write("d-" + day, { kind: { stringValue: "day" }, date: { stringValue: day } }, newToday),
    write("p-" + kind + "-" + id, { kind: { stringValue: kind }, title: { stringValue: title } }, false)
  ];
  try {
    fetch("https://firestore.googleapis.com/v1/projects/" + CFG.projectId + "/databases/(default)/documents:commit?key=" + encodeURIComponent(CFG.apiKey), {
      method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ writes: writes }), keepalive: true
    }).catch(function () {});
  } catch (e) {}
})();
