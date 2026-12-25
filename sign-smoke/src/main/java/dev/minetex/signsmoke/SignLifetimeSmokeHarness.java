package dev.minetex.signsmoke;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.minetex.client.FormulaGlyphs;
import dev.minetex.core.FormulaRenderer;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.NarratorStatus;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/** Separate actual-client process: the final intentional failed submission poisons its sign lifetime. */
public final class SignLifetimeSmokeHarness {
    private static final String MINECRAFT = System.getProperty("minetex.fixture.minecraft");
    private static final int STRESS_CYCLES = 129;
    private static final String FAULT = "MINETEX_SIGN_LIFETIME_INTENTIONAL_QUEUED_FAILURE";
    private static final Map<FontDescription, GpuTextureView> NATIVE_VIEWS = new HashMap<>();
    private static final Set<String> TEXTURE_IDS = new HashSet<>();
    private static final Set<GpuTextureView> ALL_VIEWS = new HashSet<>();
    private static final List<FontDescription> ALL_FONTS = new ArrayList<>();
    private static final List<String> GATES = new ArrayList<>();
    private static boolean started;
    private static boolean busy;
    private static boolean retireNext;
    private static boolean faultNext;
    private static boolean faultInjected;
    private static boolean directPending;
    private static boolean directFailure;
    private static boolean directRunning;
    private static boolean shutdownReady;
    private static boolean byteBudgetPassed;
    private static boolean gameRendererClosed;
    private static boolean levelRendererClosed;
    private static int stage;
    private static int frames;
    private static int cycles;
    private static int nativeVisits;
    private static int healthyReloadVisitPoint;
    private static float reloadProseBottom;
    private static float reloadMathTop;
    private static int retiredNativeVisits;
    private static int byteRefusalCount;
    private static long byteRefusalBefore;
    private static long byteRefusalCandidate;
    private static long deadline;
    private static Path evidence;
    private static BlockPos signPos;
    private static WeakReference<Object> firstLevel;
    private static FontDescription latestNativeFont;
    private static Held held;
    private static Held healthyReloadFont;
    private static List<FontDescription> budgetFonts = List.of();
    private static CompletableFuture<?> serverWork;
    private static CompletableFuture<Void> reload;

    private SignLifetimeSmokeHarness() {}

    public static boolean enabled() { return "1".equals(System.getenv("MINETEX_SIGN_LIFETIME")); }

    public static void beginFrame() {
        reloadProseBottom = Float.NEGATIVE_INFINITY;
        reloadMathTop = Float.POSITIVE_INFINITY;
    }

    /** Direct panorama work runs from tick, outside Minecraft.renderFrame accounting. */
    public static void tick(Minecraft minecraft) {
        if (!enabled() || busy) { return; }
        if (started) {
            if (directPending) {
                busy = true;
                try { panorama(minecraft); }
                finally { busy = false; }
            }
            return;
        }
        if (!minecraft.isGameLoadFinished() || minecraft.gui.overlay() != null
                || !(minecraft.gui.screen() instanceof TitleScreen title)) { return; }
        busy = true;
        try {
            require(minecraft.gameDirectory.toPath().toAbsolutePath().normalize().toString().contains("sign-smoke-" + MINECRAFT),
                    "isolated sign lifetime game directory");
            require(net.minecraft.SharedConstants.getCurrentVersion().id().equals(MINECRAFT), "exact Minecraft version");
            var device = com.mojang.blaze3d.systems.RenderSystem.getDevice().getDeviceInfo();
            require(device.name().toLowerCase(Locale.ROOT).contains("llvmpipe"), "installed software llvmpipe device");
            evidence = Path.of(System.getProperty("minetex.signSmoke.screenshot", "build/sign-smoke/" + MINECRAFT + "/client.png")).toAbsolutePath();
            write(sibling("-lifetime-backend.txt"), "backend=" + device.backendName() + "\ndevice=" + device.name()
                    + "\ndriver=" + device.driverInfo() + "\n");
            minecraft.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
            minecraft.options.narrator().set(NarratorStatus.OFF);
            minecraft.options.renderDistance().set(2);
            minecraft.options.simulationDistance().set(2);
            minecraft.options.fov().set(70);
            minecraft.options.fovEffectScale().set(0.0);
            minecraft.options.bobView().set(false);
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            started = true;
            advance(0);
            createWorld(minecraft, title, "first");
        } finally { busy = false; }
    }

    public static void frame(Minecraft minecraft) {
        if (!enabled() || !started || busy || shutdownReady) { return; }
        require(System.nanoTime() < deadline, "lifetime stage " + stage + " completes before deadline");
        if (++frames < 4 || minecraft.gui.overlay() != null || directPending) { return; }
        busy = true;
        try { step(minecraft); }
        finally { busy = false; }
    }

    /** Called only after SubmitNodeCollection has queued its Text content; no prepareText call here. */
    public static void queued(FormattedCharSequence text) {
        if (!enabled() || !started || !retireNext) { return; }
        FontDescription[] selected = {null};
        text.accept((index, style, codepoint) -> {
            if (signFont(style.getFont())) { selected[0] = style.getFont(); return false; }
            return true;
        });
        if (selected[0] == null) { return; }
        retireNext = false;
        FontDescription font = selected[0];
        GpuTextureView view = NATIVE_VIEWS.get(font);
        GlyphSource source = FormulaGlyphs.source(font);
        require(view != null && !view.isClosed() && source != null,
                "queued FCS refers to a font/view warmed by earlier actual native feature rendering");
        held = new Held(font, source, view);
        retiredNativeVisits = 0;
        FormulaGlyphs.retireSigns();
        require(FormulaGlyphs.signCount() == 0 && FormulaGlyphs.retiredSignCount() > 0,
                "queued retirement moved actual sign entries to retired storage");
        retained("immediately after native submit body");
        FormulaGlyphs.beginSigns();
        require(!FormulaGlyphs.signFrames().mayAdmit() && FormulaGlyphs.registerSign("x+99999", 90).isEmpty(),
                "beginSigns cannot admit a new font while queued retired entries remain");
        if (faultNext) {
            require(directRunning && directFailure, "intentional fault occurs only inside the actual failure panorama");
            faultNext = false;
            faultInjected = true;
            throw new IllegalStateException(FAULT);
        }
    }

    /** Observes the native world GlyphRenderer after it emitted actual vertices, never a stand-in font call. */
    public static void prepared(TextRenderable renderable) {
        if (!enabled() || !started || !(renderable instanceof TextRenderable.Styled glyph)) { return; }
        if (stage == 16) {
            require(glyph.left() >= -45 && glyph.right() <= 45 && glyph.top() >= -20 && glyph.bottom() <= 20,
                    "actual post-reload prose and math glyphs stay inside the standing face");
            if (signFont(glyph.style().getFont())) { reloadMathTop = Math.min(reloadMathTop, glyph.top()); }
            else { reloadProseBottom = Math.max(reloadProseBottom, glyph.bottom()); }
        }
        if (!signFont(glyph.style().getFont())) { return; }
        FontDescription font = glyph.style().getFont();
        GpuTextureView view = glyph.textureView();
        require(!view.isClosed() && FormulaGlyphs.source(font) != null, "native feature renderer consumed a live actual sign glyph/view");
        require(glyph.left() >= -45 && glyph.right() <= 45 && glyph.top() >= -20 && glyph.bottom() <= 20,
                "actual native sign main/outline glyph stays within standing face before and after reload");
        String texture = view.texture().getLabel();
        require(texture.startsWith("minetex:sign-texture/"), "actual glyph uses a finite sign texture slot: " + texture);
        int slot = Integer.parseInt(texture.substring(texture.lastIndexOf('/') + 1));
        require(slot >= 0 && slot < 128, "actual texture slot index belongs to the128-slot sign pool");
        TEXTURE_IDS.add(texture);
        require(TEXTURE_IDS.size() <= 128, "native rendering never introduces an unbounded sign texture ID");
        ALL_VIEWS.add(view);
        if (!NATIVE_VIEWS.containsKey(font)) { ALL_FONTS.add(font); }
        NATIVE_VIEWS.put(font, view);
        latestNativeFont = font;
        nativeVisits++;
        if (held != null && held.font().equals(font)) {
            require(FormulaGlyphs.source(font) == held.source() && view == held.view(),
                    "late native preparation uses the same retired font entry and original texture view");
            retiredNativeVisits++;
        }
    }

    private static void step(Minecraft minecraft) {
        switch (stage) {
            case 0 -> {
                if (minecraft.player == null || minecraft.level == null || minecraft.gui.screen() != null) { return; }
                firstLevel = new WeakReference<>(minecraft.level);
                minecraft.player.setNoGravity(true);
                minecraft.player.getAbilities().flying = true;
                serverWork = onServer(minecraft, () -> {
                    ServerPlayer player = serverPlayer(minecraft);
                    player.setNoGravity(true);
                    player.getAbilities().flying = true;
                    BlockPos pos = player.blockPosition().above(4);
                    player.level().setBlock(pos, Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 0), 2);
                    SignBlockEntity sign = (SignBlockEntity) player.level().getBlockEntity(pos);
                    require(sign != null, "actual server standing sign exists");
                    SignText.Mutable text = SignText.EMPTY.asMutable().setColor(DyeColor.WHITE);
                    text.setLine(0, Component.literal("Lifetime"));
                    text.setLine(1, Component.literal("\\(x^2\\)"));
                    sign.setText(text.asImmutable(), SignTextSlot.FRONT);
                    sign.setText(text.asImmutable(), SignTextSlot.BACK);
                    player.teleportTo(pos.getX() + 0.5, pos.getY() + 0.83 - player.getEyeHeight(), pos.getZ() + 2);
                    player.absSnapRotationTo(180, 0);
                    return pos;
                });
                advance(1);
            }
            case 1 -> {
                if (!serverWork.isDone()) { return; }
                signPos = (BlockPos) serverWork.join();
                if (!(minecraft.level.getBlockEntity(signPos) instanceof SignBlockEntity)) { return; }
                minecraft.player.absSnapTo(signPos.getX() + 0.5, signPos.getY() + 0.83 - minecraft.player.getEyeHeight(),
                        signPos.getZ() + 2, 180, 0);
                advance(2);
            }
            case 2 -> {
                if (!freshNativeFont()) { return; }
                gate("actual-native-world-font-warmed");
                armQueuedRetirement();
                advance(3);
            }
            case 3 -> {
                if (!drainedAndFresh()) { return; }
                gate("queued-FCS-retired-before-native-preparation-same-view-then-real-frame-drain");
                fillBudget();
                advance(4);
            }
            case 4 -> {
                if (FormulaGlyphs.retiredSignCount() != 0) { return; }
                for (FontDescription font : budgetFonts) { require(FormulaGlyphs.source(font) == null, "drained budget font no longer resolves"); }
                require(held.view().isClosed() && FormulaGlyphs.signBytes() <= 8L * 1024 * 1024,
                        "actual completed frame released budget-held view; any fresh native sign stays within byte budget");
                require(FormulaGlyphs.signFrames().mayAdmit(), "budget session can admit again after real frame retirement");
                if (!freshNativeFont()) { return; }
                gate("128-entry-admission-cap-retired-font-lookup-pending-gate-and-real-frame-drain");
                fillByteBudget();
                advance(14);
            }
            case 5 -> {
                if (!freshNativeFont()) { return; }
                armQueuedRetirement();
                advance(6);
            }
            case 6 -> {
                if (!drainedAndFresh()) { return; }
                if (++cycles < STRESS_CYCLES) { advance(5); }
                else {
                    require(ALL_VIEWS.size() >= STRESS_CYCLES && TEXTURE_IDS.size() == 128,
                            "129 actual render/retire cycles reused the finite128 native texture IDs");
                    gate("129-real-world-render-retire-cycles-one-world-finite-native-texture-slots");
                    healthyReloadFont = new Held(latestNativeFont, FormulaGlyphs.source(latestNativeFont), NATIVE_VIEWS.get(latestNativeFont));
                    minecraft.options.forceUnicodeFont().set(true);
                    minecraft.options.languageCode = "de_de";
                    minecraft.getLanguageManager().setSelected("de_de");
                    reload = minecraft.reloadResourcePacks();
                    advance(15);
                }
            }
            case 7 -> throw new IllegalStateException("Direct panorama must run from tick outside the frame");
            case 8 -> {
                if (!drainedAndFresh()) { return; }
                Path shots = sibling("-lifetime-success-panorama").resolve("screenshots");
                for (int i = 0; i < 6; i++) { if (!Files.isRegularFile(shots.resolve("panorama_" + i + ".png"))) { return; } }
                gate("actual-successful-six-face-panorama-retains-until-next-completed-frame");
                directPending = true;
                directFailure = true;
                advance(9);
            }
            case 9 -> throw new IllegalStateException("Failure panorama must run from tick outside the frame");
            case 15 -> {
                if (!reload.isDone()) { return; }
                reload.join();
                healthyReloadVisitPoint = nativeVisits;
                advance(16);
            }
            case 16 -> {
                if (nativeVisits <= healthyReloadVisitPoint) { return; }
                if (!Float.isFinite(reloadProseBottom) || !Float.isFinite(reloadMathTop)) { return; }
                require(reloadProseBottom <= reloadMathTop, "actual alternate-font prose and formula rows do not overlap after reload");
                require(FormulaGlyphs.source(healthyReloadFont.font()) == healthyReloadFont.source()
                                && NATIVE_VIEWS.get(healthyReloadFont.font()) == healthyReloadFont.view()
                                && !healthyReloadFont.view().isClosed() && FormulaGlyphs.signFrames().mayAdmit(),
                        "actual native rendering after font/language reload keeps the active font and DynamicTexture view");
                require(minecraft.options.forceUnicodeFont().get() && minecraft.options.languageCode.equals("de_de"),
                        "alternate native font and language are active during the post-reload render");
                advance(17);
                Screenshot.takeScreenshot(minecraft.gameRenderer.mainRenderTarget(), image -> {
                    try (image) { image.writeToFile(sibling("-lifetime-healthy-reload.png")); }
                    catch (IOException error) { throw new IllegalStateException("Cannot save healthy sign reload proof", error); }
                    minecraft.execute(() -> {
                        gate("active-font-language-reload-native-render-same-font-view-bounded-glyphs");
                        directPending = true;
                        directFailure = false;
                        advance(7);
                    });
                });
            }
            case 17 -> { /* Screenshot callback advances to the actual direct-render call. */ }
            case 10 -> {
                poisoned("title forced-frame return");
                gate("caught-native-panorama-failure-retains-queued-font-and-view-across-title-forced-frame");
                reload = minecraft.reloadResourcePacks();
                advance(11);
            }
            case 11 -> {
                if (!reload.isDone()) { return; }
                reload.join();
                poisoned("actual resource reload");
                gate("poisoned-font-and-view-retained-through-actual-resource-reload");
                minecraft.disconnectFromWorld(Component.literal("MineTeX sign lifetime reconnect"));
                advance(12);
            }
            case 12 -> {
                if (!(minecraft.gui.screen() instanceof TitleScreen title) || minecraft.level != null) { return; }
                poisoned("actual disconnect");
                gate("poisoned-font-and-view-retained-through-actual-disconnect");
                advance(13);
                createWorld(minecraft, title, "replacement");
            }
            case 13 -> {
                if (minecraft.player == null || minecraft.level == null || minecraft.gui.screen() != null) { return; }
                require(minecraft.level != firstLevel.get(), "actual replacement integrated world installed");
                poisoned("actual replacement world and native setLevel");
                gate("poison-and-admission-block-survive-actual-world-replacement");
                require(cycles == STRESS_CYCLES && byteBudgetPassed && faultInjected && retiredNativeVisits > 0,
                        "all lifecycle phases actually ran before shutdown is armed");
                shutdownReady = true;
                gate("awaiting-actual-renderer-and-texture-manager-shutdown-no-PASS-yet");
                minecraft.stop();
            }
            case 14 -> {
                if (FormulaGlyphs.retiredSignCount() != 0 || !freshNativeFont()) { return; }
                for (FontDescription font : budgetFonts) {
                    require(FormulaGlyphs.source(font) == null, "actual frame drained every byte-budget font lookup");
                }
                require(held.view().isClosed() && FormulaGlyphs.signBytes() <= 8L * 1024 * 1024,
                        "byte-budget retirement closed the old native view and permits bounded fresh rendering");
                byteBudgetPassed = true;
                gate("8MiB-byte-cap-refusal-before128-count-and-actual-frame-drain");
                advance(5);
            }
            default -> throw new IllegalStateException("Unknown lifetime stage " + stage);
        }
    }

    private static void fillBudget() {
        List<FontDescription> fonts = new ArrayList<>();
        require(freshNativeFont(), "budget starts from an actual currently rendered sign font");
        held = new Held(latestNativeFont, FormulaGlyphs.source(latestNativeFont), NATIVE_VIEWS.get(latestNativeFont));
        fonts.add(latestNativeFont);
        int serial = 0;
        while (FormulaGlyphs.signCount() < 128) {
            int before = FormulaGlyphs.signCount();
            FontDescription font = FormulaGlyphs.registerSign("x+" + serial++, 90).orElseThrow();
            require(FormulaGlyphs.signCount() == before + 1, "each distinct never-submitted budget formula consumes exactly one entry");
            fonts.add(font);
            ALL_FONTS.add(font);
            require(FormulaGlyphs.signBytes() <= 8L * 1024 * 1024, "aggregate retained sign raster bytes stay within8MiB");
        }
        long bytes = FormulaGlyphs.signBytes();
        require(fonts.size() == 128 && FormulaGlyphs.registerSign("x+999999", 90).isEmpty(), "129th distinct registration is refused");
        require(FormulaGlyphs.signCount() == 128 && FormulaGlyphs.signBytes() == bytes, "refusal does not change admitted count/bytes");
        budgetFonts = List.copyOf(fonts);
        FormulaGlyphs.retireSigns();
        require(FormulaGlyphs.signCount() == 0 && FormulaGlyphs.retiredSignCount() == 128 && FormulaGlyphs.signBytes() == bytes,
                "all128 entries including127 never submitted remain counted while retired");
        for (FontDescription font : fonts) { require(FormulaGlyphs.source(font) != null, "retired budget entry remains available to font lookup"); }
        FormulaGlyphs.beginSigns();
        require(!FormulaGlyphs.signFrames().mayAdmit() && FormulaGlyphs.registerSign("x+999999", 90).isEmpty(),
                "new session cannot bypass128 pending retired entries");
    }

    private static void fillByteBudget() {
        require(freshNativeFont() && FormulaGlyphs.retiredSignCount() == 0,
                "byte-cap phase starts after actual count-budget drain with admission open");
        held = new Held(latestNativeFont, FormulaGlyphs.source(latestNativeFont), NATIVE_VIEWS.get(latestNativeFont));
        List<FontDescription> fonts = new ArrayList<>();
        fonts.add(latestNativeFont);
        boolean refusedForBytes = false;
        FormulaRenderer probe = new FormulaRenderer();
        try {
            for (int serial = 0; serial < 128; serial++) {
                String source = byteBudgetSource(serial);
                var rendered = probe.render(source);
                require(rendered.isPresent(), "byte-cap candidate independently passes core source/raster limits; index=" + serial);
                var image = rendered.orElseThrow().image();
                long candidateBytes = 4L * image.getWidth() * image.getHeight();
                float scale = Math.min(16.0f / image.getHeight(), 200.0f / image.getWidth());
                require(image.getWidth() * scale + 1 <= 90,
                        "independently measured byte-cap candidate fits the sign profile; index=" + serial);
                int beforeCount = FormulaGlyphs.signCount();
                long beforeBytes = FormulaGlyphs.signBytes();
                require(beforeCount < 128 && FormulaGlyphs.retiredSignCount() == 0 && FormulaGlyphs.signFrames().mayAdmit(),
                        "byte-cap attempt cannot be refused for count, retirement or closed admission");
                var font = FormulaGlyphs.registerSign(source, 90);
                if (font.isEmpty()) {
                    require(beforeBytes + candidateBytes > 8L * 1024 * 1024,
                            "actual refusal is explained by independently measured raster bytes exceeding8MiB");
                    require(FormulaGlyphs.signCount() == beforeCount && FormulaGlyphs.signBytes() == beforeBytes,
                            "byte-cap refusal changes neither admitted count nor bytes");
                    byteRefusalCount = beforeCount;
                    byteRefusalBefore = beforeBytes;
                    byteRefusalCandidate = candidateBytes;
                    refusedForBytes = true;
                    break;
                }
                require(beforeBytes + candidateBytes <= 8L * 1024 * 1024
                                && FormulaGlyphs.signCount() == beforeCount + 1
                                && FormulaGlyphs.signBytes() == beforeBytes + candidateBytes,
                        "actual admitted candidate accounts for its independent raster payload within8MiB");
                fonts.add(font.orElseThrow());
                ALL_FONTS.add(font.orElseThrow());
            }
        } finally {
            probe.clear();
        }
        require(refusedForBytes && fonts.size() == FormulaGlyphs.signCount() && fonts.size() < 128,
                "actual byte exhaustion occurred before entry exhaustion, with every admitted font tracked");
        budgetFonts = List.copyOf(fonts);
        long bytes = FormulaGlyphs.signBytes();
        FormulaGlyphs.retireSigns();
        require(FormulaGlyphs.signCount() == 0 && FormulaGlyphs.retiredSignCount() == fonts.size()
                        && FormulaGlyphs.signBytes() == bytes,
                "byte-budget payload remains counted until a real completed frame drains it");
        for (FontDescription font : fonts) { require(FormulaGlyphs.source(font) != null, "retired byte-budget font remains resolvable"); }
        FormulaGlyphs.beginSigns();
        require(!FormulaGlyphs.signFrames().mayAdmit() && FormulaGlyphs.registerSign("x+999999", 90).isEmpty(),
                "pending byte-budget resources block fresh-session registration");
        log("byte refusal before-count=" + byteRefusalCount + "; before-bytes=" + byteRefusalBefore
                + "; candidate-bytes=" + byteRefusalCandidate);
    }

    private static String byteBudgetSource(int serial) {
        String leaf = "x".repeat(45);
        String quarter = "\\frac{" + leaf + "}{" + leaf + "}";
        String half = "\\frac{" + quarter + "}{" + quarter + "}";
        return "\\frac{" + half + "}{" + half + "}_{" + serial + "}";
    }

    private static void panorama(Minecraft minecraft) {
        require(freshNativeFont(), "direct panorama begins with a currently rendered native sign font");
        directPending = false;
        directRunning = true;
        faultNext = directFailure;
        armQueuedRetirement();
        Path folder = sibling(directFailure ? "-lifetime-failed-panorama" : "-lifetime-success-panorama");
        write(folder.resolve("fixture.txt"), "Actual native4096x4096 panorama; no renderer substitution.\n");
        int before = nativeVisits;
        Component result;
        try { result = minecraft.grabPanoramixScreenshot(folder.toFile()); }
        finally { directRunning = false; }
        require(!retireNext && held != null, "actual direct render queued and retired formula FCS");
        if (directFailure) {
            require(faultInjected && key(result).equals("screenshot.failure"), "native panorama caught the unique after-queue exception");
            poisoned("immediately after actual failed direct panorama");
            minecraft.setScreenAndShow(new TitleScreen());
            poisoned("immediately after actual title renderFrame(false)");
            advance(10);
        } else {
            require(key(result).equals("screenshot.success") && nativeVisits > before && retiredNativeVisits > 0,
                    "actual panorama completed native sign preparation and returned success");
            retained("successful direct panorama before any next completed frame");
            advance(8);
        }
    }

    private static void armQueuedRetirement() {
        held = null;
        retiredNativeVisits = 0;
        retireNext = true;
    }

    private static boolean freshNativeFont() {
        return latestNativeFont != null && FormulaGlyphs.source(latestNativeFont) != null
                && !NATIVE_VIEWS.get(latestNativeFont).isClosed() && FormulaGlyphs.signFrames().mayAdmit();
    }

    private static boolean drainedAndFresh() {
        if (held == null || FormulaGlyphs.retiredSignCount() != 0 || !freshNativeFont()) { return false; }
        require(retiredNativeVisits > 0, "real native late preparation consumed the queued retired glyph before drain");
        require(FormulaGlyphs.source(held.font()) == null && held.view().isClosed(), "completed actual frame removed old font lookup and closed old view");
        require(!latestNativeFont.equals(held.font()) && NATIVE_VIEWS.get(latestNativeFont) != held.view(),
                "actual next world rendering uses a fresh font identity and fresh native view");
        return true;
    }

    private static void retained(String operation) {
        require(held != null && FormulaGlyphs.source(held.font()) == held.source() && !held.view().isClosed(),
                operation + ": same retired font lookup and native texture view remain usable");
    }

    private static void poisoned(String operation) {
        retained(operation);
        require(FormulaGlyphs.signFrames().isPoisoned() && FormulaGlyphs.retiredSignCount() > 0,
                operation + ": poison remains latched with retired entries");
        FormulaGlyphs.beginSigns();
        require(!FormulaGlyphs.signFrames().mayAdmit() && FormulaGlyphs.registerSign("x+999999", 90).isEmpty(),
                operation + ": neither new-session call nor registration bypasses poison");
    }

    public static void rendererClosed(boolean gameRenderer) {
        if (!enabled() || !started) { return; }
        if (gameRenderer) { gameRendererClosed = true; }
        else { levelRendererClosed = true; }
    }

    /** The only success marker is written after native renderer closure and production final release. */
    public static void textureShutdown() {
        if (!enabled() || !started || !shutdownReady) { return; }
        require(gameRendererClosed && levelRendererClosed, "both native world renderers completed close before texture-manager close");
        require(FormulaGlyphs.signCount() == 0 && FormulaGlyphs.retiredSignCount() == 0 && FormulaGlyphs.signBytes() == 0,
                "production shutdown released even poisoned active/retired sign entries");
        for (FontDescription font : ALL_FONTS) { require(FormulaGlyphs.source(font) == null, "shutdown removed every observed/registered sign font lookup"); }
        for (GpuTextureView view : ALL_VIEWS) { require(view.isClosed(), "shutdown closed every actual observed native sign view"); }
        require(FormulaGlyphs.signFrames().isPoisoned() && !FormulaGlyphs.signFrames().mayAdmit(), "shutdown preserves poison and permanently stops admission");
        gate("actual-shutdown-after-both-renderers-released-all-poisoned-fonts-and-views");
        write(evidence.resolveSibling(evidence.getFileName() + ".lifetime.passed"),
                "LIFETIME PASS: native queued-FCS retirement and same-view late preparation;128 admission/retired cap; "
                + "actual8MiB byte-cap exhaustion before128 entries with independently measured supported rasters and real-frame drain; "
                + "129 actual render/retire cycles in one world; finite128 texture IDs; actual native success/failure panorama; "
                + "poison retained across title forced frame/resource reload/disconnect/new world; actual shutdown clears all fonts/views. "
                + "Arbitrary mod render routes and visual legibility are not established by this mode.\n");
        log("LIFETIME PASS after actual shutdown; cycles=" + cycles + "; nativeTextureIDs=" + TEXTURE_IDS.size());
    }

    private static boolean signFont(FontDescription font) {
        return font instanceof FontDescription.Resource resource && resource.id().getNamespace().equals("minetex")
                && resource.id().getPath().startsWith("sign-font/");
    }

    private static String key(Component component) {
        return component.getContents() instanceof TranslatableContents contents ? contents.getKey() : "";
    }

    private static void createWorld(Minecraft minecraft, TitleScreen title, String suffix) {
        minecraft.createWorldOpenFlows().createFreshLevel("sign-lifetime-" + suffix + "-" + System.currentTimeMillis(),
                new LevelSettings("MineTeX sign lifetime", GameType.CREATIVE,
                        new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT),
                new WorldOptions(8675309L, false, false), WorldPresets::createTestWorldDimensions, title);
    }

    private static ServerPlayer serverPlayer(Minecraft minecraft) {
        return minecraft.getSingleplayerServer().getPlayerList().getPlayer(minecraft.player.getUUID());
    }

    private static <T> CompletableFuture<T> onServer(Minecraft minecraft, Supplier<T> work) {
        CompletableFuture<T> result = new CompletableFuture<>();
        minecraft.getSingleplayerServer().execute(() -> {
            try { result.complete(work.get()); }
            catch (Throwable error) { result.completeExceptionally(error); }
        });
        return result;
    }

    private static void advance(int next) { stage = next; frames = 0; deadline = System.nanoTime() + 120_000_000_000L; }
    private static Path sibling(String suffix) { return evidence.resolveSibling(evidence.getFileName().toString().replace(".png", suffix)); }
    private static void gate(String name) {
        GATES.add(name);
        write(sibling("-lifetime.json"), "{\n  \"scope\": \"actual-runtime-lifetime\",\n  \"cycles\": " + cycles
                + ",\n  \"native_texture_ids\": " + TEXTURE_IDS.size()
                + ",\n  \"byte_refusal_before_count\": " + byteRefusalCount
                + ",\n  \"byte_refusal_before_bytes\": " + byteRefusalBefore
                + ",\n  \"byte_refusal_candidate_bytes\": " + byteRefusalCandidate + ",\n  \"gates\": [\n    "
                + String.join(",\n    ", GATES.stream().map(gate -> "\"" + gate + "\"").toList()) + "\n  ]\n}\n");
        log(name);
    }
    private static void write(Path path, String text) {
        try { Files.createDirectories(path.getParent()); Files.writeString(path, text); }
        catch (IOException error) { throw new IllegalStateException("Cannot write sign lifetime evidence", error); }
    }
    private static void require(boolean condition, String message) {
        if (!condition) { throw new IllegalStateException("MINETEX_SIGN_LIFETIME FAIL: " + message); }
    }
    private static void log(String message) { System.out.println("MINETEX_SIGN_LIFETIME " + message); }
    private record Held(FontDescription font, GlyphSource source, GpuTextureView view) {}
}
