package com.ucucraft.utils.modules;

import com.ucucraft.utils.UcucraftUtils;
import com.ucucraft.utils.core.AbstractModule;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;

/** Vanilla has no bell recipe, and without villagers and villages there is no other steady source. */
public final class BellRecipeModule extends AbstractModule {

    private final NamespacedKey key;

    public BellRecipeModule(UcucraftUtils plugin) {
        super(plugin);
        key = new NamespacedKey(plugin, "bell");
    }

    @Override
    public String id() {
        return "bell-recipe";
    }

    @Override
    public void onEnable() {
        ShapedRecipe recipe = new ShapedRecipe(key, new ItemStack(Material.BELL));
        recipe.shape(" S ", "GGG", "GNG");
        recipe.setIngredient('S', Material.STICK);
        recipe.setIngredient('G', Material.GOLD_INGOT);
        recipe.setIngredient('N', Material.GOLD_NUGGET);
        Bukkit.removeRecipe(key);
        Bukkit.addRecipe(recipe, true);
        for (Player player : Bukkit.getOnlinePlayers()) player.discoverRecipe(key);
    }

    /** Shows the recipe in the recipe book. */
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        event.getPlayer().discoverRecipe(key);
    }

    @Override
    public void onDisable() {
        super.onDisable();
        Bukkit.removeRecipe(key, true);
    }
}
