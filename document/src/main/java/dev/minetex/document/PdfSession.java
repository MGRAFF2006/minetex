package dev.minetex.document;

import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.nio.file.Files;
import java.nio.file.FileVisitOption;
import java.nio.file.FileVisitResult;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * One explicitly selected PDF, parsed only in a disposable JVM with a bounded heap.
 * Call open/render on a background executor. Interrupting either call or closing this
 * object kills its helper. This contains parser hangs/OOMs, but is not an OS sandbox.
 */
public final class PdfSession implements AutoCloseable {
    private static final long OPERATION_TIMEOUT_MILLIS = 20_000;
    private final Process process;
    private final ExecutorService io;
    private final DataInputStream input;
    private final DataOutputStream output;
    private final AtomicBoolean closed = new AtomicBoolean();
    private final AtomicBoolean busy = new AtomicBoolean();
    private final long timeoutMillis;
    private final Thread shutdownHook;
    private final StringBuilder diagnostic = new StringBuilder();
    private int pages;

    private PdfSession(Process process, Path temporaryDirectory, long timeoutMillis) throws IOException {
        this.process = process;
        this.timeoutMillis = timeoutMillis;
        this.input = new DataInputStream(new BufferedInputStream(process.getInputStream()));
        this.output = new DataOutputStream(new BufferedOutputStream(process.getOutputStream()));
        this.io = Executors.newSingleThreadExecutor(daemonFactory("minetex-pdf-io"));
        this.shutdownHook = new Thread(new Runnable() {
            @Override public void run() {
                // Daemon watchdog/reaper threads disappear when Minecraft exits.
                // This hook owns a bounded final kill/wait even during a hung render.
                process.destroyForcibly();
                io.shutdownNow();
                awaitExitAndCleanup(process, temporaryDirectory);
            }
        }, "minetex-pdf-shutdown");
        try { Runtime.getRuntime().addShutdownHook(shutdownHook); }
        catch (RuntimeException exception) {
            process.destroyForcibly();
            io.shutdownNow();
            awaitExitAndCleanup(process, temporaryDirectory);
            throw new IOException("Cannot register PDF helper shutdown cleanup.", exception);
        }
        daemonFactory("minetex-pdf-errors").newThread(new Runnable() {
            @Override public void run() { drainErrors(); }
        }).start();
        daemonFactory("minetex-pdf-cleanup").newThread(new Runnable() {
            @Override public void run() {
                try {
                    process.waitFor();
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                } finally {
                    deleteTemporaryFiles(temporaryDirectory);
                    try { Runtime.getRuntime().removeShutdownHook(shutdownHook); }
                    catch (IllegalStateException exception) {
                        // Shutdown has begun; its hook and this reaper can safely race.
                    }
                }
            }
        }).start();
    }

    public static PdfSession open(Path file) throws IOException {
        Path selected = file.toAbsolutePath().normalize();
        if (!Files.isRegularFile(selected)) {
            throw new IOException("Select an existing local PDF file.");
        }
        long size = Files.size(selected);
        if (size == 0 || size > PdfProtocol.MAX_FILE_BYTES) {
            throw new IOException("PDF must be non-empty and at most 64 MiB.");
        }
        Path directory = Files.createTempDirectory("minetex-pdf-");
        Path helper = directory.resolve("pdf-worker.jar");
        try {
            try (InputStream resource = PdfSession.class.getResourceAsStream("/META-INF/minetex/pdf-worker.jar")) {
                if (resource == null) {
                    throw new IOException("MineTeX's bundled PDF helper is missing. Reinstall the mod.");
                }
                Files.copy(resource, helper, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | RuntimeException exception) {
            deleteTemporaryFiles(directory);
            throw exception;
        }
        List<String> command = Arrays.asList(javaExecutable(), "-Xmx256m", "-Xss512k",
                "-Djava.awt.headless=true", "-jar", helper.toString(), selected.toString());
        // Once started, only the process-exit reaper may remove this directory.
        return start(command, directory, OPERATION_TIMEOUT_MILLIS);
    }

    // The command boundary is injectable so tests can prove timeout/interrupt/kill
    // behavior without relying on a particular malicious PDF to hang PDFBox.
    static PdfSession start(List<String> command, Path directory, long timeoutMillis) throws IOException {
        // These are JVM arguments, not shell strings. Scope PDFBox's writable font
        // cache and JVM temporary files to the directory removed by the exit reaper.
        List<String> isolatedCommand = new ArrayList<String>(command);
        isolatedCommand.add(1, "-Djava.io.tmpdir=" + directory.toAbsolutePath());
        isolatedCommand.add(1, "-Dpdfbox.fontcache=" + directory.toAbsolutePath());
        ProcessBuilder builder = new ProcessBuilder(isolatedCommand);
        builder.directory(directory.toFile());
        builder.environment().remove("JAVA_TOOL_OPTIONS");
        builder.environment().remove("_JAVA_OPTIONS");
        builder.environment().remove("JDK_JAVA_OPTIONS");
        Process process;
        try { process = builder.start(); }
        catch (IOException | RuntimeException exception) {
            deleteTemporaryFiles(directory);
            throw exception;
        }
        PdfSession session = new PdfSession(process, directory, timeoutMillis);
        try {
            session.pages = session.exchange(new Callable<Integer>() {
                @Override public Integer call() throws IOException {
                    if (session.input.readInt() != PdfProtocol.MAGIC) {
                        throw new IOException("Invalid response from PDF helper.");
                    }
                    session.checkStatus();
                    int count = session.input.readInt();
                    if (count < 1 || count > PdfProtocol.MAX_PAGES) {
                        throw new IOException("PDF page count is outside the reader's limit.");
                    }
                    return count;
                }
            });
            return session;
        } catch (IOException | RuntimeException exception) {
            session.close();
            throw exception;
        }
    }

    public int pageCount() { return pages; }

    /** Rasterizes only this zero-based page. No pages are retained by the helper API. */
    public BufferedImage render(final int page, final int maxWidth, final int maxHeight) throws IOException {
        if (page < 0 || page >= pages) {
            throw new IOException("Page is outside this document.");
        }
        if (maxWidth < 1 || maxHeight < 1 || maxWidth > PdfProtocol.MAX_WIDTH
                || maxHeight > PdfProtocol.MAX_HEIGHT) {
            throw new IOException("Requested page raster exceeds the reader's limit (2048 x 3072).");
        }
        return exchange(new Callable<BufferedImage>() {
            @Override public BufferedImage call() throws IOException {
                output.writeInt(PdfProtocol.RENDER);
                output.writeInt(page);
                output.writeInt(maxWidth);
                output.writeInt(maxHeight);
                output.flush();
                checkStatus();
                int width = input.readInt();
                int height = input.readInt();
                if (width < 1 || height < 1 || width > maxWidth || height > maxHeight
                        || (long) width * height > PdfProtocol.MAX_PIXELS) {
                    throw new IOException("PDF helper returned an oversized raster.");
                }
                // Raw bounded pixels avoid decoding parser-controlled image formats in Minecraft.
                BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
                int[] row = new int[width];
                for (int y = 0; y < height; y++) {
                    for (int x = 0; x < width; x++) { row[x] = input.readInt(); }
                    image.setRGB(0, y, width, 1, row, 0, width);
                }
                return image;
            }
        });
    }

    private <T> T exchange(Callable<T> operation) throws IOException {
        if (closed.get()) { throw new IOException("PDF reader is closed."); }
        if (!busy.compareAndSet(false, true)) { throw new IOException("A page is already loading."); }
        Future<T> result = null;
        try {
            if (closed.get()) { throw new IOException("PDF reader is closed."); }
            result = io.submit(operation);
            return result.get(timeoutMillis, TimeUnit.MILLISECONDS);
        } catch (InterruptedException exception) {
            close();
            Thread.currentThread().interrupt();
            InterruptedIOException error = new InterruptedIOException("PDF loading cancelled.");
            error.initCause(exception);
            throw error;
        } catch (TimeoutException exception) {
            close();
            throw new IOException("PDF loading exceeded 20 seconds; the helper was stopped.", exception);
        } catch (ExecutionException exception) {
            close();
            Throwable cause = exception.getCause();
            String message = cause.getMessage();
            if (message == null || message.isEmpty()) { message = "PDF helper stopped unexpectedly."; }
            throw new IOException(message + diagnosticSuffix(), cause);
        } catch (RuntimeException exception) {
            close();
            throw new IOException("PDF helper is unavailable.", exception);
        } finally {
            if (result != null && !result.isDone()) { result.cancel(true); }
            busy.set(false);
        }
    }

    private void checkStatus() throws IOException {
        int status = input.readInt();
        if (status == PdfProtocol.ERROR) { throw new IOException(input.readUTF()); }
        if (status != PdfProtocol.OK) { throw new IOException("Invalid PDF helper response."); }
    }

    private void drainErrors() {
        byte[] buffer = new byte[1024];
        try (InputStream errors = process.getErrorStream()) {
            int count;
            while ((count = errors.read(buffer)) != -1) {
                synchronized (diagnostic) {
                    diagnostic.append(new String(buffer, 0, count, java.nio.charset.StandardCharsets.UTF_8));
                    if (diagnostic.length() > 2048) { diagnostic.delete(0, diagnostic.length() - 2048); }
                }
            }
        } catch (IOException exception) {
            if (!closed.get()) {
                synchronized (diagnostic) { diagnostic.append(" [helper diagnostic stream closed]"); }
            }
        }
    }

    private String diagnosticSuffix() {
        synchronized (diagnostic) {
            String detail = diagnostic.toString().trim();
            return detail.isEmpty() ? "" : " " + detail;
        }
    }

    @Override public void close() {
        if (closed.compareAndSet(false, true)) {
            // No render lock or waitFor: safe to invoke while another thread is blocked reading pixels.
            process.destroyForcibly();
            io.shutdownNow();
        }
    }

    private static String javaExecutable() {
        String binary = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win")
                ? "java.exe" : "java";
        return Paths.get(System.getProperty("java.home"), "bin", binary).toString();
    }

    private static ThreadFactory daemonFactory(final String name) {
        return new ThreadFactory() {
            @Override public Thread newThread(Runnable runnable) {
                Thread thread = new Thread(runnable, name);
                thread.setDaemon(true);
                return thread;
            }
        };
    }

    private static void awaitExitAndCleanup(Process process, Path directory) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        try {
            if (process.waitFor(2, TimeUnit.SECONDS)) { deleteTemporaryFiles(directory, deadline); }
            else {
                java.util.logging.Logger.getLogger(PdfSession.class.getName()).warning(
                        "PDF helper did not exit during shutdown; temporary files retained at " + directory);
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    private static void deleteTemporaryFiles(final Path directory) {
        deleteTemporaryFiles(directory, System.nanoTime() + TimeUnit.SECONDS.toNanos(5));
    }

    private static void deleteTemporaryFiles(final Path directory, final long deadline) {
        if (directory == null || !Files.exists(directory, LinkOption.NOFOLLOW_LINKS)) { return; }
        // This runs after process exit, never on close's caller. Do not follow
        // symlinks, and cap traversal even if another local process altered it.
        try {
            Files.walkFileTree(directory, EnumSet.noneOf(FileVisitOption.class), 32,
                    new SimpleFileVisitor<Path>() {
                private int entries;
                private boolean warned;

                private void checkBudget() throws IOException {
                    if (++entries > 4096 || System.nanoTime() > deadline) {
                        throw new IOException("PDF temporary-directory cleanup exceeded its limit.");
                    }
                }

                @Override public FileVisitResult preVisitDirectory(Path path,
                        BasicFileAttributes attributes) throws IOException {
                    checkBudget();
                    return FileVisitResult.CONTINUE;
                }

                @Override public FileVisitResult visitFile(Path path,
                        BasicFileAttributes attributes) throws IOException {
                    checkBudget();
                    remove(path);
                    return FileVisitResult.CONTINUE;
                }

                @Override public FileVisitResult visitFileFailed(Path path,
                        IOException exception) {
                    if (!(exception instanceof NoSuchFileException)) { defer(path, exception); }
                    return FileVisitResult.CONTINUE;
                }

                @Override public FileVisitResult postVisitDirectory(Path path,
                        IOException exception) {
                    remove(path);
                    return FileVisitResult.CONTINUE;
                }

                private void remove(Path path) {
                    try { Files.deleteIfExists(path); }
                    catch (IOException exception) { defer(path, exception); }
                }

                private void defer(Path path, IOException exception) {
                    path.toFile().deleteOnExit();
                    if (!warned) {
                        warned = true;
                        java.util.logging.Logger.getLogger(PdfSession.class.getName()).warning(
                                "Could not completely remove PDF helper directory " + directory
                                + ": " + exception.getMessage());
                    }
                }
            });
        } catch (NoSuchFileException exception) {
            // The exit reaper and JVM shutdown hook may remove the same directory.
        } catch (IOException exception) {
            // A failed or bounded-out cleanup must remain visible, without
            // performing an unbounded second traversal or blocking the UI.
            java.util.logging.Logger.getLogger(PdfSession.class.getName()).warning(
                    "Could not completely remove PDF helper directory " + directory + ": " + exception.getMessage());
            directory.toFile().deleteOnExit();
        }
    }
}
