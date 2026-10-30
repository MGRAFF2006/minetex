#!/usr/bin/env python3
"""Exercise the actual three native-message bridges; stubs do not prove game weaving."""
import argparse
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import tempfile


parser = argparse.ArgumentParser()
parser.add_argument('--repo', required=True, type=Path)
parser.add_argument('--java-home', required=True, type=Path)
args = parser.parse_args()
repo = args.repo.resolve()
assert shutil.disk_usage(repo).free >= 10 * 1024**3, 'Preserve 10 GiB on the host'

COMMON = {
    'net/minecraft/network/chat/Component.java': '''package net.minecraft.network.chat;
public final class Component {
    private String text;
    private Component(String text) { this.text = text; }
    public static Component literal(String text) { return new Component(text); }
    public String getString() { return text; }
    public void append(String suffix) { text += suffix; }
}''',
    'net/minecraft/network/chat/Style.java': '''package net.minecraft.network.chat;
public final class Style {}''',
    'net/minecraft/util/FormattedCharSink.java': '''package net.minecraft.util;
import net.minecraft.network.chat.Style;
@FunctionalInterface public interface FormattedCharSink {
    boolean accept(int index, Style style, int codepoint);
}''',
    'net/minecraft/util/FormattedCharSequence.java': '''package net.minecraft.util;
public interface FormattedCharSequence {
    default boolean accept(FormattedCharSink sink) {
        throw new UnsupportedOperationException("Native ID-refresh display is not exercised offline");
    }
}''',
    'org/spongepowered/asm/mixin/Mixin.java': '''package org.spongepowered.asm.mixin;
public @interface Mixin { Class<?>[] value(); }''',
    'org/spongepowered/asm/mixin/gen/Accessor.java': '''package org.spongepowered.asm.mixin.gen;
public @interface Accessor { String value(); }''',
    'org/spongepowered/asm/mixin/gen/Invoker.java': '''package org.spongepowered.asm.mixin.gen;
public @interface Invoker { String value() default ""; }''',
}
MODERN = {
    'net/minecraft/network/chat/MessageSignature.java': '''package net.minecraft.network.chat;
public record MessageSignature(byte[] bytes) {}''',
    'net/minecraft/client/GuiMessageTag.java': '''package net.minecraft.client;
public final class GuiMessageTag {
    public static GuiMessageTag chatNotSecure() { return new GuiMessageTag(); }
}''',
    'net/minecraft/client/GuiMessage.java': '''package net.minecraft.client;
import net.minecraft.network.chat.*;
import net.minecraft.util.FormattedCharSequence;
public record GuiMessage(Component content, MessageSignature @ACCESSOR@, GuiMessageTag tag) {
    public record Line(FormattedCharSequence content) {}
}''',
    'net/minecraft/client/gui/components/ChatComponent.java': '''package net.minecraft.client.gui.components;
import java.util.*;
import dev.minetex.smoke.mixin.ChatAccessor;
import net.minecraft.client.*;
import net.minecraft.network.chat.*;
public class ChatComponent implements ChatAccessor {
    public final List<GuiMessage> messages = new ArrayList<>();
    public final List<GuiMessage.Line> lines = new ArrayList<>();
    public int additions;
    public void addMessage(Component text, MessageSignature signature, GuiMessageTag tag) {
        additions++;
        messages.add(new GuiMessage(text, signature, tag));
    }
    public List<GuiMessage> minetexSmoke$messages() { return messages; }
    public List<GuiMessage.Line> minetexSmoke$lines() { return lines; }
}''',
}
OLD = {
    'net/minecraft/client/Minecraft.java': '''package net.minecraft.client;
public final class Minecraft {}''',
    'net/minecraft/client/GuiMessage.java': '''package net.minecraft.client;
public final class GuiMessage {
    private final int time;
    private final Object message;
    private final int id;
    public GuiMessage(int time, Object message, int id) {
        this.time = time; this.message = message; this.id = id;
    }
    public Object getMessage() { return message; }
    public int getAddedTime() { return time; }
    public int getId() { return id; }
}''',
    'net/minecraft/client/gui/components/ChatComponent.java': '''package net.minecraft.client.gui.components;
import java.util.*;
import dev.minetex.smoke.mixin.ChatAccessor;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
public class ChatComponent implements ChatAccessor {
    public final List<GuiMessage> messages = new ArrayList<>();
    public final List<GuiMessage> lines = new ArrayList<>();
    public int additions;
    public ChatComponent() {}
    public ChatComponent(Minecraft minecraft) {
        throw new UnsupportedOperationException("Native ID refresh requires an actual client");
    }
    public void rescaleChat() {
        throw new UnsupportedOperationException("Native ID refresh requires an actual client");
    }
    private void addMessage(Component text, int id) {
        additions++;
        messages.add(new GuiMessage(17, text, id));
    }
    public void minetexSmoke$addMessage(Component text, int id) { addMessage(text, id); }
    public List<?> minetexSmoke$messages() { return messages; }
    public List<?> minetexSmoke$lines() { return lines; }
}''',
}

PROBE = r'''package dev.minetex.smoke;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.*;
import net.minecraft.util.FormattedCharSequence;

public final class MessageProbe {
    private record Text(String label) implements FormattedCharSequence {}
    private static int checks;
    private static void check(boolean condition, String reason) {
        checks++;
        if (!condition) throw new AssertionError(reason);
    }
    public static void main(String[] args) {
        check(SmokeMessages.SOURCE.getString().equals(@LITERAL@), "honest exact native source fixture");
        check(SmokeMessages.SOURCE_TEXT.equals(@LITERAL@), "independent expected source literal");
        ChatComponent chat = new ChatComponent();
        SmokeMessages.addSource(chat);
        check(chat.additions == 1 && chat.messages.size() == 1, "add source once into native records");
        GuiMessage source = chat.messages.get(0);
        check(SmokeMessages.content(source) == SmokeMessages.SOURCE, "original native component reference");
        check(SmokeMessages.sourceMetadataIntact(source), "genuine source metadata accepted");
        List<?> current = chat.minetexSmoke$messages();
        List<?> stored = List.copyOf(current);
        check(current == chat.messages && stored.get(0) == source, "snapshot contains real native records");
        Text first = new Text("first"), empty = new Text("");
        @LINES@
        List<FormattedCharSequence> lines = SmokeMessages.lines(chat);
        check(lines.size() == 3, "all native trimmed rows, including empty and duplicate");
        check(lines.get(0) == first && lines.get(1) == empty && lines.get(2) == first,
                "native trimmed order and element identity preserved");
        check(current.equals(stored), "native record snapshot comparison unchanged by bridge reads");
        check(chat.messages.get(0) == source, "bridge reads do not replace native records");
        @METADATA@
        check(!current.equals(stored), "actual raw-list comparison notices additional native records");
        boolean wrongTypeRejected = false;
        try { SmokeMessages.content(new Object()); }
        catch (ClassCastException expected) { wrongTypeRejected = true; }
        check(wrongTypeRejected, "wrong native type has no fallback or synthetic component");
        SmokeMessages.SOURCE.append(" modified");
        check(SmokeMessages.SOURCE_TEXT.equals(@LITERAL@), "source expectation is independent after mutation");
        check(!SmokeMessages.sourceMetadataIntact(source), "mutated source text rejected despite same identity");
        System.out.println("PASS @LABEL@: " + checks + " actual bridge checks");
    }
}
'''
MODERN_CHECKS = r'''
        MessageSignature actual = source.@ACCESSOR@();
        check(actual != null && actual.bytes().length == 256 && source.tag() != null,
                "actual signature factory and native tag attached");
        check(!SmokeMessages.sourceMetadataIntact(new GuiMessage(SmokeMessages.SOURCE,
                new MessageSignature(actual.bytes().clone()), source.tag())),
                "equal signature bytes do not replace required object identity");
        check(!SmokeMessages.sourceMetadataIntact(new GuiMessage(Component.literal(@LITERAL@), actual, source.tag())),
                "equal component text does not replace required object identity");
        actual.bytes()[0] = 1;
        check(!SmokeMessages.sourceMetadataIntact(source), "signature byte mutation rejected");
        actual.bytes()[0] = 0;
        check(SmokeMessages.sourceMetadataIntact(source), "original signature bytes still accepted");
        Component arbitrary = Component.literal("other actual raw source");
        MessageSignature otherSignature = new MessageSignature(new byte[]{3, 1, 4});
        GuiMessageTag otherTag = new GuiMessageTag();
        GuiMessage other = new GuiMessage(arbitrary, otherSignature, otherTag);
        ChatComponent copy = new ChatComponent();
        SmokeMessages.copy(copy, other);
        check(copy.additions == 1 && copy.messages.size() == 1, "copy inserts exactly one native record");
        GuiMessage copied = copy.messages.get(0);
        check(copied.content() == arbitrary, "copy forwards actual original component");
        check(copied.@ACCESSOR@() == otherSignature, "copy forwards actual signature, not fixture default");
        check(copied.tag() == otherTag, "copy forwards actual tag, not fresh metadata");
        chat.messages.add(other);
'''
OLD_CHECKS = r'''
        check(source.getId() != 0, "source uses an actual nonzero native ID");
        check(!SmokeMessages.sourceMetadataIntact(new GuiMessage(17, SmokeMessages.SOURCE, 0)),
                "missing source ID rejected");
        check(!SmokeMessages.sourceMetadataIntact(new GuiMessage(17, SmokeMessages.SOURCE, source.getId() + 1)),
                "wrong nonzero source ID rejected");
        check(!SmokeMessages.sourceMetadataIntact(new GuiMessage(17, Component.literal(@LITERAL@), source.getId())),
                "equal component text does not replace required original identity");
        Component arbitrary = Component.literal("other actual raw source");
        GuiMessage other = new GuiMessage(29, arbitrary, 413);
        ChatComponent copy = new ChatComponent();
        SmokeMessages.copy(copy, other);
        check(copy.additions == 1 && copy.messages.size() == 1, "copy inserts exactly one native record");
        GuiMessage copied = copy.messages.get(0);
        check(SmokeMessages.content(copied) == arbitrary, "copy forwards actual original component");
        check(copied.getId() == 413, "copy preserves actual native ID, not fixture default");
        chat.messages.add(other);
'''

reports = []
for label, overlay, old, accessor in [
    ('default', 'pre12111-smoke', False, 'signature'),
    ('header', 'mc1192-smoke', False, 'headerSignature'),
    ('1.19', 'mc119-smoke', True, ''),
]:
    subject = repo / 'compat' / overlay / 'src/main/java/dev/minetex/smoke/SmokeMessages.java'
    native_accessor = repo / 'compat' / ('mc119-smoke' if old else 'pre12111-smoke') / 'src/main/java/dev/minetex/smoke/mixin/ChatAccessor.java'
    literal = json.dumps(('Source' if old else 'Signed source') + ' retained: \\(x^2\\)')
    lines = ('chat.lines.add(new GuiMessage(17, first, 1)); chat.lines.add(new GuiMessage(17, empty, 2)); chat.lines.add(new GuiMessage(17, first, 3));'
             if old else 'chat.lines.add(new GuiMessage.Line(first)); chat.lines.add(new GuiMessage.Line(empty)); chat.lines.add(new GuiMessage.Line(first));')
    probe = PROBE.replace('@LINES@', lines).replace('@METADATA@', OLD_CHECKS if old else MODERN_CHECKS)
    probe = probe.replace('@LITERAL@', literal).replace('@ACCESSOR@', accessor).replace('@LABEL@', label)
    with tempfile.TemporaryDirectory(prefix='minetex-messages-', dir='/tmp') as temporary:
        root = Path(temporary)
        sources = {**COMMON, **(OLD if old else MODERN),
                   'dev/minetex/smoke/SmokeMessages.java': subject.read_text(),
                   'dev/minetex/smoke/mixin/ChatAccessor.java': native_accessor.read_text(),
                   'dev/minetex/smoke/MessageProbe.java': probe}
        for name, text in sources.items():
            path = root / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(text.replace('@ACCESSOR@', accessor))
        subprocess.run([str(args.java_home / 'bin/javac'), '-J-Xmx128m', '--release', '17',
                        '-d', str(root / 'classes'), *map(str, root.rglob('*.java'))], check=True)
        result = subprocess.run([str(args.java_home / 'bin/java'), '-Xmx128m', '-cp', str(root / 'classes'),
                                 'dev.minetex.smoke.MessageProbe'], check=True, text=True, capture_output=True)
        print(result.stdout, end='')
    reports.append({'variant': label, 'subject': str(subject.relative_to(repo)),
                    'sha256': hashlib.sha256(subject.read_bytes()).hexdigest()})
print(json.dumps({'subjects': reports, 'release': 17,
                  'scope': 'actual helper methods and actual accessor declarations against native-type stubs; no Mixin weaving/game/client proof'}))
