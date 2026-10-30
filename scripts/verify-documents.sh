#!/usr/bin/env bash
set -euo pipefail

# Use an already-installed engine and cached packages. This script never installs
# a compiler or downloads TeX resources; cache warming is an explicit test setup.
version=${1:-26.3}
[[ "$version" == 26.3 ]] || { echo 'Document mode is currently verified only on Minecraft 26.3.' >&2; exit 2; }
cd "$(dirname "${BASH_SOURCE[0]}")/.."
evidence_dir="build/document-smoke/$version"
fixture_dir="$PWD/document-smoke/fixtures"
export MINETEX_DOCUMENT_RED_CAPTURE="$PWD/assets/documents/26.3/blank-fit-before.png"
mkdir -p "$evidence_dir"
# Invalidate previous success before fixture compilation or builds can fail.
rm -f "$evidence_dir/fabric.png.passed" "$evidence_dir/forge.png.passed"
if [[ -f "$evidence_dir/verified.json" ]]; then
    mv "$evidence_dir/verified.json" "$evidence_dir/verified.previous.json"
fi
tectonic=${TECTONIC:?Set TECTONIC to an existing Tectonic 0.17.0 executable}
[[ -x "$tectonic" ]] || { echo 'TECTONIC must name an executable file.' >&2; exit 2; }
python3 "$fixture_dir/generate-fixtures.py"
"$tectonic" --version > "$evidence_dir/compiler-version.txt"
timeout 120s "$tectonic" -X compile --untrusted --only-cached --keep-logs \
    "$fixture_dir/full-document.tex" > "$evidence_dir/fixture-compile.log" 2>&1
[[ -s "$fixture_dir/full-document.pdf" ]] || { echo 'No compiled fixture PDF was produced.' >&2; exit 1; }

./gradlew :document:test :fabric:build :forge:build -Pminecraft_version="$version" \
    --max-workers=1 --no-daemon > "$evidence_dir/build.log" 2>&1

for loader in fabric forge; do
    run_dir="$loader/run/document-smoke-$version"
    mkdir -p "$run_dir/minetex/documents"
    cp "$fixture_dir/full-document.pdf" "$fixture_dir/invalid.pdf" "$fixture_dir/huge-page.pdf" \
        "$run_dir/minetex/documents/"
    cat > "$run_dir/options.txt" <<'OPTIONS'
soundCategory_master:0.0
narrator:0
pauseOnLostFocus:false
maxFps:30
OPTIONS
    rm -f "$evidence_dir/$loader.png.passed"
    LIBGL_ALWAYS_SOFTWARE=1 ALSOFT_DRIVERS=null timeout 300s \
        xvfb-run -a -s '-screen 0 1280x720x24 -nolisten tcp' \
        ./gradlew ":$loader:runClient" -PdocumentSmoke -Pminecraft_version="$version" \
        --max-workers=1 --no-daemon > "$evidence_dir/$loader.log" 2>&1
    python3 - "$evidence_dir" "$loader" <<'PY'
from pathlib import Path
import sys
folder, loader = Path(sys.argv[1]), sys.argv[2]
assert (folder / f'{loader}.png.passed').is_file(), f'{loader}: missing fresh success marker'
assert 'MINETEX_DOCUMENT_SMOKE PASS' in (folder / f'{loader}.log').read_text(), f'{loader}: no successful client log'
for state in ['library', 'page-1-fit', 'page-1-width', 'page-1-zoom', 'page-2-fit',
              'page-2-width', 'invalid-pdf', 'huge-page', 'empty-library', 'book-entry', 'small-gui']:
    assert (folder / f'{loader}-{state}.png').is_file(), f'{loader}: missing capture {state}'
PY
done

python3 - "$version" <<'PY'
from io import BytesIO
from pathlib import Path
from zipfile import ZipFile
import json
import sys
version = sys.argv[1]
mod_version = next(line.split('=', 1)[1] for line in Path('gradle.properties').read_text().splitlines()
                   if line.startswith('mod_version='))
artifacts = {}
for loader in ['fabric', 'forge']:
    path = Path(f'{loader}/build/{version}/libs/minetex-{loader}-{version}-{mod_version}.jar')
    with ZipFile(path) as jar:
        names = jar.namelist()
        assert len(names) == len(set(names)), f'{loader}: duplicate jar entries'
        assert not any('smoke' in name.lower() or name.endswith(('.tex', '.pdf', '.png'))
                       for name in names), f'{loader}: leaked document fixture'
        assert 'dev/minetex/document/PdfSession.class' in names, f'{loader}: missing document API'
        assert 'dev/minetex/document/client/DocumentReaderScreen.class' in names, f'{loader}: missing reader'
        assert 'minetex-documents.mixins.json' in names, f'{loader}: missing document entry mixin'
        assert not any(name.startswith('org/apache/pdfbox/') for name in names), f'{loader}: PDFBox loaded in game jar'
        with ZipFile(BytesIO(jar.read('META-INF/minetex/pdf-worker.jar'))) as helper:
            worker_names = helper.namelist()
            assert 'org/apache/pdfbox/Loader.class' in worker_names, f'{loader}: missing PDFBox helper'
            assert 'org/apache/fontbox/ttf/TTFParser.class' in worker_names, f'{loader}: missing FontBox helper'
            for dependency in ['pdfbox-3.0.8', 'fontbox-3.0.8', 'pdfbox-io-3.0.8', 'commons-logging-1.4.0']:
                notices = [name for name in worker_names if name.startswith(f'META-INF/licenses/{dependency}/')]
                assert any('LICENSE' in name for name in notices), f'{loader}: missing {dependency} license'
                assert any('NOTICE' in name for name in notices), f'{loader}: missing {dependency} notice'
            assert int.from_bytes(helper.read('dev/minetex/document/PdfWorker.class')[6:8], 'big') == 52
        assert int.from_bytes(jar.read('dev/minetex/document/PdfSession.class')[6:8], 'big') == 52
    artifacts[loader] = {'artifact': str(path), 'client_smoke': 'passed'}
Path(f'build/document-smoke/{version}/verified.json').write_text(json.dumps(
    {'minecraft': version, 'loaders': artifacts}, indent=2) + '\n')
print(f'PASS Minecraft {version}: document builds, real client flows and packaged helper')
PY
