package dev.minetex.document;

/** Fixed-size protocol bounds shared by the client and the isolated parser. */
final class PdfProtocol {
    static final int MAGIC = 0x4d545850;
    static final long MAX_FILE_BYTES = 64L * 1024 * 1024;
    static final int MAX_PAGES = 2000;
    static final int MAX_WIDTH = 2048;
    static final int MAX_HEIGHT = 3072;
    static final int MAX_PIXELS = MAX_WIDTH * MAX_HEIGHT;
    static final int RENDER = 1;
    static final int OK = 1;
    static final int ERROR = 0;

    private PdfProtocol() {}
}
