package com.birdflop.chestshopreceipts;

import com.Acrobot.ChestShop.Database.Account;
import com.Acrobot.ChestShop.Economy.Economy;
import com.Acrobot.ChestShop.UUIDs.NameManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

/**
 * {@code /receipts [page]}
 */
final class ReceiptsCommand implements TabExecutor {
    private final ChestShopReceipts plugin;
    private final int pageSize;
    private final DateTimeFormatter dateFormat;

    ReceiptsCommand(ChestShopReceipts plugin, int pageSize, DateTimeFormatter dateFormat) {
        this.plugin = plugin;
        this.pageSize = pageSize;
        this.dateFormat = dateFormat;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Only players have receipts.", NamedTextColor.RED));
            return true;
        }
        if (args.length > 1) {
            return false;
        }

        int page = 1;
        if (args.length == 1) {
            try {
                page = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                return false;
            }
            if (page < 1) {
                return false;
            }
        }

        plugin.loadPage(player.getUniqueId(), page, pageSize).whenComplete((result, error) ->
                plugin.runOnMainThread(() -> {
                    if (error != null) {
                        player.sendMessage(Component.text("Your receipts could not be loaded. Please try again later.", NamedTextColor.RED));
                    } else {
                        show(player, result);
                    }
                }));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        return List.of();
    }

    private void show(Player player, ReceiptPage page) {
        if (page.receipts().isEmpty()) {
            player.sendMessage(Component.text("You haven't bought anything from a chest shop yet.", NamedTextColor.YELLOW));
            return;
        }

        player.sendMessage(Component.text("Your receipts ", NamedTextColor.GOLD)
                .append(Component.text("(page " + page.number() + " of " + page.total() + ")", NamedTextColor.GRAY)));
        for (Receipt receipt : page.receipts()) {
            player.sendMessage(line(receipt));
        }
        if (page.total() > 1) {
            player.sendMessage(Component.text()
                    .append(pageButton("« Newer", page.number() - 1, page.total()))
                    .append(Component.text("  |  ", NamedTextColor.DARK_GRAY))
                    .append(pageButton("Older »", page.number() + 1, page.total())));
        }
    }

    private Component line(Receipt receipt) {
        return Component.text()
                .color(NamedTextColor.GRAY)
                .append(Component.text(dateFormat.format(receipt.time()), NamedTextColor.DARK_GRAY))
                .append(Component.text(" "))
                .append(Component.text(receipt.quantity() + "x ", NamedTextColor.WHITE))
                .append(itemName(receipt))
                .append(Component.text(" from "))
                .append(Component.text(ownerName(receipt.owner()), NamedTextColor.AQUA))
                .append(Component.text(" for "))
                .append(price(receipt.price()))
                .build();
    }

    /** The price as the server's economy plugin writes it, or the plain number if none answers. */
    private static Component price(BigDecimal price) {
        String formatted = Economy.formatBalance(price);
        if (formatted == null || formatted.isEmpty()) {
            formatted = price.toPlainString();
        }
        return LegacyComponentSerializer.legacySection().deserialize(formatted)
                .colorIfAbsent(NamedTextColor.GREEN);
    }

    private Component itemName(Receipt receipt) {
        try {
            // Includes the item tooltip on hover.
            return ItemStack.deserializeBytes(receipt.item()).displayName();
        } catch (RuntimeException e) {
            return Component.text("[" + receipt.itemType() + "]", NamedTextColor.WHITE);
        }
    }

    /** The owner's current name. Never falls back to showing the UUID. */
    private static String ownerName(UUID owner) {
        Account account = NameManager.getAccount(owner);
        String name = account != null ? account.getName() : Bukkit.getOfflinePlayer(owner).getName();
        return name != null ? name : "Unknown player";
    }

    private static Component pageButton(String text, int target, int total) {
        if (target < 1 || target > total) {
            return Component.text(text, NamedTextColor.DARK_GRAY);
        }
        return Component.text(text, NamedTextColor.YELLOW)
                .hoverEvent(Component.text("Go to page " + target))
                .clickEvent(ClickEvent.runCommand("/chestshopreceipts:receipts " + target));
    }
}
