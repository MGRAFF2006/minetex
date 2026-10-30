#!/usr/bin/env python3
"""Exercise Forge's actual resource and jar boundary offline, without game downloads."""
import json
from pathlib import Path
import subprocess
import tempfile
from zipfile import ZipFile

REPO = Path(__file__).resolve().parents[1]
PRODUCTION = 'dev.minetex.client.mixin.FontMixin'
FIXTURES = ['dev.minetex.smoke.mixin.SmokeMixin', 'dev/minetex/smoke/mixin/OtherMixin']


def gradle(root, *tasks, success=True):
    result = subprocess.run([str(REPO / 'gradlew'), '--offline', '--no-daemon',
                             '--max-workers=1', '--console=plain', '-Dorg.gradle.jvmargs=-Xmx256m',
                             '-p', str(root), *tasks], capture_output=True, text=True, timeout=120)
    log = result.stdout + result.stderr
    assert (result.returncode == 0) == success, log
    return log


def main():
    with tempfile.TemporaryDirectory(prefix='minetex-forge-refmap-') as temporary:
        root = Path(temporary)
        (root / 'settings.gradle').write_text("rootProject.name='refmap-contract'\n")
        (root / 'build.gradle').write_text('''plugins { id 'java' }
sourceSets.main.extensions.extraProperties.set('refMapFile', providers.provider { file('ap-refmap.json') })
jar { exclude 'dev/minetex/smoke/**', 'minetex-smoke.mixins.json', 'fabric.mod.json' }
''' + "apply from: '" + str(REPO / 'gradle/forge-refmap.gradle') + "'\n")
        resources = root / 'src/main/resources'
        resources.mkdir(parents=True)
        original = {'required': True, 'compatibilityLevel': 'JAVA_17', 'minVersion': '0.8.5',
                    'package': 'dev.minetex.client.mixin', 'client': ['FontMixin']}
        (resources / 'minetex.mixins.json').write_text(json.dumps(original))
        (resources / 'minetex-smoke.mixins.json').write_text(json.dumps(original))
        (resources / 'fabric.mod.json').write_text('{"id":"fixture"}')
        java = root / 'src/main/java/dev/minetex/client'
        java.mkdir(parents=True)
        (java / 'Kept.java').write_text('package dev.minetex.client; public class Kept {}')
        fixture = root / 'src/main/java/dev/minetex/smoke'
        fixture.mkdir(parents=True)
        (fixture / 'Removed.java').write_text('package dev.minetex.smoke; public class Removed {}')
        member = {'render()V': 'Lnet/minecraft/client/gui/Font;m_92883_()V'}
        entries = {name: member for name in [PRODUCTION, *FIXTURES]}
        raw = {'mappings': entries, 'data': {'searge': entries, 'other-context': entries}}
        (root / 'ap-refmap.json').write_text(json.dumps(raw))
        # Cold jar exercises compile -> resources -> packaging; a cycle fails this build.
        gradle(root, 'jar')
        assert json.loads((root / 'build/resources/main/minetex.refmap.json').read_text()) == raw
        for name in ['minetex.mixins.json', 'minetex-smoke.mixins.json']:
            result = json.loads((root / 'build/resources/main' / name).read_text())
            assert result == {**original, 'refmap': 'minetex.refmap.json'}, result
        with ZipFile(root / 'build/libs/refmap-contract.jar') as jar:
            names = jar.namelist()
            assert names.count('minetex.refmap.json') == 1, names
            assert 'dev/minetex/client/Kept.class' in names
            assert not any('smoke' in name.lower() for name in names)
            assert 'fabric.mod.json' not in names
            packaged = json.loads(jar.read('minetex.refmap.json'))
            assert packaged == {'mappings': {PRODUCTION: member},
                                'data': {context: {PRODUCTION: member} for context in raw['data']}}
            assert 'smoke' not in json.dumps(packaged).lower()
        print('PASS: cold resource/jar graph, dev refmap, all production contexts, overlay preservation', flush=True)
        # Deleted generated output must be restored; changed raw input must invalidate it.
        (root / 'build/generated/minetex-production-refmap/minetex.refmap.json').unlink()
        member['render()V'] = 'Lnet/minecraft/client/gui/Font;m_99999_()V'
        (root / 'ap-refmap.json').write_text(json.dumps(raw))
        gradle(root, 'jar')
        with ZipFile(root / 'build/libs/refmap-contract.jar') as jar:
            assert json.loads(jar.read('minetex.refmap.json'))['mappings'][PRODUCTION] == member
        for malformed in [{'mappings': [], 'data': {}},
                          {'mappings': {}, 'data': {'searge': []}},
                          {'mappings': {PRODUCTION: []}, 'data': {}}]:
            (root / 'ap-refmap.json').write_text(json.dumps(malformed))
            assert 'Invalid Mixin refmap' in gradle(root, 'jar', success=False)
        print('PASS: regeneration, changed AP input and malformed refmap rejection', flush=True)


if __name__ == '__main__':
    main()
