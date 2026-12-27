package com.ucucraft.utils.modules;

import com.ucucraft.utils.UcucraftUtils;
import com.ucucraft.utils.core.AbstractModule;
import com.ucucraft.utils.core.LangManager;
import com.ucucraft.utils.util.SpawnMenuSlots;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * New players choose where in the world they start, usually in the lobby before they come: the proxy
 * then names the place on {@link #CHANNEL}. Without word from it, a menu of the configured places
 * stays open and they can neither move nor be hurt. The choice is kept with the player's own data,
 * so a new season's empty player folder asks everyone again; deaths without a bed lead back there.
 */
public final class SpawnChoiceModule extends AbstractModule {

    /** One place on the menu; its name and description are in the language file under its id. */
    private record Place(String id, int x, int z, Material icon) {
    }

    private static final class Menu implements InventoryHolder {
        private Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    /** From UCUCraft Auth on the proxy: the id of the place the player chose in the lobby and the season, a line each in UTF-8. */
    private static final String CHANNEL = "ucucraft:start";
    private static final String PENDING = "?";
    /** The season of players who chose before seasons were kept, and of a lobby that names none. */
    private static final String FIRST_SEASON = "1";
    /** Ground nobody should arrive on. */
    private static final Set<Material> BAD = Set.of(Material.MAGMA_BLOCK, Material.CACTUS, Material.POWDER_SNOW,
            Material.CAMPFIRE, Material.SOUL_CAMPFIRE, Material.BEDROCK, Material.POINTED_DRIPSTONE, Material.ICE,
            Material.PACKED_ICE, Material.BLUE_ICE, Material.FARMLAND);

    private final NamespacedKey choiceKey;
    private final NamespacedKey pointKey;
    private final NamespacedKey seasonKey;
    /** The season of a lobby choice on its way to being carried out. */
    private final Map<UUID, String> seasons = new HashMap<>();
    private final List<Place> places = new ArrayList<>();
    private final Set<UUID> choosing = new HashSet<>();
    /** Players whose place is being loaded; their menu is already closed. */
    private final Set<UUID> leaving = new HashSet<>();
    /** When the menu may open for players who just joined, to hear from the lobby first. */
    private final Map<UUID, Long> notBefore = new HashMap<>();
    private BukkitTask task;
    private BukkitTask mapTask;
    private long lobbyWait;
    private int searchRadius;
    private int scatter;
    private boolean respawnThere;
    /** The layer on the web map, or null without Dynmap. */
    private DynmapStarts map;

    public SpawnChoiceModule(UcucraftUtils plugin) {
        super(plugin);
        choiceKey = new NamespacedKey(plugin, "spawn_choice");
        pointKey = new NamespacedKey(plugin, "spawn_point");
        seasonKey = new NamespacedKey(plugin, "spawn_season");
    }

    @Override
    public String id() {
        return "spawn-choice";
    }

    @Override
    public void onEnable() {
        searchRadius = Math.max(0, config().getInt("search-radius", 48));
        scatter = Math.max(0, config().getInt("scatter", 5));
        respawnThere = config().getBoolean("respawn-there", true);
        lobbyWait = Math.max(0, config().getLong("wait-for-lobby-seconds", 3)) * 1000;
        places.clear();
        ConfigurationSection root = config().getConfigurationSection("places");
        if (root != null) {
            for (String id : root.getKeys(false)) {
                ConfigurationSection p = root.getConfigurationSection(id);
                if (p == null || !p.isInt("x") || !p.isInt("z")) {
                    plugin.getLogger().warning("spawn-choice.places." + id + " needs whole numbers x and z; skipped.");
                    continue;
                }
                Material icon = Material.matchMaterial(p.getString("icon", "GRASS_BLOCK"));
                places.add(new Place(id, p.getInt("x"), p.getInt("z"),
                        icon != null && icon.isItem() ? icon : Material.GRASS_BLOCK));
            }
        }
        if (places.size() > SpawnMenuSlots.MAX) {
            plugin.getLogger().warning("spawn-choice shows at most " + SpawnMenuSlots.MAX + " places; the rest are skipped.");
            places.subList(SpawnMenuSlots.MAX, places.size()).clear();
        }
        registerListener();
        plugin.getServer().getMessenger().registerIncomingPluginChannel(plugin, CHANNEL,
                (channel, player, message) -> fromLobby(player, new String(message, StandardCharsets.UTF_8)));
        if (places.isEmpty()) {
            plugin.getLogger().warning("spawn-choice has no places; new players start at the world spawn.");
        } else {
            for (Player player : plugin.getServer().getOnlinePlayers()) {
                if (PENDING.equals(choice(player))) choosing.add(player.getUniqueId());
            }
        }
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::showMenus, 20L, 10L);
        // Dynmap may enable after this plugin.
        if (config().getBoolean("on-dynmap", true) && !places.isEmpty()) {
            mapTask = plugin.getServer().getScheduler().runTaskLater(plugin, this::showOnMap, 20L);
        }
    }

    private void showOnMap() {
        Plugin dynmap = plugin.getServer().getPluginManager().getPlugin("dynmap");
        if (dynmap == null || !dynmap.isEnabled()) return;
        DynmapStarts layer = DynmapStarts.create(dynmap, plainText(plugin.lang().plain("spawn-choice.map-layer")));
        map = layer;
        if (layer == null) return;
        World world = plugin.getServer().getWorlds().getFirst();
        for (Place place : places) {
            String about = "spawn-choice.places." + place.id() + ".about";
            String name = html(plainText(name(place)));
            String popup = "<b>" + name + "</b><br>"
                    + (plugin.lang().has(about) ? html(plainText(plugin.lang().plain(about))) + "<br>" : "")
                    + "X " + place.x() + ", Z " + place.z();
            // The ground's height puts the flag on the right spot in the slanted views.
            world.getChunkAtAsync(place.x() >> 4, place.z() >> 4).whenComplete((chunk, error) ->
                    plugin.getServer().getScheduler().runTask(plugin, () -> {
                        if (map != layer) return;
                        int y = error == null ? world.getHighestBlockYAt(place.x(), place.z()) + 1 : world.getSeaLevel();
                        if (!layer.add(place.id(), plainText(name(place)), popup, world, place.x(), y, place.z())) {
                            plugin.getLogger().warning("Dynmap did not take the marker for " + place.id() + ".");
                        }
                    }));
        }
    }

    private static String plainText(Component text) {
        return PlainTextComponentSerializer.plainText().serialize(text);
    }

    private static String html(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace("\n", "<br>");
    }

    @Override
    public void onDisable() {
        super.onDisable();
        plugin.getServer().getMessenger().unregisterIncomingPluginChannel(plugin, CHANNEL);
        if (task != null) task.cancel();
        if (mapTask != null) mapTask.cancel();
        if (map != null) {
            map.remove();
            map = null;
        }
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder(false) instanceof Menu) player.closeInventory();
        }
        choosing.clear();
        notBefore.clear();
        leaving.clear();
        seasons.clear();
    }

    /** Shows the menu to a player as if they were new. False when no places are configured. */
    public boolean ask(Player player) {
        if (places.isEmpty()) return false;
        player.getPersistentDataContainer().set(choiceKey, PersistentDataType.STRING, PENDING);
        player.leaveVehicle();
        choosing.add(player.getUniqueId());
        return true;
    }

    private String choice(Player player) {
        return player.getPersistentDataContainer().get(choiceKey, PersistentDataType.STRING);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        String choice = choice(player);
        if (PENDING.equals(choice) || (choice == null && !player.hasPlayedBefore())) {
            if (ask(player)) notBefore.put(player.getUniqueId(), System.currentTimeMillis() + lobbyWait);
        }
    }

    /**
     * The place chosen in the lobby. It comes on every visit and counts once a season: for a new
     * player, one from before there was a choice, or one the lobby let choose again.
     */
    private void fromLobby(Player player, String message) {
        String[] lines = message.split("\n", 2);
        String id = lines[0];
        String season = lines.length > 1 ? lines[1] : FIRST_SEASON;
        String choice = choice(player);
        String last = player.getPersistentDataContainer().getOrDefault(seasonKey, PersistentDataType.STRING, FIRST_SEASON);
        if (choice != null && !choice.equals(PENDING) && season.equals(last)) return;
        Place place = places.stream().filter(p -> p.id().equals(id)).findFirst().orElse(null);
        if (place == null) {
            plugin.getLogger().warning("The lobby sent " + player.getName() + " to '" + id + "', which is not in spawn-choice.places.");
            return;
        }
        if (!PENDING.equals(choice)) ask(player);
        seasons.put(player.getUniqueId(), season);
        go(player, place);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        choosing.remove(event.getPlayer().getUniqueId());
        leaving.remove(event.getPlayer().getUniqueId());
        notBefore.remove(event.getPlayer().getUniqueId());
        seasons.remove(event.getPlayer().getUniqueId());
    }

    /** Opens the menu again for everyone who closed it, or whose screen something else took. */
    private void showMenus() {
        for (UUID id : choosing) {
            Player player = plugin.getServer().getPlayer(id);
            if (player == null || player.isDead() || leaving.contains(id)) continue;
            if (notBefore.getOrDefault(id, 0L) > System.currentTimeMillis()) continue;
            if (!(player.getOpenInventory().getTopInventory().getHolder(false) instanceof Menu)) player.openInventory(menu());
        }
    }

    private Inventory menu() {
        Menu menu = new Menu();
        menu.inventory = plugin.getServer().createInventory(menu, SpawnMenuSlots.SIZE, plugin.lang().plain("spawn-choice.title"));
        int[] slots = SpawnMenuSlots.of(places.size());
        for (int i = 0; i < slots.length; i++) {
            Place place = places.get(i);
            ItemStack item = new ItemStack(place.icon());
            item.editMeta(meta -> {
                meta.displayName(line(name(place)));
                List<Component> lore = new ArrayList<>();
                String about = "spawn-choice.places." + place.id() + ".about";
                if (plugin.lang().has(about)) {
                    for (String row : plugin.lang().rawString(about).split("<newline>")) lore.add(line(plugin.lang().mm().deserialize(row)));
                }
                lore.add(line(plugin.lang().plain("spawn-choice.coords",
                        LangManager.ph("x", String.valueOf(place.x())), LangManager.ph("z", String.valueOf(place.z())))));
                lore.add(Component.empty());
                lore.add(line(plugin.lang().plain("spawn-choice.click")));
                meta.lore(lore);
            });
            menu.inventory.setItem(slots[i], item);
        }
        return menu.inventory;
    }

    private Component name(Place place) {
        String key = "spawn-choice.places." + place.id() + ".name";
        return plugin.lang().has(key) ? plugin.lang().plain(key) : Component.text(place.id());
    }

    private static Component line(Component text) {
        return text.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder(false) instanceof Menu)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || !choosing.contains(player.getUniqueId())) return;
        int index = SpawnMenuSlots.indexOf(places.size(), event.getRawSlot());
        if (index >= 0) go(player, places.get(index));
    }

    private void go(Player player, Place place) {
        if (!leaving.add(player.getUniqueId())) return;
        // Closing or teleporting inside the click event is not allowed.
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            player.closeInventory();
            find(player, place, 0);
        });
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder(false) instanceof Menu) event.setCancelled(true);
    }

    /** Tries points further and further from the place, loading each one's chunk off the main thread. */
    private void find(Player player, Place place, int attempt) {
        if (!player.isOnline() || !leaving.contains(player.getUniqueId())) return;
        World world = plugin.getServer().getWorlds().getFirst();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int first = 6;
        double reach = attempt < first ? scatter : scatter + (attempt - first) * 1.5;
        if (attempt >= first && reach > searchRadius) {
            plugin.getLogger().warning("No safe ground within " + searchRadius + " blocks of spawn-choice place '"
                    + place.id() + "'; " + player.getName() + " starts at the world spawn.");
            arrive(player, place, world.getSpawnLocation().add(0.5, 0, 0.5));
            return;
        }
        double angle = random.nextDouble(Math.PI * 2);
        double distance = attempt < first ? random.nextDouble() * reach : reach;
        int x = (int) Math.round(place.x() + Math.cos(angle) * distance);
        int z = (int) Math.round(place.z() + Math.sin(angle) * distance);
        world.getChunkAtAsync(x >> 4, z >> 4).whenComplete((chunk, error) ->
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    Location spot = error == null ? safe(world, x, z) : null;
                    if (spot != null) arrive(player, place, spot);
                    else find(player, place, attempt + 1);
                }));
    }

    private void arrive(Player player, Place place, Location spot) {
        spot.setYaw(player.getYaw());
        player.teleportAsync(spot).thenAccept(done -> {
            UUID id = player.getUniqueId();
            leaving.remove(id);
            if (!done || !choosing.remove(id)) return;
            var data = player.getPersistentDataContainer();
            data.set(choiceKey, PersistentDataType.STRING, place.id());
            String season = seasons.remove(id);
            if (season != null) data.set(seasonKey, PersistentDataType.STRING, season);
            data.set(pointKey, PersistentDataType.INTEGER_ARRAY, new int[]{spot.getBlockX(), spot.getBlockY(), spot.getBlockZ()});
            player.setFallDistance(0);
            player.setNoDamageTicks(60);
            player.playSound(player, Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.2f);
            player.sendMessage(plugin.lang().msg("spawn-choice.chosen",
                    Placeholder.component("place", name(place)),
                    LangManager.ph("x", String.valueOf(spot.getBlockX())), LangManager.ph("z", String.valueOf(spot.getBlockZ()))));
            plugin.getLogger().info(player.getName() + " starts in " + place.id() + " at "
                    + spot.getBlockX() + " " + spot.getBlockY() + " " + spot.getBlockZ() + ".");
        });
    }

    /** Solid dry ground at or above sea level with room to stand, or null. */
    private static Location safe(World world, int x, int z) {
        Block top = world.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        if (!top.isSolid() || BAD.contains(top.getType()) || top.getY() < world.getSeaLevel() - 1) return null;
        Block feet = top.getRelative(BlockFace.UP);
        Block head = feet.getRelative(BlockFace.UP);
        if (!open(feet) || !open(head)) return null;
        return new Location(world, x + 0.5, top.getY() + 1, z + 0.5);
    }

    private static boolean open(Block block) {
        return block.isPassable() && !block.isLiquid() && block.getType() != Material.FIRE
                && block.getType() != Material.SOUL_FIRE && block.getType() != Material.SWEET_BERRY_BUSH;
    }

    /** A death without a bed or anchor leads back to the chosen place. Before Countries, whose battles have their own. */
    @EventHandler(priority = EventPriority.LOW)
    public void onRespawn(PlayerRespawnEvent event) {
        if (!respawnThere || event.isBedSpawn() || event.isAnchorSpawn()) return;
        int[] point = event.getPlayer().getPersistentDataContainer().get(pointKey, PersistentDataType.INTEGER_ARRAY);
        if (point == null || point.length != 3) return;
        World world = plugin.getServer().getWorlds().getFirst();
        // The spot may have been built over since.
        for (int[] step : new int[][]{{0, 0}, {2, 0}, {-2, 0}, {0, 2}, {0, -2}, {4, 4}, {-4, -4}, {4, -4}, {-4, 4}}) {
            Location spot = safe(world, point[0] + step[0], point[2] + step[1]);
            if (spot != null) {
                event.setRespawnLocation(spot);
                return;
            }
        }
    }

    // ---- while choosing ----

    private void hold(Player player, Cancellable event) {
        if (choosing.contains(player.getUniqueId())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (!event.hasChangedPosition() || !choosing.contains(event.getPlayer().getUniqueId())) return;
        // Falling to the ground is fine; walking off is not.
        Location from = event.getFrom();
        Location to = event.getTo();
        if (from.getX() == to.getX() && from.getZ() == to.getZ() && to.getY() <= from.getY()) return;
        event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && event.getCause() != EntityDamageEvent.DamageCause.KILL) hold(player, event);
    }

    @EventHandler(ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player) hold(player, event);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent event) {
        if (event.getTarget() instanceof Player player) hold(player, event);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        hold(event.getPlayer(), event);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        hold(event.getPlayer(), event);
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        hold(event.getPlayer(), event);
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        hold(event.getPlayer(), event);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        hold(event.getPlayer(), event);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player) hold(player, event);
    }
}
