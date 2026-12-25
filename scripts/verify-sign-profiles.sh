#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
profile=${1:?Usage: scripts/verify-sign-profiles.sh details\|lifetime\|interaction [version]}
version=${2:-26.3}
case "$version" in 26.3|26.4|26.4.1) ;; *) echo 'Choose Minecraft 26.3, 26.4 or 26.4.1.' >&2; exit 2 ;; esac
case "$profile" in
    details) flag=MINETEX_SIGN_DETAILS ;;
    lifetime) flag=MINETEX_SIGN_LIFETIME ;;
    interaction) flag=MINETEX_SIGN_INTERACTION ;;
    *) echo 'Choose details, lifetime or interaction.' >&2; exit 2 ;;
esac
folder="build/sign-smoke/$version"
mkdir -p "$folder"
read -r -a loaders <<< "${MINETEX_SIGN_LOADERS:-fabric forge}"
[[ ${#loaders[@]} -gt 0 ]] || { echo 'Select at least one loader.' >&2; exit 2; }
tasks=()
for loader in "${loaders[@]}"; do
    case "$loader" in
        fabric) tasks+=(':fabric:signSmokeClasses') ;;
        forge) tasks+=(':forge:classes') ;;
        *) echo "Invalid loader: $loader" >&2; exit 2 ;;
    esac
    rm -f "$folder/$loader.png.$profile.passed"
done
./gradlew "${tasks[@]}" -PsignSmoke -Pminecraft_version="$version" --max-workers=1 --no-daemon --offline \
    > "$folder/$profile-build.log" 2>&1
for loader in "${loaders[@]}"; do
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
    env MINETEX_SIGN_DETAILS=0 MINETEX_SIGN_LIFETIME=0 MINETEX_SIGN_INTERACTION=0 "$flag=1" \
        LIBGL_ALWAYS_SOFTWARE=1 ALSOFT_DRIVERS=null timeout 900s \
        xvfb-run -a -s '-screen 0 1280x720x24 -nolisten tcp' \
        ./gradlew ":$loader:runClient" -PsignSmoke -Pminecraft_version="$version" \
        --max-workers=1 --no-daemon --offline > "$folder/$loader-$profile.log" 2>&1
    python3 - "$folder" "$loader" "$profile" <<'PY'
from pathlib import Path
import json
import sys
folder, loader, profile = Path(sys.argv[1]), sys.argv[2], sys.argv[3]
assert (folder / f'{loader}.png.{profile}.passed').is_file(), f'{loader}/{profile}: no fresh marker'
log = (folder / f'{loader}-{profile}.log').read_text()
assert 'LoadingErrorScreen' not in log
assert 'MINETEX_SIGN_SMOKE FAIL' not in log and 'MINETEX_SIGN_LIFETIME FAIL' not in log
assert 'MINETEX_SIGN_INTERACTION FAIL' not in log
manifest = json.loads((folder / f'{loader}-{profile}.json').read_text())
if profile == 'details':
    assert 'DETAILS_SLICE PASS captures=88' in log
    assert len(manifest['captures']) == len(set(manifest['captures'])) == 88
    expected = set()
    for variant in ['standing', 'wall', 'hanging', 'wall-hanging']:
        for case in ['fit-red', 'fit-black', 'fit-unlit', 'fit-night', 'fit-far', 'fit-scope', 'fit-third',
                     'invalid', 'unsupported', 'oversized', 'obfuscated']:
            distance = 17 if case in ['fit-black', 'fit-far', 'fit-scope', 'fit-third'] else 2
            expected.update(f'{loader}-{variant}-{case}-{face}-{distance}m.png' for face in ['front', 'back'])
    assert set(manifest['captures']) == expected
    for name in manifest['captures']:
        assert (folder / name).is_file()
        state = name[len(loader) + 1:-4]
        assert f'MINETEX_SIGN_SMOKE captured {state};' in log
elif profile == 'lifetime':
    assert 'LIFETIME PASS after actual shutdown' in log
    assert manifest['cycles'] == 129
    assert 0 < manifest['native_texture_ids'] <= 128
    assert 0 < manifest['byte_refusal_before_count'] < 128
    assert manifest['byte_refusal_before_bytes'] <= 8 * 1024 * 1024
    assert manifest['byte_refusal_before_bytes'] + manifest['byte_refusal_candidate_bytes'] > 8 * 1024 * 1024
    assert 'actual-shutdown-after-both-renderers-released-all-poisoned-fonts-and-views' in manifest['gates']
    for index in range(6):
        assert (folder / f'{loader}-lifetime-success-panorama/screenshots/panorama_{index}.png').is_file()
elif profile == 'interaction':
    assert 'MINETEX_SIGN_INTERACTION PASS captures=28' in log
    assert len(manifest['captures']) == len(set(manifest['captures'])) == 28
    assert 'saved-experimental-confirm' in manifest['captures']
    for name in manifest['captures']:
        assert (folder / f'{loader}-interaction-{name}.png').is_file()
        assert f'MINETEX_SIGN_INTERACTION captured {name}' in log
print(f'PASS {loader}/{profile}: actual-client assertions and fresh final marker')
PY
done
