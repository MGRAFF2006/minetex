#!/usr/bin/env python3
"""Exercise the pinned real Renamer/AP with tiny inputs; this is not a game client test."""
import json
from pathlib import Path
import runpy
import subprocess
import sys
import tempfile
from zipfile import ZipFile

REPO = Path(__file__).resolve().parents[1]
method_refs = runpy.run_path(str(REPO / 'scripts/check-forge-srg.py'))['method_refs']


def gradle(root, *tasks):
    command = [str(REPO / 'gradlew'), '--no-daemon', '--max-workers=1', '--console=plain',
               '-Dorg.gradle.jvmargs=-Xmx256m', '-p', str(root), *tasks]
    if '--offline' in sys.argv:
        command.append('--offline')
    result = subprocess.run(command, capture_output=True, text=True, timeout=180)
    assert result.returncode == 0, result.stdout + result.stderr
    return result.stdout + result.stderr


def write(root, name, text):
    path = root / name
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text)


def main():
    with tempfile.TemporaryDirectory(prefix='minetex-forge-srg-') as temporary:
        root = Path(temporary)
        (root / 'gradle').symlink_to(REPO / 'gradle', target_is_directory=True)
        write(root, 'settings.gradle', '''pluginManagement {
 repositories { gradlePluginPortal(); maven { url='https://maven.minecraftforge.net/' } }
}
rootProject.name='srg-contract'
include 'game'
''')
        write(root, 'build.gradle', '''plugins {
 id 'java-library'
 id 'net.minecraftforge.renamer' version '1.0.14'
}
allprojects {
 apply plugin: 'java'
 repositories { mavenCentral(); maven { url='https://maven.minecraftforge.net/' } }
 tasks.withType(JavaCompile).configureEach { options.release=17 }
}
version='test'
base.archivesName='minetex-forge-contract'
dependencies {
 implementation project(':game')
 compileOnly 'org.spongepowered:mixin:0.8.7'
}
// Only the external game/mappings input is a small fixture. The remapper, AP,
// task graph, resource processing and outgoing artifact are production code.
ext.minecraft = [dependency: [toSrg: providers.provider { file('named-to-srg.tsrg') }],
                 runs: tasks.matching { false }]
if (hasProperty('smoke')) {
 sourceSets.main.java.srcDir('smoke/java')
 sourceSets.main.resources.srcDir('smoke/resources')
}
jar { exclude 'dev/minetex/smoke/**', 'minetex-smoke.mixins.json' }
apply from: 'gradle/forge-srg.gradle'
tasks.register('contractConsumer') {
 inputs.files(configurations.runtimeElements.outgoing.artifacts.files)
 doLast {
  def runtime = configurations.runtimeElements.outgoing.artifacts.files.files*.name
  def api = configurations.apiElements.outgoing.artifacts.files.files*.name
  file('build/consumer.json').text = groovy.json.JsonOutput.toJson([runtime: runtime, api: api])
 }
}
''')
        write(root, 'named-to-srg.tsrg', 'test/Target test/Target\n\trender ()V m_123_\n')
        write(root, 'game/src/main/java/test/Target.java',
              'package test; public class Target { public void render() {} }')
        write(root, 'src/main/java/dev/minetex/client/Caller.java',
              'package dev.minetex.client; public class Caller { void draw(test.Target t) { t.render(); } }')
        write(root, 'src/main/java/dev/minetex/core/Preserved.java',
              'package dev.minetex.core; public class Preserved { public String value() { return "unchanged"; } }')
        mixin = '''import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(test.Target.class) public abstract class %s {
 @Inject(method="render()V", at=@At("HEAD")) private void hook(CallbackInfo ci) {}
}
'''
        write(root, 'src/main/java/dev/minetex/client/mixin/FontMixin.java',
              'package dev.minetex.client.mixin;\n' + mixin % 'FontMixin')
        write(root, 'smoke/java/dev/minetex/smoke/mixin/SmokeMixin.java',
              'package dev.minetex.smoke.mixin;\n' + mixin % 'SmokeMixin')
        config = {'required': True, 'compatibilityLevel': 'JAVA_17', 'minVersion': '0.8.5',
                  'package': 'dev.minetex.client.mixin', 'client': ['FontMixin']}
        write(root, 'src/main/resources/minetex.mixins.json', json.dumps(config))
        write(root, 'smoke/resources/minetex-smoke.mixins.json', json.dumps({
            **config, 'package': 'dev.minetex.smoke.mixin', 'client': ['SmokeMixin']}))
        write(root, 'src/main/resources/META-INF/licenses/contract.txt', 'Preserve this notice.\n')
        # The consumer alone must build the obfuscated binary, including the AP.
        gradle(root, 'contractConsumer', 'formatMinetexDevRefmapMappings', '-Psmoke')
        expected = 'minetex-forge-contract-test-srg.jar'
        assert json.loads((root / 'build/consumer.json').read_text()) == {
            'runtime': [expected], 'api': [expected]}
        named = root / 'build/libs/minetex-forge-contract-test-dev.jar'
        srg = root / 'build/libs' / expected
        caller = 'dev/minetex/client/Caller.class'
        core = 'dev/minetex/core/Preserved.class'
        with ZipFile(named) as before, ZipFile(srg) as after:
            assert ('test/Target', 'render', '()V') in method_refs(before.read(caller))
            assert ('test/Target', 'm_123_', '()V') in method_refs(after.read(caller))
            assert before.read(core) == after.read(core), 'Core bytecode changed'
            assert before.read('META-INF/licenses/contract.txt') == after.read('META-INF/licenses/contract.txt')
            assert not any('smoke' in name.lower() for name in after.namelist())
            refmap = json.loads(after.read('minetex.refmap.json'))
            assert refmap['mappings']['dev/minetex/client/mixin/FontMixin']['render()V'] == 'Ltest/Target;m_123_()V'
            assert refmap['data']['searge'] == refmap['mappings']
            assert 'smoke' not in json.dumps(refmap).lower()
            assert json.loads(after.read('minetex.mixins.json')) == {**config, 'refmap': 'minetex.refmap.json'}
        raw = root / 'build/tmp/compileJava/compileJava-refmap.json'
        assert 'dev/minetex/smoke/mixin/SmokeMixin' in json.loads(raw.read_text())['mappings']
        reverse = (root / 'build/mappings/formatMinetexDevRefmapMappings.srg').read_text()
        assert 'MD: test/Target/m_123_ ()V test/Target/render ()V' in reverse, reverse
        print('PASS: real AP, consumer task graph, SRG bytecode, reverse classic mapping and fixture packaging', flush=True)
        # The plugin keeps these files outside classes: deleting either must regenerate both.
        for output in [raw, root / 'build/tmp/compileJava/compileJava-mappings.tsrg']:
            output.unlink()
            log = gradle(root, 'contractConsumer', '-Psmoke')
            assert output.is_file(), log
            assert json.loads(raw.read_text())['mappings']['dev/minetex/client/mixin/FontMixin']
        print('PASS: deleted AP refmap/mappings are regenerated through the consumer', flush=True)


if __name__ == '__main__':
    main()
