#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
version=${1:-26.3}
case "$version" in 26.3|26.4|26.4.1) ;; *) echo 'Choose Minecraft 26.3, 26.4 or 26.4.1.' >&2; exit 2 ;; esac
baseline_dir=${MINETEX_SIGN_RELOAD_BASELINES:?Set MINETEX_SIGN_RELOAD_BASELINES to the preserved per-loader healthy-reload PNG directory}
folder="build/sign-smoke/$version"
mkdir -p "$folder"
for loader in fabric forge; do
    test -f "$baseline_dir/$loader-lifetime-healthy-reload.png"
    rm -f "$folder/$loader.png.reload-visual.passed"
done
./gradlew :fabric:signSmokeClasses :forge:classes -PsignSmoke -Pminecraft_version="$version" \
    --max-workers=1 --no-daemon --offline > "$folder/reload-visual-build.log" 2>&1
for loader in fabric forge; do
    mkdir -p "$loader/run/sign-smoke-$version"
    cat > "$loader/run/sign-smoke-$version/options.txt" <<'OPTIONS'
soundCategory_master:0.0
narrator:0
pauseOnLostFocus:false
maxFps:30
renderDistance:2
simulationDistance:2
guiScale:2
lang:en_us
OPTIONS
    MINETEX_SIGN_RELOAD_VISUAL=1 MINETEX_SIGN_DETAILS=0 MINETEX_SIGN_LIFETIME=0 MINETEX_SIGN_INTERACTION=0 \
        MINETEX_SIGN_RELOAD_BASELINE="$baseline_dir/$loader-lifetime-healthy-reload.png" \
        LIBGL_ALWAYS_SOFTWARE=1 ALSOFT_DRIVERS=null timeout 300s \
        xvfb-run -a -s '-screen 0 1280x720x24 -nolisten tcp' \
        ./gradlew ":$loader:runClient" -PsignSmoke -Pminecraft_version="$version" \
        --max-workers=1 --no-daemon --offline > "$folder/$loader-reload-visual.log" 2>&1
    python3 - "$folder" "$loader" "$baseline_dir" <<'PY'
from pathlib import Path
import hashlib
import json
import sys
folder, loader, baseline = Path(sys.argv[1]), sys.argv[2], Path(sys.argv[3])
assert (folder / f'{loader}.png.reload-visual.passed').is_file(), 'fresh completed-world marker missing'
log = (folder / f'{loader}-reload-visual.log').read_text()
for expected in ['natural TitleScreen', 'RELOAD_VISUAL PASS', 'actual old sky-ground capture rejected',
                 'post-reload positive projected formula ink=']:
    assert expected in log, expected
assert 'MINETEX_SIGN_SMOKE FAIL' not in log and 'LoadingErrorScreen' not in log
report_path = folder / f'{loader}-reload-visual.json'
report = json.loads(report_path.read_text())
assert report['old_capture_rejected'] is True
assert report['positive_ink_pixels'] >= 2 and report['custom_formula_boxes'] == 1
assert report['completed_world_frames_after_reload'] >= 2
assert report['force_unicode'] is True and report['language'] == 'de_de'
image = folder / f'{loader}-reload-visual.png'
assert image.is_file()
report['positive_png_sha256'] = hashlib.sha256(image.read_bytes()).hexdigest()
old = baseline / f'{loader}-lifetime-healthy-reload.png'
report['negative_png_sha256'] = hashlib.sha256(old.read_bytes()).hexdigest()
report_path.write_text(json.dumps(report, indent=2) + '\n')
print(f'PASS {loader}: old capture rejected, completed post-reload frame contains custom formula ink')
PY
done
