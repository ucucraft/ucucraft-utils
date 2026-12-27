package com.ucucraft.utils.modules;

import com.ucucraft.utils.UcucraftUtils;
import com.ucucraft.utils.core.AbstractModule;
import com.ucucraft.utils.modules.voice.VoiceModCheck;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerJoinEvent;

/** Tells players who join without the Simple Voice Chat mod where to get it. */
public final class VoiceHintModule extends AbstractModule {

    /** Simple Voice Chat takes plugins only while the server starts, so this outlives /utils reload. */
    private static VoiceModCheck check;

    private long delay;

    public VoiceHintModule(UcucraftUtils plugin) {
        super(plugin);
    }

    @Override
    public String id() {
        return "voice-hint";
    }

    @Override
    public void onEnable() {
        if (!plugin.getServer().getPluginManager().isPluginEnabled("voicechat")) return;
        if (check == null) check = VoiceModCheck.register(plugin);
        if (check == null) {
            plugin.getLogger().warning("[voice-hint] Simple Voice Chat offers no API; players without the mod get no message.");
            return;
        }
        delay = Math.max(1, config().getLong("delay-seconds", 10)) * 20;
        registerListener();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && check.missing(player)) player.sendMessage(plugin.lang().plain("voice-hint.message"));
        }, delay);
    }
}
