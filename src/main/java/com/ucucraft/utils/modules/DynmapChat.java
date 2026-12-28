package com.ucucraft.utils.modules;

import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.dynmap.DynmapAPI;

/** Dynmap's web chat would show every channel to anyone with a browser; this hands it only what it is given. */
final class DynmapChat {

    private final DynmapAPI api;

    private DynmapChat(DynmapAPI api) {
        this.api = api;
    }

    static DynmapChat take(Plugin dynmap) {
        if (!(dynmap instanceof DynmapAPI api)) return null;
        api.setDisableChatToWebProcessing(true);
        return new DynmapChat(api);
    }

    void post(Player player, String text) {
        api.postPlayerMessageToWeb(player, text);
    }

    void giveBack() {
        api.setDisableChatToWebProcessing(false);
    }
}
