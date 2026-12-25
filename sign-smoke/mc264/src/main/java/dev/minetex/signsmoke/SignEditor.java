package dev.minetex.signsmoke;

import com.mojang.blaze3d.platform.InputConstants;
import dev.minetex.smoke.api.FixtureApi;
import java.util.List;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;

/** The native sign editor: a text field helper up to 26.3, one edit box per row since 26.4. */
final class SignEditor {
    private SignEditor() {}

    /** Down is ordinary focus navigation here, which moves the focus but reports the key as unhandled. */
    static void pressDown(AbstractSignEditScreen editor) {
        editor.keyPressed(FixtureApi.key(InputConstants.KEY_DOWN, 0, 0));
    }

    static int row(AbstractSignEditScreen editor) { return rows(editor).indexOf(editor.getFocused()); }

    static void moveCursorToEnd(AbstractSignEditScreen editor) { focused(editor).moveCursorToEnd(false); }

    static boolean isSelecting(AbstractSignEditScreen editor) { return !focused(editor).getHighlighted().isEmpty(); }

    private static EditBox focused(AbstractSignEditScreen editor) { return rows(editor).get(row(editor)); }

    private static List<EditBox> rows(AbstractSignEditScreen editor) {
        return editor.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).toList();
    }
}
