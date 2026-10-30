#!/usr/bin/env bash
set -euo pipefail

version=${1:-26.3}
[[ "$version" == 26.3 ]] || { echo 'Local compilation is currently verified only on Minecraft 26.3.' >&2; exit 2; }
: "${TECTONIC:?Set TECTONIC to an existing Tectonic 0.17.0 executable with a prepared package cache}"
[[ -x "$TECTONIC" ]] || { echo 'TECTONIC must name an existing executable.' >&2; exit 2; }
cd "$(dirname "${BASH_SOURCE[0]}")/.."
export MINETEX_COMPILE_SMOKE=1
export MINETEX_COMPILE_PROJECT="$PWD/document-smoke/fixtures/full-document.tex"
export TECTONIC
python3 - "$version" <<'PYTHON'
from pathlib import Path
import shutil
import sys
for loader in ['fabric', 'forge']:
    run = Path(loader) / 'run' / f'document-smoke-{sys.argv[1]}'
    # Both locations belong only to this fixture. Do not follow links or touch
    # ordinary game directories while clearing prior compilation trials.
    for project in [run / 'minetex/documents/project', run / 'minetex/document-smoke-project']:
        if project.is_symlink():
            project.unlink()
        elif project.is_dir():
            shutil.rmtree(project)
for base in ['build/document-smoke', 'build/compile-smoke']:
    manifest = Path(base) / sys.argv[1] / 'compilation-verified.json'
    if manifest.exists():
        manifest.replace(manifest.with_name('compilation-verified.previous.json'))
PYTHON

# Preserve compiler-flow evidence separately from the frozen reader proof. Keep
# partial logs/captures too, so a failed real-client run remains diagnosable.
copy_evidence() {
    python3 - "$version" <<'PY'
from pathlib import Path
import shutil
import sys
source = Path('build/document-smoke') / sys.argv[1]
target = Path('build/compile-smoke') / sys.argv[1]
if source.exists():
    shutil.copytree(source, target, dirs_exist_ok=True)
PY
}
trap copy_evidence EXIT

# The existing runner compiles the import fixture offline, checks both packaged
# artifacts, and runs the entire original reader flow before the compiler flow.
# The product compile itself is triggered only by the harness's actual Compile
# button after explicitly selecting the local project and executable.
bash scripts/verify-documents.sh "$version"

python3 - "$version" <<'PY'
from pathlib import Path
from zipfile import ZipFile
import json
import sys
version = sys.argv[1]
folder = Path('build/document-smoke') / version
states = ['compile-missing-engine', 'compile-page-1-fit', 'compile-page-1-zoom',
          'compile-page-2-fit', 'compile-page-2-width', 'compile-source-error', 'compile-cancelled']
for loader in ['fabric', 'forge']:
    log = (folder / f'{loader}.log').read_text()
    assert 'MINETEX_DOCUMENT_SMOKE COMPILE PASS:' in log, f'{loader}: no actual compiler-flow success'
    assert 'MINETEX_DOCUMENT_SMOKE PASS' in log, f'{loader}: no complete reader/compiler success'
    for state in states:
        assert (folder / f'{loader}-{state}.png').is_file(), f'{loader}: missing capture {state}'
    marker = (folder / f'{loader}.png.passed').read_text()
    assert 'Explicit local real-engine compilation' in marker, f'{loader}: stale reader-only success marker'
    artifact = next(Path(f'{loader}/build/{version}/libs').glob(f'minetex-{loader}-{version}-*.jar'))
    with ZipFile(artifact) as jar:
        assert 'dev/minetex/document/client/DocumentCompileScreen.class' in jar.namelist(), f'{loader}: missing compile screen'
        assert int.from_bytes(jar.read('dev/minetex/document/TectonicJob.class')[6:8], 'big') == 52, f'{loader}: compiler API must remain Java 8 bytecode'
manifest = json.loads((folder / 'verified.json').read_text())
manifest['compilation'] = {
    'engine': (folder / 'compiler-version.txt').read_text().strip(),
    'source': 'document-smoke/fixtures/full-document.tex',
    'mode': 'explicit local executable, only cached packages, untrusted mode',
    'verified': ['actual TeX to PDF to Minecraft on both loaders', 'two-page navigation',
                 'readable page content assertion', 'fit width and zoom', 'source and image unchanged',
                 'missing engine', 'real undefined-control-sequence error with offline cache guidance',
                 'real native-process cancellation and retained source'],
}
(folder / 'compilation-verified.json').write_text(json.dumps(manifest, indent=2) + '\n')
print(f'PASS Minecraft {version}: actual local Tectonic compilation and reader on Fabric and Forge')
PY
