#!/usr/bin/env python3
"""Compile and package the real default/explicit smoke overlay selection offline."""
import os
from pathlib import Path
import subprocess
import tempfile
from zipfile import ZipFile

REPO = Path(__file__).resolve().parents[1]


def main():
    with tempfile.TemporaryDirectory(prefix='minetex-smoke-overlays-') as temporary:
        root = Path(temporary)
        (root / 'gradle').symlink_to(REPO / 'gradle', target_is_directory=True)
        (root / 'settings.gradle').write_text("rootProject.name='overlay-contract'\n")
        (root / 'build.gradle').write_text('''plugins { id 'java' }
ext.minecraft_version='contract'
ext.minecraftTarget=[source_set: [], smoke_set: ['baseline']]
apply from: 'gradle/game-sources.gradle'
sourceSets { smoke; productionSmoke }
configureSmokeSources(sourceSets.smoke)
configureSmokeSources(sourceSets.productionSmoke, ['baseline', 'replacement'])
tasks.register('fixtureJar', Jar) {
 archiveFileName='fixture.jar'
 from(sourceSets.productionSmoke.output)
}
''')
        for name in ['baseline', 'replacement']:
            source = root / name / 'src/main/java/fixture/Mark.java'
            source.parent.mkdir(parents=True)
            source.write_text('package fixture; public class Mark { public static void main(String[] a) { '
                              'System.out.print("' + name + '"); } }')
            resource = root / name / 'src/main/resources/selection.txt'
            resource.parent.mkdir(parents=True)
            resource.write_text(name)
        command = [str(REPO / 'gradlew'), '--offline', '--no-daemon', '--max-workers=1',
                   '--console=plain', '-Dorg.gradle.jvmargs=-Xmx256m', '-p', str(root),
                   'smokeClasses', 'fixtureJar']
        result = subprocess.run(command, capture_output=True, text=True, timeout=120)
        assert result.returncode == 0, result.stdout + result.stderr
        java = str(Path(os.environ['JAVA_HOME']) / 'bin/java') if 'JAVA_HOME' in os.environ else 'java'
        for source_set, expected in [('smoke', 'baseline'), ('productionSmoke', 'replacement')]:
            result = subprocess.run([java, '-cp', str(root / 'build/classes/java' / source_set),
                                     'fixture.Mark'], capture_output=True, text=True, check=True)
            assert result.stdout == expected, (source_set, result.stdout)
            assert (root / 'build/resources' / source_set / 'selection.txt').read_text() == expected
        with ZipFile(root / 'build/libs/fixture.jar') as jar:
            assert jar.namelist().count('fixture/Mark.class') == 1
            assert jar.namelist().count('selection.txt') == 1
            assert jar.read('selection.txt') == b'replacement'
        print('PASS: existing default and explicit full overlay chains compile/package selected replacements')


if __name__ == '__main__':
    main()
