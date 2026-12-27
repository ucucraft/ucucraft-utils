package com.ucucraft.utils.modules.voice;

import com.ucucraft.utils.UcucraftUtils;
import de.maxhenkel.voicechat.api.BukkitVoicechatService;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import org.bukkit.entity.Player;

/** Asks Simple Voice Chat whether a player has the mod. Only loaded when its plugin is on the server. */
public final class VoiceModCheck implements VoicechatPlugin {

    private volatile VoicechatServerApi api;

    private VoiceModCheck() {
    }

    /** Null when Simple Voice Chat offers no API. Register once per server start. */
    public static VoiceModCheck register(UcucraftUtils plugin) {
        BukkitVoicechatService service = plugin.getServer().getServicesManager().load(BukkitVoicechatService.class);
        if (service == null) return null;
        VoiceModCheck check = new VoiceModCheck();
        service.registerPlugin(check);
        return check;
    }

    @Override
    public String getPluginId() {
        return "ucucraftutils_hint";
    }

    @Override
    public void initialize(VoicechatApi api) {
        this.api = (VoicechatServerApi) api;
    }

    /** True only when it is certain that the player plays without the mod. */
    public boolean missing(Player player) {
        VoicechatServerApi running = api;
        if (running == null) return false;
        VoicechatConnection connection = running.getConnectionOf(player.getUniqueId());
        return connection != null && !connection.isInstalled();
    }
}
