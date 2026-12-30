#!/bin/sh
# Optional: download the website fonts once and commit them (then the GitHub Action doesn't need to download).
mkdir -p android/app/src/main/assets/fonts
curl -fL -o android/app/src/main/assets/fonts/DMSans.ttf "https://github.com/google/fonts/raw/main/ofl/dmsans/DMSans%5Bopsz%2Cwght%5D.ttf"
curl -fL -o android/app/src/main/assets/fonts/SpaceGrotesk.ttf "https://github.com/google/fonts/raw/main/ofl/spacegrotesk/SpaceGrotesk%5Bwght%5D.ttf"
ls -la android/app/src/main/assets/fonts
