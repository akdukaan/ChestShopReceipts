package com.birdflop.chestshopreceipts;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record Receipt(UUID buyer, UUID owner, String itemType, byte[] item, int quantity, BigDecimal price, Instant time) {
}
