#!/usr/bin/env python3
"""
Static movie/anime/series download-page site generator (OTT-style UI).

USAGE:
    python3 generate.py

INPUT:
    data.json          -> define all content here (title, poster,
                           genres, quality, download links, trending, etc.)
    assets/            -> style.css, app.js, logo.svg, poster images

OUTPUT:
    output/            -> ready-to-host static site
        index.html, anime.html, movies.html, series.html, trending.html
        favourites.html, browse-az.html, browse-genres.html,
        how-to-download.html, report.html, pagination.html
        pages/<id>.html        (each title's own detail page)
        pages_az/<a-z>.html    (A-Z anime list, one page per letter)
        genres/<slug>.html     (one page per genre, across all categories)
        assets/                (copied from ./assets + generated data.js)

Design notes
------------
- Category/genre/A-Z GRID pages are pre-rendered server-side (build time),
  not client JS — so nothing needs a raw data dump to work.
- Genre chips on listing pages are still JS-built (client-side filter on
  the current page's cards) for instant filtering. In addition, dedicated
  genre/<slug>.html pages are now pre-rendered at build time so every
  genre is browsable from the menu and gets its own shareable URL.
- Search & Favourites need to work across the WHOLE catalog from any
  page, so a small assets/data.js (window.SITE_ITEMS) is generated with
  just the fields needed for that (id, title, poster, type, category) —
  this is unavoidable for client-side search/favourites on a static site.
- Homepage listing + search results (index.html and pagination.html) are
  URL-driven: /?s=<query>&genre=<genre>&page=<n>. Only page 1 (PER_PAGE cards)
  is pre-rendered into the HTML; assets/pagination.js renders every other page
  and all search results from window.SITE_ITEMS, so the DOM never holds the whole
  catalog. assets/search.js owns the normalized search index.
- Trending page: shows any item explicitly flagged "trending": true in
  data.json, automatically topped up with the highest-rated remaining
  titles so the page is never empty/sparse even if nothing was flagged.
"""

import json
import re
import shutil
import string
import hashlib
import base64
from datetime import datetime
from pathlib import Path
from jinja2 import Environment, FileSystemLoader

ROOT = Path(__file__).parent
DATA_FILE = ROOT / "data.json"
HDVB_DATA_FILE = ROOT / "hdvb-data.json"      # HD movies + series (made by linkcleaner.js /hdvb) - separate from the anime data.json
TEMPLATES_DIR = ROOT / "templates"
ASSETS_DIR = ROOT / "assets"
OUTPUT_DIR = ROOT / "output"

# ---------------------------------------------------------------------------
# Obscured file names (source: "data.json & links.json / URLchecker.html se
# easily data mil jaata hai — isse naam change karo"). Renaming these two
# SHIPPED files (links.json + URLchecker.html are the ones that actually end
# up in output/, data.json never does) makes casual "view source" / guess-
# the-filename snooping much less trivial. This is NOT real security — a
# determined visitor with devtools open can still see whatever the page
# itself fetches at runtime, there is no way around that on a static host
# without a backend — but it stops the easy, drive-by case.
# ---------------------------------------------------------------------------
LINKS_JSON_NAME = "r6k2vdq.json"           # was: links.json
URL_REDIRECT_PAGE_NAME = "go-x9f4m.html"   # was: URLchecker.html
SITE_DATA_JS_NAME = "c8pz1k.js"            # was: assets/data.js (SITE_ITEMS)
HD_DATA_JS_NAME = "h7mx3q.js"              # HD catalog for the HD hub / recently-watched (window.HD_ITEMS)
ADMIN_PAGE_NAME = "adm-q7x3k9w2.html"      # hidden view-counter dashboard (NOT linked anywhere). Rename it to anything you like.
CONFIG_JS_NAME = "c9fv2k.js"                # Firebase + EmailJS public config (kept out of the HTML source)
DOWNLOAD_DATA_JS_NAME = "d4wq7n.js"        # was: assets/download-data.js (DOWNLOAD_MAP)

CATEGORY_LABELS = {
    "anime": "Anime",
    "movies": "Movies",
    "series": "Series",
}

LETTERS = list(string.ascii_uppercase)

TRENDING_TARGET_COUNT = 24
HD_PER_PAGE = 24            # cards per page on hd.html
# --- HD player (embedded iframe) ---------------------------------------------------------------
# The language / season / episode buttons live OUTSIDE the player (site + app). They work by changing the
# player URL, so these two templates must match what the embedded player understands:
#   series  ->  <embed>?<HD_TV_PARAMS>        e.g.  .../play/tt0944947?season=2&episode=5
#   language -> &<HD_LANG_PARAM>=<audio>      e.g.  &lang=Hindi
# If the player ignores a parameter, change it here (or per title in hdvb-data.json: player.tv_params / player.lang_param).
HD_TV_PARAMS = "season={s}&episode={e}"       # "season={s}&episode={e}" = ?query   |   "/{s}/{e}" = path   |   "#s={s}&e={e}" = hash
HD_LANG_PARAM = "lang"
# "off"    : the player is shown as it is - its OWN Season / Episode / Language buttons (top of the player) do the work.
#            The page adds Fullscreen / Reload / Wide / Lights-off.            <- default, always works
# "params" : ALSO show Language / Season / Episode chips outside the player (+ Prev / Next). Turn this on only after you
#            confirmed the parameter names: open  hd/<any-series>.html?debug=1  and test the patterns there.
HD_CONTROLS = "off"
PER_PAGE = 12  # cards per page on the homepage / pagination.html listing (read by pagination.js)
HERO_CAROUSEL_MAX = 5
TELEGRAM_JOIN_URL = "https://t.me/+ZY6u10TE0PdjZmM1"
# App download (redirects to the newest APK) + source repo - shown in the site menu
APK_URL = "https://latest-version.updateapk.workers.dev/"
REPO_URL = "https://github.com/Youtuberec2arc/HindiAnimestuff-Apk"
# Firebase project used for login + watchlist sync + comments (public web config - safe in client code)
FIREBASE_WEB_CONFIG = {
    "apiKey": "AIzaSyDYkDycquqaHAneuxKRa7R2O31gmrm2NPc",
    "authDomain": "courseskida.firebaseapp.com",
    "projectId": "courseskida",
    "storageBucket": "courseskida.firebasestorage.app",
    "messagingSenderId": "772322063983",
    "appId": "1:772322063983:web:d93e99cc24a3e439cf3f9a",
}

# ---------------------------------------------------------------------------
# Report-a-problem / comment email notifications — all via EmailJS (no
# Telegram). Comments already used this service/template; reports reuse the
# same EmailJS account so no new EmailJS setup is required. If you later
# create a dedicated "report" template in the EmailJS dashboard, just point
# REPORT_EMAILJS_TEMPLATE_ID at it — everything else stays the same.
# ---------------------------------------------------------------------------
EMAILJS_PUBLIC_KEY = "yuuiLxUwNwHUPnUua"
EMAILJS_SERVICE_ID = "service_nb0sr8o"
COMMENT_EMAILJS_TEMPLATE_ID = "template_yfidj4o"
# Comment moderation (Pin / Delete): put YOUR login e-mail here (lower-case). Then log in on the site with that account
# and the Admin button works - and firestore.rules must contain the same e-mail so only you can do it for real.
ADMIN_EMAILS = ["lyricsspirit9@gmail.com"]                      # e.g. ["lyricsspirit9@gmail.com"]
LEGACY_ADMIN_PASSWORD = "63335818875188854664848457645488484845464646184"   # only used while ADMIN_EMAILS is empty
REPORT_EMAILJS_TEMPLATE_ID = "template_yfidj4o"

# Future ad networks (Adsterra / Monetag) — set enabled=True and fill slot HTML in templates
AD_CONFIG = {
    "enabled": False,
    "networks": ["adsterra", "monetag"],
    "slots": ["home_banner", "download_page", "file_page", "detail_footer"],
}

def _count_available_eps(item):
    """Number of episodes that are actually uploaded (episode_links keys)."""
    return len((item.get("episode_links") or {}).keys())


def is_ongoing(item):
    """ONGOING = episodes of the current season are still being released.

    Uses only the item's own data.json fields (written by linkcleaner.js  /totals  from MyAnimeList + AniList):
      - "episodes" (the TOTAL) > uploaded episodes   -> ongoing      (3/12)
      - total unknown ("?") and "total_unknown": true -> ongoing      (4/?)  until a total is announced
      - uploaded >= total                              -> completed   (label disappears by itself)
    Manual override:  "ongoing_manual": true  +  "ongoing": true/false."""
    if item.get("ongoing_manual") is True:
        return bool(item.get("ongoing"))
    if item.get("category") != "anime" or str(item.get("type", "")).lower() == "movie":
        return False
    have = _count_available_eps(item)
    if not have:
        return False
    eps = [int(re.sub(r"\D", "", k) or 0) for k in item["episode_links"].keys()]
    if eps and min(eps) > 1:      # absolute numbering (Naruto S16 = ep 342-361): can't compare with a season total
        return False
    try:
        total = int(str(item.get("episodes", "")).strip())
    except ValueError:
        total = 0
    if total > 0:
        return total > have
    return item.get("total_unknown") is True


def load_data():
    with open(DATA_FILE, "r", encoding="utf-8") as f:
        return json.load(f)


def poster_src(poster, root_prefix="", width=0):
    """Poster URL for templates. width=0 returns exactly what the templates used
    to print (so untouched pages stay byte-identical). With a width, TMDB
    "original" posters are swapped for the matching w<width> size - a card that
    shows at ~170px does not need the multi-megabyte original. Any other host is
    returned unchanged. pagination.js/search.js mirror this in HAS_SEARCH.poster()."""
    if not poster.startswith("http"):
        return root_prefix + poster
    if width and "://image.tmdb.org/t/p/original/" in poster:
        return poster.replace("/t/p/original/", "/t/p/w%d/" % int(width), 1)
    return poster


def rewrite_redirect_url(url):
    """data.json has some movie/series download values pointing at
    '/URLchecker.html?id=...' (the old redirect-gate filename). Rather than
    hand-editing data.json, point those at the renamed file at build time."""
    if url and url.startswith("/URLchecker.html"):
        return "/" + URL_REDIRECT_PAGE_NAME + url[len("/URLchecker.html"):]
    return url


def download_entries(item):
    """Normalize ANY item's downloads into [(key, label, {quality: url}), ...]
    - anime episodes (episode_links), multi-part movies (parts), or a plain
    single movie/series (downloads) all become the same shape. This is what
    lets movies/series go through the exact same "Download button -> list
    page -> file.html gate" flow as anime, instead of exposing quality
    hrefs directly on the info page."""
    if item.get("episode_links"):
        order = sorted(item["episode_links"].keys(), key=lambda x: int(re.sub(r"\D", "", x) or 0))
        return [(ep, f"Episode {ep}", item["episode_links"][ep]) for ep in order]
    if item.get("parts"):
        return [
            (f"part{n + 1}", p.get("label") or f"Part {n + 1}", p.get("downloads") or {})
            for n, p in enumerate(item["parts"])
        ]
    if item.get("downloads"):
        return [("main", "Download", item["downloads"])]
    return []


# Only these hosts hand out the real video file. Every other host (filesdl, fastxyz,
# hubcloud, mediafire, gplinks, t.me ...) serves a web PAGE, which a <video> tag can never
# play - those titles get no Watch Now button. (Keep in sync with DIRECT_FILE_HOSTS in the app's Data.kt.)
DIRECT_FILE_HOSTS = ("workers.dev",)


def is_streamable_url(url):
    """True when `url` is a direct video-file link the browser player can try."""
    from urllib.parse import urlparse
    if not url or not url.startswith("http"):
        return False
    host = (urlparse(url).netloc or "").lower()
    return any(host.endswith(h) for h in DIRECT_FILE_HOSTS)


def playable_entries(item):
    """download_entries() filtered down to what the player can use:
    [(key, label, [qualities that have a streamable url]), ...]. Entries with no
    streamable quality are dropped. Only the quality NAMES go into the watch page
    HTML - the real URLs stay in the base64 DOWNLOAD_MAP, same as the download flow."""
    out = []
    for key, label, quals in download_entries(item):
        qs = [q for q in ("480p", "720p", "1080p") if is_streamable_url(quals.get(q))]
        if qs:
            # a plain single-file title has the generic label "Download" - for the
            # player that should read as a normal title, not a button caption
            out.append((key, "Full Video" if key == "main" else label, qs))
    return out


def unique_by_id(items):
    """Drop repeated ids, keeping the LAST occurrence (its page is the one that
    survives in pages/<id>.html, because later writes overwrite earlier ones).
    data.json currently has a few duplicated ids. search.js applies the same rule,
    so the pre-rendered first page always equals what the JS would render."""
    last = {it["id"]: n for n, it in enumerate(items)}
    return [it for n, it in enumerate(items) if last[it["id"]] == n]


def build_env():
    env = Environment(loader=FileSystemLoader(str(TEMPLATES_DIR)))
    env.filters["poster_src"] = poster_src
    return env


def clean_output():
    if OUTPUT_DIR.exists():
        shutil.rmtree(OUTPUT_DIR)
    OUTPUT_DIR.mkdir(parents=True)
    (OUTPUT_DIR / "pages").mkdir()
    (OUTPUT_DIR / "pages_az").mkdir()
    (OUTPUT_DIR / "genres").mkdir()
    (OUTPUT_DIR / "download").mkdir()
    (OUTPUT_DIR / "watch").mkdir()


def copy_assets():
    dest = OUTPUT_DIR / "assets"
    shutil.copytree(ASSETS_DIR, dest)


def copy_root_static_files():
    """The redirect-gate page + its data file power the download-redirect
    flow and must live at the SITE ROOT (not inside assets/), so they're
    copied straight into output/ on every build instead of being hand-
    managed. Their on-disk source names stay the old URLchecker.html /
    links.json (so local tooling that touches them keeps working) but they
    SHIP under obscured names (LINKS_JSON_NAME / URL_REDIRECT_PAGE_NAME
    above) so the public-facing filenames don't reveal what they do."""
    src = ROOT / "URLchecker.html"
    if src.exists():
        shutil.copy2(src, OUTPUT_DIR / URL_REDIRECT_PAGE_NAME)
    src = ROOT / "links.json"
    if src.exists():
        raw = json.loads(src.read_text(encoding="utf-8"))
        # Base64-wrap every target so a casual view of this file isn't
        # instantly readable plaintext URLs (still trivially decodable by
        # anyone who looks at go-x9f4m.html's own JS — this is obfuscation,
        # not real security; a truly private per-id lookup needs a backend).
        encoded = {
            k: base64.b64encode(v.encode("utf-8")).decode("ascii") if v else v
            for k, v in raw.items()
        }
        (OUTPUT_DIR / LINKS_JSON_NAME).write_text(
            json.dumps(encoded, ensure_ascii=False), encoding="utf-8"
        )
    src = ROOT / "manifest.json"
    if src.exists():
        shutil.copy2(src, OUTPUT_DIR / "manifest.json")


def write_data_js(items):
    """Small embedded catalog for client-side search, listing & favourites.
    genres/languages/year/industry/starcast are only used by search.js (they make
    those fields searchable); they are omitted when empty to keep the file small."""
    slim = []
    for i in items:
        rec = {
            "id": i["id"],
            "title": i["title"],
            "poster": i["poster"],
            "type": i.get("type", ""),
            "category": i.get("category", ""),
            "season": i.get("season", ""),
            "rating": i.get("rating", ""),
            "episode_tag": i.get("episode_tag", ""),
        }
        if i.get("ongoing"):
            rec["ongoing"] = 1
        for key in ("genres", "languages", "year", "industry", "starcast"):
            if i.get(key):
                rec[key] = i[key]
        slim.append(rec)
    js = "window.SITE_ITEMS = " + json.dumps(slim, ensure_ascii=False) + ";\n"
    (OUTPUT_DIR / "assets" / SITE_DATA_JS_NAME).write_text(js, encoding="utf-8")


def write_config_js():
    """Firebase web config + EmailJS ids go into this small file instead of being printed inside every HTML page.
    base64 + reversed (same trick as the download map) so they don't show up when someone just views the page source.
    NOTE: anything a browser needs can always be read by a determined person from the network tab - the real
    protection is Firebase security rules, API-key referrer restrictions and EmailJS allowed domains."""
    import base64
    cfg = {
        "fb": FIREBASE_WEB_CONFIG,
        "ej": {"key": EMAILJS_PUBLIC_KEY, "service": EMAILJS_SERVICE_ID,
               "comment": COMMENT_EMAILJS_TEMPLATE_ID, "report": REPORT_EMAILJS_TEMPLATE_ID},
        "admins": [e.lower() for e in ADMIN_EMAILS],
        "adminPw": "" if ADMIN_EMAILS else LEGACY_ADMIN_PASSWORD,
    }
    enc = base64.b64encode(json.dumps(cfg, separators=(",", ":")).encode()).decode()[::-1]
    (OUTPUT_DIR / "assets" / CONFIG_JS_NAME).write_text(
        '(function(){var s="' + enc + '";window.__HAC=JSON.parse(atob(s.split("").reverse().join("")))})();', encoding="utf-8")


def write_download_data_js(items):
    """Map of sid -> ep/part key -> quality -> {url, name} for the file
    download page. Now covers anime episodes AND movies/series alike
    (download_entries() normalizes all three shapes) so movies/series go
    through the same "nothing but JS, resolved only on click" gate as
    anime, instead of a visible href on the info page.

    The whole map is base64-wrapped (JSON.parse(atob("..."))) since raw
    mirror/worker URLs are the most sensitive thing this site ships — data.js
    (SITE_ITEMS) doesn't need this, it's just public catalog info already
    shown on every listing page.
    """
    from urllib.parse import urlparse, parse_qs, unquote

    download_map = {}
    for item in items:
        entries = download_entries(item)
        if not entries:
            continue
        sid = item["id"]
        download_map[sid] = {}
        for key, label, quals in entries:
            download_map[sid][key] = {}
            for q, url in quals.items():
                if not url:
                    continue
                url = rewrite_redirect_url(url)
                name = ""
                try:
                    qs = parse_qs(urlparse(url).query)
                    name = unquote(qs.get("name", [""])[0])
                except Exception:
                    name = ""
                if not name:
                    name = f"{item['title']} {label} {q}.mkv"
                download_map[sid][key][q] = {"url": url, "name": name}

    payload_b64 = base64.b64encode(
        json.dumps(download_map, ensure_ascii=False).encode("utf-8")
    ).decode("ascii")
    js = "window.DOWNLOAD_MAP = JSON.parse(atob(\"" + payload_b64 + "\"));\n"
    (OUTPUT_DIR / "assets" / DOWNLOAD_DATA_JS_NAME).write_text(js, encoding="utf-8")



def resolve_app_url(url, links):
    """The Android app has no URLchecker.html gate, so '/URLchecker.html?id=KEY'
    style values are resolved straight through links.json here. Unknown keys and
    other relative paths are dropped (the app can't open them)."""
    from urllib.parse import urlparse, parse_qs
    if not url:
        return ""
    if url.startswith("/"):
        key = (parse_qs(urlparse(url).query).get("id") or [""])[0]
        target = links.get(key, "")
        return target if target.startswith("http") else ""
    return url


def build_app_data(items, links):
    """Slim catalog for the Android app (app-data.json). Same titles, posters,
    descriptions and episode links as the website - links are base64-wrapped like
    the site's own download map. Duplicate ids keep the last entry (same rule as
    the website pages)."""
    out = []
    for it in unique_by_id(items):
        eps = []
        for key, label, quals in download_entries(it):
            q = {}
            for name, url in quals.items():
                url = resolve_app_url(url, links)
                if url:
                    q[name] = base64.b64encode(url.encode("utf-8")).decode("ascii")
            if q:
                eps.append({"k": key, "l": "Full Video" if key == "main" else label, "q": q})
        rec = {
            "id": it["id"], "title": it.get("title", ""), "category": it.get("category", ""),
            "season": it.get("season", ""), "poster": it.get("poster", ""),
            "rating": it.get("rating", ""), "genres": it.get("genres", []),
            "quality_tag": it.get("quality_tag", ""), "episode_tag": it.get("episode_tag", ""),
            "languages": it.get("languages", []), "runtime": it.get("runtime", ""),
            "subtitle": it.get("subtitle", ""), "episodes": it.get("episodes", ""),
            "type": it.get("type", ""), "description": it.get("description", ""),
            "year": it.get("year", ""), "trending": bool(it.get("trending")),
            "ongoing": bool(it.get("ongoing")), "eps": eps,
        }
        out.append(rec)
    return {"v": 1, "site": "HindiAnimestuff", "items": out}


def write_app_data_json(items):
    links_path = ROOT / "links.json"
    links = json.loads(links_path.read_text(encoding="utf-8")) if links_path.exists() else {}
    payload = json.dumps(build_app_data(items, links), ensure_ascii=False, separators=(",", ":"))
    (OUTPUT_DIR / "app-data.json").write_text(payload, encoding="utf-8")


def base_title_key(item):
    """Normalize title for grouping seasons of the same show."""
    t = item.get("title", "")
    t = re.sub(r"\s*Season\s*\d+.*$", "", t, flags=re.I).strip()
    t = re.sub(r"\s*S\d+.*$", "", t, flags=re.I).strip()
    return t.lower()


def related_seasons_for(item, items):
    key = base_title_key(item)
    seasons = [i for i in items if base_title_key(i) == key and i.get("episode_links")]
    seasons.sort(key=lambda i: i.get("season") or "")
    return seasons


def related_by_genre(item, items, limit=6):
    genres = set(item.get("genres") or [])
    if not genres:
        return []
    scored = []
    for i in items:
        if i["id"] == item["id"]:
            continue
        overlap = len(genres & set(i.get("genres") or []))
        if overlap:
            scored.append((overlap, _safe_float(i.get("rating")), i))
    scored.sort(key=lambda x: (x[0], x[1]), reverse=True)
    return [x[2] for x in scored[:limit]]


def _safe_float(val):
    try:
        return float(val)
    except (TypeError, ValueError):
        return 0.0


def slugify(text):
    text = text.strip().lower()
    text = re.sub(r"&", " and ", text)
    text = re.sub(r"[^a-z0-9]+", "-", text)
    return text.strip("-")


def collect_genres(items):
    """Unique {name, slug} list of every genre across the whole catalog, A-Z."""
    seen = {}
    for i in items:
        for g in i.get("genres", []):
            g = g.strip()
            if not g:
                continue
            slug = slugify(g)
            if slug not in seen:
                seen[slug] = g
    return [{"name": seen[s], "slug": s} for s in sorted(seen, key=lambda s: seen[s].lower())]


def brand_parts(site_name):
    words = site_name.split(" ")
    if len(words) >= 2:
        return " ".join(words[:-1]) + " ", words[-1]
    if len(site_name) > 4:
        return site_name[:-4], site_name[-4:]
    return site_name, ""


def compute_build_version():
    """A short hash of everything that actually affects the CSS/JS a
    browser needs to re-fetch (assets + templates). Used as the ?v=...
    cache-busting query string.

    This used to be int(time.time()) -- a fresh number on literally every
    single run -- which meant every one of the 500+ generated pages had
    different HTML byte-for-byte on every build, even when nothing about
    the site had actually changed. Firebase Hosting diffs by content hash,
    so that forced a full re-upload of the whole site every time. Hashing
    the real inputs instead means unchanged pages stay byte-identical
    across builds, so only what actually changed gets uploaded.
    """
    h = hashlib.sha256()
    for f in sorted(ASSETS_DIR.rglob("*")):
        if f.is_file():
            h.update(str(f.relative_to(ASSETS_DIR)).encode("utf-8"))
            h.update(f.read_bytes())
    for f in sorted(TEMPLATES_DIR.rglob("*.html")):
        h.update(str(f.relative_to(TEMPLATES_DIR)).encode("utf-8"))
        h.update(f.read_bytes())
    return h.hexdigest()[:10]


def load_hdvb():
    """HD movies + series (hdvb-data.json). Missing file => no HD section content (the pages still build)."""
    if not HDVB_DATA_FILE.exists():
        return []
    try:
        data = json.loads(HDVB_DATA_FILE.read_text(encoding="utf-8-sig"))
    except Exception as exc:  # noqa: BLE001
        print(f"WARNING: hdvb-data.json could not be read ({exc}) - HD section skipped")
        return []
    items = data.get("items", data) if isinstance(data, dict) else data
    out = []
    for it in unique_by_id(items):
        if not it.get("id") or not it.get("title") or not (it.get("player") or {}).get("embed"):
            continue
        it.setdefault("category", "movies")
        it.setdefault("genres", [])
        it.setdefault("industry", [])
        it.setdefault("languages", ["Hindi"])
        it.setdefault("cast", [])
        it.setdefault("directors", [])
        out.append(it)
    return out


def hd_cfg_for(item):
    pl = item.get("player") or {}
    audios = [a for a in (pl.get("audios") or []) if a]        # only what the PLAYER offers (never guessed from the page)
    return {
        "id": item["id"],
        "title": item["title"],
        "type": item.get("type") or ("TV Series" if item.get("category") == "series" else "Movie"),
        "embed": pl.get("embed", ""),
        "imdb": pl.get("imdb") or item.get("imdb", ""),
        "controls": pl.get("controls") or HD_CONTROLS,
        "seasons": [{"n": int(s.get("n", i + 1)), "episodes": int(s.get("episodes") or 0)} for i, s in enumerate(pl.get("seasons") or [])],
        "audios": audios,
        "tvParams": pl.get("tv_params") or HD_TV_PARAMS,
        "langParam": pl.get("lang_param") or HD_LANG_PARAM,
    }


def write_hd_assets(hd_items):
    """assets/<HD_DATA_JS_NAME>: small catalog (window.HD_ITEMS) for the HD hub, search and the recently-watched page.
    Always written (empty array when there is no HD data) so pages that load it never 404."""
    slim = []
    for i in hd_items:
        rec = {
            "id": i["id"], "title": i["title"], "poster": i.get("poster", ""), "type": i.get("type", ""),
            "category": i.get("category", ""), "year": i.get("year", ""), "rating": i.get("rating", ""),
        }
        if i.get("genres"):
            rec["genres"] = i["genres"]
        if i.get("industry"):
            rec["industry"] = i["industry"]
        slim.append(rec)
    js = "window.HD_ITEMS = " + json.dumps(slim, ensure_ascii=False, separators=(",", ":")) + ";\n"
    (OUTPUT_DIR / "assets" / HD_DATA_JS_NAME).write_text(js, encoding="utf-8")


def write_hd_app_data(hd_items):
    """Android app HD catalog (the anime app-data.json is untouched):
       hd-app-data.json      slim list  (id, title, category, type, year, poster, rating, genres)  - loaded when the HD tab opens
       hd-app/<id>.json      full detail (info + player embed + seasons/audios + url params)  - loaded when a title is opened"""
    slim = []
    d_dir = OUTPUT_DIR / "hd-app"
    d_dir.mkdir(exist_ok=True)
    for i in hd_items:
        cfg = hd_cfg_for(i)
        slim.append({
            "id": i["id"], "title": i["title"], "category": i.get("category", ""), "type": cfg["type"],
            "year": i.get("year", ""), "poster": i.get("poster", ""), "rating": i.get("rating", ""),
            "genres": (i.get("genres") or [])[:3] + (i.get("industry") or [])[:1],
        })
        full = {
            "id": i["id"], "title": i["title"], "category": i.get("category", ""), "type": cfg["type"],
            "year": i.get("year", ""), "poster": i.get("poster", ""), "rating": i.get("rating", ""),
            "genres": i.get("genres", []), "industry": i.get("industry", []), "languages": i.get("languages", []),
            "runtime": i.get("runtime", ""), "release_date": i.get("release_date", ""), "country": i.get("country", ""),
            "tagline": i.get("tagline", ""), "description": i.get("description", ""),
            "directors": i.get("directors", []), "cast": i.get("cast", [])[:12],
            "embed": cfg["embed"], "imdb": cfg["imdb"], "seasons": cfg["seasons"], "audios": cfg["audios"],
            "tv_params": cfg["tvParams"], "lang_param": cfg["langParam"], "controls": cfg["controls"],
        }
        (d_dir / f"{i['id']}.json").write_text(json.dumps(full, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    payload = json.dumps({"v": 1, "site": "HindiAnimestuff-HD", "items": slim}, ensure_ascii=False, separators=(",", ":"))
    (OUTPUT_DIR / "hd-app-data.json").write_text(payload, encoding="utf-8")


def render_all():
    data = load_data()
    site_name = data.get("site_name", "MovieSite")
    items = data.get("items", [])
    for _it in items:
        _it["ongoing"] = is_ongoing(_it)          # derived once, used by every page + app-data.json
    head, tail = brand_parts(site_name)

    env = build_env()
    clean_output()
    copy_assets()
    copy_root_static_files()
    write_data_js(items)
    write_download_data_js(items)
    write_config_js()
    write_app_data_json(items)  # served at /app-data.json - the Android app reads this

    all_genres = collect_genres(items)

    common_ctx = {
        "site_name": site_name,
        "brand_head": head,
        "brand_tail": tail,
        "all_genres": all_genres,
        "build_version": compute_build_version(),
        "telegram_join_url": TELEGRAM_JOIN_URL,
        "apk_url": APK_URL,
        "repo_url": REPO_URL,
        "config_js": CONFIG_JS_NAME,
        "ad_config": AD_CONFIG,
        "copyright_year": datetime.now().year,
        "site_data_js": SITE_DATA_JS_NAME,
        "download_data_js": DOWNLOAD_DATA_JS_NAME,
        "hd_data_js": HD_DATA_JS_NAME,
        "hd_per_page": HD_PER_PAGE,
    }

    # Precompute download availability so homepage hero CTAs can deep-link
    for _it in items:
        _it["has_download_page"] = bool(download_entries(_it))

    # ---- Homepage: ANIME ONLY (no Hollywood/Bollywood movies/series) ----
    anime_items = [i for i in items if i.get("category") == "anime"]

    trending_flagged = [i for i in anime_items if i.get("trending")]
    if trending_flagged:
        hero_items = trending_flagged[:HERO_CAROUSEL_MAX]
    elif anime_items:
        hero_items = [max(anime_items, key=lambda i: _safe_float(i.get("rating")))]
    else:
        hero_items = []

    # Top 10 rated Anime Movies (type == "Movie" within the anime category)
    top_anime_movies = sorted(
        (i for i in anime_items if i.get("type") == "Movie"),
        key=lambda i: _safe_float(i.get("rating")),
        reverse=True,
    )[:10]

    # First page of the URL-driven listing is pre-rendered; pagination.js does the rest.
    listing_all = [i for i in unique_by_id(items) if i.get("category") == "anime"]
    listing_ctx = {
        "listing_items": listing_all[:PER_PAGE],
        "listing_total": len(listing_all),
        "per_page": PER_PAGE,
    }

    ongoing_all = [i for i in unique_by_id(items) if i.get("category") == "anime" and i.get("ongoing")]

    tpl = env.get_template("index.html")
    html = tpl.render(**common_ctx, **listing_ctx, items=anime_items, active="home",
                       hero_items=hero_items, top_anime_movies=top_anime_movies,
                       ongoing_items=ongoing_all[:10], ongoing_total=len(ongoing_all),
                       root_prefix="", asset_prefix="")
    (OUTPUT_DIR / "index.html").write_text(html, encoding="utf-8")

    # ---- pagination.html: dedicated paginated browse/search page (same JS as the homepage) ----
    tpl = env.get_template("pagination.html")
    html = tpl.render(**common_ctx, **listing_ctx, active="", root_prefix="", asset_prefix="")
    (OUTPUT_DIR / "pagination.html").write_text(html, encoding="utf-8")

    # ---- Category pages: anime.html / movies.html / series.html ----
    for cat, label in CATEGORY_LABELS.items():
        cat_items = [i for i in items if i.get("category") == cat]
        tpl = env.get_template("category.html")
        html = tpl.render(**common_ctx, items=cat_items, active=cat,
                           category_label=label,
                           root_prefix="", asset_prefix="")
        (OUTPUT_DIR / f"{cat}.html").write_text(html, encoding="utf-8")

    # ---- Ongoing page: anime whose episodes are still being added ----
    tpl = env.get_template("category.html")
    html = tpl.render(**common_ctx, items=ongoing_all, active="ongoing",
                       category_label="Ongoing", root_prefix="", asset_prefix="")
    (OUTPUT_DIR / "ongoing.html").write_text(html, encoding="utf-8")

    # ---- Trending page: ANIME ONLY, highest-rated first (auto-updates
    #      whenever ratings/new anime change — no manual flag needed) ----
    trending_items = sorted(anime_items, key=lambda i: _safe_float(i.get("rating")), reverse=True)[:TRENDING_TARGET_COUNT]
    tpl = env.get_template("category.html")
    html = tpl.render(**common_ctx, items=trending_items, active="trending",
                       category_label="Trending", root_prefix="", asset_prefix="")
    (OUTPUT_DIR / "trending.html").write_text(html, encoding="utf-8")

    # ---- Favourites shell (client-rendered) ----
    tpl = env.get_template("favourites.html")
    html = tpl.render(**common_ctx, active="favourites", root_prefix="", asset_prefix="")
    (OUTPUT_DIR / "favourites.html").write_text(html, encoding="utf-8")

    # ---- Recently Watched (replaces the old Watchlist; client-rendered, synced to the account when logged in) ----
    tpl = env.get_template("recent.html")
    html = tpl.render(**common_ctx, active="recent", root_prefix="", asset_prefix="")
    (OUTPUT_DIR / "recent.html").write_text(html, encoding="utf-8")
    # old /watchlist.html links keep working (redirect to recent.html)
    tpl = env.get_template("watchlist.html")
    html = tpl.render(**common_ctx, active="recent", root_prefix="", asset_prefix="")
    (OUTPUT_DIR / "watchlist.html").write_text(html, encoding="utf-8")

    # ---- HD movies + series (own data file, own pages; the anime pages above are not affected) ----
    hd_items = load_hdvb()
    (OUTPUT_DIR / "hd").mkdir(exist_ok=True)
    write_hd_assets(hd_items)
    write_hd_app_data(hd_items)
    tpl = env.get_template("hd_home.html")
    html = tpl.render(**common_ctx, active="hd", root_prefix="", asset_prefix="")
    (OUTPUT_DIR / "hd.html").write_text(html, encoding="utf-8")
    tpl = env.get_template("hd_watch.html")
    for hd in hd_items:
        genres = set(hd.get("genres") or [])
        scored = []
        for other in hd_items:
            if other["id"] == hd["id"]:
                continue
            ov = len(genres & set(other.get("genres") or []))
            if ov and other.get("category") == hd.get("category"):
                scored.append((ov, _safe_float(other.get("rating")), other))
        scored.sort(key=lambda x: (x[0], x[1]), reverse=True)
        html = tpl.render(
            **common_ctx, item=hd, hd_cfg=hd_cfg_for(hd), is_series=hd.get("category") == "series",
            related_items=[x[2] for x in scored[:12]], active="hd", root_prefix="../", asset_prefix="../",
        )
        (OUTPUT_DIR / "hd" / f"{hd['id']}.html").write_text(html, encoding="utf-8")
    print(f"HD section: {len(hd_items)} titles ({sum(1 for i in hd_items if i.get('category') == 'series')} series)")

    # ---- hidden admin dashboard (view counter) - not linked from any page ----
    tpl = env.get_template("admin.html")
    (OUTPUT_DIR / ADMIN_PAGE_NAME).write_text(tpl.render(**common_ctx), encoding="utf-8")
    print(f"Admin page: /{ADMIN_PAGE_NAME}   (keep this address private)")

    # ---- How to Download / Report pages (dedicated templates) ----
    tpl = env.get_template("how_to_download.html")
    html = tpl.render(**common_ctx, active="howto", root_prefix="", asset_prefix="")
    (OUTPUT_DIR / "how-to-download.html").write_text(html, encoding="utf-8")

    tpl = env.get_template("report.html")
    html = tpl.render(**common_ctx, active="report", root_prefix="", asset_prefix="")
    (OUTPUT_DIR / "report.html").write_text(html, encoding="utf-8")

    tpl = env.get_template("dmca.html")
    html = tpl.render(**common_ctx, active="dmca", root_prefix="", asset_prefix="")
    (OUTPUT_DIR / "dmca.html").write_text(html, encoding="utf-8")

    # ---- A-Z hub page ----
    tpl = env.get_template("browse_az.html")
    html = tpl.render(**common_ctx, active="az", root_prefix="", asset_prefix="",
                       letters=LETTERS)
    (OUTPUT_DIR / "browse-az.html").write_text(html, encoding="utf-8")

    # ---- A-Z per-letter pages (anime category, one level deep) ----
    anime_items = [i for i in items if i.get("category") == "anime"]
    tpl = env.get_template("letter.html")
    for letter in LETTERS:
        letter_items = sorted(
            [i for i in anime_items if i["title"].strip().upper().startswith(letter)],
            key=lambda i: i["title"].lower(),
        )
        html = tpl.render(**common_ctx, items=letter_items, active="az",
                           letter=letter, all_letters=LETTERS,
                           root_prefix="../", asset_prefix="../")
        (OUTPUT_DIR / "pages_az" / f"{letter.lower()}.html").write_text(html, encoding="utf-8")

    # ---- Genres hub page ----
    tpl = env.get_template("browse_genres.html")
    html = tpl.render(**common_ctx, active="genres", root_prefix="", asset_prefix="")
    (OUTPUT_DIR / "browse-genres.html").write_text(html, encoding="utf-8")

    # ---- Per-genre pages: genres/<slug>.html (across ALL categories) ----
    tpl = env.get_template("genre.html")
    for g in all_genres:
        genre_items = sorted(
            [i for i in items if g["name"] in i.get("genres", [])],
            key=lambda i: _safe_float(i.get("rating")),
            reverse=True,
        )
        html = tpl.render(**common_ctx, items=genre_items, active="genres",
                           genre=g, root_prefix="../", asset_prefix="../")
        (OUTPUT_DIR / "genres" / f"{g['slug']}.html").write_text(html, encoding="utf-8")

    # ---- Detail pages: pages/<id>.html ----
    # ALL categories (anime AND movies/series) now go through the single
    # "Download" button -> download/<id>.html -> file.html gate. Direct
    # quality hrefs are never rendered on the info page for anyone.
    tpl = env.get_template("detail.html")
    for item in items:
        entries = download_entries(item)
        item["has_download_page"] = bool(entries)
        item["has_watch_page"] = bool(playable_entries(item))
        if entries:
            quality_set = set()
            for _, _, quals in entries:
                quality_set.update(q for q, u in quals.items() if u)
            item["available_qualities"] = [q for q in ["480p", "720p", "1080p"] if q in quality_set]
        html = tpl.render(**common_ctx, item=item, active=item.get("category"),
                           root_prefix="../", asset_prefix="../")
        (OUTPUT_DIR / "pages" / f"{item['id']}.html").write_text(html, encoding="utf-8")

    # ---- Download pages (episode/part list + qualities), ALL categories ----
    tpl_dl = env.get_template("download_series.html")
    dl_count = 0
    for item in items:
        entries = download_entries(item)
        if not entries:
            continue
        related_seasons = related_seasons_for(item, items)
        related_items = related_by_genre(item, items, limit=6)
        html = tpl_dl.render(
            **common_ctx,
            item=item,
            entries=entries,
            is_episodic=bool(item.get("episode_links")),
            related_seasons=related_seasons,
            related_items=related_items,
            active=item.get("category"),
            root_prefix="../",
            asset_prefix="../",
        )
        (OUTPUT_DIR / "download" / f"{item['id']}.html").write_text(html, encoding="utf-8")
        dl_count += 1

    # ---- Watch / player pages: watch/<id>.html (in-browser player, episode list,
    #      info, related titles, Telegram CTA, comments) ----
    tpl_watch = env.get_template("watch.html")
    watch_count = 0
    for item in unique_by_id(items):  # same "last duplicate wins" rule the detail pages end up with
        p_entries = playable_entries(item)
        if not p_entries:
            continue
        html = tpl_watch.render(
            **common_ctx,
            item=item,
            p_entries=p_entries,
            player_cfg={
                "sid": item["id"],
                "title": item["title"],
                "season": item.get("season", ""),
                "eps": [{"key": k, "label": l, "q": qs} for k, l, qs in p_entries],
            },
            is_episodic=bool(item.get("episode_links")),
            related_seasons=[s for s in related_seasons_for(item, items) if playable_entries(s)],
            related_items=unique_by_id(related_by_genre(item, items, limit=24))[:12],
            active=item.get("category"),
            root_prefix="../",
            asset_prefix="../",
        )
        (OUTPUT_DIR / "watch" / f"{item['id']}.html").write_text(html, encoding="utf-8")
        watch_count += 1

    # ---- Single file-download intermediate page (dynamic via query + download-data.js) ----
    tpl_file = env.get_template("download_file.html")
    html = tpl_file.render(
        **common_ctx,
        active="",
        root_prefix="../",
        asset_prefix="../",
    )
    (OUTPUT_DIR / "download" / "file.html").write_text(html, encoding="utf-8")

    total_pages = 10 + len(items) + len(LETTERS) + len(all_genres) + dl_count + watch_count + 1
    _app = json.loads((OUTPUT_DIR / "app-data.json").read_text(encoding="utf-8"))["items"]
    print(f"app-data.json: {len(_app)} titles (this is what the Android app downloads)")
    print(f"Done. {len(items)} titles, {dl_count} download pages, {watch_count} watch pages, {len(all_genres)} genres, {total_pages} pages -> {OUTPUT_DIR}")
    print("Open output/index.html in a browser to preview.")


if __name__ == "__main__":
    render_all()
