#!/bin/sh
# One command for every content update (new anime / episodes):
#   sh update.sh
#  1) builds the website + app-data.json   2) refreshes the catalog bundled in the APK
#  3) deploys to Firebase                  4) posts NEW episodes of ONGOING anime to the Telegram channel
# The Android app picks the new list up by itself - no new APK needed.
set -e
python generate.py
python export_app_data.py
firebase deploy --only hosting

# Telegram post (needs: node + imagemagick, and BOT_TOKEN env var or telegram_config.json). Never blocks the update.
if command -v node >/dev/null 2>&1 && { [ -n "$BOT_TOKEN" ] || [ -f telegram_config.json ]; }; then
  node generate-upload-banner.js --auto --post || echo "(telegram post skipped / failed - site + app are already updated)"
else
  echo "(telegram post skipped: node or BOT_TOKEN missing)"
fi
