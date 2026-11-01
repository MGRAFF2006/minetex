#!/usr/bin/env python3
"""Check the approved private target delta and inventory its actual local inputs.

No Gradle/cloud/game calls. The JSON is local source preparation evidence, never
an executed remote inventory or a claim that native target APIs were verified.
"""
import argparse
import copy
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import tomllib

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--repo', required=True, type=Path)
parser.add_argument('--out', required=True, type=Path)
parser.add_argument('--expect-bootstrap-export', action='store_true',
                    help='Expect the separately proved exact 1.17.1 client export')
args = parser.parse_args()
repo = args.repo.resolve()
assert shutil.disk_usage(repo).free >= 10 * 1024**3, 'Preserve host 10 GiB'
BASE = 'a8359aef593ce8fff3185631b796b1596816c0e5'

def baseline(path):
    return subprocess.check_output(['git', 'show', BASE + ':' + path], cwd=repo)

catalog = json.loads((repo / 'compat/versions.json').read_text())
old_catalog = json.loads(baseline('compat/versions.json'))
expected = copy.deepcopy(old_catalog['1.18'])
expected.update(forge='1.17.1-37.1.1', forge_loader=37, java=16,
                forge_installer_sha1='356db842e0f316d37f566dfa8e0742230c36b094')
expected['source_set'].append('compat/mc1171-config')
expected['smoke_set'].append('compat/mc1171-smoke')
expected['production_smoke_set'] += ['compat/mc1171-smoke', 'compat/mc1171-production-smoke']
assert catalog['1.17.1'] == expected
assert {k: v for k, v in catalog.items() if k != '1.17.1'} == old_catalog
old_forge = baseline('forge/build.gradle').decode()
old_predicate = "'1.19', '1.18.2', '1.18.1', '1.18'])"
assert old_forge.count(old_predicate) == 2
expected_forge = old_forge.replace(
    old_predicate, "'1.19', '1.18.2', '1.18.1', '1.18', '1.17.1'])")
if args.expect_bootstrap_export:
    old_export = "in ['1.18.2', '1.18.1', '1.18'])"
    assert expected_forge.count(old_export) == 1
    expected_forge = expected_forge.replace(
        old_export, "in ['1.18.2', '1.18.1', '1.18', '1.17.1'])")
assert (repo / 'forge/build.gradle').read_text() == expected_forge
# Full-file equality binds both module selectors, the exact export scope and parity gate.
selection = {}
for group, java_count, resource_count in [('source_set', 8, 1), ('smoke_set', 19, 2),
                                           ('production_smoke_set', 21, 5)]:
    selection[group] = {}
    for kind, count in [('java', java_count), ('resources', resource_count)]:
        files = {}
        for root in expected[group]:
            assert root != 'compat/mc1171', 'Never select the preserved untracked prototype'
            directory = repo / root / 'src/main' / kind
            if directory.is_dir():
                for file in sorted(directory.rglob('*')):
                    if file.is_file():
                        files[str(file.relative_to(directory))] = str(file.relative_to(repo))
        assert len(files) == count, (group, kind, files)
        selection[group][kind] = files
    for path in selection[group]['java'].values():
        if path.endswith('/production/ProductionProbe.java'):
            assert group == 'production_smoke_set'
        else:
            assert (repo / path).read_bytes() == baseline(path), path
pairs = [
    ('compat/mc1204/src/main/resources/minetex.mixins.json',
     'compat/mc1171-config/src/main/resources/minetex.mixins.json'),
    ('compat/mc1201-smoke/src/main/resources/minetex-smoke.mixins.json',
     'compat/mc1171-smoke/src/main/resources/minetex-smoke.mixins.json'),
    ('compat/mc1201-production-smoke/src/main/resources/minetex-production-smoke.mixins.json',
     'compat/mc1171-production-smoke/src/main/resources/minetex-production-smoke.mixins.json'),
]
for old, new in pairs:
    config = json.loads(baseline(old))
    config.update(compatibilityLevel='JAVA_16', minVersion='0.8.4')
    assert json.loads((repo / new).read_text()) == config
assert selection['source_set']['resources']['minetex.mixins.json'] == pairs[0][1]
assert selection['smoke_set']['resources']['minetex-smoke.mixins.json'] == pairs[1][1]
assert selection['production_smoke_set']['resources']['minetex-production-smoke.mixins.json'] == pairs[2][1]
fixture_metadata = json.loads(baseline('compat/mc1204-smoke/src/main/resources/fabric.mod.json'))
fixture_metadata['depends']['java'] = '>=16'
fixture_path = 'compat/mc1171-smoke/src/main/resources/fabric.mod.json'
assert json.loads((repo / fixture_path).read_text()) == fixture_metadata
assert selection['smoke_set']['resources']['fabric.mod.json'] == fixture_path
assert selection['production_smoke_set']['resources']['fabric.mod.json'] == fixture_path
resources = repo / 'compat/mc1171-production-smoke/src/main/resources'
target = json.loads((resources / 'minetex-production-target.json').read_text())
assert target == dict(minecraft='1.17.1', forge='1.17.1-37.1.1')
toml = tomllib.loads((resources / 'META-INF/mods.toml').read_text())
assert toml['loaderVersion'] == '[37,)'
deps = {x['modId']: x['versionRange'] for x in toml['dependencies']['minetex_production_smoke']}
assert deps == dict(forge='[37.1.1]', minecraft='[1.17.1]', minetex='[0,)')

tracked = set(subprocess.check_output(['git', 'ls-files'], cwd=repo, text=True).splitlines())
inputs = set()
probe_roots = set(expected['source_set'] + expected['smoke_set'] + expected['production_smoke_set'])
for groups in selection.values():
    for files in groups.values():
        inputs.update(files.values())
# Inventory every root/loader/build/verification input, not a fixed historical65.
for path in tracked:
    if (path in ['build.gradle', 'settings.gradle', 'gradle.properties', 'versions.json',
                 'compat/versions.json', 'gradlew', 'gradlew.bat', 'core/build.gradle',
                 'fabric/build.gradle', 'forge/build.gradle', 'LICENSE']
            or path.startswith(('gradle/', 'scripts/', 'core/src/main/', 'core/src/test/',
                                'fabric/src/main/', 'forge/src/main/'))):
        inputs.add(path)
    if any(path.startswith(root + '/tests/') for root in probe_roots):
        inputs.add(path)
for root in ['compat/mc1171-config', 'compat/mc1171-smoke', 'compat/mc1171-production-smoke']:
    for file in (repo / root).rglob('*'):
        if file.is_file():
            inputs.add(str(file.relative_to(repo)))
vector = {}
for path in sorted(inputs):
    file = repo / path
    assert file.is_file(), path
    vector[path] = dict(bytes=file.stat().st_size, sha256=hashlib.sha256(file.read_bytes()).hexdigest())
report = dict(status='PASS', scope='ACTUAL_LOCAL_PRIVATE_PREPARATION_NOT_REMOTE_EXECUTION',
              base=BASE, target=expected, selected=selection,
              selected_counts={k: {kind: len(v) for kind, v in group.items()} for k, group in selection.items()},
              production_java_unchanged=True, named_java_unchanged=True,
              production_fixture_changed_java=['compat/mc1204-production-smoke/src/main/java/dev/minetex/smoke/production/ProductionProbe.java'],
              mixin_delta='Only targetJAVA_16/minVersion0.8.4; all other JSON values identical',
              forge_delta=('TWO_COMPOSITE_PREDICATES_AND_PROVED_CLIENT_EXPORT'
                           if args.expect_bootstrap_export else 'ONLY_TWO_COMPOSITE_PREDICATE_ADDITIONS'),
              prototype_selected=False, full_actual_local_input_count=len(vector), inputs=vector,
              limits=['No JDK16/Gson2.8.0/native API/Gradle/Boat/client proof',
                      'This local vector is not an executed remote source-provenance export',
                      'Before future export/STOP require actual final remote vector and every helper receipt as present files'])
args.out.parent.mkdir(parents=True, exist_ok=True)
args.out.write_text(json.dumps(report, indent=2) + '\n')
print(json.dumps(dict(status='PASS', input_count=len(vector), selected_counts=report['selected_counts'],
                      report=str(args.out), sha256=hashlib.sha256(args.out.read_bytes()).hexdigest())))
