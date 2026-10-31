#!/usr/bin/env python3
"""Run the actual old/new whole ProductionProbe with cached Gson and API stubs.

This proves private file-hash/parser behavior and --release16 compatibility under
an existing JDK17. It does not prove JDK16 execution, Gson2.8.0, Forge ABI or games.
All generated Java/classes/resources and physical test files stay under /tmp.
"""
import argparse
import hashlib
import json
from pathlib import Path
import re
import shutil
import struct
import subprocess
import tempfile

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--repo', required=True, type=Path)
parser.add_argument('--java-home', required=True, type=Path)
parser.add_argument('--gson', required=True, type=Path)
parser.add_argument('--baseline', default='a8359aef593ce8fff3185631b796b1596816c0e5')
parser.add_argument('--out', required=True, type=Path)
args = parser.parse_args()
repo, java, gson = args.repo.resolve(), args.java_home.resolve(), args.gson.resolve()
assert shutil.disk_usage(repo).free >= 10 * 1024**3, 'Preserve host 10 GiB'
assert gson.is_file() and (java / 'bin/javac').is_file() and (java / 'bin/java').is_file()
subject = 'compat/mc1204-production-smoke/src/main/java/dev/minetex/smoke/production/ProductionProbe.java'
before = subprocess.check_output(['git', 'show', args.baseline + ':' + subject], cwd=repo)
after = (repo / subject).read_bytes()
# Normalize only the two approved changes, rejecting other caller/assertion edits.
replacement = '''        StringBuilder hash = new StringBuilder(64);
        for (byte value : digest.digest()) {
            hash.append(Character.forDigit((value >>> 4) & 15, 16));
            hash.append(Character.forDigit(value & 15, 16));
        }
        return hash.toString();'''
normalized = after.decode().replace('new JsonParser().parse(', 'JsonParser.parseReader(')
assert normalized.count(replacement) == 1
normalized = normalized.replace(replacement, '        return HexFormat.of().formatHex(digest.digest());')
normalized = normalized.replace('import java.util.jar.JarFile;', 'import java.util.HexFormat;\nimport java.util.jar.JarFile;')
assert normalized.encode() == before, 'Unexpected shared ProductionProbe change'

STUBS = {
    'dev/minetex/smoke/SmokeStartup.java': '''package dev.minetex.smoke;
public final class SmokeStartup {
 public static boolean isReady(net.minecraft.client.Minecraft m) { throw new AssertionError("Not a game probe"); }
}''',
    'dev/minetex/smoke/production/ProductionSmokeMod.java': '''package dev.minetex.smoke.production;
public final class ProductionSmokeMod { public static final String MOD_ID = "minetex_production_smoke"; }''',
    'net/minecraft/client/Minecraft.java': '''package net.minecraft.client;
public final class Minecraft { public Object getOverlay() { throw new AssertionError("Not a game probe"); } }''',
    'net/minecraft/SharedConstants.java': '''package net.minecraft;
public final class SharedConstants {
 public static Version getCurrentVersion() { throw new AssertionError("Not a game probe"); }
 public static class Version { public String getId() { throw new AssertionError("Not a game probe"); } }
}''',
    'net/minecraftforge/fml/ModList.java': '''package net.minecraftforge.fml;
import java.nio.file.Path; import java.util.Optional;
public final class ModList {
 public static ModList get() { throw new AssertionError("Not a game probe"); }
 public Optional<Object> getModObjectById(String id) { throw new AssertionError("Not a game probe"); }
 public Optional<Object> getModContainerById(String id) { throw new AssertionError("Not a game probe"); }
 public Info getModFileById(String id) { throw new AssertionError("Not a game probe"); }
 public static class Info { public ModFile getFile() { throw new AssertionError("Not a game probe"); } }
 public static class ModFile { public Path getFilePath() { throw new AssertionError("Not a game probe"); } }
}''',
    'net/minecraftforge/fml/loading/FMLLoader.java': '''package net.minecraftforge.fml.loading;
public final class FMLLoader {
 public static boolean isProduction() { throw new AssertionError("Not a game probe"); }
 public static String getNaming() { throw new AssertionError("Not a game probe"); }
 public static Info versionInfo() { throw new AssertionError("Not a game probe"); }
 public static class Info { public String mcAndForgeVersion() { throw new AssertionError("Not a game probe"); } }
}''',
    'net/minecraftforge/versions/forge/ForgeVersion.java': '''package net.minecraftforge.versions.forge;
public final class ForgeVersion { public static String getVersion() { throw new AssertionError("Not a game probe"); } }''',
}
HARNESS = '''import java.lang.reflect.*;
import java.nio.file.*;
import com.google.gson.*;
public final class ProbeMethods {
 private static JsonElement invoke(Method method, Object... arguments) throws Exception {
  try { return new Gson().toJsonTree(method.invoke(null, arguments)); }
  catch (InvocationTargetException error) {
   Throwable cause = error.getCause();
   JsonObject result = new JsonObject(); result.addProperty("exception", cause.getClass().getName());
   result.addProperty("message", cause.getMessage()); return result;
  }
 }
 public static void main(String[] arguments) throws Exception {
  Class<?> subject = Class.forName("dev.minetex.smoke.production.ProductionProbe");
  Method hash = subject.getDeclaredMethod("sha256", Path.class); hash.setAccessible(true);
  Method target = subject.getDeclaredMethod("expectedTarget"); target.setAccessible(true);
  if (hash.getParameterCount() != 1 || hash.getParameterTypes()[0] != Path.class) throw new AssertionError("Expected only actual physical Path input");
  Path data = Path.of(arguments[0]), resource = Path.of(arguments[1]).resolve("minetex-production-target.json");
  JsonObject result = new JsonObject(), hashes = new JsonObject(), targets = new JsonObject();
  try (var files = Files.list(data.resolve("hashes"))) {
   for (Path file : files.sorted().toList()) hashes.add(file.getFileName().toString(), invoke(hash, file));
  }
  hashes.add("missing", invoke(hash, data.resolve("missing-file")));
  hashes.add("directory", invoke(hash, data.resolve("hashes")));
  try (var files = Files.list(data.resolve("targets"))) {
   for (Path file : files.sorted().toList()) {
    Files.copy(file, resource, StandardCopyOption.REPLACE_EXISTING);
    targets.add(file.getFileName().toString(), invoke(target));
   }
  }
  Files.deleteIfExists(resource); targets.add("missing-resource", invoke(target));
  result.add("hashes", hashes); result.add("targets", targets);
  System.out.println(new Gson().toJson(result));
 }
}'''

with tempfile.TemporaryDirectory(prefix='minetex-1171-probe-', dir='/tmp') as temp:
    root = Path(temp)
    data = root / 'data'
    (data / 'hashes').mkdir(parents=True)
    (data / 'targets').mkdir()
    leading = next(str(i).encode() for i in range(10000) if hashlib.sha256(str(i).encode()).hexdigest().startswith('00'))
    hashes = {'empty': b'', 'abc': b'abc', 'leading-zero': leading,
              'all-byte-values': bytes(range(256)), 'stream-boundary': bytes(range(256)) * 80}
    for name, contents in hashes.items():
        (data / 'hashes' / name).write_bytes(contents)
    targets = {
        'valid': '{"minecraft":"1.17.1","forge":"1.17.1-37.1.1"}',
        'valid-reordered': '{"forge":"1.17.1-37.1.1","minecraft":"1.17.1"}',
        'empty-strings': '{"minecraft":"","forge":""}',
        'different-game-strings': '{"minecraft":"1.18","forge":"1.18-38.0.17"}',
        'missing-key': '{"minecraft":"1.17.1"}',
        'missing-minecraft-same-size': '{"other":"1.17.1","forge":"1.17.1-37.1.1"}',
        'extra-key': '{"minecraft":"1.17.1","forge":"1.17.1-37.1.1","extra":true}',
        'number': '{"minecraft":1171,"forge":"1.17.1-37.1.1"}',
        'boolean': '{"minecraft":"1.17.1","forge":true}',
        'null-field': '{"minecraft":"1.17.1","forge":null}',
        'array-field': '{"minecraft":"1.17.1","forge":[]}',
        'object-field': '{"minecraft":"1.17.1","forge":{}}',
        'root-array': '[]', 'root-null': 'null', 'root-string': '"text"',
        'malformed': '{"minecraft":',
        'trailing-json': '{"minecraft":"1.17.1","forge":"1.17.1-37.1.1"} {}',
        'duplicate-key-existing-parser-behavior': '{"minecraft":"old","minecraft":"1.17.1","forge":"1.17.1-37.1.1"}',
    }
    for name, document in targets.items():
        (data / 'targets' / name).write_text(document)
    outputs, compile_results = {}, {}
    for label, source, release in [('before', before, 17), ('after', after, 16)]:
        source_root, classes = root / label / 'src', root / label / 'classes'
        classes.mkdir(parents=True)
        sources = dict(STUBS)
        sources['dev/minetex/smoke/production/ProductionProbe.java'] = source.decode()
        sources['ProbeMethods.java'] = HARNESS
        for name, text in sources.items():
            path = source_root / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(text)
        command = [str(java / 'bin/javac'), '--release', str(release), '-classpath', str(gson),
                   '-d', str(classes), *[str(source_root / name) for name in sources]]
        if label == 'before':
            red_command = command.copy()
            red_command[2] = '16'
            red = subprocess.run(red_command, capture_output=True, text=True)
            assert red.returncode != 0 and 'HexFormat' in red.stderr, red.stderr
            baseline_java16_red = dict(exit=red.returncode, stderr=red.stderr,
                                       scope='Actual old whole Probe rejects Java16 API due to HexFormat')
        compile_result = subprocess.run(command, capture_output=True, text=True)
        assert compile_result.returncode == 0, compile_result.stderr
        subject_class = classes / 'dev/minetex/smoke/production/ProductionProbe.class'
        major = struct.unpack('>H', subject_class.read_bytes()[6:8])[0]
        assert major == (61 if label == 'before' else 60)
        run = subprocess.run([str(java / 'bin/java'), '-Xmx64m', '-cp', str(classes) + ':' + str(gson),
                              'ProbeMethods', str(data), str(classes)], capture_output=True, text=True)
        assert run.returncode == 0, run.stderr
        outputs[label] = json.loads(run.stdout)
        compile_results[label] = dict(release=release, major=major, stderr=compile_result.stderr,
                                      source_sha256=hashlib.sha256(source).hexdigest())
    assert outputs['before'] == outputs['after'], 'Actual old/new method behavior differs'
    for name, contents in hashes.items():
        actual = outputs['after']['hashes'][name]
        assert actual == hashlib.sha256(contents).hexdigest() and re.fullmatch('[0-9a-f]{64}', actual)
    assert outputs['after']['hashes']['leading-zero'].startswith('00')
    for name in ['missing', 'directory']:
        assert 'exception' in outputs['after']['hashes'][name]
    accepted = {'valid', 'valid-reordered', 'empty-strings', 'different-game-strings',
                'duplicate-key-existing-parser-behavior'}
    for name, result in outputs['after']['targets'].items():
        assert ('exception' not in result) == (name in accepted), (name, result)
    report = dict(status='PASS', scope='ACTUAL_WHOLE_PROBE_PRIVATE_METHODS_WITH_STUB_EXTERNAL_APIS',
                  java_version=subprocess.check_output([str(java / 'bin/java'), '-version'], stderr=subprocess.STDOUT, text=True),
                  java_home=str(java), gson=dict(path=str(gson), sha256=hashlib.sha256(gson.read_bytes()).hexdigest()),
                  baseline=args.baseline, baseline_java16_red=baseline_java16_red, subject=subject, normalized_shared_diff='ONLY_HEXFORMAT_AND_PARSER_CALL',
                  compile=compile_results, actual_results=outputs['after'],
                  physical_hash_cases=len(hashes), hash_error_cases=2, parser_cases=len(targets) + 1,
                  limits=['JDK17 --release16/major60, NOT actual JDK16 execution',
                          'Cached Gson2.14.0 only; NOT Gson2.8.0 runtime proof',
                          'External game/Forge APIs are fail-on-call stubs, NOT native ABI or client verification',
                          'Only sha256/expectedTarget invoked; real loaded ModFile verification remains future runtime gate'])
    args.out.parent.mkdir(parents=True, exist_ok=True)
    args.out.write_text(json.dumps(report, indent=2) + '\n')
    print(json.dumps(dict(status=report['status'], cases=[len(hashes), 2, len(targets) + 1],
                          report=str(args.out), sha256=hashlib.sha256(args.out.read_bytes()).hexdigest())))
