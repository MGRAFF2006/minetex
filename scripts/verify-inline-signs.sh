#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
version=${1:-26.3}
case "$version" in 26.3|26.4|26.4.1) ;; *) echo 'Sign verification targets Minecraft 26.3, 26.4 and 26.4.1.' >&2; exit 2 ;; esac
evidence_dir="build/sign-smoke/$version"
mkdir -p "$evidence_dir"
read -r -a loaders <<< "${MINETEX_SIGN_LOADERS:-fabric forge}"
[[ ${#loaders[@]} -gt 0 ]] || { echo 'Select at least one loader.' >&2; exit 2; }
tasks=()
fixture_tasks=()
for loader in "${loaders[@]}"; do
    [[ "$loader" == fabric || "$loader" == forge ]] || { echo "Invalid loader: $loader" >&2; exit 2; }
    tasks+=(":$loader:build")
    if [[ "$loader" == fabric ]]; then fixture_tasks+=(':fabric:signSmokeClasses'); else fixture_tasks+=(':forge:classes'); fi
    rm -f "$evidence_dir/$loader.png.world-slice.passed"
done
if [[ -f "$evidence_dir/world-verified.json" ]]; then
    mv "$evidence_dir/world-verified.json" "$evidence_dir/world-verified.previous.json"
fi

# Produce clean release artifacts first, then compile both selected fixtures before any client.
./gradlew "${tasks[@]}" -Pminecraft_version="$version" --max-workers=1 --no-daemon --offline \
    > "$evidence_dir/build.log" 2>&1
./gradlew "${fixture_tasks[@]}" -PsignSmoke -Pminecraft_version="$version" --max-workers=1 --no-daemon --offline \
    > "$evidence_dir/fixture-build.log" 2>&1

for loader in "${loaders[@]}"; do
    run_dir="$loader/run/sign-smoke-$version"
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
    LIBGL_ALWAYS_SOFTWARE=1 ALSOFT_DRIVERS=null timeout 900s \
        xvfb-run -a -s '-screen 0 1280x720x24 -nolisten tcp' \
        ./gradlew ":$loader:runClient" -PsignSmoke -Pminecraft_version="$version" \
        --max-workers=1 --no-daemon --offline > "$evidence_dir/$loader.log" 2>&1
done

python3 - "$version" "${loaders[@]}" <<'PY'
from pathlib import Path
from zipfile import ZipFile
import hashlib
import json
import sys

version = sys.argv[1]
folder = Path(f'build/sign-smoke/{version}')
mod_version = next(line.split('=', 1)[1] for line in Path('gradle.properties').read_text().splitlines()
                   if line.startswith('mod_version='))
artifacts = {}
for loader in sys.argv[2:]:
    assert (folder / f'{loader}.png.world-slice.passed').is_file(), f'{loader}: no fresh world-slice marker'
    log = (folder / f'{loader}.log').read_text()
    assert 'MINETEX_SIGN_SMOKE natural TitleScreen' in log, f'{loader}: startup unverified'
    assert 'WORLD_SLICE PASS captures=64' in log, f'{loader}: incomplete world slice'
    assert 'MINETEX_SIGN_SMOKE FAIL' not in log and 'LoadingErrorScreen' not in log
    expected = []
    for variant in ['standing', 'wall', 'hanging', 'wall-hanging']:
        for face in ['front', 'back']:
            expected += [f'{variant}-fit-{face}-{view}' for view in ['1m', '2m', '4m', '2m-oblique']]
            expected += [f'{variant}-{case}-{face}-2m' for case in ['plain', 'dense', 'refused-with-valid', 'plain-overwide']]
    for name in expected:
        image = folder / f'{loader}-{name}.png'
        assert image.is_file() and image.stat().st_size > 0, f'{loader}: missing {name}'
        assert f'MINETEX_SIGN_SMOKE captured {name};' in log, f'{loader}: stale {name}'
    artifact = Path(f'{loader}/build/{version}/libs/minetex-{loader}-{version}-{mod_version}.jar')
    with ZipFile(artifact) as jar:
        names = jar.namelist()
        assert len(names) == len(set(names))
        assert not any('smoke' in name.lower() for name in names), f'{loader}: fixture leaked into release'
        for name in ['SignRendererMixin', 'SignLifecycleMixin', 'SignWorldRenderMixin']:
            assert f'dev/minetex/client/mixin/{name}.class' in names
        if loader == 'fabric':
            metadata = jar.read('fabric.mod.json').decode()
        else:
            metadata = jar.read('META-INF/MANIFEST.MF').decode()
        assert 'minetex-sign-smoke' not in metadata, f'{loader}: release references excluded fixture'
    backend = dict(line.split('=', 1) for line in (folder / f'{loader}-backend.txt').read_text().splitlines())
    assert 'llvmpipe' in backend['device'].lower()
    artifacts[loader] = {'sha256': hashlib.sha256(artifact.read_bytes()).hexdigest(),
                         'captures': len(expected), 'renderer': backend, 'world_slice': 'passed'}
(folder / 'world-verified.json').write_text(json.dumps({
    'minecraft': version, 'scope': 'first world-render slice only; full sign acceptance remains unverified',
    'loaders': artifacts,
}, indent=2) + '\n')
print('PASS first sign world-render slice; editor, filtering, lighting, budget and queued-failure gates remain separate')
PY
