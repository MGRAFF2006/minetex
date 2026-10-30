package dev.minetex.document;

import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitOption;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

/** One explicit, local, offline Tectonic compilation. Source files are never edited. */
public final class TectonicJob implements AutoCloseable {
    private static final long TIMEOUT_MILLIS = 120_000;
    private static final int LOG_LIMIT = 64 * 1024;
    private static final long OUTPUT_LIMIT = 64L * 1024 * 1024;
    private static final String CACHE_HELP = "Fix the source error shown in the log. For missing packages: "
            + "Prepare Tectonic's package cache locally outside Minecraft, then retry. "
            + "MineTeX uses --only-cached and downloads nothing.";
    private final Path executable;
    private final Path source;
    private final Path directory;
    private final long timeoutMillis;
    private final AtomicBoolean started = new AtomicBoolean();
    private final AtomicBoolean closed = new AtomicBoolean();
    private final AtomicBoolean cleanupStarted = new AtomicBoolean();
    private final AtomicReference<String> aborted = new AtomicReference<String>();
    private final StringBuilder log = new StringBuilder();
    private final ProcessTree processTree;
    private final Thread shutdownHook;
    private volatile Process process;
    private volatile Thread logReader;
    private volatile String failure = "";

    public TectonicJob(Path executable, Path source, Path privateOutputBase) throws IOException {
        this(executable, source, privateOutputBase, TIMEOUT_MILLIS);
    }

    TectonicJob(Path executable, Path source, Path privateOutputBase, long timeoutMillis) throws IOException {
        this.executable = executable.toAbsolutePath().normalize();
        this.source = source.toAbsolutePath().normalize();
        this.timeoutMillis = timeoutMillis;
        if (!Files.isRegularFile(this.executable) || !Files.isExecutable(this.executable)) {
            throw new IOException("Tectonic is missing or not executable. Select an existing local Tectonic executable; "
                    + "MineTeX does not install it.");
        }
        Path filename = this.source.getFileName();
        String name = filename == null ? "" : filename.toString();
        if (!Files.isRegularFile(this.source) || name.length() <= 4
                || !name.toLowerCase(Locale.ROOT).endsWith(".tex")) {
            throw new IOException("Select an existing local .tex source file.");
        }
        if (!Files.isDirectory(privateOutputBase, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("The compiler's private output folder does not exist.");
        }
        processTree = new ProcessTree();
        directory = Files.createTempDirectory(privateOutputBase.toAbsolutePath(), "minetex-compile-");
        shutdownHook = new Thread(new Runnable() {
            @Override public void run() {
                // Keep ownership after successful compilation while its reader is
                // open. Daemon cleanup threads alone do not survive JVM shutdown.
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
                closed.set(true);
                synchronized (TectonicJob.this) { stopProcess(); }
                if (awaitProcessExit(2)) { cleanupOutputUntil(deadline); }
            }
        }, "minetex-tectonic-shutdown");
        try { Runtime.getRuntime().addShutdownHook(shutdownHook); }
        catch (RuntimeException exception) {
            cleanupOutputUntil(System.nanoTime() + TimeUnit.SECONDS.toNanos(5));
            throw new IOException("Cannot register Tectonic shutdown cleanup.", exception);
        }
    }

    public Path source() { return source; }
    public Path outputDirectory() { return directory; }

    /** Returns bounded diagnostic text even after close has removed temporary files. */
    public String diagnostic() {
        synchronized (log) {
            String message = failure.isEmpty() ? log.toString() : failure + "\n" + log;
            return message.substring(0, Math.min(message.length(), LOG_LIMIT));
        }
    }

    /** Blocking background operation. A job cannot be reused, including after an error. */
    public Path compile() throws IOException {
        if (!started.compareAndSet(false, true)) {
            throw new IOException("This compilation has already been attempted. Start a fresh job to retry.");
        }
        if (closed.get()) { throw fail("Compilation cancelled.", null); }
        List<String> command = Arrays.asList(executable.toString(), "-X", "compile", "--only-cached",
                "--untrusted", "--keep-logs", "--outfmt", "pdf", "--outdir", directory.toString(), source.toString());
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.directory(source.getParent().toFile());
        builder.redirectErrorStream(true);
        builder.environment().put("TECTONIC_UNTRUSTED_MODE", "1");
        try {
            // Synchronize only process creation/assignment, so close cannot miss a
            // newly started compiler. No waits or IO draining hold this monitor.
            synchronized (this) {
                if (closed.get()) { throw fail("Compilation cancelled.", null); }
                process = builder.start();
                processTree.observe(process);
            }
            startLogReader(process);
            long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMillis);
            boolean exited = false;
            while (!exited) {
                if (closed.get()) { throw fail("Compilation cancelled.", null); }
                String reason = aborted.get();
                if (reason != null) { throw fail(reason, null); }
                if (System.nanoTime() > deadline) {
                    throw fail("Tectonic exceeded the 120-second compilation limit; it was stopped.", null);
                }
                processTree.observe(process);
                checkOutputBounds();
                exited = process.waitFor(100, TimeUnit.MILLISECONDS);
            }
            // A child may still hold the output pipe open after the main process
            // exits. Kill descendants, then wait only briefly for the drain thread.
            processTree.killDescendants();
            Thread reader = logReader;
            if (reader != null) { reader.join(1000); }
            if (reader != null && reader.isAlive()) {
                throw fail("Tectonic's output stream did not close; compilation was stopped.", null);
            }
            if (aborted.get() != null) { throw fail(aborted.get(), null); }
            checkOutputBounds();
            if (process.exitValue() != 0) {
                throw fail("Tectonic compilation failed (exit " + process.exitValue() + "). " + CACHE_HELP, null);
            }
            String filename = source.getFileName().toString();
            Path pdf = directory.resolve(filename.substring(0, filename.length() - 4) + ".pdf");
            if (!Files.isRegularFile(pdf, LinkOption.NOFOLLOW_LINKS)
                    || Files.size(pdf) < 1 || Files.size(pdf) > OUTPUT_LIMIT) {
                throw fail("Tectonic did not produce a non-empty PDF within the reader's 64 MiB limit. " + CACHE_HELP, null);
            }
            return pdf;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            InterruptedIOException error = new InterruptedIOException("Compilation cancelled.");
            error.initCause(exception);
            failure = error.getMessage();
            throw error;
        } catch (IOException exception) {
            if (failure.isEmpty()) { failure = "Cannot run Tectonic: " + exception.getMessage(); }
            throw exception;
        } finally {
            stopProcess();
            if (closed.get()) { startCleanup(); }
        }
    }

    private IOException fail(String message, Throwable cause) {
        failure = message;
        return new IOException(message, cause);
    }

    private void startLogReader(final Process compiler) {
        Thread reader = new Thread(new Runnable() {
            @Override public void run() {
                byte[] buffer = new byte[4096];
                int bytes = 0;
                try (InputStream stream = compiler.getInputStream()) {
                    int count;
                    while ((count = stream.read(buffer)) != -1) {
                        int remaining = LOG_LIMIT - bytes;
                        synchronized (log) {
                            if (remaining > 0) {
                                log.append(new String(buffer, 0, Math.min(remaining, count), StandardCharsets.UTF_8));
                            }
                        }
                        bytes += count;
                        if (bytes > LOG_LIMIT) {
                            aborted.compareAndSet(null, "Tectonic exceeded the 64 KiB diagnostic-output limit; it was stopped.");
                            stopProcess();
                            return;
                        }
                    }
                } catch (IOException exception) {
                    if (!closed.get() && compiler.isAlive()) {
                        aborted.compareAndSet(null, "Cannot read Tectonic's diagnostic output: " + exception.getMessage());
                        stopProcess();
                    }
                }
            }
        }, "minetex-tectonic-output");
        reader.setDaemon(true);
        logReader = reader;
        reader.start();
    }

    private void checkOutputBounds() throws IOException {
        Files.walkFileTree(directory, EnumSet.noneOf(FileVisitOption.class), 32, new SimpleFileVisitor<Path>() {
            private long bytes;
            private int entries;
            private void count() throws IOException {
                if (++entries > 4096) { throw fail("Tectonic produced too many temporary files; it was stopped.", null); }
            }
            @Override public FileVisitResult preVisitDirectory(Path file, BasicFileAttributes attributes) throws IOException {
                count();
                return FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                count();
                if (attributes.isSymbolicLink() || attributes.isDirectory()) {
                    throw fail("Tectonic produced unsupported linked or deeply nested output; it was stopped.", null);
                }
                bytes += attributes.size();
                if (bytes > OUTPUT_LIMIT) { throw fail("Tectonic exceeded the 64 MiB output limit; it was stopped.", null); }
                return FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult visitFileFailed(Path file, IOException exception) throws IOException {
                // Engines can replace/delete intermediate files during monitoring.
                if (exception instanceof NoSuchFileException) { return FileVisitResult.CONTINUE; }
                throw exception;
            }
            @Override public FileVisitResult postVisitDirectory(Path file, IOException exception) throws IOException {
                if (exception != null && !(exception instanceof NoSuchFileException)) { throw exception; }
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private void stopProcess() {
        Process active = process;
        if (active == null) { return; }
        processTree.stop(active);
    }

    @Override public void close() {
        if (closed.compareAndSet(false, true)) {
            synchronized (this) { stopProcess(); }
            startCleanup();
        }
    }

    private void startCleanup() {
        if (!cleanupStarted.compareAndSet(false, true)) { return; }
        Thread cleanup = new Thread(new Runnable() {
            @Override public void run() {
                // A PDF reader can briefly retain an output file after its own
                // asynchronous kill. Retry locked files without blocking the UI.
                if (awaitProcessExit(5) && cleanupOutputUntil(System.nanoTime() + TimeUnit.SECONDS.toNanos(5))) {
                    try { Runtime.getRuntime().removeShutdownHook(shutdownHook); }
                    catch (IllegalStateException exception) {
                        // Shutdown's hook may be deleting the same owned directory.
                    }
                }
            }
        }, "minetex-tectonic-cleanup");
        cleanup.setDaemon(true);
        cleanup.start();
    }

    private boolean awaitProcessExit(int seconds) {
        Process active = process;
        if (active == null) { return true; }
        try {
            if (active.waitFor(seconds, TimeUnit.SECONDS)) { return true; }
            java.util.logging.Logger.getLogger(TectonicJob.class.getName()).warning(
                    "Tectonic did not exit; temporary output retained at " + directory);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
        return false;
    }

    private boolean cleanupOutputUntil(long deadline) {
        do {
            try { deleteOutput(deadline); return true; }
            catch (NoSuchFileException exception) {
                // Normal cleanup and the JVM shutdown hook can race safely.
                if (!Files.exists(directory, LinkOption.NOFOLLOW_LINKS)) { return true; }
            } catch (IOException exception) {
                if (System.nanoTime() >= deadline) {
                    java.util.logging.Logger.getLogger(TectonicJob.class.getName()).warning(
                            "Could not remove Tectonic temporary output " + directory + ": " + exception.getMessage());
                    return false;
                }
            }
            if (System.nanoTime() >= deadline) { return !Files.exists(directory, LinkOption.NOFOLLOW_LINKS); }
            try { Thread.sleep(100); }
            catch (InterruptedException exception) { Thread.currentThread().interrupt(); return false; }
        } while (true);
    }

    private void deleteOutput(final long deadline) throws IOException {
        if (!Files.exists(directory, LinkOption.NOFOLLOW_LINKS)) { return; }
        Files.walkFileTree(directory, EnumSet.noneOf(FileVisitOption.class), 32, new SimpleFileVisitor<Path>() {
            private int entries;
            private void count() throws IOException {
                if (++entries > 4096 || System.nanoTime() > deadline) {
                    throw new IOException("Temporary-output cleanup exceeded its limit.");
                }
            }
            @Override public FileVisitResult preVisitDirectory(Path file, BasicFileAttributes attributes) throws IOException {
                count();
                return FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                count();
                Files.deleteIfExists(file);
                return FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult postVisitDirectory(Path file, IOException error) throws IOException {
                if (error != null) { throw error; }
                Files.deleteIfExists(file);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    /** Modern process-tree support through reflection keeps the shared bytecode Java 8 compatible. */
    private static final class ProcessTree {
        private final Method toHandle;
        private final Method descendants;
        private final Method destroyForcibly;
        private final Set<Object> observed = new LinkedHashSet<Object>();

        ProcessTree() throws IOException {
            try {
                Class<?> handle = Class.forName("java.lang.ProcessHandle");
                toHandle = Process.class.getMethod("toHandle");
                descendants = handle.getMethod("descendants");
                destroyForcibly = handle.getMethod("destroyForcibly");
            } catch (ReflectiveOperationException exception) {
                throw new IOException("Local Tectonic compilation requires the latest Minecraft Java runtime "
                        + "with process-tree cancellation support.", exception);
            }
        }

        synchronized void observe(Process process) throws IOException {
            try {
                Object parent = toHandle.invoke(process);
                try (Stream<?> children = (Stream<?>) descendants.invoke(parent)) {
                    java.util.Iterator<?> iterator = children.iterator();
                    while (iterator.hasNext()) {
                        observed.add(iterator.next());
                        if (observed.size() > 256) {
                            throw new IOException("Tectonic started too many child processes; it was stopped.");
                        }
                    }
                }
            } catch (IllegalAccessException | InvocationTargetException exception) {
                throw new IOException("Cannot inspect the Tectonic process tree.", exception);
            }
        }

        synchronized void killDescendants() {
            List<Object> children = new ArrayList<Object>(observed);
            for (int index = children.size() - 1; index >= 0; index--) {
                try { destroyForcibly.invoke(children.get(index)); }
                catch (ReflectiveOperationException exception) {
                    java.util.logging.Logger.getLogger(TectonicJob.class.getName()).warning(
                            "Could not stop a Tectonic child process: " + exception.getMessage());
                }
            }
        }

        synchronized void stop(Process process) {
            try { observe(process); }
            catch (IOException exception) {
                java.util.logging.Logger.getLogger(TectonicJob.class.getName()).warning(exception.getMessage());
            }
            process.destroyForcibly();
            killDescendants();
        }
    }
}
