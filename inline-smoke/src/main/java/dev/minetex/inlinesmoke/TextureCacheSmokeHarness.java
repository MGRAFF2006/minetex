package dev.minetex.inlinesmoke;

import dev.minetex.client.FormulaGlyphs;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.NarratorStatus;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;

/** Repeated real book extraction must not grow vanilla's texture-keyed render-type caches. */
public final class TextureCacheSmokeHarness {
    private static final String MINECRAFT = System.getProperty("minetex.fixture.minecraft");
    private static final Set<Identifier> TEXTURES = new HashSet<>();
    private static final Set<FontDescription> FONTS = new HashSet<>();
    private static boolean started;
    private static int phase;
    private static int frames;
    private static int sessions;
    private static long deadline;
    private static FontDescription previous;

    private TextureCacheSmokeHarness() {}

    public static boolean enabled() {
        return "1".equals(System.getenv("MINETEX_INLINE_TEXTURE_STRESS"));
    }

    public static void registered(Identifier id) {
        if (enabled() && id.getNamespace().equals("minetex")
                && (id.getPath().startsWith("book-formula/") || id.getPath().startsWith("book-texture/"))) {
            TEXTURES.add(id);
        }
    }

    public static void tick(Minecraft minecraft) {
        if (started || !minecraft.isGameLoadFinished() || minecraft.gui.overlay() != null) { return; }
        var screen = minecraft.gui.screen();
        require(screen == null || !screen.getClass().getSimpleName().equals("LoadingErrorScreen"), "no loader error screen");
        if (!(screen instanceof TitleScreen)) { return; }
        require(minecraft.gameDirectory.toPath().toAbsolutePath().normalize().toString().contains("inline-smoke-" + MINECRAFT),
                "isolated game directory");
        require(net.minecraft.SharedConstants.getCurrentVersion().id().equals(MINECRAFT), "exact game version");
        minecraft.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
        minecraft.options.narrator().set(NarratorStatus.OFF);
        started = true;
        deadline = System.nanoTime() + 180_000_000_000L;
        System.out.println("MINETEX_TEXTURE_CACHE reached natural TitleScreen");
    }

    public static void frame(Minecraft minecraft) {
        if (!started || phase == 5) { return; }
        require(System.nanoTime() < deadline, "stress run completes before deadline");
        if (++frames < 6 || minecraft.gui.overlay() != null) { return; }
        frames = 0;
        switch (phase) {
            case 0 -> {
                minecraft.gui.setScreen(new BookViewScreen(new BookViewScreen.BookAccess(
                        List.of(Component.literal("Repeated book \\(x^2\\)")))));
                phase = 1;
            }
            case 1 -> {
                // The actual BookViewScreen has rendered for six frames before this lookup.
                require(FormulaGlyphs.bookCount() == 1 && !TEXTURES.isEmpty(), "actual book extraction baked its formula");
                var font = FormulaGlyphs.registerBook("x^2").orElseThrow();
                require(FONTS.add(font), "each reopened book receives a fresh font identity");
                require(previous == null || FormulaGlyphs.source(previous) == null, "closed book font stays invalid");
                previous = font;
                minecraft.gui.setScreen(new TitleScreen());
                phase = 2;
            }
            case 2 -> {
                require(FormulaGlyphs.bookCount() == 0 && FormulaGlyphs.retiredBookCount() == 0,
                        "completed frames drained closed book entries");
                require(FormulaGlyphs.source(previous) == null, "retired font lookup cannot alias a reused texture slot");
                if (++sessions < 128) { phase = 0; return; }
                System.out.println("MINETEX_TEXTURE_CACHE sessions=" + sessions + "; unique-texture-keys=" + TEXTURES.size());
                require(TEXTURES.size() <= 64, "128 close/reopen sessions use at most 64 native render-type texture keys; actual=" + TEXTURES.size());
                // These entries are deliberately never baked. Retirement must return their slots too.
                for (int i = 0; i < 64; i++) {
                    require(FormulaGlyphs.registerBook("x+" + i).isPresent(), "unbaked entries can fill the book budget");
                }
                FormulaGlyphs.clearBooks();
                require(FormulaGlyphs.retiredBookCount() == 64, "all unbaked entries await completed-frame retirement");
                require(FormulaGlyphs.registerBook("y").isEmpty(), "retired entries keep their slots reserved");
                phase = 3;
            }
            case 3 -> {
                require(FormulaGlyphs.retiredBookCount() == 0 && FormulaGlyphs.bookBytes() == 0, "unbaked entries drained");
                require(FormulaGlyphs.registerBook("y").isPresent(), "unbaked texture slots are reusable after retirement");
                FormulaGlyphs.clearBooks();
                phase = 4;
            }
            case 4 -> {
                require(FormulaGlyphs.retiredBookCount() == 0, "final entry drained");
                Path screenshot = Path.of(System.getProperty("minetex.inlineSmoke.screenshot")).toAbsolutePath();
                Path report = screenshot.resolveSibling(screenshot.getFileName() + ".texture-cache.json");
                try {
                    Files.createDirectories(report.getParent());
                    Files.writeString(report, "{\"sessions\":128,\"fresh_fonts\":" + FONTS.size()
                            + ",\"unique_texture_keys\":" + TEXTURES.size() + ",\"unbaked_retirement\":\"passed\"}\n");
                    Files.writeString(report.resolveSibling(report.getFileName() + ".passed"), "PASS\n");
                } catch (IOException error) { throw new IllegalStateException("Cannot write texture-cache proof", error); }
                phase = 5;
                System.out.println("MINETEX_TEXTURE_CACHE PASS " + report);
                minecraft.execute(minecraft::stop);
            }
            default -> throw new IllegalStateException("Unknown texture-cache phase");
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) { throw new IllegalStateException("MINETEX_TEXTURE_CACHE FAIL: " + message); }
    }
}
