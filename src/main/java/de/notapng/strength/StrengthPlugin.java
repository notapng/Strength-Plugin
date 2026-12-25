package de.notapng.strength;

import com.nexomc.nexo.api.NexoItems;
import com.nexomc.nexo.items.ItemBuilder;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;

public final class StrengthPlugin extends JavaPlugin {

    private final NamespacedKey modifierKey = new NamespacedKey(this, "strength");
    private final NamespacedKey recipeKey = new NamespacedKey(this, "strength_item");

    private StrengthStore store;
    private StrengthRules rules;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        try {
            store = new StrengthStore(new File(getDataFolder(), "data.yml"), getLogger());
        } catch (IOException | InvalidConfigurationException e) {
            getLogger().log(Level.SEVERE, "Could not read data.yml, disabling to protect the data", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        loadRules();

        getServer().getPluginManager().registerEvents(new StrengthListener(this), this);
        PluginCommand command = Objects.requireNonNull(getCommand("strength"));
        StrengthCommand executor = new StrengthCommand(this);
        command.setExecutor(executor);
        command.setTabCompleter(executor);

        getServer().getOnlinePlayers().forEach(this::apply);
        // In case Nexo loaded its items before this plugin could listen; otherwise the event registers it
        getServer().getScheduler().runTask(this, () -> {
            if (NexoItems.itemFromId(itemId()) != null) {
                registerRecipe();
            }
        });
    }

    @Override
    public void onDisable() {
        getServer().getOnlinePlayers().forEach(this::removeModifier);
    }

    void reload() {
        reloadConfig();
        loadRules();
        registerRecipe();
        getServer().getOnlinePlayers().forEach(this::apply);
    }

    private void loadRules() {
        rules = new StrengthRules(
                getConfig().getInt("strength.start"),
                getConfig().getInt("strength.min"),
                getConfig().getInt("strength.max"));
    }

    StrengthRules rules() {
        return rules;
    }

    NamespacedKey recipeKey() {
        return recipeKey;
    }

    int strength(UUID player) {
        return rules.clamp(store.get(player).orElse(rules.start()));
    }

    void setStrength(UUID player, int strength) {
        store.set(player, rules.clamp(strength));
        Player online = getServer().getPlayer(player);
        if (online != null) {
            apply(online);
        }
    }

    void apply(Player player) {
        removeModifier(player);
        AttributeInstance damage = player.getAttribute(Attribute.ATTACK_DAMAGE);
        double bonus = strength(player.getUniqueId()) * getConfig().getDouble("strength.damage-per-point");
        if (damage != null && bonus != 0) {
            damage.addTransientModifier(new AttributeModifier(
                    modifierKey, bonus, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.ANY));
        }
    }

    private void removeModifier(Player player) {
        AttributeInstance damage = player.getAttribute(Attribute.ATTACK_DAMAGE);
        if (damage != null) {
            damage.removeModifier(modifierKey);
        }
    }

    private String itemId() {
        return getConfig().getString("item.nexo-id", "strength_item");
    }

    boolean isStrengthItem(ItemStack item) {
        return item != null && !item.isEmpty() && itemId().equals(NexoItems.idFromItem(item));
    }

    Optional<ItemStack> createItem() {
        ItemBuilder builder = NexoItems.itemFromId(itemId());
        if (builder == null) {
            getLogger().warning("Nexo item '" + itemId() + "' is not loaded. Is items/strength.yml installed in Nexo?");
            return Optional.empty();
        }
        return Optional.of(builder.build());
    }

    /** Puts the items into the inventory and drops whatever does not fit. */
    void give(Player player, ItemStack item, int amount) {
        int stackSize = item.getMaxStackSize();
        for (int left = amount; left > 0; left -= stackSize) {
            ItemStack stack = item.asQuantity(Math.min(left, stackSize));
            player.getInventory().addItem(stack).values().forEach(rest -> drop(player.getLocation(), rest));
        }
    }

    void drop(Location location, ItemStack item) {
        // Invulnerable so lava or end crystals from the same fight cannot destroy it
        location.getWorld().dropItemNaturally(location, item, entity -> entity.setInvulnerable(true));
    }

    void registerRecipe() {
        Bukkit.removeRecipe(recipeKey, true);
        if (!getConfig().getBoolean("recipe.enabled")) {
            return;
        }
        Optional<ItemStack> result = createItem();
        if (result.isEmpty()) {
            return;
        }
        try {
            ShapedRecipe recipe = new ShapedRecipe(recipeKey, result.get());
            recipe.shape(getConfig().getStringList("recipe.shape").toArray(String[]::new));
            ConfigurationSection ingredients =
                    Objects.requireNonNull(getConfig().getConfigurationSection("recipe.ingredients"));
            for (String symbol : ingredients.getKeys(false)) {
                Material material = Material.matchMaterial(ingredients.getString(symbol, ""));
                if (material == null) {
                    throw new IllegalArgumentException("Unknown material for ingredient " + symbol);
                }
                recipe.setIngredient(symbol.charAt(0), material);
            }
            Bukkit.addRecipe(recipe, true);
            getServer().getOnlinePlayers().forEach(player -> player.discoverRecipe(recipeKey));
        } catch (IllegalArgumentException e) {
            getLogger().log(Level.WARNING, "Invalid recipe in config.yml", e);
        }
    }

    void message(CommandSender receiver, String key, TagResolver... placeholders) {
        String text = getConfig().getString("messages." + key, key);
        receiver.sendMessage(MiniMessage.miniMessage().deserialize(text, placeholders));
    }
}
