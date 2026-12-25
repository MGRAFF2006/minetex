package dev.minetex.inlinesmoke;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.minetex.client.FormulaGlyphs;
import dev.minetex.client.FormulaText;
import dev.minetex.document.client.DocumentLibraryScreen;
import dev.minetex.inlinesmoke.mixin.BookEditAccessor;
import dev.minetex.inlinesmoke.mixin.BookViewAccessor;
import dev.minetex.inlinesmoke.mixin.ChatAccessor;
import dev.minetex.inlinesmoke.mixin.TextStateAccessor;
import dev.minetex.smoke.api.FixtureApi;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.NarratorStatus;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.TextAlignment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import net.minecraft.client.gui.screens.inventory.BookSignScreen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.gui.screens.inventory.LecternScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WritableBookContent;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2f;

/** Isolated real-client fixture. Server mutations only prepare data; UI actions use vanilla handlers. */
public final class InlineBookSmokeHarness {
    private static final String MINECRAFT = System.getProperty("minetex.fixture.minecraft");
    private static final Component PLAIN = Component.literal("Plain book first row\nPlain book second row\nUnicode: ä ö ü ß");
    private static final Style LINK = Style.EMPTY.withColor(0x1850a0)
            .withClickEvent(new ClickEvent.ChangePage(2))
            .withHoverEvent(new HoverEvent.ShowText(Component.literal("Formula link: page two")));
    private static final Component MIXED = Component.literal("Mixed source stays raw\n")
            .append(Component.literal("\\(\\frac{a}{b}\\)").setStyle(LINK))
            .append(Component.literal(" and normal text\n\\(x^2+y^2=z^2\\)\nAfter both formulas"));
    private static final Component SECOND = Component.literal("Second raw page\n\\(\\sqrt{2}\\)\nEnd of second page");
    private static final Component INVALID = Component.literal("Malformed \\(\\frac{a}{\\)\nUnfinished \\(x^2\nCurrency $5 stays raw");
    private static final Component UNSUPPORTED = Component.literal("Unsupported \\(\\input{bad}\\)\nCurrency $5 stays raw");
    private static final Component WRAPPED = Component.literal(("Surrounding words \\(x^2\\) more words ").repeat(3));
    private static final Component OVERFLOW = Component.literal(String.join("\n", java.util.Collections.nCopies(14, "\\(x^2\\)")));
    private static final Component OVERSIZED = Component.literal("Oversized \\(" + "x".repeat(513) + "\\)");
    private static final Component OVERWIDE = Component.literal("Overwide \\(" + "x+".repeat(24) + "x\\)");
    private static final Component REPLACEMENT = Component.literal("Server replacement\n\\(\\int_0^1 x\\,dx\\)\nReplacement source remains raw");
    private static final String EDIT_SOURCE = "Editable \\(x^2\\) source\nRaw line";
    private static final Component NATIVE_OVERHANG = Component.literal("Editable \\(x^2\\) source\nSecond raw line edited");
    private static boolean started;
    private static boolean initializing;
    private static boolean stepping;
    private static boolean capturing;
    private static int stage;
    private static int frames;
    private static long deadline;
    private static Path evidence;
    private static BookViewScreen book;
    private static BookEditScreen editor;
    private static BlockPos lecternPos;
    private static CompletableFuture<?> serverWork;
    private static CompletableFuture<Void> reload;
    private static String captureName;
    private static int captureNext;
    private static int captureFrames;
    private static List<GlyphBox> captureGlyphs = List.of();
    private static int plainChatSpacing;

    private InlineBookSmokeHarness() {}

    public static void tick(Minecraft minecraft) {
        if (started || initializing || !minecraft.isGameLoadFinished() || minecraft.gui.overlay() != null) { return; }
        Screen screen = minecraft.gui.screen();
        require(screen == null || !screen.getClass().getSimpleName().equals("LoadingErrorScreen"), "no loader error screen");
        if (!(screen instanceof TitleScreen)) { return; }
        initializing = true;
        require(minecraft.gameDirectory.toPath().toAbsolutePath().normalize().toString().contains("inline-smoke-" + MINECRAFT),
                "fixture uses its isolated game directory");
        require(net.minecraft.SharedConstants.getCurrentVersion().id().equals(MINECRAFT), "fixture runs exact Minecraft version");
        var graphicsDevice = RenderSystem.getDevice().getDeviceInfo();
        require(graphicsDevice.name().toLowerCase(java.util.Locale.ROOT).contains("llvmpipe"),
                "fixture uses installed software llvmpipe device: " + graphicsDevice.name());
        evidence = Path.of(System.getProperty("minetex.inlineSmoke.screenshot", "build/inline-smoke/" + MINECRAFT + "/client.png")).toAbsolutePath();
        try {
            Files.createDirectories(evidence.getParent());
            Files.writeString(evidence.resolveSibling(evidence.getFileName().toString().replace(".png", "-backend.txt")),
                    "backend=" + graphicsDevice.backendName() + "\ndevice=" + graphicsDevice.name()
                            + "\ndriver=" + graphicsDevice.driverInfo() + "\n");
        } catch (IOException error) { throw new IllegalStateException("Cannot record actual graphics backend", error); }
        log("graphics backend=" + graphicsDevice.backendName() + "; device=" + graphicsDevice.name()
                + "; driver=" + graphicsDevice.driverInfo());
        minecraft.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
        minecraft.options.narrator().set(NarratorStatus.OFF);
        minecraft.options.guiScale().set(2);
        minecraft.options.renderDistance().set(2);
        minecraft.options.simulationDistance().set(2);
        minecraft.resizeGui();
        rejectBlankInk();
        log("reached natural TitleScreen; creating isolated integrated test world");
        started = true;
        advance(0);
        minecraft.createWorldOpenFlows().createFreshLevel("inline-books-" + System.currentTimeMillis(),
                new LevelSettings("MineTeX inline fixture", GameType.CREATIVE,
                        new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT),
                new WorldOptions(8675309L, false, false), WorldPresets::createTestWorldDimensions, screen);
        initializing = false;
    }

    public static void frame(Minecraft minecraft) {
        if (!started || initializing || stepping) { return; }
        stepping = true;
        try { step(minecraft); }
        finally { stepping = false; }
    }

    private static void step(Minecraft minecraft) {
        if (capturing) {
            if (++captureFrames >= 6) { takeCapture(minecraft); }
            return;
        }
        if (stage == 99) { return; }
        require(System.nanoTime() < deadline, "stage " + stage + " completed before deadline; screen="
                + (minecraft.gui.screen() == null ? "none" : minecraft.gui.screen().getClass().getSimpleName()));
        if (++frames < 6 || minecraft.gui.overlay() != null) { return; }
        switch (stage) {
            case 0 -> {
                if (minecraft.player == null || minecraft.level == null || minecraft.gui.screen() != null) { return; }
                require(minecraft.getSingleplayerServer() != null, "actual integrated server is running");
                plainChatSpacing = chatRowGap(minecraft);
                serverWork = onServer(minecraft, () -> {
                    ServerPlayer player = serverPlayer(minecraft);
                    BlockPos pos = player.blockPosition().offset(1, 0, 0);
                    player.level().setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
                    player.level().setBlock(pos, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.HAS_BOOK, true), 3);
                    LecternBlockEntity lectern = (LecternBlockEntity) player.level().getBlockEntity(pos);
                    require(lectern != null, "server creates actual lectern block entity");
                    lectern.setBook(written(List.of(MIXED, SECOND)), player);
                    return pos;
                });
                advance(1);
            }
            case 1 -> {
                if (!serverWork.isDone()) { return; }
                lecternPos = (BlockPos) serverWork.join();
                open(minecraft, List.of(PLAIN));
                checkPlain(minecraft);
                capture("plain", 2, false);
            }
            case 2 -> {
                open(minecraft, List.of(MIXED, SECOND));
                checkMixed(minecraft, MIXED);
                capture("mixed", 41, true);
            }
            case 3 -> {
                checkFormulaHit(minecraft, book, true);
                require(access(book).minetexInlineSmoke$page() == 1, "actual formula click invokes ChangePage");
                checkMixed(minecraft, SECOND);
                capture("change-page", 4, true);
            }
            case 4 -> {
                clickPage(book, false);
                require(access(book).minetexInlineSmoke$page() == 0, "actual back page button changes page");
                clickPage(book, true);
                require(access(book).minetexInlineSmoke$page() == 1, "actual forward page button changes page");
                clickPage(book, false);
                minecraft.gui.hud.getChat().clearMessages(false);
                checkMixed(minecraft, MIXED);
                capture("chat-clear", 5, true);
            }
            case 5 -> {
                minecraft.options.forceUnicodeFont().set(true);
                minecraft.options.languageCode = "de_de";
                minecraft.getLanguageManager().setSelected("de_de");
                reload = minecraft.reloadResourcePacks();
                advance(6);
            }
            case 6 -> {
                if (!reload.isDone()) { return; }
                reload.join();
                require(minecraft.getLanguageManager().getSelected().equals("de_de"), "actual language reload completed");
                require(minecraft.options.forceUnicodeFont().get(), "alternate font option is enabled");
                checkMixed(minecraft, MIXED);
                checkFormulaHit(minecraft, book, false);
                capture("font-language-reload", 7, true);
            }
            case 7 -> {
                minecraft.options.guiScale().set(3);
                minecraft.resizeGui();
                checkMixed(minecraft, MIXED);
                checkFormulaHit(minecraft, book, false);
                capture("gui-scale", 8, true);
            }
            case 8 -> {
                minecraft.options.guiScale().set(2);
                minecraft.options.forceUnicodeFont().set(false);
                minecraft.resizeGui();
                open(minecraft, List.of(INVALID));
                checkRawFallback(minecraft, INVALID);
                capture("invalid-raw", 32, false);
            }
            case 9 -> {
                open(minecraft, List.of(WRAPPED));
                List<Row> rows = checkBounds(minecraft, book);
                require(rows.size() > 4 && rows.stream().anyMatch(row -> !row.glyphs().isEmpty()), "actual page wraps mixed content");
                require(access(book).minetexInlineSmoke$book().getPage(0) == WRAPPED, "wrapped source component is untouched");
                capture("wrapped", 10, true);
            }
            case 10 -> {
                open(minecraft, List.of(MIXED, SECOND));
                clickLabel(book, "MineTeX documents");
                require(minecraft.gui.screen() instanceof DocumentLibraryScreen, "existing book PDF entry opens real library");
                capture("pdf-entry", 11, false);
            }
            case 11 -> {
                minecraft.gui.screen().onClose();
                require(minecraft.gui.screen() == book, "PDF library Back restores exact book instance");
                checkMixed(minecraft, MIXED);
                capture("pdf-back", 12, true);
            }
            case 12 -> {
                book.onClose();
                serverWork = onServer(minecraft, () -> {
                    ItemStack stack = new ItemStack(Items.WRITABLE_BOOK);
                    stack.set(DataComponents.WRITABLE_BOOK_CONTENT,
                            new WritableBookContent(List.of(Filterable.passThrough(EDIT_SOURCE))));
                    serverPlayer(minecraft).setItemInHand(InteractionHand.MAIN_HAND, stack);
                    serverPlayer(minecraft).inventoryMenu.broadcastChanges();
                    return true;
                });
                advance(34);
            }
            case 13 -> {
                var field = ((BookEditAccessor) editor).minetexInlineSmoke$editor();
                require(field.keyPressed(FixtureApi.key(InputConstants.KEY_A, 'a', InputConstants.MOD_CONTROL)), "source editor handles Select All");
                require(field.keyPressed(FixtureApi.key(InputConstants.KEY_C, 'c', InputConstants.MOD_CONTROL)), "source editor handles Copy");
                require(minecraft.keyboardHandler.getClipboard().equals(EDIT_SOURCE), "copy obtains exact source rather than display glyphs");
                field.setValue(EDIT_SOURCE + " edited");
                require(((BookEditAccessor) editor).minetexInlineSmoke$pages().getFirst().equals(EDIT_SOURCE + " edited"),
                        "actual editor updates raw page source");
                clickLabel(editor, Component.translatable("gui.done").getString());
                require(minecraft.gui.screen() == null, "actual Done closes editor after sending raw save packet");
                serverWork = onServer(minecraft, () -> savedWritable(minecraft));
                advance(35);
            }
            case 14 -> {
                require(FormulaGlyphs.bookCount() == 0 && FormulaGlyphs.bookBytes() == 0 && FormulaGlyphs.retiredBookCount() == 0,
                        "book registry and retired resources drained after completed frame");
                for (int i = 0; i < 64; i++) {
                    require(FormulaGlyphs.registerBook("x+" + i).isPresent(), "book budget accepts formula " + i);
                }
                require(FormulaGlyphs.bookCount() == 64 && FormulaGlyphs.bookBytes() <= 8L * 1024 * 1024, "book registry obeys entry and byte bounds");
                require(FormulaGlyphs.registerBook("x+1000").isEmpty(), "65th distinct book formula falls back without eviction");
                Component exhausted = Component.literal("Budget fallback \\(x+1000\\)");
                openWithoutClose(minecraft, List.of(exhausted));
                checkRawFallback(minecraft, exhausted);
                capture("budget-raw", 15, false);
            }
            case 15 -> {
                book.onClose();
                advance(16);
            }
            case 16 -> {
                require(FormulaGlyphs.bookCount() == 0 && FormulaGlyphs.bookBytes() == 0 && FormulaGlyphs.retiredBookCount() == 0,
                        "close drains exhausted registry and retired GPU resources");
                open(minecraft, List.of(MIXED, SECOND));
                checkMixed(minecraft, MIXED);
                capture("reopened", 17, true);
            }
            case 17 -> {
                book.onClose();
                minecraft.gui.hud.getChat().clearMessages(false);
                minecraft.gui.hud.getChat().addClientSystemMessage(Component.literal("Plain chat first"));
                minecraft.gui.hud.getChat().addClientSystemMessage(Component.literal("Plain chat second"));
                require(!FormulaGlyphs.hasFormulas(), "book formulas do not activate chat spacing policy");
                require(minecraft.font.lineHeight == 9, "book rendering preserves normal font line height");
                require(chatRowGap(minecraft) == plainChatSpacing, "actual plain chat extractor preserves pre-book row spacing");
                advance(18);
            }
            case 18 -> {
                if (!(minecraft.level.getBlockEntity(lecternPos) instanceof LecternBlockEntity)) { return; }
                useLectern(minecraft);
                advance(19);
            }
            case 19 -> {
                if (!(minecraft.gui.screen() instanceof LecternScreen screen)) { return; }
                book = screen;
                require(screen.getMenu().getBook().has(DataComponents.WRITTEN_BOOK_CONTENT), "server lectern content reached client menu");
                if (access(book).minetexInlineSmoke$book().getPageCount() != 2) { return; }
                checkMixed(minecraft, null);
                capture("lectern", 20, true);
            }
            case 20 -> {
                clickPage(book, true);
                serverWork = onServer(minecraft, () -> lectern(minecraft).getPage());
                advance(21);
            }
            case 21 -> {
                if (!serverWork.isDone() || ((LecternScreen) book).getMenu().getPage() != 1) { return; }
                // The read can race the inventory-button packet; retry a bounded stage until the server confirms it.
                if (((Integer) serverWork.join()) != 1) {
                    serverWork = onServer(minecraft, () -> lectern(minecraft).getPage());
                    return;
                }
                require(access(book).minetexInlineSmoke$page() == 1, "server page update synchronizes actual lectern view");
                checkMixed(minecraft, null);
                capture("lectern-page", 22, true);
            }
            case 22 -> {
                clickPage(book, false);
                advance(23);
            }
            case 23 -> {
                if (((LecternScreen) book).getMenu().getPage() != 0) { return; }
                checkFormulaHit(minecraft, book, true);
                advance(24);
            }
            case 24 -> {
                if (((LecternScreen) book).getMenu().getPage() != 1) { return; }
                serverWork = onServer(minecraft, () -> {
                    require(lectern(minecraft).getPage() == 1, "lectern ChangePage reached actual server");
                    require(rawPages(lectern(minecraft).getBook()).equals(List.of(MIXED.getString(), SECOND.getString())), "server stored source remains raw after page interactions");
                    lectern(minecraft).setBook(written(List.of(REPLACEMENT)), serverPlayer(minecraft));
                    serverPlayer(minecraft).containerMenu.broadcastChanges();
                    return true;
                });
                advance(25);
            }
            case 25 -> {
                if (!serverWork.isDone()) { return; }
                serverWork.join();
                LecternScreen screen = (LecternScreen) book;
                if (!rawPages(screen.getMenu().getBook()).equals(List.of(REPLACEMENT.getString())) || screen.getMenu().getPage() != 0) { return; }
                require(access(book).minetexInlineSmoke$book().getPageCount() == 1, "actual content listener replaces cached book pages");
                checkMixed(minecraft, null);
                capture("lectern-replaced", 26, true);
            }
            case 26 -> {
                clickLabel(book, Component.translatable("lectern.take_book").getString());
                advance(27);
            }
            case 27 -> {
                if (minecraft.gui.screen() != null) { return; }
                serverWork = onServer(minecraft, () -> {
                    require(lectern(minecraft).getBook().isEmpty(), "Take Book removes actual server lectern stack");
                    boolean found = false;
                    for (int slot = 0; slot < serverPlayer(minecraft).getInventory().getContainerSize(); slot++) {
                        ItemStack stack = serverPlayer(minecraft).getInventory().getItem(slot);
                        if (stack.has(DataComponents.WRITTEN_BOOK_CONTENT) && rawPages(stack).equals(List.of(REPLACEMENT.getString()))) { found = true; }
                    }
                    require(found, "Take Book returns exact raw content to actual server inventory");
                    return true;
                });
                advance(46);
            }
            case 28 -> {
                if (!serverWork.isDone()) { return; }
                serverWork.join();
                useLectern(minecraft);
                advance(29);
            }
            case 29 -> {
                if (!(minecraft.gui.screen() instanceof LecternScreen screen)) { return; }
                book = screen;
                if (screen.getMenu().getBook().isEmpty()) { return; }
                require(rawPages(screen.getMenu().getBook()).equals(List.of(MIXED.getString(), SECOND.getString())), "replacement lectern opens fresh server content");
                checkMixed(minecraft, null);
                clickLabel(book, "MineTeX documents");
                require(minecraft.gui.screen() instanceof DocumentLibraryScreen, "lectern retains PDF library entry");
                capture("lectern-pdf-entry", 30, false);
            }
            case 30 -> {
                minecraft.gui.screen().onClose();
                require(minecraft.gui.screen() == book, "library Back restores exact lectern instance");
                checkMixed(minecraft, null);
                capture("lectern-reopened", 31, true);
            }
            case 31 -> {
                minecraft.disconnectFromWorld(Component.literal("Inline fixture complete"));
                advance(43);
            }
            case 32 -> {
                open(minecraft, List.of(OVERSIZED));
                checkRawFallback(minecraft, OVERSIZED);
                capture("oversized-raw", 33, false);
            }
            case 33 -> {
                open(minecraft, List.of(OVERFLOW));
                checkRawFallback(minecraft, OVERFLOW);
                capture("overflow-raw", 42, false);
            }
            case 34 -> {
                if (!serverWork.isDone()) { return; }
                serverWork.join();
                WritableBookContent content = minecraft.player.getItemInHand(InteractionHand.MAIN_HAND).get(DataComponents.WRITABLE_BOOK_CONTENT);
                if (content == null || !content.getPages(false).toList().equals(List.of(EDIT_SOURCE))) { return; }
                minecraft.gameMode.useItem(minecraft.player, InteractionHand.MAIN_HAND);
                require(minecraft.gui.screen() instanceof BookEditScreen, "actual held writable book opens vanilla source editor");
                editor = (BookEditScreen) minecraft.gui.screen();
                var accessor = (BookEditAccessor) editor;
                require(accessor.minetexInlineSmoke$pages().equals(List.of(EDIT_SOURCE)), "editor retains raw delimiters and commands");
                require(accessor.minetexInlineSmoke$editor().getValue().equals(EDIT_SOURCE), "actual editable widget contains raw source");
                require(FormulaGlyphs.bookCount() == 0, "leaving book display releases active book registry entries");
                capture("editor-raw", 13, false);
            }
            case 35 -> {
                if (!serverWork.isDone()) { return; }
                if (!((Boolean) serverWork.join())) { serverWork = onServer(minecraft, () -> savedWritable(minecraft)); return; }
                minecraft.gameMode.useItem(minecraft.player, InteractionHand.MAIN_HAND);
                require(minecraft.gui.screen() instanceof BookEditScreen, "saved source reopens through actual held-book route");
                editor = (BookEditScreen) minecraft.gui.screen();
                require(((BookEditAccessor) editor).minetexInlineSmoke$pages().equals(List.of(EDIT_SOURCE + " edited")), "saved source survives reopen");
                clickLabel(editor, Component.translatable("book.signButton").getString());
                require(minecraft.gui.screen() instanceof BookSignScreen, "actual Sign opens vanilla title flow");
                EditBox title = minecraft.gui.screen().children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).findFirst().orElseThrow();
                title.setValue("Inline signed");
                capture("sign-source", 36, false);
            }
            case 36 -> {
                clickLabel(minecraft.gui.screen(), Component.translatable("book.finalizeButton").getString());
                require(minecraft.gui.screen() == null, "actual Finalize sends sign packet and closes screen");
                serverWork = onServer(minecraft, () -> signedWritable(minecraft));
                advance(37);
            }
            case 37 -> {
                if (!serverWork.isDone()) { return; }
                if (!((Boolean) serverWork.join())) { serverWork = onServer(minecraft, () -> signedWritable(minecraft)); return; }
                if (!minecraft.player.getItemInHand(InteractionHand.MAIN_HAND).has(DataComponents.WRITTEN_BOOK_CONTENT)) { return; }
                minecraft.gameMode.useItem(minecraft.player, InteractionHand.MAIN_HAND);
                advance(38);
            }
            case 38 -> {
                if (!(minecraft.gui.screen() instanceof BookViewScreen screen)) { return; }
                book = screen;
                require(access(book).minetexInlineSmoke$book().getPage(0).getString().equals(EDIT_SOURCE + " edited"), "signed book receives exact raw source from server");
                checkMixed(minecraft, null);
                capture("signed-read", 39, true);
            }
            case 39 -> {
                book.onClose();
                advance(14);
            }
            case 41 -> {
                probeAndShowHover(minecraft);
                capture("hover", 3, true);
            }
            case 42 -> {
                open(minecraft, List.of(OVERWIDE));
                checkRawFallback(minecraft, OVERWIDE);
                capture("overwide-raw", 45, false);
            }
            case 43 -> {
                if (minecraft.player != null || minecraft.level != null) { return; }
                require(minecraft.gui.screen() instanceof TitleScreen, "actual world teardown returns to title");
                require(FormulaGlyphs.bookCount() == 0 && FormulaGlyphs.bookBytes() == 0
                        && FormulaGlyphs.retiredBookCount() == 0, "world teardown releases active and retired book resources");
                capture("world-closed", 44, false);
            }
            case 44 -> finish(minecraft);
            case 45 -> {
                open(minecraft, List.of(NATIVE_OVERHANG));
                FormattedText raw = ComponentUtils.mergeStyles(NATIVE_OVERHANG,
                        Style.EMPTY.withoutShadow().withColor(0xff000000));
                FormattedText converted = FormulaText.renderBook(raw, 114);
                require(converted != raw, "native-overhang oracle contains supported converted math");
                require(minecraft.font.split(converted, 114).stream().anyMatch(line -> {
                    ScreenRectangle bounds = minecraft.font.prepareText(line, 0, 0, -1, false, true, 0).bounds();
                    return bounds != null && bounds.width() > 114;
                }), "native-overhang oracle proves actual ink exceeds width despite the split advance");
                checkRawFallback(minecraft, NATIVE_OVERHANG);
                capture("native-overhang-raw", 48, false);
            }
            case 46 -> {
                if (!serverWork.isDone()) { return; }
                serverWork.join();
                if (minecraft.level.getBlockState(lecternPos).getValue(LecternBlock.HAS_BOOK)) { return; }
                minecraft.player.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(lecternPos));
                capture("lectern-taken", 47, false);
            }
            case 47 -> {
                serverWork = onServer(minecraft, () -> {
                    lectern(minecraft).setBook(written(List.of(MIXED, SECOND)), serverPlayer(minecraft));
                    serverPlayer(minecraft).level().setBlock(lecternPos,
                            Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.HAS_BOOK, true), 3);
                    return true;
                });
                advance(28);
            }
            case 48 -> {
                open(minecraft, List.of(UNSUPPORTED));
                checkRawFallback(minecraft, UNSUPPORTED);
                capture("unsupported-raw", 9, false);
            }
            default -> throw new IllegalStateException("Unknown inline fixture stage " + stage);
        }
    }

    private static void open(Minecraft minecraft, List<Component> pages) {
        if (minecraft.gui.screen() != null) { minecraft.gui.setScreen(null); }
        openWithoutClose(minecraft, pages);
    }

    private static void openWithoutClose(Minecraft minecraft, List<Component> pages) {
        book = new BookViewScreen(new BookViewScreen.BookAccess(pages));
        minecraft.setScreenAndShow(book);
    }

    private static void checkPlain(Minecraft minecraft) {
        List<Row> rows = record(minecraft, book);
        require(rows.size() >= 3 && rows.stream().allMatch(row -> row.glyphs().isEmpty()), "plain page has normal glyphs only");
        for (int i = 1; i < rows.size(); i++) { require(rows.get(i).y() - rows.get(i - 1).y() == 9, "plain book keeps vanilla 9px rows"); }
        List<FormattedCharSequence> vanilla = minecraft.font.split(PLAIN, 114);
        require(rows.stream().map(row -> plain(row.text())).toList().equals(vanilla.stream().map(InlineBookSmokeHarness::plain).toList()),
                "plain page exactly matches vanilla line splitting");
    }

    private static void checkMixed(Minecraft minecraft, Component expectedRaw) {
        List<Row> rows = checkBounds(minecraft, book);
        List<GlyphBox> glyphs = rows.stream().flatMap(row -> row.glyphs().stream()).toList();
        require(!glyphs.isEmpty(), "actual visible book visitor contains formula glyphs");
        require(glyphs.stream().allMatch(glyph -> FormulaGlyphs.source(glyph.style().getFont()) != null), "every visible formula font resolves");
        require(FormulaGlyphs.bookCount() <= 64 && FormulaGlyphs.bookBytes() <= 8L * 1024 * 1024, "live display obeys book registry budget");
        if (expectedRaw != null) {
            require(access(book).minetexInlineSmoke$book().getPage(access(book).minetexInlineSmoke$page()) == expectedRaw,
                    "display preserves original page component identity");
            require(book.getNarrationMessage().getString().contains(expectedRaw.getString()), "narration preserves raw source");
        }
    }

    private static void checkRawFallback(Minecraft minecraft, Component source) {
        List<Row> rows = record(minecraft, book);
        require(!rows.isEmpty(), "raw fixture emits actual vanilla page content");
        require(rows.stream().allMatch(row -> row.glyphs().isEmpty()), "invalid/exhausted formula displays raw text");
        List<String> expected = minecraft.font.split(source, 114).stream().limit(128 / 9).map(InlineBookSmokeHarness::plain).toList();
        require(rows.stream().map(row -> plain(row.text())).toList().equals(expected), "raw fallback exactly matches normal vanilla layout");
        for (int i = 0; i < rows.size(); i++) {
            require(rows.get(i).y() == 32 + i * 9, "raw fallback keeps exact vanilla row positions");
        }
    }

    private static List<Row> checkBounds(Minecraft minecraft, BookViewScreen screen) {
        List<Row> rows = record(minecraft, screen);
        require(!rows.isEmpty(), "actual book visitor emitted visible page content");
        if (rows.stream().allMatch(row -> row.glyphs().isEmpty())) {
            FormattedText raw = ComponentUtils.mergeStyles(access(screen).minetexInlineSmoke$book()
                    .getPage(access(screen).minetexInlineSmoke$page()), Style.EMPTY.withoutShadow().withColor(0xff000000));
            FormattedText converted = FormulaText.renderBook(raw, 114);
            log("unexpected raw fitting case: raw=" + FixtureApi.string(raw) + "; converted=" + FixtureApi.string(converted)
                    + "; books=" + FormulaGlyphs.bookCount() + "; retired=" + FormulaGlyphs.retiredBookCount());
            for (FormattedCharSequence line : minecraft.font.split(converted, 114)) {
                log("fitting-case diagnostic line=" + plain(line) + "; advance=" + minecraft.font.width(line)
                        + "; prepared=" + minecraft.font.prepareText(line, 0, 0, -1, false, true, 0).bounds());
            }
        }
        require(rows.stream().anyMatch(row -> !row.glyphs().isEmpty()),
                "fitting math fixture positively requires custom formula glyphs");
        int left = (screen.width - 192) / 2 + 36;
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            require(row.bounds().left() >= left && row.bounds().right() <= left + 114,
                    "prepared page ink fits horizontal viewport: " + row.bounds());
            require(row.bounds().top() >= 32 && row.bounds().bottom() <= 160,
                    "prepared page ink fits vertical viewport: " + row.bounds());
            if (i > 0) { require(rows.get(i - 1).bounds().bottom() <= row.bounds().top(), "adjacent prepared glyph bounds never overlap"); }
        }
        return rows;
    }

    private static List<Row> record(Minecraft minecraft, BookViewScreen screen) {
        RecordingCollector collector = new RecordingCollector(minecraft);
        access(screen).minetexInlineSmoke$visit(collector, false);
        collector.rows.sort(Comparator.comparingInt(Row::y));
        return collector.rows;
    }

    private static void checkFormulaHit(Minecraft minecraft, BookViewScreen screen, boolean activate) {
        GlyphBox glyph = record(minecraft, screen).stream().flatMap(row -> row.glyphs().stream())
                .filter(candidate -> LINK.getClickEvent().equals(candidate.style().getClickEvent())).findFirst()
                .orElseThrow(() -> new IllegalStateException("MINETEX_INLINE_SMOKE FAIL: styled formula missing"));
        require(LINK.getColor().equals(glyph.style().getColor()), "formula retains source color");
        require(LINK.getHoverEvent().equals(glyph.style().getHoverEvent()), "formula retains source hover metadata");
        int x = (int)((glyph.left() + glyph.right()) / 2);
        int y = (int)((glyph.top() + glyph.bottom()) / 2);
        ActiveTextCollector.ClickableStyleFinder finder = new ActiveTextCollector.ClickableStyleFinder(minecraft.font, x, y);
        access(screen).minetexInlineSmoke$visit(finder, true);
        require(finder.result() != null && LINK.getClickEvent().equals(finder.result().getClickEvent()),
                "actual click visitor resolves formula at its prepared ink position");
        if (activate) {
            MouseButtonEvent event = mouse(x, y);
            require(screen.mouseClicked(event, false), "actual screen handles formula click");
            screen.mouseReleased(event);
        }
    }

    private static void clickPage(BookViewScreen screen, boolean forward) {
        Button button = forward ? access(screen).minetexInlineSmoke$forward() : access(screen).minetexInlineSmoke$back();
        clickButton(screen, button);
    }

    private static void clickLabel(Screen screen, String label) {
        Button button = screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(candidate -> candidate.getMessage().getString().equals(label)).findFirst()
                .orElseThrow(() -> new IllegalStateException("MINETEX_INLINE_SMOKE FAIL: missing button " + label));
        clickButton(screen, button);
    }

    private static void clickButton(Screen screen, Button button) {
        require(FixtureApi.isVisible(button) && button.active, "clicked vanilla button is available");
        MouseButtonEvent event = mouse(button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0);
        require(screen.mouseClicked(event, false), "actual screen handles button click");
        screen.mouseReleased(event);
    }

    private static MouseButtonEvent mouse(double x, double y) {
        return new MouseButtonEvent(x, y, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
    }

    private static void useLectern(Minecraft minecraft) {
        require(minecraft.gui.screen() == null, "lectern opened from actual world");
        minecraft.gameMode.useItemOn(minecraft.player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(lecternPos), Direction.UP, lecternPos, false));
    }

    private static ServerPlayer serverPlayer(Minecraft minecraft) {
        return minecraft.getSingleplayerServer().getPlayerList().getPlayer(minecraft.player.getUUID());
    }

    private static LecternBlockEntity lectern(Minecraft minecraft) {
        return (LecternBlockEntity) serverPlayer(minecraft).level().getBlockEntity(lecternPos);
    }

    private static <T> CompletableFuture<T> onServer(Minecraft minecraft, Supplier<T> work) {
        CompletableFuture<T> result = new CompletableFuture<>();
        minecraft.getSingleplayerServer().execute(() -> {
            try { result.complete(work.get()); }
            catch (Throwable error) { result.completeExceptionally(error); }
        });
        return result;
    }

    private static ItemStack written(List<Component> pages) {
        ItemStack stack = new ItemStack(Items.WRITTEN_BOOK);
        stack.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Inline fixture"),
                "MineTeX fixture", 0, pages.stream().map(Filterable::passThrough).toList(), true));
        return stack;
    }

    private static List<String> rawPages(ItemStack stack) {
        WrittenBookContent content = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
        return content == null ? List.of() : content.getPages(false).stream().map(Component::getString).toList();
    }

    private static boolean savedWritable(Minecraft minecraft) {
        WritableBookContent content = serverPlayer(minecraft).getItemInHand(InteractionHand.MAIN_HAND).get(DataComponents.WRITABLE_BOOK_CONTENT);
        return content != null && content.getPages(false).toList().equals(List.of(EDIT_SOURCE + " edited"));
    }

    private static boolean signedWritable(Minecraft minecraft) {
        ItemStack stack = serverPlayer(minecraft).getItemInHand(InteractionHand.MAIN_HAND);
        WrittenBookContent content = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
        if (content == null) { return false; }
        require(content.title().raw().equals("Inline signed"), "actual server signed title matches submitted raw title");
        require(rawPages(stack).equals(List.of(EDIT_SOURCE + " edited")), "actual server signed pages retain raw LaTeX source");
        return true;
    }

    private static void probeAndShowHover(Minecraft minecraft) {
        GlyphBox glyph = record(minecraft, book).stream().flatMap(row -> row.glyphs().stream())
                .filter(candidate -> LINK.getHoverEvent().equals(candidate.style().getHoverEvent())).findFirst().orElseThrow();
        int x = (int)((glyph.left() + glyph.right()) / 2);
        int y = (int)((glyph.top() + glyph.bottom()) / 2);
        GuiRenderState state = new GuiRenderState();
        GuiGraphicsExtractor graphics = new GuiGraphicsExtractor(minecraft, state, x, y);
        FixtureApi.extract(book, graphics, x, y);
        List<ScreenRectangle> tooltips = new ArrayList<>();
        state.forEachText(text -> {
            if (plain(((TextStateAccessor) (Object) text).minetexInlineSmoke$text()).contains("Formula link: page two")) {
                require(text.bounds() != null, "actual hover tooltip prepares visible text bounds");
                tooltips.add(text.bounds());
            }
        });
        require(tooltips.size() == 1 && tooltips.getFirst().width() > 20 && tooltips.getFirst().height() > 0,
                "actual book extraction emits source hover tooltip text");
        ScreenRectangle tooltip = tooltips.getFirst();
        require(tooltip.left() >= 0 && tooltip.right() <= book.width && tooltip.top() >= 0 && tooltip.bottom() <= book.height,
                "actual hover tooltip remains inside screen bounds");
        int scale = minecraft.getWindow().getGuiScale();
        minecraft.mouseHandler.onMove(minecraft.getWindow().handle(), x * scale, y * scale, 0, 0);
        log("actual hover tooltip bounds=" + tooltip);
    }

    private static BookViewAccessor access(BookViewScreen screen) { return (BookViewAccessor) screen; }

    private static int chatRowGap(Minecraft minecraft) {
        var chat = minecraft.gui.hud.getChat();
        chat.clearMessages(false);
        chat.addClientSystemMessage(Component.literal("Plain chat first"));
        chat.addClientSystemMessage(Component.literal("Plain chat second"));
        List<Integer> rows = new ArrayList<>();
        ((ChatAccessor) chat).minetexInlineSmoke$extract(new ChatComponent.ChatGraphicsAccess() {
            @Override public void updatePose(Consumer<Matrix3x2f> update) {}
            @Override public void fill(int left, int top, int right, int bottom, int color) {}
            @Override public boolean handleMessage(int y, float opacity, FormattedCharSequence text) { rows.add(y); return false; }
            @Override public void handleTag(int left, int top, int right, int bottom, float opacity, GuiMessageTag tag) {}
            @Override public void handleTagIcon(int x, int y, boolean hovered, GuiMessageTag tag, GuiMessageTag.Icon icon) {}
        }, minecraft.getWindow().getGuiScaledHeight(), minecraft.gui.hud.getGuiTicks(), ChatComponent.DisplayMode.FOREGROUND);
        require(rows.size() == 2, "actual plain chat extractor emits two rows");
        return Math.abs(rows.get(1) - rows.getFirst());
    }

    private static boolean formula(Style style) {
        return style.getFont() instanceof FontDescription.Resource resource && resource.id().getNamespace().equals("minetex");
    }

    private static String plain(FormattedCharSequence sequence) {
        StringBuilder text = new StringBuilder();
        sequence.accept((index, style, codepoint) -> { text.appendCodePoint(codepoint); return true; });
        return text.toString();
    }

    private record GlyphBox(float left, float top, float right, float bottom, Style style) {}
    private record Row(int y, FormattedCharSequence text, ScreenRectangle bounds, List<GlyphBox> glyphs) {}

    private static final class RecordingCollector implements ActiveTextCollector {
        private final Minecraft minecraft;
        private Parameters parameters = new Parameters(new Matrix3x2f());
        private final List<Row> rows = new ArrayList<>();

        private RecordingCollector(Minecraft minecraft) { this.minecraft = minecraft; }
        @Override public Parameters defaultParameters() { return parameters; }
        @Override public void defaultParameters(Parameters parameters) { this.parameters = parameters; }

        @Override
        public void accept(TextAlignment alignment, int x, int y, Parameters parameters, FormattedCharSequence text) {
            if (alignment != TextAlignment.LEFT || y < 32) { return; }
            Font.PreparedText prepared = minecraft.font.prepareText(text, x, y, 0xff000000, false, false, 0);
            List<GlyphBox> glyphs = new ArrayList<>();
            prepared.visit(new Font.GlyphVisitor() {
                @Override public void acceptGlyph(TextRenderable.Styled glyph) {
                    if (formula(glyph.style())) {
                        glyphs.add(new GlyphBox(glyph.left(), glyph.top(), glyph.right(), glyph.bottom(), glyph.style()));
                    }
                }
            });
            if (prepared.bounds() != null) { rows.add(new Row(y, text, prepared.bounds(), glyphs)); }
        }

        @Override
        public void acceptScrolling(Component text, int centerX, int left, int right, int top, int bottom, Parameters parameters) {
            throw new IllegalStateException("Unexpected scrolling collector in book fixture");
        }
    }

    private static void capture(String name, int next, boolean checkFormulaInk) {
        captureName = name;
        captureNext = next;
        captureFrames = 0;
        captureGlyphs = checkFormulaInk ? record(Minecraft.getInstance(), book).stream().flatMap(row -> row.glyphs().stream()).toList() : List.of();
        if (!name.equals("hover")) {
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.mouseHandler.onMove(minecraft.getWindow().handle(), 4, 4, 0, 0);
        }
        capturing = true;
    }

    private static void takeCapture(Minecraft minecraft) {
        if (captureName == null) { return; }
        String name = captureName;
        captureName = null;
        int next = captureNext;
        List<GlyphBox> glyphs = captureGlyphs;
        int scale = minecraft.getWindow().getGuiScale();
        Path file = evidence.resolveSibling(evidence.getFileName().toString().replace(".png", "-" + name + ".png"));
        Screenshot.takeScreenshot(minecraft.gameRenderer.mainRenderTarget(), image -> {
            try (image) {
                for (GlyphBox glyph : glyphs) { requireInk(image, glyph, scale); }
                Files.createDirectories(file.getParent());
                image.writeToFile(file);
                log("captured " + name + "; checked formula ink boxes=" + glyphs.size());
                minecraft.execute(() -> { capturing = false; advance(next); });
            } catch (IOException error) { throw new IllegalStateException("Cannot save inline fixture capture", error); }
        });
    }

    private static void requireInk(NativeImage image, GlyphBox glyph, int scale) {
        int ink = 0;
        for (int y = Math.max(0, (int)Math.floor(glyph.top() * scale)); y < Math.min(image.getHeight(), (int)Math.ceil(glyph.bottom() * scale)); y++) {
            for (int x = Math.max(0, (int)Math.floor(glyph.left() * scale)); x < Math.min(image.getWidth(), (int)Math.ceil(glyph.right() * scale)); x++) {
                int pixel = image.getPixel(x, y);
                if (((pixel >>> 16) & 255) < 140 && ((pixel >>> 8) & 255) < 140 && (pixel & 255) < 190) { ink++; }
            }
        }
        require(ink >= 4, "formula prepared rectangle contains visible ink; pixels=" + ink + "; glyph=" + glyph);
    }

    private static void rejectBlankInk() {
        boolean rejected = false;
        try (NativeImage blank = new NativeImage(32, 32, false)) {
            for (int y = 0; y < 32; y++) { for (int x = 0; x < 32; x++) { blank.setPixel(x, y, 0xffffffff); } }
            try { requireInk(blank, new GlyphBox(4, 4, 28, 28, Style.EMPTY), 1); }
            catch (IllegalStateException expected) { rejected = true; }
        }
        require(rejected, "ink assertion rejects a blank formula rectangle");
        log("red proof: blank formula rectangle rejected");
    }

    private static void finish(Minecraft minecraft) {
        try {
            Files.createDirectories(evidence.getParent());
            Files.writeString(evidence.resolveSibling(evidence.getFileName() + ".passed"),
                    "PASS Minecraft " + MINECRAFT + ": natural startup, integrated test world, actual book visitor/prepared bounds/ink, "
                    + "plain/mixed/raw fallback/wrap, styles/click/ChangePage/page buttons, GUI scale/font/language/reload/chat clear, "
                    + "bounded registry close/reopen, raw source editor copy/edit/save/sign/server roundtrip, actual hover tooltip, PDF entry/Back, "
                    + "actual server lectern page/content/Take Book/inventory/replacement flows.\n");
        } catch (IOException error) { throw new IllegalStateException("Cannot save inline fixture proof", error); }
        log("PASS screenshot-prefix=" + evidence);
        advance(99);
        minecraft.execute(minecraft::stop);
    }

    private static void advance(int next) { stage = next; frames = 0; deadline = System.nanoTime() + 120_000_000_000L; }
    private static void require(boolean condition, String message) {
        if (!condition) { throw new IllegalStateException("MINETEX_INLINE_SMOKE FAIL: " + message); }
    }
    private static void log(String message) { System.out.println("MINETEX_INLINE_SMOKE " + message); }
}
