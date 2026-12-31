package com.birdflop.chestshopreceipts;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * A single purchase.
 *
 * @param itemType material key, kept so a receipt stays readable if {@code item} can't be loaded
 * @param item     the purchased item, serialized with {@code ItemStack#serializeAsBytes}
 * @param price    total paid for the whole quantity
 */
public record Receipt(UUID buyer, UUID owner, String itemType, byte[] item, int quantity, BigDecimal price, Instant time) {
}
