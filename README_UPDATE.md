# HindiAnimestuff — update (HD movies/series, Recently Watched, admin views, app look)

Copy the folders in this zip over your project (same paths). Nothing else of the anime system is touched
(anime data.json, app-data.json, player.js, watch/detail pages, scraper flow all stay as they were).

## 1) Scraper  (linkcleaner.js — separate download)
    /hdvb Dhurandhar                  movie / series -> hdvb-data.json   (NOT data.json)
    /hdvb Game of Thrones 2011
    /hdvb https://hdmovieshome.in/191940-dhurandhar.html
    /hdvb-all [--movies|--series] [--pages 5] [--limit 200] [--genres] [--dry]
    /hdvb-list [naam]   /hdvb-remove <naam|id>   /hdvb-set <naam> seasons 10,10,8   /hdvb-probe <naam|imdb>
    /tooniboy ...   now takes info from tooniboy itself when ToonHub has none.
Put the created `hdvb-data.json` next to generate.py (a sample is included: hdvb-data.sample.json).

## 2) Build + deploy the site
    python generate.py          # makes hd.html, hd/<id>.html, recent.html, hd-app-data.json, hd-app/<id>.json, admin page
    firebase deploy

## 3) Player buttons (language / season / episode) — ONE thing to verify
The video is the embedded player (iframe). The buttons are drawn OUTSIDE it (site + app) and only change the player URL:
    series   ->  <embed>?season=2&episode=5          (HD_TV_PARAMS in generate.py)
    language ->  &lang=Hindi                          (HD_LANG_PARAM in generate.py)
I could not open the player from my side, so these parameter names are the standard guess. Test once with a series:
open hd/<series>.html, press Play, pick Season 2 / Episode 5. If the player ignores it, tell me what the player's own
URL looks like when you pick S2E5 inside it (or send Files/hdvb-debug/<imdb>.html made by /hdvb-probe) and I will set the names.
Seasons/episodes come from the player when it exposes them; otherwise set them by hand:  /hdvb-set Game of Thrones seasons 10,10,10,10,10,10,7,6
Without season info the page still plays; the player's own controls remain inside it.

## 4) Admin (view counter)  — hidden page
* Address: /adm-q7x3k9w2.html  (rename ADMIN_PAGE_NAME in generate.py). It is not linked anywhere and is noindex.
* Log in there with the e-mail in ADMIN_EMAILS (Google or e-mail/password).
* REQUIRED once: open firestore.rules, put your admin e-mail in isAdmin(), then Firebase Console > Firestore > Rules > Publish.
  (Rules let anyone add +1 to counters; only you can read them.)
* Shows total / today / 7 / 30 days, visitors, a daily chart and top pages. The Android app counts too.

## 5) Recently Watched (replaces Watchlist)
Site: menu / bottom bar / account box now say Recently Watched; home gets a "Continue Watching" row; watching an anime
episode or an HD title is recorded automatically (also synced to the account). /watchlist.html redirects to /recent.html.
App: Recent tab, Continue Watching on Home, synced to the same account field.

## 6) Android app
New: HD Movies & Series (list, search, player with language/season/episode buttons outside the player), Recent tab,
Continue Watching, quick tiles, floating glass bottom bar, new Menu. The site look is unchanged.
IMPORTANT: I have no Android compiler here, so the Kotlin was checked by reading only. Build it (GitHub Action / Android Studio)
and send me the first error text if there is one — they are normally one-line fixes.
No app asset needs re-exporting: the app downloads hd-app-data.json from the site.

## Security note
Your zip contained telegram_token.txt (and generate.py has an admin password fallback). Don't share the zip publicly and
rotate the Telegram token if it ever left your machine.
