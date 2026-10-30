package dev.minetex.document;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.Optional;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PdfSessionTest {
    @TempDir Path temporary;

    @Test void rendersSelectedPagesAndPreservesAspectRatioWithinRequestedBounds() throws Exception {
        Path pdf = temporary.resolve("two-pages.pdf");
        try (PDDocument document = new PDDocument()) {
            addPage(document, Color.RED, false);
            addPage(document, Color.BLUE, true);
            document.save(pdf.toFile());
        }
        try (PdfSession session = PdfSession.open(pdf)) {
            assertEquals(2, session.pageCount());
            BufferedImage first = session.render(0, 300, 300);
            assertEquals(225, first.getWidth());
            assertEquals(300, first.getHeight());
            assertEquals(Color.RED.getRGB(), first.getRGB(110, 150));
            BufferedImage second = session.render(1, 300, 300);
            assertEquals(300, second.getWidth());
            assertEquals(225, second.getHeight());
            assertEquals(Color.BLUE.getRGB(), second.getRGB(150, 110));
            assertThrows(IOException.class, () -> session.render(2, 300, 300));
            // A rejected caller request does not invalidate the selected document.
            assertEquals(Color.RED.getRGB(), session.render(0, 30, 40).getRGB(15, 20));
        }
    }

    @Test void rejectsInvalidPdfAndHugePageWithUsefulErrors() throws Exception {
        Path invalid = temporary.resolve("broken.pdf");
        Files.write(invalid, "not a PDF".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertTrue(assertThrows(IOException.class, () -> PdfSession.open(invalid))
                .getMessage().contains("Cannot read PDF"));
        Path huge = temporary.resolve("huge.pdf");
        try (PDDocument document = new PDDocument()) {
            document.addPage(new PDPage(new PDRectangle(50_000, 50_000)));
            document.save(huge.toFile());
        }
        assertTrue(assertThrows(IOException.class, () -> PdfSession.open(huge))
                .getMessage().contains("dimensions"));
    }

    @Test void startupTimeoutKillsHelperAndRemovesPrivateFiles() throws Exception {
        Path directory = privateDirectory("timeout");
        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
            IOException error = assertThrows(IOException.class,
                    () -> PdfSession.start(command("startup", temporary.resolve("unused")), directory, 250));
            assertTrue(error.getMessage().contains("helper was stopped"));
            awaitRemoved(directory);
        });
    }

    @Test void closeDuringBlockedRenderUnblocksCallerAndRemovesPrivateFiles() throws Exception {
        Path directory = privateDirectory("close");
        Path marker = temporary.resolve("render-started");
        PdfSession session = PdfSession.start(command("render", marker), directory, 10_000);
        ExecutorService caller = Executors.newSingleThreadExecutor();
        try {
            Future<BufferedImage> loading = caller.submit(() -> session.render(0, 100, 100));
            awaitExists(marker);
            assertTimeoutPreemptively(Duration.ofMillis(500), session::close);
            ExecutionException error = assertThrows(ExecutionException.class,
                    () -> loading.get(3, TimeUnit.SECONDS));
            assertTrue(error.getCause() instanceof IOException);
            awaitRemoved(directory);
            assertThrows(IOException.class, () -> session.render(0, 100, 100));
        } finally {
            session.close();
            caller.shutdownNow();
        }
    }

    @Test void interruptDuringBlockedRenderKillsHelper() throws Exception {
        Path directory = privateDirectory("interrupt");
        Path marker = temporary.resolve("interrupt-started");
        PdfSession session = PdfSession.start(command("render", marker), directory, 10_000);
        final Throwable[] failure = new Throwable[1];
        Thread caller = new Thread(() -> {
            try { session.render(0, 100, 100); }
            catch (Throwable exception) { failure[0] = exception; }
        });
        try {
            caller.start();
            awaitExists(marker);
            caller.interrupt();
            caller.join(3000);
            assertFalse(caller.isAlive(), "interruption must release the caller");
            assertTrue(failure[0] instanceof InterruptedIOException);
            awaitRemoved(directory);
        } finally {
            session.close();
            caller.interrupt();
        }
    }

    @Test void rejectsOversizedProtocolImageBeforeAllocatingItInGameJvm() throws Exception {
        Path directory = privateDirectory("oversized-response");
        try (PdfSession session = PdfSession.start(command("oversized", temporary.resolve("unused")),
                directory, 3000)) {
            IOException error = assertThrows(IOException.class, () -> session.render(0, 100, 100));
            assertTrue(error.getMessage().contains("oversized raster"));
        }
        awaitRemoved(directory);
    }

    @Test void closeRemovesWorkerFontCacheAndNestedTemporaryFiles() throws Exception {
        Path directory = privateDirectory("nested-cache");
        Path marker = temporary.resolve("cache-created");
        PdfSession session = PdfSession.start(command("cache", marker), directory, 3000);
        try {
            awaitExists(marker);
            assertTrue(Files.isRegularFile(directory.resolve(".pdfbox.cache")));
            assertTrue(Files.isRegularFile(directory.resolve("parser/chunks/content.tmp")));
            assertTrue(Files.isRegularFile(directory.resolve("working-directory.tmp")));
        } finally {
            session.close();
        }
        awaitRemoved(directory);
    }

    @Test void cleanupRemovesSymlinkWithoutDeletingItsTarget() throws Exception {
        Path outside = Files.createDirectory(temporary.resolve("outside"));
        Path source = outside.resolve("original.pdf");
        Files.write(source, new byte[] {42});
        Path directory = privateDirectory("symlink-cache");
        try {
            Files.createSymbolicLink(directory.resolve("outside-link"), outside);
        } catch (UnsupportedOperationException | IOException exception) {
            org.junit.jupiter.api.Assumptions.assumeTrue(false, "Symbolic links unavailable: " + exception);
        }
        try (PdfSession session = PdfSession.start(command("render", temporary.resolve("unused")),
                directory, 3000)) {
            // Closing an idle helper triggers the same production exit reaper.
        }
        awaitRemoved(directory);
        assertArrayEquals(new byte[] {42}, Files.readAllBytes(source));
    }

    @Test void gameJvmShutdownKillsBlockedHelperAndRemovesPrivateFiles() throws Exception {
        Path directory = privateDirectory("game-exit");
        Path heartbeat = temporary.resolve("shutdown-helper-heartbeat");
        List<String> command = new ArrayList<String>(command("heartbeat", heartbeat));
        command.set(3, ExitWithoutClose.class.getName());
        command.set(4, directory.toString());
        Path childLog = temporary.resolve("game-exit.log");
        Process game = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(childLog.toFile()).start();
        try {
            assertTrue(game.waitFor(5, TimeUnit.SECONDS), "shutdown hook must complete within five seconds");
            assertEquals(0, game.exitValue(), new String(Files.readAllBytes(childLog), java.nio.charset.StandardCharsets.UTF_8));
            assertFalse(Files.exists(directory), "shutdown must remove the helper's private files");
            assertTrue(Files.exists(heartbeat), "helper must actually enter its blocked-render heartbeat loop");
            String beat = new String(Files.readAllBytes(heartbeat), java.nio.charset.StandardCharsets.UTF_8);
            long pid = Long.parseLong(beat.substring(0, beat.indexOf(':')));
            Class<?> handleClass = Class.forName("java.lang.ProcessHandle");
            Optional<?> handle = (Optional<?>) handleClass.getMethod("of", long.class).invoke(null, pid);
            assertFalse(handle.isPresent() && (Boolean) handleClass.getMethod("isAlive").invoke(handle.get()),
                    "helper process must be terminated and reaped after game JVM exit");
            Thread.sleep(100);
            assertEquals(beat, new String(Files.readAllBytes(heartbeat), java.nio.charset.StandardCharsets.UTF_8),
                    "blocked helper must stop its heartbeat on game JVM shutdown");
        } finally {
            if (game.isAlive()) {
                game.destroy();
                if (!game.waitFor(2, TimeUnit.SECONDS)) { game.destroyForcibly(); }
            }
        }
    }

    private static void addPage(PDDocument document, Color color, boolean rotate) throws IOException {
        PDPage page = new PDPage(new PDRectangle(600, 800));
        if (rotate) { page.setRotation(90); }
        document.addPage(page);
        try (PDPageContentStream content = new PDPageContentStream(document, page)) {
            content.setNonStrokingColor(color);
            content.addRect(0, 0, 600, 800);
            content.fill();
        }
    }

    private Path privateDirectory(String name) throws IOException {
        Path directory = Files.createDirectory(temporary.resolve(name));
        Files.write(directory.resolve("pdf-worker.jar"), new byte[] {1});
        return directory;
    }

    private static List<String> command(String mode, Path marker) throws Exception {
        String javaBinary = Paths.get(System.getProperty("java.home"), "bin", "java").toString();
        String classpath = Paths.get(PdfSessionTest.class.getProtectionDomain().getCodeSource().getLocation().toURI())
                + java.io.File.pathSeparator
                + Paths.get(PdfSession.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        return Arrays.asList(javaBinary, "-cp", classpath, UnresponsiveWorker.class.getName(), mode, marker.toString());
    }

    private static void awaitExists(Path file) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (!Files.exists(file) && System.nanoTime() < deadline) { Thread.sleep(10); }
        assertTrue(Files.exists(file), "helper must reach the blocked operation");
    }

    private static void awaitRemoved(Path directory) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (Files.exists(directory) && System.nanoTime() < deadline) { Thread.sleep(10); }
        assertFalse(Files.exists(directory), "helper must exit and remove its private directory");
    }

    public static final class ExitWithoutClose {
        public static void main(String[] arguments) throws Exception {
            Path directory = Paths.get(arguments[0]);
            Path heartbeat = Paths.get(arguments[1]);
            final PdfSession session = PdfSession.start(command("heartbeat", heartbeat), directory, 10_000);
            Thread loading = new Thread(() -> {
                try { session.render(0, 100, 100); }
                catch (IOException expectedDuringShutdown) { /* The JVM is exiting. */ }
            });
            loading.setDaemon(true);
            loading.start();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
            while ((!Files.exists(heartbeat) || Files.size(heartbeat) == 0) && System.nanoTime() < deadline) { Thread.sleep(10); }
            if (!Files.exists(heartbeat) || Files.size(heartbeat) == 0) {
                throw new IllegalStateException("Helper did not begin rendering.");
            }
            // Intentionally no close: the production JVM shutdown hook must own this exit.
            System.exit(0);
        }
    }

    /** Deliberately unresponsive process exercises the real process deadline and kill boundary. */
    public static final class UnresponsiveWorker {
        public static void main(String[] arguments) throws Exception {
            if (arguments[0].equals("startup")) { Thread.sleep(60_000); return; }
            if (arguments[0].equals("cache")) {
                Path cache = Paths.get(System.getProperty("pdfbox.fontcache"));
                Path scratch = Paths.get(System.getProperty("java.io.tmpdir"));
                Files.write(cache.resolve(".pdfbox.cache"), new byte[] {1});
                Path chunks = Files.createDirectories(scratch.resolve("parser/chunks"));
                Files.write(chunks.resolve("content.tmp"), new byte[] {2});
                Files.write(Paths.get("working-directory.tmp"), new byte[] {3});
                Files.write(Paths.get(arguments[1]), new byte[] {1});
            }
            DataOutputStream output = new DataOutputStream(System.out);
            output.writeInt(PdfProtocol.MAGIC);
            output.writeInt(PdfProtocol.OK);
            output.writeInt(1);
            output.flush();
            new DataInputStream(System.in).readInt();
            if (arguments[0].equals("heartbeat")) {
                String name = java.lang.management.ManagementFactory.getRuntimeMXBean().getName();
                String pid = name.substring(0, name.indexOf('@'));
                for (int beat = 0; ; beat++) {
                    Files.write(Paths.get(arguments[1]), (pid + ":" + beat + "\n").getBytes(java.nio.charset.StandardCharsets.UTF_8),
                            java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
                    Thread.sleep(20);
                }
            }
            if (arguments[0].equals("oversized")) {
                output.writeInt(PdfProtocol.OK);
                output.writeInt(Integer.MAX_VALUE);
                output.writeInt(Integer.MAX_VALUE);
                output.flush();
                return;
            }
            Files.write(Paths.get(arguments[1]), new byte[] {1});
            Thread.sleep(60_000);
        }
    }
}
