#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
CHROME="${CHROME:-/Applications/Google Chrome.app/Contents/MacOS/Google Chrome}"
if [[ ! -x "$CHROME" ]]; then
  echo "Chrome not found. Set CHROME to a Chromium-compatible browser executable." >&2
  exit 1
fi

cd "$PROJECT_DIR"
python3 render_evidence.py
BASE_URI="$(python3 -c 'from pathlib import Path; print((Path.cwd() / "screenshots").as_uri())')"
"$CHROME" --headless=new --disable-gpu --no-first-run \
  --user-data-dir=/private/tmp/pima-chrome-evidence \
  --window-size=1400,1200 \
  --screenshot="$PROJECT_DIR/screenshots/performance_comparison.png" \
  "$BASE_URI/performance_comparison.html"
"$CHROME" --headless=new --disable-gpu --no-first-run \
  --user-data-dir=/private/tmp/pima-chrome-evidence \
  --window-size=1400,700 \
  --screenshot="$PROJECT_DIR/screenshots/new_patient_predictions.png" \
  "$BASE_URI/new_patient_predictions.html"
test -s "$PROJECT_DIR/screenshots/performance_comparison.png"
test -s "$PROJECT_DIR/screenshots/new_patient_predictions.png"
echo "Saved screenshots in $PROJECT_DIR/screenshots"
