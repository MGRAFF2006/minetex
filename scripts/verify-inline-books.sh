#!/usr/bin/env bash
set -euo pipefail

version=${1:-26.3}
case "$version" in 26.3|26.4|26.4.1) ;; *) echo 'Inline book verification targets Minecraft 26.3, 26.4 and 26.4.1.' >&2; exit 2 ;; esac
cd "$(dirname "${BASH_SOURCE[0]}")/.."
evidence_dir="build/inline-smoke/$version"
mkdir -p "$evidence_dir"
read -r -a loaders <<< "${MINETEX_INLINE_LOADERS:-fabric forge}"
[[ ${#loaders[@]} -gt 0 ]] || { echo 'Select at least one loader.' >&2; exit 2; }
for loader in "${loaders[@]}"; do
    [[ "$loader" == fabric || "$loader" == forge ]] || { echo "Invalid loader: $loader" >&2; exit 2; }
    rm -f "$evidence_dir/$loader.png.passed"
done
if [[ -f "$evidence_dir/verified.json" ]]; then
    mv "$evidence_dir/verified.json" "$evidence_dir/verified.previous.json"
fi

# Build the distributable without fixture source sets before launching instrumented clients.
tasks=()
for loader in "${loaders[@]}"; do tasks+=(":$loader:build"); done
./gradlew "${tasks[@]}" -Pminecraft_version="$version" --max-workers=1 --no-daemon --offline \
    > "$evidence_dir/build.log" 2>&1

for loader in "${loaders[@]}"; do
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
    # All windows and input belong to the disposable X server, never the user's desktop.
    LIBGL_ALWAYS_SOFTWARE=1 ALSOFT_DRIVERS=null timeout 900s \
        xvfb-run -a -s '-screen 0 1280x720x24 -nolisten tcp' \
        ./gradlew ":$loader:runClient" -PinlineSmoke -Pminecraft_version="$version" \
        --max-workers=1 --no-daemon --offline > "$evidence_dir/$loader.log" 2>&1
    python3 - "$evidence_dir" "$loader" <<'PY'
from pathlib import Path
import sys
folder, loader = Path(sys.argv[1]), sys.argv[2]
assert (folder / f'{loader}.png.passed').is_file(), f'{loader}: no fresh PASS marker'
log = (folder / f'{loader}.log').read_text()
assert 'MINETEX_INLINE_SMOKE PASS' in log, f'{loader}: client did not finish assertions'
assert 'MINETEX_INLINE_SMOKE reached natural TitleScreen' in log, f'{loader}: natural startup unverified'
assert 'MINETEX_INLINE_SMOKE red proof: blank formula rectangle rejected' in log, f'{loader}: ink negative control missing'
assert 'LoadingErrorScreen' not in log, f'{loader}: loader error screen'
assert 'Missing metadata in pack mod:minetex' not in log, f'{loader}: broken resource pack metadata'
assert 'MINETEX_INLINE_SMOKE FAIL' not in log, f'{loader}: failed assertion'
states = ['plain', 'mixed', 'hover', 'change-page', 'chat-clear', 'font-language-reload',
          'gui-scale', 'invalid-raw', 'unsupported-raw', 'oversized-raw', 'overflow-raw', 'overwide-raw', 'native-overhang-raw', 'wrapped',
          'pdf-entry', 'pdf-back', 'editor-raw', 'sign-source', 'signed-read', 'budget-raw', 'reopened',
          'lectern', 'lectern-page', 'lectern-replaced', 'lectern-taken', 'lectern-pdf-entry', 'lectern-reopened', 'world-closed']
for state in states:
    image = folder / f'{loader}-{state}.png'
    assert image.is_file() and image.stat().st_size > 0, f'{loader}: missing capture {state}'
    assert f'MINETEX_INLINE_SMOKE captured {state};' in log, f'{loader}: stale capture {state}'
PY
done

python3 - "$version" "${loaders[@]}" <<'PY'
from pathlib import Path
from zipfile import ZipFile
import hashlib
import json
import sys
version = sys.argv[1]
mod_version = next(line.split('=', 1)[1] for line in Path('gradle.properties').read_text().splitlines()
                   if line.startswith('mod_version='))
artifacts = {}
for loader in sys.argv[2:]:
    artifact = Path(f'{loader}/build/{version}/libs/minetex-{loader}-{version}-{mod_version}.jar')
    with ZipFile(artifact) as jar:
        names = jar.namelist()
        assert len(names) == len(set(names)), f'{loader}: duplicate jar entries'
        assert not any('smoke' in name.lower() for name in names), f'{loader}: verification fixture leaked into distributable'
        assert 'dev/minetex/document/client/DocumentReaderScreen.class' in names, f'{loader}: existing PDF reader missing'
        assert 'minetex-documents.mixins.json' in names, f'{loader}: existing PDF entries missing'
        assert 'dev/minetex/client/FormulaText.class' in names, f'{loader}: formula conversion missing'
        assert 'dev/minetex/client/FormulaGlyphs.class' in names, f'{loader}: formula registry missing'
    backend = dict(line.split('=', 1) for line in Path(f'build/inline-smoke/{version}/{loader}-backend.txt').read_text().splitlines())
    assert 'llvmpipe' in backend['device'].lower(), f'{loader}: software device unverified'
    artifacts[loader] = {'artifact': str(artifact), 'sha256': hashlib.sha256(artifact.read_bytes()).hexdigest(),
                         'client_smoke': 'passed', 'world': 'integrated test world', 'renderer': backend}
Path(f'build/inline-smoke/{version}/verified.json').write_text(json.dumps(
    {'minecraft': version, 'scope': 'read-only inline books and lecterns; signs unverified', 'loaders': artifacts}, indent=2) + '\n')
print(f'PASS Minecraft {version}: {", ".join(artifacts)} actual inline book/lectern clients and clean production artifacts')
PY
