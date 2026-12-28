package com.ucucraft.utils.modules;

import com.ucucraft.utils.UcucraftUtils;
import com.ucucraft.utils.core.AbstractModule;
import com.ucucraft.utils.modules.ChatLine.Channel;
import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

/**
 * Local, global and country chat. A line goes to the player's channel, or to everybody with the
 * global prefix; /local, /global and /cc send one line or, without text, switch the channel.
 * Formatting stays with the chat plugin: this only picks who sees the line and tags it.
 */
public final class ChatChannelsModule extends AbstractModule implements TabExecutor {

    private static final Map<String, Channel> COMMANDS = Map.of("local", Channel.LOCAL, "global", Channel.GLOBAL, "cc", Channel.COUNTRY);

    /** The channel a player switched to, until they leave. */
    private final Map<UUID, Channel> chosen = new ConcurrentHashMap<>();
    /** The channel of the one line a command is sending. */
    private final Map<UUID, Channel> once = new ConcurrentHashMap<>();
    /** The channel of the line now passing through the event. */
    private final Map<UUID, Channel> passing = new ConcurrentHashMap<>();

    private Channel usual;
    private String prefix;
    private double radius;
    private DynmapChat web;

    public ChatChannelsModule(UcucraftUtils plugin) {
        super(plugin);
    }

    @Override
    public String id() {
        return "chat-channels";
    }

    @Override
    public void onEnable() {
        usual = Channel.of(config().getString("default", "local"), Channel.LOCAL);
        prefix = config().getString("global-prefix", "!");
        radius = config().getDouble("local-radius", 100);
        for (String name : COMMANDS.keySet()) {
            PluginCommand command = plugin.getCommand(name);
            if (command != null) command.setExecutor(this);
        }
        Plugin dynmap = plugin.getServer().getPluginManager().getPlugin("dynmap");
        if (dynmap != null && dynmap.isEnabled()) {
            try {
                web = DynmapChat.take(dynmap);
            } catch (LinkageError e) {
                plugin.getLogger().warning("[chat-channels] Could not take over Dynmap's web chat, turn allowwebchat off: " + e);
            }
        }
        registerListener();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        for (String name : COMMANDS.keySet()) {
            PluginCommand command = plugin.getCommand(name);
            if (command != null) command.setExecutor(null);
        }
        if (web != null) web.giveBack();
        web = null;
    }

    // ---- commands ----

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Channel channel = COMMANDS.get(command.getName());
        if (!(sender instanceof Player player) || channel == null) return false;
        if (channel == Channel.COUNTRY && countrymen(player) == null) {
            player.sendMessage(plugin.lang().msg("chat-channels.no-country"));
            return true;
        }
        String text = String.join(" ", args).strip();
        if (text.isEmpty()) {
            chosen.put(player.getUniqueId(), channel);
            player.sendMessage(plugin.lang().msg("chat-channels.now." + channel.id()));
            return true;
        }
        if (text.startsWith("/")) return false;
        UUID id = player.getUniqueId();
        once.put(id, channel);
        player.chat(text);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> once.remove(id), 2);
        return true;
    }

    /**
     * A bare /l is /local, though UcucraftAuth has /l for /login. With text it stays a login, so a
     * password typed out of habit never ends up in chat. Where Auth itself asks for the password
     * (no proxy), /l is left alone.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onShort(PlayerCommandPreprocessEvent event) {
        if (!event.getMessage().strip().equalsIgnoreCase("/l")) return;
        Plugin auth = plugin.getServer().getPluginManager().getPlugin("UcucraftAuth");
        if (auth == null || auth.getConfig().getBoolean("backend.enabled")) event.setMessage("/local");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        return null;
    }

    private Channel channelOf(Player player) {
        return chosen.getOrDefault(player.getUniqueId(), usual);
    }

    // ---- chat ----

    /** Before the chat plugin formats the line; after menus and tickets took the ones meant for them. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onRead(AsyncChatEvent event) {
        Player player = event.getPlayer();
        Channel forced = once.remove(player.getUniqueId());
        if (forced != null) {
            passing.put(player.getUniqueId(), forced);
            return;
        }
        String raw = PlainTextComponentSerializer.plainText().serialize(event.message());
        ChatLine line = ChatLine.read(raw, prefix, channelOf(player));
        passing.put(player.getUniqueId(), line.channel());
        if (!line.text().equals(raw)) event.message(Component.text(line.text()));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSend(AsyncChatEvent event) {
        Player player = event.getPlayer();
        Channel channel = passing.remove(player.getUniqueId());
        if (channel == null) channel = channelOf(player);

        Predicate<Player> hears = switch (channel) {
            case GLOBAL -> other -> true;
            case LOCAL -> near(player);
            case COUNTRY -> countrymen(player);
        };
        if (hears == null) {
            // Left the country since switching to its chat. The line may have been a secret: it goes nowhere.
            chosen.remove(player.getUniqueId());
            event.setCancelled(true);
            player.sendMessage(plugin.lang().msg("chat-channels.no-country"));
            return;
        }
        // Everything that isn't a player, the console, keeps hearing all of it.
        event.viewers().removeIf(viewer -> viewer instanceof Player other && !other.equals(player) && !hears.test(other));

        Component tag = plugin.lang().plain("chat-channels.tag." + channel.id());
        ChatRenderer format = event.renderer();
        event.renderer((source, name, message, viewer) -> Component.text().append(tag).append(format.render(source, name, message, viewer)).build());

        if (channel == Channel.GLOBAL) {
            if (web != null) web.post(player, PlainTextComponentSerializer.plainText().serialize(event.message()));
            return;
        }
        if (event.viewers().stream().noneMatch(viewer -> viewer instanceof Player other && !other.equals(player))) {
            String text = PlainTextComponentSerializer.plainText().serialize(event.message());
            Component hint = plugin.lang().msg("chat-channels.unheard." + channel.id());
            if (channel == Channel.LOCAL) hint = hint.clickEvent(ClickEvent.suggestCommand("/global " + text));
            Component shown = hint;
            // After the line itself.
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> player.sendMessage(shown), 1);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        chosen.remove(id);
        once.remove(id);
        passing.remove(id);
    }

    private Predicate<Player> near(Player player) {
        Location from = player.getLocation();
        return other -> {
            Location to = other.getLocation();
            return from.getWorld().equals(to.getWorld()) && from.distanceSquared(to) <= radius * radius;
        };
    }

    /** Who is in the player's country, or null without one. */
    private Predicate<Player> countrymen(Player player) {
        if (!plugin.getServer().getPluginManager().isPluginEnabled("Countries")) return null;
        try {
            CountriesTab countries = CountriesTab.find();
            if (countries == null || countries.country(player) == null) return null;
            return other -> countries.sameCountry(player, other);
        } catch (LinkageError e) {
            return null;
        }
    }
}
