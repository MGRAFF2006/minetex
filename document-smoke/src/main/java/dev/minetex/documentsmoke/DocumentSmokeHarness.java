package dev.minetex.documentsmoke;

import com.mojang.blaze3d.platform.NativeImage;
import dev.minetex.document.client.DocumentLibraryScreen;
import dev.minetex.document.client.DocumentReaderScreen;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.NarratorStatus;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import com.mojang.blaze3d.platform.InputConstants;

/** Development-only exercise of actual screens, input handlers and GPU page textures. */
public final class DocumentSmokeHarness {
    private static boolean started;
    private static boolean initializing;
    private static boolean stepping;
    private static boolean capturing;
    private static String pendingCapture;
    private static int captureDelay;
    private static int captureNext;
    private static int stage;
    private static int stageFrames;
    private static long deadline;
    private static Screen origin;
    private static DocumentLibraryScreen library;
    private static DocumentReaderScreen reader;
    private static Path screenshot;
    private static Path folder;
    private static Path hidden;
    private static double zoom;
    private static double scroll;
    private static final List<String> FILES = List.of("full-document.pdf", "invalid.pdf", "huge-page.pdf");

    private DocumentSmokeHarness() {}

    public static void tick(Minecraft minecraft) {
        if (started || initializing || !minecraft.isGameLoadFinished() || minecraft.gui.overlay() != null || minecraft.gui.screen() == null) {
            return;
        }
        require(!minecraft.gui.screen().getClass().getSimpleName().equals("LoadingErrorScreen"),
                "loader reached the title flow without a mod loading error or warning screen");
        if (!(minecraft.gui.screen() instanceof TitleScreen)) { return; }
        initializing = true;
        minecraft.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
        minecraft.options.narrator().set(NarratorStatus.OFF);
        minecraft.options.guiScale().set(2);
        minecraft.resizeGui();
        screenshot = Path.of(System.getProperty("minetex.documentSmoke.screenshot",
                "build/document-smoke/26.3/client.png")).toAbsolutePath();
        folder = minecraft.gameDirectory.toPath().resolve("minetex/documents").toAbsolutePath();
        require(minecraft.gameDirectory.toPath().toAbsolutePath().normalize().toString().contains("document-smoke-26.3"),
                "fixture is isolated from ordinary game directories");
        for (String file : FILES) { require(Files.isRegularFile(folder.resolve(file)), "fixture exists: " + file); }
        log("initial screen=" + minecraft.gui.screen().getClass().getSimpleName());
        origin = minecraft.gui.screen();
        rejectOriginalBlankCapture();
        advance(0);
        started = true;
        initializing = false;
        log("initialized Minecraft " + net.minecraft.SharedConstants.getCurrentVersion().id());
    }

    public static void frame(Minecraft minecraft) {
        if (stepping) { return; }
        stepping = true;
        try { advanceFrame(minecraft); }
        finally { stepping = false; }
    }

    private static void advanceFrame(Minecraft minecraft) {
        if (!started) { return; }
        if (capturing) {
            if (pendingCapture != null && ++captureDelay >= 6) { takeCapture(minecraft); }
            return;
        }
        require(System.nanoTime() < deadline, "stage " + stage + " completed before timeout; screen="
                + (minecraft.gui.screen() == null ? "none" : minecraft.gui.screen().getTitle().getString())
                + (reader == null ? "" : "; reader=" + reader.statusText()));
        if (++stageFrames < 6) { return; }
        try {
            switch (stage) {
                case 0 -> {
                    click(minecraft.gui.screen(), "MineTeX documents");
                    require(minecraft.gui.screen() instanceof DocumentLibraryScreen, "title entry opens real library");
                    library = (DocumentLibraryScreen) minecraft.gui.screen();
                    advance(1);
                }
                case 1 -> {
                    if (!hasButton(library, "full-document.pdf")) { return; }
                    capture(minecraft, "library", 2);
                }
                case 2 -> {
                    library.onFilesDrop(List.of(folder.getRoot()));
                    require(minecraft.gui.screen() == library && library.statusText().startsWith("Drop one"),
                            "filesystem root drop is rejected without leaving the library");
                    library.onFilesDrop(List.of(folder));
                    require(minecraft.gui.screen() == library && library.statusText().startsWith("Drop one"),
                            "directory drop is rejected without leaving the library");
                    library.onFilesDrop(List.of(folder.resolve("missing.pdf")));
                    require(minecraft.gui.screen() == library && library.statusText().startsWith("Drop one"),
                            "missing PDF drop is rejected without leaving the library");
                    log("invalid root, directory and missing-file drops rejected");
                    click(library, "full-document.pdf");
                    reader = requireReader(minecraft);
                    require(reader.isLoading(), "selection exposes loading state immediately");
                    require(reader.getNarrationMessage().getString().contains("Loading"), "loading is narrated");
                    advance(3);
                }
                case 3 -> {
                    if (!reader.hasPageTexture()) { return; }
                    require(reader.documentPages() >= 2, "real compiled document has multiple pages");
                    require(reader.documentPage() == 0, "document opens on first page");
                    require(reader.statusText().isEmpty(), "first page raster succeeded");
                    capture(minecraft, "page-1-fit", 4);
                }
                case 4 -> {
                    click(reader, "Fit width");
                    zoom = reader.displayedScale();
                    require(zoom > 0, "fit width produces visible page");
                    capture(minecraft, "page-1-width", 5);
                }
                case 5 -> {
                    click(reader, "+");
                    require(reader.displayedScale() > zoom, "zoom button enlarges page");
                    scroll = reader.panY();
                    reader.mouseScrolled(200, 140, 0, -1);
                    require(reader.panY() < scroll, "scroll pans enlarged page");
                    double oldX = reader.panX();
                    MouseButtonEvent event = mouse(200, 140);
                    require(reader.mouseClicked(event, false), "page accepts drag start");
                    require(reader.mouseDragged(event, -30, -90), "page drag is handled");
                    reader.mouseReleased(event);
                    require(reader.panX() < oldX, "drag pans enlarged page horizontally");
                    capture(minecraft, "page-1-zoom", 6);
                }
                case 6 -> {
                    click(reader, "Next");
                    require(reader.documentPage() == 1, "next button changes selected page");
                    advance(7);
                }
                case 7 -> {
                    if (!reader.hasPageTexture()) { return; }
                    capture(minecraft, "page-2-fit", 8);
                }
                case 8 -> {
                    click(reader, "Fit width");
                    capture(minecraft, "page-2-width", 9);
                }
                case 9 -> {
                    reader.keyPressed(new KeyEvent(InputConstants.KEY_PAGEUP, 0, 0));
                    require(reader.documentPage() == 0, "Page Up returns to previous cached page");
                    click(reader, "Fit page");
                    require(reader.panX() == 0 && reader.panY() == 0, "fit page recenters pan");
                    click(reader, "Back");
                    require(minecraft.gui.screen() == library, "reader Back returns to originating library instance");
                    advance(10);
                }
                case 10 -> {
                    if (!hasButton(library, "full-document.pdf")) { return; }
                    click(library, "full-document.pdf");
                    reader = requireReader(minecraft);
                    reader.onClose();
                    require(minecraft.gui.screen() == library, "closing during loading returns to library");
                    advance(11);
                }
                case 11 -> {
                    if (!hasButton(library, "full-document.pdf")) { return; }
                    click(library, "full-document.pdf");
                    reader = requireReader(minecraft);
                    advance(12);
                }
                case 12 -> {
                    if (!reader.hasPageTexture()) { return; }
                    require(reader.documentPages() >= 2, "document reopens after close/cancel with fresh textures");
                    reader.onClose();
                    advance(13);
                }
                case 13 -> {
                    if (!hasButton(library, "invalid.pdf")) { return; }
                    click(library, "invalid.pdf");
                    reader = requireReader(minecraft);
                    advance(14);
                }
                case 14 -> {
                    if (reader.isLoading()) { return; }
                    require(!reader.hasPageTexture() && reader.statusText().contains("Cannot read PDF"),
                            "invalid input gives readable error rather than stale page");
                    require(reader.getNarrationMessage().getString().contains("Cannot read PDF"), "error is narrated");
                    capture(minecraft, "invalid-pdf", 15);
                }
                case 15 -> { reader.onClose(); advance(16); }
                case 16 -> {
                    if (!hasButton(library, "huge-page.pdf")) { return; }
                    click(library, "huge-page.pdf");
                    reader = requireReader(minecraft);
                    advance(17);
                }
                case 17 -> {
                    if (reader.isLoading()) { return; }
                    require(!reader.hasPageTexture() && reader.statusText().contains("Cannot read PDF"),
                            "huge page is rejected without allocating a huge texture");
                    capture(minecraft, "huge-page", 18);
                }
                case 18 -> {
                    reader.onClose();
                    hidden = folder.resolveSibling("document-smoke-hidden");
                    Files.createDirectories(hidden);
                    for (String file : FILES) {
                        Files.move(folder.resolve(file), hidden.resolve(file), StandardCopyOption.REPLACE_EXISTING);
                    }
                    library.refresh();
                    advance(19);
                }
                case 19 -> {
                    if (library.statusText().contains("Loading")) { return; }
                    require(library.statusText().contains("No PDFs"), "empty library explains how to add PDF files");
                    require(!hasButton(library, "full-document.pdf"), "empty library removes stale file buttons");
                    capture(minecraft, "empty-library", 20);
                }
                case 20 -> {
                    for (String file : FILES) {
                        Files.move(hidden.resolve(file), folder.resolve(file), StandardCopyOption.REPLACE_EXISTING);
                    }
                    Files.delete(hidden);
                    click(library, "Back");
                    require(minecraft.gui.screen() == origin, "library Back preserves originating title screen");
                    BookViewScreen book = new BookViewScreen();
                    minecraft.setScreenAndShow(book);
                    origin = book;
                    advance(21);
                }
                case 21 -> {
                    require(hasButton(origin, "MineTeX documents"), "vanilla book screen has local document entry");
                    click(origin, "MineTeX documents");
                    require(minecraft.gui.screen() instanceof DocumentLibraryScreen, "book entry opens library");
                    library = (DocumentLibraryScreen) minecraft.gui.screen();
                    click(library, "Back");
                    require(minecraft.gui.screen() == origin, "Back restores originating book screen");
                    capture(minecraft, "book-entry", 22);
                }
                case 22 -> {
                    minecraft.setScreenAndShow(new DocumentLibraryScreen(origin));
                    library = (DocumentLibraryScreen) minecraft.gui.screen();
                    minecraft.options.guiScale().set(3);
                    minecraft.resizeGui();
                    advance(23);
                }
                case 23 -> {
                    if (!hasButton(library, "full-document.pdf")) { return; }
                    click(library, "full-document.pdf");
                    reader = requireReader(minecraft);
                    advance(24);
                }
                case 24 -> {
                    if (!reader.hasPageTexture()) { return; }
                    capture(minecraft, "small-gui", 25);
                }
                case 25 -> {
                    reader.onClose();
                    Files.createDirectories(screenshot.getParent());
                    Files.writeString(screenshot.resolveSibling(screenshot.getFileName() + ".passed"),
                            "PASS Minecraft 26.3: actual title/book library entries, full LaTeX PDF pages, "
                            + "GPU textures, fit/zoom/scroll/drag, navigation, cancel/close/reopen, "
                            + "origin preservation, invalid/huge PDF errors, empty library, GUI scale.\n");
                    log("PASS screenshot-prefix=" + screenshot);
                    minecraft.execute(minecraft::stop);
                    advance(26);
                }
                default -> { }
            }
        } catch (IOException exception) {
            throw new IllegalStateException("MINETEX_DOCUMENT_SMOKE FAIL: fixture I/O", exception);
        }
    }

    private static DocumentReaderScreen requireReader(Minecraft minecraft) {
        require(minecraft.gui.screen() instanceof DocumentReaderScreen, "file selection opens real reader screen");
        return (DocumentReaderScreen) minecraft.gui.screen();
    }

    private static MouseButtonEvent mouse(double x, double y) {
        return new MouseButtonEvent(x, y, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
    }

    private static boolean hasButton(Screen screen, String label) {
        return screen.children().stream().anyMatch(child -> child instanceof Button button
                && button.getMessage().getString().equals(label));
    }

    private static void click(Screen screen, String label) {
        Button button = screen.children().stream().filter(child -> child instanceof Button)
                .map(child -> (Button) child).filter(candidate -> candidate.getMessage().getString().equals(label))
                .findFirst().orElseThrow(() -> new IllegalStateException("MINETEX_DOCUMENT_SMOKE FAIL: no button " + label));
        require(button.active && button.visible, "button is enabled: " + label);
        MouseButtonEvent event = mouse(button.getX() + button.getWidth() / 2.0,
                button.getY() + button.getHeight() / 2.0);
        require(screen.mouseClicked(event, false), "screen handles click: " + label);
        screen.mouseReleased(event);
    }

    private static void capture(Minecraft minecraft, String name, int nextStage) {
        capturing = true;
        pendingCapture = name;
        captureDelay = 0;
        captureNext = nextStage;
    }

    private static void takeCapture(Minecraft minecraft) {
        String name = pendingCapture;
        int nextStage = captureNext;
        pendingCapture = null;
        Path file = screenshot.resolveSibling(screenshot.getFileName().toString().replace(".png", "-" + name + ".png"));
        Screenshot.takeScreenshot(minecraft.gameRenderer.mainRenderTarget(), image -> {
            try (image) {
                if (name.startsWith("page-") || name.equals("small-gui")) {
                    requirePageContent(image, name);
                }
                Files.createDirectories(file.getParent());
                image.writeToFile(file);
                log("captured " + file.getFileName());
                minecraft.execute(() -> { capturing = false; advance(nextStage); });
            } catch (IOException exception) {
                throw new IllegalStateException("MINETEX_DOCUMENT_SMOKE FAIL: capture " + file, exception);
            }
        });
    }

    private static void requirePageContent(NativeImage image, String name) {
        int minX = image.getWidth(), minY = image.getHeight(), maxX = -1, maxY = -1;
        long paper = 0;
        // The viewport excludes the toolbar, title and footer. Locate the visible paper.
        for (int y = 110; y < image.getHeight() - 60; y++) {
            for (int x = 20; x < image.getWidth() - 20; x++) {
                if ((image.getPixel(x, y) & 0x00ffffff) == 0x00ffffff) {
                    paper++;
                    minX = Math.min(minX, x); maxX = Math.max(maxX, x);
                    minY = Math.min(minY, y); maxY = Math.max(maxY, y);
                }
            }
        }
        require(paper > (long) image.getWidth() * image.getHeight() / 20,
                "capture has visible PDF paper: " + name);
        long ink = 0;
        // Count document ink inside the paper, excluding its edges and white background.
        for (int y = minY + 4; y <= maxY - 4; y++) {
            for (int x = minX + 4; x <= maxX - 4; x++) {
                int color = image.getPixel(x, y);
                int red = (color >>> 16) & 255, green = (color >>> 8) & 255, blue = color & 255;
                if (red < 160 || green < 160 || blue < 160) { ink++; }
            }
        }
        require(ink > 512, "capture has document text or figure pixels inside PDF paper: " + name);
    }

    private static void rejectOriginalBlankCapture() {
        String red = System.getenv("MINETEX_DOCUMENT_RED_CAPTURE");
        require(red != null, "verification includes the original blank Fit page regression capture");
        boolean rejected = false;
        try (var stream = Files.newInputStream(Path.of(red)); NativeImage image = NativeImage.read(stream)) {
            try { requirePageContent(image, "original blank Fit page"); }
            catch (IllegalStateException expected) { rejected = true; }
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot read original regression capture", exception);
        }
        require(rejected, "content assertion rejects the actual pre-fix blank capture");
        log("red proof: rejected original blank Fit page capture");
        rejected = false;
        try (NativeImage paperOnly = new NativeImage(1280, 720, false)) {
            for (int y = 110; y < 660; y++) {
                for (int x = 20; x < 1260; x++) { paperOnly.setPixel(x, y, 0xffffffff); }
            }
            try { requirePageContent(paperOnly, "white paper without document ink"); }
            catch (IllegalStateException expected) { rejected = true; }
        }
        require(rejected, "white paper alone cannot satisfy the document-content assertion");
        log("red proof: rejected white paper without document ink");
    }

    private static void advance(int next) {
        stage = next;
        stageFrames = 0;
        deadline = System.nanoTime() + 45_000_000_000L;
    }

    private static void require(boolean condition, String message) {
        if (!condition) { throw new IllegalStateException("MINETEX_DOCUMENT_SMOKE FAIL: " + message); }
    }

    private static void log(String message) { System.out.println("MINETEX_DOCUMENT_SMOKE " + message); }
}
