#!/usr/bin/env python3
"""Reject development or production-mod contents in the separate Forge proof fixture."""
import json
from pathlib import Path
import struct
import sys
import tomllib
from zipfile import ZipFile

version = sys.argv[1]
mod_version = next(line.split('=', 1)[1] for line in Path('gradle.properties').read_text().splitlines()
                   if line.startswith('mod_version='))
folder = Path(f'forge/build/{version}')
path = folder / 'proof-fixtures' / f'minetex-production-smoke-forge-{version}-{mod_version}-srg.jar'
targets = json.loads(Path('versions.json').read_text())
targets.update(json.loads(Path('compat/versions.json').read_text()))
target = targets[version]
with ZipFile(path) as jar:
    names = jar.namelist()
    assert len(names) == len(set(names)), 'Duplicate fixture entries'
    classes = [name for name in names if name.endswith('.class')]
    assert classes and all(name.startswith('dev/minetex/smoke/') for name in classes)
    assert 'dev/minetex/smoke/production/ProductionSmokeMod.class' in classes
    assert 'dev/minetex/smoke/production/ProductionProbe.class' in classes
    for name in classes:
        assert struct.unpack_from('>H', jar.read(name), 6)[0] == 44 + target['java'], name
    assert not any(name in names for name in ['fabric.mod.json', 'minetex-smoke.mixins.json',
                                              'minetex.mixins.json', 'minetex.refmap.json'])
    assert [name for name in names if name.endswith('.refmap.json')] == ['minetex-production-smoke.refmap.json']
    config = json.loads(jar.read('minetex-production-smoke.mixins.json'))
    assert config['compatibilityLevel'] == f'JAVA_{target["java"]}'
    assert config['refmap'] == 'minetex-production-smoke.refmap.json'
    refmap = json.loads(jar.read(config['refmap']))
    required = {config['package'].replace('.', '/') + '/' + name for name in config['client']}
    for mappings in [refmap['mappings'], *refmap['data'].values()]:
        normalized = {name.replace('.', '/') for name in mappings}
        assert required <= normalized, f'Missing fixture mixin refmap: {required - normalized}'
        assert all(name.startswith('dev/minetex/smoke/') for name in normalized)
    assert refmap['data']['searge'], 'Empty SRG fixture mappings'
    metadata = tomllib.loads(jar.read('META-INF/mods.toml').decode())
    assert [mod['modId'] for mod in metadata['mods']] == ['minetex_production_smoke']
    dependencies = {item['modId']: item for item in metadata['dependencies']['minetex_production_smoke']}
    assert dependencies['minecraft']['versionRange'] == f'[{version}]'
    assert dependencies['forge']['versionRange'] == f'[{target["forge"].split("-", 1)[1]}]'
    assert dependencies['minetex']['versionRange'] == '[0,)'
    assert json.loads(jar.read('minetex-production-target.json')) == {
        'minecraft': version, 'forge': target['forge']}
    manifest = jar.read('META-INF/MANIFEST.MF').decode()
    assert 'MixinConfigs: minetex-production-smoke.mixins.json' in manifest
    assert json.loads(jar.read('pack.mcmeta')) == json.loads(
        (folder / 'generated/minetex-resource-pack/pack.mcmeta').read_text())
print(f'PASS {path}: fixture-only Java{target["java"]} classes, own SRG refmap/mod metadata and game resource format')
