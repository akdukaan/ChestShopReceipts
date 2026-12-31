package com.birdflop.chestshopreceipts;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * SQLite storage for receipts. Not thread-safe: use it from one thread at a time.
 */
final class ReceiptStore implements AutoCloseable {
    private final Connection connection;

    ReceiptStore(Path file) throws SQLException {
        connection = DriverManager.getConnection("jdbc:sqlite:" + file);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA journal_mode=WAL");
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS receipts (
                        id         INTEGER PRIMARY KEY AUTOINCREMENT,
                        buyer_uuid TEXT    NOT NULL,
                        owner_uuid TEXT    NOT NULL,
                        item_type  TEXT    NOT NULL,
                        item       BLOB    NOT NULL,
                        quantity   INTEGER NOT NULL,
                        price      TEXT    NOT NULL,
                        time       INTEGER NOT NULL
                    )""");
            statement.execute("CREATE INDEX IF NOT EXISTS receipts_buyer ON receipts (buyer_uuid, id)");
        } catch (SQLException e) {
            connection.close();
            throw e;
        }
    }

    void add(Receipt receipt) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO receipts (buyer_uuid, owner_uuid, item_type, item, quantity, price, time) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            statement.setString(1, receipt.buyer().toString());
            statement.setString(2, receipt.owner().toString());
            statement.setString(3, receipt.itemType());
            statement.setBytes(4, receipt.item());
            statement.setInt(5, receipt.quantity());
            statement.setString(6, receipt.price().toPlainString());
            statement.setLong(7, receipt.time().toEpochMilli());
            statement.executeUpdate();
        }
    }

    int count(UUID buyer) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(*) FROM receipts WHERE buyer_uuid = ?")) {
            statement.setString(1, buyer.toString());
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getInt(1) : 0;
            }
        }
    }

    /** Newest first. */
    List<Receipt> find(UUID buyer, int limit, int offset) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT owner_uuid, item_type, item, quantity, price, time FROM receipts "
                        + "WHERE buyer_uuid = ? ORDER BY id DESC LIMIT ? OFFSET ?")) {
            statement.setString(1, buyer.toString());
            statement.setInt(2, limit);
            statement.setInt(3, offset);
            List<Receipt> receipts = new ArrayList<>();
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    receipts.add(new Receipt(
                            buyer,
                            UUID.fromString(result.getString("owner_uuid")),
                            result.getString("item_type"),
                            result.getBytes("item"),
                            result.getInt("quantity"),
                            new BigDecimal(result.getString("price")),
                            Instant.ofEpochMilli(result.getLong("time"))));
                }
            }
            return receipts;
        }
    }

    @Override
    public void close() throws SQLException {
        connection.close();
    }
}
