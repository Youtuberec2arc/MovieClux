/* HindiAnimestuff - login (Firebase Auth) + Recently Watched sync (recent.js) + legacy Watchlist data.
 *  - window.HA_WL   : watchlist API used by every "+ Watchlist" button and the Watchlist page
 *  - login button   : header, right next to search
 * The Firebase SDK is only downloaded when it is needed (login click, or a returning logged-in user).
 */
(function () {
  "use strict";
  var CFG = (window.__HAC || {}).fb;
  var ROOT = document.body.getAttribute("data-root") || "";
  var WL_KEY = "watchlist_ids", USER_KEY = "ha_user";
  var SDK = "https://www.gstatic.com/firebasejs/10.13.2/";
  var auth = null, db = null, user = null, modal = null;

  function lsGet(k) { try { return localStorage.getItem(k); } catch (e) { return null; } }
  function lsSet(k, v) { try { localStorage.setItem(k, v); } catch (e) {} }
  function esc(s) { return String(s == null ? "" : s).replace(/[&<>"']/g, function (c) { return { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]; }); }

  /* ------------------------------ Watchlist ------------------------------ */
  function wlGet() { try { var a = JSON.parse(lsGet(WL_KEY) || "[]"); return Array.isArray(a) ? a : []; } catch (e) { return []; } }
  function wlSet(ids, fromCloud) {
    lsSet(WL_KEY, JSON.stringify(ids));
    paintButtons();
    document.dispatchEvent(new CustomEvent("ha-wl-change", { detail: ids }));
    if (!fromCloud) pushCloud(ids);
  }
  var WL = window.HA_WL = {
    get: wlGet,
    has: function (id) { return wlGet().indexOf(id) !== -1; },
    toggle: function (id) {
      var ids = wlGet(), i = ids.indexOf(id);
      if (i === -1) ids.unshift(id); else ids.splice(i, 1);
      wlSet(ids, false);
      return i === -1;
    }
  };
  function paintButtons(root) {
    var ids = wlGet();
    (root || document).querySelectorAll("[data-wl-id]").forEach(function (b) {
      var on = ids.indexOf(b.getAttribute("data-wl-id")) !== -1;
      b.classList.toggle("active", on);
      var label = b.querySelector(".wl-label");
      if (label) label.textContent = on ? "In Watchlist" : "Add to Watchlist";
      b.setAttribute("aria-pressed", on ? "true" : "false");
    });
  }
  document.addEventListener("click", function (e) {
    var b = e.target.closest && e.target.closest("[data-wl-id]");
    if (!b) return;
    e.preventDefault(); e.stopPropagation();
    var added = WL.toggle(b.getAttribute("data-wl-id"));
    toast(added ? "Added to Watchlist" + (user ? "" : " (login to sync across devices)") : "Removed from Watchlist");
  }, true);
  window.HA_WL_PAINT = paintButtons;

  /* ------------------------------ tiny toast ------------------------------ */
  var toastEl = null, toastT = null;
  function toast(msg) {
    if (!toastEl) { toastEl = document.createElement("div"); toastEl.className = "ha-toast"; document.body.appendChild(toastEl); }
    toastEl.textContent = msg; toastEl.classList.add("show");
    clearTimeout(toastT); toastT = setTimeout(function () { toastEl.classList.remove("show"); }, 2200);
  }

  /* ------------------------------ Firebase loader ------------------------------ */
  function addScript(src) {
    return new Promise(function (res, rej) {
      var s = document.createElement("script"); s.src = src; s.onload = res; s.onerror = function () { rej(new Error("load " + src)); };
      document.head.appendChild(s);
    });
  }
  var sdkP = null;
  function loadSdk() {
    if (sdkP) return sdkP;
    sdkP = (window.firebase ? Promise.resolve() : addScript(SDK + "firebase-app-compat.js"))
      .then(function () { return firebase.auth ? null : addScript(SDK + "firebase-auth-compat.js"); })
      .then(function () { return firebase.firestore ? null : addScript(SDK + "firebase-firestore-compat.js"); })
      .then(function () {
        var app = firebase.apps.length ? firebase.app() : firebase.initializeApp(CFG);
        auth = firebase.auth(app); db = firebase.firestore(app);
        auth.onAuthStateChanged(onAuth);
      });
    return sdkP;
  }

  /* ------------------------------ cloud sync ------------------------------ */
  function pushCloud(ids) {
    if (!user || !db) return;
    db.collection("users").doc(user.uid).set({ watchlist: ids, updatedAt: firebase.firestore.FieldValue.serverTimestamp() }, { merge: true })
      .catch(function (e) { console.warn("Watchlist sync failed (check Firestore rules for users/{uid}):", e && e.code); });
  }
  /* Recently Watched (HA_RECENT, recent.js) <-> users/{uid}.recent  (newest per title wins) */
  var rTimer = null;
  function pushRecent() {
    if (!user || !db || !window.HA_RECENT) return;
    clearTimeout(rTimer);
    rTimer = setTimeout(function () {
      db.collection("users").doc(user.uid).set({ recent: window.HA_RECENT.get().slice(0, 30), updatedAt: firebase.firestore.FieldValue.serverTimestamp() }, { merge: true })
        .catch(function (e) { console.warn("Recently Watched sync failed (check Firestore rules for users/{uid}):", e && e.code); });
    }, 1500);
  }
  document.addEventListener("ha-recent-change", function (e) { if (!(e.detail && e.detail.fromCloud)) pushRecent(); });
  function pullRecent(snap) {
    if (!window.HA_RECENT) return;
    var cloud = (snap.exists && snap.data().recent) || [];
    window.HA_RECENT.merge(cloud);
    pushRecent();
  }
  function pullCloud() {
    if (!user || !db) return;
    db.collection("users").doc(user.uid).get().then(function (snap) {
      pullRecent(snap);
      var cloud = (snap.exists && snap.data().watchlist) || [];
      var local = wlGet(), merged = local.slice();
      cloud.forEach(function (id) { if (merged.indexOf(id) === -1) merged.push(id); });
      lsSet(WL_KEY, JSON.stringify(merged));
      paintButtons();
      document.dispatchEvent(new CustomEvent("ha-wl-change", { detail: merged }));
      if (merged.length !== cloud.length) pushCloud(merged);
    }).catch(function (e) { console.warn("Watchlist pull failed:", e && e.code); });
  }

  /* ------------------------------ header button ------------------------------ */
  var btn = document.getElementById("loginBtn"), avatar = document.getElementById("loginAvatar");
  function initials(u) { return ((u.name || u.email || "?").trim()[0] || "?").toUpperCase(); }
  function paintHeader(u) {
    if (!btn) return;
    var ic = btn.querySelector(".login-ic");
    if (u) {
      avatar.hidden = false;
      avatar.innerHTML = u.photo ? '<img src="' + esc(u.photo) + '" alt="" referrerpolicy="no-referrer">' : esc(initials(u));
      if (ic) ic.style.display = "none";
      btn.title = u.email || "Account";
    } else {
      avatar.hidden = true; avatar.innerHTML = "";
      if (ic) ic.style.display = "";
      btn.title = "Login";
    }
  }
  var cached = null;
  try { cached = JSON.parse(lsGet(USER_KEY) || "null"); } catch (e) {}
  paintHeader(cached);

  function onAuth(u) {
    user = u;
    if (u) {
      var info = { name: u.displayName || "", email: u.email || "", photo: u.photoURL || "", uid: u.uid };
      lsSet(USER_KEY, JSON.stringify(info)); paintHeader(info); pullCloud();
      document.dispatchEvent(new CustomEvent("ha-auth", { detail: { email: (u.email || "").toLowerCase(), uid: u.uid } }));
      var nameEl = document.getElementById("commentName");           // comments: pre-fill the name
      if (nameEl && !nameEl.value) nameEl.value = (info.name || (info.email || "").split("@")[0]).slice(0, 40);
    } else {
      lsSet(USER_KEY, "null"); paintHeader(null);
      document.dispatchEvent(new CustomEvent("ha-auth", { detail: null }));
    }
    renderModal();
  }

  /* ------------------------------ modal ------------------------------ */
  var mode = "login", busy = false, msg = "";
  function ensureModal() {
    if (modal) return;
    modal = document.createElement("div");
    modal.className = "ha-modal"; modal.id = "haAuthModal"; modal.hidden = true;
    modal.addEventListener("click", function (e) { if (e.target === modal) closeModal(); });
    document.body.appendChild(modal);
  }
  function openModal() { ensureModal(); modal.hidden = false; document.body.classList.add("ha-modal-open"); renderModal(); }
  function closeModal() { if (modal) modal.hidden = true; document.body.classList.remove("ha-modal-open"); msg = ""; }
  function setMsg(t, ok) { msg = t ? '<div class="ha-msg ' + (ok ? "ok" : "err") + '">' + esc(t) + "</div>" : ""; renderModal(true); }

  function friendly(e) {
    var c = (e && e.code) || "";
    var map = {
      "auth/invalid-email": "That email address isn't valid.",
      "auth/user-not-found": "No account with this email. Tap Sign up.",
      "auth/wrong-password": "Wrong password.",
      "auth/invalid-credential": "Email or password is wrong.",
      "auth/email-already-in-use": "This email already has an account. Try logging in.",
      "auth/weak-password": "Password must be at least 6 characters.",
      "auth/too-many-requests": "Too many tries. Please wait a bit.",
      "auth/network-request-failed": "No internet connection.",
      "auth/popup-closed-by-user": "Sign-in was cancelled.",
      "auth/unauthorized-domain": "This website isn't authorised for login yet (Firebase Console > Authentication > Settings > Authorised domains).",
      "auth/operation-not-allowed": "This sign-in method isn't enabled in Firebase Console yet."
    };
    return map[c] || ("Something went wrong" + (c ? " (" + c + ")" : "") + ".");
  }

  function renderModal(keepInputs) {
    if (!modal || modal.hidden && !keepInputs) { if (!modal) return; }
    var email = keepInputs && modal.querySelector("#haEmail") ? modal.querySelector("#haEmail").value : "";
    var html = '<div class="ha-modal-card"><button class="ha-modal-x" id="haClose" aria-label="Close">&times;</button>';
    if (user) {
      var u = { name: user.displayName || "", email: user.email || "", photo: user.photoURL || "" };
      html += '<div class="ha-acc-avatar">' + (u.photo ? '<img src="' + esc(u.photo) + '" alt="" referrerpolicy="no-referrer">' : esc(initials(u))) + "</div>" +
        '<h3 class="ha-title">' + esc(u.name || "Welcome back") + "</h3>" +
        '<p class="ha-sub">' + esc(u.email) + "</p>" +
        '<a class="ha-btn ha-btn-primary" href="' + ROOT + 'recent.html">Recently Watched (' + (window.HA_RECENT ? window.HA_RECENT.get().length : 0) + ")</a>" +
        '<a class="ha-btn" href="' + ROOT + 'favourites.html">My Favourites</a>' +
        '<button class="ha-btn ha-btn-ghost" id="haOut">Log out</button>' + msg;
    } else {
      html += '<h3 class="ha-title">' + (mode === "login" ? "Welcome back" : "Create account") + "</h3>" +
        '<p class="ha-sub">Sync your Recently Watched on every device.</p>' +
        '<button class="ha-btn ha-btn-google" id="haGoogle"><svg width="18" height="18" viewBox="0 0 48 48"><path fill="#EA4335" d="M24 9.5c3.5 0 6.6 1.2 9.1 3.5l6.8-6.8C35.8 2.4 30.3 0 24 0 14.6 0 6.5 5.4 2.6 13.2l7.9 6.1C12.4 13.6 17.7 9.5 24 9.5z"/><path fill="#4285F4" d="M46.5 24.5c0-1.6-.1-3.1-.4-4.5H24v9h12.7c-.6 3-2.3 5.5-4.8 7.2l7.6 5.9c4.4-4.1 7-10.1 7-17.6z"/><path fill="#FBBC05" d="M10.5 28.7c-.5-1.5-.8-3.1-.8-4.7s.3-3.2.8-4.7l-7.9-6.1C.9 16.4 0 20.1 0 24s.9 7.6 2.6 10.8l7.9-6.1z"/><path fill="#34A853" d="M24 48c6.5 0 11.9-2.1 15.9-5.8l-7.6-5.9c-2.1 1.4-4.9 2.3-8.3 2.3-6.3 0-11.6-4.1-13.5-9.8l-7.9 6.1C6.5 42.6 14.6 48 24 48z"/></svg> Continue with Google</button>' +
        '<div class="ha-or"><span>or</span></div>' +
        '<input class="ha-input" id="haEmail" type="email" placeholder="Email" autocomplete="email" value="' + esc(email) + '">' +
        '<input class="ha-input" id="haPass" type="password" placeholder="Password" autocomplete="' + (mode === "login" ? "current-password" : "new-password") + '">' +
        '<button class="ha-btn ha-btn-primary" id="haSubmit">' + (mode === "login" ? "Log in" : "Sign up") + "</button>" + msg +
        '<div class="ha-links">' +
          (mode === "login" ? '<button id="haForgot">Forgot password?</button><button id="haSwitch">New here? Sign up</button>' : '<button id="haSwitch">Have an account? Log in</button>') +
        "</div>";
    }
    html += "</div>";
    modal.innerHTML = html;
    bindModal();
  }
  function run(p) {
    if (busy) return; busy = true; setMsg("Please wait…", true);
    loadSdk().then(function () { return p(); }).then(function () { busy = false; msg = ""; renderModal(); }).catch(function (e) { busy = false; setMsg(friendly(e), false); });
  }
  function bindModal() {
    var $ = function (id) { return modal.querySelector("#" + id); };
    if ($("haClose")) $("haClose").onclick = closeModal;
    if ($("haOut")) $("haOut").onclick = function () { auth.signOut().then(function () { closeModal(); toast("Logged out"); }); };
    if ($("haSwitch")) $("haSwitch").onclick = function () { mode = mode === "login" ? "signup" : "login"; msg = ""; renderModal(true); };
    if ($("haGoogle")) $("haGoogle").onclick = function () {
      run(function () {
        var prov = new firebase.auth.GoogleAuthProvider();
        return auth.signInWithPopup(prov).catch(function (e) {
          if (e && (e.code === "auth/popup-blocked" || e.code === "auth/operation-not-supported-in-this-environment")) return auth.signInWithRedirect(prov);
          throw e;
        });
      });
    };
    if ($("haSubmit")) $("haSubmit").onclick = function () {
      var em = ($("haEmail").value || "").trim(), pw = $("haPass").value || "";
      if (!em || !pw) { setMsg("Enter your email and password.", false); return; }
      run(function () { return mode === "login" ? auth.signInWithEmailAndPassword(em, pw) : auth.createUserWithEmailAndPassword(em, pw); });
    };
    if ($("haPass")) $("haPass").onkeydown = function (e) { if (e.key === "Enter") $("haSubmit").click(); };
    if ($("haForgot")) $("haForgot").onclick = function () {
      var em = ($("haEmail").value || "").trim();
      if (!em) { setMsg("Type your email above first.", false); return; }
      if (busy) return; busy = true;
      loadSdk().then(function () { return auth.sendPasswordResetEmail(em); })
        .then(function () { busy = false; setMsg("Password reset email sent - check your inbox.", true); })
        .catch(function (e) { busy = false; setMsg(friendly(e), false); });
    };
  }

  if (btn) btn.addEventListener("click", function () { openModal(); loadSdk().catch(function () {}); });
  document.addEventListener("keydown", function (e) { if (e.key === "Escape") closeModal(); });

  // returning user: restore the session quietly in the background
  if (cached && cached.uid) setTimeout(function () { loadSdk().catch(function () {}); }, 1200);
  document.addEventListener("DOMContentLoaded", function () { paintButtons(); });
  paintButtons();
})();
