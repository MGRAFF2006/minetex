package dev.minetex.signsmoke;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.minetex.client.FormulaGlyphs;
import dev.minetex.core.FormulaRenderer;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.NarratorStatus;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CeilingHangingSignBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.WallHangingSignBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** First world slice only: rendering, native fallback and server source, not a full sign support gate. */
public final class SignSmokeHarness {
    private static final String MINECRAFT = System.getProperty("minetex.fixture.minecraft");
    private enum Case {
        FIT, PLAIN, DENSE, REFUSED_WITH_VALID, PLAIN_OVERWIDE,
        FIT_RED, FIT_BLACK, FIT_UNLIT, FIT_NIGHT, FIT_FAR, FIT_SCOPE, FIT_THIRD,
        INVALID, UNSUPPORTED, OVERSIZED, OBFUSCATED
    }
    private static final Case[] WORLD_CASES = {Case.FIT, Case.PLAIN, Case.DENSE, Case.REFUSED_WITH_VALID, Case.PLAIN_OVERWIDE};
    private static final Case[] DETAIL_CASES = {Case.FIT_RED, Case.FIT_BLACK, Case.FIT_UNLIT, Case.FIT_NIGHT,
            Case.FIT_FAR, Case.FIT_SCOPE, Case.FIT_THIRD, Case.INVALID, Case.UNSUPPORTED, Case.OVERSIZED, Case.OBFUSCATED};
    private static final String[] NAMES = {"standing", "wall", "hanging", "wall-hanging"};
    private static final String[] FORMULAS = {"\\frac1i", "x^2", "\\int x", "\\begin{pmatrix}1&2\\\\3&4\\end{pmatrix}"};
    private static final String OVERWIDE = "x+".repeat(8) + "x";
    private static final double[] DISTANCES = {1, 2, 4, 2};
    private static final List<String> CAPTURED = new ArrayList<>();
    private static boolean started;
    private static boolean initializing;
    private static boolean stepping;
    private static boolean capturing;
    private static int stage;
    private static int frames;
    private static int caseIndex;
    private static int view;
    private static int captures;
    private static long deadline;
    private static Path evidence;
    private static BlockPos pos;
    private static Vec3 eyeTarget;
    private static CompletableFuture<?> serverWork;
    private static CompletableFuture<Void> healthyReload;
    private static boolean reloadComplete;
    private static boolean completedWorldFrame;
    private static int completedWorldFrames;
    private static int reloadFrame;

    private SignSmokeHarness() {}

    public static boolean enabled() {
        return !"1".equals(System.getenv("MINETEX_SIGN_LIFETIME"))
                && !"1".equals(System.getenv("MINETEX_SIGN_INTERACTION"));
    }

    private static boolean details() { return "1".equals(System.getenv("MINETEX_SIGN_DETAILS")); }
    public static boolean reloadVisual() { return "1".equals(System.getenv("MINETEX_SIGN_RELOAD_VISUAL")); }

    public static void beginFrame() {
        if (reloadVisual()) { completedWorldFrame = false; }
    }

    public static void completedWorldFrame() {
        if (reloadVisual()) { completedWorldFrame = true; completedWorldFrames++; }
    }
    private static Case[] cases() { return details() ? DETAIL_CASES : WORLD_CASES; }
    private static boolean fit() {
        return switch (currentCase()) {
            case FIT, FIT_RED, FIT_BLACK, FIT_UNLIT, FIT_NIGHT, FIT_FAR, FIT_SCOPE, FIT_THIRD -> true;
            default -> false;
        };
    }
    private static boolean scope() { return currentCase() == Case.FIT_SCOPE || currentCase() == Case.FIT_THIRD; }
    private static boolean glowing() { return currentCase() != Case.FIT_UNLIT && currentCase() != Case.FIT_NIGHT; }
    private static DyeColor dye() {
        return currentCase() == Case.FIT_RED ? DyeColor.RED : currentCase() == Case.FIT_BLACK ? DyeColor.BLACK : DyeColor.WHITE;
    }
    private static double distance() {
        return currentCase() == Case.FIT_FAR || currentCase() == Case.FIT_BLACK || scope() ? 17 : DISTANCES[angle()];
    }

    public static void tick(Minecraft minecraft) {
        if (started || initializing || !minecraft.isGameLoadFinished() || minecraft.gui.overlay() != null) { return; }
        require(minecraft.gui.screen() == null || !minecraft.gui.screen().getClass().getSimpleName().equals("LoadingErrorScreen"),
                "no loader error screen");
        if (!(minecraft.gui.screen() instanceof TitleScreen title)) { return; }
        initializing = true;
        require(minecraft.gameDirectory.toPath().toAbsolutePath().normalize().toString().contains("sign-smoke-" + MINECRAFT),
                "isolated sign game directory");
        require(net.minecraft.SharedConstants.getCurrentVersion().id().equals(MINECRAFT), "exact Minecraft version");
        var device = RenderSystem.getDevice().getDeviceInfo();
        require(device.name().toLowerCase(Locale.ROOT).contains("llvmpipe"), "installed software llvmpipe graphics device");
        evidence = Path.of(System.getProperty("minetex.signSmoke.screenshot", "build/sign-smoke/" + MINECRAFT + "/client.png")).toAbsolutePath();
        write(sibling("-backend.txt"), "backend=" + device.backendName() + "\ndevice=" + device.name()
                + "\ndriver=" + device.driverInfo() + "\n");
        minecraft.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
        minecraft.options.narrator().set(NarratorStatus.OFF);
        minecraft.options.guiScale().set(2);
        minecraft.options.renderDistance().set(2);
        minecraft.options.simulationDistance().set(2);
        minecraft.options.fov().set(70);
        minecraft.options.fovEffectScale().set(0.0);
        minecraft.options.bobView().set(false);
        minecraft.options.setCameraType(CameraType.FIRST_PERSON);
        minecraft.resizeGui();
        SignSubmitTrace.rejectBlankTexture();
        rejectBlankScreenInk();
        var wide = new FormulaRenderer().render(OVERWIDE);
        require(wide.isPresent(), "sign-overwide negative control remains core-renderable");
        var raster = wide.orElseThrow().image();
        float scale = Math.min(16.0f / raster.getHeight(), 200.0f / raster.getWidth());
        require(raster.getWidth() * scale + 1 > 90, "negative control exceeds both sign widths without hitting core raster limits");
        log("natural TitleScreen; backend=" + device.backendName() + "; device=" + device.name());
        started = true;
        advance(0);
        minecraft.createWorldOpenFlows().createFreshLevel("sign-world-" + System.currentTimeMillis(),
                new LevelSettings("MineTeX sign world fixture", GameType.CREATIVE,
                        new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT),
                new WorldOptions(8675309L, false, false), WorldPresets::createTestWorldDimensions, title);
        initializing = false;
    }

    public static void frame(Minecraft minecraft) {
        if (!started || initializing || stepping || stage == 99) { return; }
        require(System.nanoTime() < deadline, "stage " + stage + " and its asynchronous capture complete before deadline");
        if (capturing) { return; }
        stepping = true;
        try { step(minecraft); }
        finally { stepping = false; }
    }

    private static void step(Minecraft minecraft) {
        require(System.nanoTime() < deadline, "stage " + stage + " completes before deadline");
        if (++frames < 12 || minecraft.gui.overlay() != null) { return; }
        switch (stage) {
            case 0 -> {
                if (minecraft.player == null || minecraft.level == null || minecraft.gui.screen() != null) { return; }
                require(minecraft.getSingleplayerServer() != null, "actual integrated server");
                require(FormulaGlyphs.signFrames().mayAdmit(), "real world installation opened sign admission");
                require(minecraft.font.width(Component.literal("\\(\\frac1i\\)")) == 57,
                        "actual loaded default font measures fraction source at 57px, within hanging-sign 60px entry width");
                if (!minecraft.gui.hud.isHidden()) { minecraft.gui.hud.toggle(); }
                minecraft.player.setNoGravity(true);
                minecraft.player.getAbilities().flying = true;
                serverWork = onServer(minecraft, () -> {
                    ServerPlayer player = serverPlayer(minecraft);
                    player.setNoGravity(true);
                    player.getAbilities().flying = true;
                    player.level().dimensionType().defaultClock().ifPresent(clock -> {
                        player.level().clockManager().setTotalTicks(clock, 6000);
                        player.level().clockManager().setPaused(clock, true);
                    });
                    BlockPos anchor = player.blockPosition().above(4);
                    // Clear a tiny air stage; support-free wall variants expose their otherwise occluded backs.
                    for (BlockPos cell : BlockPos.betweenClosed(anchor.offset(-2, -2, -2), anchor.offset(2, 2, 2))) {
                        player.level().setBlock(cell, Blocks.AIR.defaultBlockState(), 2);
                    }
                    return anchor;
                });
                advance(1);
            }
            case 1 -> {
                if (!serverWork.isDone()) { return; }
                pos = (BlockPos) serverWork.join();
                install(minecraft);
            }
            case 2 -> {
                if (!serverWork.isDone()) { return; }
                serverWork.join();
                if (!(minecraft.level.getBlockEntity(pos) instanceof SignBlockEntity sign) || !matches(sign)) { return; }
                view = reloadVisual() ? 1 : 0; // The narrow reload proof uses the established front2m FIT view.
                move(minecraft);
            }
            case 3 -> {
                if (!serverWork.isDone()) { return; }
                serverWork.join();
                if (scope()) {
                    if (!minecraft.player.getMainHandItem().is(Items.SPYGLASS)) { return; }
                    minecraft.options.keyUse.setDown(true);
                    minecraft.gameMode.useItem(minecraft.player, InteractionHand.MAIN_HAND);
                }
                double feetY = eyeTarget.y - minecraft.player.getEyeHeight();
                minecraft.player.absSnapTo(eyeTarget.x, feetY, eyeTarget.z, yaw(), 0);
                advance(4);
            }
            case 4 -> {
                if (reloadVisual() && !reloadComplete) {
                    minecraft.options.forceUnicodeFont().set(true);
                    minecraft.options.languageCode = "de_de";
                    minecraft.getLanguageManager().setSelected("de_de");
                    healthyReload = minecraft.reloadResourcePacks();
                    advance(7);
                    return;
                }
                if (reloadVisual() && (!completedWorldFrame || completedWorldFrames < reloadFrame + 2)) { return; }
                List<SignSubmitTrace.Row> rows = SignSubmitTrace.rows(pos);
                if (rows.size() != 8) { return; }
                require(minecraft.level.getBlockEntity(pos) instanceof SignBlockEntity sign && matches(sign),
                        "client block entity still retains exact raw source after actual rendering");
                if (currentCase() != Case.FIT_THIRD) {
                    require(minecraft.gameRenderer.mainCamera().position().distanceTo(eyeTarget) < 0.03,
                            "actual camera reached staged eye position");
                }
                require(!scope() || minecraft.player.isScoping(), "native spyglass use reached actual client state");
                require(minecraft.options.fov().get() == 70, "fixed FOV70");
                checkRows(minecraft, rows);
                capture(minecraft, rows);
            }
            case 7 -> {
                if (!healthyReload.isDone()) { return; }
                healthyReload.join();
                reloadComplete = true;
                reloadFrame = completedWorldFrames;
                // Restage both server and client eye positions only after the native reload finishes.
                move(minecraft);
            }
            case 8 -> {
                if (!serverWork.isDone()) { return; }
                serverWork.join();
                minecraft.disconnectFromWorld(Component.literal("MineTeX targeted sign reload complete"));
                advance(9);
            }
            case 9 -> {
                if (!(minecraft.gui.screen() instanceof TitleScreen)) { return; }
                require(FormulaGlyphs.signCount() == 0 && FormulaGlyphs.retiredSignCount() == 0,
                        "targeted reload world resources drained after actual disconnect");
                write(evidence.resolveSibling(evidence.getFileName() + ".reload-visual.passed"),
                        "RELOAD_VISUAL PASS: actual font/language reload, restaged camera, completed native world frame; "
                        + "custom formula native bounds/uploaded ink/projected screenshot ink; old sky-ground baseline rejected.\n");
                log("RELOAD_VISUAL PASS");
                advance(99);
                minecraft.execute(minecraft::stop);
            }
            case 5 -> {
                if (!(minecraft.gui.screen() instanceof TitleScreen)) { return; }
                require(FormulaGlyphs.signCount() == 0 && FormulaGlyphs.retiredSignCount() == 0,
                        "ordinary real disconnect retired and drained sign resources");
                require(!FormulaGlyphs.signFrames().mayAdmit(), "world teardown stopped sign admission");
                int expected = details() ? 88 : 64;
                require(captures == expected && new HashSet<>(CAPTURED).size() == expected, "all distinct planned world captures completed");
                String profile = details() ? "details" : "world-slice";
                write(sibling("-" + profile + ".json"), "{\n  \"scope\": \"" + profile + "\",\n  \"minecraft\": \"" + MINECRAFT + "\",\n  \"captures\": [\n    "
                        + String.join(",\n    ", CAPTURED.stream().map(name -> "\"" + name + "\"").toList()) + "\n  ]\n}\n");
                write(evidence.resolveSibling(evidence.getFileName() + "." + profile + ".passed"),
                        details() ? "DETAILS_SLICE PASS: exact " + MINECRAFT + "; four variants/both faces; native dye/darkening/world light; "
                        + "red glow; black glow beyond16m; unlit day/night; ordinary far outline suppression; actual first/third-person "
                        + "spyglass outline policy; malformed/unsupported/oversized/obfuscated complete raw fallback. "
                        + "Captures require visual review; no beyond4m readability claim. Other sign acceptance modes remain separate.\n"
                        : "WORLD_SLICE PASS: exact " + MINECRAFT + "; natural startup; software backend recorded; four server-created sign variants; "
                        + "both faces; FIT1/2/4m and oblique; actual submitted FCS/native bounds/outline/native texture ink/screenshot ink; "
                        + "plain/dense/refused-with-valid/plain-overwide native fallback; raw server contents; ordinary disconnect. "
                        + "NOT VERIFIED: editors, filtering, invalid/unsupported/oversized cases, reload/chunk unload, "
                        + "non-glow/lighting, budget/late-retired-font, direct panorama/failure, installed production.\n");
                log((details() ? "DETAILS_SLICE" : "WORLD_SLICE") + " PASS captures=" + captures + "; broader sign acceptance remains unverified");
                advance(99);
                minecraft.execute(minecraft::stop);
            }
            case 6 -> {
                if (!serverWork.isDone()) { return; }
                serverWork.join();
                int views = currentCase() == Case.FIT ? 8 : 2;
                if (++view < views) { move(minecraft); }
                else if (++caseIndex < NAMES.length * cases().length) { install(minecraft); }
                else {
                    minecraft.options.keyUse.setDown(false);
                    if (minecraft.player.isUsingItem()) { minecraft.gameMode.releaseUsingItem(minecraft.player); }
                    minecraft.disconnectFromWorld(Component.literal("MineTeX sign world fixture complete"));
                    advance(5);
                }
            }
            default -> throw new IllegalStateException("Unknown sign fixture stage " + stage);
        }
    }

    private static int variant() { return caseIndex / cases().length; }
    private static Case currentCase() { return cases()[caseIndex % cases().length]; }
    private static int face() { return currentCase() == Case.FIT ? view / 4 : view; }
    private static int angle() { return currentCase() == Case.FIT ? view % 4 : 1; }

    private static String[] source(int face) {
        String label = face == 0 ? "Front" : "Back";
        String formula = "\\(" + FORMULAS[variant()] + "\\)";
        return switch (currentCase()) {
            case FIT, FIT_RED, FIT_BLACK, FIT_UNLIT, FIT_NIGHT, FIT_FAR, FIT_SCOPE, FIT_THIRD, OBFUSCATED -> new String[]{label, formula, "", ""};
            case PLAIN -> new String[]{label, "plain 2", "", ""};
            case DENSE -> new String[]{formula, "row 2", "row 3", "row 4"};
            case REFUSED_WITH_VALID -> new String[]{"\\(" + OVERWIDE + "\\)", "\\(x^2\\)", "", ""};
            case PLAIN_OVERWIDE -> new String[]{"Plain first line keeps native clipping and wrapping ".repeat(3), label, "", ""};
            case INVALID -> new String[]{label, "\\(\\frac{a}{\\)", "", ""};
            case UNSUPPORTED -> new String[]{label, "\\(\\input{bad}\\)", "", ""};
            case OVERSIZED -> new String[]{label, "\\(" + "x".repeat(513) + "\\)", "", ""};
        };
    }

    private static Component component(int face, int row) {
        var text = Component.literal(source(face)[row]);
        return currentCase() == Case.OBFUSCATED && row == 0 ? text.withStyle(ChatFormatting.OBFUSCATED) : text;
    }

    private static BlockState block() {
        return switch (variant()) {
            case 0 -> Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 0);
            case 1 -> Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, Direction.SOUTH);
            case 2 -> Blocks.OAK_HANGING_SIGN.defaultBlockState().setValue(CeilingHangingSignBlock.ROTATION, 0);
            case 3 -> Blocks.OAK_WALL_HANGING_SIGN.defaultBlockState().setValue(WallHangingSignBlock.FACING, Direction.SOUTH);
            default -> throw new IllegalStateException("Unknown sign variant");
        };
    }

    private static void install(Minecraft minecraft) {
        serverWork = onServer(minecraft, () -> {
            ServerPlayer player = serverPlayer(minecraft);
            player.level().dimensionType().defaultClock().ifPresent(clock -> {
                player.level().clockManager().setTotalTicks(clock, currentCase() == Case.FIT_NIGHT ? 18000 : 6000);
                player.level().clockManager().setPaused(clock, true);
            });
            player.level().setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            player.level().setBlock(pos, block(), 2);
            require(player.level().getBlockEntity(pos) instanceof SignBlockEntity, "server created correct sign block entity");
            SignBlockEntity sign = (SignBlockEntity) player.level().getBlockEntity(pos);
            for (int face = 0; face < 2; face++) {
                SignText.Mutable text = SignText.EMPTY.asMutable().setColor(dye()).setTextGlowing(glowing());
                for (int row = 0; row < 4; row++) { text.setLine(row, component(face, row)); }
                sign.setText(text.asImmutable(), face == 0 ? SignTextSlot.FRONT : SignTextSlot.BACK);
            }
            require(matches(sign), "actual server stores exact raw sign messages on both faces");
            return true;
        });
        advance(2);
    }

    private static boolean matches(SignBlockEntity sign) {
        if (!sign.getBlockState().is(block().getBlock())) { return false; }
        for (int face = 0; face < 2; face++) {
            SignText text = sign.getText(face == 0 ? SignTextSlot.FRONT : SignTextSlot.BACK);
            if (text.getColor() != dye() || text.hasGlowingText() != glowing()) { return false; }
            List<Component> messages = text.getMessages(false);
            String[] lines = source(face);
            for (int row = 0; row < 4; row++) {
                if (!messages.get(row).getString().equals(lines[row])) { return false; }
            }
        }
        return true;
    }

    private static Vec3 faceCenter() {
        double y = variant() == 0 ? 5.0 / 6 : variant() == 1 ? 25.0 / 48 : 0.305;
        double z = variant() == 1 ? 0.0625 : 0.5;
        double offset = variant() < 2 ? 0.046666667 : 0.073;
        return new Vec3(pos.getX() + 0.5, pos.getY() + y, pos.getZ() + z + (face() == 0 ? offset : -offset));
    }

    private static void move(Minecraft minecraft) {
        double radians = angle() == 3 ? Math.toRadians(35) : 0;
        double distance = distance();
        minecraft.options.setCameraType(currentCase() == Case.FIT_THIRD ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
        minecraft.options.keyUse.setDown(false);
        if (minecraft.player.isUsingItem()) { minecraft.gameMode.releaseUsingItem(minecraft.player); }
        eyeTarget = faceCenter().add(Math.sin(radians) * distance, 0, (face() == 0 ? 1 : -1) * Math.cos(radians) * distance);
        serverWork = onServer(minecraft, () -> {
            ServerPlayer player = serverPlayer(minecraft);
            player.teleportTo(eyeTarget.x, eyeTarget.y - player.getEyeHeight(), eyeTarget.z);
            player.absSnapRotationTo(yaw(), 0);
            player.setItemInHand(InteractionHand.MAIN_HAND, scope() ? new ItemStack(Items.SPYGLASS) : ItemStack.EMPTY);
            player.inventoryMenu.broadcastChanges();
            return true;
        });
        advance(3);
    }

    private static float yaw() {
        Vec3 delta = faceCenter().subtract(eyeTarget);
        return (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
    }

    private static void checkRows(Minecraft minecraft, List<SignSubmitTrace.Row> rows) {
        int width = variant() < 2 ? 90 : 60;
        int lineHeight = variant() < 2 ? 10 : 9;
        for (int face = 0; face < 2; face++) {
            ScreenRectangle previous = null;
            int formulaCount = 0;
            for (int index = 0; index < 4; index++) {
                SignSubmitTrace.Row row = rows.get(face * 4 + index);
                require(row.face() == face && row.index() == index, "actual native front/back row order");
                int dark = SignColors.dark(dye(), glowing());
                int expectedOutline = glowing() && (dye() == DyeColor.BLACK || row.nativeOutline()) ? dark : 0;
                require(!row.shadow() && row.mode() == Font.DisplayMode.POLYGON_OFFSET
                                && row.light() == (glowing() ? 15728880 : row.nativeLight())
                                && row.color() == (glowing() ? SignColors.glowing(dye()) : dark) && row.outline() == expectedOutline,
                        "actual submissions preserve native dye/darkening/glow/world light/outline/display mode");
                if (currentCase() == Case.FIT_FAR || currentCase() == Case.FIT_BLACK || currentCase() == Case.FIT_THIRD) {
                    require(!row.nativeOutline(), "native distance/perspective suppresses ordinary outline beyond16m");
                } else if (currentCase() == Case.FIT_SCOPE) {
                    require(row.nativeOutline(), "actual first-person spyglass restores native outline beyond16m");
                }
                formulaCount += row.formulas().size();
                if (!fit()) {
                    List<FormattedCharSequence> split = minecraft.font.split(component(face, index), width);
                    FormattedCharSequence nativeLine = split.isEmpty() ? FormattedCharSequence.EMPTY : split.getFirst();
                    require(SignSubmitTrace.tokens(row.text()).equals(SignSubmitTrace.tokens(nativeLine)),
                            "case requires complete raw face: actual submitted text/styles equal independent native split");
                    require(row.x() == -minecraft.font.width(nativeLine) / 2 && row.y() == index * lineHeight - 2 * lineHeight,
                            "raw face keeps actual native integer centering and baselines");
                } else if (row.bounds() != null) {
                    ScreenRectangle bounds = row.bounds();
                    require(bounds.left() >= -width / 2 && bounds.right() <= width / 2
                                    && bounds.top() >= -2 * lineHeight && bounds.bottom() <= 2 * lineHeight,
                            "native main plus outline ink stays within sign face: " + bounds);
                    require(previous == null || previous.bottom() <= bounds.top(), "nonempty submitted rows do not overlap including outline");
                    previous = bounds;
                }
            }
            require(fit() ? formulaCount == 1 : formulaCount == 0,
                    "case positively requires exactly one formula per face, or complete native raw fallback; actual=" + formulaCount);
        }
        require(FormulaGlyphs.signCount() <= 128 && FormulaGlyphs.signBytes() <= 8L * 1024 * 1024, "observed session stays within sign budget");
    }

    private static void capture(Minecraft minecraft, List<SignSubmitTrace.Row> rows) {
        List<PixelBox> boxes = new ArrayList<>();
        if (fit()) {
            Matrix4f projection = minecraft.gameRenderer.mainCamera().getViewRotationProjectionMatrix(new Matrix4f());
            for (SignSubmitTrace.Row row : rows) {
                if (row.face() != face()) { continue; }
                for (SignSubmitTrace.Glyph glyph : row.formulas()) { boxes.add(project(minecraft, row, glyph, projection)); }
            }
            require(boxes.size() == 1, "visible side has exactly one projected formula box");
        }
        String name = reloadVisual() ? "reload-visual" : NAMES[variant()] + "-" + currentCase().name().toLowerCase(Locale.ROOT).replace('_', '-')
                + "-" + (face() == 0 ? "front" : "back") + "-" + (angle() == 3 ? "2m-oblique" : (int) distance() + "m");
        if (reloadVisual()) {
            require(reloadComplete && completedWorldFrame && completedWorldFrames >= reloadFrame + 2,
                    "reload capture follows completed native world frames after camera restaging");
            require(minecraft.options.forceUnicodeFont().get() && minecraft.options.languageCode.equals("de_de"),
                    "actual alternate font and language are active during the visible reload capture");
            require(boxes.size() == 1, "post-reload capture positively requires a custom formula, never raw fallback");
        }
        StringBuilder trace = new StringBuilder("case=" + name + "\ncamera="
                + minecraft.gameRenderer.mainCamera().position() + "\nproseSize=native\n");
        for (SignSubmitTrace.Row row : rows) {
            trace.append("face=").append(row.face()).append(" row=").append(row.index())
                    .append(" x=").append(row.x()).append(" y=").append(row.y())
                    .append(" bounds=").append(row.bounds()).append(" formulas=").append(row.formulas())
                    .append(" color=").append(row.color()).append(" light=").append(row.light())
                    .append(" outline=").append(row.outline()).append(" nativeLight=").append(row.nativeLight())
                    .append(" nativeOutline=").append(row.nativeOutline()).append('\n');
        }
        write(sibling("-" + name + ".rows.txt"), trace.toString());
        capturing = true;
        Screenshot.takeScreenshot(minecraft.gameRenderer.mainRenderTarget(), image -> {
            try (image) {
                if (reloadVisual()) {
                    PixelBox box = boxes.getFirst();
                    Path baseline = Path.of(System.getenv("MINETEX_SIGN_RELOAD_BASELINE"));
                    boolean rejected = false;
                    String reason = "";
                    try (NativeImage old = NativeImage.read(Files.readAllBytes(baseline))) {
                        require(old.getWidth() == image.getWidth() && old.getHeight() == image.getHeight(),
                                "old sky-ground capture and current image have identical native dimensions");
                        try { requireScreenInk(old, box); }
                        catch (IllegalStateException expected) {
                            rejected = true;
                            reason = expected.getMessage().replace("MINETEX_SIGN_SMOKE FAIL: ", "");
                        }
                    }
                    require(rejected, "same projected formula ink oracle must reject the actual old sky-ground capture");
                    int ink = requireScreenInk(image, box);
                    write(sibling("-reload-visual.json"), "{\n  \"scope\": \"targeted-healthy-reload-visual\",\n"
                            + "  \"old_capture_rejected\": true,\n  \"negative_reason\": \"" + reason + "\",\n"
                            + "  \"positive_ink_pixels\": " + ink + ",\n  \"custom_formula_boxes\": 1,\n"
                            + "  \"completed_world_frames_after_reload\": " + (completedWorldFrames - reloadFrame) + ",\n"
                            + "  \"projected_box\": \"" + box + "\",\n  \"force_unicode\": true,\n  \"language\": \"de_de\"\n}\n");
                    log("red proof: actual old sky-ground capture rejected; " + reason);
                    log("post-reload positive projected formula ink=" + ink + "; box=" + box);
                }
                // The base profile proves white visible ink at1/2/4m. Detail profiles compare
                // native lighting/color/outline submissions; their captures need visual review.
                if (currentCase() == Case.FIT) {
                    for (PixelBox box : boxes) { requireScreenInk(image, box); }
                }
                image.writeToFile(sibling("-" + name + ".png"));
                log("captured " + name + "; projected formula ink boxes=" + boxes);
            } catch (IOException error) { throw new IllegalStateException("Cannot save sign world capture", error); }
            minecraft.execute(() -> {
                if (reloadVisual()) {
                    capturing = false;
                    serverWork = onServer(minecraft, () -> {
                        require(serverPlayer(minecraft).level().getBlockEntity(pos) instanceof SignBlockEntity sign && matches(sign),
                                "targeted reload leaves original server raw source unchanged");
                        return true;
                    });
                    advance(8);
                    return;
                }
                captures++;
                CAPTURED.add(sibling("-" + name + ".png").getFileName().toString());
                capturing = false;
                serverWork = onServer(minecraft, () -> {
                    require(serverPlayer(minecraft).level().getBlockEntity(pos) instanceof SignBlockEntity sign && matches(sign),
                            "actual server retains raw source after every rendered capture");
                    return true;
                });
                advance(6);
            });
        });
    }

    private static PixelBox project(Minecraft minecraft, SignSubmitTrace.Row row, SignSubmitTrace.Glyph glyph, Matrix4f projection) {
        float left = Float.POSITIVE_INFINITY;
        float top = Float.POSITIVE_INFINITY;
        float right = Float.NEGATIVE_INFINITY;
        float bottom = Float.NEGATIVE_INFINITY;
        for (float x : new float[]{glyph.left(), glyph.right()}) {
            for (float y : new float[]{glyph.top(), glyph.bottom()}) {
                Vector4f clip = new Vector4f(x, y, 0, 1).mul(row.pose()).mul(projection);
                require(clip.w > 0, "visible formula remains in front of staged camera");
                float px = (clip.x / clip.w * 0.5f + 0.5f) * minecraft.getWindow().getWidth();
                float py = (0.5f - clip.y / clip.w * 0.5f) * minecraft.getWindow().getHeight();
                left = Math.min(left, px); right = Math.max(right, px);
                top = Math.min(top, py); bottom = Math.max(bottom, py);
            }
        }
        require(left >= 0 && right <= minecraft.getWindow().getWidth() && top >= 0 && bottom <= minecraft.getWindow().getHeight(),
                "projected actual formula quad lies inside screenshot");
        return new PixelBox((int) Math.floor(left), (int) Math.floor(top), (int) Math.ceil(right), (int) Math.ceil(bottom));
    }

    private static int requireScreenInk(NativeImage image, PixelBox box) {
        int ink = 0;
        for (int y = box.top(); y < box.bottom(); y++) {
            for (int x = box.left(); x < box.right(); x++) {
                int pixel = image.getPixel(x, y);
                if (((pixel >>> 16) & 255) >= 200 && ((pixel >>> 8) & 255) >= 200 && (pixel & 255) >= 200) { ink++; }
            }
        }
        require(ink >= 2, "projected glowing-white formula contains visible screenshot ink; pixels=" + ink + "; box=" + box);
        return ink;
    }

    private static void rejectBlankScreenInk() {
        boolean rejected = false;
        try (NativeImage blank = new NativeImage(32, 32, false)) {
            for (int y = 0; y < 32; y++) {
                for (int x = 0; x < 32; x++) { blank.setPixel(x, y, 0xff804020); }
            }
            try { requireScreenInk(blank, new PixelBox(4, 4, 28, 28)); }
            catch (IllegalStateException expected) { rejected = true; }
        }
        require(rejected, "same projected screenshot ink oracle rejects a blank formula rectangle");
        log("red proof: blank projected screenshot rectangle rejected");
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

    private static Path sibling(String suffix) { return evidence.resolveSibling(evidence.getFileName().toString().replace(".png", suffix)); }
    private static void write(Path file, String text) {
        try { Files.createDirectories(file.getParent()); Files.writeString(file, text); }
        catch (IOException error) { throw new IllegalStateException("Cannot write sign fixture evidence", error); }
    }
    private static void advance(int next) { stage = next; frames = 0; deadline = System.nanoTime() + 120_000_000_000L; }
    private static void require(boolean condition, String message) {
        if (!condition) { throw new IllegalStateException("MINETEX_SIGN_SMOKE FAIL: " + message); }
    }
    private static void log(String message) { System.out.println("MINETEX_SIGN_SMOKE " + message); }
    private record PixelBox(int left, int top, int right, int bottom) {}
}
