package com.ucucraft.utils.modules;

import com.ucucraft.utils.UcucraftUtils;
import com.ucucraft.utils.core.AbstractModule;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Roads are faster. A player on a path or paved road walks a little faster, and anything ridden
 * (horses, donkeys, camels, llamas, pigs, striders, the Mobs steeds) runs noticeably faster.
 * Rough roads (gravel, planks) give half. The bonus is a transient movement-speed modifier, so it
 * is never saved with the player or the animal; in a jump the ground below counts, and the bonus is
 * taken off as soon as the walker leaves the road, dismounts or quits.
 */
public final class RoadSpeedModule extends AbstractModule {

    private final Map<Material, Double> roads = new EnumMap<>(Material.class);
    /** Entities that carry the modifier now, with its amount. */
    private final Map<UUID, Boost> boosted = new HashMap<>();
    private NamespacedKey key;
    private double player;
    private double mount;
    private BukkitTask task;

    private record Boost(LivingEntity entity, double amount) {}

    public RoadSpeedModule(UcucraftUtils plugin) {
        super(plugin);
    }

    @Override
    public String id() {
        return "road-speed";
    }

    @Override
    public void onEnable() {
        key = new NamespacedKey(plugin, "road_speed");
        player = Math.max(0, config().getDouble("player", 0.12));
        mount = Math.max(0, config().getDouble("mount", 0.35));
        roads.clear();
        add(config().getStringList("rough"), 0.5);
        add(config().getStringList("roads"), 1.0);
        long period = Math.max(1, config().getLong("check-ticks", 4));
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, period, period);
    }

    @Override
    public void onDisable() {
        if (task != null) task.cancel();
        task = null;
        for (Boost boost : boosted.values()) strip(boost.entity());
        boosted.clear();
        super.onDisable();
    }

    /** Block names with * as a wildcard, or #name for a block tag. Later lists win. */
    private void add(List<String> patterns, double weight) {
        for (String raw : patterns) {
            String pattern = raw.trim();
            if (pattern.isEmpty()) continue;
            if (pattern.startsWith("#")) {
                NamespacedKey tagKey = NamespacedKey.fromString(pattern.substring(1).toLowerCase(Locale.ROOT));
                Tag<Material> tag = tagKey == null ? null : plugin.getServer().getTag(Tag.REGISTRY_BLOCKS, tagKey, Material.class);
                if (tag == null) {
                    plugin.getLogger().warning("road-speed: unknown block tag " + pattern);
                    continue;
                }
                for (Material m : tag.getValues()) roads.put(m, weight);
                continue;
            }
            Pattern regex = Pattern.compile(pattern.toUpperCase(Locale.ROOT).replace("*", ".*"));
            int found = 0;
            for (Material m : Material.values()) {
                if (!m.isBlock() || m.isLegacy() || m.isAir() || !regex.matcher(m.name()).matches()) continue;
                roads.put(m, weight);
                found++;
            }
            if (found == 0) plugin.getLogger().warning("road-speed: no blocks match " + pattern);
        }
    }

    private void tick() {
        Set<UUID> kept = new HashSet<>();
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            Entity vehicle = p.getVehicle();
            if (vehicle != null) {
                // A rider's own speed does nothing, and left on it would only widen the view.
                set(p, 0);
                if (vehicle instanceof LivingEntity steed && !(vehicle instanceof Player)
                        && !steed.getPassengers().isEmpty() && steed.getPassengers().getFirst() == p) {
                    if (update(steed, mount)) kept.add(steed.getUniqueId());
                }
                continue;
            }
            boolean walking = !p.isFlying() && !p.isGliding() && !p.isSwimming() && !p.isRiptiding()
                    && p.getGameMode() != GameMode.SPECTATOR;
            if (update(p, walking ? player : 0)) kept.add(p.getUniqueId());
        }
        Iterator<Map.Entry<UUID, Boost>> it = boosted.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Boost> entry = it.next();
            if (kept.contains(entry.getKey())) continue;
            strip(entry.getValue().entity());
            it.remove();
        }
    }

    /** Sets the bonus for what is under the entity; returns whether it still has one. */
    private boolean update(LivingEntity entity, double bonus) {
        Boost now = boosted.get(entity.getUniqueId());
        double road = bonus <= 0 ? 0 : entity.isOnGround() ? under(entity) : below(entity);
        // Nothing below within a jump's height (a fall, a bridge's edge): the bonus stays as it was.
        if (road < 0) return now != null;
        double amount = bonus * road;
        set(entity, amount);
        return amount > 0;
    }

    /** How much of a road the entity stands on: 1, 0.5 for rough, 0 for none. */
    private double under(LivingEntity entity) {
        // A little below the feet, so paths, slabs and carpets count as the block walked on.
        Material type = entity.getLocation().subtract(0, 0.2, 0).getBlock().getType();
        return roads.getOrDefault(type, 0.0);
    }

    /** The same for the ground under a jump, so sprint-jumping neither misses the bonus nor carries it off the road; -1 for none near. */
    private double below(LivingEntity entity) {
        var block = entity.getLocation().subtract(0, 0.2, 0).getBlock();
        for (int i = 0; i < 3; i++, block = block.getRelative(0, -1, 0)) {
            Double road = roads.get(block.getType());
            if (road != null) return road;
            if (!block.isPassable() || block.isLiquid()) return 0;
        }
        return -1;
    }

    private void set(LivingEntity entity, double amount) {
        Boost now = boosted.get(entity.getUniqueId());
        if (now == null ? amount <= 0 : Math.abs(now.amount() - amount) < 1e-4) return;
        AttributeInstance speed = entity.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speed == null) return;
        speed.removeModifier(key);
        if (amount <= 0) {
            boosted.remove(entity.getUniqueId());
            return;
        }
        speed.addTransientModifier(new AttributeModifier(key, amount, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        boosted.put(entity.getUniqueId(), new Boost(entity, amount));
    }

    private void strip(LivingEntity entity) {
        if (!entity.isValid() && !(entity instanceof Player)) return;
        AttributeInstance speed = entity.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(key);
    }
}
