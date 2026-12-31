package com.birdflop.chestshopreceipts;

import com.Acrobot.ChestShop.Events.TransactionEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;

import java.time.Instant;
import java.util.function.Consumer;

/**
 * Turns completed ChestShop purchases into receipts.
 */
final class PurchaseListener implements Listener {
    private final Consumer<Receipt> receipts;

    PurchaseListener(Consumer<Receipt> receipts) {
        this.receipts = receipts;
    }

    // ChestShop cancels this event if the payment fails, so only record it once everyone else is done.
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTransaction(TransactionEvent event) {
        if (event.getTransactionType() != TransactionEvent.TransactionType.BUY) {
            return;
        }

        // A shop sells one kind of item; the stock array is just that item split into stacks.
        ItemStack item = null;
        int quantity = 0;
        for (ItemStack stack : event.getStock()) {
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            if (item == null) {
                item = stack.asOne();
            }
            quantity += stack.getAmount();
        }
        if (item == null) {
            return;
        }

        receipts.accept(new Receipt(
                event.getClient().getUniqueId(),
                event.getOwnerAccount().getUuid(),
                item.getType().getKey().toString(),
                item.serializeAsBytes(),
                quantity,
                event.getExactPrice(),
                Instant.now()));
    }
}
