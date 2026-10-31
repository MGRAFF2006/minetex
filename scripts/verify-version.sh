#!/usr/bin/env bash
set -euo pipefail

minecraft_version=${1:?Usage: scripts/verify-version.sh MINECRAFT_VERSION}
[[ "$minecraft_version" =~ ^[0-9]+(\.[0-9]+)+$ ]] || {
    echo 'Expected an exact stable Minecraft version.' >&2
    exit 2
}
cd "$(dirname "${BASH_SOURCE[0]}")/.."
evidence_dir="build/smoke/$minecraft_version"
mkdir -p "$evidence_dir"
if [[ -f "$evidence_dir/verified.json" ]]; then
    mv "$evidence_dir/verified.json" "$evidence_dir/verified.previous.json"
fi
rm -f "$evidence_dir/fabric.png.passed" "$evidence_dir/forge.png.passed"
target_loaders=$(python3 - "$minecraft_version" <<'PY'
import json
from pathlib import Path
import sys
targets = json.loads(Path('versions.json').read_text())
legacy = Path('compat/versions.json')
if legacy.exists():
    targets.update(json.loads(legacy.read_text()))
target = targets[sys.argv[1]]
loaders = target.get('loaders', ['fabric', 'forge'])
assert loaders and all(loader in ('fabric', 'forge') for loader in loaders), 'Invalid loader list'
print(' '.join(loaders))
PY
)
read -r -a loaders <<< "$target_loaders"
./gradlew build -Pminecraft_version="$minecraft_version" --max-workers=1 --no-daemon \
    > "$evidence_dir/build.log" 2>&1
if [[ " $target_loaders " == *" forge "* ]]; then
    python3 scripts/check-forge-preparation.py "$minecraft_version"
fi

for loader in "${loaders[@]}"; do
    mkdir -p "$loader/run/smoke-$minecraft_version"
    cat > "$loader/run/smoke-$minecraft_version/options.txt" <<'OPTIONS'
soundCategory_master:0.0
narrator:0
pauseOnLostFocus:false
maxFps:30
OPTIONS
    native_client_args=()
    if [[ "$minecraft_version" == '1.19' && "$loader" == 'forge' \
            && -n "${MINETEX_FORGE_NATIVE_CLIENT_ROOT:-}" ]]; then
        native_client_args+=("-PforgeNativeClientRoot=$MINETEX_FORGE_NATIVE_CLIENT_ROOT")
    fi
    LIBGL_ALWAYS_SOFTWARE=1 ALSOFT_DRIVERS=null timeout 300s \
        xvfb-run -a -s '-screen 0 1280x720x24 -nolisten tcp' \
        ./gradlew ":$loader:runClient" -Psmoke -Pminecraft_version="$minecraft_version" \
            "${native_client_args[@]}" --max-workers=1 --no-daemon > "$evidence_dir/$loader.log" 2>&1
    python3 - "$evidence_dir" "$loader" <<'PY'
from pathlib import Path
import sys
folder, loader = Path(sys.argv[1]), sys.argv[2]
assert (folder / f'{loader}.png.passed').is_file(), f'{loader}: no fresh smoke marker'
assert (folder / f'{loader}.png').is_file(), f'{loader}: no screenshot'
log = (folder / f'{loader}.log').read_text()
assert 'MINETEX_SMOKE PASS' in log, f'{loader}: no smoke success log'
assert 'MINETEX_SMOKE reached natural TitleScreen' in log, f'{loader}: normal startup not verified'
assert 'Missing metadata in pack mod:minetex' not in log, f'{loader}: broken MineTeX resources'
assert 'LoadingErrorScreen' not in log, f'{loader}: mod loading error screen'
PY
done

python3 - "$minecraft_version" "${loaders[@]}" <<'PY'
from pathlib import Path
from zipfile import ZipFile
import json
import sys
import tomllib
version = sys.argv[1]
mod_version = next(line.split('=', 1)[1] for line in Path('gradle.properties').read_text().splitlines()
                   if line.startswith('mod_version='))
artifacts = {}
targets = json.loads(Path('versions.json').read_text())
legacy = Path('compat/versions.json')
if legacy.exists():
    targets.update(json.loads(legacy.read_text()))
target = targets[version]
for loader in sys.argv[2:]:
    srg = loader == 'forge' and target.get('forge_srg', False)
    if srg:
        import subprocess
        subprocess.run([sys.executable, 'scripts/check-forge-srg.py', version], check=True)
        subprocess.run([sys.executable, 'scripts/check-forge-srg-fixture.py', version], check=True)
    classifier = '-srg' if srg else ''
    path = Path(f'{loader}/build/{version}/libs/minetex-{loader}-{version}-{mod_version}{classifier}.jar')
    with ZipFile(path) as jar:
        names = jar.namelist()
        generated = Path(f'{loader}/build/{version}/generated/minetex-resource-pack/pack.mcmeta')
        assert json.loads(jar.read('pack.mcmeta')) == json.loads(generated.read_text()), \
            f'{loader}: packaged resource format differs from the selected game dependency'
        assert len(names) == len(set(names)), f'{loader}: duplicate jar entries'
        assert not any('smoke' in name.lower() for name in names), f'{loader}: leaked smoke fixture'
        assert 'dev/minetex/core/FormulaRenderer.class' in names, f'{loader}: missing math engine'
        if loader == 'fabric':
            metadata = json.loads(jar.read('fabric.mod.json'))
            assert metadata['depends']['minecraft'] == version
            assert len(metadata['jars']) == 3, 'missing bundled library/font jars'
        else:
            metadata = tomllib.loads(jar.read('META-INF/mods.toml').decode())
            dependency = next(item for item in metadata['dependencies']['minetex'] if item['modId'] == 'minecraft')
            assert dependency['versionRange'] == f'[{version}]'
            assert 'org/scilab/forge/jlatexmath/TeXFormula.class' in names
            if srg:
                config = json.loads(jar.read('minetex.mixins.json'))
                assert config['refmap'] == 'minetex.refmap.json'
                refmap = json.loads(jar.read(config['refmap']))
                assert refmap['mappings'] and refmap['data']['searge'], 'empty production refmap'
                assert 'smoke' not in json.dumps(refmap).lower(), 'leaked smoke refmap entries'
                assert 'fabric.mod.json' not in names, 'Fabric metadata leaked into Forge'
    artifacts[loader] = {'artifact': str(path), 'client_smoke': 'passed'}
    if srg:
        # A named development client cannot establish that the shipped SRG binary works.
        import hashlib
        proof_path = Path(f'build/smoke/{version}/forge-srg-runtime.json')
        assert proof_path.is_file(), 'Missing separate packaged Forge SRG runtime proof'
        proof = json.loads(proof_path.read_text())
        assert proof['minecraft'] == version and proof['production'] is True and proof['naming'] == 'srg'
        assert proof['forge'] == target['forge'], 'Packaged runtime proof used a different Forge pin'
        assert proof['artifact_sha256'] == hashlib.sha256(path.read_bytes()).hexdigest(), \
            'Packaged Forge runtime proof refers to a different artifact'
        folder = proof_path.parent
        assert (folder / 'forge-production.png').is_file(), 'Missing production-client screenshot'
        assert (folder / 'forge-production.png.passed').is_file(), 'Missing production-client smoke marker'
        log = (folder / 'forge-production.log').read_text()
        assert 'MINETEX_SMOKE PASS' in log and 'MINETEX_SMOKE reached natural TitleScreen' in log
        assert 'LoadingErrorScreen' not in log and 'Missing metadata in pack mod:minetex' not in log
        artifacts[loader]['packaged_runtime'] = 'passed'
Path(f'build/smoke/{version}/verified.json').write_text(json.dumps(
    {'minecraft': version, 'loaders': artifacts}, indent=2) + '\n')
print(f'PASS Minecraft {version}: {", ".join(artifacts)} builds, client smoke tests and packaged metadata')
PY
