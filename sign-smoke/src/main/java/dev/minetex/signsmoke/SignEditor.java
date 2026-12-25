package dev.minetex.signsmoke;

import com.mojang.blaze3d.platform.InputConstants;
import dev.minetex.signsmoke.mixin.SignEditFieldAccessor;
import dev.minetex.smoke.api.FixtureApi;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;

/** The native sign editor: a text field helper up to 26.3, one edit box per row since 26.4. */
final class SignEditor {
    private SignEditor() {}

    static void pressDown(AbstractSignEditScreen editor) {
        if (!editor.keyPressed(FixtureApi.key(InputConstants.KEY_DOWN, 0, 0))) {
            throw new IllegalStateException("MINETEX_SIGN_INTERACTION FAIL: native Down selects formula row");
        }
    }

    static int row(AbstractSignEditScreen editor) { return access(editor).minetexSignInteraction$line(); }

    static void moveCursorToEnd(AbstractSignEditScreen editor) { access(editor).minetexSignInteraction$field().setCursorToEnd(); }

    static boolean isSelecting(AbstractSignEditScreen editor) { return access(editor).minetexSignInteraction$field().isSelecting(); }

    private static SignEditFieldAccessor access(AbstractSignEditScreen editor) { return (SignEditFieldAccessor) editor; }
}
