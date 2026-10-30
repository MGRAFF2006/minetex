package dev.minetex.smoke;

import dev.minetex.client.FormulaGlyphs;
import dev.minetex.smoke.mixin.ChatAccessor;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.NarratorStatus;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MessageSignature;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2f;

/** Automated, isolated-client fixture. Included only in smoke runs. */
public final class SmokeHarness {
    private static final List<Component> FIXTURES = List.of(
            Component.literal("Plain text stays plain. Prices: $5 and $10."),
            Component.literal("Euler: \\(e^{i\\pi}+1=0\\)"),
            Component.literal("Fraction \\(\\frac{1}{2}\\) and root $$\\sqrt{2}$$ inline."),
            Component.literal("Series: \\(\\sum_{n=1}^{\\infty}\\frac{1}{n^2}=\\frac{\\pi^2}{6}\\)"),
            Component.literal("Invalid stays raw: \\(\\badcommand{x}\\); unfinished \\(x+1"),
            Component.literal("Styled and clickable: \\(a^2+b^2=c^2\\)")
                    .withStyle(Style.EMPTY.withColor(ChatFormatting.AQUA)
                            .withClickEvent(new ClickEvent.SuggestCommand("/say original"))
                            .withHoverEvent(new HoverEvent.ShowText(Component.literal("Original hover text")))),
            Component.literal("Wrapping keeps this equation whole: \\(\\frac{x+1}{\\sqrt{x^2+1}}\\) "
                    + "with enough surrounding words to exercise vanilla chat wrapping.\n"
                    + "A second line: \\(\\alpha+\\beta=\\gamma\\)."));
    private static final List<String> ORIGINAL_TEXT = FIXTURES.stream().map(Component::getString).toList();
    private static final Component SIGNED = Component.literal("Signed source retained: \\(x^2\\)");
    private static final MessageSignature SIGNATURE = new MessageSignature(new byte[256]);
    private static final byte[] SIGNATURE_BYTES = SIGNATURE.bytes().clone();
    private static List<GuiMessage> stored = List.of();
    private static boolean started;
    private static boolean capturing;
    private static int frames;
    private static int plainRowSeparation;

    private SmokeHarness() {}

    public static void tick(Minecraft minecraft) {
        if (started || !minecraft.isGameLoadFinished() || SmokePlatform.hasOverlay(minecraft)) {
            return;
        }
        var screen = SmokePlatform.screen(minecraft);
        require(screen == null || !screen.getClass().getSimpleName().equals("LoadingErrorScreen"),
                "mod loading must not end on an error screen");
        if (!(screen instanceof TitleScreen)) {
            return;
        }
        log("reached natural TitleScreen");
        started = true;
        minecraft.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
        minecraft.options.narrator().set(NarratorStatus.OFF);
        minecraft.options.guiScale().set(2);
        minecraft.resizeGui();
        minecraft.options.chatWidth().set(1.0);
        minecraft.options.chatScale().set(1.0);
        minecraft.options.chatHeightUnfocused().set(1.0);
        minecraft.options.chatOpacity().set(1.0);
        minecraft.options.chatLineSpacing().set(0.0);
        minecraft.options.textBackgroundOpacity().set(0.7);
        minecraft.setScreenAndShow(new SmokeScreen());
        plainRowSeparation = checkPlainRows(minecraft);
        populate(minecraft);
        checkStoredAndSplitLines(minecraft);
        log("initialized real chat fixtures");
    }

    public static void frame(Minecraft minecraft) {
        if (!started || capturing) {
            return;
        }
        frames++;
        if (frames == 20) {
            checkGpuTextures(minecraft);
            checkActualRowBounds(minecraft);
            minecraft.options.chatWidth().set(0.25);
            minecraft.options.guiScale().set(3);
            minecraft.resizeGui();
            chat(minecraft).rescaleChat();
            checkStoredAndSplitLines(minecraft);
            checkActualRowBounds(minecraft);
            log("preserved source and formulas through narrow chat and GUI rescale");
        } else if (frames == 40) {
            minecraft.options.chatWidth().set(1.0);
            minecraft.options.guiScale().set(2);
            minecraft.resizeGui();
            chat(minecraft).rescaleChat();
            checkStoredAndSplitLines(minecraft);
            checkActualRowBounds(minecraft);
        } else if (frames == 60) {
            List<FontDescription> oldFonts = formulaFonts(access(minecraft).minetexSmoke$lines().stream()
                    .map(GuiMessage.Line::content).toList());
            chat(minecraft).clearMessages(false);
            require(access(minecraft).minetexSmoke$messages().isEmpty(), "clear removes raw message records");
            require(access(minecraft).minetexSmoke$lines().isEmpty(), "clear removes rendered chat lines");
            require(oldFonts.stream().allMatch(font -> FormulaGlyphs.source(font) == null),
                    "clear releases formula registry entries");
            require(checkPlainRows(minecraft) == plainRowSeparation,
                    "clearing formulas restores original plain-chat row spacing");
            populate(minecraft);
            checkStoredAndSplitLines(minecraft);
            log("cleared chat, released formula fonts and rendered fresh messages");
        } else if (frames == 100) {
            checkGpuTextures(minecraft);
            checkActualRowBounds(minecraft);
            capture(minecraft);
        }
    }

    private static void populate(Minecraft minecraft) {
        chat(minecraft).clearMessages(false);
        FIXTURES.forEach(chat(minecraft)::addClientSystemMessage);
        chat(minecraft).addPlayerMessage(SIGNED, SIGNATURE, GuiMessageTag.chatNotSecure());
        stored = List.copyOf(access(minecraft).minetexSmoke$messages());
    }

    private static void checkStoredAndSplitLines(Minecraft minecraft) {
        List<GuiMessage> current = access(minecraft).minetexSmoke$messages();
        require(current.equals(stored), "resplitting does not replace stored records");
        require(current.size() == FIXTURES.size() + 1, "all fixture messages are stored");
        for (int index = 0; index < FIXTURES.size(); index++) {
            Component original = FIXTURES.get(index);
            String originalText = ORIGINAL_TEXT.get(index);
            require(current.stream().anyMatch(message -> message.content() == original
                            && message.content().getString().equals(originalText)),
                    "raw component retained: " + originalText);
        }
        GuiMessage signed = current.stream().filter(message -> message.content() == SIGNED).findFirst().orElseThrow();
        require(signed.signature() == SIGNATURE && Arrays.equals(SIGNATURE.bytes(), SIGNATURE_BYTES),
                "message signature and its bytes remain unchanged");
        require(signed.content().getString().equals("Signed source retained: \\(x^2\\)"),
                "signed content retains original delimiters");
        List<FontDescription> fonts = formulaFonts(current.stream()
                .flatMap(message -> message.splitLines(minecraft.font, 2000).stream()).toList());
        require(fonts.size() == 8, "actual GuiMessage.splitLines produces all eight equation glyphs");
        require(fonts.stream().allMatch(font -> FormulaGlyphs.source(font) != null),
                "all equation glyphs resolve to MineTeX sources");

        GuiMessage styled = current.stream().filter(message -> message.content() == FIXTURES.get(5))
                .findFirst().orElseThrow();
        Style expected = FIXTURES.get(5).getStyle();
        styled.splitLines(minecraft.font, 2000).forEach(line -> line.accept((index, style, codepoint) -> {
            if (isFormula(style)) {
                require(expected.getColor().equals(style.getColor()), "formula retains chat color");
                require(expected.getClickEvent().equals(style.getClickEvent()), "formula retains click metadata");
                require(expected.getHoverEvent().equals(style.getHoverEvent()), "formula retains hover metadata");
            }
            return true;
        }));
        GuiMessage wrapping = current.stream().filter(message -> message.content() == FIXTURES.get(6))
                .findFirst().orElseThrow();
        List<FormattedCharSequence> narrow = wrapping.splitLines(minecraft.font, 100);
        List<FormattedCharSequence> wide = wrapping.splitLines(minecraft.font, 2000);
        require(narrow.size() > wide.size(), "vanilla wraps surrounding text at narrow widths");
        require(formulaFonts(narrow).size() == 2 && formulaFonts(wide).size() == 2,
                "wrapping keeps both formulas intact");
        GuiMessage invalid = current.stream().filter(message -> message.content() == FIXTURES.get(4))
                .findFirst().orElseThrow();
        require(plain(invalid.splitLines(minecraft.font, 2000)).equals(ORIGINAL_TEXT.get(4)),
                "invalid and unfinished math retain exact original text");
        GuiMessage currency = current.stream().filter(message -> message.content() == FIXTURES.getFirst())
                .findFirst().orElseThrow();
        require(plain(currency.splitLines(minecraft.font, 2000)).equals(ORIGINAL_TEXT.getFirst()),
                "single-dollar currency remains ordinary text");
    }

    /** Calls the real private draw extractor, which calculates spacing separately from pagination. */
    private static void checkActualRowBounds(Minecraft minecraft) {
        List<RecordedLine> rows = recordRows(minecraft);
        require(rows.size() >= 2 && rows.stream().anyMatch(RecordedLine::formula),
                "draw-layout regression includes adjacent visible rows and equation glyphs");
        for (int index = 1; index < rows.size(); index++) {
            RecordedLine upper = rows.get(index - 1);
            RecordedLine lower = rows.get(index);
            int separation = lower.y() - upper.y();
            require(separation >= 17,
                    "actual chat extractor reserves equation height plus shadow; row gap=" + separation);
            require(upper.bounds().bottom() <= lower.bounds().top(),
                    "actual prepared glyph bounds do not overlap between chat rows: "
                            + upper.bounds() + " vs " + lower.bounds());
        }
    }

    private static int checkPlainRows(Minecraft minecraft) {
        chat(minecraft).clearMessages(false);
        chat(minecraft).addClientSystemMessage(Component.literal("Plain spacing baseline one"));
        chat(minecraft).addClientSystemMessage(Component.literal("Plain spacing baseline two"));
        List<RecordedLine> rows = recordRows(minecraft);
        require(rows.size() == 2, "plain spacing baseline has two visible rows");
        require(rows.stream().noneMatch(RecordedLine::formula), "plain spacing baseline has no equations");
        return rows.get(1).y() - rows.getFirst().y();
    }

    private static List<RecordedLine> recordRows(Minecraft minecraft) {
        RecordingChatGraphics graphics = new RecordingChatGraphics(minecraft);
        SmokePlatform.extractChat(minecraft, graphics);
        graphics.rows.sort(Comparator.comparingInt(RecordedLine::y));
        return graphics.rows;
    }

    private record RecordedLine(int y, ScreenRectangle bounds, boolean formula) {}

    private static final class RecordingChatGraphics implements ChatComponent.ChatGraphicsAccess {
        private final Minecraft minecraft;
        private final Matrix3x2f pose = new Matrix3x2f();
        private final List<RecordedLine> rows = new ArrayList<>();

        private RecordingChatGraphics(Minecraft minecraft) {
            this.minecraft = minecraft;
        }

        @Override
        public void updatePose(Consumer<Matrix3x2f> update) {
            update.accept(pose);
        }

        @Override
        public void fill(int left, int top, int right, int bottom, int color) {}

        @Override
        public boolean handleMessage(int y, float opacity, FormattedCharSequence message) {
            ScreenRectangle bounds = minecraft.font.prepareText(message, 0, y, 0xffffffff,
                    true, false, 0).bounds().transformAxisAligned(pose);
            rows.add(new RecordedLine(y, bounds, !formulaFonts(List.of(message)).isEmpty()));
            return false;
        }

        @Override
        public void handleTag(int left, int top, int right, int bottom, float opacity, GuiMessageTag tag) {}

        @Override
        public void handleTagIcon(int x, int y, boolean hovered, GuiMessageTag tag, GuiMessageTag.Icon icon) {}
    }

    private static void checkGpuTextures(Minecraft minecraft) {
        List<FontDescription> fonts = formulaFonts(access(minecraft).minetexSmoke$lines().stream()
                .map(GuiMessage.Line::content).toList());
        long uploaded = fonts.stream().map(font -> ((FontDescription.Resource) font).id())
                .distinct().filter(id -> minecraft.getTextureManager().getTexture(id) instanceof DynamicTexture).count();
        require(uploaded >= 4, "actual chat rendering uploads multiple formula textures to the GPU");
    }

    private static void capture(Minecraft minecraft) {
        capturing = true;
        Path screenshot = Path.of(System.getProperty("minetex.smoke.screenshot", "build/smoke/chat.png"))
                .toAbsolutePath();
        Screenshot.takeScreenshot(SmokePlatform.renderTarget(minecraft), image -> {
            try (image) {
                Files.createDirectories(screenshot.getParent());
                image.writeToFile(screenshot);
                Files.writeString(screenshot.resolveSibling(screenshot.getFileName() + ".passed"),
                        "PASS Minecraft " + net.minecraft.SharedConstants.getCurrentVersion().id()
                        + ": real chat rendering, raw/signature preservation, "
                        + "invalid fallback, currency, style metadata, wrapping, actual draw-row glyph bounds, "
                        + "GUI rescale, clear/repopulate and spacing reset, "
                        + "GPU texture upload. Screenshot: " + screenshot + "\n");
                log("PASS screenshot=" + screenshot);
                minecraft.execute(minecraft::stop);
            } catch (IOException exception) {
                throw new IllegalStateException("Cannot save smoke evidence to " + screenshot, exception);
            }
        });
    }

    private static List<FontDescription> formulaFonts(List<FormattedCharSequence> lines) {
        List<FontDescription> result = new ArrayList<>();
        for (FormattedCharSequence line : lines) {
            line.accept((index, style, codepoint) -> {
                if (isFormula(style)) {
                    require(codepoint == 0xfffc, "equation uses its reserved display glyph");
                    result.add(style.getFont());
                }
                return true;
            });
        }
        return result;
    }

    private static boolean isFormula(Style style) {
        return style.getFont() instanceof FontDescription.Resource resource
                && resource.id().getNamespace().equals("minetex");
    }

    private static String plain(List<FormattedCharSequence> lines) {
        StringBuilder result = new StringBuilder();
        lines.forEach(line -> line.accept((index, style, codepoint) -> {
            result.appendCodePoint(codepoint);
            return true;
        }));
        return result.toString();
    }

    private static ChatComponent chat(Minecraft minecraft) {
        return SmokePlatform.chat(minecraft);
    }

    private static ChatAccessor access(Minecraft minecraft) {
        return (ChatAccessor) chat(minecraft);
    }

    private static void require(boolean condition, String description) {
        if (!condition) {
            throw new IllegalStateException("MINETEX_SMOKE FAIL: " + description);
        }
    }

    private static void log(String message) {
        System.out.println("MINETEX_SMOKE " + message);
    }
}
