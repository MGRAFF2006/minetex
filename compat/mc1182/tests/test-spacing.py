#!/usr/bin/env python3
"""Exercise actual 1.18.2 spacing handlers using measured native pagination budgets."""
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
subject = repo / 'compat/mc1182/src/main/java/dev/minetex/client/mixin/ChatComponentMixin.java'

stubs = {
    'net/minecraft/network/chat/Component.java': '''package net.minecraft.network.chat;
public final class Component {}''',
    'dev/minetex/client/FormulaGlyphs.java': '''package dev.minetex.client;
public final class FormulaGlyphs {
    public static boolean formulas;
    public static int clearCalls;
    public static boolean hasFormulas() { return formulas; }
    public static void clear() { formulas = false; clearCalls++; }
}''',
    'net/minecraft/client/Options.java': '''package net.minecraft.client;
public final class Options {
    public double chatLineSpacing;
    public final Object unrelated = new Object();
    public Options(double value) { chatLineSpacing = value; }
}''',
    'net/minecraft/client/Minecraft.java': '''package net.minecraft.client;
public final class Minecraft {
    public final Options options;
    public Minecraft(Options options) { this.options = options; }
}''',
    'net/minecraft/client/gui/components/ChatComponent.java': '''package net.minecraft.client.gui.components;
public final class ChatComponent {}''',
    'org/spongepowered/asm/mixin/Mixin.java': '''package org.spongepowered.asm.mixin;
import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME) @Target(ElementType.TYPE)
public @interface Mixin { Class<?>[] value(); }''',
    'org/spongepowered/asm/mixin/Final.java': '''package org.spongepowered.asm.mixin;
public @interface Final {}''',
    'org/spongepowered/asm/mixin/Shadow.java': '''package org.spongepowered.asm.mixin;
public @interface Shadow {}''',
    'org/objectweb/asm/Opcodes.java': '''package org.objectweb.asm;
public interface Opcodes { int GETFIELD = 180; }''',
    'org/spongepowered/asm/mixin/injection/At.java': '''package org.spongepowered.asm.mixin.injection;
import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME)
public @interface At { String value(); String target() default ""; int opcode() default -1; }''',
    'org/spongepowered/asm/mixin/injection/Redirect.java': '''package org.spongepowered.asm.mixin.injection;
import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME) @Target(ElementType.METHOD)
public @interface Redirect { String[] method(); At at(); int require() default -1; int allow() default -1; }''',
    'org/spongepowered/asm/mixin/injection/Inject.java': '''package org.spongepowered.asm.mixin.injection;
import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME) @Target(ElementType.METHOD)
public @interface Inject { String[] method(); At at(); boolean cancellable() default false; }''',
    'org/spongepowered/asm/mixin/injection/callback/CallbackInfo.java': '''package org.spongepowered.asm.mixin.injection.callback;
public class CallbackInfo {}''',
    'org/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable.java': '''package org.spongepowered.asm.mixin.injection.callback;
public final class CallbackInfoReturnable<T> extends CallbackInfo {
    private T value;
    public CallbackInfoReturnable(T value) { this.value = value; }
    public T getReturnValue() { return value; }
    public int getReturnValueI() { return (Integer) value; }
    public void setReturnValue(T value) { this.value = value; }
}''',
    'dev/minetex/client/mixin/SpacingProbe.java': r'''package dev.minetex.client.mixin;
import dev.minetex.client.FormulaGlyphs;
import java.lang.reflect.*;
import java.util.*;
import net.minecraft.client.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

public final class SpacingProbe {
    // Do not invoke the private Shadow stub: actual ID behavior is a game-runtime gate.
    private static final class Subject extends ChatComponentMixin {}
    private static Method spacing, page, clear;
    private static int checks;
    private static final List<String> failures = new ArrayList<>();

    private static void check(boolean condition, String description) {
        checks++;
        if (!condition) failures.add(description);
    }

    private static int pageBudget(Subject subject, int nativePages) throws Exception {
        CallbackInfoReturnable<Integer> callback = new CallbackInfoReturnable<>(nativePages);
        page.invoke(subject, callback);
        return callback.getReturnValue();
    }

    private static double selected(Subject subject, Options options) throws Exception {
        return (Double) spacing.invoke(subject, options);
    }

    private static void budget(double saved, int nativePages, int mathPages) throws Exception {
        Options options = new Options(saved);
        Object unrelated = options.unrelated;
        Subject subject = new Subject();
        Minecraft game = new Minecraft(options);
        Field minecraft = ChatComponentMixin.class.getDeclaredField("minecraft");
        minecraft.setAccessible(true);
        minecraft.set(subject, game);
        FormulaGlyphs.formulas = false;
        check(Double.compare(selected(subject, options), saved) == 0,
                "plain saved=" + saved + " returns exact native spacing field");
        check(pageBudget(subject, nativePages) == nativePages,
                "plain saved=" + saved + " keeps exact native page callback");
        check(pageBudget(subject, 0) == 0, "plain empty native page budget remains unchanged");

        FormulaGlyphs.formulas = true;
        check(Double.compare(selected(subject, options), 1.0) == 0,
                "math saved=" + saved + " reads effective spacing1 without saved-field writes");
        int actual = pageBudget(subject, nativePages);
        check(actual == mathPages, "math saved=" + saved + " nativePages=" + nativePages
                + " expectedPages=" + mathPages + " actualPages=" + actual);
        check(game.options == options && options.unrelated == unrelated
                        && Double.compare(options.chatLineSpacing, saved) == 0,
                "math saved=" + saved + " preserves actual Options identity and saved field value");

        int previousClears = FormulaGlyphs.clearCalls;
        clear.invoke(subject, false, new CallbackInfo());
        check(!FormulaGlyphs.hasFormulas() && FormulaGlyphs.clearCalls == previousClears + 1,
                "actual clear callback releases formula registry exactly once");
        check(Double.compare(selected(subject, options), saved) == 0,
                "after clear saved=" + saved + " restores exact original spacing");
        check(pageBudget(subject, nativePages) == nativePages,
                "after clear saved=" + saved + " restores exact original native page callback");
        check(game.options == options && options.unrelated == unrelated
                        && Double.compare(options.chatLineSpacing, saved) == 0,
                "after clear saved=" + saved + " preserves actual Options identity and saved field value");
    }

    public static void main(String[] args) throws Exception {
        spacing = ChatComponentMixin.class.getDeclaredMethod("minetex$equationSpacing", Options.class);
        page = ChatComponentMixin.class.getDeclaredMethod("minetex$equationPageHeight", CallbackInfoReturnable.class);
        clear = ChatComponentMixin.class.getDeclaredMethod("minetex$clearFormulaTextures", boolean.class, CallbackInfo.class);
        spacing.setAccessible(true); page.setAccessible(true); clear.setAccessible(true);
        Redirect redirect = spacing.getAnnotation(Redirect.class);
        check(redirect != null && Arrays.equals(redirect.method(), new String[]{
                "render(Lcom/mojang/blaze3d/vertex/PoseStack;I)V",
                "getClickedComponentStyleAt(DD)Lnet/minecraft/network/chat/Style;"}),
                "only explicit draw and style-hit-test methods; no wildcard or native-height redirect");
        check(redirect != null && redirect.at().value().equals("FIELD")
                        && redirect.at().opcode() == 180 && redirect.at().target().equals(
                "Lnet/minecraft/client/Options;chatLineSpacing:D"),
                "redirect only GETFIELD of the actual native spacing double");
        check(redirect != null && redirect.require() == 4 && redirect.allow() == 4,
                "exact audited four reads: three render and one style, with no extra site");
        Inject pagination = page.getAnnotation(Inject.class);
        check(pagination != null && Arrays.equals(pagination.method(), new String[]{"getLinesPerPage"})
                        && pagination.at().value().equals("RETURN") && pagination.cancellable(),
                "page correction starts from native return budget");

        // Expected budgets come from independently audited native paths, not the handler formula.
        budget(0.0, 20, 10);
        budget(0.5, 14, 10);
        budget(1.0, 11, 11);
        for (String failure : failures) System.err.println("FAIL " + failure);
        if (!failures.isEmpty()) throw new AssertionError(failures.size() + " of " + checks + " checks failed");
        System.out.println("PASS actual 1.18.2 spacing handlers: " + checks
                + " checks; native budgets, explicit selectors, unchanged native Options field, plain/clear restoration");
    }
}''',
}

print(json.dumps({'subject': str(subject.relative_to(repo)),
                  'sha256': hashlib.sha256(subject.read_bytes()).hexdigest(), 'release': 17,
                  'scope': 'actual private spacing/page/clear handlers against tiny stubs; no weaving/game/client proof'}), flush=True)
with tempfile.TemporaryDirectory(prefix='minetex-spacing-', dir='/tmp') as temporary:
    root = Path(temporary)
    paths = []
    for name, text in stubs.items():
        path = root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text)
        paths.append(str(path))
    subprocess.run([str(args.java_home / 'bin/javac'), '-J-Xmx128m', '--release', '17', '-proc:none',
                    '-d', str(root / 'classes'), str(subject), *paths], check=True)
    subprocess.run([str(args.java_home / 'bin/java'), '-Xmx128m', '-cp', str(root / 'classes'),
                    'dev.minetex.client.mixin.SpacingProbe'], check=True)
    bytecode = subprocess.check_output([str(args.java_home / 'bin/javap'), '-c', '-p',
                                       '-classpath', str(root / 'classes'),
                                       'dev.minetex.client.mixin.ChatComponentMixin'], text=True)
    import re
    assert not re.search(r'putfield[^\n]*Options\.chatLineSpacing:D', bytecode), \
        'Production handlers must never write the saved native spacing field'
    print('PASS actual compiled handler bytecode: no Options.chatLineSpacing PUTFIELD; Shadow stub not invoked')

