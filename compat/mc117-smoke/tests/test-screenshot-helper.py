#!/usr/bin/env python3
"""Exercise the actual helper against recording external API boundaries only."""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess
import tempfile

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--repo', required=True, type=Path)
parser.add_argument('--java-home', required=True, type=Path)
parser.add_argument('--out', required=True, type=Path)
args = parser.parse_args()
subject = args.repo / 'compat/mc117-smoke/src/main/java/dev/minetex/smoke/SmokePlatform.java'
reference = subprocess.check_output([
    'git', 'show', '0f16ef9a52641c35f4205bdaecdde8fc645081c7:'
    'compat/mc1214-smoke/src/main/java/dev/minetex/smoke/SmokePlatform.java'], cwd=args.repo)
args.out.parent.mkdir(parents=True, exist_ok=True)
stubs = {
    'com/mojang/blaze3d/pipeline/RenderTarget.java': '''package com.mojang.blaze3d.pipeline;
public final class RenderTarget {
    public int width, height, viewWidth, viewHeight;
    public RenderTarget(int w, int h, int vw, int vh) {
        width = w; height = h; viewWidth = vw; viewHeight = vh;
    }
}''',
    'com/mojang/blaze3d/platform/NativeImage.java': '''package com.mojang.blaze3d.platform;
public final class NativeImage implements AutoCloseable {
    public int closeCalls;
    public void close() { closeCalls++; }
}''',
    'net/minecraft/network/chat/Component.java': '''package net.minecraft.network.chat;
public interface Component {}''',
    'net/minecraft/network/chat/ClickEvent.java': '''package net.minecraft.network.chat;
public record ClickEvent(Action action, String value) {
    public enum Action { SUGGEST_COMMAND }
}''',
    'net/minecraft/network/chat/HoverEvent.java': '''package net.minecraft.network.chat;
public record HoverEvent(Action action, Component value) {
    public enum Action { SHOW_TEXT }
}''',
    'net/minecraft/client/Screenshot.java': '''package net.minecraft.client;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
public final class Screenshot {
    public static int calls, width, height;
    public static RenderTarget target;
    public static NativeImage image;
    public static RuntimeException failure;
    public static Error error;
    public static void reset() {
        calls = 0; width = -1; height = -1; target = null;
        image = new NativeImage(); failure = null; error = null;
    }
    public static NativeImage takeScreenshot(int w, int h, RenderTarget t) {
        calls++; width = w; height = h; target = t;
        if (failure != null) throw failure;
        if (error != null) throw error;
        return image;
    }
}''',
    'dev/minetex/smoke/Fixture.java': '''package dev.minetex.smoke;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.*;
import java.util.ArrayList;
import java.util.List;
public final class Fixture {
    private static final List<String> passed = new ArrayList<>();
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
    private static void physical(int w, int h, int guiW, int guiH, boolean close) {
        Screenshot.reset();
        RenderTarget t = new RenderTarget(w, h, guiW, guiH);
        int[] received = {0};
        SmokePlatform.takeScreenshot(t, image -> {
            received[0]++;
            check(image == Screenshot.image, "consumer receives actual returned image");
            check(image.closeCalls == 0, "helper must not close consumer-owned image");
            if (close) image.close();
        });
        check(Screenshot.calls == 1 && received[0] == 1, "capture and consumer exactly once");
        check(Screenshot.target == t && Screenshot.width == w && Screenshot.height == h,
              "physical target dimensions and target identity, not GUI/view extent");
        check(Screenshot.image.closeCalls == (close ? 1 : 0), "only consumer owns closure");
        passed.add("physical " + w + "x" + h + "; consumer closes=" + close);
    }
    private static void captureFailure(boolean fatal) {
        Screenshot.reset();
        RuntimeException failure = new IllegalStateException("capture failed");
        Error error = new AssertionError("capture error");
        if (fatal) Screenshot.error = error; else Screenshot.failure = failure;
        int[] received = {0}; boolean propagated = false;
        try { SmokePlatform.takeScreenshot(new RenderTarget(1919, 1079, 640, 360), i -> received[0]++); }
        catch (Throwable actual) { check(actual == (fatal ? error : failure), "original capture exception"); propagated = true; }
        check(propagated && Screenshot.calls == 1 && received[0] == 0, "failed capture cannot invoke consumer");
        passed.add("capture " + (fatal ? "Error" : "RuntimeException") + " identity");
    }
    private static void consumerFailure(boolean fatal) {
        Screenshot.reset();
        RuntimeException failure = new IllegalStateException("consumer failed");
        Error error = new AssertionError("consumer error");
        int[] received = {0}; boolean propagated = false;
        try { SmokePlatform.takeScreenshot(new RenderTarget(2560, 1600, 1280, 800), image -> {
            received[0]++;
            check(image == Screenshot.image && image.closeCalls == 0, "same consumer-owned image");
            if (fatal) throw error; else throw failure;
        }); }
        catch (Throwable actual) { check(actual == (fatal ? error : failure), "original consumer exception"); propagated = true; }
        check(propagated && Screenshot.calls == 1 && received[0] == 1, "throwing consumer called once");
        check(Screenshot.image.closeCalls == 0, "preserve original ownership even on consumer failure");
        passed.add("consumer " + (fatal ? "Error" : "RuntimeException") + " identity");
    }
    public static void main(String[] args) {
        physical(1919, 1079, 640, 360, true);
        physical(2560, 1600, 1280, 800, false);
        captureFailure(false); captureFailure(true);
        consumerFailure(false); consumerFailure(true);
        Component text = new Component() {};
        ClickEvent click = SmokePlatform.suggestCommand("/unchanged");
        HoverEvent hover = SmokePlatform.showText(text);
        check(click.action() == ClickEvent.Action.SUGGEST_COMMAND && click.value().equals("/unchanged"), "click unchanged");
        check(hover.action() == HoverEvent.Action.SHOW_TEXT && hover.value() == text, "hover unchanged");
        passed.add("original event constructors and values");
        for (String name : passed) System.out.println("PASS " + name);
    }
}''',
}
with tempfile.TemporaryDirectory(prefix='minetex117-helper-', dir=args.out.parent) as directory:
    work = Path(directory)
    files = []
    for name, content in stubs.items():
        path = work / 'src' / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content + '\n')
        files.append(path)
    baseline = work / 'baseline/dev/minetex/smoke/SmokePlatform.java'
    baseline.parent.mkdir(parents=True)
    baseline.write_bytes(reference)
    compiler = str(args.java_home / 'bin/javac')
    common = [compiler, '--release', '16', '-proc:none']
    before = subprocess.run(common + ['-d', str(work / 'before'), str(baseline), *map(str, files)],
                            capture_output=True, text=True)
    assert before.returncode != 0 and 'takeScreenshot' in before.stderr and 'argument lists differ in length' in before.stderr, before.stderr
    command = common + ['-d', str(work / 'classes'), str(subject), *map(str, files)]
    after = subprocess.run(command, capture_output=True, text=True)
    assert after.returncode == 0, after.stderr
    classfile = work / 'classes/dev/minetex/smoke/SmokePlatform.class'
    assert int.from_bytes(classfile.read_bytes()[6:8], 'big') == 60
    run = subprocess.run([str(args.java_home / 'bin/java'), '-cp', str(work / 'classes'),
                          'dev.minetex.smoke.Fixture'], capture_output=True, text=True)
    assert run.returncode == 0, run.stderr
    cases = run.stdout.splitlines()
    assert len(cases) == 7 and all(line.startswith('PASS ') for line in cases), run.stdout
    report = dict(status='PASS_ACTUAL_HELPER_STUB_BOUNDARY_ONLY',
                  scope='Actual whole helper; external recording API stubs, no native class or game execution',
                  subject=str(subject.relative_to(args.repo)),
                  subject_sha256=hashlib.sha256(subject.read_bytes()).hexdigest(),
                  reference_revision='0f16ef9a52641c35f4205bdaecdde8fc645081c7',
                  baseline_compile_exit=before.returncode, baseline_compile_stderr=before.stderr,
                  new_compile_exit=after.returncode, new_class_major=60,
                  runtime_version=subprocess.run([str(args.java_home / 'bin/java'), '-version'],
                                                 capture_output=True, text=True).stderr,
                  compile_command=command, cases=cases, actual_stdout=run.stdout,
                  limits=['JDK17 --release16 API/classfile proof, not actual Java16 execution',
                          'External stubs do not prove native screenshot/GL/window behavior, weaving or client rendering',
                          'Native dimension evidence is separate read-only actual-bytecode inspection'])
args.out.write_text(json.dumps(report, indent=2) + '\n')
print(json.dumps(dict(status=report['status'], cases=len(report['cases']),
                      report=str(args.out), sha256=hashlib.sha256(args.out.read_bytes()).hexdigest())))
