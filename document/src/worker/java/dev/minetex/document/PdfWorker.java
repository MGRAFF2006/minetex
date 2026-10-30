package dev.minetex.document;

import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.RandomAccessReadBufferedFile;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;

/** Parser entrypoint: launched in its own bounded-heap, killable JVM, never in Minecraft. */
public final class PdfWorker {
    private PdfWorker() {}

    public static void main(String[] arguments) throws IOException {
        DataInputStream input = new DataInputStream(new BufferedInputStream(System.in));
        DataOutputStream output = new DataOutputStream(new BufferedOutputStream(System.out));
        output.writeInt(PdfProtocol.MAGIC);
        try {
            if (arguments.length != 1) { throw new IOException("Select one local PDF file."); }
            Path file = Paths.get(arguments[0]);
            if (!Files.isRegularFile(file) || Files.size(file) < 1
                    || Files.size(file) > PdfProtocol.MAX_FILE_BYTES) {
                throw new IOException("PDF must be a non-empty local file of at most 64 MiB.");
            }
            try (PDDocument document = Loader.loadPDF(new RandomAccessReadBufferedFile(file.toFile()))) {
                int count = document.getNumberOfPages();
                if (count < 1 || count > PdfProtocol.MAX_PAGES) {
                    throw new IOException("PDF must contain between 1 and 2000 pages.");
                }
                for (PDPage page : document.getPages()) { validatePage(page); }
                output.writeInt(PdfProtocol.OK);
                output.writeInt(count);
                output.flush();
                while (true) {
                    int command;
                    try { command = input.readInt(); }
                    catch (EOFException exception) { return; }
                    if (command != PdfProtocol.RENDER) { throw new IOException("Unknown PDF reader request."); }
                    int pageIndex = input.readInt();
                    int maxWidth = input.readInt();
                    int maxHeight = input.readInt();
                    if (pageIndex < 0 || pageIndex >= count || maxWidth < 1 || maxHeight < 1
                            || maxWidth > PdfProtocol.MAX_WIDTH || maxHeight > PdfProtocol.MAX_HEIGHT) {
                        throw new IOException("Page request exceeds the reader's bounds.");
                    }
                    renderPage(document, pageIndex, maxWidth, maxHeight, output);
                }
            }
        } catch (IOException | RuntimeException exception) {
            output.writeInt(PdfProtocol.ERROR);
            String detail = exception.getMessage();
            if (detail == null || detail.isEmpty()) { detail = exception.getClass().getSimpleName(); }
            detail = detail.replace('\n', ' ').replace('\r', ' ');
            output.writeUTF("Cannot read PDF: " + detail.substring(0, Math.min(detail.length(), 512)));
            output.flush();
        }
    }

    private static void renderPage(PDDocument document, int pageIndex, int maxWidth,
            int maxHeight, DataOutputStream output) throws IOException {
        PDFRenderer renderer = new PDFRenderer(document);
        renderer.setSubsamplingAllowed(true);
        PDPage page = document.getPage(pageIndex);
        PDRectangle crop = page.getCropBox();
        boolean sideways = page.getRotation() == 90 || page.getRotation() == 270;
        double width = sideways ? crop.getHeight() : crop.getWidth();
        double height = sideways ? crop.getWidth() : crop.getHeight();
        float scale = (float) Math.min(maxWidth / width, maxHeight / height);
        BufferedImage image = renderer.renderImage(pageIndex, scale, ImageType.RGB);
        try {
            if (image.getWidth() > maxWidth || image.getHeight() > maxHeight
                    || (long) image.getWidth() * image.getHeight() > PdfProtocol.MAX_PIXELS) {
                throw new IOException("PDF page produced an oversized raster.");
            }
            output.writeInt(PdfProtocol.OK);
            output.writeInt(image.getWidth());
            output.writeInt(image.getHeight());
            int[] row = new int[image.getWidth()];
            for (int y = 0; y < image.getHeight(); y++) {
                image.getRGB(0, y, row.length, 1, row, 0, row.length);
                for (int color : row) { output.writeInt(color); }
            }
            output.flush();
        } finally {
            image.flush();
        }
    }

    private static void validatePage(PDPage page) throws IOException {
        PDRectangle crop = page.getCropBox();
        float width = crop.getWidth();
        float height = crop.getHeight();
        float unit = page.getUserUnit();
        if (!Float.isFinite(width) || !Float.isFinite(height) || !Float.isFinite(unit)
                || width < 1 || height < 1 || unit <= 0
                || width * (double) unit > 20_000 || height * (double) unit > 20_000) {
            throw new IOException("PDF page dimensions exceed the reader's limit (20,000 points).");
        }
    }
}
