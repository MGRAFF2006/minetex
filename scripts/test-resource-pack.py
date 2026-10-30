#!/usr/bin/env python3
"""Exercise the actual generated-resource Gradle task without game downloads."""
import json
from pathlib import Path
import subprocess
import tempfile
from zipfile import ZipFile


REPO = Path(__file__).resolve().parents[1]
TARGET = 'metadata-contract-target'


def game_jar(path, pack=None, target=TARGET):
    with ZipFile(path, 'w') as jar:
        if pack is not None:
            jar.writestr('version.json', json.dumps({'id': target, 'pack_version': pack}))


def run_gradle(folder, tasks, expected_success=True):
    command = [str(REPO / 'gradlew'), '--offline', '--no-daemon', '--max-workers=1',
               '--console=plain', '-Dorg.gradle.jvmargs=-Xmx256m', '-p', str(folder), *tasks]
    result = subprocess.run(command, capture_output=True, text=True, timeout=120)
    log = result.stdout + result.stderr
    if (result.returncode == 0) != expected_success:
        raise AssertionError(log)
    return log


def main():
    with tempfile.TemporaryDirectory(prefix='minetex-pack-contract-') as temporary:
        root = Path(temporary)
        cases = ['old', 'modern', 'foreign', 'duplicate', 'missing', 'conflict', 'invalid']
        (root / 'settings.gradle').write_text('include ' + ', '.join(repr(c) for c in cases))
        build = root / 'build.gradle'
        build.write_text("ext.minecraft_version = '" + TARGET + "'\n"
                         "subprojects {\n apply plugin: 'java'\n"
                         " dependencies { implementation files('game.jar', 'extra.jar') }\n}\n")
        for name in cases:
            folder = root / name
            folder.mkdir()
            game_jar(folder / 'game.jar', {'resource': 64, 'data': 999})
            game_jar(folder / 'extra.jar')
        game_jar(root / 'modern/game.jar', {'resource_major': 97, 'resource_minor': 1,
                                          'data_major': 999, 'data_minor': 2})
        game_jar(root / 'foreign/extra.jar', {'resource': 1}, target='another-game')
        game_jar(root / 'duplicate/extra.jar', {'resource': 64, 'data': 123})
        game_jar(root / 'missing/game.jar')
        game_jar(root / 'conflict/extra.jar', {'resource': 63})
        game_jar(root / 'invalid/game.jar', {'resource_major': 97, 'resource_minor': -1})

        # Reproduce the original packaged-file omission before applying the fix.
        run_gradle(root, [':old:jar'])
        with ZipFile(root / 'old/build/libs/old.jar') as jar:
            assert 'pack.mcmeta' not in jar.namelist()
        print('RED: ordinary jar has no pack.mcmeta without the generator', flush=True)

        script = str(REPO / 'gradle/resource-pack.gradle').replace('\\', '\\\\').replace("'", "\\'")
        with build.open('a') as output:
            output.write("\nsubprojects { apply from: '" + script + "' }\n")
        good = ['old', 'modern', 'foreign', 'duplicate']
        run_gradle(root, [f':{name}:jar' for name in good])
        for name in good:
            with ZipFile(root / name / 'build/libs' / (name + '.jar')) as jar:
                assert jar.namelist().count('pack.mcmeta') == 1
                pack = json.loads(jar.read('pack.mcmeta'))['pack']
            expected = {'description': 'MineTeX resources'}
            if name == 'modern':
                expected.update(min_format=[97, 1], max_format=[97, 1])
            else:
                expected['pack_format'] = 64
            assert pack == expected, (name, pack)
        print('GREEN: both schemas, target selection and duplicate agreement package correctly', flush=True)

        log = run_gradle(root, [':missing:jar', ':conflict:jar', ':invalid:jar', '--continue'], False)
        for text in ['found 0', 'found 2', 'Invalid resource_minor']:
            assert text in log, log
        for name in ['missing', 'conflict', 'invalid']:
            assert not (root / name / 'build/generated/minetex-resource-pack/pack.mcmeta').exists()
        print('PASS: missing, conflicting and invalid game metadata fail before packaging', flush=True)


if __name__ == '__main__':
    main()
