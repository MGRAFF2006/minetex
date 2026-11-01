#!/usr/bin/env python3
"""Bind the private Fabric-only delta and inventory actual local selected files.

Pure source check: no Gradle, network, cloud, javap or Java invocation.
"""
import argparse
import copy
import hashlib
import json
from pathlib import Path
import shutil
import subprocess

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--repo', required=True, type=Path)
parser.add_argument('--out', required=True, type=Path)
args = parser.parse_args()
repo = args.repo.resolve()
assert shutil.disk_usage(repo).free >= 10 * 1024**3, 'Preserve host 10 GiB floor'
BASE = '0f16ef9a52641c35f4205bdaecdde8fc645081c7'


def original(path):
    return subprocess.check_output(['git', 'show', BASE + ':' + path], cwd=repo)


before = json.loads(original('compat/versions.json'))
after = json.loads((repo / 'compat/versions.json').read_text())
expected = {k: copy.deepcopy(before['1.17.1'][k]) for k in
            ['java', 'source_set', 'smoke_set', 'remap', 'smoke_platform']}
expected.update(forge=None, loaders=['fabric'])
expected['smoke_set'].append('compat/mc117-smoke')
assert after['1.17'] == expected
assert {k: v for k, v in after.items() if k != '1.17'} == before
assert expected['java'] == 16 and expected['remap'] is True
assert not {'forge_loader', 'forge_installer_sha1', 'forge_srg',
            'production_smoke_set'} & after['1.17'].keys()

old_path = 'compat/mc1214-smoke/src/main/java/dev/minetex/smoke/SmokePlatform.java'
new_path = 'compat/mc117-smoke/src/main/java/dev/minetex/smoke/SmokePlatform.java'
old_helper = original(old_path).decode()
assert old_helper.count('Screenshot.takeScreenshot(target)') == 1
new_helper = old_helper.replace(
    '/** Event constructors and screenshot capture before Minecraft 1.21.5. */',
    '/** Minecraft 1.17 capture uses the render target texture dimensions. */').replace(
    'Screenshot.takeScreenshot(target)',
    'Screenshot.takeScreenshot(target.width, target.height, target)')
assert (repo / new_path).read_text() == new_helper
selection = {}
inputs = {'compat/versions.json'}
for group, java_count, resource_count in [('source_set', 8, 1), ('smoke_set', 19, 2)]:
    selection[group] = {}
    for kind, count in [('java', java_count), ('resources', resource_count)]:
        files = {}
        for directory in expected[group]:
            assert directory != 'compat/mc1171', 'Never select preserved prototype'
            folder = repo / directory / 'src/main' / kind
            if folder.is_dir():
                for path in sorted(folder.rglob('*')):
                    if path.is_file():
                        files[str(path.relative_to(folder))] = str(path.relative_to(repo))
        assert len(files) == count, (group, kind, files)
        selection[group][kind] = files
        inputs.update(files.values())
        for path in files.values():
            if path != new_path:
                assert (repo / path).read_bytes() == original(path), path
assert selection['smoke_set']['java']['dev/minetex/smoke/SmokePlatform.java'] == new_path
assert not any('production/ProductionProbe' in path for path in inputs)
for group, name in [('source_set', 'minetex.mixins.json'), ('smoke_set', 'minetex-smoke.mixins.json')]:
    config = json.loads((repo / selection[group]['resources'][name]).read_text())
    assert config['compatibilityLevel'] == 'JAVA_16' and config['minVersion'] == '0.8.4'
fixture = json.loads((repo / selection['smoke_set']['resources']['fabric.mod.json']).read_text())
assert fixture['depends']['java'] == '>=16' and fixture['depends']['minecraft'] == '*'
metadata = (repo / 'fabric/src/main/resources/fabric.mod.json').read_text()
assert '${minecraft_version}' in metadata and '${java_version}' in metadata
model = json.loads(metadata.replace('${version}', '0.1.0').replace('${minecraft_version}', '1.17')
                   .replace('${java_version}', '16'))
assert model['depends']['minecraft'] == '1.17' and model['depends']['java'] == '>=16'
changed = subprocess.check_output(['git', 'diff', '--name-only', BASE], cwd=repo, text=True).splitlines()
assert all(path == 'compat/versions.json' or path.startswith('compat/mc117-smoke/')
           for path in changed), changed
tracked = subprocess.check_output(['git', 'ls-files'], cwd=repo, text=True).splitlines()
for path in tracked:
    if (path in ['build.gradle', 'settings.gradle', 'gradle.properties', 'versions.json',
                 'gradlew', 'gradlew.bat', 'core/build.gradle', 'fabric/build.gradle', 'LICENSE']
            or path.startswith(('gradle/', 'scripts/', 'core/src/main/', 'core/src/test/',
                                'fabric/src/main/'))):
        inputs.add(path)
    if any(path.startswith(directory + '/tests/') for directory in
           set(expected['source_set'] + expected['smoke_set'])):
        inputs.add(path)
for path in (repo / 'compat/mc117-smoke').rglob('*'):
    if path.is_file():
        inputs.add(str(path.relative_to(repo)))
vector = {}
for name in sorted(inputs):
    path = repo / name
    assert path.is_file(), path
    vector[name] = dict(bytes=path.stat().st_size, sha256=hashlib.sha256(path.read_bytes()).hexdigest())
report = dict(status='PASS_ACTUAL_LOCAL_SOURCE_PREPARATION_ONLY', base=BASE,
              target=expected, selected=selection,
              selected_counts={k: {kind: len(v) for kind, v in values.items()}
                               for k, values in selection.items()},
              production_java_resources_unchanged=True,
              named_helper_only_delta=new_path,
              normalized_helper_delta=['Documentation comment',
                                       'Exact native three-argument capture using target.width/height'],
              full_actual_local_input_count=len(vector), inputs=vector,
              main_metadata_expansion_model=model,
              limits=['Local bytes/model, not actual Gradle-processed metadata or remote execution',
                      'No project/native compilation, AP, weaving, game or cloud proof',
                      'Do not substitute this local inventory for a later actual remote full vector'])
args.out.parent.mkdir(parents=True, exist_ok=True)
args.out.write_text(json.dumps(report, indent=2) + '\n')
print(json.dumps(dict(status=report['status'], input_count=len(vector),
                      selected_counts=report['selected_counts'], report=str(args.out),
                      sha256=hashlib.sha256(args.out.read_bytes()).hexdigest())))
