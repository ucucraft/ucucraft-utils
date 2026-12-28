package com.ucucraft.utils.modules;

import com.ucucraft.utils.UcucraftUtils;
import com.ucucraft.utils.core.AbstractModule;
import org.bukkit.ExplosionResult;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Barrel;
import org.bukkit.block.Block;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A broken barrel keeps what is in it, like a shulker box, and placing it puts everything back (the
 * game does that part). In return barrels go into no storage, so they can't be nested.
 */
public final class PortableBarrelsModule extends AbstractModule {

    private static final long MESSAGE_COOLDOWN_MS = 3000;

    private final Map<UUID, Long> lastMessage = new HashMap<>();
    private boolean blockEmpty;

    public PortableBarrelsModule(UcucraftUtils plugin) {
        super(plugin);
    }

    @Override
    public String id() {
        return "portable-barrels";
    }

    @Override
    public void onEnable() {
        blockEmpty = config().getBoolean("block-empty", true);
        registerListener();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        lastMessage.clear();
    }

    // --- Breaking -------------------------------------------------------------------------------

    /** The contents were dropped beside the barrel; they go into it instead. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDrop(BlockDropItemEvent event) {
        if (!(event.getBlockState() instanceof Barrel barrel)) return;
        List<ItemStack> packed = pack(barrel);
        if (packed.isEmpty()) return;
        // Only when everything that was inside is among the drops, or it would be there twice.
        int inside = 0, dropped = 0;
        for (ItemStack item : barrel.getSnapshotInventory().getContents()) if (item != null) inside += item.getAmount();
        for (Item item : event.getItems()) dropped += item.getItemStack().getAmount();
        if (dropped < inside) return;

        Iterator<Item> drops = event.getItems().iterator();
        int next = 0;
        while (drops.hasNext()) {
            Item drop = drops.next();
            if (next < packed.size()) drop.setItemStack(packed.get(next++));
            else drops.remove();
        }
        Location at = event.getBlock().getLocation().toCenterLocation();
        while (next < packed.size()) at.getWorld().dropItem(at, packed.get(next++));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent event) {
        explode(event.blockList(), event.getExplosionResult());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onExplode(BlockExplodeEvent event) {
        explode(event.blockList(), event.getExplosionResult());
    }

    /** At MONITOR, when protection has already taken its blocks off the list. */
    private void explode(List<Block> blocks, ExplosionResult result) {
        if (result != ExplosionResult.DESTROY && result != ExplosionResult.DESTROY_WITH_DECAY) return;
        blocks.removeIf(block -> {
            if (block.getType() != Material.BARREL || !(block.getState() instanceof Barrel barrel)) return false;
            List<ItemStack> packed = pack(barrel);
            if (packed.isEmpty()) return false;
            barrel.getInventory().clear();
            block.setType(Material.AIR);
            Location at = block.getLocation().toCenterLocation();
            for (ItemStack item : packed) block.getWorld().dropItemNaturally(at, item);
            return true;
        });
    }

    /**
     * The barrel with its contents, then whatever may not travel inside it (shulker boxes and other
     * barrels). Empty when there is nothing to pack, so an empty barrel stays an ordinary, stackable one.
     */
    static List<ItemStack> pack(Barrel barrel) {
        ItemStack item = new ItemStack(Material.BARREL);
        BlockStateMeta meta = (BlockStateMeta) item.getItemMeta();
        Barrel inside = (Barrel) meta.getBlockState();
        List<ItemStack> result = new ArrayList<>();
        ItemStack[] contents = barrel.getSnapshotInventory().getContents();
        boolean any = false;
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack content = contents[slot];
            if (content == null || content.isEmpty()) continue;
            if (nests(content.getType())) {
                result.add(content.clone());
            } else {
                inside.getSnapshotInventory().setItem(slot, content.clone());
                any = true;
            }
        }
        if (!any && result.isEmpty()) return List.of();
        if (any) {
            meta.setBlockState(inside);
            meta.setMaxStackSize(1);
        }
        if (barrel.customName() != null) meta.customName(barrel.customName());
        item.setItemMeta(meta);
        result.addFirst(item);
        return result;
    }

    private static boolean nests(Material type) {
        return type == Material.BARREL || Tag.SHULKER_BOXES.isTagged(type);
    }

    // --- Keeping barrels out of storage ---------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        ItemStack cursor = event.getCursor(), current = event.getCurrentItem();
        Inventory top = event.getView().getTopInventory();
        boolean inTop = event.getRawSlot() >= 0 && event.getRawSlot() < top.getSize();
        boolean blocked = switch (event.getAction()) {
            // A bundle would carry them past everything below.
            case PICKUP_ALL_INTO_BUNDLE, PICKUP_SOME_INTO_BUNDLE -> barrel(current);
            case PLACE_ALL_INTO_BUNDLE, PLACE_SOME_INTO_BUNDLE -> barrel(cursor);
            case PLACE_ALL, PLACE_SOME, PLACE_ONE, SWAP_WITH_CURSOR -> inTop && refuses(top, cursor);
            case MOVE_TO_OTHER_INVENTORY -> !inTop && refuses(top, current);
            case HOTBAR_SWAP, HOTBAR_MOVE_AND_READD -> inTop && refuses(top, event.getHotbarButton() >= 0
                    ? event.getWhoClicked().getInventory().getItem(event.getHotbarButton())
                    : event.getWhoClicked().getInventory().getItemInOffHand());
            default -> false;
        };
        if (!blocked) return;
        event.setCancelled(true);
        tell(event.getWhoClicked());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!refuses(top, event.getOldCursor()) || event.getRawSlots().stream().noneMatch(slot -> slot < top.getSize())) return;
        event.setCancelled(true);
        tell(event.getWhoClicked());
    }

    /** Hoppers and droppers. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(InventoryMoveItemEvent event) {
        if (refuses(event.getDestination(), event.getItem())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHopperPickup(InventoryPickupItemEvent event) {
        if (refuses(event.getInventory(), event.getItem().getItemStack())) event.setCancelled(true);
    }

    /** Crafting with a full barrel would lose what is in it. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCraft(PrepareItemCraftEvent event) {
        for (ItemStack item : event.getInventory().getMatrix()) {
            if (filled(item)) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }

    private boolean refuses(Inventory inventory, ItemStack item) {
        if (item == null || item.getType() != Material.BARREL) return false;
        return switch (inventory.getType()) {
            case CHEST, ENDER_CHEST, SHULKER_BOX, BARREL, HOPPER, DISPENSER, DROPPER, CRAFTER, DECORATED_POT, SHELF -> barrel(item);
            // As fuel it would burn with everything in it.
            case FURNACE, BLAST_FURNACE, SMOKER -> filled(item);
            default -> inventory.getHolder(false) instanceof AbstractHorse && barrel(item);
        };
    }

    /** Whether this is a barrel that must stay out of storage. */
    private boolean barrel(ItemStack item) {
        return item != null && item.getType() == Material.BARREL && (blockEmpty || filled(item));
    }

    static boolean filled(ItemStack item) {
        return item != null && item.getType() == Material.BARREL && item.getItemMeta() instanceof BlockStateMeta meta
                && meta.hasBlockState() && meta.getBlockState() instanceof Barrel barrel && !barrel.getSnapshotInventory().isEmpty();
    }

    private void tell(HumanEntity who) {
        if (!(who instanceof Player player)) return;
        long now = System.currentTimeMillis();
        Long last = lastMessage.get(player.getUniqueId());
        if (last != null && now - last < MESSAGE_COOLDOWN_MS) return;
        lastMessage.put(player.getUniqueId(), now);
        player.sendMessage(plugin.lang().msg("portable-barrels.no-storage"));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastMessage.remove(event.getPlayer().getUniqueId());
    }
}
