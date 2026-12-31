package com.birdflop.chestshopreceipts;

import com.Acrobot.Breeze.Collection.SimpleCache;
import com.Acrobot.ChestShop.Database.Account;
import com.Acrobot.ChestShop.Events.Economy.CurrencyFormatEvent;
import com.Acrobot.ChestShop.Events.TransactionEvent;
import com.Acrobot.ChestShop.Events.TransactionEvent.TransactionType;
import com.Acrobot.ChestShop.UUIDs.NameManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.io.File;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChestShopReceiptsTest {
    private final UUID ownerId = UUID.randomUUID();
    private ServerMock server;
    private ChestShopReceipts plugin;
    private PlayerMock buyer;

    @BeforeEach
    void setUp() throws Exception {
        server = MockBukkit.mock();
        MockBukkit.createMockPlugin("ChestShop");
        plugin = MockBukkit.load(ChestShopReceipts.class);
        buyer = server.addPlayer("Buyer");
        setOwnerName("OldName");
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void showsPurchaseWithOwnerNameQuantityAndPrice() throws Exception {
        buy(TransactionType.BUY, "12.50", false, new ItemStack(Material.DIAMOND, 64), new ItemStack(Material.DIAMOND, 6));

        String output = String.join("\n", receipts(""));
        assertTrue(output.contains("70x "), output);
        assertTrue(output.toLowerCase().contains("diamond"), output);
        assertTrue(output.contains("from OldName"), output);
        assertTrue(output.endsWith("for 12.50"), output);
        assertFalse(output.contains(ownerId.toString()), output);
    }

    @Test
    void usesEconomyPluginPriceFormat() throws Exception {
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onFormat(CurrencyFormatEvent event) {
                event.setFormattedAmount("§e$" + event.getAmount());
            }
        }, plugin);
        buy(TransactionType.BUY, "12.50", false, new ItemStack(Material.DIRT));
        String output = String.join("\n", receipts(""));
        assertTrue(output.endsWith("for $12.50"), output);
    }

    @Test
    void usesOwnersCurrentName() throws Exception {
        buy(TransactionType.BUY, "1", false, new ItemStack(Material.DIRT));
        setOwnerName("NewName");
        assertTrue(String.join("\n", receipts("")).contains("from NewName"));
    }

    @Test
    void neverShowsUuidOfUnknownOwner() throws Exception {
        buy(TransactionType.BUY, "1", false, new ItemStack(Material.DIRT));
        accountCache().put(ownerId, new Account(null, "x", ownerId));
        String output = String.join("\n", receipts(""));
        assertTrue(output.contains("from Unknown player"), output);
        assertFalse(output.contains(ownerId.toString()), output);
    }

    @Test
    void ignoresSalesAndCancelledPurchases() throws Exception {
        buy(TransactionType.SELL, "1", false, new ItemStack(Material.DIRT));
        buy(TransactionType.BUY, "1", true, new ItemStack(Material.DIRT));
        assertEquals(List.of("You haven't bought anything from a chest shop yet."), receipts(""));
    }

    @Test
    void onlyShowsOwnReceipts() throws Exception {
        buy(TransactionType.BUY, "1", false, new ItemStack(Material.DIRT));
        buyer = server.addPlayer("Other");
        assertEquals(1, receipts("").size());
    }

    @Test
    void pagesNewestFirst() throws Exception {
        for (int i = 1; i <= 10; i++) {
            buy(TransactionType.BUY, "1", false, new ItemStack(Material.DIRT, i));
        }
        List<String> first = receipts("");
        assertTrue(first.get(0).contains("page 1 of 2"), first.toString());
        assertTrue(first.get(1).contains(" 10x "), first.toString());
        assertEquals(10, first.size());

        List<String> last = receipts("99");
        assertTrue(last.get(0).contains("page 2 of 2"), last.toString());
        assertTrue(last.get(2).contains(" 1x "), last.toString());
    }

    @Test
    void usesCustomWording() throws Exception {
        setMessages(Map.of(
                "header", "",
                "receipt", "<red><owner> sold you <quantity> for <price>"));
        setOwnerName("<bold>Sneaky");
        buy(TransactionType.BUY, "5", false, new ItemStack(Material.DIRT, 2));
        assertEquals(List.of("<bold>Sneaky sold you 2 for 5"), receipts(""));
    }

    @Test
    void fallsBackWhenWordingIsInvalidOrMissing() throws Exception {
        Map<String, Object> messages = new HashMap<>();
        messages.put("no-receipts", "§cOld colour codes");
        messages.put("header", null);
        setMessages(messages);
        assertEquals(List.of("You haven't bought anything from a chest shop yet."), receipts(""));
        buy(TransactionType.BUY, "5", false, new ItemStack(Material.DIRT));
        assertEquals("Your receipts (page 1 of 1)", receipts("").get(0));
    }

    @Test
    void savesQueuedPurchasesOnShutdownWithOwnerUuid() throws Exception {
        buy(TransactionType.BUY, "0.10", false, new ItemStack(Material.DIRT, 3));
        File file = new File(plugin.getDataFolder(), "receipts.db");
        server.getPluginManager().disablePlugin(plugin);

        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
             var rows = connection.createStatement().executeQuery("SELECT * FROM receipts")) {
            assertTrue(rows.next());
            assertEquals(ownerId.toString(), rows.getString("owner_uuid"));
            assertEquals(buyer.getUniqueId().toString(), rows.getString("buyer_uuid"));
            assertEquals("minecraft:dirt", rows.getString("item_type"));
            assertEquals(3, rows.getInt("quantity"));
            assertEquals("0.10", rows.getString("price"));
            assertTrue(Math.abs(System.currentTimeMillis() - rows.getLong("time")) < 60_000);
            assertFalse(rows.next());
        }
    }

    private void setMessages(Map<String, ?> messages) {
        messages.forEach((key, value) -> plugin.getConfig().set("messages." + key, value));
        server.getPluginManager().disablePlugin(plugin);
        server.getPluginManager().enablePlugin(plugin);
    }

    private void buy(TransactionType type, String price, boolean cancelled, ItemStack... stock) {
        TransactionEvent event = new TransactionEvent(type, null, buyer.getInventory(), buyer,
                new Account("OldName", ownerId), stock, new BigDecimal(price), null);
        event.setCancelled(cancelled);
        server.getPluginManager().callEvent(event);
    }

    private List<String> receipts(String args) throws Exception {
        buyer.performCommand(("receipts " + args).trim());
        // The database thread is FIFO, so once this finishes the command's query has too.
        plugin.loadPage(buyer.getUniqueId(), 1, 1).get();
        server.getScheduler().performTicks(2);
        List<String> lines = new ArrayList<>();
        for (Component line; (line = buyer.nextComponentMessage()) != null; ) {
            lines.add(PlainTextComponentSerializer.plainText().serialize(line));
        }
        return lines;
    }

    private void setOwnerName(String name) throws Exception {
        accountCache().put(ownerId, new Account(name, ownerId));
    }

    @SuppressWarnings("unchecked")
    private static SimpleCache<UUID, Account> accountCache() throws Exception {
        Field field = NameManager.class.getDeclaredField("uuidToAccount");
        field.setAccessible(true);
        return (SimpleCache<UUID, Account>) field.get(null);
    }
}
