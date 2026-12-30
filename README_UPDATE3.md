# Update 3 (fixed build) — App: OTT look (blue theme), HD playback fix

Copy over your project (same paths) and rebuild.  The WEBSITE is not touched.

## Build fix in this version
Ott.kt used the Pager without the Compose "opt-in" marker -> compile error
("This declaration needs opt-in ... ExperimentalFoundationApi"). Opt-in markers added to Ott.kt, Hd.kt, Ui.kt.

## If the GitHub build still fails
Open the failed run -> step "Build release APK" -> copy the red lines that start with  "e: file:///..."  (first 5-10 lines)
and send them. Those lines name the exact file + line.
