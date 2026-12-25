#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/.."
version=${1:-26.3}
case "$version" in 26.3|26.4|26.4.1) ;; *) echo 'Choose Minecraft 26.3, 26.4 or 26.4.1.' >&2; exit 2 ;; esac
evidence_dir="build/book-texture-cache/$version"
mkdir -p "$evidence_dir"
read -r -a loaders <<< "${MINETEX_INLINE_LOADERS:-fabric forge}"
[[ ${#loaders[@]} -gt 0 ]] || { echo 'Select at least one loader.' >&2; exit 2; }
for loader in "${loaders[@]}"; do
    [[ "$loader" == fabric || "$loader" == forge ]] || { echo "Invalid loader: $loader" >&2; exit 2; }
    rm -f "$evidence_dir/$loader.json.passed"
done
for loader in "${loaders[@]}"; do
    report="build/inline-smoke/$version/$loader.png.texture-cache.json"
    rm -f "$report" "$report.passed"
    run_dir="$loader/run/inline-smoke-$version"
    mkdir -p "$run_dir"
    cat > "$run_dir/options.txt" <<'OPTIONS'
soundCategory_master:0.0
narrator:0
pauseOnLostFocus:false
maxFps:30
renderDistance:2
simulationDistance:2
guiScale:2
lang:en_us
OPTIONS
    MINETEX_INLINE_TEXTURE_STRESS=1 LIBGL_ALWAYS_SOFTWARE=1 ALSOFT_DRIVERS=null timeout 300s \
        xvfb-run -a -s '-screen 0 1280x720x24 -nolisten tcp' \
        ./gradlew ":$loader:runClient" -PinlineSmoke -Pminecraft_version="$version" \
        --max-workers=1 --no-daemon --offline > "$evidence_dir/$loader.log" 2>&1
    python3 - "$report" "$evidence_dir" "$loader" <<'PY'
from pathlib import Path
import json
import sys
report, evidence, loader = Path(sys.argv[1]), Path(sys.argv[2]), sys.argv[3]
assert Path(str(report) + '.passed').is_file(), f'{loader}: no fresh texture-cache PASS marker'
result = json.loads(report.read_text())
assert result['sessions'] == result['fresh_fonts'] == 128, f'{loader}: incomplete close/reopen sequence'
assert 0 < result['unique_texture_keys'] <= 64, f'{loader}: unbounded native render-type keys'
assert result['unbaked_retirement'] == 'passed', f'{loader}: unbaked slots were not retired/reused'
log = (evidence / f'{loader}.log').read_text()
assert 'MINETEX_TEXTURE_CACHE reached natural TitleScreen' in log
assert 'MINETEX_TEXTURE_CACHE PASS' in log and 'MINETEX_TEXTURE_CACHE FAIL' not in log
assert 'LoadingErrorScreen' not in log
(evidence / f'{loader}.json').write_text(json.dumps(result, indent=2) + '\n')
(evidence / f'{loader}.json.passed').write_text('PASS\n')
print(f'PASS {loader}: {result}')
PY
done
