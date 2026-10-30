package dev.minetex.document.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.LecternScreen;

final class DocumentNavigation {
    private DocumentNavigation() {}

    static void back(Screen origin) {
        Minecraft minecraft = Minecraft.getInstance();
        // A server may close a lectern while the local document reader is open.
        if (origin instanceof LecternScreen lectern
                && (minecraft.player == null || minecraft.player.containerMenu != lectern.getMenu())) {
            origin = null;
        }
        minecraft.setScreenAndShow(origin);
    }
}
