package de.notapng.strength;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

final class StrengthCommand implements TabExecutor {

    private static final String ADMIN = "strength.admin";
    private static final int MAX_GIVE = 2304;

    private final StrengthPlugin plugin;

    StrengthCommand(StrengthPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (List.of("set", "item", "reload").contains(sub) && !sender.hasPermission(ADMIN)) {
            plugin.message(sender, "no-permission");
            return true;
        }
        switch (sub) {
            case "" -> show(sender);
            case "set" -> set(sender, args);
            case "withdraw" -> withdraw(sender, args);
            case "item" -> item(sender, args);
            case "reload" -> {
                plugin.reload();
                plugin.message(sender, "reloaded");
            }
            default -> plugin.message(sender, "usage");
        }
        return true;
    }

    private void show(CommandSender sender) {
        if (sender instanceof Player player) {
            plugin.message(player, "show",
                    Placeholder.unparsed("strength", Integer.toString(plugin.strength(player.getUniqueId()))),
                    Placeholder.unparsed("max", Integer.toString(plugin.rules().max())));
        } else {
            plugin.message(sender, "players-only");
        }
    }

    private void set(CommandSender sender, String[] args) {
        Integer amount = args.length == 3 ? parse(args[2]) : null;
        if (amount == null) {
            plugin.message(sender, "usage");
            return;
        }
        OfflinePlayer target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            target = Bukkit.getOfflinePlayerIfCached(args[1]);
        }
        if (target == null) {
            plugin.message(sender, "unknown-player", Placeholder.unparsed("player", args[1]));
            return;
        }
        plugin.setStrength(target.getUniqueId(), amount);
        plugin.message(sender, "set",
                Placeholder.unparsed("player", args[1]),
                Placeholder.unparsed("strength", Integer.toString(plugin.strength(target.getUniqueId()))));
    }

    private void withdraw(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.message(sender, "players-only");
            return;
        }
        Integer amount = args.length == 2 ? parse(args[1]) : null;
        if (amount == null) {
            plugin.message(player, "usage");
            return;
        }
        int strength = plugin.strength(player.getUniqueId());
        boolean keepStart = plugin.getConfig().getBoolean("withdraw.prevent-below-start");
        if (!plugin.rules().canWithdraw(strength, amount, keepStart)) {
            plugin.message(player, "cannot-withdraw");
            return;
        }
        ItemStack item = plugin.createItem().orElse(null);
        if (item == null) {
            plugin.message(player, "item-missing");
            return;
        }
        plugin.setStrength(player.getUniqueId(), strength - amount);
        plugin.give(player, item, amount);
        plugin.message(player, "withdrawn",
                Placeholder.unparsed("amount", Integer.toString(amount)),
                Placeholder.unparsed("strength", Integer.toString(strength - amount)));
    }

    private void item(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.message(sender, "players-only");
            return;
        }
        Integer amount = args.length == 2 ? parse(args[1]) : null;
        if (amount == null || amount < 1 || amount > MAX_GIVE) {
            plugin.message(player, "usage");
            return;
        }
        plugin.createItem().ifPresentOrElse(
                item -> plugin.give(player, item, amount),
                () -> plugin.message(player, "item-missing"));
    }

    private static Integer parse(String value) {
        try {
            return Integer.valueOf(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String alias, String[] args) {
        if (args.length == 1) {
            Stream<String> options = sender.hasPermission(ADMIN)
                    ? Stream.of("set", "withdraw", "item", "reload")
                    : Stream.of("withdraw");
            return options.filter(option -> option.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        }
        // null lets the server suggest player names
        return args.length == 2 && args[0].equalsIgnoreCase("set") ? null : List.of();
    }
}
