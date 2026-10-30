package dev.minetex.document.client;

import dev.minetex.document.TectonicJob;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** An explicit, local compilation. Selecting a source never starts an executable. */
public final class DocumentCompileScreen extends Screen {
    private final Screen library;
    private final Path source;
    private final Object lifecycle = new Object();
    private ExecutorService executor;
    private Future<?> task;
    private volatile TectonicJob job;
    private volatile int generation;
    private volatile boolean closed;
    private boolean handingToReader;
    private boolean compiling;
    private String status = "Choose an existing local Tectonic executable, then Compile. Packages must already be cached.";
    private String diagnostic = "";
    private String enginePath;
    private EditBox engine;
    private Button compile;
    private Button cancel;
    private Button copyLog;

    public DocumentCompileScreen(Screen library, Path source) {
        super(Component.literal("Compile local TeX"));
        this.library = library;
        this.source = source.toAbsolutePath().normalize();
    }

    public Path sourceFile() { return source; }
    public String statusText() { return status; }
    public String diagnosticText() { return diagnostic; }
    public boolean isCompiling() { return compiling; }

    private Path settingsFile() { return minecraft.gameDirectory.toPath().resolve("minetex/tectonic.properties"); }
    private Path outputBase() { return minecraft.gameDirectory.toPath().resolve("minetex/compiled").toAbsolutePath(); }

    @Override
    protected void init() {
        closed = false;
        handingToReader = false;
        if (executor == null || executor.isShutdown()) {
            executor = Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "MineTeX local TeX compiler");
                thread.setDaemon(true);
                return thread;
            });
        }
        if (enginePath == null) {
            Properties settings = new Properties();
            if (Files.isRegularFile(settingsFile())) {
                try (InputStream input = Files.newInputStream(settingsFile())) { settings.load(input); }
                catch (IOException | IllegalArgumentException exception) { status = "Cannot read saved engine path. Enter the local executable path below."; }
            }
            enginePath = settings.getProperty("executable", "");
        }
        addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose()).bounds(8, 8, 54, 20).build());
        engine = addRenderableWidget(new EditBox(font, 16, 108, width - 32, 20,
                Component.literal("Tectonic executable path")));
        engine.setMaxLength(4096);
        engine.setValue(enginePath);
        engine.setResponder(value -> enginePath = value);
        compile = addRenderableWidget(Button.builder(Component.literal("Compile"), b -> startCompile())
                .bounds(16, 136, 80, 20).build());
        cancel = addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> cancelCompilation())
                .bounds(104, 136, 72, 20).build());
        copyLog = addRenderableWidget(Button.builder(Component.literal("Copy log"), b ->
                minecraft.keyboardHandler.setClipboard(diagnostic.isEmpty() ? status : diagnostic))
                .bounds(width - 100, 136, 84, 20).build());
        updateButtons();
    }

    private void startCompile() {
        if (compiling) { return; }
        if (enginePath.isBlank()) {
            status = "Tectonic is missing. Enter an existing executable path. Install Tectonic and prepare its package cache outside Minecraft; MineTeX downloads nothing.";
            diagnostic = status;
            updateButtons();
            triggerImmediateNarration(false);
            return;
        }
        final Path executable;
        try { executable = Path.of(enginePath).toAbsolutePath().normalize(); }
        catch (RuntimeException exception) {
            status = "Invalid executable path. Enter the local Tectonic executable's file path.";
            diagnostic = status;
            updateButtons();
            return;
        }
        int revision = ++generation;
        TectonicJob previous = job;
        job = null;
        if (previous != null) { previous.close(); }
        compiling = true;
        status = "Compiling offline with cached packages... Cancel or Back stops this compilation.";
        diagnostic = "";
        updateButtons();
        task = executor.submit(() -> {
            TectonicJob current = null;
            try {
                Files.createDirectories(outputBase());
                current = new TectonicJob(executable, source, outputBase());
                synchronized (lifecycle) {
                    if (closed || revision != generation) { current.close(); return; }
                    job = current;
                }
                Properties settings = new Properties();
                settings.setProperty("executable", executable.toString());
                Files.createDirectories(settingsFile().getParent());
                try (OutputStream output = Files.newOutputStream(settingsFile())) {
                    settings.store(output, "MineTeX explicit local Tectonic executable");
                }
                Path pdf = current.compile();
                TectonicJob completed = current;
                String details = current.diagnostic();
                minecraft.execute(() -> {
                    if (closed || revision != generation) { completed.close(); return; }
                    compiling = false;
                    status = "Compilation finished. Original source and project assets are retained. Compile again to rebuild.";
                    diagnostic = details;
                    handingToReader = true;
                    // The reader releases output on every removal, including server-driven screen changes.
                    minecraft.setScreenAndShow(new DocumentReaderScreen(this, pdf, completed::close));
                });
            } catch (IOException | RuntimeException exception) {
                String details = current == null ? "" : current.diagnostic();
                if (current != null) { current.close(); }
                minecraft.execute(() -> {
                    if (closed || revision != generation) { return; }
                    compiling = false;
                    String message = exception.getMessage();
                    status = message == null ? "Compilation failed. Check the executable and cached packages; original source is retained." : message;
                    diagnostic = details.isEmpty() ? status : details;
                    updateButtons();
                    triggerImmediateNarration(false);
                });
            }
        });
    }

    private void cancelCompilation() {
        TectonicJob active;
        synchronized (lifecycle) {
            generation++;
            active = job;
            job = null;
        }
        if (task != null) { task.cancel(true); }
        if (active != null) { active.close(); }
        compiling = false;
        status = "Compilation cancelled. Original source and project assets are retained.";
        diagnostic = status;
        updateButtons();
        triggerImmediateNarration(false);
    }

    private void updateButtons() {
        if (compile == null) { return; }
        compile.active = !compiling;
        cancel.active = compiling;
        copyLog.active = !diagnostic.isEmpty();
        engine.setEditable(!compiling);
    }

    @Override
    public Component getNarrationMessage() {
        return Component.literal(title.getString() + ". Source " + source + ". " + status);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xff20252b);
        graphics.centeredText(font, title, width / 2, 36, 0xffffffff);
        graphics.text(font, font.plainSubstrByWidth("Source: " + source.getFileName(), width - 32), 16, 56, 0xffc3cbd5);
        graphics.text(font, font.plainSubstrByWidth("Project: " + source.getParent(), width - 32), 16, 70, 0xffc3cbd5);
        graphics.text(font, "Tectonic executable (local path):", 16, 94, 0xffffffff);
        graphics.enableScissor(12, 162, width - 12, height - 8);
        graphics.textWithWordWrap(font, Component.literal(status), 16, 166, width - 32, 0xfff2dfaa);
        int statusHeight = font.split(Component.literal(status), width - 32).size() * font.lineHeight;
        String detail = diagnostic.startsWith(status) ? diagnostic.substring(status.length()).stripLeading() : diagnostic;
        if (!detail.isEmpty()) {
            String excerpt = detail.substring(0, Math.min(1500, detail.length())).replaceAll("[\\p{Cntrl}&&[^\\n]]", " ");
            graphics.textWithWordWrap(font, Component.literal(excerpt), 16, 166 + Math.max(32, statusHeight), width - 32, 0xffc3cbd5);
        }
        graphics.disableScissor();
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void removed() {
        if (engine != null) { enginePath = engine.getValue(); }
        if (!handingToReader) {
            TectonicJob active;
            synchronized (lifecycle) {
                closed = true;
                generation++;
                active = job;
                job = null;
            }
            if (task != null) { task.cancel(true); }
            if (active != null) { active.close(); }
            compiling = false;
        }
        if (executor != null) { executor.shutdownNow(); }
    }

    @Override
    public void onClose() { DocumentNavigation.back(library); }
}
