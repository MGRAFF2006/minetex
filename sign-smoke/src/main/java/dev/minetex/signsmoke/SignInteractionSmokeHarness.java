package dev.minetex.signsmoke;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.minetex.client.FormulaGlyphs;
import dev.minetex.signsmoke.mixin.SignEditAccessor;
import dev.minetex.smoke.api.FixtureApi;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.NarratorStatus;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.inventory.HangingSignEditScreen;
import net.minecraft.client.gui.screens.inventory.SignEditScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CeilingHangingSignBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.ScoreHolder;

/** Actual native sign editing and server interactions in a disposable integrated world. */
public final class SignInteractionSmokeHarness {
    private static final String MINECRAFT = System.getProperty("minetex.fixture.minecraft");
    private static final String SEED = "\\(x^2\\)";
    private static final String FRACTION_57 = "\\(\\frac1i\\)";
    private static final String FRACTION_61 = "\\(\\frac12\\)";
    private static final String OBJECTIVE = "minetex_sign";
    private static final List<String> CAPTURES = new ArrayList<>();
    private static final String[][] EXPECTED = new String[2][];
    private static boolean started;
    private static boolean initializing;
    private static boolean stepping;
    private static boolean capturing;
    private static boolean experimentalConfirmationSeen;
    private static Boolean filterOverride;
    private static int stage;
    private static int frames;
    private static int editCase;
    private static long deadline;
    private static Path evidence;
    private static String worldId;
    private static BlockPos pos;
    private static Vec3 eye;
    private static float yaw;
    private static AbstractSignEditScreen editor;
    private static CompletableFuture<?> serverWork;
    private static Object unloadedSign;
    private static Object previousWorld;

    private SignInteractionSmokeHarness() {}

    public static boolean enabled() { return "1".equals(System.getenv("MINETEX_SIGN_INTERACTION")); }
    public static Boolean filteringOverride() { return enabled() ? filterOverride : null; }

    public static void tick(Minecraft minecraft) {
        if (!enabled() || started || initializing || !minecraft.isGameLoadFinished() || minecraft.gui.overlay() != null) { return; }
        Screen screen = minecraft.gui.screen();
        require(screen == null || !screen.getClass().getSimpleName().equals("LoadingErrorScreen"), "no loader error screen");
        if (!(screen instanceof TitleScreen title)) { return; }
        initializing = true;
        require(minecraft.gameDirectory.toPath().toAbsolutePath().normalize().toString().contains("sign-smoke-" + MINECRAFT),
                "isolated sign interaction game directory");
        require(net.minecraft.SharedConstants.getCurrentVersion().id().equals(MINECRAFT), "exact Minecraft version");
        var device = RenderSystem.getDevice().getDeviceInfo();
        require(device.name().toLowerCase(Locale.ROOT).contains("llvmpipe"), "isolated software llvmpipe device");
        evidence = Path.of(System.getProperty("minetex.signSmoke.screenshot", "build/sign-smoke/" + MINECRAFT + "/client.png")).toAbsolutePath();
        write(sibling("-interaction-backend.txt"), "backend=" + device.backendName() + "\ndevice=" + device.name() + "\n");
        minecraft.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
        minecraft.options.narrator().set(NarratorStatus.OFF);
        minecraft.options.renderDistance().set(2);
        minecraft.options.simulationDistance().set(2);
        minecraft.options.guiScale().set(2);
        minecraft.options.bobView().set(false);
        minecraft.resizeGui();
        filterOverride = false;
        worldId = "sign-interactions-" + System.currentTimeMillis();
        started = true;
        advance(0);
        log("natural TitleScreen; fixture-only filtering override, account setting unverified");
        minecraft.createWorldOpenFlows().createFreshLevel(worldId,
                new LevelSettings("MineTeX sign interactions", GameType.CREATIVE,
                        new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT),
                new WorldOptions(8675309L, false, false), WorldPresets::createTestWorldDimensions, title);
        initializing = false;
    }

    public static void frame(Minecraft minecraft) {
        if (!enabled() || !started || initializing || stepping || stage == 99) { return; }
        require(System.nanoTime() < deadline, "stage " + stage + " completes before deadline");
        if (capturing) { return; }
        stepping = true;
        try { step(minecraft); }
        finally { stepping = false; }
    }

    private static void step(Minecraft minecraft) {
        if (++frames < 12 || minecraft.gui.overlay() != null) { return; }
        switch (stage) {
            case 0 -> {
                if (minecraft.player == null || minecraft.level == null || minecraft.gui.screen() != null) { return; }
                require(minecraft.getSingleplayerServer() != null, "actual integrated server");
                require(minecraft.font.width(FRACTION_57) == 57 && minecraft.font.width(FRACTION_61) == 61,
                        "actual loaded font measures the two raw fraction fixtures at 57px and 61px");
                minecraft.player.setNoGravity(true);
                minecraft.player.getAbilities().flying = true;
                serverWork = onServer(minecraft, () -> {
                    ServerPlayer player = serverPlayer(minecraft);
                    player.setNoGravity(true);
                    player.getAbilities().flying = true;
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    player.inventoryMenu.broadcastChanges();
                    return player.blockPosition().above(4);
                });
                advance(1);
            }
            case 1 -> {
                if (!serverWork.isDone()) { return; }
                pos = (BlockPos) serverWork.join();
                installEditable(minecraft);
            }
            case 2 -> {
                if (!completed()) { return; }
                if (!clientMatches(minecraft)) { return; }
                moveToFace(minecraft, face(), 3);
            }
            case 3 -> {
                if (!completed()) { return; }
                snapClient(minecraft);
                use(minecraft);
                advance(4);
            }
            case 4 -> {
                if (!(minecraft.gui.screen() instanceof AbstractSignEditScreen screen)) { return; }
                editor = screen;
                SignEditAccessor access = access();
                require(hanging() ? editor instanceof HangingSignEditScreen : editor instanceof SignEditScreen,
                        "native packet opens correct standing/hanging editor");
                require(access.minetexSignInteraction$slot() == slot(face()), "native player position selected correct front/back face");
                require(Arrays.equals(access.minetexSignInteraction$messages(), EXPECTED[face()]), "editor reads exact selected raw source");
                SignEditor.pressDown(editor);
                require(SignEditor.row(editor) == 1, "formula row is selected");
                key(editor, InputConstants.KEY_A, 'a');
                key(editor, InputConstants.KEY_C, 'c');
                require(minecraft.keyboardHandler.getClipboard().equals(SEED), "native Select All and Copy preserve raw delimiters");
                capture(minecraft, editName("source-copy"), 5);
            }
            case 5 -> {
                pasteSelected(minecraft, FRACTION_57);
                require(access().minetexSignInteraction$messages()[1].equals(FRACTION_57), "57px fraction source accepted by actual native editor");
                key(editor, InputConstants.KEY_A, 'a');
                key(editor, InputConstants.KEY_C, 'c');
                require(minecraft.keyboardHandler.getClipboard().equals(FRACTION_57), "copied accepted fraction remains exact raw source");
                pasteSelected(minecraft, FRACTION_61);
                require(access().minetexSignInteraction$messages()[1].equals(hanging() ? FRACTION_57 : FRACTION_61),
                        "61px raw source rejected by hanging editor and accepted by ordinary editor");
                if (!hanging()) { pasteSelected(minecraft, FRACTION_57); }
                SignEditor.moveCursorToEnd(editor);
                require(!SignEditor.isSelecting(editor), "width rejection starts with no selected text");
                String addition = "W".repeat(30);
                require(minecraft.font.width(FRACTION_57 + addition) > (hanging() ? 60 : 90), "append negative control exceeds actual native source width");
                minecraft.keyboardHandler.setClipboard(addition);
                key(editor, InputConstants.KEY_V, 'v');
                require(access().minetexSignInteraction$messages()[1].equals(FRACTION_57), "native overwidth append leaves accepted raw message intact");
                EXPECTED[face()][1] = FRACTION_57;
                capture(minecraft, editName("width-checked"), 6);
            }
            case 6 -> {
                clickDone();
                serverWork = onServer(minecraft, () -> saved(minecraft));
                advance(7);
            }
            case 7 -> {
                if (!serverWork.isDone()) { return; }
                if (!((Boolean) serverWork.join())) { serverWork = onServer(minecraft, () -> saved(minecraft)); return; }
                if (!clientMatches(minecraft) || SignSubmitTrace.rows(pos).size() != 8) { return; }
                requireFormulaRows(minecraft, EXPECTED[face()][0], FRACTION_57, face());
                capture(minecraft, editName("saved-world"), 8);
            }
            case 8 -> {
                use(minecraft);
                advance(9);
            }
            case 9 -> {
                if (!(minecraft.gui.screen() instanceof AbstractSignEditScreen screen)) { return; }
                editor = screen;
                require(access().minetexSignInteraction$slot() == slot(face()), "reopen uses same actual face");
                require(Arrays.equals(access().minetexSignInteraction$messages(), EXPECTED[face()]), "saved source survives server packet and native editor reopen");
                capture(minecraft, editName("reopened-source"), 10);
            }
            case 10 -> {
                clickDone();
                serverWork = onServer(minecraft, () -> saved(minecraft));
                advance(11);
            }
            case 11 -> {
                if (!serverWork.isDone()) { return; }
                if (!((Boolean) serverWork.join())) { serverWork = onServer(minecraft, () -> saved(minecraft)); return; }
                editCase++;
                if (editCase == 4) { installCommands(minecraft); }
                else if (face() == 0) { installEditable(minecraft); }
                else { moveToFace(minecraft, face(), 3); }
            }
            case 20 -> {
                if (!completed() || !clientCommands(minecraft)) { return; }
                moveToFace(minecraft, 0, 21);
            }
            case 21 -> {
                if (!completed()) { return; }
                snapClient(minecraft);
                minecraft.gui.hud.setOverlayMessage(Component.empty(), false);
                use(minecraft);
                advance(22);
            }
            case 22 -> {
                if (!overlay(minecraft).equals(Component.translatable("sign.click_actions_disabled").getString())) { return; }
                require(minecraft.gui.screen() == null, "native disabled command sign does not open an editor");
                serverWork = onServer(minecraft, () -> {
                    require(score(minecraft, "#front") == 0 && score(minecraft, "#back") == 0, "native disabled-command branch leaves server scores unchanged");
                    require(commandSourcesMatch(sign(minecraft)), "disabled interaction preserves stored root click commands and raw formulas");
                    return true;
                });
                advance(23);
            }
            case 23 -> {
                if (!completed()) { return; }
                capture(minecraft, "command-disabled", 24);
            }
            case 24 -> {
                serverWork = onServer(minecraft, () -> {
                    command(minecraft, "data merge block " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " {allow_op_features:1b}");
                    return true;
                });
                advance(25);
            }
            case 25 -> {
                if (!completed()) { return; }
                use(minecraft);
                serverWork = onServer(minecraft, () -> score(minecraft, "#front"));
                advance(26);
            }
            case 26 -> {
                if (!serverWork.isDone()) { return; }
                int score = (Integer) serverWork.join();
                require(score <= 1, "one native front interaction cannot execute twice");
                if (score != 1) { serverWork = onServer(minecraft, () -> score(minecraft, "#front")); return; }
                require(minecraft.gui.screen() == null, "waxed command front never opens editor");
                requireFormulaRows(minecraft, "Command front", FRACTION_57, 0);
                capture(minecraft, "command-front", 27);
            }
            case 27 -> moveToFace(minecraft, 1, 28);
            case 28 -> {
                if (!completed()) { return; }
                snapClient(minecraft);
                use(minecraft);
                serverWork = onServer(minecraft, () -> score(minecraft, "#back"));
                advance(29);
            }
            case 29 -> {
                if (!serverWork.isDone()) { return; }
                int score = (Integer) serverWork.join();
                require(score <= 1, "one native back interaction cannot execute twice");
                if (score != 1) { serverWork = onServer(minecraft, () -> score(minecraft, "#back")); return; }
                require(minecraft.gui.screen() == null, "waxed command back never opens editor");
                serverWork = onServer(minecraft, () -> {
                    require(score(minecraft, "#front") == 1 && score(minecraft, "#back") == 1, "front and back commands increment their own native scoreboard state once");
                    require(commandSourcesMatch(sign(minecraft)), "native command execution preserves root source components");
                    return true;
                });
                advance(30);
            }
            case 30 -> {
                if (!completed()) { return; }
                capture(minecraft, "command-back", 31);
            }
            case 31 -> installFiltered(minecraft);
            case 32 -> {
                if (!completed() || !clientFiltered(minecraft)) { return; }
                moveToFace(minecraft, 0, 33);
            }
            case 33 -> {
                if (!completed()) { return; }
                snapClient(minecraft);
                advance(34);
            }
            case 34 -> {
                if (!visibleRows()) { return; }
                require(!minecraft.isTextFilteringEnabled(), "fixture selects native unfiltered branch");
                requireFormulaRows(minecraft, "Raw", FRACTION_57, 0);
                capture(minecraft, "filter-raw", 35);
            }
            case 35 -> {
                filterOverride = true;
                minecraft.options.broadcastOptions();
                serverWork = onServer(minecraft, () -> serverPlayer(minecraft).isTextFilteringEnabled());
                advance(36);
            }
            case 36 -> {
                if (!serverWork.isDone()) { return; }
                if (!((Boolean) serverWork.join())) { serverWork = onServer(minecraft, () -> serverPlayer(minecraft).isTextFilteringEnabled()); return; }
                if (!visibleRows()) { return; }
                require(minecraft.isTextFilteringEnabled(), "fixture selects native account-flag consumer without changing account data");
                requireFormulaRows(minecraft, "Filtered", "\\(y^2\\)", 0);
                capture(minecraft, "filter-selected", 37);
            }
            case 37 -> {
                filterOverride = false;
                minecraft.options.broadcastOptions();
                serverWork = onServer(minecraft, () -> {
                    require(filteredSourcesMatch(sign(minecraft)), "filter rendering and client-information packets preserve both stored source lists");
                    return !serverPlayer(minecraft).isTextFilteringEnabled();
                });
                advance(38);
            }
            case 38 -> {
                if (!serverWork.isDone()) { return; }
                if (!((Boolean) serverWork.join())) { serverWork = onServer(minecraft, () -> !serverPlayer(minecraft).isTextFilteringEnabled()); return; }
                if (!visibleRows()) { return; }
                requireFormulaRows(minecraft, "Raw", FRACTION_57, 0);
                unloadedSign = minecraft.level.getBlockEntity(pos);
                capture(minecraft, "filter-restored", 39);
            }
            case 39 -> {
                serverWork = onServer(minecraft, () -> {
                    serverPlayer(minecraft).teleportTo(pos.getX() + 512.5, eye.y - serverPlayer(minecraft).getEyeHeight(), pos.getZ() + 2.5);
                    return true;
                });
                advance(40);
            }
            case 40 -> {
                if (!completed()) { return; }
                if (minecraft.level.getChunkSource().getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, false) != null) { return; }
                require(SignSubmitTrace.rows(pos).isEmpty(), "native client chunk unload removes sign submissions");
                capture(minecraft, "chunk-unloaded", 41);
            }
            case 41 -> moveToFace(minecraft, 0, 42);
            case 42 -> {
                if (!completed()) { return; }
                snapClient(minecraft);
                advance(43);
            }
            case 43 -> {
                if (!clientFiltered(minecraft) || !visibleRows()) { return; }
                require(minecraft.level.getBlockEntity(pos) != unloadedSign, "native chunk resend creates a new client block entity");
                requireFormulaRows(minecraft, "Raw", FRACTION_57, 0);
                serverWork = onServer(minecraft, () -> {
                    require(filteredSourcesMatch(sign(minecraft)), "server raw and filtered source survives native chunk unload/resend");
                    return true;
                });
                advance(44);
            }
            case 44 -> {
                if (!completed()) { return; }
                capture(minecraft, "chunk-returned", 45);
            }
            case 45 -> {
                previousWorld = minecraft.level;
                minecraft.disconnectFromWorld(Component.literal("MineTeX sign interaction persistence check"));
                advance(46);
            }
            case 46 -> {
                if (!(minecraft.gui.screen() instanceof TitleScreen)) { return; }
                require(minecraft.level == null && minecraft.getSingleplayerServer() == null, "actual native world disconnect completed");
                require(FormulaGlyphs.signCount() == 0 && FormulaGlyphs.retiredSignCount() == 0, "native world teardown drains active and retired sign resources");
                capture(minecraft, "world-saved", 47);
            }
            case 47 -> {
                minecraft.createWorldOpenFlows().openWorld(worldId, () -> {
                    throw new IllegalStateException("MINETEX_SIGN_INTERACTION FAIL: native saved world reopen cancelled");
                });
                advance(48);
            }
            case 48 -> {
                if (minecraft.gui.screen() instanceof BackupConfirmScreen confirmation) {
                    require(confirmation.getTitle().getString().equals(Component.translatable("selectWorld.backupQuestion.experimental").getString()),
                            "saved test world shows exactly the expected native experimental-settings confirmation");
                    require(!experimentalConfirmationSeen, "experimental-settings confirmation is handled only once");
                    experimentalConfirmationSeen = true;
                    capture(minecraft, "saved-experimental-confirm", 55);
                    return;
                }
                if (minecraft.player == null || minecraft.level == null || minecraft.gui.screen() != null) { return; }
                require(minecraft.level != previousWorld, "saved world reopen installs a new actual client level");
                if (!clientFiltered(minecraft)) { return; }
                moveToFace(minecraft, 0, 49);
            }
            case 49 -> {
                if (!completed()) { return; }
                snapClient(minecraft);
                advance(50);
            }
            case 50 -> {
                if (!visibleRows()) { return; }
                requireFormulaRows(minecraft, "Raw", FRACTION_57, 0);
                serverWork = onServer(minecraft, () -> {
                    require(filteredSourcesMatch(sign(minecraft)), "saved world reloaded exact raw and filtered sign lists");
                    require(score(minecraft, "#front") == 1 && score(minecraft, "#back") == 1, "saved scoreboard preserves native command results");
                    return true;
                });
                advance(51);
            }
            case 51 -> {
                if (!completed()) { return; }
                capture(minecraft, "world-reopened", 52);
            }
            case 52 -> {
                minecraft.disconnectFromWorld(Component.literal("MineTeX sign interaction fixture complete"));
                advance(53);
            }
            case 53 -> {
                if (!(minecraft.gui.screen() instanceof TitleScreen)) { return; }
                require(FormulaGlyphs.signCount() == 0 && FormulaGlyphs.retiredSignCount() == 0, "final native teardown drains sign resources");
                capture(minecraft, "world-closed", 54);
            }
            case 54 -> finish(minecraft);
            case 55 -> {
                Screen confirmation = minecraft.gui.screen();
                require(confirmation instanceof BackupConfirmScreen
                                && confirmation.getTitle().getString().equals(Component.translatable("selectWorld.backupQuestion.experimental").getString()),
                        "captured native experimental confirmation remains the current screen");
                clickNativeButton(confirmation, Component.translatable("selectWorld.backupJoinSkipButton"));
                log("continued saved experimental test world through its native skip-backup/load button");
                advance(48);
            }
            default -> throw new IllegalStateException("Unknown sign interaction stage " + stage);
        }
    }

    private static boolean hanging() { return editCase >= 2 && editCase < 4; }
    private static int face() { return editCase % 2; }
    private static SignTextSlot slot(int face) { return face == 0 ? SignTextSlot.FRONT : SignTextSlot.BACK; }
    private static String editName(String state) { return (hanging() ? "hanging" : "standing") + "-" + (face() == 0 ? "front" : "back") + "-" + state; }
    private static SignEditAccessor access() { return (SignEditAccessor) editor; }

    private static void installEditable(Minecraft minecraft) {
        EXPECTED[0] = new String[]{"Front", SEED, "", ""};
        EXPECTED[1] = new String[]{"Back", SEED, "", ""};
        serverWork = onServer(minecraft, () -> {
            BlockState state = hanging()
                    ? Blocks.OAK_HANGING_SIGN.defaultBlockState().setValue(CeilingHangingSignBlock.ROTATION, 0)
                    : Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 0);
            replace(minecraft, state);
            for (int side = 0; side < 2; side++) { sign(minecraft).setText(text(EXPECTED[side]), slot(side)); }
            require(matches(sign(minecraft)), "server installs raw editable source on both actual faces");
            return true;
        });
        advance(2);
    }

    private static void replace(Minecraft minecraft, BlockState state) {
        var level = serverPlayer(minecraft).level();
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        level.setBlock(pos, state, 2);
        require(level.getBlockEntity(pos) instanceof SignBlockEntity, "actual server sign block entity exists");
    }

    private static SignText text(String[] lines) {
        return new SignText(Arrays.stream(lines).map(Component::literal).map(Component.class::cast).toList(),
                Arrays.stream(lines).map(Component::literal).map(Component.class::cast).toList(), DyeColor.WHITE, true);
    }

    private static boolean matches(SignBlockEntity sign) {
        return sign.getText(SignTextSlot.FRONT).equals(text(EXPECTED[0]))
                && sign.getText(SignTextSlot.BACK).equals(text(EXPECTED[1]));
    }

    private static boolean clientMatches(Minecraft minecraft) {
        return minecraft.level.getBlockEntity(pos) instanceof SignBlockEntity sign && matches(sign);
    }

    private static boolean saved(Minecraft minecraft) {
        SignBlockEntity sign = sign(minecraft);
        return sign.getPlayerWhoMayEdit() == null && matches(sign);
    }

    private static void moveToFace(Minecraft minecraft, int side, int next) {
        boolean hanging = minecraft.level.getBlockState(pos).is(Blocks.OAK_HANGING_SIGN);
        eye = new Vec3(pos.getX() + 0.5, pos.getY() + (hanging ? 0.305 : 5.0 / 6), pos.getZ() + 0.5 + (side == 0 ? 2 : -2));
        yaw = side == 0 ? 180 : 0;
        serverWork = onServer(minecraft, () -> {
            ServerPlayer player = serverPlayer(minecraft);
            player.teleportTo(eye.x, eye.y - player.getEyeHeight(), eye.z);
            player.absSnapRotationTo(yaw, 0);
            require(sign(minecraft).getSlotPlayerIsFacing(player) == slot(side), "actual server player position selects intended face");
            return true;
        });
        advance(next);
    }

    private static void snapClient(Minecraft minecraft) {
        minecraft.player.absSnapTo(eye.x, eye.y - minecraft.player.getEyeHeight(), eye.z, yaw, 0);
    }

    private static void use(Minecraft minecraft) {
        require(minecraft.gui.screen() == null, "native sign interaction starts in actual world");
        minecraft.gameMode.useItemOn(minecraft.player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false));
    }

    private static void key(Screen screen, int input, int keycode) {
        require(screen.keyPressed(FixtureApi.key(input, keycode, InputConstants.MOD_CONTROL)), "native editor handles source shortcut " + (char) keycode);
    }

    private static void pasteSelected(Minecraft minecraft, String source) {
        key(editor, InputConstants.KEY_A, 'a');
        minecraft.keyboardHandler.setClipboard(source);
        key(editor, InputConstants.KEY_V, 'v');
    }

    private static void clickDone() {
        Button button = editor.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(candidate -> candidate.getMessage().getString().equals(Component.translatable("gui.done").getString()))
                .findFirst().orElseThrow();
        require(button.active && FixtureApi.isVisible(button), "native Done is available");
        var event = new MouseButtonEvent(button.getX() + button.getWidth() / 2.0,
                button.getY() + button.getHeight() / 2.0, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
        require(editor.mouseClicked(event, false), "actual native Done button handles click");
        editor.mouseReleased(event);
        require(Minecraft.getInstance().gui.screen() == null, "native Done sends editor save and closes screen");
    }

    private static void clickNativeButton(Screen screen, Component label) {
        Button button = screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(candidate -> candidate.getMessage().getString().equals(label.getString()))
                .findFirst().orElseThrow();
        require(button.active && FixtureApi.isVisible(button), "expected native continuation button is available");
        var event = new MouseButtonEvent(button.getX() + button.getWidth() / 2.0,
                button.getY() + button.getHeight() / 2.0, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
        require(screen.mouseClicked(event, false), "actual native confirmation button handles click");
        screen.mouseReleased(event);
    }

    private static void installCommands(Minecraft minecraft) {
        serverWork = onServer(minecraft, () -> {
            replace(minecraft, Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 0));
            for (int side = 0; side < 2; side++) {
                SignText.Mutable text = SignText.EMPTY.asMutable().setColor(DyeColor.WHITE).setTextGlowing(true);
                text.setLine(0, Component.literal(side == 0 ? "Command front" : "Command back"));
                text.setLine(1, Component.literal(FRACTION_57).setStyle(Style.EMPTY.withClickEvent(new ClickEvent.RunCommand(
                        "scoreboard players add " + (side == 0 ? "#front" : "#back") + " " + OBJECTIVE + " 1"))));
                sign(minecraft).setText(text.asImmutable(), slot(side));
            }
            sign(minecraft).setWaxed(true);
            command(minecraft, "scoreboard objectives add " + OBJECTIVE + " dummy");
            command(minecraft, "scoreboard players set #front " + OBJECTIVE + " 0");
            command(minecraft, "scoreboard players set #back " + OBJECTIVE + " 0");
            return true;
        });
        advance(20);
    }

    private static boolean commandSourcesMatch(SignBlockEntity sign) {
        for (int side = 0; side < 2; side++) {
            Component row = sign.getText(slot(side)).getMessages(false).get(1);
            if (!row.getString().equals(FRACTION_57) || !(row.getStyle().getClickEvent() instanceof ClickEvent.RunCommand command)
                    || !command.command().equals("scoreboard players add " + (side == 0 ? "#front" : "#back") + " " + OBJECTIVE + " 1")) { return false; }
        }
        return sign.isWaxed();
    }

    private static boolean clientCommands(Minecraft minecraft) {
        return minecraft.level.getBlockEntity(pos) instanceof SignBlockEntity sign && commandSourcesMatch(sign);
    }

    private static void command(Minecraft minecraft, String command) {
        var server = minecraft.getSingleplayerServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
    }

    private static int score(Minecraft minecraft, String holder) {
        var scoreboard = minecraft.getSingleplayerServer().getScoreboard();
        var objective = scoreboard.getObjective(OBJECTIVE);
        require(objective != null, "native scoreboard objective exists");
        var value = scoreboard.getPlayerScoreInfo(ScoreHolder.forNameOnly(holder), objective);
        return value == null ? 0 : value.value();
    }

    private static String overlay(Minecraft minecraft) {
        try {
            Field field = Hud.class.getDeclaredField("overlayMessageString");
            field.setAccessible(true);
            Component message = (Component) field.get(minecraft.gui.hud);
            return message == null ? "" : message.getString();
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot observe native disabled-command response", error);
        }
    }

    private static void installFiltered(Minecraft minecraft) {
        serverWork = onServer(minecraft, () -> {
            replace(minecraft, Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 0));
            List<Component> raw = List.of(Component.literal("Raw"), Component.literal(FRACTION_57), Component.empty(), Component.empty());
            List<Component> filtered = List.of(Component.literal("Filtered"), Component.literal("\\(y^2\\)"), Component.empty(), Component.empty());
            SignText text = new SignText(raw, filtered, DyeColor.WHITE, true);
            sign(minecraft).setText(text, SignTextSlot.FRONT);
            sign(minecraft).setText(text, SignTextSlot.BACK);
            return true;
        });
        advance(32);
    }

    private static boolean filteredSourcesMatch(SignBlockEntity sign) {
        for (int side = 0; side < 2; side++) {
            if (!raw(sign, side, false).equals(List.of("Raw", FRACTION_57, "", ""))
                    || !raw(sign, side, true).equals(List.of("Filtered", "\\(y^2\\)", "", ""))) { return false; }
        }
        return true;
    }

    private static boolean clientFiltered(Minecraft minecraft) {
        return minecraft.level.getBlockEntity(pos) instanceof SignBlockEntity sign && filteredSourcesMatch(sign);
    }

    private static List<String> raw(SignBlockEntity sign, int side, boolean filtered) {
        return sign.getText(slot(side)).getMessages(filtered).stream().map(Component::getString).toList();
    }

    private static boolean visibleRows() { return SignSubmitTrace.rows(pos).size() == 8; }

    private static void requireFormulaRows(Minecraft minecraft, String label, String rawFormula, int side) {
        List<SignSubmitTrace.Row> rows = SignSubmitTrace.rows(pos).stream().filter(row -> row.face() == side).toList();
        require(rows.size() == 4, "actual selected face submits four native rows");
        StringBuilder renderedLabel = new StringBuilder();
        rows.get(0).text().accept((index, style, codepoint) -> { renderedLabel.appendCodePoint(codepoint); return true; });
        require(renderedLabel.toString().equals(label), "actual renderer selected the expected raw/filtered source label");
        var formulas = SignSubmitTrace.tokens(rows.get(1).text()).stream().filter(token -> SignSubmitTrace.formula(token.style())).toList();
        require(formulas.size() == 1 && formulas.get(0).codepoint() == 0xfffc, "actual world submission positively requires formula glyph");
        require(formulas.get(0).style().getHoverEvent() instanceof HoverEvent.ShowText source && source.value().getString().equals(rawFormula),
                "actual formula display metadata identifies selected raw source");
        require(FormulaGlyphs.source(formulas.get(0).style().getFont()) != null, "actual submitted formula font remains live");
        require(minecraft.gui.screen() == null, "formula world assertion runs outside source editor");
    }

    private static ServerPlayer serverPlayer(Minecraft minecraft) {
        return minecraft.getSingleplayerServer().getPlayerList().getPlayer(minecraft.player.getUUID());
    }

    private static SignBlockEntity sign(Minecraft minecraft) {
        return (SignBlockEntity) serverPlayer(minecraft).level().getBlockEntity(pos);
    }

    private static <T> CompletableFuture<T> onServer(Minecraft minecraft, Supplier<T> action) {
        CompletableFuture<T> future = new CompletableFuture<>();
        minecraft.getSingleplayerServer().execute(() -> {
            try { future.complete(action.get()); }
            catch (Throwable error) { future.completeExceptionally(error); }
        });
        return future;
    }

    private static boolean completed() {
        if (!serverWork.isDone()) { return false; }
        serverWork.join();
        return true;
    }

    private static void capture(Minecraft minecraft, String name, int next) {
        capturing = true;
        Screenshot.takeScreenshot(minecraft.gameRenderer.mainRenderTarget(), image -> {
            try (image) {
                Path file = sibling("-interaction-" + name + ".png");
                Files.createDirectories(file.getParent());
                image.writeToFile(file);
            } catch (IOException error) { throw new IllegalStateException("Cannot save sign interaction capture", error); }
            minecraft.execute(() -> {
                CAPTURES.add(name);
                log("captured " + name);
                capturing = false;
                advance(next);
            });
        });
    }

    private static void finish(Minecraft minecraft) {
        require(CAPTURES.size() == 28 && CAPTURES.stream().distinct().count() == 28, "all 28 distinct actual interaction states captured");
        write(sibling("-interaction.json"), "{\n  \"minecraft\": \"" + MINECRAFT + "\",\n  \"scope\": \"native-sign-interactions\",\n"
                + "  \"filtering\": \"fixture-only native branch override; account setting unverified\",\n  \"captures\": ["
                + String.join(", ", CAPTURES.stream().map(name -> "\"" + name + "\"").toList()) + "]\n}\n");
        write(evidence.resolveSibling(evidence.getFileName() + ".interaction.passed"),
                "INTERACTION PASS: 28 distinct captured states; native standing/hanging front/back editor packets; actual Select All/Copy/Paste; "
                + "57px accepted/61px native standing-versus-hanging rejection; unselected overwidth append rejection; "
                + "Done save/server raw/opposite-face/editorUUID/reopen; disabled native response and waxed root commands increment "
                + "native scoreboard once per face; fixture-only filtered/raw actual world submissions and client-information server flag; "
                + "actual chunk unload/resend/new client block entity; native saved-world experimental confirmation/reopen/raw lists/scoreboard; final teardown. "
                + "Account preference and installed production launcher remain unverified.\n");
        log("PASS captures=" + CAPTURES.size());
        filterOverride = null;
        advance(99);
        minecraft.execute(minecraft::stop);
    }

    private static Path sibling(String suffix) { return evidence.resolveSibling(evidence.getFileName().toString().replace(".png", suffix)); }
    private static void write(Path file, String value) {
        try { Files.createDirectories(file.getParent()); Files.writeString(file, value); }
        catch (IOException error) { throw new IllegalStateException("Cannot write sign interaction evidence", error); }
    }
    private static void advance(int next) { stage = next; frames = 0; deadline = System.nanoTime() + 120_000_000_000L; }
    private static void require(boolean condition, String message) {
        if (!condition) { throw new IllegalStateException("MINETEX_SIGN_INTERACTION FAIL: " + message); }
    }
    private static void log(String message) { System.out.println("MINETEX_SIGN_INTERACTION " + message); }
}
