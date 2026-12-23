#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
source ./env.sh
python3 scripts/render.py
mkdir -p "$LAB/artifacts"
target=${1:-all}
case "$target" in
  test)
    node --test tests/suite.test.js | tee reports/node-tests.txt
    python3 tests/browser.py | tee reports/browser-tests.txt ;;
  android)
    cd demos/android
    ./gradlew assembleDebug
    cp build/outputs/apk/debug/owvr-debug.apk "$LAB/artifacts/OpenWalnutVoiceRing-Android.apk" ;;
  all)
    for platform in test android; do
      "$LAB/scripts/build.sh" "$platform"
    done ;;
  *) echo 'Choose test, android or all'; exit 2 ;;
esac
