package dev.minetex.document;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Optional;
import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TectonicJobTest {
    @TempDir Path temporary;
    private Path source;
    private Path outputBase;

    @BeforeEach void project() throws IOException {
        org.junit.jupiter.api.Assumptions.assumeTrue(Files.isExecutable(java.nio.file.Paths.get("/bin/sh")),
                "Fake executable fixtures require a POSIX shell; production does not invoke a shell.");
        Path project = Files.createDirectory(temporary.resolve("project with spaces"));
        source = project.resolve("main.tex");
        Files.write(source, "\\documentclass{article}\\begin{document}Source retained.\\end{document}".getBytes(StandardCharsets.UTF_8));
        outputBase = Files.createDirectory(temporary.resolve("private output"));
    }

    @Test void runsFixedArgumentsInSourceProjectAndReturnsOnlyFreshOutput() throws Exception {
        Path stale = source.resolveSibling("main.pdf");
        Files.write(stale, "old manual PDF".getBytes(StandardCharsets.UTF_8));
        Path engine = executable("arguments", "[ \"$#\" -eq 10 ] || exit 71\n"
                + "[ \"$1\" = '-X' ] && [ \"$2\" = 'compile' ] && [ \"$3\" = '--only-cached' ] || exit 72\n"
                + "[ \"$4\" = '--untrusted' ] && [ \"$5\" = '--keep-logs' ] && [ \"$6\" = '--outfmt' ] || exit 73\n"
                + "[ \"$7\" = 'pdf' ] && [ \"$8\" = '--outdir' ] || exit 74\n"
                + "[ \"${10}\" = " + quoted(source) + " ] && [ \"$PWD\" = " + quoted(source.getParent()) + " ] || exit 75\n"
                + "[ \"$TECTONIC_UNTRUSTED_MODE\" = '1' ] || exit 76\n"
                + "printf 'fresh PDF boundary fixture' > \"$9/main.pdf\"\n");
        Path jobDirectory;
        try (TectonicJob job = new TectonicJob(engine, source, outputBase)) {
            jobDirectory = job.outputDirectory();
            Path pdf = job.compile();
            assertEquals(jobDirectory.resolve("main.pdf"), pdf);
            assertEquals("fresh PDF boundary fixture", new String(Files.readAllBytes(pdf), StandardCharsets.UTF_8));
            assertEquals(source, job.source());
            assertThrows(IOException.class, job::compile, "a retry must use a fresh output directory");
        }
        awaitRemoved(jobDirectory);
        assertEquals("old manual PDF", new String(Files.readAllBytes(stale), StandardCharsets.UTF_8));
        assertSourceRetained();
    }

    @Test void missingCompilerAndCachedPackageErrorKeepSourceAndUsefulDiagnostic() throws Exception {
        IOException missing = assertThrows(IOException.class,
                () -> new TectonicJob(temporary.resolve("missing"), source, outputBase));
        assertTrue(missing.getMessage().contains("Select an existing local Tectonic executable"));
        TectonicJob job = new TectonicJob(executable("error", "echo 'package tikz.sty is not cached' >&2\nexit 1\n"), source, outputBase);
        Path directory = job.outputDirectory();
        try {
            IOException failed = assertThrows(IOException.class, job::compile);
            assertTrue(failed.getMessage().contains("Prepare Tectonic's package cache locally outside Minecraft"));
            assertTrue(job.diagnostic().contains("tikz.sty is not cached"));
        } finally { job.close(); }
        awaitRemoved(directory);
        assertTrue(job.diagnostic().contains("tikz.sty is not cached"), "diagnostic survives temporary-file cleanup");
        assertSourceRetained();
    }

    @Test void successfulExitWithoutNewPdfCannotReuseAProjectPdf() throws Exception {
        Files.write(source.resolveSibling("main.pdf"), "stale".getBytes(StandardCharsets.UTF_8));
        try (TectonicJob job = new TectonicJob(executable("no-output", "exit 0\n"), source, outputBase)) {
            IOException error = assertThrows(IOException.class, job::compile);
            assertTrue(error.getMessage().contains("did not produce a non-empty PDF"));
        }
        assertSourceRetained();
    }

    @Test void stopsUnresponsiveCompilerAtDeadline() throws Exception {
        TectonicJob job = new TectonicJob(executable("timeout", "exec sleep 60\n"), source, outputBase, 250);
        Path directory = job.outputDirectory();
        try {
            assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
                IOException error = assertThrows(IOException.class, job::compile);
                assertTrue(error.getMessage().contains("compilation limit"));
            });
        } finally { job.close(); }
        awaitRemoved(directory);
        assertSourceRetained();
    }

    @Test void stopsCompilerWhenDiagnosticOrOutputLimitsAreExceeded() throws Exception {
        try (TectonicJob job = new TectonicJob(executable("chatty", "head -c 70000 /dev/zero\nexec sleep 60\n"),
                source, outputBase, 5000)) {
            IOException error = assertThrows(IOException.class, job::compile);
            assertTrue(error.getMessage().contains("64 KiB diagnostic-output limit"));
            assertTrue(job.diagnostic().length() <= 64 * 1024);
        }
        // A sparse output proves size enforcement without writing 64 MiB of test data.
        try (TectonicJob job = new TectonicJob(executable("huge", "truncate -s 67108865 \"$9/main.pdf\"\nexec sleep 60\n"),
                source, outputBase, 5000)) {
            IOException error = assertThrows(IOException.class, job::compile);
            assertTrue(error.getMessage().contains("64 MiB output limit"));
        }
        assertSourceRetained();
    }

    @Test void closeStopsCompilerAndObservedChildAndCleansOutput() throws Exception {
        Path heartbeat = temporary.resolve("child heartbeat");
        Path marker = temporary.resolve("started");
        String script = "(while :; do printf x >> " + quoted(heartbeat) + "; sleep 0.05; done) &\n"
                + "printf started > " + quoted(marker) + "\nwait\n";
        TectonicJob job = new TectonicJob(executable("children", script), source, outputBase, 5000);
        ExecutorService caller = Executors.newSingleThreadExecutor();
        try {
            Future<Path> compilation = caller.submit(job::compile);
            awaitExists(marker);
            // Give the production 100 ms monitor time to observe the spawned child.
            awaitSize(heartbeat, 4);
            assertTimeoutPreemptively(Duration.ofSeconds(1), job::close);
            ExecutionException error = assertThrows(ExecutionException.class,
                    () -> compilation.get(3, TimeUnit.SECONDS));
            assertTrue(error.getCause() instanceof IOException);
            awaitRemoved(job.outputDirectory());
            long stoppedSize = Files.size(heartbeat);
            Thread.sleep(250);
            assertEquals(stoppedSize, Files.size(heartbeat), "observed child must stop writing after cancellation");
        } finally {
            job.close();
            caller.shutdownNow();
        }
        assertSourceRetained();
    }

    @Test void refusesSymlinkPdfAndCleanupPreservesItsSourceTarget() throws Exception {
        Path engine = executable("linked", "ln -s " + quoted(source) + " \"$9/main.pdf\"\n");
        Path directory;
        try (TectonicJob job = new TectonicJob(engine, source, outputBase)) {
            directory = job.outputDirectory();
            IOException error = assertThrows(IOException.class, job::compile);
            assertTrue(error.getMessage().contains("unsupported linked"));
        }
        awaitRemoved(directory);
        assertSourceRetained();
    }

    @Test void gameJvmShutdownStopsCompilerAndChildAndDeletesOwnedOutput() throws Exception {
        Path heartbeat = temporary.resolve("shutdown heartbeat");
        Path compilerPid = temporary.resolve("compiler.pid");
        Path childPid = temporary.resolve("compiler-child.pid");
        Path directoryMarker = temporary.resolve("owned-output-path");
        Path engine = executable("shutdown", "printf '%s' \"$$\" > " + quoted(compilerPid) + "\n"
                + "(while :; do printf x >> " + quoted(heartbeat) + "; sleep 0.05; done) &\n"
                + "printf '%s' \"$!\" > " + quoted(childPid) + "\n"
                + "printf '%s' \"$9\" > " + quoted(directoryMarker) + "\nwait\n");
        String javaBinary = Paths.get(System.getProperty("java.home"), "bin", "java").toString();
        String classpath = Paths.get(TectonicJobTest.class.getProtectionDomain().getCodeSource().getLocation().toURI())
                + java.io.File.pathSeparator
                + Paths.get(TectonicJob.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        Path childLog = temporary.resolve("compiler-game-exit.log");
        Process game = new ProcessBuilder(Arrays.asList(javaBinary, "-cp", classpath, ExitWithoutClose.class.getName(),
                engine.toString(), source.toString(), outputBase.toString(), heartbeat.toString()))
                .redirectErrorStream(true).redirectOutput(childLog.toFile()).start();
        try {
            assertTrue(game.waitFor(5, TimeUnit.SECONDS), "game JVM shutdown cleanup must finish within five seconds");
            assertEquals(0, game.exitValue(), new String(Files.readAllBytes(childLog), StandardCharsets.UTF_8));
            assertTrue(Files.exists(directoryMarker), "the compiler must actually start in its owned output directory");
            Path owned = Paths.get(new String(Files.readAllBytes(directoryMarker), StandardCharsets.UTF_8));
            assertFalse(Files.exists(owned), "JVM shutdown must delete the compiler's output without explicit close");
            assertFalse(recordedProcessAlive(compilerPid), "the native compiler must exit and be reaped");
            assertTrue(Files.exists(childPid), "fixture must spawn a real descendant");
            long stoppedSize = Files.size(heartbeat);
            Thread.sleep(250);
            assertEquals(stoppedSize, Files.size(heartbeat), "compiler descendant must stop after JVM shutdown");
        } finally {
            if (game.isAlive()) {
                game.destroy();
                if (!game.waitFor(2, TimeUnit.SECONDS)) { game.destroyForcibly(); }
            }
            killRecordedProcess(compilerPid);
            killRecordedProcess(childPid);
        }
        assertSourceRetained();
    }

    public static final class ExitWithoutClose {
        public static void main(String[] arguments) throws Exception {
            final TectonicJob job = new TectonicJob(Paths.get(arguments[0]), Paths.get(arguments[1]), Paths.get(arguments[2]));
            Thread compiling = new Thread(() -> {
                try { job.compile(); }
                catch (IOException expectedDuringExit) { /* The game JVM is exiting. */ }
            });
            compiling.setDaemon(true);
            compiling.start();
            Path heartbeat = Paths.get(arguments[3]);
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
            while ((!Files.exists(heartbeat) || Files.size(heartbeat) < 4) && System.nanoTime() < deadline) { Thread.sleep(10); }
            if (!Files.exists(heartbeat) || Files.size(heartbeat) < 4) {
                throw new IllegalStateException("Compiler descendant did not start.");
            }
            // Deliberately skip close: the production shutdown hook owns the exit.
            System.exit(0);
        }
    }

    private static Optional<?> recordedProcess(Path pidFile) throws Exception {
        if (!Files.exists(pidFile)) { return Optional.empty(); }
        long pid = Long.parseLong(new String(Files.readAllBytes(pidFile), StandardCharsets.UTF_8));
        return (Optional<?>) Class.forName("java.lang.ProcessHandle").getMethod("of", long.class).invoke(null, pid);
    }

    private static boolean recordedProcessAlive(Path pidFile) throws Exception {
        Optional<?> process = recordedProcess(pidFile);
        return process.isPresent() && (Boolean) Class.forName("java.lang.ProcessHandle")
                .getMethod("isAlive").invoke(process.get());
    }

    private static void killRecordedProcess(Path pidFile) throws Exception {
        Optional<?> process = recordedProcess(pidFile);
        if (process.isPresent()) {
            Class.forName("java.lang.ProcessHandle").getMethod("destroyForcibly").invoke(process.get());
        }
    }

    private Path executable(String name, String body) throws IOException {
        Path executable = temporary.resolve("fake tectonic " + name);
        Files.write(executable, ("#!/bin/sh\nset -eu\n" + body).getBytes(StandardCharsets.UTF_8));
        assertTrue(executable.toFile().setExecutable(true));
        return executable;
    }

    private void assertSourceRetained() throws IOException {
        assertEquals("\\documentclass{article}\\begin{document}Source retained.\\end{document}",
                new String(Files.readAllBytes(source), StandardCharsets.UTF_8));
    }

    private static String quoted(Path path) {
        return "'" + path.toString().replace("'", "'\\''") + "'";
    }

    private static void awaitExists(Path file) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (!Files.exists(file) && System.nanoTime() < deadline) { Thread.sleep(10); }
        assertTrue(Files.exists(file), "fixture process must reach the intended boundary");
    }

    private static void awaitSize(Path file, long minimum) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while ((!Files.exists(file) || Files.size(file) < minimum) && System.nanoTime() < deadline) { Thread.sleep(10); }
        assertTrue(Files.exists(file) && Files.size(file) >= minimum);
    }

    private static void awaitRemoved(Path directory) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(6);
        while (Files.exists(directory) && System.nanoTime() < deadline) { Thread.sleep(10); }
        assertFalse(Files.exists(directory), "owned output should be removed asynchronously after close");
    }
}
