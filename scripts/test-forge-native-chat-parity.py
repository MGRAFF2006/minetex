#!/usr/bin/env python3
"""Synthetic bytecode contract for the real helper; no game/FG/client proof.

Uses only a supplied JDK17 and cached ASM9.10.1. No Gradle or network operations.
"""
import argparse
import hashlib
import json
from pathlib import Path
import struct
import subprocess
import tempfile
from zipfile import ZipFile

REPO = Path(__file__).resolve().parents[1]
OWNER = 'net/minecraft/client/gui/components/ChatComponent'


def write(root, name, text):
    path = root / name
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text)
    return path


def methods(blob):
    """Independent classfile reader, comparing raw method_info without ASM."""
    position = 8

    def u2():
        nonlocal position
        result = struct.unpack_from('>H', blob, position)[0]
        position += 2
        return result

    count = u2()
    pool, index = {}, 1
    while index < count:
        tag = blob[position]
        position += 1
        if tag == 1:
            size = u2()
            pool[index] = blob[position:position + size].decode()
            position += size
        elif tag in (3, 4, 9, 10, 11, 12, 17, 18):
            position += 4
        elif tag in (5, 6):
            position += 8
            index += 1
        elif tag in (7, 8, 16, 19, 20):
            position += 2
        elif tag == 15:
            position += 3
        else:
            raise AssertionError(f'Unknown constant pool tag {tag}')
        index += 1
    position += 6
    interfaces = u2()
    position += 2 * interfaces

    def member():
        nonlocal position
        start = position
        u2()
        name, descriptor = pool[u2()], pool[u2()]
        for _ in range(u2()):
            u2()
            size = struct.unpack_from('>I', blob, position)[0]
            position += 4 + size
        return (name, descriptor), blob[start:position]

    for _ in range(u2()):
        member()
    return dict(member() for _ in range(u2()))


HARNESS = r'''
import java.net.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;
import org.objectweb.asm.tree.*;

public class NativeParityContract {
    interface Check { void run() throws Exception; }
    static int rejected;
    static void fails(Check check) throws Exception {
        try { check.run(); } catch (IllegalArgumentException expected) { rejected++; return; }
        throw new AssertionError("Expected fail-closed rejection");
    }
    static int height(Class<?> type, boolean focused, double f, double u, double spacing) throws Exception {
        Object chat = type.getConstructor().newInstance();
        type.getField("focused").set(chat, focused);
        Object minecraft = type.getField("minecraft").get(chat);
        Object options = minecraft.getClass().getField("options").get(minecraft);
        options.getClass().getField("focused").set(options, f);
        options.getClass().getField("unfocused").set(options, u);
        options.getClass().getField("spacing").set(options, spacing);
        return (int)type.getMethod("getHeight").invoke(chat);
    }
    static Class<?> load(Path path) throws Exception {
        return new URLClassLoader(new URL[]{path.toUri().toURL()}, ClassLoader.getPlatformClassLoader())
                .loadClass(ForgeNativeChatParity.OWNER.replace('/', '.'));
    }
    static byte[] mutate(byte[] input, boolean access) {
        ClassNode node = ForgeNativeChatParity.read(input);
        if (access) node.fields.stream().filter(f -> f.name.equals("options")).findFirst().orElseThrow().access = Opcodes.ACC_PRIVATE;
        else node.methods.removeIf(m -> m.name.equals("getHeight") && m.desc.equals("()I"));
        ClassWriter writer = new ClassWriter(0); node.accept(writer); return writer.toByteArray();
    }
    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        byte[] bad, good;
        try (ZipFile zip = new ZipFile(root.resolve("original/game.jar").toFile())) { bad = ForgeNativeChatParity.entry(zip, ForgeNativeChatParity.ENTRY); }
        good = Files.readAllBytes(root.resolve("good/" + ForgeNativeChatParity.ENTRY));
        MethodNode nativeMethod = ForgeNativeChatParity.method(ForgeNativeChatParity.read(good), "getHeight", "()I");
        ForgeNativeChatParity.validateNativeBody(nativeMethod);
        ClassWriter obfuscated = new ClassWriter(0);
        new ClassReader(good).accept(new ClassRemapper(obfuscated, new SimpleRemapper(Opcodes.ASM9,
                Map.of(ForgeNativeChatParity.OWNER, "obfuscated/C",
                       ForgeNativeChatParity.OWNER + ".getHeight()I", "a",
                       ForgeNativeChatParity.OWNER + ".isChatFocused()Z", "b"))), 0);
        Path mapping = root.resolve("actual-forward.srg");
        Files.writeString(mapping, "CL: " + ForgeNativeChatParity.OWNER + " obfuscated/C\nMD: " + ForgeNativeChatParity.OWNER
                + "/getHeight ()I obfuscated/C/a ()I\nMD: " + ForgeNativeChatParity.OWNER + "/isChatFocused ()Z obfuscated/C/b ()Z\n");
        if (!ForgeNativeChatParity.canonical(nativeMethod).equals(ForgeNativeChatParity.canonical(
                ForgeNativeChatParity.namedNativeMethod(obfuscated.toByteArray(), mapping))))
            throw new AssertionError("Actual forward mapping was not reversed for native canonical code");
        try (ZipFile zip = new ZipFile(root.resolve("original/game.jar").toFile())) { ForgeNativeChatParity.validateReferences(nativeMethod, zip); }
        fails(() -> ForgeNativeChatParity.validateNativeBody(ForgeNativeChatParity.method(ForgeNativeChatParity.read(bad), "getHeight", "()I")));
        fails(() -> ForgeNativeChatParity.graft(bad, mutate(good, false)));
        MethodNode unknown = ForgeNativeChatParity.method(ForgeNativeChatParity.read(good), "getHeight", "()I");
        unknown.instructions.insert(new InsnNode(Opcodes.NOP));
        fails(() -> ForgeNativeChatParity.validateNativeBody(unknown));
        try (ZipFile zip = new ZipFile(root.resolve("inaccessible.jar").toFile())) {
            fails(() -> ForgeNativeChatParity.validateReferences(nativeMethod, zip));
        }
        byte[] fixed = ForgeNativeChatParity.graft(bad, good);
        ForgeNativeChatParity.verifyPreservedMembers(bad, fixed);
        if (!ForgeNativeChatParity.canonical(ForgeNativeChatParity.method(ForgeNativeChatParity.read(fixed), "getHeight", "()I"))
                .equals(ForgeNativeChatParity.canonical(nativeMethod))) throw new AssertionError("Native Code differs");
        Path output = root.resolve("derived/game.jar");
        ForgeNativeChatParity.rewriteArchive(root.resolve("original/game.jar"), output, ForgeNativeChatParity.ENTRY, fixed);
        fails(() -> ForgeNativeChatParity.rewriteArchive(root.resolve("signed.jar"), root.resolve("signed-derived.jar"), ForgeNativeChatParity.ENTRY, fixed));
        Class<?> old = load(root.resolve("original/game.jar")), upstream = load(root.resolve("good")), repaired = load(output);
        if (height(old, true, .6, .3, .5) != 60 || height(repaired, true, .6, .3, .5) != 40)
            throw new AssertionError("Relevant synthetic regression not reproduced/repaired");
        int vectors = 0;
        for (boolean focus : new boolean[]{false, true})
            for (double f : new double[]{0, .3, .6, 1})
                for (double u : new double[]{0, .3, .6, 1})
                    for (double spacing : new double[]{0, .5, 1}) {
                        if (height(repaired, focus, f, u, spacing) != height(upstream, focus, f, u, spacing))
                            throw new AssertionError("Branch parity failure");
                        vectors++;
                    }
        if ((int)repaired.getMethod("forgeOnly").invoke(repaired.getConstructor().newInstance()) != 17)
            throw new AssertionError("Other Forge method replaced");
        if (!repaired.getMethod("getHeight").getAnnotation(Deprecated.class).since().equals("keep-destination"))
            throw new AssertionError("Destination annotation lost");
        System.out.println("{\"synthetic\":true,\"vectors\":" + vectors + ",\"rejected\":" + rejected + "}");
    }
}
'''

STATIC_CONTRACT = r'''
import java.nio.file.*;
import java.lang.reflect.*;
import org.gradle.api.file.ConfigurableFileCollection;
import org.codehaus.groovy.control.SourceUnit;
public class PublishedGetterContract {
 public static void main(String[] args) throws Exception {
  Class<?> api = Class.forName("net.minecraftforge.gradle.internal.SlimeLauncherRunTask");
  for (String name : new String[]{"getMinecraftClasspath", "getRuntimeClasspath"}) {
   Method getter = api.getMethod(name);
   if (getter.getParameterCount()!=0 || getter.getReturnType()!=ConfigurableFileCollection.class
       || !Modifier.isPublic(getter.getModifiers())) throw new AssertionError("Published getter contract changed");
  }
  SourceUnit script = SourceUnit.create("forge-native-chat-parity.gradle", Files.readString(Path.of(args[0])));
  script.parse(); script.completePhase(); script.nextPhase(); script.convert();
  String source = Files.readString(Path.of(args[0]));
  String namespaceGuard = source.substring(source.indexOf("def checkPreparedNamespace ="),
      source.indexOf("def guardPreparedNamespace ="));
  groovy.lang.Closure<?> guard = (groovy.lang.Closure<?>)new groovy.lang.GroovyShell().evaluate(
      "import org.gradle.api.GradleException;\n" + namespaceGuard + "\ncheckPreparedNamespace");
  Path temporary = Files.createTempDirectory("minetex-namespace-contract-");
  Path installation = temporary.resolve("official"), output = temporary.resolve("outputs");
  Files.createDirectories(installation.resolve("versions/1.19")); Files.createDirectories(output);
  Path version = installation.resolve("versions/1.19/1.19.json"); Files.writeString(version, "preserve version");
  Files.writeString(installation.resolve("versions/1.19/1.19.jar"), "preserve client");
  guard.call(installation.toFile(), output.toFile());
  int rejected = 0;
  for (Path candidate : new Path[]{installation.resolve("child"), temporary}) {
   try { guard.call(installation.toFile(), candidate.toFile()); throw new AssertionError("Overlap accepted"); }
   catch (org.gradle.api.GradleException expected) { rejected++; }
  }
  Path alias = temporary.resolve("output-alias"); Files.createSymbolicLink(alias, installation);
  try { guard.call(installation.toFile(), alias.toFile()); throw new AssertionError("Alias accepted"); }
  catch (org.gradle.api.GradleException expected) { rejected++; }
  Path hardlink = output.resolve("task-contract.json"); Files.createLink(hardlink, version);
  try { guard.call(installation.toFile(), output.toFile()); throw new AssertionError("Hardlink accepted"); }
  catch (org.gradle.api.GradleException expected) { rejected++; }
  Files.delete(hardlink); Path childAlias = output.resolve("donor-classes"); Files.createSymbolicLink(childAlias, installation);
  try { guard.call(installation.toFile(), output.toFile()); throw new AssertionError("Nested alias accepted"); }
  catch (org.gradle.api.GradleException expected) { rejected++; }
  Files.delete(childAlias);
  Path nested = installation.resolve("nested"); Files.createDirectories(nested);
  Files.createSymbolicLink(childAlias, nested);
  try { guard.call(installation.toFile(), childAlias.resolve("..").toFile()); throw new AssertionError("Symlink dotdot accepted"); }
  catch (org.gradle.api.GradleException expected) { rejected++; }
  if (!Files.readString(version).equals("preserve version") || rejected != 6) throw new AssertionError("Guard changed input");
  try (var paths = Files.walk(temporary)) {
   for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(path);
  }
  System.out.println("PASS: actual production Gradle namespace closure rejects six overlaps; disjoint input accepted");
  System.out.println("PASS: published FG7.0.29 getter signatures and parity Gradle syntax (not a loaded FG task)");
 }
}
'''


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--java-home', required=True, type=Path)
    parser.add_argument('--asm-cache', type=Path, default=Path.home() / '.gradle/caches/modules-2/files-2.1/org.ow2.asm')
    parser.add_argument('--gradle-home', type=Path, help='optional existing Gradle distribution, paired with --forgegradle-sources')
    parser.add_argument('--forgegradle-sources', type=Path, help='optional cached published FG7.0.29 sources JAR')
    args = parser.parse_args()
    if bool(args.gradle_home) != bool(args.forgegradle_sources):
        parser.error('--gradle-home and --forgegradle-sources must be paired')
    jars = [next((args.asm_cache / name / '9.10.1').glob('*/*.jar')) for name in ('asm', 'asm-tree', 'asm-commons')]
    classpath = ':'.join(map(str, jars))
    javac, java = (str(args.java_home / 'bin' / command) for command in ('javac', 'java'))
    with tempfile.TemporaryDirectory(prefix='minetex-native-parity-') as temporary:
        root = Path(temporary)
        for kind, expression, marker, annotation in [
            ('bad', 'isChatFocused() ? minecraft.options.chatHeightFocused().get() : minecraft.options.chatHeightUnfocused().get() / (minecraft.options.chatLineSpacing().get()+1)', 17, '@Deprecated(since="keep-destination")'),
            ('good', '(isChatFocused() ? minecraft.options.chatHeightFocused().get() : minecraft.options.chatHeightUnfocused().get()) / (minecraft.options.chatLineSpacing().get()+1)', 99, '')]:
            sources = [
                write(root / kind, OWNER + '.java', f'''package net.minecraft.client.gui.components;
public class ChatComponent {{
 public final net.minecraft.client.Minecraft minecraft = new net.minecraft.client.Minecraft();
 public boolean focused;
 public boolean isChatFocused() {{ return focused; }}
 {annotation} public int getHeight() {{ return getHeight({expression}); }}
 public static int getHeight(double v) {{ return (int)Math.floor(v*100); }}
 public int forgeOnly() {{ return {marker}; }}
}}
'''),
                write(root / kind, 'net/minecraft/client/Minecraft.java', '''package net.minecraft.client;
public class Minecraft { public Options options = new Options(); }
'''),
                write(root / kind, 'net/minecraft/client/OptionInstance.java', '''package net.minecraft.client;
public class OptionInstance<T> { private final T value; public OptionInstance(T v) { value=v; } public T get() { return value; } }
'''),
                write(root / kind, 'net/minecraft/client/Options.java', '''package net.minecraft.client;
public class Options {
 public double focused, unfocused, spacing;
 public OptionInstance<Double> chatHeightFocused() { return new OptionInstance<>(focused); }
 public OptionInstance<Double> chatHeightUnfocused() { return new OptionInstance<>(unfocused); }
 public OptionInstance<Double> chatLineSpacing() { return new OptionInstance<>(spacing); }
}
''')]
            subprocess.run([javac, '--release', '17', '-g', *map(str, sources)], check=True)
        (root / 'original').mkdir()
        with ZipFile(root / 'original/game.jar', 'w') as jar:
            for file in (root / 'bad').rglob('*.class'):
                jar.write(file, file.relative_to(root / 'bad').as_posix())
            jar.writestr('META-INF/MANIFEST.MF', 'Manifest-Version: 1.0\nAutomatic-Module-Name: retained.game\n\n')
            jar.writestr('forge-resource.txt', 'Preserve Forge resource bytes.\n')
        # Mutate the declared member accessibility, rather than mocking resolution.
        harness = write(root, 'NativeParityContract.java', HARNESS)
        tools = root / 'tools'
        tools.mkdir()
        subprocess.run([javac, '--release', '17', '-cp', classpath, '-d', str(tools),
                        str(REPO / 'scripts/java/ForgeNativeChatParity.java'), str(harness)], check=True)
        mutator = write(root, 'AccessMutation.java', '''import java.nio.file.*;
public class AccessMutation { public static void main(String[] a) throws Exception {
 Files.write(Path.of(a[1]), NativeParityContract.mutate(Files.readAllBytes(Path.of(a[0])), true));
}}
''')
        subprocess.run([javac, '--release', '17', '-cp', str(tools) + ':' + classpath, '-d', str(tools), str(mutator)], check=True)
        changed = root / 'inaccessible.class'
        command = [java, '-Xmx64m', '-cp', str(tools) + ':' + classpath]
        subprocess.run([*command, 'AccessMutation', str(root / 'bad/net/minecraft/client/Minecraft.class'), str(changed)], check=True)
        with ZipFile(root / 'original/game.jar') as original, ZipFile(root / 'inaccessible.jar', 'w') as changed_zip, ZipFile(root / 'signed.jar', 'w') as signed:
            for entry in original.infolist():
                body = original.read(entry)
                changed_zip.writestr(entry, changed.read_bytes() if entry.filename == 'net/minecraft/client/Minecraft.class' else body)
                signed.writestr(entry, body)
            signed.writestr('META-INF/TEST.SF', 'Signature-Version: 1.0\n')
        report = json.loads(subprocess.check_output([*command, 'NativeParityContract', str(root)], text=True))
        with ZipFile(root / 'original/game.jar') as original, ZipFile(root / 'derived/game.jar') as derived:
            assert original.namelist() == derived.namelist()
            changed_entries = [n for n in original.namelist() if original.read(n) != derived.read(n)]
            assert changed_entries == [OWNER + '.class']
            old, new = methods(original.read(OWNER + '.class')), methods(derived.read(OWNER + '.class'))
            assert old.keys() == new.keys()
            assert old[('getHeight', '()I')] != new[('getHeight', '()I')]
            assert all(old[k] == new[k] for k in old if k != ('getHeight', '()I'))
            report['untouched_methods_byte_exact'] = len(old) - 1
            report['changed_entries'] = changed_entries
        # Output aliases must be rejected before cleanup can delete any input.
        protected = write(root, 'protected/game.jar', 'Preserve this input byte-for-byte.')
        original_bytes = protected.read_bytes()
        alias = root / 'aliased-output'
        alias.symlink_to(protected.parent, target_is_directory=True)
        hardlink = root / 'hardlinked-output.jar'
        hardlink.hardlink_to(protected)
        alias_cases = [
            (alias / protected.name, root / 'alias-proof.json'),
            (protected, root / 'same-path-proof.json'),
            (hardlink, root / 'hardlink-proof.json'),
            (root / 'separate-output.jar', alias / protected.name),
        ]
        for output_alias, report_alias in alias_cases:
            failure = subprocess.run([*command, 'ForgeNativeChatParity', 'derive', str(protected),
                                      str(root / 'original/game.jar'), str(output_alias), str(report_alias),
                                      str(root / 'unused.hash')], capture_output=True, text=True)
            assert protected.is_file() and protected.read_bytes() == original_bytes, 'Aliased cleanup changed the input artifact'
            assert failure.returncode != 0 and 'Cannot overwrite input game artifact' in failure.stderr
        report['input_aliases_rejected_without_mutation'] = len(alias_cases)
        # Recursive class cleanup and report cleanup must never encompass inputs.
        overlap_cases = 0
        for kind in ('nested-install', 'classes-alias', 'mapping-in-classes',
                     'mapping-input-in-classes', 'report-is-version', 'hash-is-mapping',
                     'symlink-dotdot-classes'):
            case = root / ('overlap-' + kind)
            classes = case / 'classes'
            installation = classes / 'official' if kind == 'nested-install' else case / 'official'
            if kind == 'symlink-dotdot-classes':
                installation = case / 'real/official'
                (case / 'real/nested').mkdir(parents=True)
                (case / 'aliases').mkdir()
                (case / 'aliases/link').symlink_to(case / 'real/nested', target_is_directory=True)
                classes = case / 'aliases/link/..'
            version = write(installation, 'versions/1.19/1.19.json', 'preserve version')
            client = write(installation, 'versions/1.19/1.19.jar', 'preserve client')
            mapping = write(case, 'mapping.srg', 'preserve converted mapping')
            mapping_input = write(case, 'mapping.tsrg.gz', 'preserve mapping input')
            proof = case / 'proof.json'
            if kind == 'classes-alias':
                classes.symlink_to(installation, target_is_directory=True)
            elif kind == 'mapping-in-classes':
                mapping = write(classes, 'mapping.srg', 'preserve converted mapping')
            elif kind == 'mapping-input-in-classes':
                mapping_input = write(classes, 'mapping.tsrg.gz', 'preserve mapping input')
            elif kind == 'report-is-version':
                proof = version
            elif kind == 'hash-is-mapping':
                mapping = write(case, 'proof.json.method.sha256', 'preserve converted mapping')
            protected_inputs = {path: path.read_bytes() for path in (version, client, mapping, mapping_input)}
            failure = subprocess.run([*command, 'ForgeNativeChatParity', 'extract', str(installation),
                                      str(mapping), str(classes), str(proof), str(mapping_input)],
                                     capture_output=True, text=True)
            assert failure.returncode != 0 and 'Cannot overwrite input game artifact' in failure.stderr, failure.stderr
            for path, before in protected_inputs.items():
                assert path.is_file() and path.read_bytes() == before, ('Extraction deleted input', kind, path)
            overlap_cases += 1
        for kind in ('direct', 'parent-alias', 'hardlink', 'input-symlink', 'symlink-dotdot-report'):
            case = root / ('validate-overlap-' + kind)
            version = write(case, 'official/versions/1.19/1.19.json', 'preserve version')
            client = write(case, 'official/versions/1.19/1.19.jar', 'preserve client')
            proof = version
            if kind == 'parent-alias':
                alias = case / 'alias'
                alias.symlink_to(version.parent, target_is_directory=True)
                proof = alias / version.name
            elif kind == 'hardlink':
                proof = case / 'proof.json'
                proof.hardlink_to(version)
            elif kind == 'input-symlink':
                proof = write(case, 'external-version.json', version.read_text())
                version.unlink()
                version.symlink_to(proof)
            elif kind == 'symlink-dotdot-report':
                (version.parent / 'nested').mkdir()
                (case / 'aliases').mkdir()
                (case / 'aliases/link').symlink_to(version.parent / 'nested', target_is_directory=True)
                proof = case / 'aliases/link/..' / version.name
            protected_inputs = {path: path.read_bytes() for path in (version, client, proof)}
            failure = subprocess.run([*command, 'ForgeNativeChatParity', 'validate', str(case / 'official'), str(proof)],
                                     capture_output=True, text=True)
            assert failure.returncode != 0 and 'Cannot overwrite input game artifact' in failure.stderr, failure.stderr
            assert all(path.is_file() and path.read_bytes() == before for path, before in protected_inputs.items())
            overlap_cases += 1
        report['extract_validate_input_overlaps_rejected_without_mutation'] = overlap_cases
        # Production CLI pins cannot be bypassed with caller-supplied expected hashes.
        output, proof = root / 'stale.jar', root / 'stale.json'
        output.write_text('stale')
        proof.write_text('{}')
        failure = subprocess.run([*command, 'ForgeNativeChatParity', 'derive', str(root / 'original/game.jar'),
                                  str(root / 'original/game.jar'), str(output), str(proof), str(root / 'unused.hash')], capture_output=True, text=True)
        assert failure.returncode != 0 and 'Unrecognized original named Forge archive' in failure.stderr
        assert not output.exists() and not proof.exists()
        classes = root / 'extracted'
        write(classes, 'old.class', 'stale')
        proof.write_text('{}')
        failure = subprocess.run([*command, 'ForgeNativeChatParity', 'extract', str(root / 'missing'),
                                  str(root / 'unused.map'), str(classes), str(proof), str(root / 'unused.gz')], capture_output=True, text=True)
        assert failure.returncode != 0 and 'Missing prepared official 1.19 installation' in failure.stderr
        assert not proof.exists() and not classes.exists()
        write(root / 'wrong-install', 'versions/1.19/1.19.json', '{"id":"1.19"}')
        write(root / 'wrong-install', 'versions/1.19/1.19.jar', 'synthetic invalid input')
        proof.write_text('{}')
        failure = subprocess.run([*command, 'ForgeNativeChatParity', 'validate', str(root / 'wrong-install'), str(proof)], capture_output=True, text=True)
        assert failure.returncode != 0 and 'Unexpected official 1.19 version JSON' in failure.stderr
        assert not proof.exists()
        output.write_text('stale')
        proof.write_text('{}')
        failure = subprocess.run([*command, 'ForgeNativeChatParity', 'derive', str(root / 'missing.jar'),
                                  str(root / 'original/game.jar'), str(output), str(proof), str(root / 'unused.hash')], capture_output=True, text=True)
        assert failure.returncode != 0 and not output.exists() and not proof.exists()
        report['stale_production_outputs_cleared'] = True
        if args.gradle_home:
            assert hashlib.sha256(args.forgegradle_sources.read_bytes()).hexdigest() == 'c301b85ddee99fc11c223047531dba2352eaaf7686163503c0691b4c957fdbc4', 'Not the inspected published FG7.0.29 sources'
            name = 'net/minecraftforge/gradle/internal/SlimeLauncherRunTask.java'
            with ZipFile(args.forgegradle_sources) as archive:
                api = write(root, name, archive.read(name).decode())
            contract = write(root, 'PublishedGetterContract.java', STATIC_CONTRACT)
            gradle_classpath = ':'.join(str(p) for p in (args.gradle_home / 'lib').rglob('*.jar'))
            subprocess.run([javac, '-J-Xmx128m', '--release', '17', '-cp', gradle_classpath,
                            '-d', str(tools), str(api), str(contract)], check=True)
            subprocess.run([java, '-Xmx128m', '-cp', str(tools) + ':' + gradle_classpath,
                            'PublishedGetterContract', str(REPO / 'gradle/forge-native-chat-parity.gradle')], check=True)
            report['published_getters_and_gradle_syntax'] = True
        print(json.dumps(report, indent=2))


if __name__ == '__main__':
    main()
