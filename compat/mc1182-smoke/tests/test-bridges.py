#!/usr/bin/env python3
"""Exercise the actual fixture bridges against isolated native API boundaries.

These probes verify delegation and field selection, not native game ABI or weaving.
All temporary compilation outputs live under /tmp; no Gradle/game build is run.
"""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess
import tempfile

parser = argparse.ArgumentParser()
parser.add_argument('--repo', required=True, type=Path)
parser.add_argument('--java-home', required=True, type=Path)
args = parser.parse_args()
repo = args.repo.resolve()
java_home = args.java_home.resolve()
for tool in ('javac', 'java'):
    if not (java_home / 'bin' / tool).is_file():
        parser.error(f'Existing JDK required; missing {java_home / "bin" / tool}')

COMMON = {
    'net/minecraft/client/NarratorStatus.java': '''package net.minecraft.client;
public enum NarratorStatus { OFF, ALL }''',
    'net/minecraft/client/Minecraft.java': '''package net.minecraft.client;
public final class Minecraft {
    public Options options = new Options();
}''',
    'net/minecraft/network/chat/Component.java': '''package net.minecraft.network.chat;
public class Component {
    public static int calls;
    public static MutableComponent last;
    protected final String text;
    protected Component(String text) { this.text = text; }
    public static MutableComponent literal(String text) {
        calls++; last = new MutableComponent(text); return last;
    }
    public String getString() { return text; }
}''',
    'net/minecraft/network/chat/MutableComponent.java': '''package net.minecraft.network.chat;
public class MutableComponent extends Component {
    public Object style;
    public MutableComponent(String text) { super(text); }
    public MutableComponent withStyle(Object style) { this.style = style; return this; }
}''',
}
MODERN = {
    'net/minecraft/client/OptionInstance.java': '''package net.minecraft.client;
public final class OptionInstance<T> {
    public T value;
    public int writes;
    public RuntimeException failure;
    public OptionInstance(T initial) { value = initial; }
    public void set(T next) {
        writes++;
        if (failure != null) throw failure;
        value = next;
    }
}''',
    'net/minecraft/client/Options.java': '''package net.minecraft.client;
public final class Options {
    public final OptionInstance<NarratorStatus> narratorValue = new OptionInstance<>(NarratorStatus.ALL);
    public final OptionInstance<Integer> guiScaleValue = new OptionInstance<>(9);
    public final OptionInstance<Double> chatWidthValue = new OptionInstance<>(0.31);
    public final OptionInstance<Double> chatScaleValue = new OptionInstance<>(0.32);
    public final OptionInstance<Double> chatHeightUnfocusedValue = new OptionInstance<>(0.33);
    public final OptionInstance<Double> chatOpacityValue = new OptionInstance<>(0.34);
    public final OptionInstance<Double> chatLineSpacingValue = new OptionInstance<>(0.35);
    public final OptionInstance<Double> textBackgroundOpacityValue = new OptionInstance<>(0.36);
    public final Object untouched = new Object();
    public double chatHeightFocused = 0.73;
    public OptionInstance<NarratorStatus> narrator() { return narratorValue; }
    public OptionInstance<Integer> guiScale() { return guiScaleValue; }
    public OptionInstance<Double> chatWidth() { return chatWidthValue; }
    public OptionInstance<Double> chatScale() { return chatScaleValue; }
    public OptionInstance<Double> chatHeightUnfocused() { return chatHeightUnfocusedValue; }
    public OptionInstance<Double> chatOpacity() { return chatOpacityValue; }
    public OptionInstance<Double> chatLineSpacing() { return chatLineSpacingValue; }
    public OptionInstance<Double> textBackgroundOpacity() { return textBackgroundOpacityValue; }
}''',
}
OLD = {
    'net/minecraft/network/chat/TextComponent.java': '''package net.minecraft.network.chat;
public final class TextComponent extends MutableComponent {
    public static int constructions;
    public static TextComponent lastConstructed;
    public TextComponent(String text) {
        super(text); constructions++; lastConstructed = this;
    }
}''',
    'net/minecraft/client/Options.java': '''package net.minecraft.client;
public final class Options {
    public NarratorStatus narratorStatus = NarratorStatus.ALL;
    public int guiScale = 9;
    public double chatWidth = 0.31;
    public double chatScale = 0.32;
    public double chatHeightUnfocused = 0.33;
    public double chatOpacity = 0.34;
    public double chatLineSpacing = 0.35;
    public double textBackgroundOpacity = 0.36;
    public final Object untouched = new Object();
    public double chatHeightFocused = 0.73;
}''',
}
PROBE = r'''package dev.minetex.smoke;
import java.util.Arrays;
import net.minecraft.client.*;
import net.minecraft.network.chat.*;

public final class BridgeProbe {
    private static int checks;
    private static void check(boolean value, String message) {
        checks++;
        if (!value) throw new AssertionError(message);
    }
    @READ@
    public static void main(String[] args) {
        Minecraft minecraft = new Minecraft();
        Options original = minecraft.options;
        Object untouched = original.untouched;
        Runnable[] setters = {
            () -> SmokeOptions.narrator(minecraft, NarratorStatus.OFF),
            () -> SmokeOptions.guiScale(minecraft, 2),
            () -> SmokeOptions.chatWidth(minecraft, 1.0),
            () -> SmokeOptions.chatScale(minecraft, 1.0),
            () -> SmokeOptions.chatHeightUnfocused(minecraft, 1.0),
            () -> SmokeOptions.chatOpacity(minecraft, 1.0),
            () -> SmokeOptions.chatLineSpacing(minecraft, 0.0),
            () -> SmokeOptions.textBackgroundOpacity(minecraft, 0.7)
        };
        Object[] expected = { NarratorStatus.OFF, 2, 1.0, 1.0, 1.0, 1.0, 0.0, 0.7 };
        for (int index = 0; index < setters.length; index++) {
            Object[] before = read(original);
            setters[index].run();
            Object[] after = read(original);
            check(expected[index].equals(after[index]), "selected native setting " + index);
            for (int other = 0; other < before.length; other++) {
                if (other != index) check(before[other].equals(after[other]), "unrelated setting " + other);
            }
            check(original == minecraft.options && untouched == original.untouched
                    && original.chatHeightFocused == 0.73, "original options and untouched fields");
        }
        check(Arrays.equals(read(original), expected), "complete initial fixture setup");
        SmokeOptions.chatWidth(minecraft, 0.25);
        SmokeOptions.guiScale(minecraft, 3);
        check(read(original)[2].equals(0.25) && read(original)[1].equals(3), "narrow setup");
        SmokeOptions.chatWidth(minecraft, 1.0);
        SmokeOptions.guiScale(minecraft, 2);
        check(Arrays.equals(read(original), expected), "restore setup changes only width and scale");
        @DELEGATION@
        Object style = new Object();
        String[] texts = { "Original hover text", "Source retained: \\(x^2\\)", "αβ: $5 and $10.\\nsecond line" };
        for (String text : texts) {
            MutableComponent result = SmokeText.literal(text);
            check(result == @NATIVE_FACTORY_RESULT@, "original native factory result identity");
            check(result.getString().equals(text), "unchanged source string");
            check(result.withStyle(style) == result && result.style == style, "native mutable fluent style");
        }
        check(@FACTORY_COUNT@ == texts.length, "native factory exactly once per literal");
        @OTHER_FACTORY_CHECK@
        System.out.println("BRIDGE_PROBE checks=" + checks);
    }
}'''

reports = []
with tempfile.TemporaryDirectory(prefix='minetex-1182-bridges-', dir='/tmp') as temporary:
    root = Path(temporary)
    for name, overlay, native in [('default', 'compat/pre12111-smoke', MODERN),
                                  ('1.18.2', 'compat/mc1182-smoke', OLD)]:
        old = name == '1.18.2'
        work = root / name
        sources = dict(COMMON, **native)
        values = (['o.narratorStatus', 'o.guiScale', 'o.chatWidth', 'o.chatScale',
                   'o.chatHeightUnfocused', 'o.chatOpacity', 'o.chatLineSpacing', 'o.textBackgroundOpacity']
                  if old else [f'o.{key}Value.value' for key in
                               ['narrator', 'guiScale', 'chatWidth', 'chatScale', 'chatHeightUnfocused',
                                'chatOpacity', 'chatLineSpacing', 'textBackgroundOpacity']])
        probe = PROBE.replace('@READ@', 'private static Object[] read(Options o) { return new Object[]{'
                              + ', '.join(values) + '}; }')
        delegation = '' if old else '''
        check(original.narratorValue.writes == 1 && original.guiScaleValue.writes == 3
                && original.chatWidthValue.writes == 3 && original.chatScaleValue.writes == 1
                && original.chatHeightUnfocusedValue.writes == 1 && original.chatOpacityValue.writes == 1
                && original.chatLineSpacingValue.writes == 1 && original.textBackgroundOpacityValue.writes == 1,
                "each existing native setter called exactly once");
        RuntimeException failure = new IllegalStateException("native setter failure");
        original.chatOpacityValue.failure = failure;
        try {
            SmokeOptions.chatOpacity(minecraft, 0.12);
            throw new AssertionError("native setter failure swallowed");
        } catch (RuntimeException actual) {
            check(actual == failure, "native setter exception identity preserved");
        }
        check(original.chatOpacityValue.writes == 2 && original.chatOpacityValue.value == 1.0,
                "failing original setter called once without retry");'''
        replacements = {
            '@DELEGATION@': delegation,
            '@NATIVE_FACTORY_RESULT@': 'TextComponent.lastConstructed' if old else 'Component.last',
            '@FACTORY_COUNT@': 'TextComponent.constructions' if old else 'Component.calls',
            '@OTHER_FACTORY_CHECK@': 'check(Component.calls == 0, "no synthetic modern factory in old API");' if old else '',
        }
        for key, value in replacements.items():
            probe = probe.replace(key, value)
        sources['dev/minetex/smoke/BridgeProbe.java'] = probe
        for path, content in sources.items():
            destination = work / 'src' / path
            destination.parent.mkdir(parents=True, exist_ok=True)
            destination.write_text(content)
        selected = []
        for filename in ('SmokeText.java', 'SmokeOptions.java'):
            source = repo / overlay / 'src/main/java/dev/minetex/smoke' / filename
            if not source.is_file():
                parser.error(f'Missing actual selected helper: {source}')
            destination = work / 'src/dev/minetex/smoke' / filename
            destination.write_bytes(source.read_bytes())
            selected.append({'path': str(source.relative_to(repo)),
                             'sha256': hashlib.sha256(source.read_bytes()).hexdigest()})
        subprocess.run([str(java_home / 'bin/javac'), '--release', '17', '-d', str(work / 'classes'),
                        *map(str, sorted((work / 'src').rglob('*.java')))], check=True)
        output = subprocess.check_output([str(java_home / 'bin/java'), '-cp', str(work / 'classes'),
                                          'dev.minetex.smoke.BridgeProbe'], text=True).strip()
        reports.append({'family': name, 'selected': selected, 'result': output})
print(json.dumps({'scope': 'actual helper delegation against native API stubs; no game ABI/weaving proof',
                  'java_home': str(java_home), 'reports': reports}, indent=2))
