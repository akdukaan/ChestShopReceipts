package com.birdflop.chestshopreceipts;

import com.Acrobot.ChestShop.Database.Account;
import com.Acrobot.ChestShop.Economy.Economy;
import com.Acrobot.ChestShop.UUIDs.NameManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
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

final class ReceiptsCommand implements TabExecutor {
    private final ChestShopReceipts plugin;
    private final int pageSize;
    private final DateTimeFormatter dateFormat;
    private final Messages messages;

    ReceiptsCommand(ChestShopReceipts plugin, int pageSize, DateTimeFormatter dateFormat, Messages messages) {
        this.plugin = plugin;
        this.pageSize = pageSize;
        this.dateFormat = dateFormat;
        this.messages = messages;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            messages.send(sender, "players-only");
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
                        messages.send(player, "load-failed");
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
            messages.send(player, "no-receipts");
            return;
        }

        messages.send(player, "header",
                Placeholder.unparsed("page", String.valueOf(page.number())),
                Placeholder.unparsed("pages", String.valueOf(page.total())));
        for (Receipt receipt : page.receipts()) {
            messages.send(player, "receipt",
                    Placeholder.unparsed("time", dateFormat.format(receipt.time())),
                    Placeholder.unparsed("quantity", String.valueOf(receipt.quantity())),
                    Placeholder.component("item", itemName(receipt)),
                    Placeholder.unparsed("owner", ownerName(receipt.owner())),
                    Placeholder.component("price", price(receipt.price())));
        }
        if (page.total() > 1) {
            messages.send(player, "footer",
                    Placeholder.component("newer", pageButton("newer-button", page.number() - 1, page.total())),
                    Placeholder.component("older", pageButton("older-button", page.number() + 1, page.total())));
        }
    }

    private static Component price(BigDecimal price) {
        String formatted = Economy.formatBalance(price);
        if (formatted == null || formatted.isEmpty()) {
            formatted = price.toPlainString();
        }
        return LegacyComponentSerializer.legacySection().deserialize(formatted);
    }

    private static Component itemName(Receipt receipt) {
        try {
            return ItemStack.deserializeBytes(receipt.item()).displayName();
        } catch (RuntimeException e) {
            return Component.text("[" + receipt.itemType() + "]");
        }
    }

    /** The owner's current name. Never falls back to showing the UUID. */
    private String ownerName(UUID owner) {
        Account account = NameManager.getAccount(owner);
        String name = account != null ? account.getName() : Bukkit.getOfflinePlayer(owner).getName();
        return name != null ? name : messages.raw("unknown-owner");
    }

    private Component pageButton(String key, int target, int total) {
        Component button = messages.get(key);
        if (target < 1 || target > total) {
            return Component.text(PlainTextComponentSerializer.plainText().serialize(button), NamedTextColor.DARK_GRAY);
        }
        return button
                .hoverEvent(messages.get("button-hover", Placeholder.unparsed("page", String.valueOf(target))))
                .clickEvent(ClickEvent.runCommand("/chestshopreceipts:receipts " + target));
    }
}
