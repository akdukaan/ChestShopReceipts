package com.birdflop.chestshopreceipts;

import java.util.List;

record ReceiptPage(List<Receipt> receipts, int number, int total) {
}
