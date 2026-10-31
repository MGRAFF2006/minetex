#!/usr/bin/env python3
"""Compile and reflectively exercise the ACTUAL StartupMixin, without game/Gradle/dependencies."""
import argparse, hashlib, json, pathlib, subprocess, tempfile
parser=argparse.ArgumentParser()
parser.add_argument('--repo',required=True,type=pathlib.Path)
parser.add_argument('--java-home',required=True,type=pathlib.Path)
args=parser.parse_args()
subject=args.repo/'compat/mc1194-smoke/src/main/java/dev/minetex/smoke/mixin/StartupMixin.java'
interface=args.repo/'compat/mc1201-smoke/src/main/java/dev/minetex/smoke/SmokeStartup.java'
stubs={
 'net/minecraft/client/Minecraft.java':'package net.minecraft.client; public class Minecraft {}',
 'org/spongepowered/asm/mixin/Mixin.java': 'package org.spongepowered.asm.mixin; import java.lang.annotation.*; @Retention(RetentionPolicy.RUNTIME) @Target(ElementType.TYPE) public @interface Mixin { Class<?>[] value(); }',
 'org/spongepowered/asm/mixin/Unique.java':'package org.spongepowered.asm.mixin; import java.lang.annotation.*; @Retention(RetentionPolicy.RUNTIME) @Target({ElementType.FIELD,ElementType.METHOD}) public @interface Unique {}',
 'org/spongepowered/asm/mixin/injection/At.java':'package org.spongepowered.asm.mixin.injection; import java.lang.annotation.*; @Retention(RetentionPolicy.RUNTIME) public @interface At { String value(); String target() default ""; }',
 'org/spongepowered/asm/mixin/injection/ModifyArg.java':'package org.spongepowered.asm.mixin.injection; import java.lang.annotation.*; @Retention(RetentionPolicy.RUNTIME) @Target(ElementType.METHOD) public @interface ModifyArg { String[] method(); At at(); int index(); int require() default -1; int allow() default -1; }',
 'dev/minetex/smoke/mixin/StartupProbe.java':r"""package dev.minetex.smoke.mixin;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Optional;
import java.util.function.Consumer;
import org.spongepowered.asm.mixin.injection.ModifyArg;

public final class StartupProbe {
    private static final class Subject extends StartupMixin {}
    private static Method wrapper;
    private static int checks;
    private static void check(boolean condition, String description) {
        checks++;
        if (!condition) throw new AssertionError(description);
    }
    @SuppressWarnings("unchecked")
    private static Consumer<Optional<Throwable>> wrap(Subject instance,
            Consumer<Optional<Throwable>> original) throws ReflectiveOperationException {
        return (Consumer<Optional<Throwable>>) wrapper.invoke(instance, original);
    }
    private static void normal(Optional<Throwable> result, boolean expectedReady) throws Exception {
        Subject instance = new Subject();
        int[] calls = {0};
        Consumer<Optional<Throwable>> observed = wrap(instance, actual -> {
            check(actual == result, "delegate gets identical Optional object");
            check(!instance.minetexSmoke$isGameLoadFinished(), "delegate runs before readiness transition");
            calls[0]++;
        });
        check(calls[0] == 0, "creating wrapper does not execute delegate");
        check(!instance.minetexSmoke$isGameLoadFinished(), "creating wrapper leaves readiness false");
        observed.accept(result);
        check(calls[0] == 1, "delegate called exactly once per notification");
        check(instance.minetexSmoke$isGameLoadFinished() == expectedReady, "only normal empty result marks readiness");
    }
    private static void throwing(Optional<Throwable> result) throws Exception {
        Subject instance = new Subject();
        RuntimeException sentinel = new RuntimeException("delegate sentinel");
        int[] calls = {0};
        Consumer<Optional<Throwable>> observed = wrap(instance, actual -> {
            check(actual == result, "throwing delegate gets same argument");
            check(!instance.minetexSmoke$isGameLoadFinished(), "readiness false inside throwing delegate");
            calls[0]++;
            throw sentinel;
        });
        try {
            observed.accept(result);
            throw new AssertionError("delegate exception must propagate");
        } catch (RuntimeException actual) {
            check(actual == sentinel, "exact delegate exception propagated unchanged");
        }
        check(calls[0] == 1, "throwing delegate called once");
        check(!instance.minetexSmoke$isGameLoadFinished(), "throwing delegate never marks readiness");
    }
    private static void isolation() throws Exception {
        Subject first = new Subject();
        Subject second = new Subject();
        int[] calls = {0,0};
        Consumer<Optional<Throwable>> one = wrap(first, result -> {
            check(!first.minetexSmoke$isGameLoadFinished(), "first flag false until delegate returns");
            check(!second.minetexSmoke$isGameLoadFinished(), "second not changed by first callback");
            calls[0]++;
        });
        Consumer<Optional<Throwable>> two = wrap(second, result -> calls[1]++);
        check(!first.minetexSmoke$isGameLoadFinished() && !second.minetexSmoke$isGameLoadFinished(), "both initially false");
        one.accept(Optional.empty());
        check(first.minetexSmoke$isGameLoadFinished(), "first completes independently");
        check(!second.minetexSmoke$isGameLoadFinished(), "second still incomplete");
        two.accept(Optional.of(new Exception("reload failed")));
        check(!second.minetexSmoke$isGameLoadFinished(), "second failure does not complete it");
        check(first.minetexSmoke$isGameLoadFinished(), "second failure does not reset first");
        check(calls[0] == 1 && calls[1] == 1, "independent delegates each called once");
        two.accept(Optional.empty());
        check(second.minetexSmoke$isGameLoadFinished(), "second can complete later");
        check(calls[0] == 1 && calls[1] == 2, "every callback delivery invokes original exactly once");
    }
    public static void main(String[] ignored) throws Exception {
        wrapper=StartupMixin.class.getDeclaredMethod("minetexSmoke$observeInitialReload",Consumer.class);
        wrapper.setAccessible(true);
        ModifyArg hook=wrapper.getAnnotation(ModifyArg.class);
        check(hook != null && Arrays.equals(hook.method(),new String[]{"<init>"}), "constructor-only selector");
        check(hook.index()==2 && hook.require()==1 && hook.allow()==1, "exact argument and cardinality constraints");
        check(hook.at().value().equals("INVOKE") && hook.at().target().equals(
          "Lnet/minecraft/client/gui/screens/LoadingOverlay;<init>(Lnet/minecraft/client/Minecraft;Lnet/minecraft/server/packs/resources/ReloadInstance;Ljava/util/function/Consumer;Z)V"),"exact initial overlay constructor signature");
        normal(Optional.empty(),true);
        normal(Optional.of(new Exception("resource failure")),false);
        throwing(Optional.empty());
        throwing(Optional.of(new Exception("resource failure")));
        isolation();
        System.out.println("PASS actual StartupMixin: "+checks+" checks; success/error/throw, identical argument/exception, delegate-first/exactly-once, lazy wrapping, two-instance isolation, constructor selector constraints.");
    }
}
"""
}
with tempfile.TemporaryDirectory(prefix='minetex-1194-startup-probe-') as directory:
    root=pathlib.Path(directory); sources=[]
    for name,text in stubs.items():
        path=root/'src'/name; path.parent.mkdir(parents=True,exist_ok=True); path.write_text(text); sources.append(str(path))
    classes=root/'classes'; classes.mkdir()
    compile_command=[str(args.java_home/'bin/javac'),'--release','17','-proc:none','-d',str(classes),str(subject),str(interface),*sources]
    subprocess.run(compile_command,check=True)
    subprocess.run([str(args.java_home/'bin/java'),'-cp',str(classes),'dev.minetex.smoke.mixin.StartupProbe'],check=True)
    print(json.dumps({'subject':str(subject),'sha256':hashlib.sha256(subject.read_bytes()).hexdigest(),'release':17,'scope':'actual wrapper method + actual readiness interface; stub annotations/Minecraft; no weaving/game/client proof'}))
