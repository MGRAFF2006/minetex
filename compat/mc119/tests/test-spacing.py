#!/usr/bin/env python3
"""Exercise actual 1.19 spacing handlers using measured native pagination budgets."""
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
subject = repo / 'compat/mc119/src/main/java/dev/minetex/client/mixin/ChatComponentMixin.java'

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
    'net/minecraft/client/OptionInstance.java': '''package net.minecraft.client;
import java.util.function.Consumer;
public final class OptionInstance<T> {
    @FunctionalInterface public interface CaptionBasedToString<T> {
        Object toString(Object caption, T value);
    }
    public enum UnitDouble { INSTANCE }
    private T value;
    public int writes;
    public OptionInstance(String key, Object tooltip, CaptionBasedToString<T> caption,
            Object values, T initial, Consumer<T> listener) { value = initial; }
    public static Object noTooltip() { return new Object(); }
    public T get() { return value; }
    public void set(T next) { writes++; value = next; }
}''',
    'net/minecraft/client/Options.java': '''package net.minecraft.client;
public final class Options {
    private final OptionInstance<Double> spacing;
    public Options(double value) {
        spacing = new OptionInstance<>("chatSpacing", OptionInstance.noTooltip(),
                (caption, current) -> caption, OptionInstance.UnitDouble.INSTANCE, value, next -> {});
    }
    public OptionInstance<Double> chatLineSpacing() { return spacing; }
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
    'org/spongepowered/asm/mixin/Unique.java': '''package org.spongepowered.asm.mixin;
public @interface Unique {}''',
    'org/spongepowered/asm/mixin/injection/At.java': '''package org.spongepowered.asm.mixin.injection;
import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME)
public @interface At { String value(); String target() default ""; }''',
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
    private static final class Subject extends ChatComponentMixin {
        private final int height;
        Subject(int height) { this.height = height; }
        public int getHeight() { return height; }
    }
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

    private static OptionInstance<?> selected(Subject subject, Options options) throws Exception {
        return (OptionInstance<?>) spacing.invoke(subject, options);
    }

    private static void budget(double saved, int nativePages, int nativeHeight, int mathPages) throws Exception {
        Options options = new Options(saved);
        OptionInstance<Double> original = options.chatLineSpacing();
        Subject subject = new Subject(nativeHeight);
        Field minecraft = ChatComponentMixin.class.getDeclaredField("minecraft");
        minecraft.setAccessible(true);
        minecraft.set(subject, new Minecraft(options));
        FormulaGlyphs.formulas = false;
        check(selected(subject, options) == original, "plain saved=" + saved + " keeps option object");
        check(pageBudget(subject, nativePages) == nativePages, "plain saved=" + saved + " keeps native page budget");

        FormulaGlyphs.formulas = true;
        OptionInstance<?> math = selected(subject, options);
        check(Double.compare((Double) math.get(), 1.0) == 0,
                "math saved=" + saved + " reads spacing=1 without saved-option writes");
        check((saved < 1.0 && math != original) || (saved == 1.0 && math == original),
                "math saved=" + saved + " uses alternate option only when needed");
        int actual = pageBudget(subject, nativePages);
        check(actual == mathPages, "math saved=" + saved + " nativePages=" + nativePages
                + " nativeHeight=" + nativeHeight + " expectedPages=" + mathPages + " actualPages=" + actual);
        check(options.chatLineSpacing() == original && Double.compare(original.get(), saved) == 0
                        && original.writes == 0,
                "math saved=" + saved + " preserves saved option identity/value and performs no writes");

        int previousClears = FormulaGlyphs.clearCalls;
        clear.invoke(subject, false, new CallbackInfo());
        check(!FormulaGlyphs.hasFormulas() && FormulaGlyphs.clearCalls == previousClears + 1,
                "actual clear callback releases formula registry");
        check(selected(subject, options) == original, "after clear saved=" + saved + " restores option object");
        check(pageBudget(subject, nativePages) == nativePages,
                "after clear saved=" + saved + " restores exact original native page budget");
        check(options.chatLineSpacing() == original && Double.compare(original.get(), saved) == 0
                        && original.writes == 0,
                "after clear saved=" + saved + " preserves saved option identity/value and performs no writes");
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
        check(redirect != null && redirect.at().value().equals("INVOKE") && redirect.at().target().equals(
                "Lnet/minecraft/client/Options;chatLineSpacing()Lnet/minecraft/client/OptionInstance;"),
                "redirect only the native spacing-option read");
        Inject pagination = page.getAnnotation(Inject.class);
        check(pagination != null && Arrays.equals(pagination.method(), new String[]{"getLinesPerPage"})
                        && pagination.at().value().equals("RETURN") && pagination.cancellable(),
                "page correction starts from native return budget");

        // Expected budgets come from independently audited native paths, not the handler formula.
        budget(0.0, 20, 180, 10);
        budget(0.5, 14, 126, 10);
        budget(1.0, 11, 100, 11);
        for (String failure : failures) System.err.println("FAIL " + failure);
        if (!failures.isEmpty()) throw new AssertionError(failures.size() + " of " + checks + " checks failed");
        System.out.println("PASS actual 1.19 spacing handlers: " + checks
                + " checks; native budgets, explicit selectors, unchanged options, plain/clear restoration");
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
