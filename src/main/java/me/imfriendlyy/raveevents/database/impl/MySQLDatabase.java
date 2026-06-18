package me.imfriendlyy.raveevents.database.impl;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import lombok.RequiredArgsConstructor;
import me.imfriendlyy.raveevents.database.Database;

import java.sql.*;
import java.util.UUID;
import java.util.logging.Logger;

@RequiredArgsConstructor
public class MySQLDatabase implements Database {

    private final String host;
    private final int port;
    private final String database;
    private final String username;
    private final String password;
    private final int poolSize;
    private final boolean useSsl;
    private final Logger logger;

    private HikariDataSource dataSource;

    @Override
    public void init() throws SQLException {
        HikariConfig cfg = new HikariConfig();
        cfg.setJdbcUrl("jdbc:mysql://" + host + ":" + port + "/" + database
                + "?useSSL=" + useSsl + "&allowPublicKeyRetrieval=" + !useSsl + "&characterEncoding=utf8");
        cfg.setUsername(username);
        cfg.setPassword(password);
        cfg.setMaximumPoolSize(poolSize);
        cfg.setPoolName("RaveEvents-MySQL");
        dataSource = new HikariDataSource(cfg);
        createTable();
    }

    @Override
    public int getEventCount(UUID uuid) {
        String sql = "SELECT events_count FROM player_events WHERE uuid = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, uuid.toString());
            ResultSet rs = stmt.executeQuery();
            return rs.next() ? rs.getInt("events_count") : 0;
        } catch (SQLException e) {
            logger.warning("Failed to get event count for " + uuid + ": " + e.getMessage());
            return 0;
        }
    }

    @Override
    public void incrementEventCount(UUID uuid) {
        String sql = "INSERT INTO player_events (uuid, events_count) VALUES (?, 1) " +
                "ON DUPLICATE KEY UPDATE events_count = events_count + 1";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, uuid.toString());
            stmt.executeUpdate();
        } catch (SQLException e) {
            logger.warning("Failed to increment event count for " + uuid + ": " + e.getMessage());
        }
    }

    @Override
    public void setEventCount(UUID uuid, int count) {
        String sql = "INSERT INTO player_events (uuid, events_count) VALUES (?, ?) " +
                "ON DUPLICATE KEY UPDATE events_count = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, uuid.toString());
            stmt.setInt(2, count);
            stmt.setInt(3, count);
            stmt.executeUpdate();
        } catch (SQLException e) {
            logger.warning("Failed to set event count for " + uuid + ": " + e.getMessage());
        }
    }

    @Override
    public void close() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
    }

    private void createTable() throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS player_events (" +
                "uuid VARCHAR(36) PRIMARY KEY," +
                "events_count INT NOT NULL DEFAULT 0" +
                ")";
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(sql);
        }
    }
}
