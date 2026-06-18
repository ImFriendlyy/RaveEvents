package me.imfriendlyy.raveevents.database;

import lombok.RequiredArgsConstructor;
import me.imfriendlyy.raveevents.RaveEventsPlugin;
import me.imfriendlyy.raveevents.database.impl.MySQLDatabase;
import me.imfriendlyy.raveevents.database.impl.SQLiteDatabase;

import java.io.File;
import java.sql.SQLException;
import java.util.UUID;

@RequiredArgsConstructor
public class DatabaseManager {

    private final RaveEventsPlugin plugin;
    private Database database;

    public void init() throws SQLException {
        String type = plugin.getConfigManager().getString("database.type", "sqlite");
        if ("mysql".equalsIgnoreCase(type)) {
            database = new MySQLDatabase(
                    plugin.getConfigManager().getString("database.host"),
                    plugin.getConfigManager().getInt("database.port", 3306),
                    plugin.getConfigManager().getString("database.database"),
                    plugin.getConfigManager().getString("database.username"),
                    plugin.getConfigManager().getString("database.password"),
                    plugin.getConfigManager().getInt("database.pool-size", 10),
                    plugin.getConfigManager().getBoolean("database.use-ssl"),
                    plugin.getLogger()
            );
        } else {
            File dbFile = new File(plugin.getDataFolder(), "database.db");
            database = new SQLiteDatabase(dbFile, plugin.getLogger());
        }
        database.init();
    }

    public int getEventCount(UUID uuid) {
        return database.getEventCount(uuid);
    }

    public void incrementEventCount(UUID uuid) {
        database.incrementEventCount(uuid);
    }

    public void setEventCount(UUID uuid, int count) {
        database.setEventCount(uuid, count);
    }

    public void close() {
        if (database != null) database.close();
    }
}
