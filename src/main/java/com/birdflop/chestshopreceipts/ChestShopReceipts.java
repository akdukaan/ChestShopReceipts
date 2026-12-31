package com.birdflop.chestshopreceipts;

import org.bstats.bukkit.Metrics;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

public class ChestShopReceipts extends JavaPlugin {
    /** From this plugin's page on bstats.org. Metrics stay off while this is 0. */
    private static final int BSTATS_ID = 0;
    private static final String DEFAULT_DATE_FORMAT = "MMM d yyyy, HH:mm z";

    private ReceiptStore store;
    /** The only thread that touches {@link #store}, so purchases are saved and read in order. */
    private ExecutorService database;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        try {
            Path folder = getDataFolder().toPath();
            Files.createDirectories(folder);
            store = new ReceiptStore(folder.resolve("receipts.db"));
        } catch (IOException | SQLException e) {
            getLogger().log(Level.SEVERE, "Could not open the receipts database, disabling", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        database = Executors.newSingleThreadExecutor(task -> new Thread(task, "ChestShopReceipts database"));

        getServer().getPluginManager().registerEvents(new PurchaseListener(this::save), this);
        int pageSize = Math.clamp(getConfig().getInt("receipts-per-page", 8), 1, 50);
        Objects.requireNonNull(getCommand("receipts")).setExecutor(new ReceiptsCommand(this, pageSize, dateFormat()));

        if (BSTATS_ID != 0) {
            new Metrics(this, BSTATS_ID);
        }
    }

    @Override
    public void onDisable() {
        if (database != null) {
            // Finish saving queued purchases before closing.
            database.shutdown();
            try {
                if (!database.awaitTermination(30, TimeUnit.SECONDS)) {
                    getLogger().severe("Timed out saving receipts, the most recent ones may be lost");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (store != null) {
            try {
                store.close();
            } catch (SQLException e) {
                getLogger().log(Level.WARNING, "Could not close the receipts database", e);
            }
        }
    }

    private void save(Receipt receipt) {
        database.execute(() -> {
            try {
                store.add(receipt);
            } catch (SQLException e) {
                getLogger().log(Level.SEVERE, "Could not save a receipt: " + receipt, e);
            }
        });
    }

    /** Loads a page off the main thread. Page numbers past the end give the last page. */
    CompletableFuture<ReceiptPage> loadPage(UUID buyer, int page, int pageSize) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                int total = Math.max(1, Math.ceilDiv(store.count(buyer), pageSize));
                int number = Math.min(page, total);
                List<Receipt> receipts = store.find(buyer, pageSize, (number - 1) * pageSize);
                return new ReceiptPage(receipts, number, total);
            } catch (SQLException e) {
                getLogger().log(Level.SEVERE, "Could not load receipts for " + buyer, e);
                throw new CompletionException(e);
            }
        }, database);
    }

    void runOnMainThread(Runnable task) {
        if (isEnabled()) {
            getServer().getScheduler().runTask(this, task);
        }
    }

    private DateTimeFormatter dateFormat() {
        ZoneId zone = ZoneId.systemDefault();
        String zoneName = getConfig().getString("time-zone", "");
        if (!zoneName.isBlank()) {
            try {
                zone = ZoneId.of(zoneName);
            } catch (DateTimeException e) {
                getLogger().warning("Unknown time-zone '" + zoneName + "' in config.yml, using " + zone);
            }
        }

        String pattern = getConfig().getString("date-format", DEFAULT_DATE_FORMAT);
        try {
            DateTimeFormatter format = DateTimeFormatter.ofPattern(pattern).withZone(zone);
            format.format(Instant.now()); // some bad patterns only fail when used
            return format;
        } catch (IllegalArgumentException | DateTimeException e) {
            getLogger().warning("Invalid date-format '" + pattern + "' in config.yml, using the default");
            return DateTimeFormatter.ofPattern(DEFAULT_DATE_FORMAT).withZone(zone);
        }
    }
}
