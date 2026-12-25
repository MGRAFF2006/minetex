package dev.minetex.document.client;

import com.mojang.blaze3d.platform.NativeImage;
import dev.minetex.client.GameTexture;
import dev.minetex.core.DisplayRaster;
import dev.minetex.document.PdfSession;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import com.mojang.blaze3d.platform.InputConstants;

/** Only GPU upload and drawing run on the game thread; PDF work belongs to a killable JVM. */
public class DocumentReaderScreen extends DocumentScreen {
    private static long nextTexture;
    private final Screen library;
    private final Path file;
    private final Runnable releaseDocument;
    private final ExecutorService rasterizer = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "MineTeX PDF requests");
        thread.setDaemon(true);
        return thread;
    });
    private final Map<Integer, PageTexture> pages = new LinkedHashMap<>(4, 0.75f, true);
    private volatile PdfSession session;
    private Future<?> request;
    private volatile boolean closed;
    private volatile int generation;
    private final Object lifecycle = new Object();
    private int page;
    private int pageCount;
    private boolean loading;
    private String status = "Loading PDF...";
    private double scale = 1;
    private double panX;
    private double panY;
    private boolean fit = true;
    private Button previous;
    private Button next;

    public DocumentReaderScreen(Screen library, Path file) {
        this(library, file, () -> {});
    }

    public DocumentReaderScreen(Screen library, Path file, Runnable releaseDocument) {
        super(Component.literal(file.getFileName().toString()));
        this.library = library;
        this.file = file.toAbsolutePath();
        this.releaseDocument = releaseDocument;
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose()).bounds(8, 8, 54, 20).build());
        addRenderableWidget(Button.builder(Component.literal("-"), b -> zoomBy(1 / 1.25)).bounds(8, 32, 24, 20).build());
        addRenderableWidget(Button.builder(Component.literal("+"), b -> zoomBy(1.25)).bounds(36, 32, 24, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Fit page"), b -> fitPage()).bounds(68, 32, 68, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Fit width"), b -> fitWidth()).bounds(140, 32, 72, 20).build());
        previous = addRenderableWidget(Button.builder(Component.literal("Previous"), b -> previousPage())
                .bounds(8, height - 28, 72, 20).build());
        next = addRenderableWidget(Button.builder(Component.literal("Next"), b -> nextPage())
                .bounds(width - 80, height - 28, 72, 20).build());
        if (fit) { fitPage(); }
        updateButtons();
        if (request == null && pages.isEmpty()) { loadPage(); }
    }

    public void nextPage() { changePage(page + 1); }
    public void previousPage() { changePage(page - 1); }

    private void changePage(int wanted) {
        if (wanted < 0 || wanted >= pageCount || wanted == page) { return; }
        page = wanted;
        fit = true;
        panX = panY = 0;
        loadPage();
    }

    private void loadPage() {
        int revision;
        PdfSession cancelled = null;
        synchronized (lifecycle) {
            revision = ++generation;
            if (request != null && !request.isDone()) {
                request.cancel(true);
                // A page switch cancels a slow old raster, rather than queueing behind it.
                cancelled = session;
                session = null;
            }
        }
        if (cancelled != null) { cancelled.close(); }
        if (pages.containsKey(page)) {
            loading = false;
            status = "";
            fitPage();
            updateButtons();
            return;
        }
        int wanted = page;
        loading = true;
        status = "Loading page " + (page + 1) + "...";
        updateButtons();
        request = rasterizer.submit(() -> {
            try {
                PdfSession active = session;
                if (active == null) {
                    active = PdfSession.open(file);
                    synchronized (lifecycle) {
                        if (closed || revision != generation) { active.close(); return; }
                        session = active;
                    }
                }
                int count = active.pageCount();
                BufferedImage image = active.render(wanted, 2048, 3072);
                minecraft.execute(() -> {
                    if (closed || revision != generation) { image.flush(); return; }
                    pageCount = count;
                    addPage(wanted, image);
                    loading = false;
                    status = "";
                    fitPage();
                    updateButtons();
                    triggerImmediateNarration(false);
                });
            } catch (IOException | RuntimeException exception) {
                synchronized (lifecycle) {
                    if (revision == generation && session != null) {
                        session.close();
                        session = null;
                    }
                }
                minecraft.execute(() -> {
                    if (closed || revision != generation) { return; }
                    loading = false;
                    status = "Cannot read PDF: " + usefulMessage(exception) + ". Back returns to your library.";
                    updateButtons();
                    triggerImmediateNarration(false);
                });
            }
        });
    }

    private static String usefulMessage(Exception exception) {
        String message = exception.getMessage();
        if (message == null || message.isBlank()) { return exception.getClass().getSimpleName(); }
        return message.replaceAll("[\\p{Cntrl}]", " ").substring(0, Math.min(240, message.length()));
    }

    private void addPage(int index, BufferedImage image) {
        while (pages.size() >= 2) {
            Integer oldest = pages.keySet().iterator().next();
            pages.remove(oldest).close();
        }
        pages.put(index, new PageTexture(image));
    }

    private static GameTexture upload(BufferedImage image) {
        Identifier id = Identifier.fromNamespaceAndPath("minetex", "document/" + nextTexture++);
        NativeImage nativeImage = new NativeImage(image.getWidth(), image.getHeight(), false);
        try {
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    nativeImage.setPixel(x, y, image.getRGB(x, y));
                }
            }
            return new GameTexture(id, nativeImage);
        } catch (RuntimeException | Error failure) {
            nativeImage.close();
            throw failure;
        }
    }

    private int viewTop() { return 58; }
    private int viewBottom() { return height - 34; }
    private int viewWidth() { return Math.max(1, width - 24); }
    private int viewHeight() { return Math.max(1, viewBottom() - viewTop() - 12); }

    public void fitPage() {
        fit = true;
        PageTexture texture = pages.get(page);
        if (texture != null) {
            scale = Math.min((double) viewWidth() / texture.width(), (double) viewHeight() / texture.height());
        }
        panX = panY = 0;
    }

    public void fitWidth() {
        PageTexture texture = pages.get(page);
        if (texture == null) { return; }
        fit = false;
        scale = (double) viewWidth() / texture.width();
        panX = 0;
        panY = Math.max(0, (texture.height() * scale - viewHeight()) / 2);
        clampPan();
    }

    public void zoomBy(double factor) {
        if (!pages.containsKey(page) || !Double.isFinite(factor) || factor <= 0) { return; }
        fit = false;
        double previousScale = scale;
        scale = Math.max(0.03, Math.min(3, scale * factor));
        panX *= scale / previousScale;
        panY *= scale / previousScale;
        clampPan();
    }

    public void panBy(double x, double y) {
        panX += x;
        panY += y;
        clampPan();
    }

    private void clampPan() {
        PageTexture texture = pages.get(page);
        if (texture == null) { return; }
        double maxX = Math.max(0, (texture.width() * scale - viewWidth()) / 2);
        double maxY = Math.max(0, (texture.height() * scale - viewHeight()) / 2);
        panX = Math.max(-maxX, Math.min(maxX, panX));
        panY = Math.max(-maxY, Math.min(maxY, panY));
    }

    private void updateButtons() {
        if (previous == null) { return; }
        previous.active = page > 0;
        next.active = page + 1 < pageCount;
    }

    public int documentPage() { return page; }
    public int documentPages() { return pageCount; }
    public boolean hasPageTexture() {
        PageTexture current = pages.get(page);
        return current != null && current.texture != null;
    }
    public boolean isLoading() { return loading; }
    public String statusText() { return status; }
    public double displayedScale() { return scale; }
    public double panX() { return panX; }
    public double panY() { return panY; }

    @Override
    public Component getNarrationMessage() {
        return Component.literal(title.getString() + ". Page " + (page + 1) + " of " + pageCount + ". " + status);
    }

    @Override
    protected void drawDocument(GuiGraphicsExtractor graphics) {
        graphics.fill(0, 0, width, height, 0xff20252b);
        graphics.text(font, font.plainSubstrByWidth(title.getString(), width - 80), 72, 14, 0xffffffff);
        graphics.enableScissor(0, viewTop(), width, viewBottom());
        PageTexture texture = pages.get(page);
        if (texture != null && !loading && status.isEmpty()) {
            int drawnWidth = Math.max(1, (int) Math.round(texture.width() * scale));
            int drawnHeight = Math.max(1, (int) Math.round(texture.height() * scale));
            int guiScale = (int) Math.ceil(minecraft.getWindow().getGuiScale());
            int x = (width - drawnWidth) / 2 + (int) panX;
            int y = viewTop() + (viewBottom() - viewTop() - drawnHeight) / 2 + (int) panY;
            graphics.blit(texture.at(drawnWidth, drawnHeight, guiScale).id(), x, y, x + drawnWidth, y + drawnHeight, 0, 1, 0, 1);
        } else {
            graphics.textWithWordWrap(font, Component.literal(status), 20, viewTop() + 20, width - 40, 0xfff2dfaa);
        }
        graphics.disableScissor();
        String footer = pageCount > 0 ? (page + 1) + " / " + pageCount + "   " + Math.round(scale * 100) + "%" : "PDF reader";
        graphics.centeredText(font, footer, width / 2, height - 23, 0xffffffff);
        if (width > 460) {
            graphics.text(font, "Scroll / drag to pan; +/- to zoom", 224, 38, 0xffc3cbd5);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.y() >= viewTop() && event.y() < viewBottom() && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            setDragging(true);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && isDragging()) { panBy(deltaX, deltaY); return true; }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        setDragging(false);
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        panBy(horizontal * 32, vertical * 32);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        switch (event.key()) {
            case InputConstants.KEY_PAGEDOWN -> nextPage();
            case InputConstants.KEY_PAGEUP -> previousPage();
            case InputConstants.KEY_EQUALS, InputConstants.KEY_ADD -> zoomBy(1.25);
            case InputConstants.KEY_MINUS -> zoomBy(1 / 1.25);
            case InputConstants.KEY_LEFT -> panBy(32, 0);
            case InputConstants.KEY_RIGHT -> panBy(-32, 0);
            case InputConstants.KEY_UP -> panBy(0, 32);
            case InputConstants.KEY_DOWN -> panBy(0, -32);
            case InputConstants.KEY_HOME -> fitPage();
            default -> { return super.keyPressed(event); }
        }
        return true;
    }

    @Override
    public void removed() {
        if (closed) { return; }
        PdfSession active;
        synchronized (lifecycle) {
            closed = true;
            generation++;
            active = session;
            session = null;
        }
        if (request != null) { request.cancel(true); }
        if (active != null) { active.close(); }
        rasterizer.shutdownNow();
        for (PageTexture page : pages.values()) { page.close(); }
        pages.clear();
        releaseDocument.run();
    }

    @Override
    public void onClose() { DocumentNavigation.back(library); }

    /** Keeps the full page on the CPU and uploads it at the size it is currently shown. */
    private static final class PageTexture {
        private final BufferedImage image;
        private GameTexture texture;
        private int textureWidth;
        private int textureHeight;

        private PageTexture(BufferedImage image) { this.image = image; }

        private int width() { return image.getWidth(); }
        private int height() { return image.getHeight(); }

        private GameTexture at(int width, int height, int guiScale) {
            // Past the page's own resolution every zoom level shares the full texture.
            int fittedWidth = Math.min(width(), width * guiScale);
            int fittedHeight = Math.min(height(), height * guiScale);
            if (texture == null || fittedWidth != textureWidth || fittedHeight != textureHeight) {
                GameTexture fitted = upload(DisplayRaster.fit(image, fittedWidth, fittedHeight, 1));
                if (texture != null) { texture.close(); }
                texture = fitted;
                textureWidth = fittedWidth;
                textureHeight = fittedHeight;
            }
            return texture;
        }

        private void close() {
            if (texture != null) { texture.close(); }
            image.flush();
        }
    }
}
