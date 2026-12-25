package de.notapng.strength;

import com.destroystokyo.paper.event.inventory.PrepareResultEvent;
import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import com.nexomc.nexo.api.events.NexoItemsLoadedEvent;
import io.papermc.paper.event.player.PlayerPurchaseEvent;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.Crafter;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.CartographyInventory;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantInventory;
import org.bukkit.inventory.Recipe;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

final class StrengthListener implements Listener {

    private final StrengthPlugin plugin;
    private final Map<UUID, Integer> lastUse = new HashMap<>();

    StrengthListener(StrengthPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onNexoItemsLoaded(NexoItemsLoadedEvent event) {
        // Recipes may only be changed on the main thread
        Bukkit.getScheduler().runTask(plugin, plugin::registerRecipe);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        plugin.apply(event.getPlayer());
        event.getPlayer().discoverRecipe(plugin.recipeKey());
    }

    @EventHandler
    public void onRespawn(PlayerPostRespawnEvent event) {
        plugin.apply(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        if (killer != null && !killer.equals(victim)) {
            handleKill(victim, killer);
        } else if (plugin.getConfig().getBoolean("natural-death.lose-strength")) {
            int before = plugin.strength(victim.getUniqueId());
            int after = plugin.rules().onNaturalDeath(before);
            if (after != before) {
                update(victim, after, "natural-death");
            }
        }
    }

    private void handleKill(Player victim, Player killer) {
        int victimBefore = plugin.strength(victim.getUniqueId());
        int killerBefore = plugin.strength(killer.getUniqueId());
        StrengthRules.KillResult result = plugin.rules().onKill(victimBefore, killerBefore);

        if (result.victim() != victimBefore) {
            update(victim, result.victim(), "killed");
        }
        if (result.killer() != killerBefore) {
            update(killer, result.killer(), "kill");
        }
        if (result.dropItem()) {
            plugin.createItem().ifPresent(item -> {
                plugin.drop(victim.getLocation(), item);
                plugin.message(killer, "max-drop");
            });
        }
    }

    private void update(Player player, int strength, String messageKey) {
        plugin.setStrength(player.getUniqueId(), strength);
        plugin.message(player, messageKey, Placeholder.unparsed("strength", Integer.toString(strength)));
    }

    @EventHandler(priority = EventPriority.HIGH)
    @SuppressWarnings("deprecation") // Material#isInteractable has no replacement
    public void onUse(PlayerInteractEvent event) {
        if (!event.getAction().isRightClick() || event.useItemInHand() == Event.Result.DENY
                || !plugin.isStrengthItem(event.getItem())) {
            return;
        }
        Player player = event.getPlayer();
        Block block = event.getClickedBlock();
        if (block != null && !player.isSneaking() && block.getType().isInteractable()) {
            return;
        }
        event.setCancelled(true);

        // The client may send one packet per hand for a single click
        Integer previous = lastUse.put(player.getUniqueId(), Bukkit.getCurrentTick());
        if (previous != null && previous == Bukkit.getCurrentTick()) {
            return;
        }

        int strength = plugin.strength(player.getUniqueId());
        if (!plugin.rules().canConsume(strength)) {
            plugin.message(player, "max-reached");
            return;
        }
        EquipmentSlot hand = event.getHand();
        ItemStack held = player.getInventory().getItem(hand);
        held.setAmount(held.getAmount() - 1);
        player.getInventory().setItem(hand, held);
        update(player, strength + 1, "consumed");
    }

    // The item is paper underneath, so keep vanilla mechanics from using it up
    @EventHandler
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        if (isVanilla(event.getRecipe()) && containsStrengthItem(event.getInventory().getMatrix())) {
            event.getInventory().setResult(null);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onCrafter(CrafterCraftEvent event) {
        if (isVanilla(event.getRecipe()) && event.getBlock().getState() instanceof Crafter crafter
                && containsStrengthItem(crafter.getInventory().getContents())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPrepareResult(PrepareResultEvent event) {
        if (event.getInventory() instanceof CartographyInventory inventory
                && containsStrengthItem(inventory.getContents())) {
            event.setResult(null);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPurchase(PlayerPurchaseEvent event) {
        Inventory top = event.getPlayer().getOpenInventory().getTopInventory();
        if (top instanceof MerchantInventory merchant
                && (plugin.isStrengthItem(merchant.getItem(0)) || plugin.isStrengthItem(merchant.getItem(1)))) {
            event.setCancelled(true);
        }
    }

    private boolean isVanilla(Recipe recipe) {
        return recipe instanceof Keyed keyed && keyed.getKey().getNamespace().equals(NamespacedKey.MINECRAFT);
    }

    private boolean containsStrengthItem(ItemStack[] items) {
        return Arrays.stream(items).anyMatch(plugin::isStrengthItem);
    }
}
