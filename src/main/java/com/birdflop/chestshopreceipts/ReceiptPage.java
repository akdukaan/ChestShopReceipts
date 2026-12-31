package com.birdflop.chestshopreceipts;

import java.util.List;

/**
 * @param number this page, starting at 1
 * @param total  number of pages, at least 1
 */
record ReceiptPage(List<Receipt> receipts, int number, int total) {
}
