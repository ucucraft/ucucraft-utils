package com.ucucraft.utils.modules;

import com.ucucraft.utils.UcucraftUtils;
import com.ucucraft.utils.core.AbstractModule;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.world.EntitiesLoadEvent;

import java.util.EnumSet;
import java.util.Set;

/**
 * No villagers anywhere: they never spawn (breeding, eggs, structures, commands), zombie villagers
 * cannot be cured, and any already in the world are removed as their chunks load. Wandering traders
 * and their llamas go too unless {@code wandering-traders} is false. Zombie villagers stay.
 */
public final class NoVillagersModule extends AbstractModule {

    private final Set<EntityType> banned = EnumSet.noneOf(EntityType.class);
    private int removed;

    public NoVillagersModule(UcucraftUtils plugin) {
        super(plugin);
    }

    @Override
    public String id() {
        return "no-villagers";
    }

    @Override
    public void onEnable() {
        banned.clear();
        banned.add(EntityType.VILLAGER);
        if (config().getBoolean("wandering-traders", true)) {
            banned.add(EntityType.WANDERING_TRADER);
            banned.add(EntityType.TRADER_LLAMA);
        }
        registerListener();
        removed = 0;
        for (World world : plugin.getServer().getWorlds()) {
            for (Entity entity : world.getEntities()) sweep(entity);
        }
        if (removed > 0) plugin.getLogger().info("Removed " + removed + " villager(s) and trader(s) from loaded chunks.");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        if (banned.contains(event.getEntityType())) event.setCancelled(true);
    }

    /** Curing a zombie villager would turn it into a villager. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTransform(EntityTransformEvent event) {
        for (Entity entity : event.getTransformedEntities()) {
            if (banned.contains(entity.getType())) {
                event.setCancelled(true);
                return;
            }
        }
    }

    /** Villagers saved in the world before this module, or placed by village generation. */
    @EventHandler
    public void onLoad(EntitiesLoadEvent event) {
        for (Entity entity : event.getEntities()) sweep(entity);
    }

    private void sweep(Entity entity) {
        if (!banned.contains(entity.getType()) || !entity.isValid()) return;
        entity.remove();
        removed++;
    }
}
