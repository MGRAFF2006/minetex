package dev.minetex.document.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Local files are opened only after a player selects one. Nothing comes from a server. */
public class DocumentLibraryScreen extends Screen {
    private final Screen origin;
    private List<Path> documents = List.of();
    private int offset;
    private int generation;
    private String status = "Loading local document library...";

    public DocumentLibraryScreen(Screen origin) {
        super(Component.literal("MineTeX document library"));
        this.origin = origin;
    }

    public Path libraryFolder() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("minetex/documents").toAbsolutePath();
    }

    @Override
    protected void init() {
        layout();
        refresh();
    }

    private int visibleRows() { return Math.max(1, (height - 140) / 24); }

    private void layout() {
        clearWidgets();
        addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose()).bounds(8, 8, 54, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Refresh"), b -> refresh()).bounds(width - 80, 8, 72, 20).build());
        int rows = visibleRows();
        for (int index = offset; index < Math.min(documents.size(), offset + rows); index++) {
            Path path = documents.get(index);
            String label = font.plainSubstrByWidth(libraryFolder().relativize(path).toString(), width - 40);
            addRenderableWidget(Button.builder(Component.literal(label), b -> select(path))
                    .bounds(16, 86 + (index - offset) * 24, width - 32, 20).build());
        }
        Button previous = addRenderableWidget(Button.builder(Component.literal("Previous"), b -> {
            offset = Math.max(0, offset - rows); layout();
        }).bounds(16, height - 28, 80, 20).build());
        previous.active = offset > 0;
        Button next = addRenderableWidget(Button.builder(Component.literal("Next"), b -> {
            offset += rows; layout();
        }).bounds(width - 96, height - 28, 80, 20).build());
        next.active = offset + rows < documents.size();
    }

    public void refresh() {
        int request = ++generation;
        status = "Loading local document library...";
        CompletableFuture.supplyAsync(() -> {
            try {
                Path directory = libraryFolder();
                Files.createDirectories(directory);
                try (Stream<Path> paths = Files.walk(directory, 3)) {
                    return paths.filter(Files::isRegularFile)
                            .filter(DocumentLibraryScreen::supportedFile)
                            .limit(1001).sorted(Comparator.comparing(p -> p.getFileName().toString())).toList();
                }
            } catch (IOException exception) {
                throw new java.io.UncheckedIOException(exception);
            }
        }).whenComplete((files, error) -> minecraft.execute(() -> {
            if (request != generation || minecraft.gui.screen() != this) { return; }
            documents = error == null ? files.subList(0, Math.min(1000, files.size())) : List.of();
            offset = Math.min(offset, Math.max(0, documents.size() - visibleRows()));
            status = error != null ? "Cannot read folder. Check its permissions, then Refresh."
                    : documents.isEmpty() ? "No documents yet. Add a PDF or TeX project here, then Refresh."
                    : files.size() > 1000 ? "Showing first 1000 documents. Select a PDF or TeX source."
                    : "Select a PDF to read or a TeX source to compile. You can also drop one here.";
            layout();
            triggerImmediateNarration(false);
        }));
    }

    private static boolean supportedFile(Path path) {
        if (path.getFileName() == null) { return false; }
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".pdf") || name.endsWith(".tex");
    }

    public void select(Path file) {
        if (file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".tex")) {
            minecraft.setScreenAndShow(new DocumentCompileScreen(this, file));
        } else {
            minecraft.setScreenAndShow(new DocumentReaderScreen(this, file));
        }
    }

    @Override
    public void onFilesDrop(List<Path> paths) {
        if (paths.size() == 1) {
            Path file = paths.getFirst();
            if (Files.isRegularFile(file) && supportedFile(file)) {
                select(file);
                return;
            }
        }
        status = "Drop one local PDF or .tex source file.";
        triggerImmediateNarration(false);
    }

    public String statusText() { return status; }

    @Override
    public Component getNarrationMessage() { return Component.literal(title.getString() + ". " + status); }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xff20252b);
        graphics.centeredText(font, title, width / 2, 36, 0xffffffff);
        graphics.text(font, "Local document folder:", 16, 52, 0xffc3cbd5);
        graphics.text(font, font.plainSubstrByWidth(libraryFolder().toString(), width - 32), 16, 64, 0xffc3cbd5);
        graphics.textWithWordWrap(font, Component.literal(status), 16, height - 52, width - 32, 0xfff2dfaa);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void removed() { generation++; }

    @Override
    public void onClose() { DocumentNavigation.back(origin); }
}
